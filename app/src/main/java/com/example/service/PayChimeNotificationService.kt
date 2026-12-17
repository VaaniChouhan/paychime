package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.PayChimeApp
import com.example.data.local.AlertLogEntity
import com.example.domain.FilterDecision
import com.example.domain.NotificationFilterEngine
import com.example.domain.RawNotificationInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class PayChimeNotificationService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentFingerprints = ConcurrentHashMap<String, Long>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        val appContainer = (application as? PayChimeApp)?.container ?: return
        appContainer.setListenerConnected(true)
        serviceScope.launch {
            appContainer.repository.ensureDefaultsSeeded()
            val settings = appContainer.settingsRepository.getSettingsOnce()
            if (settings.isServiceEnabled && settings.keepAliveServiceEnabled) {
                PayChimeKeepAliveService.startIfEligible(this@PayChimeNotificationService)
            }
        }
    }

    override fun onListenerDisconnected() {
        val appContainer = (application as? PayChimeApp)?.container
        appContainer?.setListenerConnected(false)
        serviceScope.launch {
            val settings = appContainer?.settingsRepository?.getSettingsOnce()
            if (settings?.isServiceEnabled == true) {
                PayChimeKeepAliveService.ensureNotificationListenerBound(this@PayChimeNotificationService)
            }
        }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return

        if (pkg == packageName) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val bodyText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val inboxLine = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.lastOrNull()
            ?.toString()
            ?.trim()
            .orEmpty()
        val text = when {
            bigText.isNotBlank() -> bigText
            bodyText.isNotBlank() && !bodyText.matches(Regex("""^\d+\s+new\s+.*""", RegexOption.IGNORE_CASE)) -> bodyText
            inboxLine.isNotBlank() -> inboxLine
            else -> bodyText
        }
        val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?.toString()?.trim()

        if (title.isBlank() && text.isBlank()) return

        val normalizedFingerprint = "$pkg|${title.lowercase()}|${text.replace(Regex("""\s+"""), " ").lowercase()}"
        val now = System.currentTimeMillis()
        val lastSeen = recentFingerprints[normalizedFingerprint]
        if (lastSeen != null && (now - lastSeen) < 5_000L) {
            return
        }
        recentFingerprints[normalizedFingerprint] = now
        if (recentFingerprints.size > 60) {
            recentFingerprints.entries.removeIf { (now - it.value) > 30_000L }
        }

        val appContainer = (application as? PayChimeApp)?.container ?: return

        serviceScope.launch {
            appContainer.repository.ensureDefaultsSeeded()
            val allowedApp = appContainer.repository.getAllowedApp(pkg) ?: return@launch
            if (!allowedApp.isEnabled) return@launch

            val settings = appContainer.settingsRepository.getSettingsOnce()
            val enabledContacts = appContainer.repository.getEnabledContacts()

            val rawInput = RawNotificationInput(
                packageName = pkg,
                appDisplayName = allowedApp.displayName,
                spokenAppName = allowedApp.spokenName,
                title = title,
                text = text,
                conversationTitle = conversationTitle
            )

            val decision = NotificationFilterEngine.evaluate(
                input = rawInput,
                allowedApp = allowedApp,
                enabledContacts = enabledContacts,
                settings = settings
            )

            when (decision) {
                is FilterDecision.Allow -> {
                    val spoke = appContainer.voiceEngine.speak(decision.spokenText, settings)
                    appContainer.repository.logAlert(
                        AlertLogEntity(
                            packageName = pkg,
                            appName = allowedApp.displayName,
                            sender = decision.parsed.senderName,
                            rawTitle = title,
                            rawText = text,
                            spokenText = decision.spokenText,
                            amountRupees = decision.parsed.amountRupees,
                            alertType = decision.parsed.alertType,
                            wasSpoken = spoke,
                            skipReason = if (spoke) null else "TTS engine busy or muted",
                            timestamp = now
                        )
                    )
                }

                is FilterDecision.Block -> {
                    appContainer.repository.logAlert(
                        AlertLogEntity(
                            packageName = pkg,
                            appName = allowedApp.displayName,
                            sender = decision.parsed.senderName,
                            rawTitle = title,
                            rawText = text,
                            spokenText = decision.parsed.conciseSpeech,
                            amountRupees = decision.parsed.amountRupees,
                            alertType = decision.parsed.alertType,
                            wasSpoken = false,
                            skipReason = decision.reason,
                            timestamp = now
                        )
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        (application as? PayChimeApp)?.container?.setListenerConnected(false)
        serviceScope.cancel()
        super.onDestroy()
    }
}

object NotificationAccessHelper {
    fun isNotificationAccessGranted(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        if (enabledPackages.contains(context.packageName)) return true
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val cn = ComponentName(context, PayChimeNotificationService::class.java).flattenToString()
        return flat.split(":").any { it.equals(cn, ignoreCase = true) || it.contains(context.packageName) }
    }

    fun hasPostNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openNotificationAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openTtsSettings(context: Context) {
        val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                val fallback = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }
    }
}

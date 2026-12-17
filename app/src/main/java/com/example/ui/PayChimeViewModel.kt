package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.PayChimeApp
import com.example.data.local.AlertLogEntity
import com.example.data.local.AlertType
import com.example.data.local.AllowedAppEntity
import com.example.data.local.AllowedContactEntity
import com.example.data.local.AppCategory
import com.example.data.local.ContactFilterMode
import com.example.data.local.SpeechStyle
import com.example.data.local.VoiceSettings
import com.example.domain.FilterDecision
import com.example.domain.NotificationFilterEngine
import com.example.domain.RawNotificationInput
import com.example.domain.UpiAndMessageParser
import com.example.service.NotificationAccessHelper
import com.example.service.PayChimeKeepAliveService
import com.example.service.TtsEngineState
import com.example.util.DiscoverableApp
import com.example.util.InstalledAppsHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class PayChimeUiState(
    val settings: VoiceSettings = VoiceSettings(),
    val ttsState: TtsEngineState = TtsEngineState(),
    val allowedApps: List<AllowedAppEntity> = emptyList(),
    val allowedContacts: List<AllowedContactEntity> = emptyList(),
    val alertLogs: List<AlertLogEntity> = emptyList(),
    val discoverableApps: List<DiscoverableApp> = emptyList(),
    val hasNotificationAccess: Boolean = false,
    val isListenerConnected: Boolean = false,
    val isKeepAliveRunning: Boolean = false,
    val hasPostNotificationPermission: Boolean = true,
    val isBatteryUnrestricted: Boolean = true,
    val showAllLogs: Boolean = false,
    val testFeedbackMessage: String? = null
) {
    val todayReceivedTotal: Double
        get() {
            val startOfDay = startOfTodayMillis()
            return alertLogs
                .filter { it.timestamp >= startOfDay && it.wasSpoken && it.alertType == AlertType.UPI_RECEIVED }
                .sumOf { it.amountRupees ?: 0.0 }
        }

    val todaySpokenCount: Int
        get() {
            val startOfDay = startOfTodayMillis()
            return alertLogs.count { it.timestamp >= startOfDay && it.wasSpoken }
        }

    val visibleLogs: List<AlertLogEntity>
        get() = if (showAllLogs) alertLogs else alertLogs.filter { it.wasSpoken }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}

class PayChimeViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as PayChimeApp).container
    private val repository = container.repository
    private val settingsRepository = container.settingsRepository
    private val voiceEngine = container.voiceEngine

    private val _hasAccess = MutableStateFlow(
        NotificationAccessHelper.isNotificationAccessGranted(application)
    )
    private val _hasPostPermission = MutableStateFlow(
        NotificationAccessHelper.hasPostNotificationPermission(application)
    )
    private val _isBatteryUnrestricted = MutableStateFlow(
        NotificationAccessHelper.isIgnoringBatteryOptimizations(application)
    )
    private val _showAllLogs = MutableStateFlow(false)
    private val _testFeedback = MutableStateFlow<String?>(null)
    private val _discoverableApps = MutableStateFlow<List<DiscoverableApp>>(emptyList())

    init {
        viewModelScope.launch {
            repository.ensureDefaultsSeeded()
            _discoverableApps.value = InstalledAppsHelper.getDiscoverableApps(getApplication())
        }
    }

    val uiState: StateFlow<PayChimeUiState> = combine(
        settingsRepository.settingsFlow,
        voiceEngine.state,
        repository.allowedApps,
        repository.allowedContacts,
        repository.alertLogs,
        _hasAccess,
        container.isListenerConnected,
        PayChimeKeepAliveService.isRunning,
        _hasPostPermission,
        _isBatteryUnrestricted,
        _showAllLogs,
        _testFeedback,
        _discoverableApps
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        PayChimeUiState(
            settings = values[0] as VoiceSettings,
            ttsState = values[1] as TtsEngineState,
            allowedApps = values[2] as List<AllowedAppEntity>,
            allowedContacts = values[3] as List<AllowedContactEntity>,
            alertLogs = values[4] as List<AlertLogEntity>,
            hasNotificationAccess = values[5] as Boolean,
            isListenerConnected = values[6] as Boolean,
            isKeepAliveRunning = values[7] as Boolean,
            hasPostNotificationPermission = values[8] as Boolean,
            isBatteryUnrestricted = values[9] as Boolean,
            showAllLogs = values[10] as Boolean,
            testFeedbackMessage = values[11] as String?,
            discoverableApps = values[12] as List<DiscoverableApp>
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PayChimeUiState()
    )

    fun refreshSystemStatus() {
        val app = getApplication<Application>()
        _hasAccess.value = NotificationAccessHelper.isNotificationAccessGranted(app)
        _hasPostPermission.value = NotificationAccessHelper.hasPostNotificationPermission(app)
        _isBatteryUnrestricted.value = NotificationAccessHelper.isIgnoringBatteryOptimizations(app)
        voiceEngine.refreshVoices()
        _discoverableApps.value = InstalledAppsHelper.getDiscoverableApps(app)

        viewModelScope.launch {
            val settings = settingsRepository.getSettingsOnce()
            if (settings.isServiceEnabled && _hasAccess.value) {
                PayChimeKeepAliveService.ensureNotificationListenerBound(app)
                if (settings.keepAliveServiceEnabled) {
                    PayChimeKeepAliveService.startIfEligible(app)
                }
            }
        }
    }

    fun setShowAllLogs(showAll: Boolean) {
        _showAllLogs.value = showAll
    }

    fun clearTestFeedback() {
        _testFeedback.value = null
    }

    fun setServiceEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setServiceEnabled(enabled)
        val app = getApplication<Application>()
        if (enabled) {
            PayChimeKeepAliveService.ensureNotificationListenerBound(app)
            if (settingsRepository.getSettingsOnce().keepAliveServiceEnabled) {
                PayChimeKeepAliveService.startIfEligible(app)
            }
        } else {
            PayChimeKeepAliveService.stop(app)
        }
    }

    fun setKeepAliveServiceEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setKeepAliveServiceEnabled(enabled)
        val app = getApplication<Application>()
        if (enabled && settingsRepository.getSettingsOnce().isServiceEnabled) {
            PayChimeKeepAliveService.startIfEligible(app)
        } else {
            PayChimeKeepAliveService.stop(app)
        }
    }

    fun runQuickPresetTest(
        appName: String,
        spokenAppName: String,
        packageName: String,
        rawTitle: String,
        rawText: String
    ) = viewModelScope.launch {
        val settings = settingsRepository.getSettingsOnce()
        val parsed = UpiAndMessageParser.parse(
            input = RawNotificationInput(
                packageName = packageName,
                appDisplayName = appName,
                spokenAppName = spokenAppName,
                title = rawTitle,
                text = rawText
            ),
            speechStyle = settings.speechStyle
        )
        val phrase = parsed.conciseSpeech.ifBlank { "You have received 100 rupees on Phone Pe" }
        val spoke = voiceEngine.speak(phrase, settings, flushQueue = true)
        repository.logAlert(
            AlertLogEntity(
                packageName = packageName,
                appName = "$appName (Test)",
                sender = parsed.senderName,
                rawTitle = rawTitle,
                rawText = rawText,
                spokenText = phrase,
                amountRupees = parsed.amountRupees,
                alertType = parsed.alertType,
                wasSpoken = spoke,
                skipReason = if (spoke) null else "Audio muted or TTS not ready"
            )
        )
        _testFeedback.value = if (spoke) {
            "Spoke: \"$phrase\""
        } else {
            "TTS unavailable or silent mode blocked speech"
        }
    }

    fun simulateIncomingNotification(
        packageName: String,
        rawTitle: String,
        rawText: String
    ) = viewModelScope.launch {
        val settings = settingsRepository.getSettingsOnce()
        val allowedApp = repository.getAllowedApp(packageName)
        val contacts = repository.getEnabledContacts()
        val appLabel = allowedApp?.displayName
            ?: InstalledAppsHelper.resolveAppLabel(getApplication(), packageName)
            ?: packageName
        val spokenLabel = allowedApp?.spokenName ?: appLabel

        val input = RawNotificationInput(
            packageName = packageName,
            appDisplayName = appLabel,
            spokenAppName = spokenLabel,
            title = rawTitle,
            text = rawText
        )

        when (val decision = NotificationFilterEngine.evaluate(input, allowedApp, contacts, settings)) {
            is FilterDecision.Allow -> {
                val spoke = voiceEngine.speak(decision.spokenText, settings, flushQueue = true)
                repository.logAlert(
                    AlertLogEntity(
                        packageName = packageName,
                        appName = "$appLabel (Sim)",
                        sender = decision.parsed.senderName,
                        rawTitle = rawTitle,
                        rawText = rawText,
                        spokenText = decision.spokenText,
                        amountRupees = decision.parsed.amountRupees,
                        alertType = decision.parsed.alertType,
                        wasSpoken = spoke,
                        skipReason = if (spoke) null else "TTS not ready or device muted"
                    )
                )
                _testFeedback.value = if (spoke) {
                    "Allowed & Spoke: \"${decision.spokenText}\""
                } else {
                    "Allowed, but TTS could not speak (check silent mode/TTS)"
                }
            }

            is FilterDecision.Block -> {
                repository.logAlert(
                    AlertLogEntity(
                        packageName = packageName,
                        appName = "$appLabel (Sim)",
                        sender = decision.parsed.senderName,
                        rawTitle = rawTitle,
                        rawText = rawText,
                        spokenText = decision.parsed.conciseSpeech,
                        amountRupees = decision.parsed.amountRupees,
                        alertType = decision.parsed.alertType,
                        wasSpoken = false,
                        skipReason = decision.reason
                    )
                )
                _testFeedback.value = "Filtered out: ${decision.reason}"
            }
        }
    }

    fun previewCurrentVoiceSettings() = viewModelScope.launch {
        val settings = settingsRepository.getSettingsOnce()
        val sample = when (settings.speechStyle) {
            SpeechStyle.ULTRA_QUICK -> "You have received 100 rupees on Phone Pe"
            SpeechStyle.SHORT -> "Received 100 rupees on Phone Pe"
            SpeechStyle.WITH_SENDER -> "You have received 100 rupees from Rahul on Phone Pe"
        }
        val spoke = voiceEngine.speak(sample, settings, flushQueue = true)
        _testFeedback.value = if (spoke) {
            "Previewing at ${"%.2f".format(settings.speechRate)}x speed"
        } else {
            "TTS not ready or muted"
        }
    }

    fun replayAlert(log: AlertLogEntity) = viewModelScope.launch {
        val phrase = log.spokenText.ifBlank { log.rawText }
        if (phrase.isNotBlank()) {
            val settings = settingsRepository.getSettingsOnce()
            voiceEngine.speak(phrase, settings, flushQueue = true)
        }
    }

    fun stopSpeaking() {
        voiceEngine.stop()
    }

    fun clearLogs() = viewModelScope.launch {
        repository.clearLogs()
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) = viewModelScope.launch {
        repository.setAppEnabled(packageName, enabled)
    }

    fun setAppUpiOnly(packageName: String, upiOnly: Boolean) = viewModelScope.launch {
        repository.setAppUpiOnly(packageName, upiOnly)
    }

    fun addApp(
        packageName: String,
        displayName: String,
        category: AppCategory,
        upiOnly: Boolean
    ) = viewModelScope.launch {
        val cleanPkg = packageName.trim()
        val cleanName = displayName.trim().ifBlank { cleanPkg }
        if (cleanPkg.isNotEmpty()) {
            val spokenName = if (cleanName.equals("PhonePe", ignoreCase = true)) "Phone Pe" else cleanName
            repository.addOrUpdateApp(
                AllowedAppEntity(
                    packageName = cleanPkg,
                    displayName = cleanName,
                    spokenName = spokenName,
                    category = category,
                    isEnabled = true,
                    upiOnly = upiOnly
                )
            )
        }
    }

    fun removeApp(packageName: String) = viewModelScope.launch {
        repository.deleteApp(packageName)
    }

    fun addContact(name: String, note: String = "") = viewModelScope.launch {
        repository.addContact(name, note)
    }

    fun setContactEnabled(id: Long, enabled: Boolean) = viewModelScope.launch {
        repository.setContactEnabled(id, enabled)
    }

    fun deleteContact(id: Long) = viewModelScope.launch {
        repository.deleteContact(id)
    }

    fun setSpeechRate(rate: Float) = viewModelScope.launch {
        settingsRepository.setSpeechRate(rate)
    }

    fun setSpeechPitch(pitch: Float) = viewModelScope.launch {
        settingsRepository.setSpeechPitch(pitch)
    }

    fun setSelectedVoiceName(name: String) = viewModelScope.launch {
        settingsRepository.setSelectedVoiceName(name)
    }

    fun setOfflineOnly(offlineOnly: Boolean) = viewModelScope.launch {
        settingsRepository.setOfflineOnly(offlineOnly)
    }

    fun setSpeechStyle(style: SpeechStyle) = viewModelScope.launch {
        settingsRepository.setSpeechStyle(style)
    }

    fun setReceivedPaymentsOnly(receivedOnly: Boolean) = viewModelScope.launch {
        settingsRepository.setReceivedPaymentsOnly(receivedOnly)
    }

    fun setBlockPromoAndOtp(block: Boolean) = viewModelScope.launch {
        settingsRepository.setBlockPromoAndOtp(block)
    }

    fun setMinimumAmountRupees(amount: Int) = viewModelScope.launch {
        settingsRepository.setMinimumAmountRupees(amount)
    }

    fun setContactFilterMode(mode: ContactFilterMode) = viewModelScope.launch {
        settingsRepository.setContactFilterMode(mode)
    }

    fun setUpiBypassContactFilter(bypass: Boolean) = viewModelScope.launch {
        settingsRepository.setUpiBypassContactFilter(bypass)
    }

    fun setReadInSilentMode(readInSilent: Boolean) = viewModelScope.launch {
        settingsRepository.setReadInSilentMode(readInSilent)
    }

    fun setDuckAudio(duck: Boolean) = viewModelScope.launch {
        settingsRepository.setDuckAudio(duck)
    }

    fun setBlockedKeywords(keywords: String) = viewModelScope.launch {
        settingsRepository.setBlockedKeywords(keywords)
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
                PayChimeViewModel(app)
            }
        }
    }
}

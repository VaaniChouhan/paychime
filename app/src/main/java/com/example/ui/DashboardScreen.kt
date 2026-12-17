package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AlertLogEntity
import com.example.data.local.AlertType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    uiState: PayChimeUiState,
    onGrantNotificationAccess: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRefreshSystemStatus: () -> Unit,
    onToggleService: (Boolean) -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onQuickPresetTest: (appName: String, spokenName: String, pkg: String, title: String, text: String) -> Unit,
    onSimulateNotification: (pkg: String, title: String, text: String) -> Unit,
    onStopSpeaking: () -> Unit,
    onReplayAlert: (AlertLogEntity) -> Unit,
    onToggleShowAllLogs: (Boolean) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onRefreshSystemStatus()
    }
    var showSimulator by rememberSaveable { mutableStateOf(false) }
    var simPackage by rememberSaveable { mutableStateOf("com.phonepe.app") }
    var simTitle by rememberSaveable { mutableStateOf("Money Received") }
    var simBody by rememberSaveable { mutableStateOf("Rahul paid you ₹100") }

    val timeFormatter = rememberSaveable { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "hero_status") {
                StatusHeroCard(
                    hasAccess = uiState.hasNotificationAccess,
                    isListenerConnected = uiState.isListenerConnected,
                    isKeepAliveRunning = uiState.isKeepAliveRunning,
                    isServiceEnabled = uiState.settings.isServiceEnabled,
                    isTtsReady = uiState.ttsState.isReady,
                    isSpeaking = uiState.ttsState.isSpeaking,
                    activeVoiceLabel = uiState.ttsState.activeVoiceLabel,
                    speechRate = uiState.settings.speechRate,
                    todayReceivedTotal = uiState.todayReceivedTotal,
                    todaySpokenCount = uiState.todaySpokenCount,
                    onGrantAccess = onGrantNotificationAccess,
                    onToggleService = onToggleService,
                    onStopSpeaking = onStopSpeaking
                )
            }

            if (uiState.hasNotificationAccess) {
                item(key = "background_protection") {
                    BackgroundProtectionCard(
                        isListenerConnected = uiState.isListenerConnected,
                        isKeepAliveRunning = uiState.isKeepAliveRunning,
                        keepAliveEnabled = uiState.settings.keepAliveServiceEnabled,
                        hasPostPermission = uiState.hasPostNotificationPermission,
                        isBatteryUnrestricted = uiState.isBatteryUnrestricted,
                        onToggleKeepAlive = { enabled ->
                            if (enabled && !uiState.hasPostNotificationPermission &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            onToggleKeepAlive(enabled)
                        },
                        onRequestPostPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenBatterySettings = onOpenBatterySettings
                    )
                }
            }

            item(key = "quick_test") {
                QuickVoiceTestCard(
                    isSpeaking = uiState.ttsState.isSpeaking,
                    showSimulator = showSimulator,
                    simPackage = simPackage,
                    simTitle = simTitle,
                    simBody = simBody,
                    onToggleSimulator = { showSimulator = !showSimulator },
                    onSimPackageChange = { simPackage = it },
                    onSimTitleChange = { simTitle = it },
                    onSimBodyChange = { simBody = it },
                    onQuickPresetTest = onQuickPresetTest,
                    onSimulateNotification = onSimulateNotification,
                    onStopSpeaking = onStopSpeaking
                )
            }

            item(key = "alerts_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.recent_alerts_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !uiState.showAllLogs,
                            onClick = { onToggleShowAllLogs(false) },
                            label = { Text("Spoken") },
                            modifier = Modifier.testTag("filter_spoken_chip")
                        )
                        FilterChip(
                            selected = uiState.showAllLogs,
                            onClick = { onToggleShowAllLogs(true) },
                            label = { Text("All") },
                            modifier = Modifier.testTag("filter_all_logs_chip")
                        )
                        if (uiState.alertLogs.isNotEmpty()) {
                            IconButton(
                                onClick = onClearLogs,
                                modifier = Modifier.testTag("clear_logs_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "Clear recent alerts"
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.visibleLogs.isEmpty()) {
                item(key = "empty_logs") {
                    EmptyAlertsCard()
                }
            } else {
                items(
                    items = uiState.visibleLogs,
                    key = { it.id }
                ) { log ->
                    AlertLogCard(
                        log = log,
                        formattedTime = timeFormatter.format(Date(log.timestamp)),
                        onReplay = { onReplayAlert(log) }
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StatusHeroCard(
    hasAccess: Boolean,
    isListenerConnected: Boolean,
    isKeepAliveRunning: Boolean,
    isServiceEnabled: Boolean,
    isTtsReady: Boolean,
    isSpeaking: Boolean,
    activeVoiceLabel: String,
    speechRate: Float,
    todayReceivedTotal: Double,
    todaySpokenCount: Int,
    onGrantAccess: () -> Unit,
    onToggleService: (Boolean) -> Unit,
    onStopSpeaking: () -> Unit
) {
    val isLive = hasAccess && isServiceEnabled
    val gradientColors = if (isLive) {
        listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
    } else {
        listOf(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.secondary
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    isSpeaking -> Icons.Default.GraphicEq
                                    isLive -> Icons.Default.NotificationsActive
                                    else -> Icons.Default.NotificationsOff
                                },
                                contentDescription = stringResource(R.string.cd_status_icon),
                                tint = if (isLive) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Column {
                            Text(
                                text = when {
                                    !hasAccess -> stringResource(R.string.status_permission_needed)
                                    isServiceEnabled -> stringResource(R.string.status_active)
                                    else -> stringResource(R.string.status_paused)
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val modeTag = when {
                                !hasAccess -> "Access needed"
                                isKeepAliveRunning -> "24/7 Background Active"
                                isListenerConnected -> "OS Listener Connected"
                                else -> "Standby"
                            }
                            Text(
                                text = if (isTtsReady) {
                                    "$modeTag • ${"%.2f".format(speechRate)}x"
                                } else {
                                    activeVoiceLabel
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Switch(
                        checked = isServiceEnabled,
                        onCheckedChange = onToggleService,
                        modifier = Modifier.testTag("master_service_switch")
                    )
                }

                if (!hasAccess) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.permission_rationale),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = onGrantAccess,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_notification_access_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.grant_access))
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatPill(
                            label = "Received Today",
                            value = "₹${formatCompactRupees(todayReceivedTotal)}",
                            modifier = Modifier.weight(1f)
                        )
                        StatPill(
                            label = "Spoken Alerts",
                            value = "$todaySpokenCount",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                AnimatedVisibility(visible = isSpeaking) {
                    FilledTonalButton(
                        onClick = onStopSpeaking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hero_stop_speaking_button"),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Stop Speaking Now")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickVoiceTestCard(
    isSpeaking: Boolean,
    showSimulator: Boolean,
    simPackage: String,
    simTitle: String,
    simBody: String,
    onToggleSimulator: () -> Unit,
    onSimPackageChange: (String) -> Unit,
    onSimTitleChange: (String) -> Unit,
    onSimBodyChange: (String) -> Unit,
    onQuickPresetTest: (appName: String, spokenName: String, pkg: String, title: String, text: String) -> Unit,
    onSimulateNotification: (pkg: String, title: String, text: String) -> Unit,
    onStopSpeaking: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.quick_test_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.quick_test_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isSpeaking) {
                    IconButton(
                        onClick = onStopSpeaking,
                        modifier = Modifier.testTag("quick_test_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = stringResource(R.string.cd_stop_speaking),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {
                        onQuickPresetTest(
                            "PhonePe",
                            "Phone Pe",
                            "com.phonepe.app",
                            "Money Received",
                            "Rahul paid you ₹100"
                        )
                    },
                    label = { Text("PhonePe ₹100") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("preset_phonepe_100")
                )

                AssistChip(
                    onClick = {
                        onQuickPresetTest(
                            "Google Pay",
                            "Google Pay",
                            "com.google.android.apps.nbu.paisa.user",
                            "Amit Kumar",
                            "Paid you ₹550"
                        )
                    },
                    label = { Text("GPay ₹550") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("preset_gpay_550")
                )

                AssistChip(
                    onClick = {
                        onQuickPresetTest(
                            "Paytm",
                            "Paytm",
                            "net.one97.paytm",
                            "Payment Received",
                            "Received ₹1,250.50 from Priya"
                        )
                    },
                    label = { Text("Paytm ₹1,250.50") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("preset_paytm_1250")
                )

                AssistChip(
                    onClick = {
                        onQuickPresetTest(
                            "WhatsApp",
                            "WhatsApp",
                            "com.whatsapp",
                            "Priya",
                            "Reached at the shop, sending payment"
                        )
                    },
                    label = { Text("Message Preview") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("preset_message_preview")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onToggleSimulator,
                    modifier = Modifier.testTag("toggle_custom_simulator_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Science,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (showSimulator) "Hide Filter Simulator" else "Test Custom Notification & Filters")
                }
            }

            AnimatedVisibility(visible = showSimulator) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val simApps = listOf(
                            "com.phonepe.app" to "PhonePe",
                            "com.google.android.apps.nbu.paisa.user" to "Google Pay",
                            "net.one97.paytm" to "Paytm",
                            "com.whatsapp" to "WhatsApp"
                        )
                        simApps.forEach { (pkg, label) ->
                            FilterChip(
                                selected = simPackage == pkg,
                                onClick = { onSimPackageChange(pkg) },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = simTitle,
                        onValueChange = onSimTitleChange,
                        label = { Text("Notification Title / Sender") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sim_title_input")
                    )

                    OutlinedTextField(
                        value = simBody,
                        onValueChange = onSimBodyChange,
                        label = { Text("Notification Text (e.g. Received ₹250 from Amit)") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sim_body_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSimTitleChange("PhonePe Offer")
                                onSimBodyChange("Win up to ₹500 cashback scratch card now!")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Load Promo Spam")
                        }
                        Button(
                            onClick = { onSimulateNotification(simPackage, simTitle, simBody) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("run_simulation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simulate")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertLogCard(
    log: AlertLogEntity,
    formattedTime: String,
    onReplay: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (log.wasSpoken) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            !log.wasSpoken -> MaterialTheme.colorScheme.surfaceContainerHigh
                            log.alertType == AlertType.UPI_RECEIVED -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.tertiaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        !log.wasSpoken -> Icons.Outlined.Block
                        log.alertType == AlertType.UPI_RECEIVED -> Icons.Default.CurrencyRupee
                        else -> Icons.Default.RecordVoiceOver
                    },
                    contentDescription = null,
                    tint = when {
                        !log.wasSpoken -> MaterialTheme.colorScheme.onSurfaceVariant
                        log.alertType == AlertType.UPI_RECEIVED -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onTertiaryContainer
                    },
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = log.appName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• $formattedTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (log.amountRupees != null && log.alertType == AlertType.UPI_RECEIVED) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "+₹${formatCompactRupees(log.amountRupees)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = if (log.wasSpoken) {
                        "\"${log.spokenText}\""
                    } else {
                        log.skipReason ?: "Filtered"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (log.wasSpoken) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val originalSummary = listOf(log.rawTitle, log.rawText)
                    .filter { it.isNotBlank() }
                    .joinToString(" — ")
                if (originalSummary.isNotBlank()) {
                    Text(
                        text = originalSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (log.spokenText.isNotBlank()) {
                IconButton(
                    onClick = onReplay,
                    modifier = Modifier.testTag("replay_alert_${log.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = stringResource(R.string.cd_replay_alert),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAlertsCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = stringResource(R.string.empty_alerts_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.empty_alerts_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatCompactRupees(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        amount.toLong().toString()
    } else {
        "%.2f".format(amount)
    }
}

@Composable
private fun BackgroundProtectionCard(
    isListenerConnected: Boolean,
    isKeepAliveRunning: Boolean,
    keepAliveEnabled: Boolean,
    hasPostPermission: Boolean,
    isBatteryUnrestricted: Boolean,
    onToggleKeepAlive: (Boolean) -> Unit,
    onRequestPostPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Always-On Background Mode",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = when {
                                isKeepAliveRunning -> "Running continuously even when app is closed"
                                isListenerConnected -> "System listener bound • Auto-restarts on boot"
                                else -> "Reconnecting background listener..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = keepAliveEnabled,
                    onCheckedChange = onToggleKeepAlive,
                    modifier = Modifier.testTag("keep_alive_switch")
                )
            }

            if (keepAliveEnabled && !hasPostPermission) {
                OutlinedButton(
                    onClick = onRequestPostPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_post_notification_button")
                ) {
                    Text("Allow Persistent Status Notification")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isBatteryUnrestricted) {
                            Icons.Default.BatteryChargingFull
                        } else {
                            Icons.Default.BatteryAlert
                        },
                        contentDescription = null,
                        tint = if (isBatteryUnrestricted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isBatteryUnrestricted) {
                            "Battery: Unrestricted"
                        } else {
                            "Battery saver may pause background alerts"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isBatteryUnrestricted) {
                    TextButton(
                        onClick = onOpenBatterySettings,
                        modifier = Modifier.testTag("open_battery_settings_button")
                    ) {
                        Text("Allow Unrestricted")
                    }
                }
            }
        }
    }
}

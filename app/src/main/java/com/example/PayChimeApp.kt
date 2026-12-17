package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.PayChimeDatabase
import com.example.data.local.PayChimeRepository
import com.example.data.local.VoiceSettingsRepository
import com.example.service.PayChimeKeepAliveService
import com.example.service.VoiceSpeakerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val database = PayChimeDatabase.build(context)
    val repository = PayChimeRepository(database.payChimeDao())
    val settingsRepository = VoiceSettingsRepository(context)
    val voiceEngine = VoiceSpeakerEngine(context)

    private val _isListenerConnected = MutableStateFlow(false)
    val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()

    fun setListenerConnected(connected: Boolean) {
        _isListenerConnected.value = connected
    }
}

class PayChimeApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.repository.ensureDefaultsSeeded()
            container.settingsRepository.settingsFlow
                .map { it.isServiceEnabled && it.keepAliveServiceEnabled }
                .distinctUntilChanged()
                .collect { shouldKeepAlive ->
                    if (shouldKeepAlive) {
                        PayChimeKeepAliveService.ensureNotificationListenerBound(this@PayChimeApp)
                        PayChimeKeepAliveService.startIfEligible(this@PayChimeApp)
                    } else {
                        PayChimeKeepAliveService.stop(this@PayChimeApp)
                    }
                }
        }
    }

    override fun onTerminate() {
        container.voiceEngine.shutdown()
        super.onTerminate()
    }
}

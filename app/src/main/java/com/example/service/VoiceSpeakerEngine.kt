package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.local.VoiceSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

data class TtsVoiceOption(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
    val isOffline: Boolean
)

data class TtsEngineState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val activeVoiceLabel: String = "Initializing offline voice...",
    val availableVoices: List<TtsVoiceOption> = emptyList(),
    val errorMessage: String? = null
)

private data class PendingSpeech(
    val text: String,
    val settings: VoiceSettings,
    val flushQueue: Boolean
)

class VoiceSpeakerEngine(private val context: Context) : TextToSpeech.OnInitListener {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var tts: TextToSpeech? = null
    private var activeFocusRequest: AudioFocusRequest? = null
    private val pendingLock = Any()
    private val pendingQueue = ArrayDeque<PendingSpeech>()

    private val _state = MutableStateFlow(TtsEngineState())
    val state: StateFlow<TtsEngineState> = _state.asStateFlow()

    init {
        initEngine()
    }

    private fun initEngine() {
        runCatching {
            tts = TextToSpeech(context.applicationContext, this)
        }.onFailure { throwable ->
            _state.update {
                it.copy(
                    isReady = false,
                    activeVoiceLabel = "Offline TTS unavailable",
                    errorMessage = throwable.localizedMessage ?: "Failed to initialize speech engine"
                )
            }
        }
    }

    override fun onInit(status: Int) {
        val engine = tts ?: return
        if (status != TextToSpeech.SUCCESS) {
            synchronized(pendingLock) { pendingQueue.clear() }
            _state.update {
                it.copy(
                    isReady = false,
                    activeVoiceLabel = "Speech engine error",
                    errorMessage = "Text-to-speech initialization failed (code $status)"
                )
            }
            return
        }

        val preferredLocales = listOf(
            Locale("en", "IN"),
            Locale.ENGLISH,
            Locale.US,
            Locale.UK
        )
        for (locale in preferredLocales) {
            val result = engine.setLanguage(locale)
            if (result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                break
            }
        }

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = true) }
            }

            override fun onDone(utteranceId: String?) {
                abandonAudioFocus()
                _state.update { it.copy(isSpeaking = false) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                abandonAudioFocus()
                _state.update { it.copy(isSpeaking = false) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                abandonAudioFocus()
                _state.update { it.copy(isSpeaking = false) }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                abandonAudioFocus()
                _state.update { it.copy(isSpeaking = false) }
            }
        })

        val voices = collectInstalledEnglishVoices(engine)
        val bestOffline = voices.firstOrNull { it.isOffline && it.localeTag.equals("en-IN", true) }
            ?: voices.firstOrNull { it.isOffline }
            ?: voices.firstOrNull()

        if (bestOffline != null) {
            runCatching { engine.voices }
                .getOrNull()
                ?.firstOrNull { it.name == bestOffline.name }
                ?.let { engine.voice = it }
        }

        val label = bestOffline?.displayLabel ?: (engine.voice?.locale?.displayName ?: "System Offline Voice")
        _state.update {
            it.copy(
                isReady = true,
                availableVoices = voices,
                activeVoiceLabel = label,
                errorMessage = null
            )
        }

        val toFlush: List<PendingSpeech>
        synchronized(pendingLock) {
            toFlush = pendingQueue.toList()
            pendingQueue.clear()
        }
        toFlush.forEach { item ->
            speakInternal(engine, item.text, item.settings, item.flushQueue)
        }
    }

    fun speak(
        text: String,
        settings: VoiceSettings,
        flushQueue: Boolean = false
    ): Boolean {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return false

        if (!settings.readInSilentMode &&
            audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL
        ) {
            return false
        }

        val engine = tts ?: return false
        if (!_state.value.isReady) {
            synchronized(pendingLock) {
                if (flushQueue) pendingQueue.clear()
                if (pendingQueue.size < 5) {
                    pendingQueue.addLast(PendingSpeech(cleanText, settings, flushQueue))
                }
            }
            return true
        }

        return speakInternal(engine, cleanText, settings, flushQueue)
    }

    private fun speakInternal(
        engine: TextToSpeech,
        cleanText: String,
        settings: VoiceSettings,
        flushQueue: Boolean
    ): Boolean {
        applySettings(engine, settings)

        if (settings.duckAudio) {
            requestAudioFocus(settings.readInSilentMode)
        }

        val params = Bundle().apply {
            if (settings.offlineOnly) {
                putString(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, "false")
                putString(TextToSpeech.Engine.KEY_FEATURE_EMBEDDED_SYNTHESIS, "true")
            }
        }

        val queueMode = if (flushQueue) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val utteranceId = UUID.randomUUID().toString()
        var result = engine.speak(cleanText, queueMode, params, utteranceId)

        // Fallback to default local language synthesis if a specific offline bundle/voice failed
        if (result == TextToSpeech.ERROR) {
            engine.language = Locale.ENGLISH
            result = engine.speak(cleanText, queueMode, Bundle(), utteranceId)
        }

        if (result == TextToSpeech.ERROR) {
            abandonAudioFocus()
            return false
        }
        return true
    }

    fun stop() {
        synchronized(pendingLock) { pendingQueue.clear() }
        tts?.stop()
        abandonAudioFocus()
        _state.update { it.copy(isSpeaking = false) }
    }

    fun refreshVoices() {
        val engine = tts ?: return
        if (!_state.value.isReady) return
        val voices = collectInstalledEnglishVoices(engine)
        _state.update { it.copy(availableVoices = voices) }
    }

    private fun applySettings(engine: TextToSpeech, settings: VoiceSettings) {
        engine.setSpeechRate(settings.speechRate.coerceIn(0.5f, 2.0f))
        engine.setPitch(settings.speechPitch.coerceIn(0.75f, 1.35f))

        val usage = if (settings.readInSilentMode) {
            AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE
        } else {
            AudioAttributes.USAGE_NOTIFICATION
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )

        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        if (settings.selectedVoiceName.isNotBlank()) {
            val matched = voices.firstOrNull {
                it.name == settings.selectedVoiceName && isVoiceInstalled(it)
            }
            if (matched != null && (!settings.offlineOnly || !matched.isNetworkConnectionRequired)) {
                engine.voice = matched
                _state.update { it.copy(activeVoiceLabel = formatVoiceLabel(matched)) }
                return
            }
        }

        if (settings.offlineOnly) {
            val current = engine.voice
            if (current == null || current.isNetworkConnectionRequired || !isVoiceInstalled(current)) {
                val fallback = voices
                    .filter {
                        !it.isNetworkConnectionRequired &&
                            isVoiceInstalled(it) &&
                            it.locale.language.equals("en", ignoreCase = true)
                    }
                    .sortedByDescending { it.locale.country.equals("IN", ignoreCase = true) }
                    .firstOrNull()
                if (fallback != null) {
                    engine.voice = fallback
                    _state.update { it.copy(activeVoiceLabel = formatVoiceLabel(fallback)) }
                }
            }
        }
    }

    private fun isVoiceInstalled(voice: Voice): Boolean {
        val features = voice.features ?: return true
        return !features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
    }

    private fun collectInstalledEnglishVoices(engine: TextToSpeech): List<TtsVoiceOption> {
        val allVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        return allVoices
            .filter {
                it.locale.language.equals("en", ignoreCase = true) && isVoiceInstalled(it)
            }
            .sortedWith(
                compareByDescending<Voice> { !it.isNetworkConnectionRequired }
                    .thenByDescending { it.locale.country.equals("IN", ignoreCase = true) }
                    .thenBy { it.locale.displayName }
                    .thenBy { it.name }
            )
            .map { voice ->
                TtsVoiceOption(
                    name = voice.name,
                    displayLabel = formatVoiceLabel(voice),
                    localeTag = voice.locale.toLanguageTag(),
                    isOffline = !voice.isNetworkConnectionRequired
                )
            }
    }

    private fun formatVoiceLabel(voice: Voice): String {
        val region = when (voice.locale.country.uppercase()) {
            "IN" -> "English (India)"
            "US" -> "English (US)"
            "GB" -> "English (UK)"
            else -> voice.locale.displayName
        }
        val tag = if (voice.isNetworkConnectionRequired) "Network" else "Offline"
        val cleanedName = voice.name
            .removeSuffix("-local")
            .removeSuffix("-network")
        val shortId = cleanedName.substringAfterLast("-").take(10)
        return "$region • $shortId ($tag)"
    }

    private fun requestAudioFocus(useGuidanceUsage: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(
                    if (useGuidanceUsage) AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE
                    else AudioAttributes.USAGE_NOTIFICATION
                )
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .build()
            activeFocusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            activeFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            activeFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }

    fun shutdown() {
        synchronized(pendingLock) { pendingQueue.clear() }
        abandonAudioFocus()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.voiceSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "paychime_voice_settings"
)

enum class SpeechStyle(val label: String, val description: String) {
    ULTRA_QUICK(
        label = "Ultra-Quick",
        description = "e.g. \"You have received 100 rupees on Phone Pe\""
    ),
    SHORT(
        label = "Short",
        description = "e.g. \"Received 100 rupees on Phone Pe\""
    ),
    WITH_SENDER(
        label = "With Sender",
        description = "e.g. \"You have received 100 rupees from Rahul on Phone Pe\""
    )
}

enum class ContactFilterMode(val label: String) {
    ALL_CONTACTS("All Contacts"),
    ALLOWED_ONLY("Allowed Contacts Only")
}

data class VoiceSettings(
    val isServiceEnabled: Boolean = true,
    val speechRate: Float = 1.15f,
    val speechPitch: Float = 1.0f,
    val selectedVoiceName: String = "",
    val offlineOnly: Boolean = true,
    val speechStyle: SpeechStyle = SpeechStyle.ULTRA_QUICK,
    val receivedPaymentsOnly: Boolean = true,
    val blockPromoAndOtp: Boolean = true,
    val minimumAmountRupees: Int = 0,
    val contactFilterMode: ContactFilterMode = ContactFilterMode.ALL_CONTACTS,
    val upiBypassContactFilter: Boolean = true,
    val readInSilentMode: Boolean = true,
    val duckAudio: Boolean = true,
    val blockedKeywords: String = "OTP,scratch card,cashback,win up to,loan,insurance",
    val keepAliveServiceEnabled: Boolean = true
)

class VoiceSettingsRepository(private val context: Context) {

    private object Keys {
        val SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val SELECTED_VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val OFFLINE_ONLY = booleanPreferencesKey("offline_only")
        val SPEECH_STYLE = stringPreferencesKey("speech_style")
        val RECEIVED_ONLY = booleanPreferencesKey("received_only")
        val BLOCK_PROMO_OTP = booleanPreferencesKey("block_promo_otp")
        val MIN_AMOUNT_RUPEES = intPreferencesKey("min_amount_rupees")
        val CONTACT_FILTER_MODE = stringPreferencesKey("contact_filter_mode")
        val UPI_BYPASS_CONTACT = booleanPreferencesKey("upi_bypass_contact")
        val READ_IN_SILENT = booleanPreferencesKey("read_in_silent")
        val DUCK_AUDIO = booleanPreferencesKey("duck_audio")
        val BLOCKED_KEYWORDS = stringPreferencesKey("blocked_keywords")
        val KEEP_ALIVE_SERVICE = booleanPreferencesKey("keep_alive_service")
    }

    val settingsFlow: Flow<VoiceSettings> = context.voiceSettingsDataStore.data.map { prefs ->
        VoiceSettings(
            isServiceEnabled = prefs[Keys.SERVICE_ENABLED] ?: true,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.15f).coerceIn(0.5f, 2.0f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 1.0f).coerceIn(0.75f, 1.35f),
            selectedVoiceName = prefs[Keys.SELECTED_VOICE_NAME] ?: "",
            offlineOnly = prefs[Keys.OFFLINE_ONLY] ?: true,
            speechStyle = prefs[Keys.SPEECH_STYLE]?.let {
                runCatching { SpeechStyle.valueOf(it) }.getOrNull()
            } ?: SpeechStyle.ULTRA_QUICK,
            receivedPaymentsOnly = prefs[Keys.RECEIVED_ONLY] ?: true,
            blockPromoAndOtp = prefs[Keys.BLOCK_PROMO_OTP] ?: true,
            minimumAmountRupees = prefs[Keys.MIN_AMOUNT_RUPEES] ?: 0,
            contactFilterMode = prefs[Keys.CONTACT_FILTER_MODE]?.let {
                runCatching { ContactFilterMode.valueOf(it) }.getOrNull()
            } ?: ContactFilterMode.ALL_CONTACTS,
            upiBypassContactFilter = prefs[Keys.UPI_BYPASS_CONTACT] ?: true,
            readInSilentMode = prefs[Keys.READ_IN_SILENT] ?: true,
            duckAudio = prefs[Keys.DUCK_AUDIO] ?: true,
            blockedKeywords = prefs[Keys.BLOCKED_KEYWORDS]
                ?: "OTP,scratch card,cashback,win up to,loan,insurance",
            keepAliveServiceEnabled = prefs[Keys.KEEP_ALIVE_SERVICE] ?: true
        )
    }

    suspend fun getSettingsOnce(): VoiceSettings = settingsFlow.first()

    suspend fun setServiceEnabled(enabled: Boolean) {
        context.voiceSettingsDataStore.edit { it[Keys.SERVICE_ENABLED] = enabled }
    }

    suspend fun setKeepAliveServiceEnabled(enabled: Boolean) {
        context.voiceSettingsDataStore.edit { it[Keys.KEEP_ALIVE_SERVICE] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.voiceSettingsDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.voiceSettingsDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.75f, 1.35f) }
    }

    suspend fun setSelectedVoiceName(name: String) {
        context.voiceSettingsDataStore.edit { it[Keys.SELECTED_VOICE_NAME] = name }
    }

    suspend fun setOfflineOnly(offlineOnly: Boolean) {
        context.voiceSettingsDataStore.edit { it[Keys.OFFLINE_ONLY] = offlineOnly }
    }

    suspend fun setSpeechStyle(style: SpeechStyle) {
        context.voiceSettingsDataStore.edit { it[Keys.SPEECH_STYLE] = style.name }
    }

    suspend fun setReceivedPaymentsOnly(receivedOnly: Boolean) {
        context.voiceSettingsDataStore.edit { it[Keys.RECEIVED_ONLY] = receivedOnly }
    }

    suspend fun setBlockPromoAndOtp(block: Boolean) {
        context.voiceSettingsDataStore.edit { it[Keys.BLOCK_PROMO_OTP] = block }
    }

    suspend fun setMinimumAmountRupees(amount: Int) {
        context.voiceSettingsDataStore.edit { it[Keys.MIN_AMOUNT_RUPEES] = amount.coerceAtLeast(0) }
    }

    suspend fun setContactFilterMode(mode: ContactFilterMode) {
        context.voiceSettingsDataStore.edit { it[Keys.CONTACT_FILTER_MODE] = mode.name }
    }

    suspend fun setUpiBypassContactFilter(bypass: Boolean) {
        context.voiceSettingsDataStore.edit { it[Keys.UPI_BYPASS_CONTACT] = bypass }
    }

    suspend fun setReadInSilentMode(readInSilent: Boolean) {
        context.voiceSettingsDataStore.edit { it[Keys.READ_IN_SILENT] = readInSilent }
    }

    suspend fun setDuckAudio(duck: Boolean) {
        context.voiceSettingsDataStore.edit { it[Keys.DUCK_AUDIO] = duck }
    }

    suspend fun setBlockedKeywords(keywords: String) {
        context.voiceSettingsDataStore.edit { it[Keys.BLOCKED_KEYWORDS] = keywords }
    }
}

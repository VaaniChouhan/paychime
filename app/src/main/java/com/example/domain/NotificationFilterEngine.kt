package com.example.domain

import com.example.data.local.AlertType
import com.example.data.local.AllowedAppEntity
import com.example.data.local.AllowedContactEntity
import com.example.data.local.ContactFilterMode
import com.example.data.local.VoiceSettings

sealed class FilterDecision {
    data class Allow(val spokenText: String, val parsed: ParsedNotification) : FilterDecision()
    data class Block(val reason: String, val parsed: ParsedNotification) : FilterDecision()
}

object NotificationFilterEngine {

    fun evaluate(
        input: RawNotificationInput,
        allowedApp: AllowedAppEntity?,
        enabledContacts: List<AllowedContactEntity>,
        settings: VoiceSettings
    ): FilterDecision {
        val blockedList = settings.blockedKeywords
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val parsed = UpiAndMessageParser.parse(
            input = input,
            speechStyle = settings.speechStyle,
            extraBlockedKeywords = if (settings.blockPromoAndOtp) blockedList else emptyList()
        )

        if (!settings.isServiceEnabled) {
            return FilterDecision.Block("Voice alerts paused", parsed)
        }

        if (allowedApp == null || !allowedApp.isEnabled) {
            return FilterDecision.Block("App not in allowed list", parsed)
        }

        if (settings.blockPromoAndOtp && parsed.isPromoOrOtp) {
            return FilterDecision.Block("Promotional or OTP alert filtered", parsed)
        }

        if (allowedApp.upiOnly &&
            parsed.alertType != AlertType.UPI_RECEIVED &&
            parsed.alertType != AlertType.UPI_SENT
        ) {
            return FilterDecision.Block("Non-transaction alert skipped (UPI Only)", parsed)
        }

        if (parsed.alertType == AlertType.UPI_SENT && settings.receivedPaymentsOnly) {
            return FilterDecision.Block("Outgoing payment skipped (Received Only)", parsed)
        }

        if (parsed.alertType == AlertType.UPI_RECEIVED &&
            settings.minimumAmountRupees > 0 &&
            (parsed.amountRupees ?: 0.0) < settings.minimumAmountRupees
        ) {
            return FilterDecision.Block(
                "Below minimum amount (₹${settings.minimumAmountRupees})",
                parsed
            )
        }

        val isUpiAlert = parsed.alertType == AlertType.UPI_RECEIVED ||
            parsed.alertType == AlertType.UPI_SENT

        if (settings.contactFilterMode == ContactFilterMode.ALLOWED_ONLY &&
            !(isUpiAlert && settings.upiBypassContactFilter)
        ) {
            val senderLower = parsed.senderName.lowercase()
            val titleLower = input.title.lowercase()
            val matchesContact = enabledContacts.any { contact ->
                val target = contact.name.trim().lowercase()
                target.isNotEmpty() && (senderLower.contains(target) || titleLower.contains(target))
            }
            if (!matchesContact) {
                return FilterDecision.Block("Sender not in allowed contacts", parsed)
            }
        }

        if (parsed.conciseSpeech.isBlank()) {
            return FilterDecision.Block("Empty notification content", parsed)
        }

        return FilterDecision.Allow(parsed.conciseSpeech, parsed)
    }
}

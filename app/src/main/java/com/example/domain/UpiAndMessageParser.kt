package com.example.domain

import com.example.data.local.AlertType
import com.example.data.local.SpeechStyle
import java.math.BigDecimal
import java.math.RoundingMode

data class RawNotificationInput(
    val packageName: String,
    val appDisplayName: String,
    val spokenAppName: String,
    val title: String,
    val text: String,
    val conversationTitle: String? = null
)

data class ParsedNotification(
    val alertType: AlertType,
    val amountRupees: Double?,
    val senderName: String,
    val isPromoOrOtp: Boolean,
    val conciseSpeech: String
)

object UpiAndMessageParser {

    private val currencyRegex = Regex(
        """(?:₹|rs\.?|re\.?|inr)\s*([\d,]+(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val trailingCurrencyRegex = Regex(
        """([\d,]+(?:\.\d{1,2})?)\s*(?:rupees?|rs\.?|inr)""",
        RegexOption.IGNORE_CASE
    )

    private val fromSenderRegex = Regex(
        """(?:from|by)\s+([A-Za-z][A-Za-z0-9 ._-]{1,35}?)(?=\s+(?:via|on|to|for|in|at|ref|upi|using|$|[.,!]))""",
        RegexOption.IGNORE_CASE
    )

    private val paidYouSenderRegex = Regex(
        """^([A-Za-z][A-Za-z0-9 ._-]{1,35}?)\s+(?:has\s+)?(?:paid you|sent you|paid\s+(?:₹|rs|re|inr)|sent\s+(?:₹|rs|re|inr))""",
        RegexOption.IGNORE_CASE
    )

    private val strongOtpOrPromoRegexes = listOf(
        Regex("""\botp\b""", RegexOption.IGNORE_CASE),
        Regex("""\bone[- ]time password\b""", RegexOption.IGNORE_CASE),
        Regex("""\bverification code\b""", RegexOption.IGNORE_CASE),
        Regex("""\bscratch card\b""", RegexOption.IGNORE_CASE),
        Regex("""\bwin up to\b""", RegexOption.IGNORE_CASE),
        Regex("""\bcashback offer\b""", RegexOption.IGNORE_CASE),
        Regex("""\bpre[- ]?approved\b""", RegexOption.IGNORE_CASE),
        Regex("""\bbill due\b""", RegexOption.IGNORE_CASE),
        Regex("""\bautopay reminder\b""", RegexOption.IGNORE_CASE),
        Regex("""\brefer (?:and|&) earn\b""", RegexOption.IGNORE_CASE),
        Regex("""\breward unlocked\b""", RegexOption.IGNORE_CASE),
        Regex("""\bflat\s+\d+%\s+off\b""", RegexOption.IGNORE_CASE)
    )

    private val generalPromoKeywords = listOf(
        "cashback", "offer", "discount", "coupon", "voucher",
        "loan", "insurance", "kyc", "due date", "invite your", "valid till"
    )

    private val summaryNoiseRegexes = listOf(
        Regex("""^\d+\s+new\s+(?:messages?|notifications?)$""", RegexOption.IGNORE_CASE),
        Regex("""^checking for new messages""", RegexOption.IGNORE_CASE),
        Regex("""web is currently active""", RegexOption.IGNORE_CASE)
    )

    private val receivedPatterns = listOf(
        Regex("""\breceived\b""", RegexOption.IGNORE_CASE),
        Regex("""\bcredited\b""", RegexOption.IGNORE_CASE),
        Regex("""\bdeposited\b""", RegexOption.IGNORE_CASE),
        Regex("""\bpaid you\b""", RegexOption.IGNORE_CASE),
        Regex("""\bsent you\b""", RegexOption.IGNORE_CASE),
        Regex("""\byou got\b""", RegexOption.IGNORE_CASE),
        Regex("""\badded to your\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:has\s+)?(?:sent|paid|transferred)\s+(?:₹|rs\.?|re\.?|inr)\s*[\d,]+(?:\.\d{1,2})?\s+to\s+you(?:r)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:has\s+)?(?:sent|paid)\s+(?:₹|rs\.?|re\.?|inr)\s*[\d,]+""", RegexOption.IGNORE_CASE)
    )

    private val sentPatterns = listOf(
        Regex("""\bdebited\b""", RegexOption.IGNORE_CASE),
        Regex("""\bwithdrawn\b""", RegexOption.IGNORE_CASE),
        Regex("""\byou\s+(?:paid|sent|transferred)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bpaid\s+(?:₹|rs\.?|re\.?|inr)?\s*[\d,.]*\s*to\b(?!\s+you\b)""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:sent|transferred)\s+(?:₹|rs\.?|re\.?|inr)?\s*[\d,.]*\s*to\b(?!\s+you(?:r)?\b)""", RegexOption.IGNORE_CASE)
    )

    fun parse(
        input: RawNotificationInput,
        speechStyle: SpeechStyle,
        extraBlockedKeywords: List<String> = emptyList()
    ): ParsedNotification {
        val title = input.title.trim()
        val text = input.text.trim()
        val combined = "$title $text".trim()
        val lowerCombined = combined.lowercase()

        if (summaryNoiseRegexes.any { it.containsMatchIn(text) }) {
            return ParsedNotification(
                alertType = AlertType.OTHER,
                amountRupees = null,
                senderName = "",
                isPromoOrOtp = false,
                conciseSpeech = ""
            )
        }

        val amount = extractAmount(combined)
        val hasReceivedSignal = receivedPatterns.any { it.containsMatchIn(combined) }
        val hasExplicitDebit = Regex("""\b(?:debited|withdrawn|you\s+paid|you\s+sent)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(combined)
        val hasSentSignal = sentPatterns.any { it.containsMatchIn(combined) }

        val customKeywords = extraBlockedKeywords
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        val matchesStrongOtpOrPromo = strongOtpOrPromoRegexes.any { it.containsMatchIn(combined) }
        val matchesGeneralPromo = (generalPromoKeywords + customKeywords).any { lowerCombined.contains(it) }

        // Never let general words like "loan" or "offer" in a sender/note suppress a genuine credited/received alert,
        // unless it is a strong OTP/promo signal (like OTP, scratch card, win up to, cashback offer).
        val isPromoOrOtp = matchesStrongOtpOrPromo ||
            (matchesGeneralPromo && !(amount != null && hasReceivedSignal && !hasExplicitDebit))

        if (isPromoOrOtp) {
            return ParsedNotification(
                alertType = AlertType.PROMO_BLOCKED,
                amountRupees = amount,
                senderName = "",
                isPromoOrOtp = true,
                conciseSpeech = ""
            )
        }

        // Priority: Explicit received signal wins unless explicit debit signal is also present
        // (e.g. "Received ₹100. Settled/Sent to Bank" is still a RECEIVED payment!).
        val isIncomingUpi = amount != null && hasReceivedSignal && !hasExplicitDebit &&
            (!hasSentSignal || Regex("""\b(?:received|credited|paid you|sent you)\b""", RegexOption.IGNORE_CASE).containsMatchIn(combined))

        if (isIncomingUpi && amount != null) {
            val sender = extractSender(title, text, input.appDisplayName)
            val amountPhrase = formatRupeesForSpeech(amount)
            val speech = when (speechStyle) {
                SpeechStyle.ULTRA_QUICK ->
                    "You have received $amountPhrase on ${input.spokenAppName}"
                SpeechStyle.SHORT ->
                    "Received $amountPhrase on ${input.spokenAppName}"
                SpeechStyle.WITH_SENDER ->
                    if (sender.isNotBlank()) {
                        "You have received $amountPhrase from $sender on ${input.spokenAppName}"
                    } else {
                        "You have received $amountPhrase on ${input.spokenAppName}"
                    }
            }
            return ParsedNotification(
                alertType = AlertType.UPI_RECEIVED,
                amountRupees = amount,
                senderName = sender,
                isPromoOrOtp = false,
                conciseSpeech = speech
            )
        }

        if (amount != null && (hasSentSignal || hasExplicitDebit)) {
            val amountPhrase = formatRupeesForSpeech(amount)
            val speech = "Paid $amountPhrase on ${input.spokenAppName}"
            return ParsedNotification(
                alertType = AlertType.UPI_SENT,
                amountRupees = amount,
                senderName = title.ifBlank { "" },
                isPromoOrOtp = false,
                conciseSpeech = speech
            )
        }

        val sender = resolveMessageSender(title, input.conversationTitle, input.appDisplayName)
        val cleanBody = text.take(140).replace(Regex("""\s+"""), " ").trim()
        val speech = when {
            sender.isNotBlank() && cleanBody.isNotBlank() -> "Message from $sender: $cleanBody"
            cleanBody.isNotBlank() -> "${input.spokenAppName}: $cleanBody"
            sender.isNotBlank() -> "New notification from $sender on ${input.spokenAppName}"
            else -> ""
        }

        return ParsedNotification(
            alertType = AlertType.MESSAGE,
            amountRupees = null,
            senderName = sender,
            isPromoOrOtp = false,
            conciseSpeech = speech
        )
    }

    internal fun extractAmount(text: String): Double? {
        val match = currencyRegex.find(text) ?: trailingCurrencyRegex.find(text) ?: return null
        val numericString = match.groupValues[1].replace(",", "")
        return numericString.toDoubleOrNull()
    }

    internal fun formatRupeesForSpeech(amount: Double): String {
        val bd = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)
        val whole = bd.toLong()
        val paise = bd.remainder(BigDecimal.ONE).movePointRight(2).toInt()
        if (whole == 0L && paise > 0) {
            return "$paise paise"
        }
        val rupeeWord = if (whole == 1L) "rupee" else "rupees"
        return if (paise == 0) {
            "$whole $rupeeWord"
        } else {
            "$whole $rupeeWord and $paise paise"
        }
    }

    private fun extractSender(title: String, text: String, appDisplayName: String): String {
        paidYouSenderRegex.find(text)?.groupValues?.getOrNull(1)?.trim()?.let {
            if (it.isValidSenderName(appDisplayName)) return it
        }
        fromSenderRegex.find(text)?.groupValues?.getOrNull(1)?.trim()?.let {
            if (it.isValidSenderName(appDisplayName)) return it
        }
        if (title.isValidSenderName(appDisplayName) &&
            !title.contains("received", ignoreCase = true) &&
            !title.contains("payment", ignoreCase = true) &&
            !title.contains("money", ignoreCase = true) &&
            !title.contains("upi", ignoreCase = true) &&
            !title.contains("alert", ignoreCase = true)
        ) {
            return title
        }
        return ""
    }

    private fun resolveMessageSender(
        title: String,
        conversationTitle: String?,
        appDisplayName: String
    ): String {
        val candidate = conversationTitle?.takeIf { it.isNotBlank() } ?: title
        return if (candidate.equals(appDisplayName, ignoreCase = true)) "" else candidate
    }

    private fun String.isValidSenderName(appDisplayName: String): Boolean {
        if (isBlank() || length < 2) return false
        if (equals(appDisplayName, ignoreCase = true)) return false
        if (equals("you", ignoreCase = true)) return false
        return true
    }
}

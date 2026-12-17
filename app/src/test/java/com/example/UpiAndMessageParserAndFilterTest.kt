package com.example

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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiAndMessageParserAndFilterTest {

    private val phonePeApp = AllowedAppEntity(
        packageName = "com.phonepe.app",
        displayName = "PhonePe",
        spokenName = "Phone Pe",
        category = AppCategory.UPI,
        isEnabled = true,
        upiOnly = true
    )

    private val phonePeBusinessApp = AllowedAppEntity(
        packageName = "com.phonepe.app.business",
        displayName = "PhonePe Business",
        spokenName = "Phone Pe Business",
        category = AppCategory.UPI,
        isEnabled = true,
        upiOnly = true
    )

    private val whatsappApp = AllowedAppEntity(
        packageName = "com.whatsapp",
        displayName = "WhatsApp",
        spokenName = "WhatsApp",
        category = AppCategory.MESSAGING,
        isEnabled = true,
        upiOnly = false
    )

    @Test
    fun `phonepe 100 rupees received produces exact concise speech`() {
        val input = RawNotificationInput(
            packageName = "com.phonepe.app",
            appDisplayName = "PhonePe",
            spokenAppName = "Phone Pe",
            title = "Money Received",
            text = "Rahul Sharma paid you ₹100.00"
        )
        val parsed = UpiAndMessageParser.parse(input, SpeechStyle.ULTRA_QUICK)
        assertEquals(AlertType.UPI_RECEIVED, parsed.alertType)
        assertEquals(100.0, parsed.amountRupees ?: 0.0, 0.01)
        assertEquals("You have received 100 rupees on Phone Pe", parsed.conciseSpeech)
    }

    @Test
    fun `phonepe has sent to your bank account variant is detected as received`() {
        val input = RawNotificationInput(
            packageName = "com.phonepe.app",
            appDisplayName = "PhonePe",
            spokenAppName = "Phone Pe",
            title = "PhonePe",
            text = "Suresh Kumar has sent ₹250 to your bank account"
        )
        val decision = NotificationFilterEngine.evaluate(
            input = input,
            allowedApp = phonePeApp,
            enabledContacts = emptyList(),
            settings = VoiceSettings(receivedPaymentsOnly = true)
        )
        assertTrue(decision is FilterDecision.Allow)
        assertEquals(
            "You have received 250 rupees on Phone Pe",
            (decision as FilterDecision.Allow).spokenText
        )
    }

    @Test
    fun `phonepe business settlement mention does not misclassify received payment as sent`() {
        val input = RawNotificationInput(
            packageName = "com.phonepe.app.business",
            appDisplayName = "PhonePe Business",
            spokenAppName = "Phone Pe Business",
            title = "Payment Received",
            text = "Received ₹500 from Customer. Sent to Bank A/c XX1234"
        )
        val decision = NotificationFilterEngine.evaluate(
            input = input,
            allowedApp = phonePeBusinessApp,
            enabledContacts = emptyList(),
            settings = VoiceSettings(receivedPaymentsOnly = true)
        )
        assertTrue(decision is FilterDecision.Allow)
        assertEquals(
            "You have received 500 rupees on Phone Pe Business",
            (decision as FilterDecision.Allow).spokenText
        )
    }

    @Test
    fun `received payment with note containing loan or recharge is not blocked as promo`() {
        val input = RawNotificationInput(
            packageName = "com.phonepe.app",
            appDisplayName = "PhonePe",
            spokenAppName = "Phone Pe",
            title = "Money Received",
            text = "Received ₹300 from Loan Corner for mobile recharge"
        )
        val decision = NotificationFilterEngine.evaluate(
            input = input,
            allowedApp = phonePeApp,
            enabledContacts = emptyList(),
            settings = VoiceSettings()
        )
        assertTrue(decision is FilterDecision.Allow)
        assertEquals(
            "You have received 300 rupees on Phone Pe",
            (decision as FilterDecision.Allow).spokenText
        )
    }

    @Test
    fun `google pay decimal rupees formats paise naturally`() {
        val input = RawNotificationInput(
            packageName = "com.google.android.apps.nbu.paisa.user",
            appDisplayName = "Google Pay",
            spokenAppName = "Google Pay",
            title = "Priya",
            text = "Received ₹1,250.50 from Priya"
        )
        val parsed = UpiAndMessageParser.parse(input, SpeechStyle.ULTRA_QUICK)
        assertEquals(AlertType.UPI_RECEIVED, parsed.alertType)
        assertEquals("You have received 1250 rupees and 50 paise on Google Pay", parsed.conciseSpeech)
    }

    @Test
    fun `sub-rupee amount formats as paise only`() {
        val input = RawNotificationInput(
            packageName = "com.phonepe.app",
            appDisplayName = "PhonePe",
            spokenAppName = "Phone Pe",
            title = "Money Received",
            text = "Received ₹0.50 from Test"
        )
        val parsed = UpiAndMessageParser.parse(input, SpeechStyle.ULTRA_QUICK)
        assertEquals("You have received 50 paise on Phone Pe", parsed.conciseSpeech)
    }

    @Test
    fun `promo and otp notifications are blocked by filter engine`() {
        val promoInput = RawNotificationInput(
            packageName = "com.phonepe.app",
            appDisplayName = "PhonePe",
            spokenAppName = "Phone Pe",
            title = "PhonePe Offer",
            text = "Win up to ₹500 cashback scratch card now!"
        )
        val decision = NotificationFilterEngine.evaluate(
            input = promoInput,
            allowedApp = phonePeApp,
            enabledContacts = emptyList(),
            settings = VoiceSettings()
        )
        assertTrue(decision is FilterDecision.Block)
    }

    @Test
    fun `outgoing payment is blocked when receivedPaymentsOnly is enabled`() {
        val sentInput = RawNotificationInput(
            packageName = "com.phonepe.app",
            appDisplayName = "PhonePe",
            spokenAppName = "Phone Pe",
            title = "Payment Successful",
            text = "Paid ₹80 to Chai Point"
        )
        val decision = NotificationFilterEngine.evaluate(
            input = sentInput,
            allowedApp = phonePeApp,
            enabledContacts = emptyList(),
            settings = VoiceSettings(receivedPaymentsOnly = true)
        )
        assertTrue(decision is FilterDecision.Block)
    }

    @Test
    fun `minimum amount filter blocks small amounts and allows larger ones`() {
        val smallInput = RawNotificationInput(
            packageName = "com.phonepe.app",
            appDisplayName = "PhonePe",
            spokenAppName = "Phone Pe",
            title = "Money Received",
            text = "Received ₹25 from Test"
        )
        val blocked = NotificationFilterEngine.evaluate(
            input = smallInput,
            allowedApp = phonePeApp,
            enabledContacts = emptyList(),
            settings = VoiceSettings(minimumAmountRupees = 100)
        )
        assertTrue(blocked is FilterDecision.Block)

        val largeInput = smallInput.copy(text = "Received ₹250 from Test")
        val allowed = NotificationFilterEngine.evaluate(
            input = largeInput,
            allowedApp = phonePeApp,
            enabledContacts = emptyList(),
            settings = VoiceSettings(minimumAmountRupees = 100)
        )
        assertTrue(allowed is FilterDecision.Allow)
    }

    @Test
    fun `allowed contacts filter blocks unlisted message sender but allows listed contact`() {
        val contacts = listOf(AllowedContactEntity(id = 1, name = "Mom", isEnabled = true))
        val settings = VoiceSettings(
            contactFilterMode = ContactFilterMode.ALLOWED_ONLY,
            upiBypassContactFilter = true
        )

        val unknownMsg = RawNotificationInput(
            packageName = "com.whatsapp",
            appDisplayName = "WhatsApp",
            spokenAppName = "WhatsApp",
            title = "Unknown Seller",
            text = "Hello"
        )
        assertTrue(
            NotificationFilterEngine.evaluate(unknownMsg, whatsappApp, contacts, settings) is FilterDecision.Block
        )

        val momMsg = unknownMsg.copy(title = "Mom", text = "Call me")
        val allowed = NotificationFilterEngine.evaluate(momMsg, whatsappApp, contacts, settings)
        assertTrue(allowed is FilterDecision.Allow)
        assertEquals("Message from Mom: Call me", (allowed as FilterDecision.Allow).spokenText)
    }
}

package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class PayChimeTypeConverters {
    @TypeConverter
    fun fromAppCategory(value: AppCategory): String = value.name

    @TypeConverter
    fun toAppCategory(value: String): AppCategory =
        runCatching { AppCategory.valueOf(value) }.getOrDefault(AppCategory.OTHER)

    @TypeConverter
    fun fromAlertType(value: AlertType): String = value.name

    @TypeConverter
    fun toAlertType(value: String): AlertType =
        runCatching { AlertType.valueOf(value) }.getOrDefault(AlertType.OTHER)
}

@Database(
    entities = [AllowedAppEntity::class, AllowedContactEntity::class, AlertLogEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(PayChimeTypeConverters::class)
abstract class PayChimeDatabase : RoomDatabase() {
    abstract fun payChimeDao(): PayChimeDao

    companion object {
        val DEFAULT_APPS = listOf(
            AllowedAppEntity(
                packageName = "com.phonepe.app",
                displayName = "PhonePe",
                spokenName = "Phone Pe",
                category = AppCategory.UPI,
                isEnabled = true,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "com.phonepe.app.business",
                displayName = "PhonePe Business",
                spokenName = "Phone Pe Business",
                category = AppCategory.UPI,
                isEnabled = true,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "com.google.android.apps.nbu.paisa.user",
                displayName = "Google Pay",
                spokenName = "Google Pay",
                category = AppCategory.UPI,
                isEnabled = true,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "com.google.android.apps.nbu.paisa.merchant",
                displayName = "GPay for Business",
                spokenName = "Google Pay Business",
                category = AppCategory.UPI,
                isEnabled = true,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "net.one97.paytm",
                displayName = "Paytm",
                spokenName = "Paytm",
                category = AppCategory.UPI,
                isEnabled = true,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "com.paytm.business",
                displayName = "Paytm for Business",
                spokenName = "Paytm Business",
                category = AppCategory.UPI,
                isEnabled = true,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "com.bharatpe.app",
                displayName = "BharatPe",
                spokenName = "Bharat Pe",
                category = AppCategory.UPI,
                isEnabled = true,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "in.org.npci.upiapp",
                displayName = "BHIM",
                spokenName = "BHIM",
                category = AppCategory.UPI,
                isEnabled = true,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "in.amazon.mShop.android.shopping",
                displayName = "Amazon Pay",
                spokenName = "Amazon Pay",
                category = AppCategory.UPI,
                isEnabled = true,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "com.dreamplug.androidapp",
                displayName = "CRED",
                spokenName = "CRED",
                category = AppCategory.UPI,
                isEnabled = false,
                upiOnly = true
            ),
            AllowedAppEntity(
                packageName = "com.whatsapp",
                displayName = "WhatsApp",
                spokenName = "WhatsApp",
                category = AppCategory.MESSAGING,
                isEnabled = false,
                upiOnly = false
            ),
            AllowedAppEntity(
                packageName = "com.whatsapp.w4b",
                displayName = "WhatsApp Business",
                spokenName = "WhatsApp Business",
                category = AppCategory.MESSAGING,
                isEnabled = false,
                upiOnly = false
            ),
            AllowedAppEntity(
                packageName = "com.google.android.apps.messaging",
                displayName = "Messages",
                spokenName = "Messages",
                category = AppCategory.MESSAGING,
                isEnabled = false,
                upiOnly = false
            ),
            AllowedAppEntity(
                packageName = "org.telegram.messenger",
                displayName = "Telegram",
                spokenName = "Telegram",
                category = AppCategory.MESSAGING,
                isEnabled = false,
                upiOnly = false
            )
        )

        fun build(context: Context): PayChimeDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                PayChimeDatabase::class.java,
                "paychime.db"
            ).build()
        }
    }
}

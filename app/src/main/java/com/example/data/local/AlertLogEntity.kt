package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AlertType {
    UPI_RECEIVED,
    UPI_SENT,
    MESSAGE,
    PROMO_BLOCKED,
    OTHER
}

@Entity(tableName = "alert_logs")
data class AlertLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val sender: String,
    val rawTitle: String,
    val rawText: String,
    val spokenText: String,
    val amountRupees: Double?,
    val alertType: AlertType,
    val wasSpoken: Boolean,
    val skipReason: String?,
    val timestamp: Long = System.currentTimeMillis()
)

package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AppCategory {
    UPI,
    MESSAGING,
    BANKING,
    OTHER
}

@Entity(tableName = "allowed_apps")
data class AllowedAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val spokenName: String,
    val category: AppCategory,
    val isEnabled: Boolean,
    val upiOnly: Boolean
)

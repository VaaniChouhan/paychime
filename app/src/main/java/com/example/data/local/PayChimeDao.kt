package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PayChimeDao {

    @Query("SELECT * FROM allowed_apps ORDER BY category ASC, displayName ASC")
    fun observeAllowedApps(): Flow<List<AllowedAppEntity>>

    @Query("SELECT * FROM allowed_apps")
    suspend fun getAllowedAppsOnce(): List<AllowedAppEntity>

    @Query("SELECT * FROM allowed_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getAllowedApp(packageName: String): AllowedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllowedApp(app: AllowedAppEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaultApps(apps: List<AllowedAppEntity>)

    @Query("UPDATE allowed_apps SET isEnabled = :enabled WHERE packageName = :packageName")
    suspend fun setAppEnabled(packageName: String, enabled: Boolean)

    @Query("UPDATE allowed_apps SET upiOnly = :upiOnly WHERE packageName = :packageName")
    suspend fun setAppUpiOnly(packageName: String, upiOnly: Boolean)

    @Query("DELETE FROM allowed_apps WHERE packageName = :packageName")
    suspend fun deleteAllowedApp(packageName: String)

    @Query("SELECT * FROM allowed_contacts ORDER BY name ASC")
    fun observeAllowedContacts(): Flow<List<AllowedContactEntity>>

    @Query("SELECT * FROM allowed_contacts WHERE isEnabled = 1")
    suspend fun getEnabledContactsOnce(): List<AllowedContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(contact: AllowedContactEntity)

    @Query("UPDATE allowed_contacts SET isEnabled = :enabled WHERE id = :id")
    suspend fun setContactEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM allowed_contacts WHERE id = :id")
    suspend fun deleteContact(id: Long)

    @Query("SELECT * FROM alert_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeAlertLogs(): Flow<List<AlertLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlertLog(log: AlertLogEntity)

    @Query("DELETE FROM alert_logs")
    suspend fun clearAlertLogs()
}

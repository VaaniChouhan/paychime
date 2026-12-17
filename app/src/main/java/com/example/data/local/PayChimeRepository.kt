package com.example.data.local

import kotlinx.coroutines.flow.Flow

class PayChimeRepository(
    private val dao: PayChimeDao
) {
    val allowedApps: Flow<List<AllowedAppEntity>> = dao.observeAllowedApps()
    val allowedContacts: Flow<List<AllowedContactEntity>> = dao.observeAllowedContacts()
    val alertLogs: Flow<List<AlertLogEntity>> = dao.observeAlertLogs()

    suspend fun ensureDefaultsSeeded() {
        dao.insertDefaultApps(PayChimeDatabase.DEFAULT_APPS)
    }

    suspend fun getAllowedApp(packageName: String): AllowedAppEntity? =
        dao.getAllowedApp(packageName)

    suspend fun getEnabledContacts(): List<AllowedContactEntity> =
        dao.getEnabledContactsOnce()

    suspend fun setAppEnabled(packageName: String, enabled: Boolean) =
        dao.setAppEnabled(packageName, enabled)

    suspend fun setAppUpiOnly(packageName: String, upiOnly: Boolean) =
        dao.setAppUpiOnly(packageName, upiOnly)

    suspend fun addOrUpdateApp(app: AllowedAppEntity) =
        dao.upsertAllowedApp(app)

    suspend fun deleteApp(packageName: String) =
        dao.deleteAllowedApp(packageName)

    suspend fun addContact(name: String, note: String = "") {
        val cleanName = name.trim()
        if (cleanName.isNotEmpty()) {
            dao.upsertContact(AllowedContactEntity(name = cleanName, note = note.trim()))
        }
    }

    suspend fun setContactEnabled(id: Long, enabled: Boolean) =
        dao.setContactEnabled(id, enabled)

    suspend fun deleteContact(id: Long) =
        dao.deleteContact(id)

    suspend fun logAlert(log: AlertLogEntity) =
        dao.insertAlertLog(log)

    suspend fun clearLogs() =
        dao.clearAlertLogs()
}

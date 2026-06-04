package com.example.data

import kotlinx.coroutines.flow.Flow

class TransferRepository(private val transferDao: TransferDao) {
    val allLogs: Flow<List<TransferLog>> = transferDao.getAllLogs()
    val favoriteDevices: Flow<List<FavoriteDevice>> = transferDao.getFavoriteDevices()

    suspend fun insertLog(log: TransferLog) {
        transferDao.insertLog(log)
    }

    suspend fun clearHistory() {
        transferDao.clearAllLogs()
    }

    suspend fun deleteLog(logId: Long) {
        transferDao.deleteLogById(logId)
    }

    suspend fun addFavorite(device: FavoriteDevice) {
        transferDao.insertFavoriteDevice(device)
    }

    suspend fun removeFavorite(deviceName: String) {
        transferDao.deleteFavoriteDevice(deviceName)
    }
}

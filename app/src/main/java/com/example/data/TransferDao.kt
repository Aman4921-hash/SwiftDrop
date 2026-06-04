package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfer_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<TransferLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: TransferLog)

    @Query("DELETE FROM transfer_logs")
    suspend fun clearAllLogs()

    @Query("DELETE FROM transfer_logs WHERE id = :logId")
    suspend fun deleteLogById(logId: Long)

    @Query("SELECT * FROM favorite_devices ORDER BY addedTimestamp DESC")
    fun getFavoriteDevices(): Flow<List<FavoriteDevice>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteDevice(device: FavoriteDevice)

    @Query("DELETE FROM favorite_devices WHERE deviceName = :deviceName")
    suspend fun deleteFavoriteDevice(deviceName: String)
}

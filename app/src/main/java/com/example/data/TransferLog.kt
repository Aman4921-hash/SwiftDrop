package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transfer_logs")
data class TransferLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val fileSize: Long,
    val direction: String, // "SEND" or "RECEIVE"
    val peerName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val transferDurationMs: Long,
    val averageSpeedMbps: Double,
    val status: String // "COMPLETED" or "FAILED"
)

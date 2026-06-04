package com.example.network

import androidx.compose.runtime.Immutable

sealed interface TransferStatus {
    object Idle : TransferStatus
    data class RequestingApproval(val peerName: String, val isSender: Boolean) : TransferStatus
    data class Transferring(val isSender: Boolean) : TransferStatus
    data class Completed(val message: String) : TransferStatus
    data class Failed(val error: String) : TransferStatus
}

@Immutable
data class TransferSessionState(
    val fileName: String = "",
    val fileSize: Long = 0L,
    val bytesTransferred: Long = 0L,
    val progress: Float = 0f,
    val status: TransferStatus = TransferStatus.Idle,
    val currentSpeedMbps: Double = 0.0,
    val peakSpeedMbps: Double = 0.0,
    val averageSpeedMbps: Double = 0.0,
    val estRemainingSec: Long = 0,
    val latencyMs: Long = 8,
    val wifiSignalStrength: Int = 98, // percentage 0-100
    val storageSpeedMbps: Double = 320.0, // Storage capabilities
    val checksumVerified: Boolean = false,
    val lastSpeeds: List<Float> = emptyList() // points for visual graph
)

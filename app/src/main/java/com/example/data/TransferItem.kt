package com.example.data

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

enum class TransferStatus {
    PENDING,
    CONNECTING,
    IN_PROGRESS,
    SUCCESS,
    FAILED,
    CANCELED
}

enum class TransferDirection {
    SEND,
    RECEIVE
}

@JsonClass(generateAdapter = true)
data class TransferItem(
    val id: String,
    val fileName: String,
    val fileSize: Long,
    val fileType: String, // e.g., "Image", "Video", "APK", "Document", "Audio"
    val checksum: String,
    val direction: TransferDirection,
    val deviceName: String,
    val timestamp: Long,
    var progress: Float = 0f,
    var currentSpeedBytesPerSec: Long = 0,
    var peakSpeedBytesPerSec: Long = 0,
    var averageSpeedBytesPerSec: Long = 0,
    var status: TransferStatus = TransferStatus.PENDING,
    var totalBytesTransferred: Long = 0,
    var errorMessage: String? = null
)

object TransferHistoryManager {
    private const val PREFS_NAME = "swiftdrop_prefs"
    private const val KEY_HISTORY = "transfer_history"
    private const val KEY_USER_DEVICE_NAME = "user_device_name"
    private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
    private const val KEY_AMOLED_MODE = "amoled_mode"

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val historyAdapter = moshi.adapter<List<TransferItem>>(
        Types.newParameterizedType(List::class.java, TransferItem::class.java)
    )

    private val deviceNamesPool = listOf(
        "Silver Falcon", "Nova Tiger", "Quantum Wolf", "Cyber Eagle",
        "Neon Panther", "Solar Phoenix", "Titan Lynx", "Arctic Dragon"
    )

    fun getDeviceName(context: android.content.Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        var name = prefs.getString(KEY_USER_DEVICE_NAME, null)
        if (name == null) {
            name = deviceNamesPool.random()
            prefs.edit().putString(KEY_USER_DEVICE_NAME, name).apply()
        }
        return name
    }

    fun saveDeviceName(context: android.content.Context, name: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_USER_DEVICE_NAME, name).apply()
    }

    fun isOnboardingComplete(context: android.content.Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)
    }

    fun setOnboardingComplete(context: android.content.Context, complete: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, complete).apply()
    }

    fun isAmoledMode(context: android.content.Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AMOLED_MODE, false)
    }

    fun setAmoledMode(context: android.content.Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AMOLED_MODE, enabled).apply()
    }

    fun getHistory(context: android.content.Context): List<TransferItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            historyAdapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveHistory(context: android.content.Context, history: List<TransferItem>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val json = historyAdapter.toJson(history)
        prefs.edit().putString(KEY_HISTORY, json).apply()
    }

    fun addHistoryItem(context: android.content.Context, item: TransferItem) {
        val current = getHistory(context).toMutableList()
        // Remove existing if duplicate ID
        current.removeAll { it.id == item.id }
        current.add(0, item) // newest first
        saveHistory(context, current)
    }

    fun clearHistory(context: android.content.Context) {
        saveHistory(context, emptyList())
    }
}

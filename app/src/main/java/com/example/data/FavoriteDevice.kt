package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_devices")
data class FavoriteDevice(
    @PrimaryKey val deviceName: String,
    val addedTimestamp: Long = System.currentTimeMillis(),
    val isAutoApproved: Boolean = false
)

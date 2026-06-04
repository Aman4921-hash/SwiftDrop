package com.example.network

import java.net.InetAddress

data class PeerDevice(
    val id: String,
    val name: String,
    val hostAddress: InetAddress?,
    val port: Int,
    val isFavorite: Boolean = false
)

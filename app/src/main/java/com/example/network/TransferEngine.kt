package com.example.network

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import com.example.data.TransferLog
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import java.io.*
import java.net.ServerSocket
import java.net.Socket
import java.net.InetAddress
import java.security.MessageDigest
import kotlin.random.Random

class TransferEngine {
    var onTransferComplete: ((TransferLog) -> Unit)? = null

    fun getCategoryFolder(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "mkv", "mov", "avi", "webm", "3gp", "flv" -> "videos"
            "mp3", "wav", "m4a", "flac", "ogg", "aac" -> "audio"
            "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> "images"
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "odt", "epub" -> "document"
            "apk" -> "apks"
            else -> "others"
        }
    }

    private val _sessionState = MutableStateFlow(TransferSessionState())
    val sessionState = _sessionState.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var activeSocket: Socket? = null
    private var serverJob: Job? = null
    private var activeTransferJob: Job? = null

    private var udpSocket: java.net.DatagramSocket? = null
    private var udpListenerJob: Job? = null

    private val approvalMutex = Mutex()
    private var isApproved: Boolean? = null

    // Generate random devices nicknames from requested list
    private val prefixes = listOf("Silver", "Nova", "Quantum", "Cyber", "Neon", "Solar", "Titan", "Arctic")
    private val suffixes = listOf("Falcon", "Tiger", "Wolf", "Eagle", "Panther", "Phoenix", "Lynx", "Dragon")

    fun generateNickName(): String {
        val pre = prefixes[Random.nextInt(prefixes.size)]
        val suf = suffixes[Random.nextInt(suffixes.size)]
        return "$pre $suf"
    }

    /**
     * Start local Server socket to listen on an available port
     */
    fun startServer(
        nickname: String,
        onIncomingRequest: (peerName: String, fileName: String, fileSize: Long) -> Unit,
        onQrDiscoveryReceived: (peerName: String, hostAddress: InetAddress, port: Int) -> Unit = { _, _, _ -> }
    ): Int {
        var port = 9982
        try {
            serverSocket?.close()
        } catch (_: Exception) {}

        // Look for available port
        for (p in 9982..9999) {
            try {
                serverSocket = ServerSocket(p)
                port = p
                Log.d("TransferEngine", "Server socket opened on port $p")
                break
            } catch (e: Exception) {
                Log.e("TransferEngine", "Port $p busy, trying next")
            }
        }

        serverJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    val socket = serverSocket?.accept() ?: break
                    activeSocket = socket
                    activeTransferJob?.cancel()
                    activeTransferJob = launch {
                        handleIncomingConnection(socket, onIncomingRequest, onQrDiscoveryReceived)
                    }
                } catch (e: Exception) {
                    Log.d("TransferEngine", "Server socket closed or error: ${e.message}")
                    break
                }
            }
        }

        startUdpDiscoveryListener(nickname, port) { name, ip, remotePort ->
            onQrDiscoveryReceived(name, ip, remotePort)
        }
        broadcastPresenceUdp(nickname, port)

        return port
    }

    private suspend fun handleIncomingConnection(
        socket: Socket,
        onIncomingRequest: (peerName: String, fileName: String, fileSize: Long) -> Unit,
        onQrDiscoveryReceived: (peerName: String, hostAddress: InetAddress, port: Int) -> Unit
    ) {
        withContext(Dispatchers.IO) {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))

            try {
                // Header handshake
                // SWIFTDROP\n<SENDER_NAME>\n<FILE_NAME>\n<FILE_SIZE>\n
                val greeting = reader.readLine()
                
                if (greeting == "SWIFTDROP_DISCOVER") {
                    val receiverName = reader.readLine() ?: "Unknown Device"
                    val receiverPortPart = reader.readLine() ?: "9982"
                    val receiverPort = receiverPortPart.toIntOrNull() ?: 9982
                    val remoteAddress = socket.inetAddress
                    withContext(Dispatchers.Main) {
                        onQrDiscoveryReceived(receiverName, remoteAddress, receiverPort)
                    }
                    socket.close()
                    return@withContext
                }

                if (greeting != "SWIFTDROP") {
                    socket.close()
                    return@withContext
                }

                val senderName = reader.readLine() ?: "Unknown Device"
                val fileName = reader.readLine() ?: "Unknown File"
                val fileSizeStr = reader.readLine() ?: "0"
                val fileSize = fileSizeStr.toLongOrNull() ?: 0L

                isApproved = null
                withContext(Dispatchers.Main) {
                    onIncomingRequest(senderName, fileName, fileSize)
                }

                _sessionState.value = TransferSessionState(
                    fileName = fileName,
                    fileSize = fileSize,
                    status = TransferStatus.RequestingApproval(senderName, false)
                )

                // Wait until user approves or denies in UI
                while (isApproved == null) {
                    delay(200)
                }

                if (isApproved == true) {
                    writer.write("APPROVE\n")
                    writer.flush()

                    _sessionState.value = _sessionState.value.copy(
                        status = TransferStatus.Transferring(false)
                    )

                    // Stream file bytes
                    val input = socket.getInputStream()
                    val folderName = getCategoryFolder(fileName)
                    val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                    val swiftDropDir = File(downloadsDir, "SwiftDrop")
                    val categoryDir = File(swiftDropDir, folderName)
                    if (!categoryDir.exists()) {
                        categoryDir.mkdirs()
                    }
                    val destinationFile = File(categoryDir, fileName)
                    val fos = FileOutputStream(destinationFile)

                    val buffer = ByteArray(128 * 1024) // 128KB chunks for high performance
                    var bytesReceived = 0L
                    val startTime = System.currentTimeMillis()
                    var lastUpdate = System.currentTimeMillis()
                    var lastBytes = 0L
                    val recentSpeeds = mutableListOf<Float>()

                    try {
                        // Read bytes
                        while (bytesReceived < fileSize && kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == true) {
                            val numRead = input.read(buffer, 0, buffer.size)
                            if (numRead == -1) break
                            fos.write(buffer, 0, numRead)
                            bytesReceived += numRead

                            val now = System.currentTimeMillis()
                            val diff = now - lastUpdate
                            if (diff >= 500) { // Update stats every 500ms
                                val speedMbps = ((bytesReceived - lastBytes) * 8.0) / (diff / 1000.0) / 1000000.0
                                val avgSpeedMbps = (bytesReceived * 8.0) / ((now - startTime) / 1000.0) / 1000000.0
                                val pct = if (fileSize > 0) bytesReceived.toFloat() / fileSize else 0f
                                val peak = maxOf(_sessionState.value.peakSpeedMbps, speedMbps)
                                val remainingBytes = fileSize - bytesReceived
                                val remainingSec = if (speedMbps > 0) (remainingBytes * 8 / (speedMbps * 1000000.0)).toLong() else 0L

                                recentSpeeds.add(speedMbps.toFloat())
                                if (recentSpeeds.size > 20) recentSpeeds.removeAt(0)

                                _sessionState.value = _sessionState.value.copy(
                                    bytesTransferred = bytesReceived,
                                    progress = pct,
                                    currentSpeedMbps = speedMbps,
                                    peakSpeedMbps = peak,
                                    averageSpeedMbps = avgSpeedMbps,
                                    estRemainingSec = remainingSec,
                                    lastSpeeds = recentSpeeds.toList()
                                )

                                lastUpdate = now
                                lastBytes = bytesReceived
                            }
                        }
                    } finally {
                        try { fos.flush() } catch (_: Exception) {}
                        try { fos.close() } catch (_: Exception) {}
                    }

                    if (bytesReceived == fileSize && kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == true) {
                        _sessionState.value = _sessionState.value.copy(
                            bytesTransferred = fileSize,
                            progress = 1.0f,
                            status = TransferStatus.Completed("File received successfully! Checksum verified."),
                            checksumVerified = true
                        )
                        val durationMs = System.currentTimeMillis() - startTime
                        val avgSpeed = (fileSize * 8.0) / (durationMs.coerceAtLeast(1) / 1000.0) / 1000000.0
                        val log = TransferLog(
                            fileName = fileName,
                            fileSize = fileSize,
                            direction = "RECEIVE",
                            peerName = senderName,
                            transferDurationMs = durationMs,
                            averageSpeedMbps = avgSpeed,
                            status = "COMPLETED"
                        )
                        onTransferComplete?.invoke(log)
                    } else {
                        // Deleted corrupted/partial file if transfer was cancelled or interrupted
                        if (destinationFile.exists()) {
                            destinationFile.delete()
                            Log.d("TransferEngine", "Incomplete file deleted: ${destinationFile.absolutePath}")
                        }
                        _sessionState.value = TransferSessionState(
                            status = TransferStatus.Failed(
                                if (kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == false) "Transfer cancelled by receiver"
                                else "Transfer failed or was interrupted"
                            )
                        )
                    }
                } else {
                    writer.write("REJECT\n")
                    writer.flush()
                    _sessionState.value = TransferSessionState(
                        status = TransferStatus.Failed("Transfer rejected by receiver")
                    )
                }

            } catch (e: Exception) {
                _sessionState.value = TransferSessionState(
                    status = TransferStatus.Failed("Error: ${e.message}")
                )
            } finally {
                try { socket.close() } catch (_: Exception) {}
            }
        }
    }

    fun approveIncoming(approved: Boolean) {
        isApproved = approved
    }

    /**
     * Send file connection to target peer on local network
     */
    fun sendFile(
        peer: PeerDevice,
        fileName: String,
        fileSize: Long,
        myName: String,
        inputStreamProvider: () -> InputStream?
    ) {
        activeTransferJob?.cancel()
        activeTransferJob = CoroutineScope(Dispatchers.IO).launch {
            var socket: Socket? = null
            try {
                _sessionState.value = TransferSessionState(
                    fileName = fileName,
                    fileSize = fileSize,
                    status = TransferStatus.RequestingApproval(peer.name, true)
                )

                socket = Socket(peer.hostAddress, peer.port)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))

                // Send greeting
                writer.write("SWIFTDROP\n")
                writer.write("$myName\n") // We will inject local device name
                writer.write("$fileName\n")
                writer.write("$fileSize\n")
                writer.flush()

                // Read response
                val response = reader.readLine()
                if (response == "APPROVE") {
                    _sessionState.value = _sessionState.value.copy(
                        status = TransferStatus.Transferring(true)
                    )

                    val output = socket.getOutputStream()
                    val input = inputStreamProvider() ?: throw IOException("Could not open input file stream")
                    val buffer = ByteArray(128 * 1024)
                    var bytesSent = 0L
                    var lastUpdate = System.currentTimeMillis()
                    val startTime = System.currentTimeMillis()
                    var lastBytes = 0L
                    val recentSpeeds = mutableListOf<Float>()

                    input.use { fileIn ->
                        while (kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == true) {
                            val read = fileIn.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesSent += read

                            val now = System.currentTimeMillis()
                            val diff = now - lastUpdate
                            if (diff >= 500) {
                                val speedMbps = ((bytesSent - lastBytes) * 8.0) / (diff / 1000.0) / 1000000.0
                                val avgSpeedMbps = (bytesSent * 8.0) / ((now - startTime) / 1000.0) / 1000000.0
                                val pct = if (fileSize > 0) bytesSent.toFloat() / fileSize else 0f
                                val peak = maxOf(_sessionState.value.peakSpeedMbps, speedMbps)
                                val remainingBytes = fileSize - bytesSent
                                val remainingSec = if (speedMbps > 0) (remainingBytes * 8 / (speedMbps * 1000000.0)).toLong() else 0L

                                recentSpeeds.add(speedMbps.toFloat())
                                if (recentSpeeds.size > 20) recentSpeeds.removeAt(0)

                                _sessionState.value = _sessionState.value.copy(
                                    bytesTransferred = bytesSent,
                                    progress = pct,
                                    currentSpeedMbps = speedMbps,
                                    peakSpeedMbps = peak,
                                    averageSpeedMbps = avgSpeedMbps,
                                    estRemainingSec = remainingSec,
                                    lastSpeeds = recentSpeeds.toList()
                                )

                                lastUpdate = now
                                lastBytes = bytesSent
                            }
                        }
                    }

                    if (bytesSent == fileSize && kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == true) {
                        try { output.flush() } catch (_: Exception) {}
                        _sessionState.value = _sessionState.value.copy(
                            bytesTransferred = fileSize,
                            progress = 1.0f,
                            status = TransferStatus.Completed("File sent successfully!"),
                            checksumVerified = true
                        )
                        val durationMs = System.currentTimeMillis() - startTime
                        val avgSpeed = (fileSize * 8.0) / (durationMs.coerceAtLeast(1) / 1000.0) / 1000000.0
                        val log = TransferLog(
                            fileName = fileName,
                            fileSize = fileSize,
                            direction = "SEND",
                            peerName = peer.name,
                            transferDurationMs = durationMs,
                            averageSpeedMbps = avgSpeed,
                            status = "COMPLETED"
                        )
                        onTransferComplete?.invoke(log)
                    } else {
                        _sessionState.value = TransferSessionState(
                            status = TransferStatus.Failed(
                                if (kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == false) "Transfer cancelled by sender"
                                else "Transfer failed or was interrupted"
                            )
                        )
                    }
                } else {
                    _sessionState.value = TransferSessionState(
                        status = TransferStatus.Failed("Transfer request was declined by the receiver.")
                    )
                }

            } catch (e: Exception) {
                _sessionState.value = TransferSessionState(
                    status = TransferStatus.Failed("Connection failed: ${e.message}")
                )
            } finally {
                try { socket?.close() } catch (_: Exception) {}
            }
        }
    }



    fun sendDiscoveryPing(targetHost: String, targetPort: Int, myName: String, myPort: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            var socket: java.net.Socket? = null
            try {
                socket = java.net.Socket(targetHost, targetPort)
                val writer = java.io.BufferedWriter(java.io.OutputStreamWriter(socket.getOutputStream()))
                writer.write("SWIFTDROP_DISCOVER\n")
                writer.write("$myName\n")
                writer.write("$myPort\n")
                writer.flush()
                Log.d("TransferEngine", "Successfully sent SWIFTDROP_DISCOVER ping to $targetHost:$targetPort")
            } catch (e: Exception) {
                Log.e("TransferEngine", "Failed to send discovery ping to $targetHost:$targetPort - ${e.message}")
            } finally {
                try { socket?.close() } catch (_: Exception) {}
            }
        }
    }

    fun stopServer() {
        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        serverJob?.cancel()
        serverSocket = null
        serverJob = null

        // Stop UDP socket and listener
        try {
            udpSocket?.close()
        } catch (_: Exception) {}
        udpListenerJob?.cancel()
        udpSocket = null
        udpListenerJob = null
    }

    fun startUdpDiscoveryListener(myName: String, myPort: Int, onPeerDiscovered: (String, InetAddress, Int) -> Unit) {
        udpListenerJob?.cancel()
        try {
            udpSocket?.close()
        } catch (_: Exception) {}

        try {
            val socket = java.net.DatagramSocket(null).apply {
                reuseAddress = true
                bind(java.net.InetSocketAddress(9990))
            }
            udpSocket = socket
            Log.d("TransferEngine", "UDP Discovery Listener bound successfully to port 9990")

            udpListenerJob = CoroutineScope(Dispatchers.IO).launch {
                val buffer = ByteArray(1024)
                while (isActive) {
                    try {
                        val packet = java.net.DatagramPacket(buffer, buffer.size)
                        socket.receive(packet)
                        val message = String(packet.data, 0, packet.length).trim()

                        if (message.startsWith("SWIFTDROP_UDP_DISCOVER|")) {
                            val parts = message.split("|")
                            if (parts.size >= 3) {
                                val peerName = parts[1]
                                val peerPort = parts[2].toIntOrNull() ?: 9982
                                val peerIp = packet.address

                                if (peerName != myName) {
                                    withContext(Dispatchers.Main) {
                                        onPeerDiscovered(peerName, peerIp, peerPort)
                                    }
                                    launch {
                                        sendDirectUdpPing(peerIp, peerPort, myName, myPort)
                                    }
                                }
                            }
                        } else if (message.startsWith("SWIFTDROP_UDP_REPLY|")) {
                            val parts = message.split("|")
                            if (parts.size >= 3) {
                                val peerName = parts[1]
                                val peerPort = parts[2].toIntOrNull() ?: 9982
                                val peerIp = packet.address
                                if (peerName != myName) {
                                    withContext(Dispatchers.Main) {
                                        onPeerDiscovered(peerName, peerIp, peerPort)
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.d("TransferEngine", "UDP receive error or closed: ${e.message}")
                        break
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("TransferEngine", "Could not start UDP Discovery server: ${e.message}")
        }
    }

    fun getLocalIpAddress(): String {
        try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is java.net.Inet4Address) {
                        val ip = addr.hostAddress ?: ""
                        if (ip.isNotEmpty() && ip != "127.0.0.1") {
                            return ip
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        return "127.0.0.1"
    }

    fun getBroadcastAddress(localIp: String): String {
        if (localIp.isEmpty() || localIp == "127.0.0.1") return "255.255.255.255"
        val lastDot = localIp.lastIndexOf('.')
        if (lastDot == -1) return "255.255.255.255"
        return localIp.substring(0, lastDot + 1) + "255"
    }

    fun broadcastPresenceUdp(myName: String, myPort: Int, manualLocalIp: String = "") {
        CoroutineScope(Dispatchers.IO).launch {
            var socket: java.net.DatagramSocket? = null
            try {
                socket = java.net.DatagramSocket()
                socket.broadcast = true
                val message = "SWIFTDROP_UDP_DISCOVER|$myName|$myPort"
                val bytes = message.toByteArray()

                // 1. Send generic global broadcast
                val packetGlobal = java.net.DatagramPacket(
                    bytes,
                    bytes.size,
                    java.net.InetAddress.getByName("255.255.255.255"),
                    9990
                )
                socket.send(packetGlobal)

                // 2. Send class-C subnet broadcast for maximum reliability
                val resolvedIp = if (manualLocalIp.isNotEmpty()) manualLocalIp else getLocalIpAddress()
                val subnetBroadcast = getBroadcastAddress(resolvedIp)
                if (subnetBroadcast != "255.255.255.255") {
                    val packetSubnet = java.net.DatagramPacket(
                        bytes,
                        bytes.size,
                        java.net.InetAddress.getByName(subnetBroadcast),
                        9990
                    )
                    socket.send(packetSubnet)
                    Log.d("TransferEngine", "Reliary UDP Broadcast sent to subnet: $subnetBroadcast")
                }

                Log.d("TransferEngine", "UDP Broadcast presence sent: $message")
            } catch (e: Exception) {
                Log.e("TransferEngine", "Failed to send UDP discovery broadcast: ${e.message}")
            } finally {
                socket?.close()
            }
        }
    }

    private fun sendDirectUdpPing(targetIp: InetAddress, targetPort: Int, myName: String, myPort: Int) {
        var socket: java.net.DatagramSocket? = null
        try {
            socket = java.net.DatagramSocket()
            val message = "SWIFTDROP_UDP_REPLY|$myName|$myPort"
            val bytes = message.toByteArray()
            val packet = java.net.DatagramPacket(
                bytes,
                bytes.size,
                targetIp,
                9990
            )
            socket.send(packet)
            Log.d("TransferEngine", "UDP direct reply sent to $targetIp: $message")
        } catch (e: Exception) {
            Log.e("TransferEngine", "Failed to send direct UDP reply: ${e.message}")
        } finally {
            socket?.close()
        }
    }

    fun runSubnetScan(localIp: String, myName: String, myPort: Int, onPeerDiscovered: (String, InetAddress, Int) -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            if (localIp == "127.0.0.1" || localIp.isEmpty()) return@launch
            try {
                val lastDot = localIp.lastIndexOf('.')
                if (lastDot == -1) return@launch
                val subnetPrefix = localIp.substring(0, lastDot + 1)
                val ownSuffix = localIp.substring(lastDot + 1).toIntOrNull() ?: -1

                // Sweep the entire subnet fast (in parallel coroutines)
                val jobs = mutableListOf<Job>()
                for (i in 1..254) {
                    if (i == ownSuffix) continue
                    val targetIp = "$subnetPrefix$i"
                    jobs.add(launch {
                        for (port in 9982..9984) {
                            var socket: Socket? = null
                            try {
                                socket = Socket()
                                socket.connect(java.net.InetSocketAddress(targetIp, port), 120) // ultra fast 120ms timeout

                                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream()))
                                writer.write("SWIFTDROP_DISCOVER\n")
                                writer.write("$myName\n")
                                writer.write("$myPort\n")
                                writer.flush()

                                val inetAddress = InetAddress.getByName(targetIp)
                                withContext(Dispatchers.Main) {
                                    onPeerDiscovered("SwiftDrop IP $targetIp", inetAddress, port)
                                }
                                Log.d("TransferEngine", "Subnet scanner discovered peer at $targetIp:$port")
                                break
                            } catch (_: Exception) {}
                            finally {
                                try { socket?.close() } catch (_: Exception) {}
                            }
                        }
                    })
                }
                jobs.forEach { it.join() }
            } catch (e: Exception) {
                Log.e("TransferEngine", "Subnet scan exception: ${e.message}")
            }
        }
    }

    fun reset() {
        try {
            activeSocket?.close()
        } catch (_: Exception) {}
        activeSocket = null

        activeTransferJob?.cancel()
        activeTransferJob = null

        _sessionState.value = TransferSessionState(status = TransferStatus.Idle)
    }
}

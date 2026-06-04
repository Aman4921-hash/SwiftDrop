package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.FavoriteDevice
import com.example.data.TransferLog
import com.example.data.TransferRepository
import com.example.network.NsdHelper
import com.example.network.PeerDevice
import com.example.network.TransferEngine
import com.example.network.TransferStatus
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import java.net.InetAddress
import kotlin.random.Random

class SwiftDropViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = TransferRepository(database.transferDao())

    private val transferEngine = TransferEngine()
    private val nsdHelper = NsdHelper(application)

    // User's stateful nickname
    private val _localDeviceName = MutableStateFlow(loadLocalDeviceName())
    val localDeviceName = _localDeviceName.asStateFlow()

    // User's stateful avatar emoji
    private val _localAvatarEmoji = MutableStateFlow(loadLocalAvatarEmoji())
    val localAvatarEmoji = _localAvatarEmoji.asStateFlow()

    private fun loadLocalAvatarEmoji(): String {
        val sp = getApplication<Application>().getSharedPreferences("swiftdrop_prefs", Context.MODE_PRIVATE)
        return sp.getString("avatar_emoji", "⚡") ?: "⚡"
    }

    fun updateLocalAvatarEmoji(emoji: String) {
        val sp = getApplication<Application>().getSharedPreferences("swiftdrop_prefs", Context.MODE_PRIVATE)
        sp.edit().putString("avatar_emoji", emoji).apply()
        _localAvatarEmoji.value = emoji
    }

    // Screen navigation tracking (State-driven for extreme fluid animations)
    private val _currentScreen = MutableStateFlow<String>("home")
    val currentScreen = _currentScreen.asStateFlow()

    fun navigateTo(screen: String) {
        _currentScreen.value = screen
    }

    // Modern glass themes: "CYBERPUNK", "COSMIC", "FOREST", "SUNSET"
    private val _themeMode = MutableStateFlow<String>("CYBERPUNK")
    val themeMode = _themeMode.asStateFlow()

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
    }

    fun cycleTheme() {
        val nextTheme = when (_themeMode.value) {
            "CYBERPUNK" -> "COSMIC"
            "COSMIC" -> "FOREST"
            "FOREST" -> "SUNSET"
            else -> "CYBERPUNK"
        }
        _themeMode.value = nextTheme
    }

    // Nearby discovered peer devices state
    private val _physicalPeers = MutableStateFlow<Map<String, PeerDevice>>(emptyMap())

    // Combine discovered peers and favorite status reactively
    val favoriteDevices = repository.favoriteDevices.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val peerDevices: StateFlow<List<PeerDevice>> = combine(
        _physicalPeers,
        favoriteDevices
    ) { physical, favorites ->
        val favoriteNames = favorites.map { it.deviceName }.toSet()
        val combinedPhysical = physical.values.map { peer ->
            peer.copy(isFavorite = favoriteNames.contains(peer.name))
        }
        combinedPhysical.sortedBy { !it.isFavorite } // Show favorites first
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    // File picker state
    private val _selectedFileName = MutableStateFlow<String>("")
    val selectedFileName = _selectedFileName.asStateFlow()

    private val _selectedFileSize = MutableStateFlow<Long>(0L)
    val selectedFileSize = _selectedFileSize.asStateFlow()

    private var selectedFileUri: Uri? = null

    // Selected multiple files list state
    private val _selectedFiles = MutableStateFlow<List<SelectedFile>>(emptyList())
    val selectedFiles = _selectedFiles.asStateFlow()

    // User's custom profile picture URI / File path state
    private val _localProfileImageUri = MutableStateFlow(loadLocalProfileImageUri())
    val localProfileImageUri = _localProfileImageUri.asStateFlow()

    private fun loadLocalProfileImageUri(): String {
        val sp = getApplication<Application>().getSharedPreferences("swiftdrop_prefs", Context.MODE_PRIVATE)
        return sp.getString("profile_image_uri", "") ?: ""
    }

    fun updateLocalProfileImageUri(uriString: String) {
        val sp = getApplication<Application>().getSharedPreferences("swiftdrop_prefs", Context.MODE_PRIVATE)
        sp.edit().putString("profile_image_uri", uriString).apply()
        _localProfileImageUri.value = uriString
    }

    fun changeProfileImage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            try {
                val profileFile = java.io.File(context.filesDir, "profile_dp.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.FileOutputStream(profileFile).use { output ->
                        input.copyTo(output)
                    }
                }
                _localProfileImageUri.value = profileFile.absolutePath
            } catch (e: Exception) {
                Log.e("SwiftDropVM", "Error saving profile image: ${e.message}", e)
            }
        }
    }

    // Active transfer session states
    val sessionState = transferEngine.sessionState

    // Live Transfer History Database flow
    val transferHistoryLogs = repository.allLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Search query for history
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    val filteredHistory = combine(transferHistoryLogs, _searchQuery) { logs, query ->
        if (query.isEmpty()) logs
        else logs.filter { it.fileName.contains(query, ignoreCase = true) || it.peerName.contains(query, ignoreCase = true) }
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Live Wi-Fi interface details
    private val _wifiSignalLevel = MutableStateFlow(4) // 0 to 4
    val wifiSignalLevel = _wifiSignalLevel.asStateFlow()

    private val _wifiSsid = MutableStateFlow("Local-P2P-Hotspot")
    val wifiSsid = _wifiSsid.asStateFlow()

    private val _serverPort = MutableStateFlow<Int>(9982)
    val serverPort = _serverPort.asStateFlow()

    private val _localIpAddress = MutableStateFlow<String>("127.0.0.1")
    val localIpAddress = _localIpAddress.asStateFlow()

    init {
        transferEngine.onTransferComplete = { log ->
            viewModelScope.launch {
                repository.insertLog(log)
            }
        }
        setupDiscoveryCallbacks()
        startDiscoveryAndServices()
        fetchWifiDetails()
    }

    private fun loadLocalDeviceName(): String {
        val sp = getApplication<Application>().getSharedPreferences("swiftdrop_prefs", Context.MODE_PRIVATE)
        var name = sp.getString("nickname", "") ?: ""
        if (name.isEmpty()) {
            name = transferEngine.generateNickName()
            sp.edit().putString("nickname", name).apply()
        }
        return name
    }

    fun getLocalIpAddress(): String {
        try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val networkInterface = interfaces.nextElement()
                if (!networkInterface.isUp || networkInterface.isLoopback || networkInterface.isVirtual) continue
                val addresses = networkInterface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val address = addresses.nextElement()
                    if (!address.isLoopbackAddress && address is java.net.Inet4Address) {
                        val ip = address.hostAddress ?: ""
                        if (ip.isNotEmpty() && ip != "127.0.0.1") {
                            return ip
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("SwiftDropVM", "Error getting IP", e)
        }
        return "127.0.0.1"
    }

    private fun fetchWifiDetails() {
        try {
            val wm = getApplication<Application>().getSystemService(Context.WIFI_SERVICE) as WifiManager
            val info = wm.connectionInfo
            if (info != null) {
                val ssid = info.ssid.replace("\"", "")
                if (ssid != "<unknown ssid>") {
                    _wifiSsid.value = ssid
                }
                val rssi = info.rssi
                _wifiSignalLevel.value = WifiManager.calculateSignalLevel(rssi, 5)
            }
        } catch (e: Exception) {
            Log.e("SwiftDropVM", "Error reading Wi-Fi status: ${e.message}")
        }
    }

    private fun setupDiscoveryCallbacks() {
        nsdHelper.onDeviceDiscovered = { name, address, port ->
            if (name != _localDeviceName.value) {
                _physicalPeers.update { current ->
                    val updated = current.toMutableMap()
                    updated[name] = PeerDevice(name, name, address, port)
                    updated
                }
            }
        }

        nsdHelper.onDeviceLost = { name ->
            _physicalPeers.update { current ->
                val updated = current.toMutableMap()
                updated.remove(name)
                updated
            }
        }
    }

    /**
     * Start device background Wi-Fi discovery and register local socket server
     */
    fun startDiscoveryAndServices() {
        val name = _localDeviceName.value
        val port = transferEngine.startServer(
            nickname = name,
            onIncomingRequest = { peerName, fileName, fileSize ->
                Log.d("SwiftDropVM", "Handshake received: $fileName from $peerName ($fileSize bytes)")
                _currentScreen.value = "dashboard"
            },
            onQrDiscoveryReceived = { peerName, address, remotePort ->
                Log.d("SwiftDropVM", "QR Discovery Ping received from $peerName ($address:$remotePort)")
                _physicalPeers.update { current ->
                    val updated = current.toMutableMap()
                    updated[peerName] = PeerDevice(peerName, peerName, address, remotePort)
                    updated
                }
            }
        )
        _serverPort.value = port
        _localIpAddress.value = getLocalIpAddress()
        nsdHelper.registerService(name, port)
        nsdHelper.discoverServices()
    }

    /**
     * Active manual discovery reboot to solve emulator / sim-network routing freezes
     */
    fun refreshDiscovery() {
        _physicalPeers.value = emptyMap()
        nsdHelper.stopDiscovery()

        // Broadcast UDP presence to trigger mutual UDP discovery
        transferEngine.broadcastPresenceUdp(_localDeviceName.value, _serverPort.value, _localIpAddress.value)

        // Scan the local class-C subnet for SwiftDrop servers running on 9982..9984
        transferEngine.runSubnetScan(
            localIp = _localIpAddress.value,
            myName = _localDeviceName.value,
            myPort = _serverPort.value
        ) { name, ip, port ->
            _physicalPeers.update { current ->
                val updated = current.toMutableMap()
                updated[name] = PeerDevice(name, name, ip, port)
                updated
            }
        }

        android.widget.Toast.makeText(
            getApplication(),
            "Broadcasting UDP discovery and scanning subnet...",
            android.widget.Toast.LENGTH_SHORT
        ).show()

        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(300)
            nsdHelper.discoverServices()
        }
    }

    /**
     * Connect via QR payload string (e.g. swiftdrop://ip:port/name) or direct host address
     */
    fun connectWithQrPayload(payload: String) {
        val parsedDevice = com.example.network.QrCodeUtility.parseQrCodePayload(payload)
        if (parsedDevice != null) {
            _physicalPeers.update { current ->
                val updated = current.toMutableMap()
                updated[parsedDevice.name] = parsedDevice
                updated
            }
            // Send discovery ping back so they add us too
            transferEngine.sendDiscoveryPing(
                targetHost = parsedDevice.hostAddress?.hostAddress ?: "",
                targetPort = parsedDevice.port,
                myName = _localDeviceName.value,
                myPort = _serverPort.value
            )

            // If file is selected automatically trigger transfer
            if (_selectedFileName.value.isNotEmpty() && selectedFileUri != null) {
                initiateTransfer(parsedDevice)
            } else {
                android.widget.Toast.makeText(
                    getApplication(),
                    "Connected to ${parsedDevice.name}! Select a file to send.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                _currentScreen.value = "home"
            }
        } else {
            // Direct IP entry fallback. Can be formatted as "192.168.1.134" or "192.168.1.134:9983"
            val cleaned = payload.trim()
            val parts = cleaned.split(":")
            val ip = parts[0]
            val port = if (parts.size > 1) parts[1].toIntOrNull() ?: 9982 else 9982

            val ipRegex = """^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$""".toRegex()
            if (ip.matches(ipRegex)) {
                val dName = "Direct IP $ip"
                try {
                    val inetAddress = java.net.InetAddress.getByName(ip)
                    val directDevice = PeerDevice(dName, dName, inetAddress, port)
                    _physicalPeers.update { current ->
                        val updated = current.toMutableMap()
                        updated[directDevice.name] = directDevice
                        updated
                    }
                    transferEngine.sendDiscoveryPing(
                        targetHost = ip,
                        targetPort = port,
                        myName = _localDeviceName.value,
                        myPort = _serverPort.value
                    )
                    
                    if (_selectedFileName.value.isNotEmpty() && selectedFileUri != null) {
                        initiateTransfer(directDevice)
                    } else {
                        android.widget.Toast.makeText(
                            getApplication(),
                            "Connected to direct device on IP $ip:$port! Select a file to send.",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        _currentScreen.value = "home"
                    }
                    return
                } catch (e: Exception) {
                    Log.e("SwiftDropVM", "Error resolving direct IP", e)
                }
            }
            android.widget.Toast.makeText(
                getApplication(),
                "Invalid QR Payload or IP Address format.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    /**
     * Rename the local device representation and re-announce on host network
     */
    fun updateLocalDeviceName(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val sp = getApplication<Application>().getSharedPreferences("swiftdrop_prefs", Context.MODE_PRIVATE)
        sp.edit().putString("nickname", trimmed).apply()
        _localDeviceName.value = trimmed

        // Stop and restart server under the new credentials
        try {
            nsdHelper.unregisterService()
            transferEngine.stopServer()
            viewModelScope.launch(Dispatchers.IO) {
                val port = transferEngine.startServer(
                    nickname = trimmed,
                    onIncomingRequest = { peerName, fileName, fileSize ->
                        _currentScreen.value = "dashboard"
                    },
                    onQrDiscoveryReceived = { peerName, address, remotePort ->
                        Log.d("SwiftDropVM", "QR Discovery Ping received from $peerName ($address:$remotePort)")
                        _physicalPeers.update { current ->
                            val updated = current.toMutableMap()
                            updated[peerName] = PeerDevice(peerName, peerName, address, remotePort)
                            updated
                        }
                    }
                )
                _serverPort.value = port
                _localIpAddress.value = getLocalIpAddress()
                nsdHelper.registerService(trimmed, port)
            }
        } catch (e: Exception) {
            Log.e("SwiftDropVM", "Error re-registering service: ${e.message}")
        }
    }

    fun selectFile(name: String, size: Long) {
        _selectedFileName.value = name
        _selectedFileSize.value = size
        selectedFileUri = null
        _selectedFiles.value = emptyList()
    }

    fun selectRealFile(uri: Uri) {
        _selectedFiles.value = emptyList()
        selectMultipleFiles(listOf(uri))
    }

    fun selectMultipleFiles(uris: List<Uri>) {
        val cr = getApplication<Application>().contentResolver
        val newList = uris.map { uri ->
            var name = "Shared File"
            var size = 0L
            try {
                cr.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIndex != -1) {
                            val retrievedName = cursor.getString(nameIndex)
                            if (retrievedName != null) {
                                name = retrievedName
                            }
                        }
                        if (sizeIndex != -1) size = cursor.getLong(sizeIndex)
                    }
                }
            } catch (e: Exception) {
                Log.e("SwiftDropVM", "Error querying shared URI: ${e.message}")
                // Fallback: extract name from URI path
                uri.path?.let { p ->
                    val lastSlash = p.lastIndexOf('/')
                    if (lastSlash != -1 && lastSlash < p.length - 1) {
                        name = p.substring(lastSlash + 1)
                    }
                }
            }
            SelectedFile(uri = uri, name = name, size = size)
        }
        _selectedFiles.value = _selectedFiles.value + newList
        updateSelectedSummary()
    }

    fun removeSelectedFile(file: SelectedFile) {
        _selectedFiles.value = _selectedFiles.value.filter { it.uri != file.uri }
        updateSelectedSummary()
    }

    fun clearSelectedFiles() {
        _selectedFiles.value = emptyList()
        updateSelectedSummary()
    }

    private fun updateSelectedSummary() {
        val list = _selectedFiles.value
        if (list.isEmpty()) {
            _selectedFileName.value = ""
            _selectedFileSize.value = 0L
            selectedFileUri = null
        } else if (list.size == 1) {
            _selectedFileName.value = list[0].name
            _selectedFileSize.value = list[0].size
            selectedFileUri = list[0].uri
        } else {
            _selectedFileName.value = "${list.size} files ready to drop"
            _selectedFileSize.value = list.sumOf { it.size }
            selectedFileUri = list[0].uri // Keep reference non-null
        }
    }

    /**
     * Taps a peer to start transferring files high-speed.
     */
    fun initiateTransfer(peer: PeerDevice) {
        val files = _selectedFiles.value
        if (files.isEmpty()) {
            android.widget.Toast.makeText(
                getApplication(),
                "Please select local files to transfer first",
                android.widget.Toast.LENGTH_LONG
            ).show()
            return
        }

        val fName: String
        val fSize: Long
        val finalUri: Uri

        if (files.size == 1) {
            fName = files[0].name
            fSize = files[0].size
            finalUri = files[0].uri
        } else {
            // Compress them to a temporary zip file
            val context = getApplication<Application>()
            val cacheDir = context.cacheDir
            val zipFile = java.io.File(cacheDir, "SwiftDrop_Transfer_${System.currentTimeMillis()}.zip")
            
            try {
                java.util.zip.ZipOutputStream(java.io.FileOutputStream(zipFile)).use { zos ->
                    val buffer = ByteArray(128 * 1024)
                    for (file in files) {
                        try {
                            val entry = java.util.zip.ZipEntry(file.name)
                            zos.putNextEntry(entry)
                            context.contentResolver.openInputStream(file.uri)?.use { input ->
                                var len: Int
                                while (input.read(buffer).also { len = it } != -1) {
                                    zos.write(buffer, 0, len)
                                }
                            }
                            zos.closeEntry()
                        } catch (e: Exception) {
                            Log.e("SwiftDropVM", "Error compressing file: ${file.name}", e)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("SwiftDropVM", "Error zipping files", e)
                android.widget.Toast.makeText(context, "Error packaging files", android.widget.Toast.LENGTH_SHORT).show()
                return
            }

            fName = "SwiftDrop_${files.size}_files.zip"
            fSize = zipFile.length()
            finalUri = Uri.fromFile(zipFile)
        }

        _currentScreen.value = "dashboard"

        // Direct client socket send routine
        transferEngine.sendFile(peer, fName, fSize, _localDeviceName.value) {
            try {
                if (finalUri.scheme == "file") {
                    java.io.FileInputStream(java.io.File(finalUri.path!!))
                } else {
                    getApplication<Application>().contentResolver.openInputStream(finalUri)
                }
            } catch (e: Exception) {
                Log.e("SwiftDropVM", "Error opening stream", e)
                null
            }
        }
    }

    fun acceptIncoming() {
        viewModelScope.launch {
            transferEngine.approveIncoming(true)
        }
    }

    fun rejectIncoming() {
        transferEngine.approveIncoming(false)
        _currentScreen.value = "home"
    }

    fun resetSession() {
        transferEngine.reset()
        _currentScreen.value = "home"
    }

    fun toggleFavorite(peer: PeerDevice) {
        viewModelScope.launch {
            if (peer.isFavorite) {
                repository.removeFavorite(peer.name)
            } else {
                repository.addFavorite(FavoriteDevice(peer.name, isAutoApproved = false))
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun deleteReceivedFileAndLog(log: TransferLog) {
        viewModelScope.launch(Dispatchers.IO) {
            val ext = log.fileName.substringAfterLast('.', "").lowercase()
            val category = when (ext) {
                "mp4", "mkv", "mov", "avi", "webm", "3gp", "flv" -> "videos"
                "mp3", "wav", "m4a", "flac", "ogg", "aac" -> "audio"
                "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> "images"
                "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "odt", "epub" -> "document"
                "apk" -> "apks"
                else -> "others"
            }
            val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            val file = java.io.File(downloadsDir, "SwiftDrop/$category/${log.fileName}")
            if (file.exists()) {
                val deleted = file.delete()
                Log.d("SwiftDropVM", "In-app delete of file ${file.name} success=$deleted")
            }
            repository.deleteLog(log.id)
        }
    }

    override fun onCleared() {
        super.onCleared()
        nsdHelper.unregisterService()
        nsdHelper.stopDiscovery()
        transferEngine.stopServer()
    }
}

data class SampleSharedFile(
    val name: String,
    val size: Long,
    val type: String
)

data class SelectedFile(
    val uri: Uri,
    val name: String,
    val size: Long
)

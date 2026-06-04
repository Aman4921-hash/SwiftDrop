package com.example.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import java.net.InetAddress
import kotlinx.coroutines.*

class NsdHelper(context: Context) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null
    
    private val serviceType = "_swiftdrop._tcp."
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    
    // Callbacks
    var onDeviceDiscovered: ((String, InetAddress, Int) -> Unit)? = null
    var onDeviceLost: ((String) -> Unit)? = null

    fun acquireMulticastLock() {
        try {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("SwiftDropMulticastLock")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
                Log.d("NsdHelper", "Multicast lock acquired successfully")
            }
        } catch (e: Exception) {
            Log.e("NsdHelper", "Could not acquire multicast lock: ${e.message}")
        }
    }

    fun releaseMulticastLock() {
        try {
            multicastLock?.let {
                if (it.isHeld) {
                    it.release()
                }
                multicastLock = null
                Log.d("NsdHelper", "Multicast lock released successfully")
            }
        } catch (e: Exception) {
            Log.e("NsdHelper", "Could not release multicast lock: ${e.message}")
        }
    }

    fun registerService(name: String, port: Int) {
        val manager = nsdManager ?: return
        try {
            unregisterService()
            registrationListener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                    Log.d("NsdHelper", "Service registered successfully: ${serviceInfo.serviceName}")
                }
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    Log.e("NsdHelper", "Service registration failed: $errorCode")
                }
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                    Log.d("NsdHelper", "Service unregistered: ${serviceInfo.serviceName}")
                }
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    Log.e("NsdHelper", "Service unregistration failed: $errorCode")
                }
            }

            val serviceInfo = NsdServiceInfo().apply {
                serviceName = name
                setServiceType(serviceType)
                setPort(port)
            }
            manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
        } catch (e: Exception) {
            Log.e("NsdHelper", "Error registering NSD: ${e.message}")
        }
    }

    fun unregisterService() {
        val manager = nsdManager ?: return
        try {
            registrationListener?.let {
                manager.unregisterService(it)
                registrationListener = null
            }
        } catch (e: Exception) {
            Log.e("NsdHelper", "Error unregistering service", e)
        }
    }

    fun discoverServices() {
        val manager = nsdManager ?: return
        try {
            stopDiscovery()
            acquireMulticastLock()
            discoveryListener = object : NsdManager.DiscoveryListener {
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    Log.e("NsdHelper", "Start Discovery Failed: $errorCode")
                    try {
                        manager.stopServiceDiscovery(this)
                    } catch (e: Exception) {
                        Log.e("NsdHelper", "Failed to stop service discovery after start failure: ${e.message}")
                    }
                    releaseMulticastLock()
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    Log.e("NsdHelper", "Stop Discovery Failed: $errorCode")
                }

                override fun onDiscoveryStarted(serviceType: String) {
                    Log.d("NsdHelper", "Discovery started: $serviceType")
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    Log.d("NsdHelper", "Discovery stopped")
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    Log.d("NsdHelper", "Service found: $serviceInfo")
                    if (serviceInfo.serviceType.contains("swiftdrop")) {
                        resolveService(serviceInfo)
                    }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    Log.d("NsdHelper", "Service lost: ${serviceInfo.serviceName}")
                    onDeviceLost?.invoke(serviceInfo.serviceName)
                }
            }
            manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        } catch (e: Exception) {
            Log.e("NsdHelper", "Error starting discovery: ${e.message}")
            releaseMulticastLock()
        }
    }

    private val resolveQueue = java.util.concurrent.ConcurrentLinkedQueue<NsdServiceInfo>()
    private val isResolving = java.util.concurrent.atomic.AtomicBoolean(false)

    private fun resolveService(serviceInfo: NsdServiceInfo) {
        resolveQueue.add(serviceInfo)
        processResolveQueue()
    }

    private fun processResolveQueue() {
        val manager = nsdManager ?: return
        if (isResolving.getAndSet(true)) {
            return
        }

        val nextService = resolveQueue.poll()
        if (nextService == null) {
            isResolving.set(false)
            return
        }

        try {
            manager.resolveService(nextService, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    Log.e("NsdHelper", "Resolve failed: $errorCode for ${serviceInfo.serviceName}")
                    isResolving.set(false)
                    CoroutineScope(Dispatchers.IO).launch {
                        delay(200)
                        processResolveQueue()
                    }
                }

                override fun onServiceResolved(resolvedInfo: NsdServiceInfo) {
                    Log.d("NsdHelper", "Service resolved: ${resolvedInfo.serviceName} at ${resolvedInfo.host}:${resolvedInfo.port}")
                    onDeviceDiscovered?.invoke(resolvedInfo.serviceName, resolvedInfo.host, resolvedInfo.port)
                    isResolving.set(false)
                    CoroutineScope(Dispatchers.IO).launch {
                        delay(100)
                        processResolveQueue()
                    }
                }
            })
        } catch (e: Exception) {
            Log.e("NsdHelper", "Error resolving service: ${e.message}")
            isResolving.set(false)
            processResolveQueue()
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager ?: return
        try {
            discoveryListener?.let {
                manager.stopServiceDiscovery(it)
                discoveryListener = null
            }
        } catch (e: Exception) {
            Log.e("NsdHelper", "Error stopping discovery", e)
        } finally {
            releaseMulticastLock()
        }
    }
}

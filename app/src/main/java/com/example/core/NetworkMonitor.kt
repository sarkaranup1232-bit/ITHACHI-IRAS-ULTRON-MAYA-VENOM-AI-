package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real-time Android network connectivity monitor using [ConnectivityManager.NetworkCallback].
 * Tracks online/offline status transitions so the HUD can immediately alert via voice & SFX
 * when internet connectivity drops or recovers.
 */
class NetworkMonitor(context: Context) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _isOnline = MutableStateFlow(checkCurrentlyOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _connectionLabel = MutableStateFlow(resolveConnectionLabel())
    val connectionLabel: StateFlow<String> = _connectionLabel.asStateFlow()

    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
            _connectionLabel.value = resolveConnectionLabel()
        }

        override fun onLost(network: Network) {
            val stillOnline = checkCurrentlyOnline()
            _isOnline.value = stillOnline
            _connectionLabel.value = if (stillOnline) resolveConnectionLabel() else "OFFLINE"
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val hasNet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            _isOnline.value = hasNet
            _connectionLabel.value = resolveConnectionLabel()
        }
    }

    fun start() {
        if (registered) return
        val manager = cm ?: return
        runCatching {
            manager.registerDefaultNetworkCallback(callback)
            registered = true
        }
    }

    fun stop() {
        if (!registered) return
        val manager = cm ?: return
        runCatching { manager.unregisterNetworkCallback(callback) }
        registered = false
    }

    private fun checkCurrentlyOnline(): Boolean {
        val manager = cm ?: return false
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun resolveConnectionLabel(): String {
        val manager = cm ?: return "OFFLINE"
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return "OFFLINE"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WI-FI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "MOBILE"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "LAN"
            else -> "ONLINE"
        }
    }
}

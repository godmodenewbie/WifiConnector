// File: app/src/main/java/com/jinom/wificonnector/WifiConnectionMonitor.kt

package com.jinom.wificonnector

import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager // <-- TAMBAHKAN IMPORT INI
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

sealed class WifiConnectionState {
    object Initial : WifiConnectionState()
    object NotConnected : WifiConnectionState()
    data class Connected(val ssid: String) : WifiConnectionState()
    object Disconnected : WifiConnectionState()
    object PermissionOrLocationDisabled : WifiConnectionState()
}


class WifiConnectionMonitor(private val context: Context) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    // TAMBAHAN: Dapatkan WifiManager untuk cara yang lebih aman
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private val _connectionState =
        MutableStateFlow<WifiConnectionState>(WifiConnectionState.Initial)
    val connectionState: StateFlow<WifiConnectionState> = _connectionState

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            super.onAvailable(network)
            updateConnectionState()
        }

        override fun onLost(network: Network) {
            super.onLost(network)
            _connectionState.value = WifiConnectionState.Disconnected
            updateConnectionState()
        }
    }

    fun start() {
        updateConnectionState()
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
    }

    fun stop() {
        connectivityManager.unregisterNetworkCallback(networkCallback)
    }

    fun updateConnectionState() {
        // ... (Blok pengecekan izin dan lokasi tidak perlu diubah) ...
        val fineLocationPermission = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        )
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val isLocationEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            locationManager.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            val mode = android.provider.Settings.Secure.getInt(
                context.contentResolver,
                android.provider.Settings.Secure.LOCATION_MODE,
                android.provider.Settings.Secure.LOCATION_MODE_OFF
            )
            mode != android.provider.Settings.Secure.LOCATION_MODE_OFF
        }
        if (fineLocationPermission != PackageManager.PERMISSION_GRANTED || !isLocationEnabled) {
            _connectionState.value = WifiConnectionState.PermissionOrLocationDisabled
            Log.d("WifiDebug", "Masalah Izin atau Lokasi: Izin=${fineLocationPermission == PackageManager.PERMISSION_GRANTED}, Lokasi Aktif=${isLocationEnabled}")
            return
        }

        // ======================= PERUBAHAN UTAMA DIMULAI DI SINI =======================
        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)

        if (activeNetwork != null && capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            // Gunakan WifiManager yang lebih stabil untuk mendapatkan info koneksi
            @Suppress("DEPRECATION")
            val wifiInfo = wifiManager.connectionInfo
            val ssid = wifiInfo?.ssid?.replace("\"", "") // Hapus tanda kutip

            if (ssid != null && ssid != "<unknown ssid>") {
                _connectionState.value = WifiConnectionState.Connected(ssid)
                Log.d("WifiDebug", "Sukses! SSID ditemukan: $ssid")
            } else {
                _connectionState.value = WifiConnectionState.NotConnected
                Log.d("WifiDebug", "Terhubung ke Wi-Fi, tapi gagal mendapatkan nama SSID.")
            }
        } else {
            _connectionState.value = WifiConnectionState.NotConnected
            Log.d("WifiDebug", "Jaringan aktif bukan Wi-Fi atau tidak ada jaringan aktif.")
        }
        // ======================== PERUBAHAN UTAMA SELESAI =========================
    }
}
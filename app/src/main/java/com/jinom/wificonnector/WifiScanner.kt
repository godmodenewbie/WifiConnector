package com.jinom.wificonnector

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class WifiScanner(private val context: Context) {

    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    fun getScanResults(): Flow<List<ScanResult>> = callbackFlow {
        // BroadcastReceiver akan mendengarkan ketika hasil pemindaian sudah tersedia
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                    val success = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
                    } else {
                        // Di versi lama, kita asumsikan selalu berhasil jika receiver dipanggil
                        true
                    }

                    if (success) {
                        // Kirim hasil pemindaian yang berhasil ke Flow
                        trySend(wifiManager.scanResults)
                    }
                }
            }
        }

        // Daftarkan receiver untuk mendengarkan hasil pemindaian
        val intentFilter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        context.registerReceiver(receiver, intentFilter)

        // Mulai pemindaian awal
        startScan()

        // Ketika Flow ini ditutup/dibatalkan, unregister receiver untuk mencegah memory leak
        awaitClose {
            context.unregisterReceiver(receiver)
        }
    }

    fun startScan(): Boolean {
        // Memulai pemindaian Wi-Fi. Mengembalikan true jika berhasil dimulai.
        return wifiManager.startScan()
    }
}

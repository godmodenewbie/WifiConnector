package com.jinom.wificonnector

import android.Manifest
import android.content.Intent
import android.net.ConnectivityManager
import android.net.wifi.WifiManager // <- PASTIKAN IMPORT INI ADA
import android.net.wifi.WifiNetworkSuggestion // <- IMPORT BARU
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.jinom.wificonnector.databinding.ActivityMainBinding
import kotlinx.coroutines.launch
import android.content.Context
import android.content.pm.PackageManager

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var ssidAdapter: SsidAdapter
    private lateinit var wifiConnectionMonitor: WifiConnectionMonitor
    private lateinit var wifiScanner: WifiScanner
    private lateinit var wifiManager: WifiManager // <- UBAH: Dari ConnectivityManager ke WifiManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // UBAH: Kita butuh WifiManager untuk suggestion
        wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

        ssidAdapter = SsidAdapter(this::onSsidClicked)
        binding.rvWifiList.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = ssidAdapter
        }

        // Inisialisasi komponen kita
        wifiConnectionMonitor = WifiConnectionMonitor(this)
        wifiScanner = WifiScanner(this)

        requestPermissions()

        // --- ALUR 1 & 2 (Tidak ada perubahan di sini) ---
        lifecycleScope.launch {
            wifiConnectionMonitor.connectionState.collect { state ->
                when (state) {
                    is WifiConnectionState.Connected -> {
                        binding.tvConnectionStatus.text = "Terhubung ke: ${state.ssid}"
                    }
                    is WifiConnectionState.NotConnected -> {
                        binding.tvConnectionStatus.text = "Tidak ada koneksi Wi-Fi"
                    }
                    is WifiConnectionState.PermissionOrLocationDisabled -> {
                        binding.tvConnectionStatus.text = "Aktifkan Izin & Layanan Lokasi"
                    }
                    else -> {
                        binding.tvConnectionStatus.text = "Memeriksa status..."
                    }
                }
            }
        }

        lifecycleScope.launch {
            wifiScanner.getScanResults().collect { results ->
                Log.d("WifiScannerDebug", "Ditemukan ${results.size} jaringan")
                ssidAdapter.updateScanResults(results)
            }
        }

        binding.btnTurnOnWifi.setOnClickListener {
            Toast.makeText(this, "Memindai ulang jaringan...", Toast.LENGTH_SHORT).show()
            wifiScanner.startScan()
        }
        binding.btnTurnOnWifi.text = "Pindai Ulang Jaringan Wi-Fi"
    }

    override fun onResume() {
        super.onResume()
        wifiConnectionMonitor.start()
    }

    override fun onPause() {
        super.onPause()
        wifiConnectionMonitor.stop()
    }

    // =====================================================================//
    // =================== PERUBAHAN UTAMA DIMULAI DI SINI ===================//
    // =====================================================================//

    private fun onSsidClicked(ssid: String) {
        // Tampilkan dialog untuk meminta password.
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_password, null)
        val etPassword = dialogView.findViewById<EditText>(R.id.etPassword)

        AlertDialog.Builder(this)
            .setTitle("Simpan Jaringan $ssid")
            .setView(dialogView)
            .setMessage("Jaringan akan disimpan ke ponsel Anda.")
            .setPositiveButton("Simpan") { dialog, _ ->
                val password = etPassword.text.toString()
                if (password.isNotEmpty()) {
                    // Panggil fungsi baru untuk menyarankan jaringan
                    suggestWifiNetwork(ssid, password)
                } else {
                    Toast.makeText(this, "Password tidak boleh kosong", Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
            }
            .setNegativeButton("Batal") { dialog, _ ->
                dialog.cancel()
            }
            .show()
    }

    /**
     * Fungsi baru untuk menyarankan jaringan Wi-Fi ke sistem menggunakan Suggestion API.
     * Ini adalah cara yang benar untuk meminta sistem menyimpan jaringan secara permanen.
     */
    private fun suggestWifiNetwork(ssid: String, password: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {

            // --- LANGKAH 1: Buat saran baru dengan prioritas ---
            val suggestionBuilder = WifiNetworkSuggestion.Builder()
                .setSsid(ssid)
                .setWpa2Passphrase(password)
                .setIsAppInteractionRequired(false) // false berarti sistem bisa auto-connect

            // --- LANGKAH 2: (DARI ARTIKEL) Atur prioritas. Angka lebih tinggi lebih penting.
            // Ambil prioritas tertinggi dari jaringan tersimpan dan tambahkan 1.
            // Cek apakah izin lokasi sudah diberikan SEBELUM mengakses configuredNetworks
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                val maxPriority = wifiManager.configuredNetworks.maxOfOrNull { it.priority } ?: 0
                suggestionBuilder.setPriority(maxPriority + 1)
            } else {
                // Jika izin tidak ada, kita tidak bisa mendapatkan prioritas. Gunakan saja nilai default.
                // Ini lebih baik daripada membuat aplikasi crash.
                suggestionBuilder.setPriority(1)
                Toast.makeText(this, "Izin lokasi tidak ada, menggunakan prioritas default.", Toast.LENGTH_SHORT).show()
            }
            Toast.makeText(this, "Membuka Pengaturan Wi-Fi...", Toast.LENGTH_SHORT).show()
            val intent = Intent(Settings.ACTION_WIFI_SETTINGS)
            startActivity(intent)
            val suggestion = suggestionBuilder.build()
            val suggestions = listOf(suggestion)

            // --- LANGKAH 3: (DEBUGGING) Hapus saran lama dari aplikasi ini sebelum menambahkan yang baru ---
            // Ini mencegah saran "macet" dan memastikan saran baru selalu dipertimbangkan.
            wifiManager.removeNetworkSuggestions(suggestions)
            Log.d("WifiSuggestion", "Saran lama (jika ada) untuk SSID '$ssid' telah dihapus.")

            // --- LANGKAH 4: Tambahkan saran yang baru ---
            val status = wifiManager.addNetworkSuggestions(suggestions)

            if (status != WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
                // Gagal menambahkan saran, coba cek logcat untuk detail error code.
                Log.e("WifiSuggestion", "Gagal menyarankan jaringan. Kode status: $status")
                Toast.makeText(this, "Gagal menyarankan jaringan (Kode: $status)", Toast.LENGTH_SHORT).show()
            } else {
                // Berhasil, dialog sistem SEHARUSNYA muncul sekarang.
                Log.d("WifiSuggestion", "Berhasil menyarankan jaringan. Menunggu dialog sistem.")
                Toast.makeText(this, "Berhasil menyarankan jaringan. Periksa notifikasi atau dialog.", Toast.LENGTH_LONG).show()

                // (OPSIONAL) Redirect ke pengaturan untuk konfirmasi visual
                // val intent = Intent(Settings.ACTION_WIFI_SETTINGS)
                // startActivity(intent)
            }

        } else {
            // Untuk Android versi lama, API ini tidak tersedia.
            Toast.makeText(this, "Fitur ini hanya tersedia di Android 10 ke atas.", Toast.LENGTH_LONG).show()
        }
    }

    // Fungsi connectToWifi sekarang sudah tidak relevan dan bisa dihapus untuk kebersihan kode.
    // private fun connectToWifi(...) { ... }


    // --- Bagian Izin (Tidak ada perubahan) ---
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        if (!fineLocationGranted) {
            Toast.makeText(this, "Izin Lokasi dibutuhkan untuk menampilkan SSID.", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestPermissions() {
        requestPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
    }

}

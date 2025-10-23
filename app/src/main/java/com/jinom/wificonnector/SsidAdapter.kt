package com.jinom.wificonnector

import android.net.wifi.ScanResult // FIX 1: Menambahkan import yang benar
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class SsidAdapter(private val onSsidClicked: (String) -> Unit) :
    RecyclerView.Adapter<SsidAdapter.SsidViewHolder>() {

    // Hanya butuh satu sumber data: daftar hasil pindaian
    private var scanResults: List<ScanResult> = emptyList()

    // ViewHolder tidak perlu diubah, sudah benar
    inner class SsidViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val ssidTextView: TextView = view.findViewById(android.R.id.text1)

        fun bind(ssid: String) {
            ssidTextView.text = ssid
            itemView.setOnClickListener {
                onSsidClicked(ssid)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SsidViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(android.R.layout.simple_list_item_1, parent, false)
        return SsidViewHolder(view)
    }

    override fun onBindViewHolder(holder: SsidViewHolder, position: Int) {
        // Ambil satu hasil pindaian dari daftar
        val result = scanResults[position]
        // FIX 2: Menggunakan properti SSID dari objek 'result'
        // Beberapa perangkat mungkin mengembalikan null untuk SSID, jadi kita beri nilai default
        holder.bind(result.SSID ?: "SSID Tersembunyi")
    }

    override fun getItemCount(): Int {
        // Ukuran item adalah jumlah hasil pindaian
        return scanResults.size
    }

    // FIX 5: Menghapus fungsi updateSsid yang tidak relevan lagi

    // FIX 3 & 4: Memperbaiki tipe parameter dan logika di dalam fungsi ini
    fun updateScanResults(newResults: List<ScanResult>) {
        // Filter untuk membuang SSID yang kosong dan duplikat, lalu urutkan
        this.scanResults = newResults
            .filter { !it.SSID.isNullOrEmpty() }
            .distinctBy { it.SSID }
            .sortedByDescending { it.level } // Urutkan berdasarkan kekuatan sinyal (opsional, tapi bagus)

        // Memberi tahu RecyclerView untuk menggambar ulang seluruh datanya
        notifyDataSetChanged()
    }
}

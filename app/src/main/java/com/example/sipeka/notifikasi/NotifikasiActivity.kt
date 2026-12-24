package com.example.sipeka.notifikasi

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.sipeka.R
import com.example.sipeka.TampilanHelper
import com.example.sipeka.data.AntrianOffline
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.Format
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.data.api.PesanError
import com.example.sipeka.databinding.ActivityNotifikasiBinding
import com.example.sipeka.databinding.ItemNotifikasiBinding
import com.example.sipeka.panen.AntrianOfflineActivity
import com.example.sipeka.riwayat.DetailTransaksiActivity
import com.example.sipeka.validasi.DetailValidasiActivity
import kotlinx.coroutines.launch

/**
 * Halaman Notifikasi (Grand Design – Beranda).
 * Pemberitahuan disusun dari data yang ada: antrian offline, panen yang menunggu validasi,
 * dan pembayaran terbaru. Setiap baris bisa diketuk untuk membuka halaman terkait.
 */
class NotifikasiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNotifikasiBinding

    private data class Notif(
        val ikon: Int, val warnaLatar: Int, val judul: String, val isi: String, val waktu: String,
        val perluTindakan: Boolean, val buka: () -> Unit
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotifikasiBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_notifikasi)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    override fun onResume() {
        super.onResume()
        tampilkan()
        muatDariServer()
    }

    private fun muatDariServer() {
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                RepositoriPanen.muat()
                tampilkan()
            } catch (e: Exception) {
                Toast.makeText(this@NotifikasiActivity, getString(R.string.gagal_memuat, PesanError.dari(e)), Toast.LENGTH_LONG).show()
            } finally {
                binding.progress.visibility = View.GONE
            }
        }
    }

    private fun susunNotifikasi(): List<Notif> {
        val daftar = mutableListOf<Notif>()

        // 1. Antrian offline (data belum terkirim ke server)
        val antrian = AntrianOffline.jumlah(this)
        if (antrian > 0) {
            daftar += Notif(
                R.drawable.ic_pending_actions, R.drawable.bg_ikon_jingga,
                getString(R.string.notif_antrian_judul, antrian), getString(R.string.notif_antrian_isi),
                getString(R.string.notif_sekarang), true
            ) { startActivity(Intent(this, AntrianOfflineActivity::class.java)) }
        }

        // 2. Panen yang menunggu validasi pembayaran
        RepositoriPanen.menungguValidasi().forEach { data ->
            daftar += Notif(
                R.drawable.ic_fact_check, R.drawable.bg_ikon_maroon,
                getString(R.string.notif_menunggu_judul, data.pemanen),
                getString(R.string.notif_menunggu_isi, Format.kg(data.beratKg), Format.rupiah(data.premi.total)),
                getString(R.string.notif_panen_tgl, data.tanggal), true
            ) { startActivity(DetailValidasiActivity.intent(this, data.id)) }
        }

        // 3. Pembayaran terbaru (5 terakhir yang sudah dibayar)
        RepositoriPanen.semua()
            .filter { it.status == DataPanen.STATUS_DIBAYAR }
            .sortedByDescending { it.id }
            .take(5)
            .forEach { data ->
                daftar += Notif(
                    R.drawable.ic_check_circle, R.drawable.bg_ikon_hijau,
                    getString(R.string.notif_dibayar_judul, data.pemanen),
                    getString(R.string.notif_dibayar_isi, Format.rupiah(data.premi.total), data.metodeBayar ?: getString(R.string.metode_tunai)),
                    data.dibayarAt?.let { getString(R.string.notif_waktu_bayar, it) } ?: getString(R.string.notif_panen_tgl, data.tanggal),
                    false
                ) { startActivity(DetailTransaksiActivity.intent(this, data.id)) }
            }
        return daftar
    }

    private fun tampilkan() {
        val daftar = susunNotifikasi()
        binding.tvRingkasNotif.text = getString(R.string.notif_ringkas, daftar.size, daftar.count { it.perluTindakan })
        binding.tvKosong.visibility = if (daftar.isEmpty()) View.VISIBLE else View.GONE

        binding.containerNotif.removeAllViews()
        daftar.forEach { n ->
            val item = ItemNotifikasiBinding.inflate(layoutInflater, binding.containerNotif, false)
            item.ivIkon.setImageResource(n.ikon)
            item.ivIkon.setBackgroundResource(n.warnaLatar)
            item.tvJudul.text = n.judul
            item.tvIsi.text = n.isi
            item.tvWaktu.text = n.waktu
            item.tvWaktu.setTextColor(
                ContextCompat.getColor(this, if (n.perluTindakan) R.color.jingga_brondolan else R.color.hijau_sinkron)
            )
            item.root.setOnClickListener { n.buka() }
            binding.containerNotif.addView(item.root)
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}

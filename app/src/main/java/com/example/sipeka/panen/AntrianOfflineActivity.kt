package com.example.sipeka.panen

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.sipeka.R
import com.example.sipeka.TampilanHelper
import com.example.sipeka.data.AntrianOffline
import com.example.sipeka.data.Format
import com.example.sipeka.databinding.ActivityAntrianOfflineBinding
import com.example.sipeka.databinding.ItemAntrianBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/**
 * Halaman Antrian Sinkron Offline (Grand Design – Panen · Antrian sinkron offline).
 * Menampilkan data panen yang tersimpan di HP karena belum ada sinyal,
 * lalu mengirimnya ke Supabase lewat tombol "Sinkronkan sekarang".
 */
class AntrianOfflineActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAntrianOfflineBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAntrianOfflineBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_antrian)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        binding.btnSinkron.setOnClickListener { sinkronkan() }
        tampilkan()
    }

    private fun tampilkan() {
        val daftar = AntrianOffline.semua(this)
        binding.tvInfoAntrian.text = getString(
            R.string.antrian_info, daftar.size, Format.rupiah(daftar.sumOf { it.input.premiTotal })
        )
        binding.tvKosong.visibility = if (daftar.isEmpty()) View.VISIBLE else View.GONE
        binding.btnSinkron.isEnabled = daftar.isNotEmpty()

        binding.containerAntrian.removeAllViews()
        daftar.forEach { item ->
            val row = ItemAntrianBinding.inflate(layoutInflater, binding.containerAntrian, false)
            row.tvInisial.text = Format.inisial(item.namaPemanen)
            row.tvNama.text = item.namaPemanen
            row.tvDetail.text = getString(
                R.string.antrian_detail, item.tanggal, Format.kg(item.input.beratKg), item.dibuatPada
            )
            row.tvPremi.text = Format.rupiah(item.input.premiTotal)
            row.btnHapusItem.setOnClickListener { konfirmasiHapus(item) }
            binding.containerAntrian.addView(row.root)
        }
    }

    private fun sinkronkan() {
        binding.btnSinkron.isEnabled = false
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            val (berhasil, error) = AntrianOffline.sinkronkan(this@AntrianOfflineActivity)   // POST /panen per data
            binding.progress.visibility = View.GONE
            val pesan = if (error == null) getString(R.string.antrian_hasil, berhasil)
            else getString(R.string.antrian_sebagian_gagal, berhasil, error)
            Toast.makeText(this@AntrianOfflineActivity, pesan, Toast.LENGTH_LONG).show()
            tampilkan()
        }
    }

    private fun konfirmasiHapus(item: AntrianOffline.Item) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.hapus)
            .setMessage(getString(R.string.antrian_hapus_tanya, item.namaPemanen))
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(R.string.hapus) { _, _ ->
                AntrianOffline.hapus(this, item.idLokal)
                tampilkan()
            }
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}

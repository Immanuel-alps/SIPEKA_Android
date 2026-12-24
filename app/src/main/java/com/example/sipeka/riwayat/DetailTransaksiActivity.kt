package com.example.sipeka.riwayat

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.sipeka.R
import com.example.sipeka.TampilanHelper
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.data.api.PesanError
import com.example.sipeka.databinding.ActivityDetailTransaksiBinding
import com.example.sipeka.slip.AksiSlip
import com.example.sipeka.ui.DetailPanen
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/**
 * Halaman Detail Transaksi (Grand Design – Riwayat · Detail transaksi).
 * Menggantikan dialog aksi di Riwayat: semua informasi satu data panen dalam satu halaman
 * (rincian, premi, metode bayar, tanda tangan, bukti transfer, foto timbangan)
 * + aksi Buat slip PDF, Ubah (UPDATE), dan Hapus (DELETE).
 */
class DetailTransaksiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailTransaksiBinding
    private lateinit var data: DataPanen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailTransaksiBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_detail_transaksi)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        data = RepositoriPanen.cari(intent.getIntExtra(EXTRA_ID, -1)) ?: run {
            Toast.makeText(this, R.string.data_tidak_ditemukan, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        tampilkan()

        binding.btnSlip.setOnClickListener { AksiSlip.tawarkan(this, data) }
        binding.btnUbah.setOnClickListener {
            // Riwayat yang membuka tab Panen dalam mode Ubah
            setResult(RESULT_OK, Intent().putExtra(EXTRA_UBAH_ID, data.id))
            finish()
        }
        binding.btnHapus.setOnClickListener { konfirmasiHapus() }
    }

    private fun tampilkan() {
        DetailPanen.isi(binding.root, data)
        val dibayar = data.status == DataPanen.STATUS_DIBAYAR

        // bagian pembayaran
        binding.tvMetode.text = if (dibayar) data.metodeBayar ?: getString(R.string.metode_tunai) else getString(R.string.dt_belum)
        binding.tvWaktu.text = data.dibayarAt ?: getString(R.string.dt_belum)
        DetailPanen.tampilkanGambar(binding.ivTtd, data.tandaTangan)
        val adaBukti = DetailPanen.tampilkanGambar(binding.ivBuktiTransfer, data.buktiTransfer)
        binding.tvTanpaBuktiTransfer.visibility = if (adaBukti) View.GONE else View.VISIBLE

        // aksi sesuai status: slip hanya untuk Dibayar, ubah hanya untuk Menunggu
        binding.btnSlip.isEnabled = dibayar
        binding.btnUbah.isEnabled = !dibayar
    }

    private fun konfirmasiHapus() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.hapus)
            .setMessage(getString(R.string.konfirmasi_hapus_panen, data.pemanen, data.tanggal))
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(R.string.hapus) { _, _ ->
                binding.progress.visibility = View.VISIBLE
                lifecycleScope.launch {
                    try {
                        RepositoriPanen.hapus(data.id)                               // DELETE /panen?id=eq.<id>
                        Toast.makeText(this@DetailTransaksiActivity, getString(R.string.panen_terhapus, data.pemanen), Toast.LENGTH_SHORT).show()
                        setResult(RESULT_OK)
                        finish()
                    } catch (e: Exception) {
                        Toast.makeText(this@DetailTransaksiActivity, PesanError.dari(e), Toast.LENGTH_LONG).show()
                    } finally {
                        binding.progress.visibility = View.GONE
                    }
                }
            }
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        const val EXTRA_ID = "id_panen"
        const val EXTRA_UBAH_ID = "ubah_id"
        fun intent(context: Context, idPanen: Int) =
            Intent(context, DetailTransaksiActivity::class.java).putExtra(EXTRA_ID, idPanen)
    }
}

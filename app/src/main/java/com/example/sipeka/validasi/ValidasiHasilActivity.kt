package com.example.sipeka.validasi

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.sipeka.R
import com.example.sipeka.TampilanHelper
import com.example.sipeka.data.Format
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.databinding.ActivityValidasiHasilBinding
import com.example.sipeka.slip.AksiSlip

/**
 * Halaman Validasi Berhasil / Gagal (Grand Design – Validasi · Validasi berhasil / gagal).
 * Berhasil → ringkasan pembayaran + tombol buat slip premi PDF.
 * Gagal    → alasan error + tombol coba lagi (kembali ke halaman Bukti Pembayaran).
 */
class ValidasiHasilActivity : AppCompatActivity() {

    private lateinit var binding: ActivityValidasiHasilBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityValidasiHasilBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_hasil_validasi)

        val berhasil = intent.getBooleanExtra(EXTRA_BERHASIL, false)
        val data = RepositoriPanen.cari(intent.getIntExtra(EXTRA_ID, -1))

        // ringkasan pembayaran
        if (data != null) {
            binding.tvPemanen.text = data.pemanen
            binding.tvTanggal.text = data.tanggal
            binding.tvMetode.text = if (berhasil) data.metodeBayar ?: getString(R.string.metode_tunai) else getString(R.string.dt_belum)
            binding.tvWaktu.text = if (berhasil) data.dibayarAt ?: getString(R.string.dt_belum) else getString(R.string.dt_belum)
            binding.tvTotal.text = Format.rupiah(data.premi.total)
        } else {
            binding.kartuRingkasan.visibility = View.GONE
        }

        if (berhasil) {
            binding.ivIkonHasil.setImageResource(R.drawable.ic_check_circle)
            binding.ivIkonHasil.setBackgroundResource(R.drawable.bg_lingkaran_hijau)
            binding.ivIkonHasil.setColorFilter(ContextCompat.getColor(this, R.color.hijau_sinkron))
            binding.tvJudulHasil.text = getString(R.string.vh_berhasil_judul)
            binding.tvPesanHasil.text = getString(R.string.vh_berhasil_pesan, data?.pemanen ?: "")
            binding.btnUtama.text = getString(R.string.vh_buat_slip)
            binding.btnUtama.setOnClickListener { data?.let { AksiSlip.tawarkan(this, it) } }
            binding.btnKedua.setOnClickListener { finish() }                     // kembali ke tab Validasi
        } else {
            binding.ivIkonHasil.setImageResource(R.drawable.ic_error)
            binding.ivIkonHasil.setBackgroundResource(R.drawable.bg_lingkaran_jingga)
            binding.ivIkonHasil.setColorFilter(ContextCompat.getColor(this, R.color.jingga_brondolan))
            binding.tvJudulHasil.text = getString(R.string.vh_gagal_judul)
            binding.tvPesanHasil.text = getString(R.string.vh_gagal_pesan, intent.getStringExtra(EXTRA_PESAN).orEmpty())
            binding.btnUtama.text = getString(R.string.vh_coba_lagi)
            binding.btnUtama.setIconResource(R.drawable.ic_history)
            binding.btnUtama.setOnClickListener { finish() }                     // kembali ke Bukti Pembayaran
            binding.btnKedua.visibility = View.GONE
        }
    }

    companion object {
        private const val EXTRA_ID = "id_panen"
        private const val EXTRA_BERHASIL = "berhasil"
        private const val EXTRA_PESAN = "pesan"

        fun intentBerhasil(context: Context, idPanen: Int) =
            Intent(context, ValidasiHasilActivity::class.java)
                .putExtra(EXTRA_ID, idPanen).putExtra(EXTRA_BERHASIL, true)

        fun intentGagal(context: Context, idPanen: Int, pesan: String) =
            Intent(context, ValidasiHasilActivity::class.java)
                .putExtra(EXTRA_ID, idPanen).putExtra(EXTRA_BERHASIL, false).putExtra(EXTRA_PESAN, pesan)
    }
}

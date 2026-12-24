package com.example.sipeka.validasi

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.sipeka.R
import com.example.sipeka.TampilanHelper
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.databinding.ActivityDetailValidasiBinding
import com.example.sipeka.ui.DetailPanen

/**
 * Halaman Detail Validasi (Grand Design – Validasi · Detail validasi).
 * Rincian lengkap satu data yang menunggu pembayaran: info panen, perhitungan premi,
 * foto bukti timbangan. Tombol "Lanjut ke pembayaran" membuka halaman Bukti Pembayaran.
 */
class DetailValidasiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailValidasiBinding

    // hasil dari halaman Bukti Pembayaran: kalau validasi berhasil, halaman ini ikut ditutup
    private val unggahLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) finish()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailValidasiBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_detail_validasi)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val data = RepositoriPanen.cari(intent.getIntExtra(EXTRA_ID, -1))
        if (data == null) {
            Toast.makeText(this, R.string.data_tidak_ditemukan, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        DetailPanen.isi(binding.root, data)

        // data yang sudah dibayar tidak bisa divalidasi ulang
        binding.btnLanjut.isEnabled = data.status == DataPanen.STATUS_MENUNGGU
        binding.btnLanjut.setOnClickListener {
            unggahLauncher.launch(UnggahBuktiActivity.intent(this, data.id))
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        const val EXTRA_ID = "id_panen"
        fun intent(context: Context, idPanen: Int) =
            Intent(context, DetailValidasiActivity::class.java).putExtra(EXTRA_ID, idPanen)
    }
}

package com.example.sipeka.panen

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.sipeka.R
import com.example.sipeka.TampilanHelper
import com.example.sipeka.data.AntrianOffline
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.Format
import com.example.sipeka.data.KalkulatorPremi
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.data.api.PesanError
import com.example.sipeka.databinding.ActivityTinjauPanenBinding
import com.example.sipeka.ui.DetailPanen
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Halaman Tinjau & Simpan (Grand Design – Input · tinjau & simpan).
 * Admin mengecek ulang input panen + premi sebelum dikirim ke Supabase.
 * Kalau tidak ada sinyal, data bisa disimpan ke Antrian Offline (Offline-First).
 */
class TinjauPanenActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTinjauPanenBinding

    private val idEdit by lazy { intent.getIntExtra(EXTRA_ID_EDIT, -1).takeIf { it > 0 } }
    private val pemanenId by lazy { intent.getIntExtra(EXTRA_PEMANEN_ID, 0) }
    private val namaPemanen by lazy { intent.getStringExtra(EXTRA_PEMANEN).orEmpty() }
    private val blok by lazy { intent.getStringExtra(EXTRA_BLOK).orEmpty() }
    private val tanggal by lazy { intent.getStringExtra(EXTRA_TANGGAL).orEmpty() }
    private val berat by lazy { intent.getIntExtra(EXTRA_BERAT, 0) }
    private val grade by lazy { intent.getStringExtra(EXTRA_GRADE) ?: "C" }
    private val lahanSulit by lazy { intent.getBooleanExtra(EXTRA_LAHAN_SULIT, false) }
    private val mentah by lazy { intent.getIntExtra(EXTRA_MENTAH, 0) }
    private val foto by lazy { intent.getStringExtra(EXTRA_FOTO) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTinjauPanenBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_tinjau)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // data sementara (belum punya id dari server) hanya untuk ditampilkan
        val draf = DataPanen(
            0, pemanenId, namaPemanen, blok, tanggal, berat, grade, lahanSulit, mentah,
            KalkulatorPremi.hitung(berat, lahanSulit, grade, mentah), fotoBukti = foto
        )
        DetailPanen.isi(
            binding.root, draf,
            subjudul = getString(if (idEdit == null) R.string.tinjau_subjudul_baru else R.string.tinjau_subjudul_ubah),
            status = getString(R.string.tinjau_status)
        )

        binding.btnSimpanServer.setOnClickListener { simpanKeServer() }
        // antrian offline hanya untuk data baru (perubahan data harus langsung ke server)
        binding.btnSimpanOffline.visibility = if (idEdit == null) View.VISIBLE else View.GONE
        binding.btnSimpanOffline.setOnClickListener { simpanOffline() }
    }

    private fun simpanKeServer() {
        binding.btnSimpanServer.isEnabled = false
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val id = idEdit
                if (id == null) {
                    val data = RepositoriPanen.tambah(                                   // POST /panen
                        pemanenId, blok, tanggal, berat, grade, lahanSulit, mentah, foto
                    )
                    Toast.makeText(
                        this@TinjauPanenActivity,
                        getString(R.string.panen_tersimpan, data.pemanen, Format.rupiah(data.premi.total)),
                        Toast.LENGTH_LONG
                    ).show()
                    selesai(TUJUAN_VALIDASI)
                } else {
                    val data = RepositoriPanen.ubah(                                     // PATCH /panen?id=eq.<id>
                        id, pemanenId, blok, tanggal, berat, grade, lahanSulit, mentah, foto ?: ""
                    )
                    Toast.makeText(this@TinjauPanenActivity, getString(R.string.panen_diubah, data.pemanen), Toast.LENGTH_LONG).show()
                    selesai(TUJUAN_RIWAYAT)
                }
            } catch (e: Exception) {
                if (e is IOException && idEdit == null) {
                    // tidak ada koneksi → tawarkan simpan ke antrian offline
                    MaterialAlertDialogBuilder(this@TinjauPanenActivity)
                        .setTitle(R.string.judul_error)
                        .setMessage(R.string.tinjau_offline_tanya)
                        .setNegativeButton(R.string.batal, null)
                        .setPositiveButton(R.string.tinjau_simpan_offline) { _, _ -> simpanOffline() }
                        .show()
                } else {
                    MaterialAlertDialogBuilder(this@TinjauPanenActivity)
                        .setTitle(R.string.judul_error)
                        .setMessage(getString(R.string.error_server, PesanError.dari(e)))
                        .setPositiveButton(R.string.ok, null)
                        .show()
                }
            } finally {
                binding.btnSimpanServer.isEnabled = true
                binding.progress.visibility = View.GONE
            }
        }
    }

    private fun simpanOffline() {
        val waktu = SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("id-ID")).format(Date())
        AntrianOffline.tambah(
            this, AntrianOffline.Item(
                System.currentTimeMillis(), namaPemanen, tanggal, waktu,
                RepositoriPanen.inputUntukAntrian(pemanenId, blok, tanggal, berat, grade, lahanSulit, mentah, foto)
            )
        )
        Toast.makeText(this, getString(R.string.tinjau_tersimpan_offline, namaPemanen), Toast.LENGTH_LONG).show()
        selesai(TUJUAN_ANTRIAN)
    }

    /** kembali ke Input Panen + kabari tab mana yang perlu dibuka */
    private fun selesai(tujuan: String) {
        setResult(RESULT_OK, Intent().putExtra(EXTRA_TUJUAN, tujuan))
        finish()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()   // kembali ke form untuk mengubah lagi
        return true
    }

    companion object {
        const val EXTRA_ID_EDIT = "id_edit"
        const val EXTRA_PEMANEN_ID = "pemanen_id"
        const val EXTRA_PEMANEN = "pemanen"
        const val EXTRA_BLOK = "blok"
        const val EXTRA_TANGGAL = "tanggal"
        const val EXTRA_BERAT = "berat"
        const val EXTRA_GRADE = "grade"
        const val EXTRA_LAHAN_SULIT = "lahan_sulit"
        const val EXTRA_MENTAH = "mentah"
        const val EXTRA_FOTO = "foto"
        const val EXTRA_TUJUAN = "tujuan"
        const val TUJUAN_VALIDASI = "validasi"
        const val TUJUAN_RIWAYAT = "riwayat"
        const val TUJUAN_ANTRIAN = "antrian"

        fun intent(
            context: Context, idEdit: Int?, pemanenId: Int, pemanen: String, blok: String, tanggal: String,
            berat: Int, grade: String, lahanSulit: Boolean, mentah: Int, foto: String?
        ) = Intent(context, TinjauPanenActivity::class.java)
            .putExtra(EXTRA_ID_EDIT, idEdit ?: -1)
            .putExtra(EXTRA_PEMANEN_ID, pemanenId)
            .putExtra(EXTRA_PEMANEN, pemanen)
            .putExtra(EXTRA_BLOK, blok)
            .putExtra(EXTRA_TANGGAL, tanggal)
            .putExtra(EXTRA_BERAT, berat)
            .putExtra(EXTRA_GRADE, grade)
            .putExtra(EXTRA_LAHAN_SULIT, lahanSulit)
            .putExtra(EXTRA_MENTAH, mentah)
            .putExtra(EXTRA_FOTO, foto)
    }
}

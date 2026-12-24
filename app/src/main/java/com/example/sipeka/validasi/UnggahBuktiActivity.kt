package com.example.sipeka.validasi

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.sipeka.R
import com.example.sipeka.TampilanHelper
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.Format
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.data.api.PesanError
import com.example.sipeka.databinding.ActivityUnggahBuktiBinding
import com.example.sipeka.databinding.DialogTandaTanganBinding
import com.example.sipeka.kamera.Galeri
import com.example.sipeka.ttd.PenyimpananTtd
import com.example.sipeka.ui.DetailPanen
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/**
 * Halaman Bukti Pembayaran / Unggah Bukti Transfer (Grand Design – Validasi · Unggah bukti transfer).
 * 1. Pilih metode bayar: Tunai atau Transfer
 * 2. Transfer → wajib unggah foto bukti (galeri / kamera)
 * 3. Tanda tangan pemanen (fitur Pertemuan 11, dipindah dari ValidasiFragment)
 * 4. PATCH status Dibayar → buka halaman Validasi Berhasil / Gagal
 */
class UnggahBuktiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUnggahBuktiBinding
    private lateinit var data: DataPanen

    private var buktiUri: Uri? = null
    private var fotoBaruUri: Uri? = null

    private val galeriLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                // izin baca dipertahankan agar foto tetap bisa dibuka dari Detail Transaksi
                runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                buktiUri = uri
                tampilkanBukti()
            }
        }

    private val kameraLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = fotoBaruUri ?: return@registerForActivityResult
            fotoBaruUri = null
            if (result.resultCode == RESULT_OK) {
                buktiUri = uri
                tampilkanBukti()
            } else {
                Galeri.hapus(this, uri)
            }
        }

    private val izinKameraLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { diizinkan ->
            if (diizinkan) bukaKamera()
            else Toast.makeText(this, R.string.izin_kamera_ditolak, Toast.LENGTH_SHORT).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUnggahBuktiBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_unggah_bukti)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        data = RepositoriPanen.cari(intent.getIntExtra(EXTRA_ID, -1)) ?: run {
            Toast.makeText(this, R.string.data_tidak_ditemukan, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        DetailPanen.isi(binding.root, data)

        binding.toggleMetode.addOnButtonCheckedListener { _, _, _ -> aturKartuBukti() }
        aturKartuBukti()

        binding.btnGaleri.setOnClickListener {
            galeriLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.btnKamera.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                bukaKamera()
            } else {
                izinKameraLauncher.launch(Manifest.permission.CAMERA)
            }
        }
        binding.btnTandaTangan.setOnClickListener {
            if (metode() == DataPanen.METODE_TRANSFER && buktiUri == null) {
                Toast.makeText(this, R.string.ub_bukti_wajib, Toast.LENGTH_SHORT).show()
            } else {
                mintaTandaTangan()
            }
        }
    }

    private fun metode(): String =
        if (binding.toggleMetode.checkedButtonId == R.id.btnTransfer) DataPanen.METODE_TRANSFER else DataPanen.METODE_TUNAI

    /** kartu bukti hanya muncul untuk metode Transfer */
    private fun aturKartuBukti() {
        binding.kartuBukti.visibility = if (metode() == DataPanen.METODE_TRANSFER) View.VISIBLE else View.GONE
    }

    private fun bukaKamera() {
        val uri = Galeri.buatUriFoto(this)
        fotoBaruUri = uri
        kameraLauncher.launch(Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, uri))
    }

    private fun tampilkanBukti() {
        DetailPanen.tampilkanGambar(binding.ivBukti, buktiUri?.toString())
    }

    // ================= Tanda tangan pemanen (fitur tambahan Pertemuan 11) =================

    private fun mintaTandaTangan() {
        val dialogBinding = DialogTandaTanganBinding.inflate(layoutInflater)
        dialogBinding.tvInfoTtd.text = getString(
            R.string.ttd_info_metode, data.pemanen, Format.rupiah(data.premi.total), metode().lowercase()
        )

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.ttd_judul)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(R.string.ttd_simpan, null) // listener dipasang setelah show()
            .create()

        dialogBinding.tandaTangan.onBerubah = { kosong ->
            dialogBinding.tvPetunjukTtd.visibility = if (kosong) View.VISIBLE else View.GONE
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = !kosong
        }
        dialogBinding.btnUlangi.setOnClickListener { dialogBinding.tandaTangan.hapus() }

        dialog.show()
        val tombolSimpan = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        tombolSimpan.isEnabled = false
        tombolSimpan.setOnClickListener {
            if (dialogBinding.tandaTangan.kosong()) return@setOnClickListener
            val path = PenyimpananTtd.simpan(this, dialogBinding.tandaTangan.ambilBitmap(), data.id)
            dialog.dismiss()
            simpanValidasi(path)
        }
    }

    private fun simpanValidasi(pathTtd: String) {
        binding.btnTandaTangan.isEnabled = false
        binding.progress.visibility = View.VISIBLE
        val bukti = if (metode() == DataPanen.METODE_TRANSFER) buktiUri?.toString() else null
        lifecycleScope.launch {
            try {
                RepositoriPanen.validasi(data.id, pathTtd, metode(), bukti)       // PATCH /panen?id=eq.<id>
                startActivity(ValidasiHasilActivity.intentBerhasil(this@UnggahBuktiActivity, data.id))
                setResult(RESULT_OK)
                finish()
            } catch (e: Exception) {
                // tetap di halaman ini supaya admin bisa mencoba lagi
                startActivity(ValidasiHasilActivity.intentGagal(this@UnggahBuktiActivity, data.id, PesanError.dari(e)))
            } finally {
                binding.btnTandaTangan.isEnabled = true
                binding.progress.visibility = View.GONE
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        const val EXTRA_ID = "id_panen"
        fun intent(context: Context, idPanen: Int) =
            Intent(context, UnggahBuktiActivity::class.java).putExtra(EXTRA_ID, idPanen)
    }
}

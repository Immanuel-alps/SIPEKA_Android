package com.example.sipeka.pemanen

import android.os.Bundle
import android.view.View
import android.widget.SimpleAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.drawToBitmap
import androidx.lifecycle.lifecycleScope
import com.example.sipeka.R
import com.example.sipeka.TampilanHelper
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.Format
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.data.RepositoriPemanen
import com.example.sipeka.data.api.PesanError
import com.example.sipeka.data.model.PemanenModel
import com.example.sipeka.databinding.ActivityDataPemanenBinding
import com.example.sipeka.databinding.BottomSheetPemanenBinding
import com.example.sipeka.databinding.DialogFormPemanenBinding
import com.example.sipeka.databinding.DialogKartuQrBinding
import com.example.sipeka.kamera.Galeri
import com.example.sipeka.qr.KodeQr
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/**
 * Pertemuan 11 – SimpleAdapter: halaman Data Pemanen.
 * Pertemuan 13 – CRUD tabel sipeka.pemanen di Supabase:
 *   CREATE : tombol "Tambah pemanen"
 *   READ   : daftar pemanen (ListView + SimpleAdapter)
 *   UPDATE : ketuk pemanen → Bottom Sheet → Ubah
 *   DELETE : ketuk pemanen → Bottom Sheet → Hapus
 * Pertemuan 14 – Generate QR Code (ZXing): ketuk pemanen → Kartu QR, bisa disimpan ke Galeri
 *
 * Sumber: https://developer.android.com/reference/android/widget/SimpleAdapter,
 *         modul Pertemuan 12 (Supabase REST API & Retrofit)
 */
class DataPemanenActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDataPemanenBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDataPemanenBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        // Toolbar + tombol back
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_data_pemanen)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // CREATE
        binding.fabTambah.setOnClickListener { tampilkanForm(null) }

        muatData()
    }

    // ================= READ =================

    /** Ambil data pemanen & panen dari Supabase, lalu tampilkan */
    private fun muatData() {
        jalankan {
            RepositoriPemanen.muat()
            RepositoriPanen.muat()   // untuk rekap jumlah panen & premi tiap pemanen
            tampilkanDaftarPemanen()
        }
    }

    private fun tampilkanDaftarPemanen() {
        val daftarPemanen = RepositoriPemanen.semua()
        val semuaPanen = RepositoriPanen.semua()

        // 1. Siapkan data: satu Map (key → teks) untuk setiap baris
        val daftarBaris = daftarPemanen.map { pemanen ->
            val panenPemanen = semuaPanen.filter { it.pemanenId == pemanen.id }
            val menunggu = panenPemanen.count { it.status == DataPanen.STATUS_MENUNGGU }
            mapOf(
                KEY_INISIAL to Format.inisial(pemanen.nama),
                KEY_NAMA to pemanen.nama,
                KEY_DETAIL to getString(
                    R.string.detail_pemanen_lengkap,
                    pemanen.noHp ?: "-",
                    pemanen.blokUtama ?: "-",
                    panenPemanen.size,
                    Format.kg(panenPemanen.sumOf { it.beratKg })
                ),
                KEY_PREMI to Format.rupiah(panenPemanen.sumOf { it.premi.total }),
                KEY_STATUS to when {
                    !pemanen.aktif -> getString(R.string.status_nonaktif)
                    panenPemanen.isEmpty() -> getString(R.string.status_belum_panen)
                    menunggu > 0 -> getString(R.string.status_ada_menunggu, menunggu)
                    else -> getString(R.string.status_lunas)
                }
            )
        }

        // 2. SimpleAdapter memetakan key pada Map (from) ke id TextView di item_pemanen.xml (to)
        val from = arrayOf(KEY_INISIAL, KEY_NAMA, KEY_DETAIL, KEY_PREMI, KEY_STATUS)
        val to = intArrayOf(R.id.tvInisial, R.id.tvNama, R.id.tvDetail, R.id.tvPremi, R.id.tvStatus)
        val adapter = SimpleAdapter(this, daftarBaris, R.layout.item_pemanen, from, to)

        // 3. Pasang adapter ke ListView
        binding.listPemanen.adapter = adapter

        binding.tvRingkasan.text = getString(
            R.string.ringkasan_pemanen,
            daftarPemanen.size,
            Format.rupiah(RepositoriPanen.totalPremi())
        )

        // 4. Baris diketuk → rincian + tombol Ubah / Hapus
        binding.listPemanen.setOnItemClickListener { _, _, posisi, _ ->
            tampilkanRincian(daftarPemanen[posisi])
        }
    }

    // ================= BOTTOM SHEET: rincian + aksi pemanen =================
    // Sumber: https://developer.android.com/reference/com/google/android/material/bottomsheet/BottomSheetDialog

    private fun tampilkanRincian(pemanen: PemanenModel) {
        val panenPemanen = RepositoriPanen.semua().filter { it.pemanenId == pemanen.id }
        val dibayar = panenPemanen.filter { it.status == DataPanen.STATUS_DIBAYAR }.sumOf { it.premi.total }
        val menunggu = panenPemanen.filter { it.status == DataPanen.STATUS_MENUNGGU }.sumOf { it.premi.total }

        // 1. Inflate layout bottom_sheet_pemanen.xml lalu isi datanya
        val sheet = BottomSheetPemanenBinding.inflate(layoutInflater)
        sheet.tvInisial.text = Format.inisial(pemanen.nama)
        sheet.tvNama.text = pemanen.nama
        sheet.tvInfo.text = getString(R.string.info_kartu_qr, pemanen.blokUtama ?: "-", pemanen.noHp ?: "-")
        sheet.tvStatus.text = getString(if (pemanen.aktif) R.string.status_aktif else R.string.status_nonaktif)
        sheet.tvStatus.setBackgroundResource(if (pemanen.aktif) R.drawable.bg_pill_hijau else R.drawable.bg_pill_kuning)
        sheet.tvRincian.text = getString(
            R.string.rincian_pemanen,
            panenPemanen.size,
            Format.kg(panenPemanen.sumOf { it.beratKg }),
            Format.rupiah(dibayar),
            Format.rupiah(menunggu)
        )

        // 2. BottomSheetDialog muncul dari bawah layar
        val dialog = BottomSheetDialog(this)
        dialog.setContentView(sheet.root)

        // 3. Aksi: tutup sheet dulu, lalu jalankan
        sheet.btnKartuQr.setOnClickListener { dialog.dismiss(); tampilkanKartuQr(pemanen) } // Pertemuan 14
        sheet.btnUbah.setOnClickListener { dialog.dismiss(); tampilkanForm(pemanen) }       // UPDATE
        sheet.btnHapus.setOnClickListener { dialog.dismiss(); konfirmasiHapus(pemanen) }    // DELETE
        dialog.show()
    }

    // ================= Pertemuan 14: GENERATE QR CODE =================

    /** Kartu QR berisi SIPEKA-PMN:<id> → di-scan saat Input Panen */
    private fun tampilkanKartuQr(pemanen: PemanenModel) {
        val kartu = DialogKartuQrBinding.inflate(layoutInflater)
        val isiQr = KodeQr.isiKartuPemanen(pemanen.id)

        kartu.tvNamaKartu.text = pemanen.nama
        kartu.tvInfoKartu.text = getString(R.string.info_kartu_qr, pemanen.blokUtama ?: "-", pemanen.noHp ?: "-")
        kartu.ivQrCode.setImageBitmap(KodeQr.buat(isiQr))        // ZXing: teks → bitmap QR
        kartu.tvKodeKartu.text = isiQr

        MaterialAlertDialogBuilder(this)
            .setView(kartu.root)
            .setPositiveButton(R.string.simpan_ke_galeri) { _, _ ->
                // seluruh kartu (bukan hanya QR) dijadikan gambar lalu disimpan ke Pictures/SIPEKA
                val gambar = kartu.kartu.drawToBitmap()
                runCatching { Galeri.simpanBitmap(this, gambar, "kartu_qr_${pemanen.id}_${pemanen.nama.replace(' ', '_')}") }
                    .onSuccess { Toast.makeText(this, getString(R.string.kartu_tersimpan, pemanen.nama), Toast.LENGTH_LONG).show() }
                    .onFailure { Toast.makeText(this, it.message, Toast.LENGTH_LONG).show() }
            }
            .setNegativeButton(R.string.tutup, null)
            .show()
    }

    // ================= CREATE & UPDATE =================

    /** pemanen = null → form tambah, selain itu → form ubah */
    private fun tampilkanForm(pemanen: PemanenModel?) {
        val form = DialogFormPemanenBinding.inflate(layoutInflater)
        form.actBlokUtama.setSimpleItems(RepositoriPanen.daftarBlok.toTypedArray())
        form.switchAktif.visibility = if (pemanen == null) View.GONE else View.VISIBLE
        if (pemanen != null) {
            form.etNamaPemanen.setText(pemanen.nama)
            form.etNoHp.setText(pemanen.noHp)
            form.actBlokUtama.setText(pemanen.blokUtama, false)
            form.switchAktif.isChecked = pemanen.aktif
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (pemanen == null) R.string.tambah_pemanen else R.string.ubah_pemanen)
            .setView(form.root)
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(R.string.simpan, null) // listener dipasang setelah show() agar dialog tidak langsung tertutup
            .show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val nama = form.etNamaPemanen.text.toString().trim()
            val noHp = form.etNoHp.text.toString().trim().ifEmpty { null }
            val blok = form.actBlokUtama.text.toString().ifEmpty { null }
            if (nama.isEmpty()) {
                form.tilNamaPemanen.error = getString(R.string.error_nama_kosong)
                return@setOnClickListener
            }

            jalankan {
                if (pemanen == null) {
                    RepositoriPemanen.tambah(nama, noHp, blok)                                    // POST
                } else {
                    RepositoriPemanen.ubah(pemanen.id, nama, noHp, blok, form.switchAktif.isChecked) // PATCH
                }
                dialog.dismiss()
                Toast.makeText(this, getString(R.string.pemanen_tersimpan, nama), Toast.LENGTH_SHORT).show()
                tampilkanDaftarPemanen()
            }
        }
    }

    // ================= DELETE =================

    private fun konfirmasiHapus(pemanen: PemanenModel) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.hapus)
            .setMessage(getString(R.string.konfirmasi_hapus_pemanen, pemanen.nama))
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(R.string.hapus) { _, _ ->
                jalankan {
                    RepositoriPemanen.hapus(pemanen.id)                                           // DELETE
                    Toast.makeText(this, getString(R.string.pemanen_terhapus, pemanen.nama), Toast.LENGTH_SHORT).show()
                    tampilkanDaftarPemanen()
                }
            }
            .show()
    }

    /** Menjalankan request Supabase di coroutine + menampilkan loading & pesan error */
    private fun jalankan(aksi: suspend () -> Unit) {
        lifecycleScope.launch {
            binding.progress.visibility = View.VISIBLE
            try {
                aksi()
            } catch (e: Exception) {
                MaterialAlertDialogBuilder(this@DataPemanenActivity)
                    .setTitle(R.string.judul_error)
                    .setMessage(PesanError.dari(e))
                    .setPositiveButton(R.string.ok, null)
                    .show()
            } finally {
                binding.progress.visibility = View.GONE
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        private const val KEY_INISIAL = "inisial"
        private const val KEY_NAMA = "nama"
        private const val KEY_DETAIL = "detail"
        private const val KEY_PREMI = "premi"
        private const val KEY_STATUS = "status"
    }
}

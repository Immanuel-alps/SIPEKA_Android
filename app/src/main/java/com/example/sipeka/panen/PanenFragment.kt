package com.example.sipeka.panen

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.sipeka.kamera.Galeri
import com.example.sipeka.qr.ScanQrActivity
import androidx.lifecycle.lifecycleScope
import com.example.sipeka.data.RepositoriPemanen
import com.example.sipeka.data.api.PesanError
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.example.sipeka.BaseActivity
import com.example.sipeka.R
import com.example.sipeka.data.Format
import com.example.sipeka.data.HasilPremi
import com.example.sipeka.data.KalkulatorPremi
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.databinding.FragmentPanenBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Halaman Input Panen: form hasil panen + estimasi premi otomatis.
 * Pertemuan 13: data disimpan ke tabel sipeka.panen (Supabase)
 *   - mode Tambah (CREATE) : dibuka dari tab Panen
 *   - mode Ubah   (UPDATE) : dibuka dari Riwayat (argumen id panen)
 * Pertemuan 14:
 *   - Scan QR kartu pemanen (ScanQrActivity: CameraX + ML Kit) → pemanen & blok terisi otomatis
 *   - Camera Capture: foto bukti timbangan disimpan ke Galeri, Uri-nya ikut disimpan ke kolom foto_path
 */
class PanenFragment : Fragment() {

    /** null = mode Tambah, selain itu = id data panen yang sedang diubah */
    private val idEdit: Int? by lazy {
        arguments?.getInt(ARG_ID_EDIT, -1)?.takeIf { it > 0 }
    }

    private var _binding: FragmentPanenBinding? = null
    private val binding get() = _binding!!

    private val lokal = Locale.forLanguageTag("id-ID")
    private val formatTanggal = SimpleDateFormat("dd MMM yyyy", lokal)
    private val kalender = Calendar.getInstance()

    // ================= Pertemuan 14: launcher kamera & scan =================

    /** Uri foto bukti saat ini (null = belum ada foto) */
    private var fotoUri: Uri? = null
    /** Uri yang sedang diisi kamera; baru dipakai kalau hasilnya RESULT_OK */
    private var fotoBaruUri: Uri? = null
    /** aksi yang menunggu izin kamera: ambil foto atau scan QR */
    private var aksiSetelahIzin: (() -> Unit)? = null

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = fotoBaruUri ?: return@registerForActivityResult
            fotoBaruUri = null
            if (result.resultCode == Activity.RESULT_OK) {
                fotoUri = uri
                tampilkanFoto()
            } else {
                Galeri.hapus(requireContext(), uri)   // kamera dibatalkan → buang file kosong
            }
        }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { diizinkan ->
            if (diizinkan) {
                aksiSetelahIzin?.invoke()
            } else {
                Toast.makeText(context, R.string.izin_kamera_ditolak, Toast.LENGTH_SHORT).show()
            }
            aksiSetelahIzin = null
        }

    /** Hasil dari ScanQrActivity: id pemanen yang terbaca dari kartu QR */
    private val scanLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val id = result.data?.getIntExtra(ScanQrActivity.EXTRA_ID_PEMANEN, -1) ?: -1
            if (result.resultCode != Activity.RESULT_OK || id <= 0) return@registerForActivityResult
            val pemanen = RepositoriPemanen.semua().find { it.id == id } ?: return@registerForActivityResult
            binding.tilPemanen.error = null
            binding.actPemanen.setText(pemanen.nama, false)
            pemanen.blokUtama?.takeIf { it in RepositoriPanen.daftarBlok }?.let { binding.actBlok.setText(it, false) }
            Toast.makeText(requireContext(), getString(R.string.qr_pemanen_dipilih, pemanen.nama), Toast.LENGTH_SHORT).show()
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPanenBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(if (idEdit == null) R.string.judul_panen else R.string.judul_ubah_panen)
        }

        aturDropdown()
        aturTanggal()
        muatPemanen()

        // setiap input berubah → hitung ulang estimasi premi
        binding.etBerat.doAfterTextChanged { hitungPremi() }
        binding.etMentah.doAfterTextChanged { hitungPremi() }
        binding.actGrade.setOnItemClickListener { _, _, _, _ -> hitungPremi() }
        binding.toggleLahan.addOnButtonCheckedListener { _, _, _ -> hitungPremi() }

        binding.btnSimpan.setOnClickListener { simpanPanen() }

        // Pertemuan 14
        binding.btnScanQr.setOnClickListener {
            denganIzinKamera { scanLauncher.launch(Intent(requireContext(), ScanQrActivity::class.java)) }
        }
        binding.btnAmbilFoto.setOnClickListener { denganIzinKamera { openCamera() } }
        binding.btnHapusFoto.setOnClickListener {
            fotoUri = null
            tampilkanFoto()
        }

        hitungPremi()
    }

    /** Pertemuan 13: daftar pemanen diambil dari tabel pemanen (Supabase) */
    private fun muatPemanen() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                if (RepositoriPemanen.semua().isEmpty()) RepositoriPemanen.muat()
                if (idEdit != null && RepositoriPanen.cari(idEdit!!) == null) RepositoriPanen.muat()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), getString(R.string.gagal_memuat, PesanError.dari(e)), Toast.LENGTH_LONG).show()
            }
            if (_binding == null) return@launch
            binding.actPemanen.setSimpleItems(RepositoriPemanen.aktif().map { it.nama }.toTypedArray())
            idEdit?.let { isiFormUntukUbah(it) }
        }
    }

    /** Mode Ubah: isi form dengan data panen lama */
    private fun isiFormUntukUbah(id: Int) {
        val data = RepositoriPanen.cari(id) ?: return
        binding.actPemanen.setText(data.pemanen, false)
        binding.etTanggal.setText(data.tanggal)
        binding.actBlok.setText(data.blok, false)
        binding.etBerat.setText(data.beratKg.toString())
        binding.actGrade.setText(data.grade, false)
        binding.toggleLahan.check(if (data.lahanSulit) R.id.btnSulit else R.id.btnDatar)
        binding.etMentah.setText(data.janjangMentah.toString())
        binding.btnSimpan.text = getString(R.string.simpan_perubahan)
        fotoUri = data.fotoBukti?.let(Uri::parse)
        tampilkanFoto()
        runCatching { kalender.time = formatTanggal.parse(data.tanggal)!! }
        hitungPremi()
    }

    private fun aturDropdown() {
        binding.actBlok.setSimpleItems(RepositoriPanen.daftarBlok.toTypedArray())
        binding.actGrade.setSimpleItems(RepositoriPanen.daftarGrade.toTypedArray())
        // nilai awal
        binding.actBlok.setText(RepositoriPanen.daftarBlok[0], false)
        binding.actGrade.setText(RepositoriPanen.daftarGrade[0], false)
    }

    private fun aturTanggal() {
        binding.etTanggal.setText(formatTanggal.format(kalender.time))
        binding.etTanggal.setOnClickListener {
            DatePickerDialog(
                requireContext(),
                { _, tahun, bulan, hari ->
                    kalender.set(tahun, bulan, hari)
                    binding.etTanggal.setText(formatTanggal.format(kalender.time))
                },
                kalender.get(Calendar.YEAR),
                kalender.get(Calendar.MONTH),
                kalender.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
    }

    private fun beratKg(): Int = binding.etBerat.text.toString().toIntOrNull() ?: 0
    private fun janjangMentah(): Int = binding.etMentah.text.toString().toIntOrNull() ?: 0
    private fun grade(): String = binding.actGrade.text.toString().ifEmpty { "C" }
    private fun lahanSulit(): Boolean = binding.toggleLahan.checkedButtonId == R.id.btnSulit

    /** Memanggil KalkulatorPremi lalu menampilkan hasilnya di kartu estimasi */
    private fun hitungPremi(): HasilPremi {
        val hasil = KalkulatorPremi.hitung(beratKg(), lahanSulit(), grade(), janjangMentah())
        val koef = if (lahanSulit()) "1,2" else "1,0"
        binding.tvEstimasi.text = Format.rupiah(hasil.total)
        binding.tvRumus.text = getString(R.string.rumus_premi, koef, grade())
        binding.tvPremiDasar.text = Format.rupiah(hasil.premiDasar)
        binding.tvBonus.text = "+ " + Format.rupiah(hasil.bonusMutu)
        binding.tvDenda.text = "− " + Format.rupiah(hasil.denda)
        return hasil
    }

    private fun simpanPanen() {
        val pemanen = binding.actPemanen.text.toString()
        binding.tilPemanen.error = null
        binding.tilBerat.error = null

        // validasi input wajib
        if (pemanen.isEmpty()) {
            binding.tilPemanen.error = getString(R.string.error_pemanen_kosong)
            return
        }
        if (beratKg() <= 0) {
            binding.tilBerat.error = getString(R.string.error_berat_kosong)
            return
        }

        val pemanenId = RepositoriPemanen.cari(pemanen)?.id
        if (pemanenId == null) {
            binding.tilPemanen.error = getString(R.string.error_pemanen_tidak_ditemukan)
            return
        }

        // Pertemuan 13: simpan ke tabel panen di Supabase (status awal: Menunggu validasi)
        binding.btnSimpan.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val blok = binding.actBlok.text.toString()
                val tanggal = binding.etTanggal.text.toString()
                val id = idEdit
                if (id == null) {
                    val data = RepositoriPanen.tambah(                                   // POST /panen
                        pemanenId, blok, tanggal, beratKg(), grade(), lahanSulit(), janjangMentah(),
                        fotoUri?.toString()
                    )
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.panen_tersimpan, data.pemanen, Format.rupiah(data.premi.total)),
                        Toast.LENGTH_LONG
                    ).show()
                    // setelah tersimpan → buka tab Validasi
                    (requireActivity() as BaseActivity).pindahTab(R.id.menu_validasi)
                } else {
                    val data = RepositoriPanen.ubah(                                     // PATCH /panen?id=eq.<id>
                        id, pemanenId, blok, tanggal, beratKg(), grade(), lahanSulit(), janjangMentah(),
                        fotoUri?.toString() ?: ""
                    )
                    Toast.makeText(requireContext(), getString(R.string.panen_diubah, data.pemanen), Toast.LENGTH_LONG).show()
                    // setelah diubah → kembali ke Riwayat
                    (requireActivity() as BaseActivity).pindahTab(R.id.menu_riwayat)
                }
            } catch (e: Exception) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.judul_error)
                    .setMessage(getString(R.string.error_server, PesanError.dari(e)))
                    .setPositiveButton(R.string.ok, null)
                    .show()
            } finally {
                _binding?.btnSimpan?.isEnabled = true
            }
        }
    }

    // ================= Pertemuan 14: Camera Capture =================

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    /** Jalankan aksi kalau izin kamera sudah ada; kalau belum, minta izin dulu */
    private fun denganIzinKamera(aksi: () -> Unit) {
        if (hasCameraPermission()) {
            aksi()
        } else {
            aksiSetelahIzin = aksi
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    /** Buka aplikasi kamera; hasil foto langsung ditulis ke Uri galeri (Pictures/SIPEKA) */
    private fun openCamera() {
        val uri = Galeri.buatUriFoto(requireContext())
        fotoBaruUri = uri
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, uri)
        cameraLauncher.launch(intent)
    }

    private fun tampilkanFoto() {
        val ada = fotoUri != null
        binding.ivFotoBukti.visibility = if (ada) View.VISIBLE else View.GONE
        binding.btnHapusFoto.visibility = if (ada) View.VISIBLE else View.GONE
        binding.btnAmbilFoto.text = getString(if (ada) R.string.ambil_ulang_foto else R.string.ambil_foto)
        if (ada) binding.ivFotoBukti.setImageURI(fotoUri) else binding.ivFotoBukti.setImageDrawable(null)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_ID_EDIT = "id_edit"

        /** idEdit = null → mode Tambah; selain itu → mode Ubah */
        fun newInstance(idEdit: Int?) = PanenFragment().apply {
            if (idEdit != null) arguments = Bundle().apply { putInt(ARG_ID_EDIT, idEdit) }
        }
    }
}

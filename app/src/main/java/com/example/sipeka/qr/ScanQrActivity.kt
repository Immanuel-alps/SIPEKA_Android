package com.example.sipeka.qr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import com.example.sipeka.R
import com.example.sipeka.TampilanHelper
import com.example.sipeka.data.RepositoriPemanen
import com.example.sipeka.databinding.ActivityScanQrBinding
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pertemuan 14 – Camera Scan QR Code (CameraX + ML Kit), modul bagian "Camera Scan QR Code".
 *
 * Dibuka dari halaman Input Panen. Kamera membaca kartu QR pemanen (SIPEKA-PMN:<id>),
 * lalu id pemanen dikirim kembali ke PanenFragment lewat setResult().
 * Kartu QR juga bisa dibaca dari gambar di galeri (tombol "Pilih gambar QR dari galeri").
 */
class ScanQrActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScanQrBinding
    private lateinit var cameraExecutor: ExecutorService

    // khusus format QR Code saja (lebih cepat daripada membaca semua jenis barcode)
    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
    )

    /** mencegah hasil dikirim berkali-kali karena analyzer berjalan tiap frame */
    private val sudahSelesai = AtomicBoolean(false)

    // Launcher izin kamera (cara modern pengganti onRequestPermissionsResult)
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { diizinkan ->
            if (diizinkan) {
                startCamera()
            } else {
                Toast.makeText(this, R.string.izin_kamera_ditolak, Toast.LENGTH_LONG).show()
                finish()
            }
        }

    // Alternatif: pilih gambar kartu QR dari galeri, lalu dibaca ML Kit (InputImage.fromFilePath)
    private val galeriLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@registerForActivityResult
            val image = runCatching { InputImage.fromFilePath(this, uri) }.getOrNull()
                ?: return@registerForActivityResult
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val teks = barcodes.firstOrNull()?.rawValue
                    if (teks == null) {
                        binding.tvScanResult.text = getString(R.string.qr_tidak_ada_di_gambar)
                    } else {
                        prosesHasil(teks)
                    }
                }
                .addOnFailureListener { e ->
                    binding.tvScanResult.text = getString(R.string.qr_gagal_proses, e.message ?: "-")
                }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScanQrBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        // Toolbar + tombol back
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_scan_qr)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        cameraExecutor = Executors.newSingleThreadExecutor()

        binding.btnDariGaleri.setOnClickListener {
            galeriLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        if (hasCameraPermission()) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    // imageProxy.image masih API eksperimental CameraX, jadi pemakaiannya wajib ditandai @OptIn
    @OptIn(ExperimentalGetImage::class)
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            // 1. Preview: menampilkan gambar kamera di PreviewView
            val preview = Preview.Builder().build().apply {
                setSurfaceProvider(binding.previewView.surfaceProvider)
            }

            // 2. ImageAnalysis: setiap frame dikirim ke ML Kit untuk dicari QR-nya
            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .apply {
                    setAnalyzer(cameraExecutor) { imageProxy ->
                        val mediaImage = imageProxy.image ?: return@setAnalyzer imageProxy.close()
                        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

                        scanner.process(image)
                            .addOnSuccessListener { barcodes ->
                                barcodes.firstOrNull()?.rawValue?.let { prosesHasil(it) }
                            }
                            .addOnFailureListener { e ->
                                Log.e(TAG, "ML Kit gagal membaca frame", e)
                                binding.tvScanResult.text = getString(R.string.qr_gagal_proses, e.message ?: "-")
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    }
                }

            // 3. Hubungkan ke lifecycle activity (kamera otomatis mati saat activity ditutup)
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageAnalyzer)
            } catch (e: Exception) {
                Log.e(TAG, "Gagal memulai kamera", e)
                Toast.makeText(this, R.string.kamera_gagal, Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /** Cek apakah QR adalah kartu pemanen SIPEKA, lalu kirim id-nya ke halaman Input Panen */
    private fun prosesHasil(teks: String) {
        if (sudahSelesai.get()) return
        val idPemanen = KodeQr.bacaIdPemanen(teks)
        val pemanen = idPemanen?.let { id -> RepositoriPemanen.semua().find { it.id == id } }

        if (pemanen == null) {
            binding.tvScanResult.text = getString(R.string.qr_bukan_kartu, teks)
            return
        }
        if (!sudahSelesai.compareAndSet(false, true)) return

        binding.tvScanResult.text = getString(R.string.qr_terbaca, pemanen.nama)
        setResult(RESULT_OK, Intent().putExtra(EXTRA_ID_PEMANEN, pemanen.id))
        binding.root.postDelayed({ finish() }, 700)   // jeda singkat agar hasil terlihat
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    // matikan scanner & thread kamera untuk mencegah memory leak
    override fun onDestroy() {
        super.onDestroy()
        scanner.close()
        cameraExecutor.shutdown()
    }

    companion object {
        private const val TAG = "ScanQr"
        const val EXTRA_ID_PEMANEN = "id_pemanen"
    }
}

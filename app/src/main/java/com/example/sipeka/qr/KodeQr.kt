package com.example.sipeka.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Pertemuan 14 – Generate QR Code dengan ZXing (modul: Generate QR Code).
 *
 * Setiap pemanen punya "kartu QR" berisi teks  SIPEKA-PMN:<id pemanen>.
 * Kartu ini di-scan di halaman Input Panen (ScanQrActivity) supaya admin
 * tidak salah memilih nama pemanen dari dropdown.
 */
object KodeQr {

    private const val AWALAN = "SIPEKA-PMN:"

    /** Isi QR untuk kartu pemanen, contoh: SIPEKA-PMN:3 */
    fun isiKartuPemanen(idPemanen: Int): String = "$AWALAN$idPemanen"

    /** Membaca id pemanen dari hasil scan. null = bukan kartu pemanen SIPEKA */
    fun bacaIdPemanen(hasilScan: String?): Int? =
        hasilScan?.trim()
            ?.takeIf { it.startsWith(AWALAN) }
            ?.removePrefix(AWALAN)
            ?.toIntOrNull()

    /** Membuat gambar QR (hitam-putih) dari teks */
    fun buat(teks: String, ukuran: Int = 500): Bitmap {
        val matrix = QRCodeWriter().encode(
            teks,
            BarcodeFormat.QR_CODE,
            ukuran,
            ukuran,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 1)
        )
        return Bitmap.createBitmap(ukuran, ukuran, Bitmap.Config.RGB_565).apply {
            for (x in 0 until ukuran) {
                for (y in 0 until ukuran) {
                    setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
        }
    }
}

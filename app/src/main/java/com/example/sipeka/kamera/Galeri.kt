package com.example.sipeka.kamera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore

/**
 * Pertemuan 14 – menyimpan gambar ke Galeri lewat MediaStore (modul: createGalleryPhotoUri()).
 * Semua gambar SIPEKA masuk ke folder  Pictures/SIPEKA  di galeri HP.
 * Sejak Android 10 (minSdk 29) tidak perlu izin WRITE_EXTERNAL_STORAGE.
 */
object Galeri {

    private const val FOLDER = "Pictures/SIPEKA"

    /** Membuat alamat (Uri) kosong untuk foto kamera: IMG_<waktu>.jpg */
    fun buatUriFoto(context: Context): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "IMG_${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, FOLDER)
        }
        return context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw RuntimeException("Gagal membuat URI MediaStore")
    }

    /** Hapus entri kosong kalau pengguna membatalkan kamera */
    fun hapus(context: Context, uri: Uri) {
        runCatching { context.contentResolver.delete(uri, null, null) }
    }

    /** Menyimpan bitmap (misal kartu QR pemanen) sebagai PNG ke galeri */
    fun simpanBitmap(context: Context, bitmap: Bitmap, namaFile: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$namaFile.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, FOLDER)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw RuntimeException("Gagal membuat URI MediaStore")
        resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return uri
    }
}

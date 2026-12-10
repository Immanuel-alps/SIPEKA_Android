package com.example.sipeka.data.api

import com.example.sipeka.BuildConfig
import retrofit2.HttpException
import java.io.IOException

/** Pertemuan 13 – mengubah error Retrofit/Supabase menjadi pesan yang mudah dipahami admin */
object PesanError {

    fun dari(e: Throwable): String {
        if (BuildConfig.SUPABASE_URL.isBlank()) {
            return "URL Supabase belum diatur di local.properties."
        }
        return when (e) {
            is HttpException -> {
                val isi = e.response()?.errorBody()?.string().orEmpty()
                when {
                    // 23505 = unique violation, 23503 = foreign key violation (kode error PostgreSQL)
                    "23505" in isi -> "Data sudah terdaftar (duplikat)."
                    "23503" in isi -> "Data masih dipakai di tabel lain, jadi tidak bisa dihapus."
                    e.code() == 401 || e.code() == 403 -> "Akses ditolak server (cek API key / GRANT)."
                    e.code() == 404 -> "Tabel tidak ditemukan (cek schema sipeka sudah di-expose)."
                    else -> "Server error ${e.code()}."
                }
            }
            is IOException -> "Tidak dapat terhubung ke server. Periksa koneksi internet."
            else -> e.message ?: "Terjadi kesalahan."
        }
    }
}

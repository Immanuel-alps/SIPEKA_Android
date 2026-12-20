package com.example.sipeka.data

import android.content.Context
import com.example.sipeka.data.model.PanenInput
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Halaman Antrian Sinkron Offline (Grand Design: Input Panen Offline-First).
 * Kalau HP sedang tidak ada sinyal di kebun, data panen disimpan dulu di HP (SharedPreferences, JSON)
 * lalu dikirim ke Supabase saat admin menekan "Sinkronkan sekarang".
 */
object AntrianOffline {

    data class Item(
        val idLokal: Long,
        val namaPemanen: String,
        val tanggal: String,      // format tampil, contoh 19 Des 2026
        val dibuatPada: String,   // kapan disimpan ke antrian
        val input: PanenInput
    )

    private const val PREF = "sipeka_antrian_offline"
    private const val KEY = "antrian"
    private val gson = Gson()

    private fun pref(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun semua(context: Context): List<Item> {
        val json = pref(context).getString(KEY, null) ?: return emptyList()
        val tipe = object : TypeToken<List<Item>>() {}.type
        return runCatching { gson.fromJson<List<Item>>(json, tipe) }.getOrNull().orEmpty()
    }

    fun jumlah(context: Context): Int = semua(context).size

    private fun simpanSemua(context: Context, daftar: List<Item>) {
        pref(context).edit().putString(KEY, gson.toJson(daftar)).apply()
    }

    fun tambah(context: Context, item: Item) = simpanSemua(context, semua(context) + item)

    fun hapus(context: Context, idLokal: Long) =
        simpanSemua(context, semua(context).filterNot { it.idLokal == idLokal })

    /**
     * Kirim semua data antrian ke tabel panen (POST). Data yang berhasil dihapus dari antrian,
     * yang gagal tetap tersimpan. @return Pair(jumlah berhasil, pesan error pertama atau null)
     */
    suspend fun sinkronkan(context: Context): Pair<Int, String?> {
        var berhasil = 0
        var error: String? = null
        for (item in semua(context)) {
            try {
                RepositoriPanen.kirimInput(item.input)
                hapus(context, item.idLokal)
                berhasil++
            } catch (e: Exception) {
                if (error == null) error = com.example.sipeka.data.api.PesanError.dari(e)
            }
        }
        if (berhasil > 0) runCatching { RepositoriPanen.muat() }
        return berhasil to error
    }
}

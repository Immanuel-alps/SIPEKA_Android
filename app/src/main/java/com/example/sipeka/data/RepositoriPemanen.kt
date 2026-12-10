package com.example.sipeka.data

import com.example.sipeka.data.api.SupabaseClient
import com.example.sipeka.data.model.PemanenInput
import com.example.sipeka.data.model.PemanenModel
import retrofit2.HttpException

/**
 * Pertemuan 13 – CRUD Data Pemanen ke tabel sipeka.pemanen (Supabase).
 * Hasil terakhir disimpan di memori (cache) supaya halaman lain bisa langsung memakainya.
 */
object RepositoriPemanen {

    private var cache: List<PemanenModel> = emptyList()

    fun semua(): List<PemanenModel> = cache
    fun aktif(): List<PemanenModel> = cache.filter { it.aktif }
    fun cari(nama: String): PemanenModel? = cache.find { it.nama == nama }

    /** READ */
    suspend fun muat(): List<PemanenModel> {
        cache = SupabaseClient.pemanenApi.ambilSemua()
        return cache
    }

    /** CREATE */
    suspend fun tambah(nama: String, noHp: String?, blokUtama: String?): PemanenModel {
        val baru = SupabaseClient.pemanenApi.tambah(PemanenInput(nama, noHp, blokUtama)).first()
        muat()
        return baru
    }

    /** UPDATE */
    suspend fun ubah(id: Int, nama: String, noHp: String?, blokUtama: String?, aktif: Boolean): PemanenModel {
        val hasil = SupabaseClient.pemanenApi
            .ubah(SupabaseClient.eq(id), PemanenInput(nama, noHp, blokUtama, aktif)).first()
        muat()
        return hasil
    }

    /** DELETE – gagal (error 409) jika pemanen masih punya data panen */
    suspend fun hapus(id: Int) {
        val respon = SupabaseClient.pemanenApi.hapus(SupabaseClient.eq(id))
        if (!respon.isSuccessful) throw HttpException(respon)
        muat()
    }
}

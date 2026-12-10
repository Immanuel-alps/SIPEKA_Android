package com.example.sipeka.data.api

import com.example.sipeka.data.model.PanenInput
import com.example.sipeka.data.model.PanenModel
import com.example.sipeka.data.model.ValidasiInput
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

/** Pertemuan 13 – CRUD tabel panen: https://<project>.supabase.co/rest/v1/panen */
interface PanenApiService {

    /** READ – data panen + nama pemanen (relasi), terbaru di atas */
    @GET("panen")
    suspend fun ambilSemua(
        @Query("select") select: String = SELECT_PANEN,
        @Query("order") order: String = "tanggal.desc,id.desc"
    ): List<PanenModel>

    /** CREATE – Input Panen */
    @Headers("Prefer: return=representation")
    @POST("panen")
    suspend fun tambah(
        @Body panen: PanenInput,
        @Query("select") select: String = SELECT_PANEN
    ): List<PanenModel>

    /** UPDATE – ubah data panen */
    @Headers("Prefer: return=representation")
    @PATCH("panen")
    suspend fun ubah(
        @Query("id") id: String,
        @Body panen: PanenInput,
        @Query("select") select: String = SELECT_PANEN
    ): List<PanenModel>

    /** UPDATE – validasi pembayaran (status, tanda tangan, waktu bayar) */
    @Headers("Prefer: return=representation")
    @PATCH("panen")
    suspend fun validasi(
        @Query("id") id: String,
        @Body body: ValidasiInput,
        @Query("select") select: String = SELECT_PANEN
    ): List<PanenModel>

    /** DELETE */
    @DELETE("panen")
    suspend fun hapus(@Query("id") id: String): Response<Unit>

    companion object {
        const val SELECT_PANEN = "*,pemanen(nama)"
    }
}

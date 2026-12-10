package com.example.sipeka.data.api

import com.example.sipeka.data.model.PemanenInput
import com.example.sipeka.data.model.PemanenModel
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

/** Pertemuan 13 – CRUD tabel pemanen: https://<project>.supabase.co/rest/v1/pemanen */
interface PemanenApiService {

    /** READ – semua pemanen, urut nama */
    @GET("pemanen")
    suspend fun ambilSemua(
        @Query("select") select: String = "*",
        @Query("order") order: String = "nama.asc"
    ): List<PemanenModel>

    /** CREATE */
    @Headers("Prefer: return=representation")
    @POST("pemanen")
    suspend fun tambah(@Body pemanen: PemanenInput): List<PemanenModel>

    /** UPDATE – id diisi "eq.<id>" */
    @Headers("Prefer: return=representation")
    @PATCH("pemanen")
    suspend fun ubah(@Query("id") id: String, @Body pemanen: PemanenInput): List<PemanenModel>

    /** DELETE – respon 204 No Content */
    @DELETE("pemanen")
    suspend fun hapus(@Query("id") id: String): Response<Unit>
}

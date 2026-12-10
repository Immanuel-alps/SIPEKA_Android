package com.example.sipeka.data.api

import com.example.sipeka.data.model.UserInput
import com.example.sipeka.data.model.UserModel
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

/** Pertemuan 13 – endpoint tabel users: https://<project>.supabase.co/rest/v1/users */
interface UserApiService {

    /** Register → INSERT ke tabel users, hasil baris baru dikembalikan */
    @Headers("Prefer: return=representation")
    @POST("users")
    suspend fun register(@Body user: UserInput): List<UserModel>

    /** Cek username sudah dipakai atau belum: GET /users?username=eq.<username> */
    @GET("users")
    suspend fun cariUsername(
        @Query("username") username: String,
        @Query("select") select: String = "id,nama,email,username,created_at"
    ): List<UserModel>

    /** Login: cocokkan username + hash password */
    @GET("users")
    suspend fun login(
        @Query("username") username: String,
        @Query("password_hash") passwordHash: String,
        @Query("select") select: String = "id,nama,email,username,created_at"
    ): List<UserModel>
}

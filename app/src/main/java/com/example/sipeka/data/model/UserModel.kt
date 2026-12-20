package com.example.sipeka.data.model

import com.google.gson.annotations.SerializedName

/**
 * Pertemuan 13 – tabel sipeka.users di Supabase.
 * Dipakai untuk Register (INSERT) dan Login (SELECT).
 */
data class UserModel(
    val id: Int,
    val nama: String,
    val email: String,
    val username: String,
    @SerializedName("created_at") val createdAt: String?
)

/** Body JSON saat Register (POST /users). Password disimpan dalam bentuk hash SHA-256. */
data class UserInput(
    val nama: String,
    val email: String,
    val username: String,
    @SerializedName("password_hash") val passwordHash: String
)

/** Body JSON saat ganti kata sandi (halaman Lupa Kata Sandi) */
data class SandiBaru(@SerializedName("password_hash") val passwordHash: String)

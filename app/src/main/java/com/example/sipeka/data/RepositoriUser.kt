package com.example.sipeka.data

import com.example.sipeka.data.api.SupabaseClient
import com.example.sipeka.data.model.UserInput
import com.example.sipeka.data.model.UserModel
import java.security.MessageDigest

/** Pertemuan 13 – Register & Login memakai tabel sipeka.users di Supabase */
object RepositoriUser {

    class UsernameSudahDipakai : Exception("Username sudah dipakai, silakan pilih username lain.")

    /** Password tidak disimpan apa adanya, tapi di-hash SHA-256 terlebih dahulu */
    fun hash(password: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(password.toByteArray())
            .joinToString("") { "%02x".format(it) }

    /** Register → INSERT ke tabel users (gagal jika username sudah ada) */
    suspend fun register(nama: String, email: String, username: String, password: String): UserModel {
        val api = SupabaseClient.userApi
        if (api.cariUsername(SupabaseClient.eq(username)).isNotEmpty()) throw UsernameSudahDipakai()
        return api.register(UserInput(nama, email, username, hash(password))).first()
    }

    /** Login → null jika username / password salah */
    suspend fun login(username: String, password: String): UserModel? =
        SupabaseClient.userApi
            .login(SupabaseClient.eq(username), SupabaseClient.eq(hash(password)))
            .firstOrNull()
}

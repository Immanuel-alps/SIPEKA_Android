package com.example.sipeka.data.model

import com.google.gson.annotations.SerializedName

/** Pertemuan 13 – tabel sipeka.pemanen di Supabase (CRUD Data Pemanen) */
data class PemanenModel(
    val id: Int,
    val nama: String,
    @SerializedName("no_hp") val noHp: String?,
    @SerializedName("blok_utama") val blokUtama: String?,
    val aktif: Boolean,
    @SerializedName("created_at") val createdAt: String?
)

/** Body JSON saat tambah (POST) / ubah (PATCH) pemanen */
data class PemanenInput(
    val nama: String,
    @SerializedName("no_hp") val noHp: String?,
    @SerializedName("blok_utama") val blokUtama: String?,
    val aktif: Boolean = true
)

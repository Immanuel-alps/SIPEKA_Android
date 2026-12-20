package com.example.sipeka.data.model

import com.google.gson.annotations.SerializedName

/**
 * Pertemuan 13 – tabel sipeka.panen di Supabase (CRUD Data Panen).
 * Kolom "pemanen" diisi otomatis lewat relasi pemanen_id → pemanen(nama)
 * (query: select=*,pemanen(nama)).
 */
data class PanenModel(
    val id: Int,
    @SerializedName("pemanen_id") val pemanenId: Int,
    val tanggal: String,                       // format server: 2026-09-30
    val blok: String,
    @SerializedName("berat_kg") val beratKg: Int,
    val grade: String,
    @SerializedName("lahan_sulit") val lahanSulit: Boolean,
    @SerializedName("janjang_mentah") val janjangMentah: Int,
    @SerializedName("premi_total") val premiTotal: Long,
    val status: String,
    @SerializedName("ttd_path") val ttdPath: String?,
    @SerializedName("foto_path") val fotoPath: String?,   // Pertemuan 14: foto bukti timbangan (Uri galeri)
    @SerializedName("dibayar_at") val dibayarAt: String?,
    @SerializedName("metode_bayar") val metodeBayar: String?,             // Halaman Unggah Bukti: Tunai / Transfer
    @SerializedName("bukti_transfer_path") val buktiTransferPath: String?, // Uri foto bukti transfer
    val pemanen: PemanenRingkas?
)

data class PemanenRingkas(val nama: String)

/** Body JSON saat tambah (POST) / ubah (PATCH) data panen */
data class PanenInput(
    @SerializedName("pemanen_id") val pemanenId: Int,
    val tanggal: String,
    val blok: String,
    @SerializedName("berat_kg") val beratKg: Int,
    val grade: String,
    @SerializedName("lahan_sulit") val lahanSulit: Boolean,
    @SerializedName("janjang_mentah") val janjangMentah: Int,
    @SerializedName("premi_dasar") val premiDasar: Long,
    @SerializedName("bonus_mutu") val bonusMutu: Long,
    val denda: Long,
    @SerializedName("premi_total") val premiTotal: Long,
    @SerializedName("foto_path") val fotoPath: String?    // Pertemuan 14 (null = tidak dikirim)
)

/** Body JSON saat validasi pembayaran (PATCH status) */
data class ValidasiInput(
    val status: String,
    @SerializedName("ttd_path") val ttdPath: String?,
    @SerializedName("dibayar_at") val dibayarAt: String,
    @SerializedName("metode_bayar") val metodeBayar: String? = null,
    @SerializedName("bukti_transfer_path") val buktiTransferPath: String? = null
)

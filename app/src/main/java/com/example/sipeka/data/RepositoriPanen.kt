package com.example.sipeka.data

import com.example.sipeka.data.api.SupabaseClient
import com.example.sipeka.data.model.PanenInput
import com.example.sipeka.data.model.PanenModel
import com.example.sipeka.data.model.ValidasiInput
import retrofit2.HttpException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Data panen SIPEKA.
 * Pertemuan 13: data tidak lagi disimpan sementara di memori, tapi di tabel sipeka.panen (Supabase).
 * Hasil GET terakhir disimpan sebagai cache, jadi fungsi seperti semua() / totalPremi() tetap bisa
 * dipakai halaman Beranda, Validasi, Riwayat, dan Data Pemanen.
 */
object RepositoriPanen {

    val daftarBlok = listOf("A-03", "B-17", "C-08", "C-12", "D-05")
    val daftarGrade = listOf("A", "B", "C")

    private var semuaData: List<DataPanen> = emptyList()

    // ================= READ =================

    suspend fun muat(): List<DataPanen> {
        semuaData = SupabaseClient.panenApi.ambilSemua().map { it.keDataPanen() }
        return semuaData
    }

    fun semua(): List<DataPanen> = semuaData
    fun cari(id: Int): DataPanen? = semuaData.find { it.id == id }
    fun menungguValidasi(): List<DataPanen> = semuaData.filter { it.status == DataPanen.STATUS_MENUNGGU }
    fun totalPremi(): Long = semuaData.sumOf { it.premi.total }
    fun totalPremiDibayar(): Long =
        semuaData.filter { it.status == DataPanen.STATUS_DIBAYAR }.sumOf { it.premi.total }
    fun jumlahPemanenAktif(): Int = semuaData.map { it.pemanen }.distinct().size

    // ================= CREATE =================

    suspend fun tambah(
        pemanenId: Int, blok: String, tanggal: String, beratKg: Int, grade: String,
        lahanSulit: Boolean, janjangMentah: Int, fotoBukti: String? = null
    ): DataPanen {
        val input = buatInput(pemanenId, blok, tanggal, beratKg, grade, lahanSulit, janjangMentah, fotoBukti)
        val baru = SupabaseClient.panenApi.tambah(input).first().keDataPanen()
        muat()
        return baru
    }

    // ================= UPDATE =================

    suspend fun ubah(
        id: Int, pemanenId: Int, blok: String, tanggal: String, beratKg: Int, grade: String,
        lahanSulit: Boolean, janjangMentah: Int, fotoBukti: String? = null
    ): DataPanen {
        val input = buatInput(pemanenId, blok, tanggal, beratKg, grade, lahanSulit, janjangMentah, fotoBukti)
        val hasil = SupabaseClient.panenApi.ubah(SupabaseClient.eq(id), input).first().keDataPanen()
        muat()
        return hasil
    }

    /**
     * Tandai dibayar + simpan path tanda tangan digital pemanen (fitur tambahan Pertemuan 11).
     * Halaman Unggah Bukti: ikut menyimpan metode bayar & foto bukti transfer.
     */
    suspend fun validasi(
        id: Int, pathTandaTangan: String?,
        metodeBayar: String = DataPanen.METODE_TUNAI, buktiTransfer: String? = null
    ) {
        val body = ValidasiInput(DataPanen.STATUS_DIBAYAR, pathTandaTangan, waktuSekarangIso(), metodeBayar, buktiTransfer)
        SupabaseClient.panenApi.validasi(SupabaseClient.eq(id), body)
        muat()
    }

    /** Halaman Antrian Offline: kirim satu data antrian (sudah berbentuk PanenInput) */
    suspend fun kirimInput(input: PanenInput): DataPanen =
        SupabaseClient.panenApi.tambah(input).first().keDataPanen()

    /** Halaman Tinjau & Simpan: data yang belum terkirim diubah ke PanenInput untuk antrian offline */
    fun inputUntukAntrian(
        pemanenId: Int, blok: String, tanggal: String, beratKg: Int, grade: String,
        lahanSulit: Boolean, janjangMentah: Int, fotoBukti: String?
    ): PanenInput = buatInput(pemanenId, blok, tanggal, beratKg, grade, lahanSulit, janjangMentah, fotoBukti)

    // ================= DELETE =================

    suspend fun hapus(id: Int) {
        val respon = SupabaseClient.panenApi.hapus(SupabaseClient.eq(id))
        if (!respon.isSuccessful) throw HttpException(respon)
        muat()
    }

    // ================= Konversi data =================

    /** Premi dihitung di aplikasi (KalkulatorPremi) lalu ikut disimpan ke tabel */
    private fun buatInput(
        pemanenId: Int, blok: String, tanggal: String, beratKg: Int, grade: String,
        lahanSulit: Boolean, janjangMentah: Int, fotoBukti: String?
    ): PanenInput {
        val premi = KalkulatorPremi.hitung(beratKg, lahanSulit, grade, janjangMentah)
        return PanenInput(
            pemanenId, Format.tanggalKeServer(tanggal), blok, beratKg, grade, lahanSulit, janjangMentah,
            premi.premiDasar, premi.bonusMutu, premi.denda, premi.total, fotoBukti
        )
    }

    private fun PanenModel.keDataPanen() = DataPanen(
        id = id,
        pemanenId = pemanenId,
        pemanen = pemanen?.nama ?: "-",
        blok = blok,
        tanggal = Format.tanggalDariServer(tanggal),
        beratKg = beratKg,
        grade = grade,
        lahanSulit = lahanSulit,
        janjangMentah = janjangMentah,
        premi = KalkulatorPremi.hitung(beratKg, lahanSulit, grade, janjangMentah),
        status = status,
        tandaTangan = ttdPath,
        fotoBukti = fotoPath?.takeIf { it.isNotBlank() },
        dibayarAt = dibayarAt?.let { Format.waktuDariServer(it) },
        metodeBayar = metodeBayar,
        buktiTransfer = buktiTransferPath?.takeIf { it.isNotBlank() }
    )

    private fun waktuSekarangIso(): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())
}

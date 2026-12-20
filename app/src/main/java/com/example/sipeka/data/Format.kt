package com.example.sipeka.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object Format {
    private val lokal = Locale.forLanguageTag("id-ID")

    /** 286000 → "Rp286.000" */
    fun rupiah(nilai: Long): String {
        val format = NumberFormat.getCurrencyInstance(lokal)
        format.maximumFractionDigits = 0
        return format.format(nilai)
    }

    /** 1820 → "1.820 kg" */
    fun kg(berat: Int): String = NumberFormat.getIntegerInstance(lokal).format(berat) + " kg"

    /** "Andi Saputra" → "AS" */
    fun inisial(nama: String): String =
        nama.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

    // ================= Pertemuan 13: format tanggal Supabase =================
    private val formatTampil = SimpleDateFormat("dd MMM yyyy", lokal)
    private val formatServer = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    /** "30 Sep 2026" → "2026-09-30" (kolom date di PostgreSQL) */
    fun tanggalKeServer(tampil: String): String =
        runCatching { formatServer.format(formatTampil.parse(tampil)!!) }.getOrDefault(tampil)

    /** "2026-09-30" → "30 Sep 2026" */
    fun tanggalDariServer(server: String): String =
        runCatching { formatTampil.format(formatServer.parse(server.take(10))!!) }.getOrDefault(server)

    /** "2026-12-10T09:13:10+00:00" (timestamptz, UTC) → "10 Des 2026 • 16:13" (waktu HP) */
    fun waktuDariServer(server: String): String = runCatching {
        val utc = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        SimpleDateFormat("dd MMM yyyy • HH:mm", lokal).format(utc.parse(server.take(19))!!)
    }.getOrDefault(server)
}

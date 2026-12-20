package com.example.sipeka.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.example.sipeka.R
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.Format
import java.io.File

/**
 * Pengisi bagian yang sama di halaman Tinjau & Simpan, Detail Validasi, Unggah Bukti, dan Detail Transaksi:
 * kartu kepala (inisial, nama, status), rincian panen, kartu premi, dan foto bukti timbangan.
 * Setiap layout memakai id yang sama, jadi cukup satu fungsi untuk semuanya.
 */
object DetailPanen {

    fun isi(root: View, data: DataPanen, subjudul: String? = null, status: String? = null) {
        val ctx = root.context
        fun tv(id: Int): TextView? = root.findViewById(id)

        // 1. Kartu kepala
        tv(R.id.tvInisial)?.text = Format.inisial(data.pemanen)
        tv(R.id.tvNama)?.text = data.pemanen
        tv(R.id.tvSubjudul)?.text = subjudul ?: ctx.getString(R.string.blok_tanggal, data.blok, data.tanggal)
        tv(R.id.tvStatus)?.let { pill ->
            val dibayar = data.status == DataPanen.STATUS_DIBAYAR
            pill.text = status ?: if (dibayar) data.status else ctx.getString(R.string.status_menunggu_pendek)
            pill.setBackgroundResource(if (dibayar) R.drawable.bg_pill_hijau else R.drawable.bg_pill_kuning)
            pill.setTextColor(if (dibayar) ContextCompat.getColor(ctx, R.color.hijau_sinkron) else 0xFF8A5A12.toInt())
        }

        // 2. Rincian panen
        tv(R.id.tvTanggal)?.text = data.tanggal
        tv(R.id.tvBlok)?.text = data.blok
        tv(R.id.tvBerat)?.text = Format.kg(data.beratKg)
        tv(R.id.tvMutu)?.text = ctx.getString(R.string.grade_n, data.grade)
        tv(R.id.tvLahan)?.text = ctx.getString(if (data.lahanSulit) R.string.lahan_sulit else R.string.lahan_datar)
        tv(R.id.tvMentah)?.text = ctx.getString(R.string.janjang_n, data.janjangMentah)

        // 3. Kartu premi (KalkulatorPremi)
        tv(R.id.tvTotal)?.text = Format.rupiah(data.premi.total)
        tv(R.id.tvRumus)?.text = ctx.getString(R.string.rumus_premi, if (data.lahanSulit) "1,2" else "1,0", data.grade)
        tv(R.id.tvPremiDasar)?.text = Format.rupiah(data.premi.premiDasar)
        tv(R.id.tvBonus)?.text = "+ " + Format.rupiah(data.premi.bonusMutu)
        tv(R.id.tvDenda)?.text = "− " + Format.rupiah(data.premi.denda)

        // 4. Foto bukti timbangan (Pertemuan 14)
        root.findViewById<ImageView>(R.id.ivFotoBukti)?.let { iv ->
            val ada = tampilkanGambar(iv, data.fotoBukti)
            tv(R.id.tvTanpaFoto)?.visibility = if (ada) View.GONE else View.VISIBLE
        }
    }

    /**
     * Menampilkan gambar dari Uri galeri (content://...) atau path file internal (tanda tangan).
     * @return true kalau gambar berhasil dimuat
     */
    fun tampilkanGambar(iv: ImageView, sumber: String?): Boolean {
        val berhasil = !sumber.isNullOrBlank() && runCatching {
            if (sumber.startsWith("/")) {
                val bmp = if (File(sumber).exists()) BitmapFactory.decodeFile(sumber) else null
                iv.setImageBitmap(bmp)
                bmp != null
            } else {
                iv.setImageURI(Uri.parse(sumber))
                iv.drawable != null
            }
        }.getOrDefault(false)
        iv.visibility = if (berhasil) View.VISIBLE else View.GONE
        return berhasil
    }
}

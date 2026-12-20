package com.example.sipeka.slip

import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import com.example.sipeka.R
import com.example.sipeka.SessionManager
import com.example.sipeka.data.DataPanen
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Pertemuan 9 – Fitur 3 (Slip Premi PDF), dipindah dari RiwayatFragment agar bisa dipakai
 * di halaman Detail Transaksi dan Validasi Berhasil.
 */
object AksiSlip {

    fun tawarkan(context: Context, data: DataPanen) {
        // 1. Slip pembayaran hanya untuk data yang sudah divalidasi (Dibayar)
        if (data.status != DataPanen.STATUS_DIBAYAR) {
            Toast.makeText(context, R.string.slip_belum_dibayar, Toast.LENGTH_SHORT).show()
            return
        }

        // 2. Buat file PDF (lihat SlipPdf.kt)
        val admin = SessionManager(context).getUsername()
        val file = SlipPdf.buat(context, data, admin)

        // 3. Tanya user: buka atau bagikan
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.slip_siap_judul)
            .setMessage(context.getString(R.string.slip_siap_pesan, file.name))
            .setIcon(R.drawable.ic_picture_as_pdf)
            .setPositiveButton(R.string.slip_bagikan) { _, _ -> SlipPdf.bagikan(context, file) }
            .setNeutralButton(R.string.slip_buka) { _, _ ->
                try {
                    SlipPdf.buka(context, file)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(context, R.string.slip_gagal_buka, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.slip_tutup, null)
            .show()
    }
}

package com.example.sipeka.beranda

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.data.RepositoriPemanen
import com.example.sipeka.data.api.PesanError
import kotlinx.coroutines.launch

/**
 * State Management – ViewModel + LiveData untuk halaman Beranda.
 *
 * ViewModel menyimpan state (ringkasan, aktivitas terbaru, loading, error) dan tetap hidup
 * saat layar diputar, jadi data tidak perlu diambil ulang dari Supabase.
 * Fragment hanya "mengamati" (observe) LiveData lalu memperbarui tampilan.
 *
 * Sumber: https://developer.android.com/topic/libraries/architecture/viewmodel
 *         https://developer.android.com/topic/libraries/architecture/livedata
 */
class BerandaViewModel : ViewModel() {

    /** Angka-angka di kartu ringkasan Beranda */
    data class Ringkasan(
        val totalPremi: Long,
        val jumlahPemanen: Int,
        val jumlahMenunggu: Int,
        val nilaiMenunggu: Long
    )

    // MutableLiveData hanya bisa diubah di dalam ViewModel,
    // keluar diberikan sebagai LiveData (read-only) agar Fragment tidak mengubah state langsung
    private val _ringkasan = MutableLiveData(hitungRingkasan())
    val ringkasan: LiveData<Ringkasan> = _ringkasan

    private val _aktivitas = MutableLiveData(RepositoriPanen.semua().take(3))
    val aktivitas: LiveData<List<DataPanen>> = _aktivitas

    private val _sedangMemuat = MutableLiveData(false)
    val sedangMemuat: LiveData<Boolean> = _sedangMemuat

    private val _pesanError = MutableLiveData<String?>()
    val pesanError: LiveData<String?> = _pesanError

    /** Pertemuan 13: ambil tabel panen & pemanen dari Supabase, lalu perbarui state */
    fun muat() {
        viewModelScope.launch {   // coroutine otomatis dibatalkan saat ViewModel dihapus
            _sedangMemuat.value = true
            try {
                RepositoriPanen.muat()
                RepositoriPemanen.muat()
                perbarui()
            } catch (e: Exception) {
                _pesanError.value = PesanError.dari(e)
            } finally {
                _sedangMemuat.value = false
            }
        }
    }

    /** Hitung ulang dari data yang sudah ada (mis. setelah kembali dari halaman lain) */
    fun perbarui() {
        _ringkasan.value = hitungRingkasan()
        _aktivitas.value = RepositoriPanen.semua().take(3)
    }

    /** Pesan error sudah ditampilkan → kosongkan agar tidak muncul lagi */
    fun errorDitampilkan() {
        _pesanError.value = null
    }

    private fun hitungRingkasan(): Ringkasan {
        val menunggu = RepositoriPanen.menungguValidasi()
        val pemanenAktif = RepositoriPemanen.aktif().size
        return Ringkasan(
            totalPremi = RepositoriPanen.totalPremi(),
            jumlahPemanen = if (pemanenAktif > 0) pemanenAktif else RepositoriPanen.jumlahPemanenAktif(),
            jumlahMenunggu = menunggu.size,
            nilaiMenunggu = menunggu.sumOf { it.premi.total }
        )
    }
}

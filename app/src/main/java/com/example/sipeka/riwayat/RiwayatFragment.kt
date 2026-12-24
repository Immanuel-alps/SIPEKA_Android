package com.example.sipeka.riwayat

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import com.example.sipeka.BaseActivity
import com.example.sipeka.data.api.PesanError
import kotlinx.coroutines.launch
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.divider.MaterialDividerItemDecoration
import com.google.android.material.tabs.TabLayout
import com.example.sipeka.R
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.Format
import com.example.sipeka.data.RepositoriPanen
import com.example.sipeka.databinding.FragmentRiwayatBinding
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter

/** Halaman Riwayat: rekap semua premi + filter status (Tabbar / TabLayout) */
class RiwayatFragment : Fragment() {

    private var _binding: FragmentRiwayatBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: RiwayatAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRiwayatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.judul_riwayat)
        }

        // Tabbar (TabLayout): tab dipilih → tampilkan ulang daftar sesuai status
        binding.tabFilter.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = tampilkanDaftar(dataTerfilter())
            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })
        aturRecyclerView(RepositoriPanen.semua())
        tampilkanRingkasan()

        // Pertemuan 13: READ data terbaru dari tabel panen (Supabase)
        muatDariServer()
    }

    /** Ringkasan total + grafik + daftar, dipanggil ulang setiap data berubah */
    private fun tampilkanRingkasan() {
        val dibayar = RepositoriPanen.totalPremiDibayar()
        binding.tvTotalSemua.text = Format.rupiah(RepositoriPanen.totalPremi())
        binding.tvDibayar.text = Format.rupiah(dibayar)
        binding.tvMenunggu.text = Format.rupiah(RepositoriPanen.totalPremi() - dibayar)

        // Pertemuan 9 – Fitur 2: grafik premi per pemanen
        tampilkanGrafik(RepositoriPanen.semua())
        tampilkanDaftar(dataTerfilter())
    }

    private fun dataTerfilter(): List<DataPanen> {
        val semua = RepositoriPanen.semua()
        return when (binding.tabFilter.selectedTabPosition) {
            TAB_DIBAYAR -> semua.filter { it.status == DataPanen.STATUS_DIBAYAR }
            TAB_MENUNGGU -> semua.filter { it.status == DataPanen.STATUS_MENUNGGU }
            else -> semua
        }
    }

    // ================= Pertemuan 13 – CRUD Data Panen (Supabase) =================

    private fun muatDariServer() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                RepositoriPanen.muat()                                    // GET /panen
                if (_binding != null) tampilkanRingkasan()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), getString(R.string.gagal_memuat, PesanError.dari(e)), Toast.LENGTH_LONG).show()
            }
        }
    }

    /** Halaman Detail Transaksi: hasilnya bisa "ubah" (buka tab Panen) atau data berubah/terhapus */
    private val detailLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != android.app.Activity.RESULT_OK) return@registerForActivityResult
            val idUbah = result.data?.getIntExtra(DetailTransaksiActivity.EXTRA_UBAH_ID, -1) ?: -1
            if (idUbah > 0) (requireActivity() as BaseActivity).bukaEditPanen(idUbah)
        }

    /** Baris riwayat diketuk → buka halaman Detail Transaksi */
    private fun bukaDetail(data: DataPanen) {
        detailLauncher.launch(DetailTransaksiActivity.intent(requireContext(), data.id))
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null && ::adapter.isInitialized) tampilkanRingkasan()
    }

    // ================= Pertemuan 9 – Fitur 2: Grafik Premi (MPAndroidChart) =================
    // Sumber: https://github.com/PhilJay/MPAndroidChart (wiki: Setting Data, Formatting Data Values & Axis)

    private fun tampilkanGrafik(daftar: List<DataPanen>) {
        val ctx = requireContext()
        val chart = binding.chartPremi
        val font = ResourcesCompat.getFont(ctx, R.font.inter_regular)

        // 1. Kelompokkan data per pemanen → { "Andi Saputra" = [data1, data2], ... }
        val perPemanen = daftar.groupBy { it.pemanen }
        val namaPemanen = perPemanen.keys.toList()

        // 2. Satu batang per pemanen, ditumpuk: [sudah dibayar, menunggu] dalam ribu rupiah
        val entries = namaPemanen.mapIndexed { i, nama ->
            val dataPemanen = perPemanen.getValue(nama)
            val dibayar = dataPemanen.filter { it.status == DataPanen.STATUS_DIBAYAR }.sumOf { it.premi.total } / 1000f
            val menunggu = dataPemanen.filter { it.status == DataPanen.STATUS_MENUNGGU }.sumOf { it.premi.total } / 1000f
            BarEntry(i.toFloat(), floatArrayOf(dibayar, menunggu))
        }

        // 3. Atur warna & label tiap tumpukan
        val dataSet = BarDataSet(entries, "")
        dataSet.setColors(
            ContextCompat.getColor(ctx, R.color.hijau_sinkron),
            ContextCompat.getColor(ctx, R.color.jingga_brondolan)
        )
        dataSet.stackLabels = arrayOf(getString(R.string.sudah_dibayar), getString(R.string.menunggu))
        dataSet.setDrawValues(false)

        val barData = BarData(dataSet)
        barData.barWidth = 0.55f
        chart.data = barData

        // 4. Tampilan sumbu: X = nama depan pemanen, Y = premi (rb)
        chart.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            granularity = 1f
            setDrawGridLines(false)
            typeface = font
            textColor = ContextCompat.getColor(ctx, R.color.teks_sekunder)
            valueFormatter = IndexAxisValueFormatter(namaPemanen.map { it.substringBefore(" ") })
        }
        chart.axisLeft.apply {
            axisMinimum = 0f
            typeface = font
            textColor = ContextCompat.getColor(ctx, R.color.teks_sekunder)
            gridColor = ContextCompat.getColor(ctx, R.color.garis)
            valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String = "${value.toInt()}rb"
            }
        }
        chart.axisRight.isEnabled = false
        chart.legend.apply {
            typeface = font
            verticalAlignment = Legend.LegendVerticalAlignment.TOP
            horizontalAlignment = Legend.LegendHorizontalAlignment.RIGHT
            form = Legend.LegendForm.CIRCLE
        }
        chart.description.isEnabled = false
        chart.setScaleEnabled(false)
        chart.setFitBars(true)

        // 5. Animasi batang naik dari bawah, lalu gambar ulang
        chart.animateY(800)
        chart.invalidate()
    }

    // ================= Pertemuan 11 – RecyclerView =================
    // Sumber: modul Pertemuan 11 (RecyclerView) &
    // https://developer.android.com/develop/ui/views/layout/recyclerview

    private fun aturRecyclerView(daftar: List<DataPanen>) {
        // 1. Adapter: data + aksi saat baris diketuk (buat slip PDF)
        adapter = RiwayatAdapter(daftar) { data -> bukaDetail(data) }

        binding.rvRiwayat.apply {
            // 2. LayoutManager: daftar vertikal (LinearLayoutManager)
            layoutManager = LinearLayoutManager(requireContext())
            // 3. Garis pemisah antar baris
            addItemDecoration(
                MaterialDividerItemDecoration(requireContext(), LinearLayoutManager.VERTICAL).apply {
                    dividerColor = ContextCompat.getColor(requireContext(), R.color.garis)
                    isLastItemDecorated = false
                }
            )
            this.adapter = this@RiwayatFragment.adapter
        }
        tampilkanStatusKosong(daftar)
    }

    private fun tampilkanDaftar(daftar: List<DataPanen>) {
        adapter.perbaruiData(daftar)
        tampilkanStatusKosong(daftar)
    }

    private fun tampilkanStatusKosong(daftar: List<DataPanen>) {
        binding.tvKosong.visibility = if (daftar.isEmpty()) View.VISIBLE else View.GONE
    }

    // Pertemuan 9 – Fitur 3 (Slip Premi PDF) sekarang ada di halaman Detail Transaksi (slip/AksiSlip.kt)

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        // urutan tab di fragment_riwayat.xml: 0 = Semua, 1 = Sudah dibayar, 2 = Menunggu
        private const val TAB_DIBAYAR = 1
        private const val TAB_MENUNGGU = 2
    }
}

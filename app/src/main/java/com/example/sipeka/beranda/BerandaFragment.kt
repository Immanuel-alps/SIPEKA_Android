package com.example.sipeka.beranda

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import androidx.core.view.MenuProvider
import androidx.lifecycle.Lifecycle
import com.example.sipeka.notifikasi.NotifikasiActivity
import android.widget.Toast
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.example.sipeka.BaseActivity
import com.example.sipeka.R
import com.example.sipeka.SessionManager
import com.example.sipeka.WebActivity
import com.example.sipeka.data.DataPanen
import com.example.sipeka.data.Format
import com.example.sipeka.databinding.FragmentBerandaBinding
import com.example.sipeka.databinding.ItemPanenBinding
import com.example.sipeka.onboarding.OnboardingActivity
import com.example.sipeka.pemanen.DataPemanenActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BerandaFragment : Fragment() {

    private var _binding: FragmentBerandaBinding? = null
    private val binding get() = _binding!!

    // State Management: ViewModel dibuat sekali & dipertahankan saat rotasi layar
    private val viewModel: BerandaViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBerandaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Toolbar di fragment harus lewat (requireActivity() as AppCompatActivity)
        (requireActivity() as AppCompatActivity).setSupportActionBar(binding.toolbar)
        (requireActivity() as AppCompatActivity).supportActionBar?.apply {
            title = getString(R.string.judul_beranda)
        }

        // Halaman Notifikasi: ikon lonceng di toolbar Beranda
        // (toolbar dipasang sebagai action bar, jadi menu ditambahkan lewat MenuProvider)
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.menu_beranda, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                if (menuItem.itemId != R.id.menu_notifikasi) return false
                startActivity(Intent(requireContext(), NotifikasiActivity::class.java))
                return true
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        tampilkanHeader()
        aturMenuGrid()
        amatiState()
        if (savedInstanceState == null) viewModel.muat()

        // kartu "pembayaran menunggu" & "Lihat semua" → pindah tab
        binding.cardMenunggu.setOnClickListener {
            (requireActivity() as BaseActivity).pindahTab(R.id.menu_validasi)
        }
        binding.tvLihatSemua.setOnClickListener {
            (requireActivity() as BaseActivity).pindahTab(R.id.menu_riwayat)
        }
    }

    /**
     * State Management: Fragment mengamati LiveData di BerandaViewModel.
     * Setiap kali state berubah, blok observe dijalankan dan tampilan diperbarui.
     */
    private fun amatiState() {
        viewModel.ringkasan.observe(viewLifecycleOwner) { tampilkanRingkasan(it) }
        viewModel.aktivitas.observe(viewLifecycleOwner) { tampilkanAktivitas(it) }
        viewModel.pesanError.observe(viewLifecycleOwner) { pesan ->
            if (pesan == null) return@observe
            Toast.makeText(requireContext(), getString(R.string.gagal_memuat, pesan), Toast.LENGTH_LONG).show()
            viewModel.errorDitampilkan()
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.perbarui()   // data bisa berubah setelah validasi / input panen di halaman lain
    }

    private fun tampilkanHeader() {
        val lokal = Locale.forLanguageTag("id-ID")
        val format = SimpleDateFormat("EEEE • dd MMM yyyy", lokal)
        binding.tvTanggal.text = format.format(Date()).uppercase(lokal)

        // requireContext() dipakai karena fragment bukan Context
        val session = SessionManager(requireContext())
        binding.tvSapaan.text = getString(R.string.sapaan, session.getUsername())
    }

    private fun tampilkanRingkasan(r: BerandaViewModel.Ringkasan) {
        binding.tvTotalPremi.text = Format.rupiah(r.totalPremi)
        binding.tvJumlahPemanen.text = r.jumlahPemanen.toString()
        binding.tvJumlahValidasi.text = r.jumlahMenunggu.toString()
        binding.tvMenunggu.text = getString(R.string.pembayaran_menunggu, r.jumlahMenunggu)
        binding.tvNilaiMenunggu.text = getString(R.string.nilai_menunggu, Format.rupiah(r.nilaiMenunggu))
    }

    // ================= Pertemuan 11 – Grid Menu Cepat (RecyclerView + GridLayoutManager) =================
    // Sumber: modul Pertemuan 11 (RecyclerView) &
    // https://developer.android.com/reference/androidx/recyclerview/widget/GridLayoutManager

    private fun aturMenuGrid() {
        // 1. Data menu (judul, ikon, warna kotak ikon)
        val daftarMenu = listOf(
            MenuBeranda(MenuBeranda.Aksi.INPUT_PANEN, R.string.menu_input_panen, R.drawable.ic_agriculture, R.color.maroon_sawit),
            MenuBeranda(MenuBeranda.Aksi.VALIDASI, R.string.menu_validasi, R.drawable.ic_fact_check, R.color.jingga_brondolan),
            MenuBeranda(MenuBeranda.Aksi.RIWAYAT, R.string.menu_riwayat, R.drawable.ic_history, R.color.hijau_sinkron),
            MenuBeranda(MenuBeranda.Aksi.DATA_PEMANEN, R.string.menu_data_pemanen, R.drawable.ic_groups, R.color.emas_premi),
            MenuBeranda(MenuBeranda.Aksi.INFO_SAWIT, R.string.menu_info_sawit, R.drawable.ic_language, R.color.maroon_tua),
            MenuBeranda(MenuBeranda.Aksi.PANDUAN, R.string.menu_panduan, R.drawable.ic_info, R.color.teks_sekunder)
        )

        // 2. Adapter + aksi saat kotak menu diketuk
        val adapter = MenuBerandaAdapter(daftarMenu) { menu -> bukaMenu(menu.aksi) }

        // 3. GridLayoutManager 3 kolom → tampilan grid
        binding.rvMenu.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.rvMenu.adapter = adapter
    }

    private fun bukaMenu(aksi: MenuBeranda.Aksi) {
        val activity = requireActivity() as BaseActivity
        when (aksi) {
            MenuBeranda.Aksi.INPUT_PANEN -> activity.pindahTab(R.id.menu_panen)
            MenuBeranda.Aksi.VALIDASI -> activity.pindahTab(R.id.menu_validasi)
            MenuBeranda.Aksi.RIWAYAT -> activity.pindahTab(R.id.menu_riwayat)
            MenuBeranda.Aksi.DATA_PEMANEN ->
                startActivity(Intent(requireContext(), DataPemanenActivity::class.java))
            MenuBeranda.Aksi.PANDUAN -> {
                // buka lagi On Board Screen sebagai panduan singkat
                val intent = Intent(requireContext(), OnboardingActivity::class.java)
                intent.putExtra(OnboardingActivity.EXTRA_DARI_MENU, true)
                startActivity(intent)
            }
            MenuBeranda.Aksi.INFO_SAWIT -> {
                val intent = Intent(requireContext(), WebActivity::class.java)
                intent.putExtra(WebActivity.EXTRA_URL, getString(R.string.url_web))
                intent.putExtra(WebActivity.EXTRA_JUDUL, getString(R.string.judul_web))
                startActivity(intent)
            }
        }
    }

    /** Menampilkan 3 data panen terbaru memakai layout item_panen.xml */
    private fun tampilkanAktivitas(daftar: List<DataPanen>) {
        binding.containerAktivitas.removeAllViews()
        daftar.forEach { data ->
            val item = ItemPanenBinding.inflate(layoutInflater, binding.containerAktivitas, false)
            item.tvInisial.text = Format.inisial(data.pemanen)
            item.tvNama.text = data.pemanen
            item.tvDetail.text = "Blok ${data.blok} • ${Format.kg(data.beratKg)} • ${data.tanggal}"
            item.tvPremi.text = Format.rupiah(data.premi.total)
            item.tvStatus.text = data.status
            val warna = if (data.status == DataPanen.STATUS_DIBAYAR) R.color.hijau_sinkron else R.color.jingga_brondolan
            item.tvStatus.setTextColor(ContextCompat.getColor(requireContext(), warna))
            binding.containerAktivitas.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // mencegah memory leak
    }
}

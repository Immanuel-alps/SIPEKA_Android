package com.example.sipeka

import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.sipeka.data.RepositoriUser
import com.example.sipeka.data.api.PesanError
import com.example.sipeka.data.model.UserModel
import com.example.sipeka.databinding.ActivityLupaSandiBinding
import kotlinx.coroutines.launch

/**
 * Halaman Lupa Kata Sandi (Grand Design – Autentikasi).
 * Langkah 1: cocokkan username + email di tabel sipeka.users (GET).
 * Langkah 2: simpan kata sandi baru dalam bentuk hash SHA-256 (PATCH).
 */
class LupaSandiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLupaSandiBinding
    private var akun: UserModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLupaSandiBinding.inflate(layoutInflater)
        setContentView(binding.root)
        TampilanHelper.aturEdgeToEdge(this, binding.root, binding.appBar)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.judul_lupa_sandi)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // username dari halaman Login ikut dibawa supaya tidak perlu diketik ulang
        intent.getStringExtra(EXTRA_USERNAME)?.let { binding.etUsername.setText(it) }
        binding.kartuSandiBaru.visibility = View.GONE

        binding.btnPeriksa.setOnClickListener { periksaAkun() }
        binding.btnSimpanSandi.setOnClickListener { simpanSandi() }
    }

    /** Langkah 1 */
    private fun periksaAkun() {
        val username = binding.etUsername.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        binding.tilUsername.error = null
        binding.tilEmail.error = null
        if (username.isEmpty()) {
            binding.tilUsername.error = getString(R.string.error_username_kosong); return
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.error = getString(R.string.error_email_kosong); return
        }

        jalankan(binding.btnPeriksa) {
            val hasil = RepositoriUser.cariAkun(username, email)              // GET /users?username=eq…&email=eq…
            if (hasil == null) {
                akun = null
                binding.kartuSandiBaru.visibility = View.GONE
                binding.tilEmail.error = getString(R.string.lupa_tidak_cocok)
            } else {
                akun = hasil
                binding.tvAkunDitemukan.text = getString(R.string.lupa_akun_ditemukan, hasil.nama, hasil.username)
                binding.kartuSandiBaru.visibility = View.VISIBLE
                binding.etSandiBaru.requestFocus()
            }
        }
    }

    /** Langkah 2 */
    private fun simpanSandi() {
        val target = akun ?: return
        val sandi = binding.etSandiBaru.text.toString()
        val ulang = binding.etKonfirmasiSandi.text.toString()
        binding.tilSandiBaru.error = null
        binding.tilKonfirmasiSandi.error = null
        if (sandi.length < 6) {
            binding.tilSandiBaru.error = getString(R.string.lupa_sandi_pendek); return
        }
        if (sandi != ulang) {
            binding.tilKonfirmasiSandi.error = getString(R.string.lupa_sandi_beda); return
        }

        jalankan(binding.btnSimpanSandi) {
            RepositoriUser.ubahSandi(target.id, sandi)                          // PATCH /users?id=eq.<id>
            Toast.makeText(this@LupaSandiActivity, R.string.lupa_berhasil, Toast.LENGTH_LONG).show()
            finish()                                                            // kembali ke Login
        }
    }

    private fun jalankan(tombol: View, aksi: suspend () -> Unit) {
        tombol.isEnabled = false
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                aksi()
            } catch (e: Exception) {
                Toast.makeText(this@LupaSandiActivity, PesanError.dari(e), Toast.LENGTH_LONG).show()
            } finally {
                tombol.isEnabled = true
                binding.progress.visibility = View.GONE
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        const val EXTRA_USERNAME = "username"
    }
}

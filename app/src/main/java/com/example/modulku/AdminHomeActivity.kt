package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.local.SessionManager
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminHomeActivity : AppCompatActivity() {

    private lateinit var tvAdminWelcomeName: TextView
    private lateinit var tvAdminBannerSubtitle: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_admin_home)

        tvAdminWelcomeName = findViewById(R.id.tvAdminWelcomeName)
        tvAdminBannerSubtitle = findViewById(R.id.tvAdminBannerSubtitle)

        bindFromSession()

        findViewById<View>(R.id.cardKelolaKategori).setOnClickListener {
            startActivity(Intent(this, AdminCategoryActivity::class.java))
        }

        findViewById<View>(R.id.cardKelolaMataPelajaran).setOnClickListener {
            startActivity(Intent(this, AdminManageSubjectCategoryActivity::class.java))
        }

        findViewById<View>(R.id.cardKelolaMateri).setOnClickListener {
            startActivity(Intent(this, AdminMaterialActivity::class.java))
        }

        findViewById<View>(R.id.cardKelolaSoal).setOnClickListener {
            startActivity(Intent(this, AdminQuestionSubjectActivity::class.java))
        }

        findViewById<View>(R.id.navProfil).setOnClickListener {
            startActivity(Intent(this, AdminProfileActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        bindFromSession()
        loadAdminDashboard()
    }

    private fun bindFromSession() {
        val name = SessionManager.getName().ifBlank { "Admin" }
        tvAdminWelcomeName.text = name
    }

    private fun loadAdminDashboard() {
        lifecycleScope.launch {
            try {
                val response = RetrofitClient.apiService.getAdminDashboard()
                if (response.isSuccessful && response.body() != null) {
                    val data = response.body()!!.data
                    tvAdminBannerSubtitle.text =
                        "${data.totalCategories} kategori · ${data.totalSubjects} mapel · ${data.totalMaterials} materi · ${data.totalQuizzes} kuis"
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminHomeActivity, response)) return@launch
                    Toast.makeText(
                        this@AdminHomeActivity,
                        ApiErrorParser.parse(response),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminHomeActivity,
                    "Gagal memuat dashboard: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}

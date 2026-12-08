package com.example.modulku

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.StoreSubjectRequest
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminAddSubjectActivity : AppCompatActivity() {

    private lateinit var spinnerCategory: Spinner
    private lateinit var etSubjectName: EditText
    private lateinit var btnSaveSubject: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        setContentView(R.layout.activity_admin_add_subject)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        spinnerCategory = findViewById(R.id.spinnerCategory)
        etSubjectName = findViewById(R.id.etSubjectName)
        btnSaveSubject = findViewById(R.id.btnSaveSubject)

        setupCategorySpinner(listOf("Umum (berlaku untuk semua kategori)"))
        loadCategoriesForSpinner()

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        btnSaveSubject.setOnClickListener {
            saveSubject()
        }
    }

    override fun onResume() {
        super.onResume()
        SessionGuard.ensureAdmin(this)
    }

    private fun setupCategorySpinner(items: List<String>) {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            items
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerCategory.adapter = adapter
    }

    private fun loadCategoriesForSpinner() {
        lifecycleScope.launch {
            val res = runCatching { RetrofitClient.apiService.getCategories(all = 1) }.getOrNull()
            if (res != null && res.isSuccessful && res.body() != null) {
                val names = res.body()!!.data.map { it.name }
                if (names.isNotEmpty()) {
                    setupCategorySpinner(listOf("Umum (semua kategori)") + names)
                }
            }
        }
    }

    private fun saveSubject() {
        val subjectName = etSubjectName.text.toString().trim()
        if (subjectName.isEmpty()) {
            etSubjectName.error = "Nama mata pelajaran wajib diisi"
            etSubjectName.requestFocus()
            return
        }

        btnSaveSubject.isEnabled = false
        btnSaveSubject.text = "Menyimpan..."

        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.createSubject(
                    StoreSubjectRequest(name = subjectName)
                )
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminAddSubjectActivity,
                        res.body()?.message ?: "Mata pelajaran berhasil ditambahkan.",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminAddSubjectActivity, res)) return@launch
                    Toast.makeText(
                        this@AdminAddSubjectActivity,
                        ApiErrorParser.parse(res),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminAddSubjectActivity,
                    "Gagal menyimpan mata pelajaran: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                btnSaveSubject.isEnabled = true
                btnSaveSubject.text = "Simpan Mata Pelajaran"
            }
        }
    }
}

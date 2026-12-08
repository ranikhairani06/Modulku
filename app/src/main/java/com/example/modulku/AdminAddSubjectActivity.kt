package com.example.modulku

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.EditText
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

    private lateinit var tvCategoryLabel: TextView
    private lateinit var tvCategory: TextView
    private lateinit var etSubjectName: EditText
    private lateinit var btnSaveSubject: TextView
    private var preselectedCategoryName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        setContentView(R.layout.activity_admin_add_subject)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        preselectedCategoryName = intent.getStringExtra("CATEGORY_NAME").orEmpty().trim()

        tvCategoryLabel = findViewById(R.id.tvCategoryLabel)
        tvCategory = findViewById(R.id.tvCategory)
        etSubjectName = findViewById(R.id.etSubjectName)
        btnSaveSubject = findViewById(R.id.btnSaveSubject)

        if (preselectedCategoryName.isNotBlank()) {
            tvCategoryLabel.visibility = View.VISIBLE
            tvCategory.visibility = View.VISIBLE
            tvCategory.text = preselectedCategoryName
        } else {
            tvCategoryLabel.visibility = View.GONE
            tvCategory.visibility = View.GONE
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        btnSaveSubject.setOnClickListener {
            saveSubject()
        }
    }

    override fun onResume() {
        super.onResume()
        SessionGuard.ensureAdmin(this)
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

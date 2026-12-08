package com.example.modulku

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.StoreCategoryRequest
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminAddCategoryActivity : AppCompatActivity() {

    private lateinit var etCategoryName: EditText
    private lateinit var btnSaveCategory: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        setContentView(R.layout.activity_admin_add_category)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        etCategoryName = findViewById(R.id.etCategoryName)
        btnSaveCategory = findViewById(R.id.btnSaveCategory)

        val italicHint = SpannableString("Masukkan nama kategori").apply {
            setSpan(StyleSpan(Typeface.ITALIC), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        etCategoryName.hint = italicHint

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        btnSaveCategory.setOnClickListener {
            saveCategory()
        }
    }

    override fun onResume() {
        super.onResume()
        SessionGuard.ensureAdmin(this)
    }

    private fun saveCategory() {
        val categoryName = etCategoryName.text.toString().trim()
        if (categoryName.isEmpty()) {
            etCategoryName.error = "Nama kategori wajib diisi"
            etCategoryName.requestFocus()
            return
        }

        btnSaveCategory.isEnabled = false
        btnSaveCategory.text = "Menyimpan..."

        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.createCategory(
                    StoreCategoryRequest(name = categoryName)
                )
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminAddCategoryActivity,
                        res.body()?.message ?: "Kategori berhasil ditambahkan.",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminAddCategoryActivity, res)) return@launch
                    Toast.makeText(
                        this@AdminAddCategoryActivity,
                        ApiErrorParser.parse(res),
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminAddCategoryActivity,
                    "Gagal menyimpan kategori: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                btnSaveCategory.isEnabled = true
                btnSaveCategory.text = "Simpan Kategori"
            }
        }
    }
}

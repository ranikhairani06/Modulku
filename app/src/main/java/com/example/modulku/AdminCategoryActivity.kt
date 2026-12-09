package com.example.modulku

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.Category
import com.example.modulku.data.model.StoreCategoryRequest
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminCategoryActivity : AppCompatActivity() {

    private lateinit var categoryContainer: LinearLayout
    private val categories = mutableListOf<Category>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_admin_category)

        categoryContainer = findViewById(R.id.categoryContainer)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnAddCategory).setOnClickListener {
            startActivity(Intent(this, AdminAddCategoryActivity::class.java))
        }

        loadCategories()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        if (::categoryContainer.isInitialized) {
            loadCategories()
        }
    }

    private fun loadCategories() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getCategories(all = 1)
                if (res.isSuccessful && res.body() != null) {
                    categories.clear()
                    categories.addAll(res.body()!!.data)
                    renderCategories()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminCategoryActivity, res)) return@launch
                    Toast.makeText(this@AdminCategoryActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminCategoryActivity,
                    "Gagal memuat kategori: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun renderCategories() {
        categoryContainer.removeAllViews()

        if (categories.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Belum ada kategori di server."
                textSize = 14f
                setTextColor(Color.rgb(85, 89, 101))
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = getDrawable(R.drawable.bg_home_card)
            }
            categoryContainer.addView(emptyTv)
            return
        }

        categories.forEach { category ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(12), dp(16), dp(12))
                background = getDrawable(R.drawable.bg_home_card)
                minimumHeight = dp(80)
                isClickable = true
                isFocusable = true
                setOnClickListener { showEditCategoryDialog(category) }
            }

            val icon = ImageView(this).apply {
                setImageResource(R.drawable.ic_book)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = getDrawable(R.drawable.bg_admin_icon)
                contentDescription = null
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(16)
                }
            }

            val name = TextView(this).apply {
                text = category.name
                textSize = 16f
                setTextColor(Color.rgb(32, 33, 39))
                typeface = resources.getFont(R.font.poppins_semibold)
            }

            val countInfo = TextView(this).apply {
                val matCount = category.materialsCount ?: 0
                text = category.description?.takeIf { it.isNotBlank() } ?: "$matCount materi"
                textSize = 12f
                setTextColor(Color.rgb(85, 89, 101))
                typeface = resources.getFont(R.font.poppins_regular)
                maxLines = 1
            }

            textCol.addView(name)
            textCol.addView(countInfo)

            val deleteButton = ImageView(this).apply {
                setImageResource(R.drawable.ic_delete_trash)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(8), dp(8), dp(8), dp(8))
                contentDescription = "Hapus ${category.name}"
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
                setOnClickListener { showDeleteConfirmation(category) }
            }

            card.addView(icon)
            card.addView(textCol)
            card.addView(deleteButton)

            val cardParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(80)
            ).apply { bottomMargin = dp(16) }

            categoryContainer.addView(card, cardParams)
        }
    }

    private fun showEditCategoryDialog(category: Category) {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (8 * density).toInt(), pad, 0)
        }

        val etName = EditText(this).apply {
            hint = "Nama kategori"
            setText(category.name)
        }
        val etDescription = EditText(this).apply {
            hint = "Deskripsi (opsional)"
            setText(category.description.orEmpty())
        }
        container.addView(etName)
        container.addView(etDescription)

        AlertDialog.Builder(this)
            .setTitle("Edit Kategori")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val newName = etName.text.toString().trim()
                val newDesc = etDescription.text.toString().trim().ifBlank { null }
                if (newName.isEmpty()) {
                    Toast.makeText(this, "Nama kategori wajib diisi", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                updateCategory(category.id, newName, newDesc)
            }
            .show()
    }

    private fun updateCategory(categoryId: Int, name: String, description: String?) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.updateCategory(
                    categoryId,
                    StoreCategoryRequest(name = name, description = description)
                )
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminCategoryActivity,
                        res.body()?.message ?: "Kategori berhasil diperbarui",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadCategories()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminCategoryActivity, res)) return@launch
                    Toast.makeText(this@AdminCategoryActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminCategoryActivity,
                    "Gagal memperbarui kategori: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showDeleteConfirmation(category: Category) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Kategori")
            .setMessage("Apakah kamu yakin ingin menghapus kategori ${category.name}?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                deleteCategory(category.id)
            }
            .show()
    }

    private fun deleteCategory(categoryId: Int) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.deleteCategory(categoryId)
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminCategoryActivity,
                        res.body()?.message ?: "Kategori berhasil dihapus",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadCategories()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminCategoryActivity, res)) return@launch
                    Toast.makeText(this@AdminCategoryActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminCategoryActivity,
                    "Gagal menghapus kategori: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

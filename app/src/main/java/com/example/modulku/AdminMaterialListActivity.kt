package com.example.modulku

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.Material
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminMaterialListActivity : AppCompatActivity() {

    private lateinit var materialContainer: LinearLayout

    private var categoryId = -1
    private var categoryName = "Kategori"
    private var subjectId = -1
    private var subjectName = "Matematika"

    private val materials = mutableListOf<Material>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_admin_material_list)

        categoryId = intent.getIntExtra("CATEGORY_ID", -1)
        categoryName = intent.getStringExtra("CATEGORY_NAME") ?: "Kategori"
        subjectId = intent.getIntExtra("SUBJECT_ID", -1)
        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Matematika"

        materialContainer = findViewById(R.id.materialContainer)

        findViewById<TextView>(R.id.tvPageTitle).text = "Daftar Materi $subjectName"
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnAddMaterial).setOnClickListener {
            startActivity(Intent(this, AdminAddMaterialActivity::class.java).apply {
                putExtra("CATEGORY_ID", categoryId)
                putExtra("CATEGORY_NAME", categoryName)
                putExtra("SUBJECT_ID", subjectId)
                putExtra("SUBJECT_NAME", subjectName)
            })
        }

        loadMaterials()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        if (::materialContainer.isInitialized) {
            loadMaterials()
        }
    }

    private fun loadMaterials() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getMaterials(
                    categoryId = categoryId.takeIf { it > 0 },
                    subjectId = subjectId.takeIf { it > 0 },
                    perPage = 100
                )
                if (res.isSuccessful && res.body() != null) {
                    materials.clear()
                    materials.addAll(res.body()!!.data)
                    renderMaterials()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminMaterialListActivity, res)) return@launch
                    Toast.makeText(this@AdminMaterialListActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminMaterialListActivity,
                    "Gagal memuat materi: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun renderMaterials() {
        materialContainer.removeAllViews()

        if (materials.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Belum ada materi untuk $subjectName ($categoryName)."
                textSize = 14f
                setTextColor(Color.rgb(85, 89, 101))
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = getDrawable(R.drawable.bg_home_card)
            }
            materialContainer.addView(emptyTv)
            return
        }

        materials.forEach { mat ->
            val types = buildList {
                if (!mat.content.isNullOrBlank()) add("Teks")
                if (!mat.pdfUrl.isNullOrBlank()) add("PDF")
                if (!mat.videoUrl.isNullOrBlank()) add("Video")
            }.joinToString(" · ").ifBlank { "Materi" }

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), 0, dp(12), 0)
                background = getDrawable(R.drawable.bg_home_card)
                setOnClickListener { showMaterialDetailDialog(mat) }
            }

            val icon = ImageView(this).apply {
                setImageResource(R.drawable.ic_book)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = getDrawable(R.drawable.bg_admin_icon)
                contentDescription = null
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            }

            val name = TextView(this).apply {
                text = "${mat.title}\n${mat.category?.name ?: categoryName} · $types"
                textSize = 14f
                setTextColor(Color.rgb(32, 33, 39))
                maxLines = 2
                gravity = Gravity.CENTER_VERTICAL
                typeface = ResourcesCompat.getFont(this@AdminMaterialListActivity, R.font.poppins_semibold)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(16)
                }
            }

            val editButton = TextView(this).apply {
                text = "✎"
                textSize = 25f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(64, 88, 229))
                contentDescription = "Edit ${mat.title}"
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(48))
                setOnClickListener {
                    openEditMaterial(mat)
                }
            }

            val deleteButton = ImageView(this).apply {
                setImageResource(R.drawable.ic_delete_trash)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(6), dp(6), dp(6), dp(6))
                contentDescription = "Hapus ${mat.title}"
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                setOnClickListener {
                    showDeleteConfirmation(mat)
                }
            }

            card.addView(icon)
            card.addView(name)
            card.addView(editButton)
            card.addView(deleteButton)

            val cardParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(80)
            ).apply { bottomMargin = dp(16) }

            materialContainer.addView(card, cardParams)
        }
    }

    private fun openEditMaterial(mat: Material) {
        startActivity(Intent(this, AdminAddMaterialActivity::class.java).apply {
            putExtra("MATERIAL_ID", mat.id)
            putExtra("CATEGORY_ID", mat.categoryId)
            putExtra("CATEGORY_NAME", mat.category?.name ?: categoryName)
            putExtra("SUBJECT_ID", mat.subjectId)
            putExtra("SUBJECT_NAME", mat.subject?.name ?: subjectName)
        })
    }

    private fun showMaterialDetailDialog(mat: Material) {
        val detail = buildString {
            appendLine("Kategori: ${mat.category?.name ?: categoryName}")
            appendLine("Mata Pelajaran: ${mat.subject?.name ?: subjectName}")
            if (!mat.description.isNullOrBlank()) appendLine("\nDeskripsi:\n${mat.description}")
            if (!mat.content.isNullOrBlank()) appendLine("\nIsi:\n${mat.content}")
            if (!mat.pdfUrl.isNullOrBlank()) appendLine("\nPDF: ${RetrofitClient.resolveFileUrl(mat.pdfUrl)}")
            if (!mat.videoUrl.isNullOrBlank()) appendLine("\nVideo: ${RetrofitClient.resolveFileUrl(mat.videoUrl)}")
        }.trim()

        AlertDialog.Builder(this)
            .setTitle(mat.title)
            .setMessage(detail)
            .setNeutralButton("Edit") { _, _ -> openEditMaterial(mat) }
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun showDeleteConfirmation(mat: Material) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Materi")
            .setMessage("Apakah kamu yakin ingin menghapus materi \"${mat.title}\"?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                deleteMaterial(mat.id)
            }
            .show()
    }

    private fun deleteMaterial(materialId: Int) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.deleteMaterial(materialId)
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminMaterialListActivity,
                        res.body()?.message ?: "Materi berhasil dihapus.",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadMaterials()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminMaterialListActivity, res)) return@launch
                    Toast.makeText(this@AdminMaterialListActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminMaterialListActivity,
                    "Gagal menghapus materi: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

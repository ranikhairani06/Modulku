package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.local.SessionManager
import com.example.modulku.data.model.Category
import com.example.modulku.data.model.Material
import com.example.modulku.data.model.SiswaDashboardData
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class HomeActivity : AppCompatActivity() {

    private lateinit var tvStudentGreeting: TextView
    private lateinit var tvHomeAvatar: TextView
    private lateinit var tvLastOpenedTitle: TextView
    private lateinit var tvLastOpenedSubtitle: TextView
    private lateinit var categoryContainer: LinearLayout

    private var categories: List<Category> = emptyList()
    private var dashboardData: SiswaDashboardData? = null
    private var hasLoadedCategoriesFromServer = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_home)

        tvStudentGreeting = findViewById(R.id.tvStudentGreeting)
        tvHomeAvatar = findViewById(R.id.tvHomeAvatar)
        tvLastOpenedTitle = findViewById(R.id.tvLastOpenedTitle)
        tvLastOpenedSubtitle = findViewById(R.id.tvLastOpenedSubtitle)
        categoryContainer = findViewById(R.id.categoryContainer)

        bindHeaderFromSession()
        bindLastOpened()

        categories = SessionManager.getCachedCategories()
        renderCategories()

        tvHomeAvatar.setOnClickListener { showBookmarksAndProgressMenu() }

        findViewById<View>(R.id.cardLastOpened).setOnClickListener {
            val last = SessionManager.getLastOpenedMaterial()
            if (last != null) {
                startActivity(Intent(this, DetailMaterialActivity::class.java).apply {
                    putExtra("MATERIAL_ID", last.materialId)
                    putExtra("MATERIAL_TITLE", last.materialTitle)
                    putExtra("MATERIAL_CONTENT", last.materialContent)
                    putExtra("MATERIAL_DESCRIPTION", last.materialDescription)
                    putExtra("MATERIAL_PDF_URL", last.pdfUrl)
                    putExtra("MATERIAL_VIDEO_URL", last.videoUrl)
                    putExtra("CATEGORY_ID", last.categoryId)
                    putExtra("CATEGORY_NAME", last.categoryName)
                    putExtra("SUBJECT_ID", last.subjectId)
                    putExtra("SUBJECT_NAME", last.subjectName)
                })
            } else {
                Toast.makeText(this, "Belum ada materi yang dibuka.", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<View>(R.id.navRiwayat).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        findViewById<View>(R.id.navProfil).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureSiswa(this)) return
        bindHeaderFromSession()
        bindLastOpened()
        loadHomeData()
    }

    private fun openSubjects(category: Category) {
        startActivity(Intent(this, SubjectsActivity::class.java).apply {
            putExtra("CATEGORY_ID", category.id)
            putExtra("CATEGORY_NAME", category.name)
        })
    }

    private fun renderCategories() {
        categoryContainer.removeAllViews()

        if (categories.isEmpty()) {
            val emptyCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = getDrawable(R.drawable.bg_home_card)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val emptyTv = TextView(this).apply {
                text = if (hasLoadedCategoriesFromServer) {
                    "Belum ada kategori tersedia."
                } else {
                    "Memuat daftar kategori..."
                }
                textSize = 14f
                setTextColor(Color.rgb(85, 89, 101))
                typeface = ResourcesCompat.getFont(this@HomeActivity, R.font.poppins_regular)
            }
            emptyCard.addView(emptyTv)
            categoryContainer.addView(emptyCard)
            return
        }

        val rows = categories.chunked(2)
        rows.forEachIndexed { rowIndex, rowItems ->
            val topMarginPx = if (rowIndex == 0) 0 else dp(16)
            if (rowItems.size == 1) {
                val card = buildCategoryCard(rowItems[0]).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(88)
                    ).apply { topMargin = topMarginPx }
                }
                categoryContainer.addView(card)
            } else {
                val rowLayout = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = topMarginPx }
                }

                val leftCard = buildCategoryCard(rowItems[0]).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(88), 1f).apply {
                        marginEnd = dp(8)
                    }
                }
                val rightCard = buildCategoryCard(rowItems[1]).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(88), 1f).apply {
                        marginStart = dp(8)
                    }
                }

                rowLayout.addView(leftCard)
                rowLayout.addView(rightCard)
                categoryContainer.addView(rowLayout)
            }
        }
    }

    private fun buildCategoryCard(category: Category): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = getDrawable(R.drawable.bg_home_card)
            isClickable = true
            isFocusable = true
            setOnClickListener { openSubjects(category) }
        }

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_book)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = null
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
        }

        val nameTv = TextView(this).apply {
            text = category.name
            textSize = 16f
            setTextColor(Color.rgb(32, 33, 39))
            typeface = ResourcesCompat.getFont(this@HomeActivity, R.font.poppins_semibold)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }

        card.addView(icon)
        card.addView(nameTv)
        return card
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        internal fun findCategoryByName(categories: List<Category>, targetName: String): Category? {
            val normalizedTarget = targetName.trim().replace(Regex("\\s+"), " ")
            return categories.firstOrNull {
                it.name.trim().replace(Regex("\\s+"), " ").equals(normalizedTarget, ignoreCase = true)
            }
        }
    }

    private fun bindHeaderFromSession() {
        val fullName = SessionManager.getName().trim()
        val firstName = fullName.split(Regex("\\s+")).firstOrNull()?.ifBlank { "Siswa" } ?: "Siswa"
        tvStudentGreeting.text = "Halo, $firstName!"
        tvHomeAvatar.text = SessionManager.getInitials()
    }

    private fun bindLastOpened() {
        val last = SessionManager.getLastOpenedMaterial()
        if (last != null) {
            tvLastOpenedTitle.text = last.materialTitle
            tvLastOpenedSubtitle.text = "${last.categoryName} · ${last.subjectName}"
        } else if (dashboardData != null) {
            val d = dashboardData!!
            tvLastOpenedTitle.text = "Progres Belajar: ${d.completedMaterials}/${d.totalMaterials} materi"
            tvLastOpenedSubtitle.text = "${d.bookmarksCount} bookmark · Rata-rata kuis ${d.averageScore}"
        } else {
            tvLastOpenedTitle.text = "Belum ada materi dibuka"
            tvLastOpenedSubtitle.text = "Pilih kategori untuk mulai belajar"
        }
    }

    private fun loadHomeData() {
        lifecycleScope.launch {
            try {
                val dashRes = RetrofitClient.apiService.getSiswaDashboard()
                if (dashRes.isSuccessful && dashRes.body() != null) {
                    dashboardData = dashRes.body()!!.data
                    bindLastOpened()
                } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@HomeActivity, dashRes)) {
                    return@launch
                }
            } catch (_: Exception) {
                // Tetap tampilkan cache lokal jika offline
            }

            try {
                val catRes = RetrofitClient.apiService.getCategories(all = 1)
                if (catRes.isSuccessful && catRes.body() != null) {
                    categories = catRes.body()!!.data
                    hasLoadedCategoriesFromServer = true
                    SessionManager.saveCachedCategories(categories)
                    renderCategories()
                } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@HomeActivity, catRes)) {
                    return@launch
                } else if (categories.isEmpty()) {
                    hasLoadedCategoriesFromServer = true
                    renderCategories()
                }
            } catch (_: Exception) {
                // Tetap tampilkan cache lokal jika offline
                if (categories.isEmpty()) {
                    hasLoadedCategoriesFromServer = true
                    renderCategories()
                }
            }
        }
    }

    private fun showBookmarksAndProgressMenu() {
        val options = arrayOf(
            "Materi yang Di-bookmark",
            "Ringkasan Progres Belajar"
        )
        AlertDialog.Builder(this)
            .setTitle("Aktivitas Belajar")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showBookmarksDialog()
                    1 -> showProgressDialog()
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showBookmarksDialog() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getBookmarks(perPage = 50)
                if (!res.isSuccessful || res.body() == null) {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@HomeActivity, res)) return@launch
                    Toast.makeText(this@HomeActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    return@launch
                }
                val items: List<Material> = res.body()!!.data
                if (items.isEmpty()) {
                    Toast.makeText(this@HomeActivity, "Belum ada materi yang di-bookmark.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val labels = items.map { m ->
                    val subj = m.subject?.name ?: "Materi"
                    val cat = m.category?.name ?: ""
                    if (cat.isNotBlank()) "${m.title} ($cat · $subj)" else "${m.title} ($subj)"
                }.toTypedArray()

                AlertDialog.Builder(this@HomeActivity)
                    .setTitle("Materi Bookmark (${items.size})")
                    .setItems(labels) { _, idx ->
                        val m = items[idx]
                        startActivity(Intent(this@HomeActivity, DetailMaterialActivity::class.java).apply {
                            putExtra("MATERIAL_ID", m.id)
                            putExtra("MATERIAL_TITLE", m.title)
                            putExtra("MATERIAL_DESCRIPTION", m.description)
                            putExtra("MATERIAL_CONTENT", m.content)
                            putExtra("MATERIAL_PDF_URL", m.pdfUrl ?: m.pdfFullUrl)
                            putExtra("MATERIAL_VIDEO_URL", m.videoUrl ?: m.videoFullUrl)
                            putExtra("CATEGORY_ID", m.categoryId)
                            putExtra("CATEGORY_NAME", m.category?.name ?: "Materi")
                            putExtra("SUBJECT_ID", m.subjectId)
                            putExtra("SUBJECT_NAME", m.subject?.name ?: "Mata Pelajaran")
                        })
                    }
                    .setNegativeButton("Tutup", null)
                    .show()
            } catch (e: Exception) {
                Toast.makeText(this@HomeActivity, "Gagal memuat bookmark: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showProgressDialog() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getProgress()
                if (!res.isSuccessful || res.body() == null) {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@HomeActivity, res)) return@launch
                    Toast.makeText(this@HomeActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    return@launch
                }
                val p = res.body()!!.data
                val details = buildString {
                    appendLine("Total selesai: ${p.completedMaterials} / ${p.totalMaterials} (${p.percentage}%)")
                    if (p.subjects.isNotEmpty()) {
                        appendLine()
                        p.subjects.forEach { s ->
                            appendLine("• ${s.subjectName}: ${s.completedMaterials}/${s.totalMaterials} (${s.percentage}%)")
                        }
                    }
                }
                AlertDialog.Builder(this@HomeActivity)
                    .setTitle("Progres Belajar")
                    .setMessage(details.trim())
                    .setPositiveButton("Tutup", null)
                    .show()
            } catch (e: Exception) {
                Toast.makeText(this@HomeActivity, "Gagal memuat progres: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}

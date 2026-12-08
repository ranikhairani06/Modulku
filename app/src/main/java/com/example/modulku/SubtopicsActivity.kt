package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.Material
import com.example.modulku.data.model.Quiz
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class SubtopicsActivity : AppCompatActivity() {

    private lateinit var subtopicsContainer: LinearLayout
    private lateinit var tvCourseTitle: TextView

    private var categoryId = -1
    private var categoryName = "Kategori"
    private var subjectId = -1
    private var subjectName = "Mata Pelajaran"
    private val dynamicViews = mutableListOf<View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_subtopics)

        categoryId = intent.getIntExtra("CATEGORY_ID", -1)
        categoryName = intent.getStringExtra("CATEGORY_NAME") ?: "Kategori"
        subjectId = intent.getIntExtra("SUBJECT_ID", -1)
        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Mata Pelajaran"

        subtopicsContainer = findViewById(R.id.subtopicsContainer)
        tvCourseTitle = findViewById(R.id.tvCourseTitle)
        tvCourseTitle.text = subjectName

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.navBeranda).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            })
            finish()
        }
        findViewById<View>(R.id.navRiwayat).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
        findViewById<View>(R.id.navProfil).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        findViewById<View>(R.id.cardPythagoras).visibility = View.GONE
        findViewById<View>(R.id.cardRelasiFungsi).visibility = View.GONE
        findViewById<View>(R.id.cardLingkaran).visibility = View.GONE

        if (subjectId > 0) {
            loadMaterialsAndQuizzes()
        } else {
            Toast.makeText(this, "ID mata pelajaran tidak valid.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureSiswa(this)) return
        if (subjectId > 0) {
            loadMaterialsAndQuizzes()
        }
    }

    private fun loadMaterialsAndQuizzes() {
        lifecycleScope.launch {
            try {
                val matRes = RetrofitClient.apiService.getMaterials(
                    categoryId = categoryId.takeIf { it > 0 },
                    subjectId = subjectId,
                    perPage = 100
                )
                if (!matRes.isSuccessful || matRes.body() == null) {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@SubtopicsActivity, matRes)) return@launch
                    Toast.makeText(this@SubtopicsActivity, ApiErrorParser.parse(matRes), Toast.LENGTH_LONG).show()
                    return@launch
                }

                val quizRes = RetrofitClient.apiService.getQuizzes(
                    subjectId = subjectId,
                    perPage = 100
                )
                if (!quizRes.isSuccessful && ApiErrorParser.handleUnauthorizedIfNeeded(this@SubtopicsActivity, quizRes)) {
                    return@launch
                }

                val materials = matRes.body()!!.data
                val quizzes = quizRes.body()?.data.orEmpty()
                renderItems(materials, quizzes)
            } catch (e: Exception) {
                Toast.makeText(this@SubtopicsActivity, "Gagal memuat materi: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun renderItems(materials: List<Material>, quizzes: List<Quiz>) {
        dynamicViews.forEach { subtopicsContainer.removeView(it) }
        dynamicViews.clear()

        materials.forEach { material ->
            val types = buildList {
                if (!material.content.isNullOrBlank()) add("Teks")
                if (!material.pdfUrl.isNullOrBlank()) add("PDF")
                if (!material.videoUrl.isNullOrBlank()) add("Video")
            }.joinToString(" & ").ifBlank { "Materi" }

            val status = buildList {
                if (material.isCompleted == true) add("Selesai")
                if (material.isBookmarked == true) add("Bookmark")
            }.joinToString(" · ")

            val subtitle = if (status.isNotBlank()) "$types · $status" else "$categoryName · $types"
            val card = buildSubtopicCard(
                titleText = material.title,
                subtitleText = subtitle
            ) {
                openMaterial(material)
            }
            subtopicsContainer.addView(card)
            dynamicViews.add(card)
        }

        quizzes.forEach { quiz ->
            val durasi = quiz.duration?.let { "$it mnt" } ?: "Tanpa batas waktu"
            val soalCount = quiz.questionsCount ?: 0
            val card = buildSubtopicCard(
                titleText = quiz.title,
                subtitleText = "Kuis · $soalCount soal · $durasi · KKM ${quiz.passingScore}"
            ) {
                openQuiz(quiz)
            }
            subtopicsContainer.addView(card)
            dynamicViews.add(card)
        }

        if (materials.isEmpty() && quizzes.isEmpty()) {
            val card = buildSubtopicCard(
                titleText = "Belum ada submateri",
                subtitleText = "Materi atau kuis belum tersedia untuk $subjectName ($categoryName)"
            ) {}
            subtopicsContainer.addView(card)
            dynamicViews.add(card)
        }
    }

    private fun buildSubtopicCard(
        titleText: String,
        subtitleText: String,
        onClick: () -> Unit
    ): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = getDrawable(R.drawable.bg_home_card)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(88)
            ).apply { topMargin = dp(8) }
        }

        val title = TextView(this).apply {
            text = titleText
            textSize = 16f
            setTextColor(Color.rgb(32, 33, 39))
            typeface = ResourcesCompat.getFont(this@SubtopicsActivity, R.font.poppins_semibold)
            maxLines = 1
        }

        val subtitle = TextView(this).apply {
            text = subtitleText
            textSize = 14f
            setTextColor(Color.rgb(85, 89, 101))
            typeface = ResourcesCompat.getFont(this@SubtopicsActivity, R.font.poppins_regular)
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }

        card.addView(title)
        card.addView(subtitle)
        card.setOnClickListener { onClick() }
        return card
    }

    private fun openMaterial(material: Material) {
        startActivity(Intent(this, DetailMaterialActivity::class.java).apply {
            putExtra("MATERIAL_ID", material.id)
            putExtra("MATERIAL_TITLE", material.title)
            putExtra("MATERIAL_DESCRIPTION", material.description)
            putExtra("MATERIAL_CONTENT", material.content)
            putExtra("MATERIAL_PDF_URL", material.pdfUrl ?: material.pdfFullUrl)
            putExtra("MATERIAL_VIDEO_URL", material.videoUrl ?: material.videoFullUrl)
            putExtra("CATEGORY_ID", material.categoryId)
            putExtra("CATEGORY_NAME", material.category?.name ?: categoryName)
            putExtra("SUBJECT_ID", material.subjectId)
            putExtra("SUBJECT_NAME", material.subject?.name ?: subjectName)
        })
    }

    private fun openQuiz(quiz: Quiz) {
        startActivity(Intent(this, QuestionBankActivity::class.java).apply {
            putExtra("SUBJECT_ID", subjectId)
            putExtra("SUBJECT_NAME", subjectName)
            putExtra("QUIZ_ID", quiz.id)
            putExtra("MATERIAL_TITLE", quiz.title)
        })
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

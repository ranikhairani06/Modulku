package com.example.modulku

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
import com.example.modulku.data.model.Subject
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class SubjectsActivity : AppCompatActivity() {

    private lateinit var subjectsListContainer: LinearLayout
    private lateinit var tvHeaderGrade: TextView
    private lateinit var btnCariMateri: TextView

    private var categoryId = -1
    private var categoryName = "Kelas 8"
    private val dynamicCards = mutableListOf<View>()

    private val templateCardIds = listOf(
        R.id.cardMatematika,
        R.id.cardIPA,
        R.id.cardBahasaIndonesia,
        R.id.cardBahasaInggris,
        R.id.cardIPS
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_subjects)

        categoryId = intent.getIntExtra("CATEGORY_ID", -1)
        categoryName = intent.getStringExtra("CATEGORY_NAME") ?: "Kelas 8"

        subjectsListContainer = findViewById(R.id.subjectsListContainer)
        tvHeaderGrade = findViewById(R.id.tvHeaderGrade)
        btnCariMateri = findViewById(R.id.btnCariMateri)

        tvHeaderGrade.text = categoryName
        btnCariMateri.text = "Cari materi di $categoryName"

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        btnCariMateri.setOnClickListener {
            startActivity(Intent(this, SearchActivity::class.java).apply {
                putExtra("CATEGORY_ID", categoryId)
                putExtra("CATEGORY_NAME", categoryName)
            })
        }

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

        templateCardIds.forEach { findViewById<View>(it).visibility = View.GONE }
        loadSubjects()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureSiswa(this)) return
    }

    private fun loadSubjects() {
        lifecycleScope.launch {
            try {
                if (categoryId <= 0) {
                    val catRes = RetrofitClient.apiService.getCategories(all = 1)
                    if (catRes.isSuccessful && catRes.body() != null) {
                        val matched = HomeActivity.findCategoryByName(catRes.body()!!.data, categoryName)
                        if (matched != null) {
                            categoryId = matched.id
                            categoryName = matched.name
                            tvHeaderGrade.text = categoryName
                            btnCariMateri.text = "Cari materi di $categoryName"
                        }
                    } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@SubjectsActivity, catRes)) {
                        return@launch
                    }
                }

                if (categoryId <= 0) {
                    renderEmpty("Kategori $categoryName belum tersedia di server.")
                    return@launch
                }

                val subjRes = RetrofitClient.apiService.getSubjects(all = 1)
                if (!subjRes.isSuccessful || subjRes.body() == null) {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@SubjectsActivity, subjRes)) return@launch
                    Toast.makeText(this@SubjectsActivity, ApiErrorParser.parse(subjRes), Toast.LENGTH_LONG).show()
                    renderEmpty("Gagal memuat daftar mata pelajaran.")
                    return@launch
                }

                val materialCountBySubject = mutableMapOf<Int, Int>()
                val matRes = runCatching {
                    RetrofitClient.apiService.getMaterials(categoryId = categoryId, perPage = 100)
                }.getOrNull()
                if (matRes != null && matRes.isSuccessful && matRes.body() != null) {
                    matRes.body()!!.data.forEach { material ->
                        materialCountBySubject[material.subjectId] =
                            (materialCountBySubject[material.subjectId] ?: 0) + 1
                    }
                }

                renderSubjects(subjRes.body()!!.data, materialCountBySubject)
            } catch (e: Exception) {
                Toast.makeText(
                    this@SubjectsActivity,
                    "Gagal memuat mata pelajaran: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
                renderEmpty("Tidak dapat terhubung ke server.")
            }
        }
    }

    private fun renderEmpty(message: String) {
        dynamicCards.forEach { subjectsListContainer.removeView(it) }
        dynamicCards.clear()

        val emptyCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = getDrawable(R.drawable.bg_home_card)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }
        val tv = TextView(this).apply {
            text = message
            textSize = 14f
            setTextColor(Color.rgb(85, 89, 101))
            typeface = ResourcesCompat.getFont(this@SubjectsActivity, R.font.poppins_regular)
        }
        emptyCard.addView(tv)
        subjectsListContainer.addView(emptyCard)
        dynamicCards.add(emptyCard)
    }

    private fun renderSubjects(subjects: List<Subject>, materialCounts: Map<Int, Int>) {
        dynamicCards.forEach { subjectsListContainer.removeView(it) }
        dynamicCards.clear()

        if (subjects.isEmpty()) {
            renderEmpty("Belum ada mata pelajaran di server.")
            return
        }

        subjects.forEach { subject ->
            val countInCategory = materialCounts[subject.id] ?: 0
            val quizCount = subject.quizzesCount ?: 0
            val card = buildSubjectCard(subject, countInCategory, quizCount)
            subjectsListContainer.addView(card)
            dynamicCards.add(card)
        }
    }

    private fun buildSubjectCard(subject: Subject, materialCountInCategory: Int, quizCount: Int): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = getDrawable(R.drawable.bg_home_card)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(80)
            ).apply { topMargin = dp(16) }
        }

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_book)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = getDrawable(R.drawable.bg_subject_icon)
            contentDescription = null
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }

        val textBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(16)
            }
        }

        val title = TextView(this).apply {
            text = subject.name
            textSize = 16f
            setTextColor(Color.rgb(32, 33, 39))
            typeface = ResourcesCompat.getFont(this@SubjectsActivity, R.font.poppins_semibold)
            maxLines = 1
        }

        val desc = TextView(this).apply {
            text = "$materialCountInCategory materi di $categoryName · $quizCount kuis"
            textSize = 12f
            setTextColor(Color.rgb(69, 73, 87))
            typeface = ResourcesCompat.getFont(this@SubjectsActivity, R.font.poppins_regular)
            maxLines = 1
        }

        textBox.addView(title)
        textBox.addView(desc)

        val arrow = TextView(this).apply {
            text = "→"
            textSize = 24f
            setTextColor(Color.rgb(23, 25, 31))
            layoutParams = LinearLayout.LayoutParams(dp(24), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        card.addView(icon)
        card.addView(textBox)
        card.addView(arrow)

        card.setOnClickListener {
            startActivity(Intent(this, SubtopicsActivity::class.java).apply {
                putExtra("CATEGORY_ID", categoryId)
                putExtra("CATEGORY_NAME", categoryName)
                putExtra("SUBJECT_ID", subject.id)
                putExtra("SUBJECT_NAME", subject.name)
            })
        }

        return card
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

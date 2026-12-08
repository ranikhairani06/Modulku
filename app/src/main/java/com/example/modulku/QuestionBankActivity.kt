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
import com.example.modulku.data.model.Quiz
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class QuestionBankActivity : AppCompatActivity() {

    private lateinit var questionBankListContainer: LinearLayout
    private lateinit var tvBankMaterialTitle: TextView
    private lateinit var cardPackageTemplate: LinearLayout
    private lateinit var tvPackageTitle: TextView
    private lateinit var tvPackageMeta: TextView
    private lateinit var btnStartPractice: TextView

    private var subjectId = -1
    private var subjectName = "Mata Pelajaran"
    private var materialTitle = "Latihan Soal"
    private var filterMaterialTitle = ""
    private var preferredQuizId = -1
    private val extraCards = mutableListOf<View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_question_bank)

        subjectId = intent.getIntExtra("SUBJECT_ID", -1)
        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Mata Pelajaran"
        filterMaterialTitle = intent.getStringExtra("MATERIAL_TITLE")?.trim().orEmpty()
        materialTitle = filterMaterialTitle.ifEmpty { subjectName }
        preferredQuizId = intent.getIntExtra("QUIZ_ID", -1)

        questionBankListContainer = findViewById(R.id.questionBankListContainer)
        tvBankMaterialTitle = findViewById(R.id.tvBankMaterialTitle)
        cardPackageTemplate = findViewById(R.id.cardPackageTemplate)
        tvPackageTitle = findViewById(R.id.tvPackageTitle)
        tvPackageMeta = findViewById(R.id.tvPackageMeta)
        btnStartPractice = findViewById(R.id.btnStartPractice)

        tvBankMaterialTitle.text = materialTitle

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

        loadQuizzes()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureSiswa(this)) return
        loadQuizzes()
    }

    private fun loadQuizzes() {
        lifecycleScope.launch {
            try {
                if (preferredQuizId > 0 && subjectId <= 0) {
                    val detailRes = RetrofitClient.apiService.getQuizDetail(preferredQuizId)
                    if (detailRes.isSuccessful && detailRes.body() != null) {
                        val quiz = detailRes.body()!!.data
                        subjectName = quiz.subject?.name ?: subjectName
                        renderQuizzes(listOf(quiz))
                    } else {
                        if (ApiErrorParser.handleUnauthorizedIfNeeded(this@QuestionBankActivity, detailRes)) return@launch
                        Toast.makeText(this@QuestionBankActivity, ApiErrorParser.parse(detailRes), Toast.LENGTH_LONG).show()
                    }
                    return@launch
                }

                val res = RetrofitClient.apiService.getQuizzes(
                    subjectId = subjectId.takeIf { it > 0 },
                    perPage = 100
                )
                if (res.isSuccessful && res.body() != null) {
                    val quizzes = res.body()!!.data
                    val filtered = if (preferredQuizId <= 0 && filterMaterialTitle.isNotEmpty()) {
                        quizzes.filter { quiz ->
                            quiz.description?.trim().equals(filterMaterialTitle, ignoreCase = true)
                        }
                    } else {
                        quizzes
                    }
                    val ordered = if (preferredQuizId > 0) {
                        val preferred = filtered.filter { it.id == preferredQuizId }
                        val rest = filtered.filter { it.id != preferredQuizId }
                        preferred + rest
                    } else {
                        filtered
                    }
                    renderQuizzes(ordered)
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@QuestionBankActivity, res)) return@launch
                    Toast.makeText(this@QuestionBankActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@QuestionBankActivity, "Gagal memuat bank soal: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun renderQuizzes(quizzes: List<Quiz>) {
        extraCards.forEach { questionBankListContainer.removeView(it) }
        extraCards.clear()

        if (quizzes.isEmpty()) {
            cardPackageTemplate.visibility = View.VISIBLE
            tvPackageTitle.text = "Belum ada kuis"
            tvPackageMeta.text = if (filterMaterialTitle.isNotEmpty()) {
                "Belum ada latihan soal untuk materi $filterMaterialTitle"
            } else {
                "Admin belum menambahkan kuis untuk mata pelajaran ini"
            }
            btnStartPractice.text = "Belum Ada Soal"
            btnStartPractice.isEnabled = false
            btnStartPractice.alpha = 0.5f
            btnStartPractice.setOnClickListener(null)
            return
        }

        val first = quizzes.first()
        cardPackageTemplate.visibility = View.VISIBLE
        tvPackageTitle.text = first.title
        tvPackageMeta.text = formatQuizMeta(first)
        val hasQuestions = (first.questionsCount ?: 0) > 0
        btnStartPractice.isEnabled = hasQuestions
        btnStartPractice.alpha = if (hasQuestions) 1f else 0.5f
        btnStartPractice.text = when {
            !hasQuestions -> "Belum Ada Soal"
            first.activeAttempt != null -> "Lanjutkan Kuis"
            else -> "Mulai Latihan"
        }
        btnStartPractice.setOnClickListener {
            openQuiz(first)
        }

        quizzes.drop(1).forEach { quiz ->
            val card = buildQuizCard(quiz)
            questionBankListContainer.addView(card)
            extraCards.add(card)
        }
    }

    private fun formatQuizMeta(quiz: Quiz): String {
        val count = quiz.questionsCount ?: 0
        val duration = quiz.duration?.let { "$it menit" } ?: "Tanpa batas waktu"
        return "$count soal · $duration · KKM ${quiz.passingScore}"
    }

    private fun buildQuizCard(quiz: Quiz): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(144)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = getDrawable(R.drawable.bg_home_card)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }

        val title = TextView(this).apply {
            text = quiz.title
            textSize = 16f
            setTextColor(Color.rgb(32, 33, 39))
            typeface = ResourcesCompat.getFont(this@QuestionBankActivity, R.font.poppins_semibold)
        }

        val meta = TextView(this).apply {
            text = formatQuizMeta(quiz)
            textSize = 15f
            setTextColor(Color.rgb(32, 33, 39))
            typeface = ResourcesCompat.getFont(this@QuestionBankActivity, R.font.poppins_regular)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }

        val hasQuestions = (quiz.questionsCount ?: 0) > 0
        val btn = TextView(this).apply {
            text = if (hasQuestions) "Mulai Latihan" else "Belum Ada Soal"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = ResourcesCompat.getFont(this@QuestionBankActivity, R.font.poppins_semibold)
            background = getDrawable(R.drawable.bg_home_card)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#4058E5"))
            isEnabled = hasQuestions
            alpha = if (hasQuestions) 1f else 0.5f
            isClickable = hasQuestions
            isFocusable = hasQuestions
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply { topMargin = dp(8) }
            setOnClickListener {
                openQuiz(quiz)
            }
        }

        card.addView(title)
        card.addView(meta)
        card.addView(btn)
        return card
    }

    private fun openQuiz(quiz: Quiz) {
        startActivity(Intent(this, PracticeActivity::class.java).apply {
            putExtra("QUIZ_ID", quiz.id)
            putExtra("QUIZ_TITLE", quiz.title)
            putExtra("SUBJECT_ID", quiz.subjectId)
            putExtra("SUBJECT_NAME", quiz.subject?.name ?: subjectName)
            putExtra("PASSING_SCORE", quiz.passingScore)
        })
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

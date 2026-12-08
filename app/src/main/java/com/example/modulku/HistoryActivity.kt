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
import com.example.modulku.data.model.QuizAttempt
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class HistoryActivity : AppCompatActivity() {

    private lateinit var historyListContainer: LinearLayout
    private lateinit var cardHistoryTemplate: LinearLayout
    private lateinit var tvHistoryTitle: TextView
    private lateinit var tvHistorySubject: TextView
    private lateinit var tvHistoryMeta: TextView
    private lateinit var tvBestScore: TextView
    private lateinit var tvHistoryDate: TextView
    private lateinit var btnPracticeAgain: TextView

    private val extraCards = mutableListOf<View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_history)

        historyListContainer = findViewById(R.id.historyListContainer)
        cardHistoryTemplate = findViewById(R.id.cardHistoryTemplate)
        tvHistoryTitle = findViewById(R.id.tvHistoryTitle)
        tvHistorySubject = findViewById(R.id.tvHistorySubject)
        tvHistoryMeta = findViewById(R.id.tvHistoryMeta)
        tvBestScore = findViewById(R.id.tvBestScore)
        tvHistoryDate = findViewById(R.id.tvHistoryDate)
        btnPracticeAgain = findViewById(R.id.btnPracticeAgain)

        findViewById<View>(R.id.navBeranda).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            })
            finish()
        }

        findViewById<View>(R.id.navRiwayat).setOnClickListener {
            // Tetap di halaman riwayat
        }

        findViewById<View>(R.id.navProfil).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        loadHistoryFromServer()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureSiswa(this)) return
        loadHistoryFromServer()
    }

    private fun loadHistoryFromServer() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getAttempts(perPage = 100)
                if (res.isSuccessful && res.body() != null) {
                    renderHistory(selectBestAttemptsPerQuiz(res.body()!!.data))
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@HistoryActivity, res)) return@launch
                    Toast.makeText(this@HistoryActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    renderEmptyState("Gagal memuat riwayat dari server")
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@HistoryActivity,
                    "Gagal memuat riwayat: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
                renderEmptyState("Tidak dapat terhubung ke server")
            }
        }
    }

    private fun renderEmptyState(reason: String) {
        extraCards.forEach { historyListContainer.removeView(it) }
        extraCards.clear()

        cardHistoryTemplate.visibility = View.VISIBLE
        tvHistoryTitle.text = "Belum ada riwayat"
        tvHistorySubject.text = "Kerjakan kuis dari menu Beranda"
        tvBestScore.text = "—"
        tvHistoryMeta.text = reason
        tvHistoryDate.text = "Data riwayat diambil langsung dari server"
        btnPracticeAgain.text = "Latihan lagi"
        btnPracticeAgain.setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            })
            finish()
        }
    }

    private fun renderHistory(items: List<QuizAttempt>) {
        extraCards.forEach { historyListContainer.removeView(it) }
        extraCards.clear()

        if (items.isEmpty()) {
            renderEmptyState("Skor resmi muncul setelah Anda mengerjakan kuis")
            return
        }

        val first = items.first()
        cardHistoryTemplate.visibility = View.VISIBLE
        tvHistoryTitle.text = first.quiz?.title ?: "Kuis #${first.quizId}"
        tvHistorySubject.text = "KKM ${first.quiz?.passingScore ?: 70} · ${first.totalQuestions} soal"
        tvBestScore.text = if (first.status == "completed") first.scoreValue.toInt().toString() else "—"
        tvHistoryMeta.text = "Benar ${first.correctAnswers}/${first.totalQuestions} · ${passStatusText(first)}"
        tvHistoryDate.text = "${formatDate(first.completedAt ?: first.startedAt)} · ${attemptStatusText(first.status)}"
        cardHistoryTemplate.setOnClickListener { openResult(first) }
        btnPracticeAgain.text = if (first.status == "in_progress") "Lanjutkan kuis" else "Latihan lagi"
        btnPracticeAgain.setOnClickListener { openRetry(first) }

        items.drop(1).forEach { item ->
            val card = buildHistoryCard(item)
            historyListContainer.addView(card)
            extraCards.add(card)
        }
    }

    private fun selectBestAttemptsPerQuiz(items: List<QuizAttempt>): List<QuizAttempt> {
        return items
            .groupBy { it.quizId }
            .values
            .mapNotNull { attempts ->
                val completed = attempts.filter { it.status == "completed" }
                val candidates = completed.ifEmpty { attempts }
                candidates.maxWithOrNull(
                    compareBy<QuizAttempt>(
                        { it.scoreValue },
                        { it.correctAnswers },
                        { it.completedAt ?: it.startedAt ?: "" },
                        { it.id }
                    )
                )
            }
    }

    private fun buildHistoryCard(item: QuizAttempt): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = getDrawable(R.drawable.bg_home_card)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
            setOnClickListener { openResult(item) }
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val leftCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        leftCol.addView(TextView(this).apply {
            text = item.quiz?.title ?: "Kuis #${item.quizId}"
            textSize = 16f
            setTextColor(Color.rgb(32, 33, 39))
            typeface = ResourcesCompat.getFont(this@HistoryActivity, R.font.poppins_semibold)
        })

        leftCol.addView(TextView(this).apply {
            text = "KKM ${item.quiz?.passingScore ?: 70} · ${item.totalQuestions} soal"
            textSize = 12f
            setTextColor(Color.rgb(69, 73, 87))
            typeface = ResourcesCompat.getFont(this@HistoryActivity, R.font.poppins_regular)
        })

        val scoreTv = TextView(this).apply {
            text = if (item.status == "completed") item.scoreValue.toInt().toString() else "—"
            textSize = 32f
            setTextColor(Color.rgb(64, 88, 229))
            typeface = ResourcesCompat.getFont(this@HistoryActivity, R.font.poppins_bold)
        }

        headerRow.addView(leftCol)
        headerRow.addView(scoreTv)
        card.addView(headerRow)

        card.addView(TextView(this).apply {
            text = "Benar ${item.correctAnswers}/${item.totalQuestions} · ${passStatusText(item)}"
            textSize = 12f
            setTextColor(Color.rgb(69, 73, 87))
            typeface = ResourcesCompat.getFont(this@HistoryActivity, R.font.poppins_regular)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        })

        card.addView(TextView(this).apply {
            text = "${formatDate(item.completedAt ?: item.startedAt)} · ${attemptStatusText(item.status)}"
            textSize = 12f
            setTextColor(Color.rgb(32, 33, 39))
            typeface = ResourcesCompat.getFont(this@HistoryActivity, R.font.poppins_regular)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        })

        val retryBtn = TextView(this).apply {
            text = if (item.status == "in_progress") "Lanjutkan kuis" else "Latihan lagi"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(48, 77, 185))
            typeface = ResourcesCompat.getFont(this@HistoryActivity, R.font.poppins_semibold)
            background = getDrawable(R.drawable.bg_result_outline)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply { topMargin = dp(8) }
            setOnClickListener { openRetry(item) }
        }
        card.addView(retryBtn)

        return card
    }

    private fun openResult(item: QuizAttempt) {
        if (item.status != "completed") {
            openRetry(item)
            return
        }
        startActivity(Intent(this, ResultActivity::class.java).apply {
            putExtra("ATTEMPT_ID", item.id)
            putExtra("QUIZ_ID", item.quizId)
            putExtra("QUIZ_TITLE", item.quiz?.title ?: "Kuis #${item.quizId}")
            putExtra("TOTAL_QUESTIONS", item.totalQuestions)
            putExtra("CORRECT_ANSWERS", item.correctAnswers)
            putExtra("SCORE", item.scoreValue.toInt())
            putExtra("IS_PASSED", item.isPassed == true)
            putExtra("PASSING_SCORE", item.quiz?.passingScore ?: 70)
            putExtra("STATUS", item.status)
        })
    }

    private fun openRetry(item: QuizAttempt) {
        startActivity(Intent(this, PracticeActivity::class.java).apply {
            putExtra("QUIZ_ID", item.quizId)
            putExtra("QUIZ_TITLE", item.quiz?.title ?: "Kuis #${item.quizId}")
            putExtra("PASSING_SCORE", item.quiz?.passingScore ?: 70)
        })
        finish()
    }

    private fun passStatusText(item: QuizAttempt): String = when {
        item.status != "completed" -> "Belum selesai"
        item.isPassed == true -> "Lulus"
        else -> "Belum lulus"
    }

    private fun attemptStatusText(status: String): String = when (status) {
        "completed" -> "Selesai"
        else -> "Sedang berlangsung"
    }

    private fun formatDate(raw: String?): String = raw?.take(10) ?: "Baru saja"

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

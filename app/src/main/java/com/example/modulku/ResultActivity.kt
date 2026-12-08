package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class ResultActivity : AppCompatActivity() {

    private lateinit var tvPackageName: TextView
    private lateinit var tvCourseInfo: TextView
    private lateinit var tvScore: TextView
    private lateinit var tvTotalQuestions: TextView
    private lateinit var tvCorrect: TextView
    private lateinit var tvWrong: TextView

    private var attemptId = -1
    private var quizId = -1
    private var quizTitle = "Latihan Soal"
    private var subjectId = -1
    private var subjectName = "Mata Pelajaran"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_result)

        attemptId = intent.getIntExtra("ATTEMPT_ID", -1)
        quizId = intent.getIntExtra("QUIZ_ID", -1)
        quizTitle = intent.getStringExtra("QUIZ_TITLE") ?: "Latihan Soal"
        subjectId = intent.getIntExtra("SUBJECT_ID", -1)
        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Mata Pelajaran"

        val totalQuestions = intent.getIntExtra("TOTAL_QUESTIONS", 0)
        val correctAnswers = intent.getIntExtra("CORRECT_ANSWERS", 0)
        val score = intent.getIntExtra("SCORE", 0)
        val isPassed = intent.getBooleanExtra("IS_PASSED", false)
        val passingScore = intent.getIntExtra("PASSING_SCORE", 70)

        tvPackageName = findViewById(R.id.tvResultPackageName)
        tvCourseInfo = findViewById(R.id.tvResultCourseInfo)
        tvScore = findViewById(R.id.tvScore)
        tvTotalQuestions = findViewById(R.id.tvTotalQuestions)
        tvCorrect = findViewById(R.id.tvCorrect)
        tvWrong = findViewById(R.id.tvWrong)

        bindResult(quizTitle, totalQuestions, correctAnswers, score, isPassed, passingScore)

        if (attemptId > 0 && totalQuestions == 0) {
            loadAttemptDetail()
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnHistory).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
            finish()
        }

        findViewById<View>(R.id.btnRetry).setOnClickListener {
            if (quizId <= 0) {
                Toast.makeText(this, "ID kuis tidak tersedia.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(this, PracticeActivity::class.java).apply {
                putExtra("QUIZ_ID", quizId)
                putExtra("QUIZ_TITLE", quizTitle)
                putExtra("SUBJECT_ID", subjectId)
                putExtra("SUBJECT_NAME", subjectName)
                putExtra("PASSING_SCORE", passingScore)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        SessionGuard.ensureSiswa(this)
    }

    private fun bindResult(
        title: String,
        totalQuestions: Int,
        correctAnswers: Int,
        score: Int,
        isPassed: Boolean,
        passingScore: Int
    ) {
        val wrongAnswers = (totalQuestions - correctAnswers).coerceAtLeast(0)
        val statusText = if (isPassed) "Lulus" else "Belum Lulus"

        tvPackageName.text = title
        tvCourseInfo.text = "$subjectName · $statusText (KKM $passingScore)"
        tvScore.text = score.toString()
        tvTotalQuestions.text = "$totalQuestions soal"
        tvCorrect.text = "$correctAnswers benar"
        tvWrong.text = "$wrongAnswers salah"
    }

    private fun loadAttemptDetail() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getAttemptDetail(attemptId)
                if (res.isSuccessful && res.body() != null) {
                    val attempt = res.body()!!.data
                    quizId = attempt.quizId
                    quizTitle = attempt.quiz?.title ?: quizTitle
                    bindResult(
                        title = quizTitle,
                        totalQuestions = attempt.totalQuestions,
                        correctAnswers = attempt.correctAnswers,
                        score = attempt.scoreValue.toInt(),
                        isPassed = attempt.isPassed == true,
                        passingScore = attempt.quiz?.passingScore ?: 70
                    )
                } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@ResultActivity, res)) {
                    return@launch
                }
            } catch (_: Exception) {
            }
        }
    }
}

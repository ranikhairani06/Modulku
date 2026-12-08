package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.Question
import com.example.modulku.data.model.QuizAttempt
import com.example.modulku.data.model.SaveAnswerRequest
import com.example.modulku.data.model.SubmitAttemptRequest
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class PracticeActivity : AppCompatActivity() {

    private var quizId = -1
    private var quizTitle = "Latihan Soal"
    private var subjectId = -1
    private var subjectName = "Mata Pelajaran"
    private var passingScore = 70

    private var attemptId = -1
    private var questions: List<Question> = emptyList()
    private var currentIndex = 0
    private var isSubmitted = false
    private var examTimer: CountDownTimer? = null

    private val selectedOptionsMap = mutableMapOf<Int, Int>()

    private lateinit var tvPackageName: TextView
    private lateinit var tvQuestionNumber: TextView
    private lateinit var progressQuestion: ProgressBar
    private lateinit var tvQuestion: TextView
    private lateinit var layoutFeedback: LinearLayout
    private lateinit var tvFeedbackTitle: TextView
    private lateinit var tvFeedbackDescription: TextView
    private lateinit var btnNextQuestion: TextView

    private val optionIds = listOf(R.id.optionA, R.id.optionB, R.id.optionC, R.id.optionD)
    private val optionTextIds = listOf(R.id.tvOptionA, R.id.tvOptionB, R.id.tvOptionC, R.id.tvOptionD)
    private val optionIconIds = listOf(R.id.iconOptionA, R.id.iconOptionB, R.id.iconOptionC, R.id.iconOptionD)
    private val optionLetters = listOf("A", "B", "C", "D")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_practice)

        quizId = intent.getIntExtra("QUIZ_ID", -1)
        quizTitle = intent.getStringExtra("QUIZ_TITLE") ?: "Latihan Soal"
        subjectId = intent.getIntExtra("SUBJECT_ID", -1)
        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Mata Pelajaran"
        passingScore = intent.getIntExtra("PASSING_SCORE", 70)

        tvPackageName = findViewById(R.id.tvPackageName)
        tvQuestionNumber = findViewById(R.id.tvQuestionNumber)
        progressQuestion = findViewById(R.id.progressQuestion)
        tvQuestion = findViewById(R.id.tvQuestion)
        layoutFeedback = findViewById(R.id.layoutFeedback)
        tvFeedbackTitle = findViewById(R.id.tvFeedbackTitle)
        tvFeedbackDescription = findViewById(R.id.tvFeedbackDescription)
        btnNextQuestion = findViewById(R.id.btnNextQuestion)

        tvPackageName.text = quizTitle.uppercase()

        findViewById<View>(R.id.btnBack).setOnClickListener {
            if (currentIndex > 0) {
                currentIndex--
                renderQuestion()
            } else {
                finish()
            }
        }

        btnNextQuestion.setOnClickListener {
            onNextClicked()
        }

        if (quizId <= 0) {
            Toast.makeText(this, "ID kuis tidak valid.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        startQuizAttempt()
    }

    override fun onResume() {
        super.onResume()
        SessionGuard.ensureSiswa(this)
    }

    override fun onDestroy() {
        examTimer?.cancel()
        super.onDestroy()
    }

    private fun startQuizAttempt() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.startQuizAttempt(quizId)
                if (res.isSuccessful && res.body() != null) {
                    val data = res.body()!!.data
                    attemptId = data.attempt.id
                    quizTitle = data.quiz.title
                    passingScore = data.quiz.passingScore
                    questions = data.quiz.questions
                    tvPackageName.text = quizTitle.uppercase()

                    selectedOptionsMap.clear()
                    data.savedAnswers.forEach { saved ->
                        val optId = saved.selectedOptionId
                        if (optId != null) {
                            selectedOptionsMap[saved.questionId] = optId
                        }
                    }

                    if (questions.isEmpty()) {
                        Toast.makeText(
                            this@PracticeActivity,
                            "Kuis belum memiliki pertanyaan.",
                            Toast.LENGTH_LONG
                        ).show()
                        finish()
                        return@launch
                    }

                    progressQuestion.max = questions.size
                    val remaining = data.remainingSeconds
                    if (remaining != null && remaining > 0) {
                        startCountdown(remaining)
                    }
                    renderQuestion()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@PracticeActivity, res)) return@launch
                    Toast.makeText(this@PracticeActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    finish()
                }
            } catch (e: Exception) {
                Toast.makeText(this@PracticeActivity, "Gagal memulai kuis: ${e.message}", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    private fun startCountdown(remainingSeconds: Int) {
        examTimer?.cancel()
        examTimer = object : CountDownTimer(remainingSeconds * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val totalSec = (millisUntilFinished / 1000).toInt()
                val min = totalSec / 60
                val sec = totalSec % 60
                tvPackageName.text = String.format("%s · %02d:%02d", quizTitle.uppercase(), min, sec)
            }

            override fun onFinish() {
                if (!isSubmitted) {
                    Toast.makeText(
                        this@PracticeActivity,
                        "Waktu kuis habis. Mengirim jawaban...",
                        Toast.LENGTH_SHORT
                    ).show()
                    submitToServer()
                }
            }
        }.start()
    }

    private fun renderQuestion() {
        val question = questions[currentIndex]

        tvQuestion.text = question.questionText
        tvQuestionNumber.text = "Soal ${currentIndex + 1} dari ${questions.size}"
        progressQuestion.progress = currentIndex + 1
        layoutFeedback.visibility = View.GONE

        renderOptions(question)

        btnNextQuestion.text = if (currentIndex == questions.size - 1) {
            "Kirim jawaban"
        } else {
            "Soal berikutnya"
        }
    }

    private fun renderOptions(question: Question) {
        val opts = question.options.orEmpty()
        val selectedOptId = selectedOptionsMap[question.id]
        val hasCorrectnessInfo = opts.any { it.isCorrect != null }
        val correctIndex = opts.indexOfFirst { it.isCorrect == true }
        val selectedIndex = opts.indexOfFirst { it.id == selectedOptId }

        optionIds.forEachIndexed { index, viewId ->
            val container = findViewById<LinearLayout>(viewId)
            val tvOption = findViewById<TextView>(optionTextIds[index])
            val ivIcon = findViewById<ImageView>(optionIconIds[index])

            if (index < opts.size) {
                val opt = opts[index]
                container.visibility = View.VISIBLE
                tvOption.text = opt.optionText
                val isSelected = selectedOptId == opt.id

                if (selectedOptId != null && hasCorrectnessInfo) {
                    when {
                        opt.isCorrect == true -> {
                            container.background = createBackground("#EAF8EE", "#20A34A", 1.5f)
                            ivIcon.setImageResource(R.drawable.ic_option_correct)
                        }
                        isSelected && opt.isCorrect == false -> {
                            container.background = createBackground("#FDECEC", "#DC2626", 1.5f)
                            ivIcon.setImageResource(R.drawable.ic_option_wrong)
                        }
                        else -> {
                            container.background = createBackground("#FFFFFF", "#E4E7F0", 1f)
                            ivIcon.setImageResource(R.drawable.ic_option_empty)
                        }
                    }
                } else {
                    styleOptionCard(container, ivIcon, isSelected)
                }

                container.setOnClickListener {
                    selectedOptionsMap[question.id] = opt.id
                    renderOptions(question)
                    autosaveAnswer(question.id, opt.id)
                }
            } else {
                container.visibility = View.GONE
            }
        }

        if (selectedOptId != null && hasCorrectnessInfo && selectedIndex >= 0) {
            val isAnswerCorrect = opts[selectedIndex].isCorrect == true
            layoutFeedback.visibility = View.VISIBLE
            if (isAnswerCorrect) {
                layoutFeedback.background = createBackground("#EAF8EE", null, 0f)
                tvFeedbackTitle.text = "Tepat!"
                tvFeedbackTitle.setTextColor(Color.parseColor("#20A34A"))
                tvFeedbackDescription.text = "Jawaban kamu benar."
            } else {
                val correctLetter = optionLetters.getOrNull(correctIndex) ?: "-"
                layoutFeedback.background = createBackground("#FDECEC", null, 0f)
                tvFeedbackTitle.text = "Belum tepat"
                tvFeedbackTitle.setTextColor(Color.parseColor("#DC2626"))
                tvFeedbackDescription.text = "Jawaban yang benar: $correctLetter."
            }
        } else {
            layoutFeedback.visibility = View.GONE
        }
    }

    private fun styleOptionCard(container: LinearLayout, icon: ImageView, isSelected: Boolean) {
        val bg = if (isSelected) "#EEF2FF" else "#FFFFFF"
        val stroke = if (isSelected) "#4058E5" else "#E4E7F0"
        val strokeWidthDp = if (isSelected) 1.5f else 1f
        container.background = createBackground(bg, stroke, strokeWidthDp)
        icon.setImageResource(if (isSelected) R.drawable.ic_option_selected else R.drawable.ic_option_empty)
    }

    private fun onNextClicked() {
        val question = questions[currentIndex]
        if (!selectedOptionsMap.containsKey(question.id)) {
            Toast.makeText(this, "Pilih salah satu jawaban terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }

        if (currentIndex < questions.size - 1) {
            currentIndex++
            renderQuestion()
        } else {
            submitToServer()
        }
    }

    private fun autosaveAnswer(questionId: Int, optionId: Int) {
        if (attemptId <= 0 || isSubmitted) return
        lifecycleScope.launch {
            val res = runCatching {
                RetrofitClient.apiService.saveAttemptAnswer(
                    attemptId,
                    SaveAnswerRequest(
                        questionId = questionId,
                        selectedOptionId = optionId
                    )
                )
            }.getOrNull() ?: return@launch

            if (!res.isSuccessful && ApiErrorParser.handleUnauthorizedIfNeeded(this@PracticeActivity, res)) {
                return@launch
            }
        }
    }

    private fun submitToServer() {
        if (isSubmitted || attemptId <= 0) return
        btnNextQuestion.isEnabled = false
        btnNextQuestion.text = "Mengirim..."

        val answerList = selectedOptionsMap.map { (qid, optId) ->
            SaveAnswerRequest(questionId = qid, selectedOptionId = optId)
        }

        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.submitQuizAttempt(
                    attemptId,
                    SubmitAttemptRequest(answers = answerList)
                )

                if (res.isSuccessful && res.body() != null) {
                    isSubmitted = true
                    examTimer?.cancel()
                    val attempt = res.body()!!.data
                    onSubmitSuccess(attempt)
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@PracticeActivity, res)) return@launch
                    Toast.makeText(this@PracticeActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    btnNextQuestion.isEnabled = true
                    btnNextQuestion.text = "Kirim jawaban"
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@PracticeActivity,
                    "Gagal mengirim jawaban: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
                btnNextQuestion.isEnabled = true
                btnNextQuestion.text = "Kirim jawaban"
            }
        }
    }

    private fun onSubmitSuccess(attempt: QuizAttempt) {
        val intent = Intent(this, ResultActivity::class.java).apply {
            putExtra("ATTEMPT_ID", attempt.id)
            putExtra("QUIZ_ID", attempt.quizId)
            putExtra("QUIZ_TITLE", attempt.quiz?.title ?: quizTitle)
            putExtra("SUBJECT_ID", subjectId)
            putExtra("SUBJECT_NAME", subjectName)
            putExtra("TOTAL_QUESTIONS", attempt.totalQuestions)
            putExtra("CORRECT_ANSWERS", attempt.correctAnswers)
            putExtra("SCORE", attempt.scoreValue.toInt())
            putExtra("SCORE_DOUBLE", attempt.scoreValue)
            putExtra("IS_PASSED", attempt.isPassed == true)
            putExtra("PASSING_SCORE", attempt.quiz?.passingScore ?: passingScore)
            putExtra("STATUS", attempt.status)
        }
        startActivity(intent)
        finish()
    }

    private fun createBackground(
        color: String,
        strokeColor: String?,
        strokeWidthDp: Float = 1f
    ): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = 14f * density
            if (!strokeColor.isNullOrBlank() && strokeWidthDp > 0f) {
                setStroke((strokeWidthDp * density).toInt().coerceAtLeast(1), Color.parseColor(strokeColor))
            }
        }
    }
}

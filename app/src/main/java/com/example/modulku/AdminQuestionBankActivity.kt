package com.example.modulku

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.Question
import com.example.modulku.data.model.Quiz
import com.example.modulku.data.model.QuizAttempt
import com.example.modulku.data.model.StoreQuestionOptionInput
import com.example.modulku.data.model.UpdateQuizQuestionRequest
import com.example.modulku.data.model.UpdateQuizRequest
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminQuestionBankActivity : AppCompatActivity() {

    private lateinit var questionBankContainer: LinearLayout

    private var categoryId = -1
    private var categoryName = "Kategori"
    private var subjectId = -1
    private var subjectName = "Matematika"
    private var materialId = -1
    private var materialTitle = ""

    private val quizzes = mutableListOf<Quiz>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        setContentView(R.layout.activity_admin_question_bank)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        categoryId = intent.getIntExtra("CATEGORY_ID", -1)
        categoryName = intent.getStringExtra("CATEGORY_NAME") ?: "Kategori"
        subjectId = intent.getIntExtra("SUBJECT_ID", -1)
        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Matematika"
        materialId = intent.getIntExtra("MATERIAL_ID", -1)
        materialTitle = intent.getStringExtra("MATERIAL_TITLE")?.trim().orEmpty()

        questionBankContainer = findViewById(R.id.questionBankContainer)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        val bankTitle = if (materialTitle.isNotEmpty()) {
            "Bank Soal $materialTitle"
        } else {
            "Bank Soal $subjectName"
        }
        findViewById<TextView>(R.id.tvPageTitle).text = bankTitle

        findViewById<View>(R.id.btnAddQuestion).setOnClickListener {
            startActivity(Intent(this, AdminAddQuestionActivity::class.java).apply {
                putExtra("CATEGORY_ID", categoryId)
                putExtra("CATEGORY_NAME", categoryName)
                putExtra("SUBJECT_ID", subjectId)
                putExtra("SUBJECT_NAME", subjectName)
                putExtra("MATERIAL_ID", materialId)
                putExtra("MATERIAL_TITLE", materialTitle)
            })
        }

        loadQuizzes()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        loadQuizzes()
    }

    private fun loadQuizzes() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getQuizzes(
                    subjectId = subjectId.takeIf { it > 0 },
                    perPage = 100
                )
                if (res.isSuccessful && res.body() != null) {
                    val fetched = res.body()!!.data
                    val filtered = if (materialTitle.isNotEmpty()) {
                        fetched.filter { quiz ->
                            val desc = quiz.description?.trim().orEmpty()
                            desc.equals(materialTitle, ignoreCase = true) ||
                                desc.contains(materialTitle, ignoreCase = true)
                        }
                    } else {
                        fetched
                    }
                    quizzes.clear()
                    quizzes.addAll(filtered)
                    renderQuizzes()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionBankActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionBankActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminQuestionBankActivity,
                    "Gagal memuat bank soal: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun renderQuizzes() {
        questionBankContainer.removeAllViews()

        if (quizzes.isEmpty()) {
            val emptyCard = layoutInflater.inflate(
                R.layout.item_admin_question_bank,
                questionBankContainer,
                false
            )
            emptyCard.findViewById<TextView>(R.id.tvExerciseName).text = "Belum ada Soal"
            emptyCard.findViewById<TextView>(R.id.tvSubject).text = subjectName
            emptyCard.findViewById<TextView>(R.id.tvMaterialClass).text =
                if (materialTitle.isNotEmpty()) {
                    "Belum ada soal untuk $materialTitle. Tekan \"Tambah Soal\" di bawah untuk membuat soal baru."
                } else {
                    "Tekan \"Tambah Soal\" di bawah untuk membuat soal baru."
                }
            emptyCard.findViewById<View>(R.id.btnEdit).visibility = View.GONE
            emptyCard.findViewById<View>(R.id.btnDelete).visibility = View.GONE
            questionBankContainer.addView(emptyCard)
            return
        }

        quizzes.forEach { quiz ->
            val card = layoutInflater.inflate(
                R.layout.item_admin_question_bank,
                questionBankContainer,
                false
            )
            val qCount = quiz.questionsCount ?: 0
            val submaterialLabel = quiz.description?.takeIf { it.isNotBlank() } ?: materialTitle.ifBlank { subjectName }

            card.findViewById<TextView>(R.id.tvExerciseName).text = quiz.title
            card.findViewById<TextView>(R.id.tvSubject).text = "$subjectName · $qCount soal"
            card.findViewById<TextView>(R.id.tvMaterialClass).text = "$submaterialLabel · $categoryName"

            card.findViewById<TextView>(R.id.btnEdit).setOnClickListener {
                showQuizActions(quiz)
            }

            card.findViewById<View>(R.id.btnDelete).setOnClickListener {
                confirmDeleteQuiz(quiz)
            }

            questionBankContainer.addView(card)
        }
    }

    private fun showQuizActions(quiz: Quiz) {
        val actions = arrayOf(
            "Tambah Soal ke Kuis Ini",
            "Lihat & Kelola Soal (${quiz.questionsCount ?: 0})",
            "Edit Info Kuis",
            "Lihat Hasil Pengerjaan Siswa"
        )
        AlertDialog.Builder(this)
            .setTitle(quiz.title)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> {
                        startActivity(Intent(this, AdminAddQuestionActivity::class.java).apply {
                            putExtra("CATEGORY_NAME", categoryName)
                            putExtra("SUBJECT_ID", quiz.subjectId)
                            putExtra("SUBJECT_NAME", quiz.subject?.name ?: subjectName)
                            putExtra("MATERIAL_TITLE", materialTitle)
                            putExtra("EXISTING_QUIZ_ID", quiz.id)
                            putExtra("EXISTING_QUIZ_TITLE", quiz.title)
                            putExtra("EXISTING_QUIZ_DESCRIPTION", quiz.description)
                        })
                    }
                    1 -> loadQuizQuestions(quiz)
                    2 -> showEditQuizDialog(quiz)
                    3 -> loadQuizAttempts(quiz)
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun loadQuizQuestions(quiz: Quiz) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getQuizDetail(quiz.id)
                if (!res.isSuccessful || res.body() == null) {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionBankActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionBankActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    return@launch
                }
                val questions = res.body()!!.data.questions.orEmpty()
                if (questions.isEmpty()) {
                    Toast.makeText(this@AdminQuestionBankActivity, "Belum ada soal pada kuis ini.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val labels = questions.mapIndexed { idx, q ->
                    "${idx + 1}. ${q.questionText} (${q.points} poin)"
                }.toTypedArray()

                AlertDialog.Builder(this@AdminQuestionBankActivity)
                    .setTitle("Daftar Soal: ${quiz.title}")
                    .setItems(labels) { _, which ->
                        showQuestionActionDialog(questions[which])
                    }
                    .setNegativeButton("Tutup", null)
                    .show()
            } catch (e: Exception) {
                Toast.makeText(this@AdminQuestionBankActivity, "Gagal memuat soal: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showQuestionActionDialog(question: Question) {
        val optionsSummary = question.options.orEmpty().joinToString("\n") { opt ->
            val mark = if (opt.isCorrect == true) "✓" else "○"
            "$mark ${opt.optionText}"
        }
        AlertDialog.Builder(this)
            .setTitle("Soal #${question.order} (${question.points} poin)")
            .setMessage("${question.questionText}\n\n$optionsSummary")
            .setNeutralButton("Edit Soal") { _, _ -> showEditQuestionDialog(question) }
            .setNegativeButton("Hapus Soal") { _, _ -> deleteQuestion(question.id) }
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun showEditQuestionDialog(question: Question) {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (8 * density).toInt(), pad, 0)
        }

        val etQuestionText = EditText(this).apply {
            hint = "Teks pertanyaan"
            setText(question.questionText)
        }
        val etPoints = EditText(this).apply {
            hint = "Poin (bilangan bulat >= 1)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(question.points.toString())
        }
        container.addView(etQuestionText)
        container.addView(etPoints)

        val optionInputs = mutableListOf<EditText>()
        val existingOpts = question.options.orEmpty()
        var currentCorrectIdx = existingOpts.indexOfFirst { it.isCorrect == true }.coerceAtLeast(0)

        existingOpts.forEachIndexed { idx, opt ->
            val etOpt = EditText(this).apply {
                hint = "Opsi ${idx + 1}"
                setText(opt.optionText)
            }
            optionInputs.add(etOpt)
            container.addView(etOpt)
        }

        val etCorrectIndex = EditText(this).apply {
            hint = "Nomor opsi benar (1 - ${existingOpts.size.coerceAtLeast(2)})"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText((currentCorrectIdx + 1).toString())
        }
        if (existingOpts.isNotEmpty()) {
            container.addView(etCorrectIndex)
        }

        AlertDialog.Builder(this)
            .setTitle("Edit Pertanyaan")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val text = etQuestionText.text.toString().trim()
                val pts = etPoints.text.toString().trim().toIntOrNull()
                if (text.isEmpty() || pts == null || pts < 1) {
                    Toast.makeText(this, "Pertanyaan dan poin (>=1) wajib valid.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val updatedOptions = if (optionInputs.isNotEmpty()) {
                    val correctNum = etCorrectIndex.text.toString().trim().toIntOrNull() ?: 1
                    currentCorrectIdx = (correctNum - 1).coerceIn(0, optionInputs.lastIndex)
                    optionInputs.mapIndexed { idx, et ->
                        val optText = et.text.toString().trim()
                        if (optText.isEmpty()) {
                            Toast.makeText(this, "Semua opsi jawaban wajib diisi.", Toast.LENGTH_SHORT).show()
                            return@setPositiveButton
                        }
                        StoreQuestionOptionInput(
                            optionText = optText,
                            isCorrect = idx == currentCorrectIdx
                        )
                    }
                } else {
                    null
                }

                updateQuestion(question.id, text, pts, updatedOptions)
            }
            .show()
    }

    private fun updateQuestion(
        questionId: Int,
        questionText: String,
        points: Int,
        options: List<StoreQuestionOptionInput>?
    ) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.updateQuestion(
                    questionId,
                    UpdateQuizQuestionRequest(
                        questionText = questionText,
                        points = points,
                        options = options
                    )
                )
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminQuestionBankActivity,
                        res.body()?.message ?: "Pertanyaan berhasil diperbarui.",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadQuizzes()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionBankActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionBankActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@AdminQuestionBankActivity, "Gagal memperbarui soal: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun deleteQuestion(questionId: Int) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.deleteQuestion(questionId)
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminQuestionBankActivity,
                        res.body()?.message ?: "Pertanyaan berhasil dihapus.",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadQuizzes()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionBankActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionBankActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@AdminQuestionBankActivity, "Gagal menghapus soal: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showEditQuizDialog(quiz: Quiz) {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (8 * density).toInt(), pad, 0)
        }

        val etTitle = EditText(this).apply {
            hint = "Judul kuis"
            setText(quiz.title)
        }
        val etDesc = EditText(this).apply {
            hint = "Submateri / Deskripsi"
            setText(quiz.description?.takeIf { it.isNotBlank() } ?: materialTitle)
            if (materialTitle.isNotEmpty()) {
                isEnabled = false
                isFocusable = false
            }
        }
        val etDuration = EditText(this).apply {
            hint = "Durasi menit (kosongkan jika tanpa batas)"
            inputType = InputType.TYPE_CLASS_NUMBER
            quiz.duration?.let { setText(it.toString()) }
        }
        val etPassingScore = EditText(this).apply {
            hint = "KKM (0 - 100)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(quiz.passingScore.toString())
        }

        container.addView(etTitle)
        container.addView(etDesc)
        container.addView(etDuration)
        container.addView(etPassingScore)

        AlertDialog.Builder(this)
            .setTitle("Edit Info Kuis")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val title = etTitle.text.toString().trim()
                if (title.isEmpty()) {
                    Toast.makeText(this, "Judul kuis wajib diisi.", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val duration = etDuration.text.toString().trim().toIntOrNull()
                val passing = etPassingScore.text.toString().trim().toIntOrNull()
                val desc = etDesc.text.toString().trim().ifBlank { null }

                // Hanya kirim duration / passing_score jika berubah agar tidak memicu penolakan 422 jika kuis sudah ada attempt
                val durationToSend = if (duration != quiz.duration) duration else null
                val passingToSend = if (passing != null && passing != quiz.passingScore) passing else null

                updateQuiz(
                    quiz.id,
                    UpdateQuizRequest(
                        title = title,
                        description = desc,
                        duration = durationToSend,
                        passingScore = passingToSend
                    )
                )
            }
            .show()
    }

    private fun updateQuiz(quizId: Int, req: UpdateQuizRequest) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.updateQuiz(quizId, req)
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminQuestionBankActivity,
                        res.body()?.message ?: "Kuis berhasil diperbarui.",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadQuizzes()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionBankActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionBankActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@AdminQuestionBankActivity, "Gagal memperbarui kuis: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun confirmDeleteQuiz(quiz: Quiz) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Kuis")
            .setMessage("Apakah kamu yakin ingin menghapus kuis \"${quiz.title}\"?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ -> deleteQuiz(quiz.id) }
            .show()
    }

    private fun deleteQuiz(quizId: Int) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.deleteQuiz(quizId)
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminQuestionBankActivity,
                        res.body()?.message ?: "Kuis berhasil dihapus.",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadQuizzes()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionBankActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionBankActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@AdminQuestionBankActivity, "Gagal menghapus kuis: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun loadQuizAttempts(quiz: Quiz) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getAttempts(quizId = quiz.id, perPage = 50)
                if (!res.isSuccessful || res.body() == null) {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionBankActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionBankActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    return@launch
                }
                val attempts = res.body()!!.data
                if (attempts.isEmpty()) {
                    Toast.makeText(
                        this@AdminQuestionBankActivity,
                        "Belum ada siswa yang mengerjakan ${quiz.title}.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }

                val labels = attempts.map { a ->
                    val studentName = a.user?.name ?: "Siswa #${a.userId}"
                    val scoreLabel = if (a.status == "completed") "${a.scoreValue.toInt()}" else "Berlangsung"
                    "$studentName · Skor: $scoreLabel (${a.correctAnswers}/${a.totalQuestions})"
                }.toTypedArray()

                AlertDialog.Builder(this@AdminQuestionBankActivity)
                    .setTitle("Riwayat Siswa: ${quiz.title}")
                    .setItems(labels) { _, which ->
                        showAttemptDetail(attempts[which])
                    }
                    .setNegativeButton("Tutup", null)
                    .show()
            } catch (e: Exception) {
                Toast.makeText(this@AdminQuestionBankActivity, "Gagal memuat riwayat: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showAttemptDetail(attempt: QuizAttempt) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getAttemptDetail(attempt.id)
                if (!res.isSuccessful || res.body() == null) {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionBankActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionBankActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    return@launch
                }
                val detail = res.body()!!.data
                val studentName = detail.user?.name ?: "Siswa #${detail.userId}"
                val message = buildString {
                    appendLine("Siswa: $studentName")
                    appendLine("Status: ${detail.status}")
                    appendLine("Skor: ${detail.scoreValue} (${detail.correctAnswers}/${detail.totalQuestions} benar)")
                    val ansList = detail.answers.orEmpty()
                    if (ansList.isNotEmpty()) {
                        appendLine()
                        ansList.forEachIndexed { idx, ans ->
                            val q = ans.question?.questionText ?: "Soal #${ans.questionId}"
                            val chosen = ans.selectedOption?.optionText ?: ans.answerText ?: "Tidak dijawab"
                            val mark = if (ans.isCorrect == true) "✓" else "✗"
                            appendLine("${idx + 1}. $q")
                            appendLine("   $mark Jawab: $chosen")
                        }
                    }
                }.trim()

                AlertDialog.Builder(this@AdminQuestionBankActivity)
                    .setTitle(detail.quiz?.title ?: "Detail Pengerjaan")
                    .setMessage(message)
                    .setPositiveButton("Tutup", null)
                    .show()
            } catch (e: Exception) {
                Toast.makeText(this@AdminQuestionBankActivity, "Gagal memuat detail: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}

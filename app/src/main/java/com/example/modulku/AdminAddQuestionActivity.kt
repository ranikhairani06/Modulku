package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.StoreQuestionOptionInput
import com.example.modulku.data.model.StoreQuizQuestionRequest
import com.example.modulku.data.model.StoreQuizRequest
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminAddQuestionActivity : AppCompatActivity() {

    private data class DraftQuestionInput(
        val prompt: String,
        val options: List<String>,
        val correctIndex: Int
    )

    private lateinit var questionContainer: LinearLayout
    private lateinit var etExerciseName: EditText
    private lateinit var etSubmaterial: EditText
    private lateinit var btnSaveQuestion: Button

    private var questionCount = 0

    private var categoryName = "Kategori"
    private var subjectId = -1
    private var subjectName = "Matematika"
    private var materialTitle = ""
    private var existingQuizId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        setContentView(R.layout.activity_admin_add_question)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        categoryName = intent.getStringExtra("CATEGORY_NAME") ?: "Kategori"
        subjectId = intent.getIntExtra("SUBJECT_ID", -1)
        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Matematika"
        materialTitle = intent.getStringExtra("MATERIAL_TITLE")?.trim().orEmpty()
        existingQuizId = intent.getIntExtra("EXISTING_QUIZ_ID", -1)

        etExerciseName = findViewById(R.id.etExerciseName)
        etSubmaterial = findViewById(R.id.etSubmaterial)
        questionContainer = findViewById(R.id.questionContainer)
        btnSaveQuestion = findViewById(R.id.btnSaveQuestion)

        if (existingQuizId > 0) {
            etExerciseName.setText(intent.getStringExtra("EXISTING_QUIZ_TITLE") ?: "")
            setFieldReadOnly(etExerciseName)
            etSubmaterial.setText(
                intent.getStringExtra("EXISTING_QUIZ_DESCRIPTION")?.takeIf { it.isNotBlank() }
                    ?: materialTitle.ifBlank { subjectName }
            )
            setFieldReadOnly(etSubmaterial)
        } else if (materialTitle.isNotEmpty()) {
            etSubmaterial.setText(materialTitle)
            setFieldReadOnly(etSubmaterial)
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        addQuestion()

        findViewById<Button>(R.id.btnAddQuestion).setOnClickListener { addQuestion() }
        btnSaveQuestion.setOnClickListener { saveQuestions() }
    }

    override fun onResume() {
        super.onResume()
        SessionGuard.ensureAdmin(this)
    }

    private fun addQuestion() {
        questionCount++
        val questionView = layoutInflater.inflate(
            R.layout.item_admin_question_form,
            questionContainer,
            false
        )
        questionView.findViewById<TextView>(R.id.tvQuestionNumber).text = "Pertanyaan $questionCount"
        questionView.findViewById<View>(R.id.btnDeleteQuestion).setOnClickListener {
            questionContainer.removeView(questionView)
            updateQuestionNumbers()
        }
        questionContainer.addView(questionView)
        updateQuestionNumbers()
    }

    private fun updateQuestionNumbers() {
        for (i in 0 until questionContainer.childCount) {
            val item = questionContainer.getChildAt(i)
            item.findViewById<TextView>(R.id.tvQuestionNumber).text = "Pertanyaan ${i + 1}"
        }
        questionCount = questionContainer.childCount
    }

    private fun saveQuestions() {
        val quizTitle = etExerciseName.text.toString().trim()
        val quizDescription = etSubmaterial.text.toString().trim()

        if (existingQuizId <= 0 && quizTitle.isEmpty()) {
            Toast.makeText(this, "Nama kuis wajib diisi", Toast.LENGTH_SHORT).show()
            return
        }

        if (existingQuizId <= 0 && subjectId <= 0) {
            Toast.makeText(this, "Mata pelajaran tidak valid", Toast.LENGTH_SHORT).show()
            return
        }

        if (questionContainer.childCount == 0) {
            Toast.makeText(this, "Tambahkan minimal satu pertanyaan", Toast.LENGTH_SHORT).show()
            return
        }

        val parsedQuestions = mutableListOf<DraftQuestionInput>()
        for (i in 0 until questionContainer.childCount) {
            val item = questionContainer.getChildAt(i)
            val question = item.findViewById<EditText>(R.id.etQuestion)
            val optionA = item.findViewById<EditText>(R.id.etOptionA)
            val optionB = item.findViewById<EditText>(R.id.etOptionB)
            val optionC = item.findViewById<EditText>(R.id.etOptionC)
            val optionD = item.findViewById<EditText>(R.id.etOptionD)
            val answer = item.findViewById<EditText>(R.id.etCorrectAnswer)

            val fields = listOf(question, optionA, optionB, optionC, optionD, answer)
            if (fields.any { it.text.toString().trim().isEmpty() }) {
                Toast.makeText(this, "Lengkapi semua kolom Pertanyaan ${i + 1}", Toast.LENGTH_SHORT).show()
                return
            }

            val correctLetter = answer.text.toString().trim().uppercase()
            val correctIdx = listOf("A", "B", "C", "D").indexOf(correctLetter)
            if (correctIdx == -1) {
                Toast.makeText(this, "Jawaban benar harus A, B, C, atau D", Toast.LENGTH_SHORT).show()
                return
            }

            parsedQuestions.add(
                DraftQuestionInput(
                    prompt = question.text.toString().trim(),
                    options = listOf(
                        optionA.text.toString().trim(),
                        optionB.text.toString().trim(),
                        optionC.text.toString().trim(),
                        optionD.text.toString().trim()
                    ),
                    correctIndex = correctIdx
                )
            )
        }

        btnSaveQuestion.isEnabled = false
        btnSaveQuestion.text = "Menyimpan..."

        lifecycleScope.launch {
            try {
                val targetQuizId = if (existingQuizId > 0) {
                    existingQuizId
                } else {
                    val createQuizRes = RetrofitClient.apiService.createQuiz(
                        StoreQuizRequest(
                            subjectId = subjectId,
                            title = quizTitle,
                            description = quizDescription.ifBlank { null },
                            duration = 30,
                            passingScore = 70
                        )
                    )
                    if (!createQuizRes.isSuccessful || createQuizRes.body() == null) {
                        if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminAddQuestionActivity, createQuizRes)) {
                            return@launch
                        }
                        Toast.makeText(
                            this@AdminAddQuestionActivity,
                            ApiErrorParser.parse(createQuizRes),
                            Toast.LENGTH_LONG
                        ).show()
                        restoreSaveButton()
                        return@launch
                    }
                    createQuizRes.body()!!.data.id
                }

                parsedQuestions.forEach { q ->
                    val optionReqs = q.options.mapIndexed { idx, optText ->
                        StoreQuestionOptionInput(
                            optionText = optText,
                            isCorrect = idx == q.correctIndex
                        )
                    }
                    val qRes = RetrofitClient.apiService.createQuestion(
                        targetQuizId,
                        StoreQuizQuestionRequest(
                            questionText = q.prompt,
                            questionType = "multiple_choice",
                            points = 10,
                            options = optionReqs
                        )
                    )
                    if (!qRes.isSuccessful) {
                        if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminAddQuestionActivity, qRes)) {
                            return@launch
                        }
                        Toast.makeText(
                            this@AdminAddQuestionActivity,
                            ApiErrorParser.parse(qRes),
                            Toast.LENGTH_LONG
                        ).show()
                        restoreSaveButton()
                        return@launch
                    }
                }

                Toast.makeText(
                    this@AdminAddQuestionActivity,
                    "Soal berhasil disimpan ke server",
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminAddQuestionActivity,
                    "Gagal menyimpan soal: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
                restoreSaveButton()
            }
        }
    }

    private fun setFieldReadOnly(editText: EditText) {
        editText.isEnabled = false
        editText.isFocusable = false
        editText.isFocusableInTouchMode = false
        editText.isClickable = false
        editText.setBackgroundResource(R.drawable.bg_input_readonly)
        editText.setTextColor(Color.rgb(85, 89, 101))
    }

    private fun restoreSaveButton() {
        btnSaveQuestion.isEnabled = true
        btnSaveQuestion.text = "Simpan Soal"
    }
}

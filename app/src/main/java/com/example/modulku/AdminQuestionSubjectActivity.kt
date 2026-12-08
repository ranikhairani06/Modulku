package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.Subject
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminQuestionSubjectActivity : AppCompatActivity() {

    private lateinit var subjectContainer: LinearLayout
    private var categoryId = -1
    private var categoryName = "Kategori"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        setContentView(R.layout.activity_admin_question_subject)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        categoryId = intent.getIntExtra("CATEGORY_ID", -1)
        categoryName = intent.getStringExtra("CATEGORY_NAME") ?: "Kategori"

        subjectContainer = findViewById(R.id.subjectContainer)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        loadSubjects()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        loadSubjects()
    }

    private fun loadSubjects() {
        lifecycleScope.launch {
            try {
                val subjRes = RetrofitClient.apiService.getSubjects(all = 1)
                if (!subjRes.isSuccessful || subjRes.body() == null) {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionSubjectActivity, subjRes)) return@launch
                    Toast.makeText(this@AdminQuestionSubjectActivity, ApiErrorParser.parse(subjRes), Toast.LENGTH_LONG).show()
                    return@launch
                }

                val allSubjects = subjRes.body()!!.data
                if (categoryId > 0) {
                    val matRes = RetrofitClient.apiService.getMaterials(
                        categoryId = categoryId,
                        perPage = 100
                    )
                    if (matRes.isSuccessful && matRes.body() != null) {
                        val materials = matRes.body()!!.data
                        val countBySubject = materials.groupingBy { it.subjectId }.eachCount()
                        val relatedSubjects = allSubjects.filter { countBySubject.containsKey(it.id) }
                        renderSubjects(relatedSubjects, countBySubject)
                        return@launch
                    } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionSubjectActivity, matRes)) {
                        return@launch
                    }
                }

                renderSubjects(allSubjects, emptyMap())
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminQuestionSubjectActivity,
                    "Gagal memuat mata pelajaran: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun renderSubjects(subjects: List<Subject>, materialCountBySubject: Map<Int, Int>) {
        subjectContainer.removeAllViews()

        if (subjects.isEmpty()) {
            val emptyCard = layoutInflater.inflate(
                R.layout.item_admin_question_subject,
                subjectContainer,
                false
            )
            emptyCard.findViewById<TextView>(R.id.tvSubjectName).text = "Belum ada mata pelajaran"
            emptyCard.findViewById<TextView>(R.id.tvSubjectDescription).text =
                "Belum ada materi untuk kategori $categoryName"
            subjectContainer.addView(emptyCard)
            return
        }

        subjects.forEach { subject ->
            val card = layoutInflater.inflate(
                R.layout.item_admin_question_subject,
                subjectContainer,
                false
            )
            val matCount = materialCountBySubject[subject.id] ?: subject.materialsCount ?: 0
            card.findViewById<TextView>(R.id.tvSubjectName).text = subject.name
            card.findViewById<TextView>(R.id.tvSubjectDescription).text =
                "$matCount materi · ${subject.quizzesCount ?: 0} latihan"

            card.setOnClickListener {
                startActivity(Intent(this, AdminQuestionMaterialActivity::class.java).apply {
                    putExtra("CATEGORY_ID", categoryId)
                    putExtra("CATEGORY_NAME", categoryName)
                    putExtra("SUBJECT_ID", subject.id)
                    putExtra("SUBJECT_NAME", subject.name)
                })
            }
            subjectContainer.addView(card)
        }
    }
}

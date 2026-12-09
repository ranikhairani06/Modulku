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

class AdminSubjectActivity : AppCompatActivity() {

    private lateinit var subjectContainer: LinearLayout
    private var categoryId = -1
    private var categoryName = "Kategori"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_admin_subject)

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
                val res = RetrofitClient.apiService.getSubjects(all = 1)
                if (res.isSuccessful && res.body() != null) {
                    renderSubjects(res.body()!!.data)
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminSubjectActivity, res)) return@launch
                    Toast.makeText(this@AdminSubjectActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminSubjectActivity,
                    "Gagal memuat mata pelajaran: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun renderSubjects(subjects: List<Subject>) {
        subjectContainer.removeAllViews()

        if (subjects.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Belum ada mata pelajaran di server."
                textSize = 14f
                setTextColor(Color.rgb(85, 89, 101))
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = getDrawable(R.drawable.bg_home_card)
            }
            subjectContainer.addView(emptyTv)
            return
        }

        subjects.forEach { subject ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), 0, dp(16), 0)
                background = getDrawable(R.drawable.bg_home_card)
                isClickable = true
                isFocusable = true
            }

            val icon = ImageView(this).apply {
                setImageResource(R.drawable.ic_book)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = getDrawable(R.drawable.bg_admin_icon)
                contentDescription = null
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            }

            val textContainer = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(16)
                }
            }

            val name = TextView(this).apply {
                text = subject.name
                textSize = 16f
                setTextColor(Color.rgb(32, 33, 39))
                typeface = ResourcesCompat.getFont(this@AdminSubjectActivity, R.font.poppins_semibold)
            }

            val description = TextView(this).apply {
                text = "$categoryName · ${subject.materialsCount ?: 0} materi · ${subject.quizzesCount ?: 0} kuis"
                textSize = 12f
                setTextColor(Color.rgb(85, 89, 101))
                typeface = ResourcesCompat.getFont(this@AdminSubjectActivity, R.font.poppins_regular)
            }

            textContainer.addView(name)
            textContainer.addView(description)

            val arrow = TextView(this).apply {
                text = "→"
                textSize = 28f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(32, 33, 39))
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(48))
            }

            card.addView(icon)
            card.addView(textContainer)
            card.addView(arrow)

            card.setOnClickListener {
                startActivity(Intent(this, AdminMaterialListActivity::class.java).apply {
                    putExtra("CATEGORY_ID", categoryId)
                    putExtra("CATEGORY_NAME", categoryName)
                    putExtra("SUBJECT_ID", subject.id)
                    putExtra("SUBJECT_NAME", subject.name)
                })
            }

            val cardParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(80)
            ).apply { bottomMargin = dp(16) }

            subjectContainer.addView(card, cardParams)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

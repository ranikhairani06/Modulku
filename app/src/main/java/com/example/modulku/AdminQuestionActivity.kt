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
import com.example.modulku.data.model.Category
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminQuestionActivity : AppCompatActivity() {

    private lateinit var classContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        setContentView(R.layout.activity_admin_question)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        classContainer = findViewById(R.id.classContainer)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        loadCategories()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        loadCategories()
    }

    private fun loadCategories() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getCategories(all = 1)
                if (res.isSuccessful && res.body() != null) {
                    renderCategories(res.body()!!.data)
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminQuestionActivity,
                    "Gagal memuat kategori: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun renderCategories(categories: List<Category>) {
        classContainer.removeAllViews()

        if (categories.isEmpty()) {
            val emptyCard = layoutInflater.inflate(
                R.layout.item_admin_question_class,
                classContainer,
                false
            )
            emptyCard.findViewById<TextView>(R.id.tvClassName).text = "Belum ada kategori"
            classContainer.addView(emptyCard)
            return
        }

        categories.forEach { category ->
            val card = layoutInflater.inflate(
                R.layout.item_admin_question_class,
                classContainer,
                false
            )
            card.findViewById<TextView>(R.id.tvClassName).text = category.name
            card.setOnClickListener {
                startActivity(Intent(this, AdminQuestionSubjectActivity::class.java).apply {
                    putExtra("CATEGORY_ID", category.id)
                    putExtra("CATEGORY_NAME", category.name)
                })
            }
            classContainer.addView(card)
        }
    }
}

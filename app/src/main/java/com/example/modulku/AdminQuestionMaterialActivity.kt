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
import com.example.modulku.data.model.Material
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminQuestionMaterialActivity : AppCompatActivity() {

    private lateinit var materialContainer: LinearLayout

    private var categoryId = -1
    private var categoryName = "Kategori"
    private var subjectId = -1
    private var subjectName = "Matematika"

    private var materials: List<Material> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        setContentView(R.layout.activity_admin_question_material)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        categoryId = intent.getIntExtra("CATEGORY_ID", -1)
        categoryName = intent.getStringExtra("CATEGORY_NAME") ?: "Kategori"
        subjectId = intent.getIntExtra("SUBJECT_ID", -1)
        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Matematika"

        materialContainer = findViewById(R.id.materialContainer)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.tvPageTitle).text = "Daftar Materi $subjectName"

        loadMaterials()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        if (subjectId > 0) loadMaterials()
    }

    private fun loadMaterials() {
        if (subjectId <= 0) return
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getMaterials(
                    categoryId = categoryId.takeIf { it > 0 },
                    subjectId = subjectId,
                    perPage = 100
                )
                if (res.isSuccessful && res.body() != null) {
                    materials = res.body()!!.data
                    renderMaterials()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminQuestionMaterialActivity, res)) return@launch
                    Toast.makeText(this@AdminQuestionMaterialActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminQuestionMaterialActivity,
                    "Gagal memuat materi: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun renderMaterials() {
        materialContainer.removeAllViews()

        if (materials.isEmpty()) {
            val emptyCard = layoutInflater.inflate(
                R.layout.item_admin_question_material,
                materialContainer,
                false
            )
            emptyCard.findViewById<TextView>(R.id.tvMaterialName).text =
                "Belum ada materi $subjectName di $categoryName"
            materialContainer.addView(emptyCard)
            return
        }

        materials.forEach { material ->
            val card = layoutInflater.inflate(
                R.layout.item_admin_question_material,
                materialContainer,
                false
            )
            card.findViewById<TextView>(R.id.tvMaterialName).text = material.title

            card.setOnClickListener {
                startActivity(Intent(this, AdminQuestionBankActivity::class.java).apply {
                    putExtra("CATEGORY_ID", categoryId)
                    putExtra("CATEGORY_NAME", categoryName)
                    putExtra("SUBJECT_ID", subjectId)
                    putExtra("SUBJECT_NAME", subjectName)
                    putExtra("MATERIAL_ID", material.id)
                    putExtra("MATERIAL_TITLE", material.title)
                })
            }
            materialContainer.addView(card)
        }
    }
}

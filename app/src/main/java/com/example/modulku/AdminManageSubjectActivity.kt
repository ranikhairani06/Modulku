package com.example.modulku

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.StoreSubjectRequest
import com.example.modulku.data.model.Subject
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class AdminManageSubjectActivity : AppCompatActivity() {

    private lateinit var subjectContainer: LinearLayout
    private lateinit var tvSelectedCategory: TextView
    private val subjects = mutableListOf<Subject>()
    private var materialCountBySubject: Map<Int, Int> = emptyMap()
    private var categoryId = -1
    private var categoryName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_admin_manage_subject)

        categoryId = intent.getIntExtra("CATEGORY_ID", -1)
        categoryName = intent.getStringExtra("CATEGORY_NAME").orEmpty().trim()

        subjectContainer = findViewById(R.id.subjectContainer)
        tvSelectedCategory = findViewById(R.id.tvSelectedCategory)

        if (categoryName.isNotBlank()) {
            tvSelectedCategory.text = "Kategori: $categoryName"
            tvSelectedCategory.visibility = View.VISIBLE
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnAddSubject).setOnClickListener {
            startActivity(Intent(this, AdminAddSubjectActivity::class.java).apply {
                if (categoryId > 0) putExtra("CATEGORY_ID", categoryId)
                if (categoryName.isNotBlank()) putExtra("CATEGORY_NAME", categoryName)
            })
        }

        loadSubjects()
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        if (::subjectContainer.isInitialized) {
            loadSubjects()
        }
    }

    private fun loadSubjects() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getSubjects(all = 1)
                if (res.isSuccessful && res.body() != null) {
                    subjects.clear()
                    subjects.addAll(res.body()!!.data)

                    val counts = mutableMapOf<Int, Int>()
                    if (categoryId > 0) {
                        val matRes = runCatching {
                            RetrofitClient.apiService.getMaterials(categoryId = categoryId, perPage = 100)
                        }.getOrNull()
                        if (matRes != null && matRes.isSuccessful && matRes.body() != null) {
                            matRes.body()!!.data.forEach { material ->
                                counts[material.subjectId] = (counts[material.subjectId] ?: 0) + 1
                            }
                        }
                    }
                    materialCountBySubject = counts
                    renderSubjects()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminManageSubjectActivity, res)) return@launch
                    Toast.makeText(this@AdminManageSubjectActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminManageSubjectActivity,
                    "Gagal memuat mata pelajaran: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun renderSubjects() {
        subjectContainer.removeAllViews()

        if (subjects.isEmpty()) {
            val emptyCard = layoutInflater.inflate(
                R.layout.item_admin_manage_subject,
                subjectContainer,
                false
            )
            emptyCard.findViewById<TextView>(R.id.tvSubjectName).text = "Belum ada mata pelajaran"
            emptyCard.findViewById<TextView>(R.id.tvSubjectDescription).text =
                "Tambahkan mata pelajaran baru"
            emptyCard.findViewById<View>(R.id.btnDeleteSubject).visibility = View.GONE
            subjectContainer.addView(emptyCard)
            return
        }

        subjects.forEach { subject ->
            val card = layoutInflater.inflate(
                R.layout.item_admin_manage_subject,
                subjectContainer,
                false
            )

            card.findViewById<TextView>(R.id.tvSubjectName).text = subject.name
            val descriptionText = if (categoryId > 0 && categoryName.isNotBlank()) {
                val countInCategory = materialCountBySubject[subject.id] ?: 0
                "$countInCategory materi di $categoryName · ${subject.quizzesCount ?: 0} kuis"
            } else {
                "${subject.materialsCount ?: 0} materi · ${subject.quizzesCount ?: 0} kuis"
            }
            card.findViewById<TextView>(R.id.tvSubjectDescription).text = descriptionText

            card.setOnClickListener {
                showEditSubjectDialog(subject)
            }

            card.findViewById<View>(R.id.btnDeleteSubject).setOnClickListener {
                showDeleteConfirmation(subject)
            }

            subjectContainer.addView(card)
        }
    }

    private fun showEditSubjectDialog(subject: Subject) {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (8 * density).toInt(), pad, 0)
        }

        val etName = EditText(this).apply {
            hint = "Nama mata pelajaran"
            setText(subject.name)
        }
        container.addView(etName)

        AlertDialog.Builder(this)
            .setTitle("Edit Mata Pelajaran")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val newName = etName.text.toString().trim()
                if (newName.isEmpty()) {
                    Toast.makeText(this, "Nama mata pelajaran wajib diisi", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                updateSubject(subject.id, newName)
            }
            .show()
    }

    private fun updateSubject(subjectId: Int, name: String) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.updateSubject(
                    subjectId,
                    StoreSubjectRequest(name = name)
                )
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminManageSubjectActivity,
                        res.body()?.message ?: "Mata pelajaran berhasil diperbarui",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadSubjects()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminManageSubjectActivity, res)) return@launch
                    Toast.makeText(this@AdminManageSubjectActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminManageSubjectActivity,
                    "Gagal memperbarui: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showDeleteConfirmation(subject: Subject) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Mata Pelajaran")
            .setMessage("Apakah kamu yakin ingin menghapus ${subject.name}?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                deleteSubject(subject.id)
            }
            .show()
    }

    private fun deleteSubject(subjectId: Int) {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.deleteSubject(subjectId)
                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminManageSubjectActivity,
                        res.body()?.message ?: "Mata pelajaran berhasil dihapus",
                        Toast.LENGTH_SHORT
                    ).show()
                    loadSubjects()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminManageSubjectActivity, res)) return@launch
                    Toast.makeText(this@AdminManageSubjectActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminManageSubjectActivity,
                    "Gagal menghapus: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}

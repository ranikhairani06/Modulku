package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.Material
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SearchActivity : AppCompatActivity() {

    private var matchedItems: List<Material> = emptyList()
    private var searchJob: Job? = null

    private lateinit var searchInput: EditText
    private lateinit var searchIllustration: View
    private lateinit var emptyLayout: LinearLayout
    private lateinit var foundLayout: LinearLayout
    private lateinit var resultText: TextView

    private var categoryId = -1
    private var categoryName = "Kelas 8"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_search)

        searchInput = findViewById(R.id.etSearchMaterial)
        searchIllustration = findViewById(R.id.layoutSearchIllustration)
        emptyLayout = findViewById(R.id.layoutEmpty)
        foundLayout = findViewById(R.id.layoutFound)
        resultText = findViewById(R.id.tvSearchResult)

        categoryId = intent.getIntExtra("CATEGORY_ID", -1)
        categoryName = intent.getStringExtra("CATEGORY_NAME") ?: "Kelas 8"

        findViewById<TextView>(R.id.tvSearchCategory).text = "PENCARIAN DI ${categoryName.uppercase()}"
        findViewById<TextView>(R.id.tvSearchDescription).text = "Hanya materi dalam kategori $categoryName."
        findViewById<TextView>(R.id.tvEmptyDescription).text = "Coba kata kunci lain dalam $categoryName."

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        foundLayout.setOnClickListener {
            if (matchedItems.size == 1) {
                openMaterial(matchedItems.first())
            } else if (matchedItems.size > 1) {
                val labels = matchedItems.map {
                    val subj = it.subject?.name ?: "Materi"
                    "${it.title} ($subj)"
                }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("Buka Materi")
                    .setItems(labels) { _, which -> openMaterial(matchedItems[which]) }
                    .show()
            }
        }

        val defaultSearchHint = searchInput.hint
        searchInput.setOnFocusChangeListener { _, hasFocus ->
            searchInput.hint = if (hasFocus) "" else defaultSearchHint
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                scheduleSearch(s.toString())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                scheduleSearch(searchInput.text.toString(), immediate = true)
                true
            } else {
                false
            }
        }

        findViewById<View>(R.id.navBeranda).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            })
            finish()
        }
        findViewById<View>(R.id.navRiwayat).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
        findViewById<View>(R.id.navProfil).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        scheduleSearch(searchInput.text.toString())
    }

    override fun onResume() {
        super.onResume()
        SessionGuard.ensureSiswa(this)
    }

    private fun scheduleSearch(keyword: String, immediate: Boolean = false) {
        searchJob?.cancel()
        val q = keyword.trim()
        if (q.isEmpty()) {
            matchedItems = emptyList()
            searchIllustration.visibility = View.VISIBLE
            emptyLayout.visibility = View.GONE
            foundLayout.visibility = View.GONE
            return
        }

        // Sembunyikan pesan "tidak ditemukan" saat pengguna masih mengetik
        emptyLayout.visibility = View.GONE

        searchJob = lifecycleScope.launch {
            if (!immediate) {
                delay(600)
            }
            try {
                val res = RetrofitClient.apiService.getMaterials(
                    categoryId = categoryId.takeIf { it > 0 },
                    search = q,
                    perPage = 50
                )
                if (!res.isSuccessful || res.body() == null) {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@SearchActivity, res)) return@launch
                    Toast.makeText(this@SearchActivity, ApiErrorParser.parse(res), Toast.LENGTH_SHORT).show()
                    return@launch
                }

                matchedItems = res.body()!!.data
                if (matchedItems.isEmpty()) {
                    searchIllustration.visibility = View.VISIBLE
                    emptyLayout.visibility = View.VISIBLE
                    foundLayout.visibility = View.GONE
                } else {
                    searchIllustration.visibility = View.GONE
                    emptyLayout.visibility = View.GONE
                    foundLayout.visibility = View.VISIBLE
                    resultText.text = matchedItems.joinToString("\n") {
                        val subj = it.subject?.name ?: "Materi"
                        "• ${it.title} ($subj)"
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(
                    this@SearchActivity,
                    "Gagal mencari materi: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun openMaterial(item: Material) {
        startActivity(Intent(this, DetailMaterialActivity::class.java).apply {
            putExtra("MATERIAL_ID", item.id)
            putExtra("MATERIAL_TITLE", item.title)
            putExtra("MATERIAL_DESCRIPTION", item.description)
            putExtra("MATERIAL_CONTENT", item.content)
            putExtra("MATERIAL_PDF_URL", item.pdfUrl ?: item.pdfFullUrl)
            putExtra("MATERIAL_VIDEO_URL", item.videoUrl ?: item.videoFullUrl)
            putExtra("CATEGORY_ID", item.categoryId)
            putExtra("CATEGORY_NAME", item.category?.name ?: categoryName)
            putExtra("SUBJECT_ID", item.subjectId)
            putExtra("SUBJECT_NAME", item.subject?.name ?: "Mata Pelajaran")
        })
    }
}

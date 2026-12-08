package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.LastOpenedMaterial
import com.example.modulku.data.local.OfflineMediaCache
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.local.SessionManager
import com.example.modulku.data.model.Material
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch
import java.net.URI

class DetailMaterialActivity : AppCompatActivity() {

    private lateinit var tvMaterialTitle: TextView
    private lateinit var tvMaterialBody: TextView
    private lateinit var layoutMaterialIllustration: View
    private lateinit var dividerMediaSection: View
    private lateinit var layoutMediaButtons: View
    private lateinit var btnPDF: View
    private lateinit var btnVideo: View
    private lateinit var tvMediaNote: TextView

    private var materialId = -1
    private var categoryId = -1
    private var categoryName = "Kategori"
    private var subjectId = -1
    private var subjectName = "Mata Pelajaran"
    private var materialTitle = "Detail Materi"
    private var materialDescription: String? = null
    private var materialContent: String? = null
    private var pdfUrl: String? = null
    private var videoUrl: String? = null
    private var isCompleted = false
    private var isBookmarked = false

    private var currentMaterial: Material? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_detail_material)

        materialId = intent.getIntExtra("MATERIAL_ID", -1)
        categoryId = intent.getIntExtra("CATEGORY_ID", -1)
        categoryName = intent.getStringExtra("CATEGORY_NAME") ?: "Kategori"
        subjectId = intent.getIntExtra("SUBJECT_ID", -1)
        subjectName = intent.getStringExtra("SUBJECT_NAME") ?: "Mata Pelajaran"
        materialTitle = intent.getStringExtra("MATERIAL_TITLE") ?: "Materi"
        materialDescription = intent.getStringExtra("MATERIAL_DESCRIPTION")
        materialContent = intent.getStringExtra("MATERIAL_CONTENT")
        pdfUrl = intent.getStringExtra("MATERIAL_PDF_URL")
        videoUrl = intent.getStringExtra("MATERIAL_VIDEO_URL")

        tvMaterialTitle = findViewById(R.id.tvMaterialTitle)
        tvMaterialBody = findViewById(R.id.tvMaterialBody)
        layoutMaterialIllustration = findViewById(R.id.layoutMaterialIllustration)
        dividerMediaSection = findViewById(R.id.dividerMediaSection)
        layoutMediaButtons = findViewById(R.id.layoutMediaButtons)
        btnPDF = findViewById(R.id.btnPDF)
        btnVideo = findViewById(R.id.btnVideo)
        tvMediaNote = findViewById(R.id.tvMediaNote)

        if (materialId > 0) {
            OfflineMediaCache.getMaterialDetail(this, materialId)?.let { cached ->
                applyMaterialData(cached)
            }
        }

        bindMaterialContent()

        tvMaterialTitle.setOnClickListener {
            if (materialId > 0) showMaterialActionDialog()
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        btnPDF.setOnClickListener {
            val resolved = resolveCurrentMediaState().pdfUrl
            if (resolved != null) {
                openInAppPdf(resolved)
            } else {
                Toast.makeText(this, "Tidak ada file PDF untuk materi ini.", Toast.LENGTH_SHORT).show()
            }
        }

        btnVideo.setOnClickListener {
            val resolved = resolveCurrentMediaState().videoUrl
            if (resolved != null) {
                openInAppVideo(resolved)
            } else {
                Toast.makeText(this, "Tidak ada file video untuk materi ini.", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<View>(R.id.btnBankSoal).setOnClickListener {
            startActivity(Intent(this, QuestionBankActivity::class.java).apply {
                putExtra("SUBJECT_ID", subjectId)
                putExtra("SUBJECT_NAME", subjectName)
                putExtra("MATERIAL_TITLE", materialTitle)
            })
        }

        if (materialId > 0) {
            loadMaterialDetailAndMarkComplete()
        } else {
            Toast.makeText(this, "ID materi tidak valid.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureSiswa(this)) return
        bindMaterialContent()
    }

    private fun resolveCurrentMediaState(): MaterialMediaState {
        return resolveMediaState(
            pdfUrl = currentMaterial?.pdfUrl ?: pdfUrl,
            pdfFullUrl = currentMaterial?.pdfFullUrl,
            videoUrl = currentMaterial?.videoUrl ?: videoUrl,
            videoFullUrl = currentMaterial?.videoFullUrl,
            imageUrl = null
        )
    }

    private fun bindMaterialContent() {
        tvMaterialTitle.text = materialTitle
        val mediaState = resolveCurrentMediaState()

        // Backend Material model belum menyediakan field URL gambar; sembunyikan ilustrasi dummy statis.
        layoutMaterialIllustration.visibility = if (mediaState.hasImage) View.VISIBLE else View.GONE

        val mediaSectionVisibility = if (mediaState.hasAnyMedia) View.VISIBLE else View.GONE
        dividerMediaSection.visibility = mediaSectionVisibility
        layoutMediaButtons.visibility = mediaSectionVisibility
        tvMediaNote.visibility = mediaSectionVisibility

        btnPDF.visibility = if (mediaState.hasPdf) View.VISIBLE else View.GONE
        btnVideo.visibility = if (mediaState.hasVideo) View.VISIBLE else View.GONE

        tvMediaNote.text = buildMediaOfflineNote(mediaState)

        (btnVideo.layoutParams as? ViewGroup.MarginLayoutParams)?.let { params ->
            val desiredMarginStart = if (mediaState.hasPdf && mediaState.hasVideo) {
                (8 * resources.displayMetrics.density).toInt()
            } else {
                0
            }
            if (params.marginStart != desiredMarginStart) {
                params.marginStart = desiredMarginStart
                btnVideo.layoutParams = params
            }
        }

        val statusParts = mutableListOf<String>()
        if (isCompleted) statusParts.add("Selesai dipelajari")
        if (isBookmarked) statusParts.add("Tersimpan di Bookmark")

        val bodyText = buildString {
            if (statusParts.isNotEmpty()) {
                appendLine("Status: ${statusParts.joinToString(" · ")} (ketuk judul untuk ubah)")
                appendLine()
            }
            if (!materialDescription.isNullOrBlank()) {
                appendLine(materialDescription)
                appendLine()
            }
            when {
                !materialContent.isNullOrBlank() -> append(materialContent)
                mediaState.hasPdf && mediaState.hasVideo ->
                    append("Materi tersedia pada file PDF dan video di bawah.")
                mediaState.hasPdf ->
                    append("Materi tersedia pada file PDF di bawah.")
                mediaState.hasVideo ->
                    append("Materi tersedia pada file video di bawah.")
                else -> append("Tidak ada deskripsi teks untuk materi ini.")
            }
        }.trim()

        tvMaterialBody.text = bodyText
    }

    private fun applyMaterialData(m: Material) {
        currentMaterial = m
        materialTitle = m.title
        materialDescription = m.description
        materialContent = m.content
        pdfUrl = m.pdfUrl ?: m.pdfFullUrl
        videoUrl = m.videoUrl ?: m.videoFullUrl
        categoryId = m.categoryId
        categoryName = m.category?.name ?: categoryName
        subjectId = m.subjectId
        subjectName = m.subject?.name ?: subjectName
        isCompleted = m.isCompleted == true
        isBookmarked = m.isBookmarked == true
    }

    private fun buildMediaOfflineNote(mediaState: MaterialMediaState): String {
        val statusParts = mutableListOf<String>()
        if (mediaState.hasPdf) {
            if (OfflineMediaCache.isPdfCached(this, mediaState.pdfUrl)) {
                statusParts.add("PDF tersimpan offline")
            } else {
                statusParts.add("PDF otomatis tersimpan saat dibuka online")
            }
        }
        if (mediaState.hasVideo) {
            val url = mediaState.videoUrl
            when {
                OfflineMediaCache.isYouTubeUrl(url) ->
                    statusParts.add("Video eksternal memerlukan internet")
                OfflineMediaCache.isVideoCached(this, url) ->
                    statusParts.add("Video tersimpan offline")
                else ->
                    statusParts.add("Video otomatis tersimpan saat diputar online")
            }
        }
        return if (statusParts.isEmpty()) {
            "Tersimpan otomatis saat dibuka online. Video eksternal memerlukan internet."
        } else {
            statusParts.joinToString(" · ")
        }
    }

    private fun loadMaterialDetailAndMarkComplete() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getMaterialDetail(materialId)
                if (res.isSuccessful && res.body() != null) {
                    val m = res.body()!!.data
                    applyMaterialData(m)
                    OfflineMediaCache.saveMaterialDetail(this@DetailMaterialActivity, m)

                    SessionManager.saveLastOpenedMaterial(
                        LastOpenedMaterial(
                            materialId = m.id,
                            materialTitle = m.title,
                            materialDescription = m.description,
                            materialContent = m.content,
                            pdfUrl = m.pdfUrl ?: m.pdfFullUrl,
                            videoUrl = m.videoUrl ?: m.videoFullUrl,
                            categoryId = m.categoryId,
                            categoryName = categoryName,
                            subjectId = m.subjectId,
                            subjectName = subjectName
                        )
                    )

                    if (!isCompleted) {
                        val compRes = runCatching {
                            RetrofitClient.apiService.completeMaterial(materialId)
                        }.getOrNull()
                        if (compRes != null && compRes.isSuccessful) {
                            isCompleted = true
                        }
                    }

                    bindMaterialContent()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@DetailMaterialActivity, res)) return@launch
                    if (currentMaterial == null) {
                        Toast.makeText(this@DetailMaterialActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                val hasOfflineFallback = currentMaterial != null ||
                    !materialContent.isNullOrBlank() ||
                    resolveCurrentMediaState().hasAnyMedia
                if (hasOfflineFallback) {
                    bindMaterialContent()
                    Toast.makeText(
                        this@DetailMaterialActivity,
                        "Mode offline: menampilkan data materi tersimpan.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        this@DetailMaterialActivity,
                        "Gagal memuat detail materi: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun showMaterialActionDialog() {
        val actions = arrayOf(
            if (isCompleted) "Batalkan Tanda Selesai" else "Tandai Materi Selesai",
            if (isBookmarked) "Hapus dari Bookmark" else "Simpan ke Bookmark"
        )
        AlertDialog.Builder(this)
            .setTitle(materialTitle)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> toggleComplete()
                    1 -> toggleBookmark()
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun toggleComplete() {
        lifecycleScope.launch {
            try {
                if (isCompleted) {
                    val res = RetrofitClient.apiService.incompleteMaterial(materialId)
                    if (res.isSuccessful) {
                        isCompleted = false
                        bindMaterialContent()
                        Toast.makeText(
                            this@DetailMaterialActivity,
                            res.body()?.message ?: "Tanda selesai dibatalkan.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        if (ApiErrorParser.handleUnauthorizedIfNeeded(this@DetailMaterialActivity, res)) return@launch
                        Toast.makeText(this@DetailMaterialActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    }
                } else {
                    val res = RetrofitClient.apiService.completeMaterial(materialId)
                    if (res.isSuccessful) {
                        isCompleted = true
                        bindMaterialContent()
                        Toast.makeText(
                            this@DetailMaterialActivity,
                            res.body()?.message ?: "Materi ditandai selesai.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        if (ApiErrorParser.handleUnauthorizedIfNeeded(this@DetailMaterialActivity, res)) return@launch
                        Toast.makeText(this@DetailMaterialActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(this@DetailMaterialActivity, "Gagal memperbarui progres: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun toggleBookmark() {
        lifecycleScope.launch {
            try {
                if (isBookmarked) {
                    val res = RetrofitClient.apiService.unbookmarkMaterial(materialId)
                    if (res.isSuccessful) {
                        isBookmarked = false
                        bindMaterialContent()
                        Toast.makeText(
                            this@DetailMaterialActivity,
                            res.body()?.message ?: "Dihapus dari bookmark.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        if (ApiErrorParser.handleUnauthorizedIfNeeded(this@DetailMaterialActivity, res)) return@launch
                        Toast.makeText(this@DetailMaterialActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    }
                } else {
                    val res = RetrofitClient.apiService.bookmarkMaterial(materialId)
                    if (res.isSuccessful) {
                        isBookmarked = true
                        bindMaterialContent()
                        Toast.makeText(
                            this@DetailMaterialActivity,
                            res.body()?.message ?: "Disimpan ke bookmark.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        if (ApiErrorParser.handleUnauthorizedIfNeeded(this@DetailMaterialActivity, res)) return@launch
                        Toast.makeText(this@DetailMaterialActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(this@DetailMaterialActivity, "Gagal memperbarui bookmark: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun openInAppPdf(url: String) {
        startActivity(Intent(this, PdfViewerActivity::class.java).apply {
            putExtra(PdfViewerActivity.EXTRA_PDF_URL, url)
            putExtra(PdfViewerActivity.EXTRA_TITLE, materialTitle)
        })
    }

    private fun openInAppVideo(url: String) {
        startActivity(Intent(this, VideoPlayerActivity::class.java).apply {
            putExtra(VideoPlayerActivity.EXTRA_VIDEO_URL, url)
            putExtra(VideoPlayerActivity.EXTRA_TITLE, materialTitle)
        })
    }

    internal data class MaterialMediaState(
        val pdfUrl: String?,
        val videoUrl: String?,
        val imageUrl: String?
    ) {
        val hasPdf: Boolean get() = pdfUrl != null
        val hasVideo: Boolean get() = videoUrl != null
        val hasAnyMedia: Boolean get() = hasPdf || hasVideo
        val hasImage: Boolean get() = imageUrl != null
    }

    companion object {
        private val SCHEME_REGEX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):")

        internal fun resolveValidMediaUrl(rawPath: String?): String? {
            val trimmed = rawPath?.trim() ?: return null
            if (trimmed.isEmpty()) return null
            if (trimmed.equals("null", ignoreCase = true) ||
                trimmed.equals("undefined", ignoreCase = true) ||
                trimmed == "-" ||
                trimmed == "#"
            ) {
                return null
            }

            val schemeMatch = SCHEME_REGEX.find(trimmed)
            if (schemeMatch != null) {
                val scheme = schemeMatch.groupValues[1].lowercase()
                if (scheme != "http" && scheme != "https") return null
            } else {
                val relativeClean = trimmed.trimStart('/')
                if (relativeClean.isEmpty() ||
                    relativeClean.equals("storage", ignoreCase = true) ||
                    relativeClean.equals("storage/", ignoreCase = true)
                ) {
                    return null
                }
            }

            val resolved = RetrofitClient.resolveFileUrl(trimmed) ?: return null
            val uri = runCatching { URI(resolved) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return null
            if (uri.host.isNullOrBlank()) return null

            return resolved
        }

        internal fun resolveMediaState(
            pdfUrl: String?,
            pdfFullUrl: String? = null,
            videoUrl: String?,
            videoFullUrl: String? = null,
            imageUrl: String? = null
        ): MaterialMediaState {
            return MaterialMediaState(
                pdfUrl = resolveValidMediaUrl(pdfUrl) ?: resolveValidMediaUrl(pdfFullUrl),
                videoUrl = resolveValidMediaUrl(videoUrl) ?: resolveValidMediaUrl(videoFullUrl),
                imageUrl = resolveValidMediaUrl(imageUrl)
            )
        }
    }
}

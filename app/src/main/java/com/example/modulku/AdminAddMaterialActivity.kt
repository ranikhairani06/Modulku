package com.example.modulku

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.model.Category
import com.example.modulku.data.model.Subject
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale

class AdminAddMaterialActivity : AppCompatActivity() {

    companion object {
        private const val MAX_PDF_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB
        private const val MAX_VIDEO_SIZE_BYTES = 50L * 1024L * 1024L // 50 MB
    }

    private lateinit var tvCategory: TextView
    private lateinit var tvSubject: TextView
    private lateinit var etSubtopic: EditText
    private lateinit var tvFileName: TextView
    private lateinit var tvFileDescription: TextView
    private lateinit var etMaterialText: EditText
    private lateinit var etVideoUrl: EditText
    private lateinit var btnSaveMaterial: TextView

    private var editingMaterialId = -1
    private var selectedPdfUri: Uri? = null
    private var selectedPdfName = ""
    private var existingPdfUrl: String? = null
    private var removeExistingPdf = false

    private var selectedVideoUri: Uri? = null
    private var selectedVideoName = ""
    private var existingVideoUrl: String? = null
    private var removeExistingVideo = false

    private var categories: List<Category> = emptyList()
    private var subjects: List<Subject> = emptyList()
    private var selectedCategory: Category? = null
    private var selectedSubject: Subject? = null
    private var preferredCategoryId = -1
    private var preferredCategoryName = ""
    private var preferredSubjectId = -1
    private var preferredSubjectName = ""
    private var lockCategorySelection = false
    private var lockSubjectSelection = false

    private val pdfPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val sizeBytes = getFileSize(uri)
                if (sizeBytes > MAX_PDF_SIZE_BYTES) {
                    Toast.makeText(
                        this,
                        "Ukuran PDF terlalu besar (${formatFileSize(sizeBytes)}). Maksimal 10 MB.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@registerForActivityResult
                }
                selectedPdfUri = uri
                removeExistingPdf = false
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                selectedPdfName = getFileName(uri, "Materi.pdf")
                tvFileName.text = selectedPdfName
                tvFileDescription.text = if (sizeBytes > 0L) {
                    "File PDF siap diunggah (${formatFileSize(sizeBytes)})"
                } else {
                    "File PDF siap diunggah"
                }
            }
        }

    private val videoPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val sizeBytes = getFileSize(uri)
                if (sizeBytes > MAX_VIDEO_SIZE_BYTES) {
                    Toast.makeText(
                        this,
                        "Ukuran video terlalu besar (${formatFileSize(sizeBytes)}). Maksimal 50 MB.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@registerForActivityResult
                }
                selectedVideoUri = uri
                removeExistingVideo = false
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                selectedVideoName = getFileName(uri, "video.mp4")
                val label = if (sizeBytes > 0L) {
                    "$selectedVideoName (${formatFileSize(sizeBytes)})"
                } else {
                    selectedVideoName
                }
                etVideoUrl.setText(label)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureAdmin(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_admin_add_material)

        tvCategory = findViewById(R.id.tvCategory)
        tvSubject = findViewById(R.id.tvSubject)
        etSubtopic = findViewById(R.id.etSubtopic)
        tvFileName = findViewById(R.id.tvFileName)
        tvFileDescription = findViewById(R.id.tvFileDescription)
        etMaterialText = findViewById(R.id.etMaterialText)
        etVideoUrl = findViewById(R.id.etVideoUrl)
        btnSaveMaterial = findViewById(R.id.btnSaveMaterial)

        editingMaterialId = intent.getIntExtra("MATERIAL_ID", -1)
        preferredCategoryId = intent.getIntExtra("CATEGORY_ID", -1)
        preferredCategoryName = intent.getStringExtra("CATEGORY_NAME").orEmpty().trim()
        preferredSubjectId = intent.getIntExtra("SUBJECT_ID", -1)
        preferredSubjectName = intent.getStringExtra("SUBJECT_NAME").orEmpty().trim()

        lockCategorySelection = preferredCategoryId > 0
        lockSubjectSelection = preferredSubjectId > 0

        tvCategory.text = preferredCategoryName.ifBlank { "Pilih kategori" }
        tvSubject.text = preferredSubjectName.ifBlank { "Pilih mapel" }
        if (preferredCategoryId > 0) {
            selectedCategory = Category(id = preferredCategoryId, name = preferredCategoryName.ifBlank { "Kategori #$preferredCategoryId" })
        }
        if (preferredSubjectId > 0) {
            selectedSubject = Subject(id = preferredSubjectId, name = preferredSubjectName.ifBlank { "Mapel #$preferredSubjectId" })
        }
        if (editingMaterialId > 0) {
            btnSaveMaterial.text = "Perbarui Materi"
        }

        // Backend MaterialController hanya menerima upload file video (video_file), bukan URL teks eksternal.
        etVideoUrl.inputType = InputType.TYPE_NULL
        etVideoUrl.isFocusable = false
        etVideoUrl.isClickable = true
        etVideoUrl.hint = "Ketuk untuk pilih file video (MP4/MOV/AVI/WEBM, maks 50 MB)"
        etVideoUrl.setOnClickListener { showVideoActionDialog() }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        if (lockCategorySelection) {
            tvCategory.isClickable = false
            tvCategory.isFocusable = false
            tvCategory.setBackgroundResource(R.drawable.bg_input_readonly)
            tvCategory.setTextColor(Color.rgb(85, 89, 101))
        } else {
            tvCategory.isClickable = true
            tvCategory.isFocusable = true
            tvCategory.setBackgroundResource(R.drawable.bg_input)
            tvCategory.setTextColor(Color.rgb(32, 33, 39))
            tvCategory.setOnClickListener {
                if (categories.isEmpty()) {
                    Toast.makeText(this, "Daftar kategori belum dimuat.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val labels = categories.map { it.name }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("Pilih Kategori")
                    .setItems(labels) { _, which ->
                        selectedCategory = categories[which]
                        tvCategory.text = selectedCategory!!.name
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        }

        if (lockSubjectSelection) {
            tvSubject.isClickable = false
            tvSubject.isFocusable = false
            tvSubject.setBackgroundResource(R.drawable.bg_input_readonly)
            tvSubject.setTextColor(Color.rgb(85, 89, 101))
        } else {
            tvSubject.isClickable = true
            tvSubject.isFocusable = true
            tvSubject.setBackgroundResource(R.drawable.bg_input)
            tvSubject.setTextColor(Color.rgb(32, 33, 39))
            tvSubject.setOnClickListener {
                if (subjects.isEmpty()) {
                    Toast.makeText(this, "Daftar mata pelajaran belum dimuat.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val labels = subjects.map { it.name }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("Pilih Mata Pelajaran")
                    .setItems(labels) { _, which ->
                        selectedSubject = subjects[which]
                        tvSubject.text = selectedSubject!!.name
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        }

        findViewById<View>(R.id.btnUploadFile).setOnClickListener {
            pdfPicker.launch(arrayOf("application/pdf"))
        }

        findViewById<View>(R.id.btnDeleteFile).setOnClickListener {
            selectedPdfUri = null
            selectedPdfName = ""
            if (!existingPdfUrl.isNullOrBlank()) {
                removeExistingPdf = true
                existingPdfUrl = null
            }
            tvFileName.text = "Pilih file PDF"
            tvFileDescription.text = "PDF materi pembelajaran"
        }

        btnSaveMaterial.setOnClickListener {
            saveMaterial()
        }

        loadInitialData()
    }

    override fun onResume() {
        super.onResume()
        SessionGuard.ensureAdmin(this)
    }

    private fun showVideoActionDialog() {
        val hasVideo = selectedVideoUri != null || (!existingVideoUrl.isNullOrBlank() && !removeExistingVideo)
        if (!hasVideo) {
            videoPicker.launch(arrayOf("video/mp4", "video/quicktime", "video/x-msvideo", "video/webm", "video/*"))
            return
        }
        val options = arrayOf("Pilih File Video Baru", "Hapus Video")
        AlertDialog.Builder(this)
            .setTitle("File Video Materi")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> videoPicker.launch(
                        arrayOf("video/mp4", "video/quicktime", "video/x-msvideo", "video/webm", "video/*")
                    )
                    1 -> {
                        selectedVideoUri = null
                        selectedVideoName = ""
                        if (!existingVideoUrl.isNullOrBlank()) {
                            removeExistingVideo = true
                            existingVideoUrl = null
                        }
                        etVideoUrl.setText("")
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun loadInitialData() {
        lifecycleScope.launch {
            try {
                val catRes = RetrofitClient.apiService.getCategories(all = 1)
                if (catRes.isSuccessful && catRes.body() != null) {
                    categories = catRes.body()!!.data
                    val matchedCategory = categories.firstOrNull { it.id == preferredCategoryId }
                    if (matchedCategory != null) {
                        selectedCategory = matchedCategory
                        tvCategory.text = matchedCategory.name
                    } else if (!lockCategorySelection) {
                        selectedCategory = categories.firstOrNull()
                        selectedCategory?.let { tvCategory.text = it.name }
                    }
                } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminAddMaterialActivity, catRes)) {
                    return@launch
                }

                val subjRes = RetrofitClient.apiService.getSubjects(all = 1)
                if (subjRes.isSuccessful && subjRes.body() != null) {
                    subjects = subjRes.body()!!.data
                    val matchedSubject = subjects.firstOrNull { it.id == preferredSubjectId }
                    if (matchedSubject != null) {
                        selectedSubject = matchedSubject
                        tvSubject.text = matchedSubject.name
                    } else if (!lockSubjectSelection) {
                        selectedSubject = subjects.firstOrNull()
                        selectedSubject?.let { tvSubject.text = it.name }
                    }
                } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminAddMaterialActivity, subjRes)) {
                    return@launch
                }

                if (editingMaterialId > 0) {
                    val matRes = RetrofitClient.apiService.getMaterialDetail(editingMaterialId)
                    if (matRes.isSuccessful && matRes.body() != null) {
                        val m = matRes.body()!!.data
                        etSubtopic.setText(m.title)
                        etMaterialText.setText(m.content.orEmpty())
                        existingPdfUrl = m.pdfUrl
                        existingVideoUrl = m.videoUrl

                        categories.firstOrNull { it.id == m.categoryId }?.let {
                            selectedCategory = it
                            tvCategory.text = it.name
                        }
                        subjects.firstOrNull { it.id == m.subjectId }?.let {
                            selectedSubject = it
                            tvSubject.text = it.name
                        }

                        if (!m.pdfUrl.isNullOrBlank()) {
                            tvFileName.text = m.pdfUrl.substringAfterLast('/')
                            tvFileDescription.text = "File PDF terpasang di server"
                        }
                        if (!m.videoUrl.isNullOrBlank()) {
                            etVideoUrl.setText(m.videoUrl.substringAfterLast('/'))
                        }
                    } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminAddMaterialActivity, matRes)) {
                        return@launch
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminAddMaterialActivity,
                    "Gagal memuat data formulir: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun getFileName(uri: Uri, fallback: String): String {
        var name = fallback
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) {
                name = cursor.getString(index)
            }
        }
        return name
    }

    private fun getFileSize(uri: Uri): Long {
        contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst() && index >= 0 && !cursor.isNull(index)) {
                val size = cursor.getLong(index)
                if (size >= 0L) return size
            }
        }
        return runCatching {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun formatFileSize(bytes: Long): String {
        if (bytes < 0L) return "ukuran tidak diketahui"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            val kb = bytes / 1024.0
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    private fun createStreamingUriRequestBody(
        uri: Uri,
        mediaType: MediaType?,
        contentLength: Long
    ): RequestBody {
        val resolver = contentResolver
        return object : RequestBody() {
            override fun contentType(): MediaType? = mediaType

            override fun contentLength(): Long = contentLength

            override fun writeTo(sink: BufferedSink) {
                val inputStream = resolver.openInputStream(uri)
                    ?: throw IOException("Tidak dapat membuka file untuk diunggah.")
                inputStream.use { stream ->
                    stream.source().use { source ->
                        sink.writeAll(source)
                    }
                }
            }
        }
    }

    private fun saveMaterial() {
        val category = selectedCategory
        val subject = selectedSubject
        if (category == null) {
            Toast.makeText(this, "Pilih kategori terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }
        if (subject == null) {
            Toast.makeText(this, "Pilih mata pelajaran terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }

        val title = etSubtopic.text.toString().trim()
        val contentText = etMaterialText.text.toString().trim()

        if (title.isEmpty()) {
            etSubtopic.error = "Judul materi wajib diisi"
            return
        }

        val hasPdf = selectedPdfUri != null || (!existingPdfUrl.isNullOrBlank() && !removeExistingPdf)
        val hasVideo = selectedVideoUri != null || (!existingVideoUrl.isNullOrBlank() && !removeExistingVideo)
        if (contentText.isEmpty() && !hasPdf && !hasVideo) {
            Toast.makeText(
                this,
                "Materi wajib memiliki minimal salah satu: teks materi, file PDF, atau file video.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        btnSaveMaterial.isEnabled = false
        btnSaveMaterial.text = "Menyimpan..."

        lifecycleScope.launch {
            try {
                val pdfPart = selectedPdfUri?.let { uri ->
                    val pdfSize = withContext(Dispatchers.IO) { getFileSize(uri) }
                    if (pdfSize > MAX_PDF_SIZE_BYTES) {
                        Toast.makeText(
                            this@AdminAddMaterialActivity,
                            "Ukuran PDF terlalu besar (${formatFileSize(pdfSize)}). Maksimal 10 MB.",
                            Toast.LENGTH_LONG
                        ).show()
                        restoreSaveButton()
                        return@launch
                    }
                    val canRead = withContext(Dispatchers.IO) {
                        runCatching { contentResolver.openInputStream(uri)?.use { true } ?: false }
                            .getOrDefault(false)
                    }
                    if (!canRead) {
                        Toast.makeText(this@AdminAddMaterialActivity, "Gagal membaca file PDF", Toast.LENGTH_SHORT).show()
                        restoreSaveButton()
                        return@launch
                    }
                    MultipartBody.Part.createFormData(
                        "pdf_file",
                        selectedPdfName.ifBlank { "materi.pdf" },
                        createStreamingUriRequestBody(
                            uri = uri,
                            mediaType = "application/pdf".toMediaTypeOrNull(),
                            contentLength = pdfSize
                        )
                    )
                }

                val videoPart = selectedVideoUri?.let { uri ->
                    val videoSize = withContext(Dispatchers.IO) { getFileSize(uri) }
                    if (videoSize > MAX_VIDEO_SIZE_BYTES) {
                        Toast.makeText(
                            this@AdminAddMaterialActivity,
                            "Ukuran video terlalu besar (${formatFileSize(videoSize)}). Maksimal 50 MB.",
                            Toast.LENGTH_LONG
                        ).show()
                        restoreSaveButton()
                        return@launch
                    }
                    val canRead = withContext(Dispatchers.IO) {
                        runCatching { contentResolver.openInputStream(uri)?.use { true } ?: false }
                            .getOrDefault(false)
                    }
                    if (!canRead) {
                        Toast.makeText(this@AdminAddMaterialActivity, "Gagal membaca file video", Toast.LENGTH_SHORT).show()
                        restoreSaveButton()
                        return@launch
                    }
                    val mime = contentResolver.getType(uri) ?: "video/mp4"
                    MultipartBody.Part.createFormData(
                        "video_file",
                        selectedVideoName.ifBlank { "video.mp4" },
                        createStreamingUriRequestBody(
                            uri = uri,
                            mediaType = mime.toMediaTypeOrNull(),
                            contentLength = videoSize
                        )
                    )
                }

                val categoryBody = category.id.toString().toRequestBody("text/plain".toMediaTypeOrNull())
                val subjectBody = subject.id.toString().toRequestBody("text/plain".toMediaTypeOrNull())
                val titleBody = title.toRequestBody("text/plain".toMediaTypeOrNull())
                val contentBody = if (editingMaterialId > 0 || contentText.isNotEmpty()) {
                    contentText.toRequestBody("text/plain".toMediaTypeOrNull())
                } else {
                    null
                }

                val res = if (editingMaterialId > 0) {
                    val methodBody = "PUT".toRequestBody("text/plain".toMediaTypeOrNull())
                    val removePdfBody = if (removeExistingPdf && pdfPart == null) {
                        "1".toRequestBody("text/plain".toMediaTypeOrNull())
                    } else {
                        null
                    }
                    val removeVideoBody = if (removeExistingVideo && videoPart == null) {
                        "1".toRequestBody("text/plain".toMediaTypeOrNull())
                    } else {
                        null
                    }
                    RetrofitClient.apiService.updateMaterial(
                        materialId = editingMaterialId,
                        method = methodBody,
                        categoryId = categoryBody,
                        subjectId = subjectBody,
                        title = titleBody,
                        description = null,
                        content = contentBody,
                        removePdf = removePdfBody,
                        removeVideo = removeVideoBody,
                        pdfFile = pdfPart,
                        videoFile = videoPart
                    )
                } else {
                    RetrofitClient.apiService.createMaterial(
                        categoryId = categoryBody,
                        subjectId = subjectBody,
                        title = titleBody,
                        description = null,
                        content = contentBody,
                        pdfFile = pdfPart,
                        videoFile = videoPart
                    )
                }

                if (res.isSuccessful) {
                    Toast.makeText(
                        this@AdminAddMaterialActivity,
                        res.body()?.message ?: "Materi berhasil disimpan.",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminAddMaterialActivity, res)) return@launch
                    Toast.makeText(this@AdminAddMaterialActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                    restoreSaveButton()
                }
            } catch (e: SocketTimeoutException) {
                Toast.makeText(
                    this@AdminAddMaterialActivity,
                    "Unggahan timeout. Pastikan koneksi stabil dan ukuran file tidak terlalu besar.",
                    Toast.LENGTH_LONG
                ).show()
                restoreSaveButton()
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminAddMaterialActivity,
                    "Gagal menyimpan materi: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
                restoreSaveButton()
            }
        }
    }

    private fun restoreSaveButton() {
        btnSaveMaterial.isEnabled = true
        btnSaveMaterial.text = if (editingMaterialId > 0) "Perbarui Materi" else "Simpan Materi"
    }
}

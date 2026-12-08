package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionGuard
import com.example.modulku.data.local.SessionManager
import com.example.modulku.data.model.ProgressSummaryData
import com.example.modulku.data.model.UpdatePasswordRequest
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class ProfileActivity : AppCompatActivity() {

    private lateinit var tvStudentAvatar: TextView
    private lateinit var tvStudentName: TextView
    private lateinit var tvStudentNisn: TextView
    private lateinit var tvStudentClass: TextView

    private var progressData: ProgressSummaryData? = null
    private var pendingAvatarUri: Uri? = null
    private var pendingAvatarLabel: TextView? = null

    private val avatarPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pendingAvatarUri = uri
            pendingAvatarLabel?.text = "Foto dipilih: ${getFileName(uri)}"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!SessionGuard.ensureSiswa(this)) return

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_profile)

        tvStudentAvatar = findViewById(R.id.tvStudentAvatar)
        tvStudentName = findViewById(R.id.tvStudentName)
        tvStudentNisn = findViewById(R.id.tvStudentNisn)
        tvStudentClass = findViewById(R.id.tvStudentClass)

        bindFromSession()
        loadProfileFromServer()

        tvStudentName.setOnClickListener { showAccountActionsDialog() }
        tvStudentAvatar.setOnClickListener { showAccountActionsDialog() }
        tvStudentClass.setOnClickListener { showProgressDetailDialog() }

        findViewById<View>(R.id.btnCancelLogout).setOnClickListener {
            // Tetap di halaman profil
        }

        findViewById<View>(R.id.btnConfirmLogout).setOnClickListener {
            showLogoutConfirmation()
        }

        findViewById<View>(R.id.navBeranda).setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
            finish()
        }

        findViewById<View>(R.id.navRiwayat).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureSiswa(this)) return
        bindFromSession()
    }

    private fun bindFromSession() {
        tvStudentAvatar.text = SessionManager.getInitials()
        tvStudentName.text = SessionManager.getName().ifBlank { "Siswa" }
        tvStudentNisn.text = SessionManager.getEmail().ifBlank { "-" }
        val p = progressData
        tvStudentClass.text = if (p != null) {
            "${p.completedMaterials}/${p.totalMaterials} materi (${p.percentage.toInt()}%)"
        } else {
            "Siswa"
        }
    }

    private fun loadProfileFromServer() {
        lifecycleScope.launch {
            try {
                val userRes = RetrofitClient.apiService.getUser()
                if (userRes.isSuccessful && userRes.body() != null) {
                    SessionManager.saveUser(userRes.body()!!.user)
                    bindFromSession()
                } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@ProfileActivity, userRes)) {
                    return@launch
                }

                val progRes = RetrofitClient.apiService.getProgress()
                if (progRes.isSuccessful && progRes.body() != null) {
                    progressData = progRes.body()!!.data
                    bindFromSession()
                } else if (ApiErrorParser.handleUnauthorizedIfNeeded(this@ProfileActivity, progRes)) {
                    return@launch
                }
            } catch (_: Exception) {
                // Tetap tampilkan data sesi tersimpan
            }
        }
    }

    private fun showAccountActionsDialog() {
        val actions = arrayOf(
            "Edit Profil & Avatar",
            "Ganti Password"
        )
        AlertDialog.Builder(this)
            .setTitle("Pengaturan Akun")
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> showEditProfileDialog()
                    1 -> showChangePasswordDialog()
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showEditProfileDialog() {
        pendingAvatarUri = null
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (8 * density).toInt(), pad, 0)
        }

        val etName = EditText(this).apply {
            hint = "Nama lengkap"
            setText(SessionManager.getName())
        }
        val etEmail = EditText(this).apply {
            hint = "Email"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(SessionManager.getEmail())
        }
        val tvAvatarPick = TextView(this).apply {
            val currentAvatar = SessionManager.getAvatar()
            text = if (currentAvatar.isNullOrBlank()) {
                "Ketuk untuk pilih foto avatar (opsional)"
            } else {
                "Avatar terpasang · Ketuk untuk ganti foto"
            }
            textSize = 13f
            setTextColor(Color.rgb(64, 88, 229))
            setPadding(0, (12 * density).toInt(), 0, (4 * density).toInt())
            setOnClickListener { avatarPicker.launch("image/*") }
        }
        pendingAvatarLabel = tvAvatarPick

        container.addView(etName)
        container.addView(etEmail)
        container.addView(tvAvatarPick)

        AlertDialog.Builder(this)
            .setTitle("Edit Profil")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setNeutralButton("Hapus Avatar") { _, _ ->
                submitProfileUpdate(
                    name = etName.text.toString().trim(),
                    email = etEmail.text.toString().trim(),
                    removeAvatar = true,
                    avatarUri = null
                )
            }
            .setPositiveButton("Simpan") { _, _ ->
                submitProfileUpdate(
                    name = etName.text.toString().trim(),
                    email = etEmail.text.toString().trim(),
                    removeAvatar = false,
                    avatarUri = pendingAvatarUri
                )
            }
            .show()
    }

    private fun submitProfileUpdate(
        name: String,
        email: String,
        removeAvatar: Boolean,
        avatarUri: Uri?
    ) {
        if (name.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Nama dan email valid wajib diisi.", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            try {
                val nameBody = name.toRequestBody("text/plain".toMediaTypeOrNull())
                val emailBody = email.toRequestBody("text/plain".toMediaTypeOrNull())
                val removeBody = if (removeAvatar) {
                    "1".toRequestBody("text/plain".toMediaTypeOrNull())
                } else {
                    null
                }
                val avatarPart = avatarUri?.let { createAvatarPart(it) }

                val res = RetrofitClient.apiService.updateProfileMultipart(
                    name = nameBody,
                    email = emailBody,
                    removeAvatar = removeBody,
                    avatar = avatarPart
                )

                if (res.isSuccessful && res.body() != null) {
                    SessionManager.saveUser(res.body()!!.user)
                    bindFromSession()
                    Toast.makeText(
                        this@ProfileActivity,
                        res.body()?.message ?: "Profil berhasil diperbarui.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@ProfileActivity, res)) return@launch
                    Toast.makeText(this@ProfileActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@ProfileActivity,
                    "Gagal memperbarui profil: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showChangePasswordDialog() {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (8 * density).toInt(), pad, 0)
        }

        val etCurrent = EditText(this).apply {
            hint = "Password saat ini"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etNew = EditText(this).apply {
            hint = "Password baru (min. 8 karakter)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etConfirm = EditText(this).apply {
            hint = "Konfirmasi password baru"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        container.addView(etCurrent)
        container.addView(etNew)
        container.addView(etConfirm)

        AlertDialog.Builder(this)
            .setTitle("Ganti Password")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val cur = etCurrent.text.toString()
                val nw = etNew.text.toString()
                val cnf = etConfirm.text.toString()
                if (cur.isEmpty() || nw.length < 8 || nw != cnf) {
                    Toast.makeText(
                        this,
                        "Periksa password saat ini, minimal 8 karakter, dan konfirmasi.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    try {
                        val res = RetrofitClient.apiService.updatePassword(
                            UpdatePasswordRequest(cur, nw, cnf)
                        )
                        if (res.isSuccessful) {
                            Toast.makeText(
                                this@ProfileActivity,
                                res.body()?.message ?: "Password berhasil diperbarui.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            if (ApiErrorParser.handleUnauthorizedIfNeeded(this@ProfileActivity, res)) return@launch
                            Toast.makeText(this@ProfileActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(
                            this@ProfileActivity,
                            "Gagal mengganti password: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            .show()
    }

    private fun showProgressDetailDialog() {
        val p = progressData
        if (p == null) {
            loadProfileFromServer()
            Toast.makeText(this, "Memuat ringkasan progres...", Toast.LENGTH_SHORT).show()
            return
        }
        val text = buildString {
            appendLine("Total selesai: ${p.completedMaterials}/${p.totalMaterials} (${p.percentage}%)")
            if (p.subjects.isNotEmpty()) {
                appendLine()
                p.subjects.forEach { s ->
                    appendLine("• ${s.subjectName}: ${s.completedMaterials}/${s.totalMaterials} (${s.percentage}%)")
                }
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Progres Belajar")
            .setMessage(text.trim())
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun createAvatarPart(uri: Uri): MultipartBody.Part? {
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val mime = contentResolver.getType(uri) ?: "image/jpeg"
        val body = bytes.toRequestBody(mime.toMediaTypeOrNull())
        return MultipartBody.Part.createFormData("avatar", getFileName(uri), body)
    }

    private fun getFileName(uri: Uri): String {
        var name = "avatar.jpg"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) {
                name = cursor.getString(idx)
            }
        }
        return name
    }

    private fun showLogoutConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("Keluar akun")
            .setMessage("Apakah kamu yakin ingin keluar dari akun?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Keluar") { _, _ ->
                performLogout()
            }
            .show()
    }

    private fun performLogout() {
        lifecycleScope.launch {
            runCatching { RetrofitClient.apiService.logout() }
            SessionManager.clearSession()
            val intent = Intent(this@ProfileActivity, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            finish()
        }
    }
}

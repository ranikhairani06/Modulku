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
import com.example.modulku.data.model.UpdatePasswordRequest
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class AdminProfileActivity : AppCompatActivity() {

    private lateinit var tvAdminAvatar: TextView
    private lateinit var tvAdminProfileName: TextView
    private lateinit var tvAdminFullName: TextView
    private lateinit var tvAdminRole: TextView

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

        if (!SessionGuard.ensureAdmin(this)) return

        setContentView(R.layout.activity_admin_profile)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        tvAdminAvatar = findViewById(R.id.tvAdminAvatar)
        tvAdminProfileName = findViewById(R.id.tvAdminProfileName)
        tvAdminFullName = findViewById(R.id.tvAdminFullName)
        tvAdminRole = findViewById(R.id.tvAdminRole)

        bindFromSession()
        loadProfileFromServer()

        tvAdminProfileName.setOnClickListener { showAccountActionsDialog() }
        tvAdminAvatar.setOnClickListener { showAccountActionsDialog() }

        findViewById<View>(R.id.navBeranda).setOnClickListener {
            startActivity(Intent(this, AdminHomeActivity::class.java))
            finish()
        }

        findViewById<View>(R.id.navProfil).setOnClickListener {
            // Tetap di halaman profil admin
        }

        findViewById<View>(R.id.btnLogout).setOnClickListener {
            showLogoutConfirmation()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!SessionGuard.ensureAdmin(this)) return
        bindFromSession()
    }

    private fun bindFromSession() {
        val name = SessionManager.getName().ifBlank { "Admin" }
        val email = SessionManager.getEmail()
        tvAdminAvatar.text = SessionManager.getInitials()
        tvAdminProfileName.text = name
        tvAdminFullName.text = name
        tvAdminRole.text = if (email.isNotBlank()) "Admin ($email)" else "Admin"
    }

    private fun loadProfileFromServer() {
        lifecycleScope.launch {
            try {
                val res = RetrofitClient.apiService.getUser()
                if (res.isSuccessful && res.body() != null) {
                    SessionManager.saveUser(res.body()!!.user)
                    bindFromSession()
                } else {
                    ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminProfileActivity, res)
                }
            } catch (_: Exception) {
                // Gunakan data sesi tersimpan
            }
        }
    }

    private fun showAccountActionsDialog() {
        val actions = arrayOf(
            "Edit Profil & Avatar",
            "Ganti Password"
        )
        AlertDialog.Builder(this)
            .setTitle("Pengaturan Akun Admin")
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
            .setTitle("Edit Profil Admin")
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
                        this@AdminProfileActivity,
                        res.body()?.message ?: "Profil berhasil diperbarui.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminProfileActivity, res)) return@launch
                    Toast.makeText(this@AdminProfileActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@AdminProfileActivity,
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
                                this@AdminProfileActivity,
                                res.body()?.message ?: "Password berhasil diperbarui.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            if (ApiErrorParser.handleUnauthorizedIfNeeded(this@AdminProfileActivity, res)) return@launch
                            Toast.makeText(this@AdminProfileActivity, ApiErrorParser.parse(res), Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(
                            this@AdminProfileActivity,
                            "Gagal mengganti password: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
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
                lifecycleScope.launch {
                    runCatching { RetrofitClient.apiService.logout() }
                    SessionManager.clearSession()
                    val intent = Intent(this@AdminProfileActivity, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    finish()
                }
            }
            .show()
    }
}

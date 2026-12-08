package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionManager
import com.example.modulku.data.model.ForgotPasswordRequest
import com.example.modulku.data.model.LoginRequest
import com.example.modulku.data.model.ResetPasswordRequest
import com.example.modulku.data.remote.ApiErrorParser
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var tvSiswa: TextView
    private lateinit var tvAdmin: TextView
    private lateinit var tvUsernameLabel: TextView
    private lateinit var etUsername: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button

    private var selectedRole = "Siswa"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(238, 240, 245)
        window.navigationBarColor = Color.rgb(238, 240, 245)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        setContentView(R.layout.activity_login)

        tvSiswa = findViewById(R.id.tvSiswa)
        tvAdmin = findViewById(R.id.tvAdmin)
        tvUsernameLabel = findViewById(R.id.tvUsernameLabel)
        etUsername = findViewById(R.id.etUsername)
        etPassword = findViewById(R.id.etPassword)
        btnLogin = findViewById(R.id.btnLogin)

        configureEmailField()

        tvSiswa.setOnClickListener { pilihRole("Siswa") }
        tvAdmin.setOnClickListener { pilihRole("Admin") }
        btnLogin.setOnClickListener { prosesLogin() }

        findViewById<View>(R.id.tvForgotPassword).setOnClickListener {
            showForgotPasswordOptionsDialog()
        }
    }

    private fun configureEmailField() {
        tvUsernameLabel.text = "Email"
        etUsername.hint = "Masukkan email"
        etUsername.inputType =
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
    }

    private fun prosesLogin() {
        val email = etUsername.text.toString().trim()
        val password = etPassword.text.toString()

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(
                this,
                "Email dan password wajib diisi",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(
                this,
                "Format email tidak valid",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        btnLogin.isEnabled = false
        btnLogin.text = "Memproses..."

        lifecycleScope.launch {
            try {
                val response = RetrofitClient.apiService.login(
                    LoginRequest(
                        email = email,
                        password = password
                    )
                )

                if (response.isSuccessful) {
                    val result = response.body()
                    if (result != null) {
                        val expectedBackendRole = if (selectedRole == "Admin") "admin" else "siswa"
                        if (result.user.role != expectedBackendRole) {
                            SessionManager.saveLogin(result)
                            runCatching { RetrofitClient.apiService.logout() }
                            SessionManager.clearSession()

                            val roleLabel = when (result.user.role) {
                                "admin" -> "Admin"
                                "siswa" -> "Siswa"
                                else -> result.user.role
                            }
                            Toast.makeText(
                                this@LoginActivity,
                                "Akun ini terdaftar sebagai $roleLabel. Silakan pilih tab $roleLabel.",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            SessionManager.saveLogin(result)
                            navigateAfterLogin(result.user.role)
                        }
                    }
                } else {
                    val message = ApiErrorParser.parse(response)
                    Toast.makeText(
                        this@LoginActivity,
                        message,
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@LoginActivity,
                    "Tidak dapat terhubung ke server: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                btnLogin.isEnabled = true
                btnLogin.text = "Masuk"
            }
        }
    }

    private fun showForgotPasswordOptionsDialog() {
        val options = arrayOf(
            "Kirim Instruksi Reset Password",
            "Reset Password dengan Token"
        )
        AlertDialog.Builder(this)
            .setTitle("Lupa Password")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showForgotPasswordDialog()
                    1 -> showResetPasswordDialog()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showForgotPasswordDialog() {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (8 * density).toInt(), pad, 0)
        }

        val etEmail = EditText(this).apply {
            hint = "Masukkan email akun Anda"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(etUsername.text.toString().trim())
        }
        container.addView(etEmail)

        AlertDialog.Builder(this)
            .setTitle("Kirim Reset Password")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Kirim") { _, _ ->
                val email = etEmail.text.toString().trim()
                if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    Toast.makeText(this, "Format email tidak valid", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    try {
                        val res = RetrofitClient.apiService.forgotPassword(
                            ForgotPasswordRequest(email = email)
                        )
                        if (res.isSuccessful) {
                            Toast.makeText(
                                this@LoginActivity,
                                res.body()?.message ?: "Instruksi reset password telah dikirim.",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            Toast.makeText(
                                this@LoginActivity,
                                ApiErrorParser.parse(res),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(
                            this@LoginActivity,
                            "Gagal mengirim permintaan: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            .show()
    }

    private fun showResetPasswordDialog() {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, (8 * density).toInt(), pad, 0)
        }

        val etToken = EditText(this).apply {
            hint = "Token reset password"
            inputType = InputType.TYPE_CLASS_TEXT
        }
        val etEmail = EditText(this).apply {
            hint = "Email akun"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(etUsername.text.toString().trim())
        }
        val etNewPassword = EditText(this).apply {
            hint = "Password baru (min. 8 karakter)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etConfirmPassword = EditText(this).apply {
            hint = "Konfirmasi password baru"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        container.addView(etToken)
        container.addView(etEmail)
        container.addView(etNewPassword)
        container.addView(etConfirmPassword)

        AlertDialog.Builder(this)
            .setTitle("Reset Password")
            .setView(container)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val token = etToken.text.toString().trim()
                val email = etEmail.text.toString().trim()
                val newPass = etNewPassword.text.toString()
                val confirmPass = etConfirmPassword.text.toString()

                if (token.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    Toast.makeText(this, "Token dan email valid wajib diisi", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (newPass.length < 8) {
                    Toast.makeText(this, "Password minimal 8 karakter", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (newPass != confirmPass) {
                    Toast.makeText(this, "Konfirmasi password tidak cocok", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                lifecycleScope.launch {
                    try {
                        val res = RetrofitClient.apiService.resetPassword(
                            ResetPasswordRequest(
                                token = token,
                                email = email,
                                password = newPass,
                                passwordConfirmation = confirmPass
                            )
                        )
                        if (res.isSuccessful) {
                            Toast.makeText(
                                this@LoginActivity,
                                res.body()?.message ?: "Password berhasil direset. Silakan login kembali.",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            Toast.makeText(
                                this@LoginActivity,
                                ApiErrorParser.parse(res),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } catch (e: Exception) {
                        Toast.makeText(
                            this@LoginActivity,
                            "Gagal mereset password: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            .show()
    }

    private fun navigateAfterLogin(role: String) {
        val intent = if (role == "admin") {
            Intent(this, AdminHomeActivity::class.java)
        } else {
            Intent(this, HomeActivity::class.java)
        }
        startActivity(intent)
        finish()
    }

    private fun pilihRole(role: String) {
        selectedRole = role
        val siswaDipilih = role == "Siswa"

        tvSiswa.setBackgroundResource(
            if (siswaDipilih) R.drawable.bg_role_selected
            else android.R.color.transparent
        )
        tvAdmin.setBackgroundResource(
            if (!siswaDipilih) R.drawable.bg_role_selected
            else android.R.color.transparent
        )

        tvSiswa.setTextColor(
            Color.parseColor(if (siswaDipilih) "#4058E5" else "#555965")
        )
        tvAdmin.setTextColor(
            Color.parseColor(if (!siswaDipilih) "#4058E5" else "#555965")
        )

        configureEmailField()

        etUsername.text.clear()
        etPassword.text.clear()
    }
}

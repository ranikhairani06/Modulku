package com.example.modulku

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.modulku.data.local.SessionManager
import com.example.modulku.data.remote.RetrofitClient
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())

    private val checkSessionAndNavigate = Runnable {
        if (!SessionManager.isLoggedIn()) {
            SessionManager.clearSession()
            navigateTo(LoginActivity::class.java)
            return@Runnable
        }

        lifecycleScope.launch {
            try {
                val response = RetrofitClient.apiService.getUser()
                if (response.isSuccessful && response.body() != null) {
                    val user = response.body()!!.user
                    SessionManager.saveUser(user)
                    navigateByRole(user.role, clearInvalidOnUnknown = true)
                } else {
                    SessionManager.clearSession()
                    navigateTo(LoginActivity::class.java)
                }
            } catch (_: Exception) {
                // Jika offline tetapi sudah pernah login, izinkan masuk sesuai role tersimpan
                navigateByRole(SessionManager.getRole(), clearInvalidOnUnknown = false)
            }
        }
    }

    private fun navigateByRole(role: String, clearInvalidOnUnknown: Boolean) {
        when (role) {
            "admin" -> navigateTo(AdminHomeActivity::class.java)
            "siswa" -> navigateTo(HomeActivity::class.java)
            else -> {
                if (clearInvalidOnUnknown) {
                    SessionManager.clearSession()
                }
                navigateTo(LoginActivity::class.java)
            }
        }
    }

    private fun navigateTo(target: Class<*>) {
        if (isFinishing || isDestroyed) return
        startActivity(Intent(this, target))
        finish()
        overridePendingTransition(
            android.R.anim.fade_in,
            android.R.anim.fade_out
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        setContentView(R.layout.activity_main)

        handler.postDelayed(checkSessionAndNavigate, 2500)
    }

    override fun onDestroy() {
        handler.removeCallbacks(checkSessionAndNavigate)
        super.onDestroy()
    }
}

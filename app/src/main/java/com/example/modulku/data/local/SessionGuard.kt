package com.example.modulku.data.local

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import com.example.modulku.AdminHomeActivity
import com.example.modulku.HomeActivity
import com.example.modulku.LoginActivity

object SessionGuard {

    fun ensureSiswa(activity: AppCompatActivity): Boolean = ensureRole(activity, "siswa")

    fun ensureAdmin(activity: AppCompatActivity): Boolean = ensureRole(activity, "admin")

    fun ensureRole(activity: AppCompatActivity, expectedRole: String): Boolean {
        if (!SessionManager.isLoggedIn()) {
            SessionManager.clearSession()
            redirect(activity, LoginActivity::class.java)
            return false
        }

        val currentRole = SessionManager.getRole()
        if (currentRole == expectedRole) {
            return true
        }

        when (currentRole) {
            "admin" -> redirect(activity, AdminHomeActivity::class.java)
            "siswa" -> redirect(activity, HomeActivity::class.java)
            else -> {
                SessionManager.clearSession()
                redirect(activity, LoginActivity::class.java)
            }
        }
        return false
    }

    private fun redirect(activity: AppCompatActivity, target: Class<*>) {
        if (activity.isFinishing || activity.isDestroyed) return
        val intent = Intent(activity, target).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        activity.startActivity(intent)
        activity.finish()
    }
}

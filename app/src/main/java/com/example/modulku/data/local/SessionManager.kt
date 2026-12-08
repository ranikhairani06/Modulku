package com.example.modulku.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.modulku.data.model.Category
import com.example.modulku.data.model.LoginResponse
import com.example.modulku.data.model.UserData
import com.example.modulku.data.remote.RetrofitClient
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class LastOpenedMaterial(
    val materialId: Int,
    val materialTitle: String,
    val materialDescription: String?,
    val materialContent: String?,
    val pdfUrl: String?,
    val videoUrl: String?,
    val categoryId: Int,
    val categoryName: String,
    val subjectId: Int,
    val subjectName: String
)

object SessionManager {

    const val SESSION_DURATION_MS: Long = 7L * 24L * 60L * 60L * 1000L

    private const val PREF_NAME = "modulku_session"
    private const val KEY_TOKEN = "token"
    private const val KEY_SESSION_EXPIRES_AT = "session_expires_at"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_NAME = "name"
    private const val KEY_EMAIL = "email"
    private const val KEY_ROLE = "role"
    private const val KEY_AVATAR = "avatar"
    private const val KEY_AVATAR_FULL_URL = "avatar_full_url"
    private const val KEY_CACHED_CATEGORIES = "cached_categories_v1"

    private lateinit var prefs: SharedPreferences
    private val gson = Gson()

    fun init(context: Context) {
        if (!::prefs.isInitialized) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
    }

    fun isInitialized(): Boolean = ::prefs.isInitialized

    fun calculateSessionExpiry(nowMs: Long = System.currentTimeMillis()): Long =
        nowMs + SESSION_DURATION_MS

    fun isSessionValid(
        token: String?,
        expiresAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = !token.isNullOrBlank() && expiresAtMs > 0L && nowMs < expiresAtMs

    fun saveLogin(loginResponse: LoginResponse, nowMs: Long = System.currentTimeMillis()) {
        if (!::prefs.isInitialized) return
        val expiresAt = calculateSessionExpiry(nowMs)
        prefs.edit()
            .putString(KEY_TOKEN, loginResponse.token)
            .putLong(KEY_SESSION_EXPIRES_AT, expiresAt)
            .commit()
        saveUser(loginResponse.user)
    }

    fun saveUser(user: UserData) {
        if (!::prefs.isInitialized) return
        val editor = prefs.edit()
            .putInt(KEY_USER_ID, user.id)
            .putString(KEY_NAME, user.name)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_ROLE, user.role)

        if (user.avatar.isNullOrBlank()) {
            editor.remove(KEY_AVATAR)
        } else {
            editor.putString(KEY_AVATAR, user.avatar)
        }

        val resolvedAvatarUrl = RetrofitClient.resolveFileUrl(user.avatarFullUrl ?: user.avatar)
        if (resolvedAvatarUrl.isNullOrBlank()) {
            editor.remove(KEY_AVATAR_FULL_URL)
        } else {
            editor.putString(KEY_AVATAR_FULL_URL, resolvedAvatarUrl)
        }

        editor.commit()
    }

    fun getToken(): String? = if (::prefs.isInitialized) prefs.getString(KEY_TOKEN, null) else null

    fun getBearerToken(): String? = getToken()?.let { "Bearer $it" }

    fun getUserId(): Int = if (::prefs.isInitialized) prefs.getInt(KEY_USER_ID, -1) else -1

    fun getName(): String = (if (::prefs.isInitialized) prefs.getString(KEY_NAME, null) else null) ?: ""

    fun getEmail(): String = (if (::prefs.isInitialized) prefs.getString(KEY_EMAIL, null) else null) ?: ""

    fun getRole(): String = (if (::prefs.isInitialized) prefs.getString(KEY_ROLE, null) else null) ?: ""

    fun getAvatar(): String? = if (::prefs.isInitialized) prefs.getString(KEY_AVATAR, null) else null

    fun getAvatarFullUrl(): String? {
        if (!::prefs.isInitialized) return null
        val saved = prefs.getString(KEY_AVATAR_FULL_URL, null) ?: getAvatar()
        return RetrofitClient.resolveFileUrl(saved)
    }

    fun isAdmin(): Boolean = getRole() == "admin"

    fun isSiswa(): Boolean = getRole() == "siswa"

    fun getSessionExpiresAt(): Long =
        if (::prefs.isInitialized) prefs.getLong(KEY_SESSION_EXPIRES_AT, 0L) else 0L

    fun isSessionExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!::prefs.isInitialized) return true
        val token = getToken()
        if (token.isNullOrBlank()) return true

        val savedExpiry = prefs.getLong(KEY_SESSION_EXPIRES_AT, 0L)
        if (savedExpiry <= 0L) {
            val migratedExpiry = calculateSessionExpiry(nowMs)
            prefs.edit().putLong(KEY_SESSION_EXPIRES_AT, migratedExpiry).apply()
            return false
        }
        return !isSessionValid(token, savedExpiry, nowMs)
    }

    fun isLoggedIn(nowMs: Long = System.currentTimeMillis()): Boolean =
        !getToken().isNullOrBlank() && !isSessionExpired(nowMs)

    fun saveCachedCategories(categories: List<Category>) {
        if (!::prefs.isInitialized) return
        prefs.edit().putString(KEY_CACHED_CATEGORIES, gson.toJson(categories)).apply()
    }

    fun getCachedCategories(): List<Category> {
        if (!::prefs.isInitialized) return emptyList()
        val raw = prefs.getString(KEY_CACHED_CATEGORIES, null) ?: return emptyList()
        val type = object : TypeToken<List<Category>>() {}.type
        return runCatching { gson.fromJson<List<Category>>(raw, type) }.getOrNull() ?: emptyList()
    }

    fun getInitials(): String {
        val parts = getName().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "MK"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }

    fun saveLastOpenedMaterial(item: LastOpenedMaterial) {
        if (!::prefs.isInitialized) return
        val uid = getUserId()
        prefs.edit().putString("last_opened_v2_$uid", gson.toJson(item)).apply()
    }

    fun getLastOpenedMaterial(): LastOpenedMaterial? {
        if (!::prefs.isInitialized) return null
        val uid = getUserId()
        val raw = prefs.getString("last_opened_v2_$uid", null) ?: return null
        return runCatching { gson.fromJson(raw, LastOpenedMaterial::class.java) }.getOrNull()
    }

    fun clearSession() {
        if (!::prefs.isInitialized) return
        val uid = getUserId()
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_SESSION_EXPIRES_AT)
            .remove(KEY_USER_ID)
            .remove(KEY_NAME)
            .remove(KEY_EMAIL)
            .remove(KEY_ROLE)
            .remove(KEY_AVATAR)
            .remove(KEY_AVATAR_FULL_URL)
            .remove("last_opened_$uid")
            .remove("history_$uid")
            .remove("username")
            .remove("must_change_password")
            .remove("student_id")
            .remove("nisn")
            .remove("class_room_name")
            .remove("class_grade_level")
            .remove("cohort_year")
            .remove("teacher_id")
            .remove("employee_no")
            .commit()
    }
}

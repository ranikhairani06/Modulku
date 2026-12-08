package com.example.modulku.data.remote

import android.content.Context
import android.content.Intent
import com.example.modulku.LoginActivity
import com.example.modulku.data.local.SessionManager
import org.json.JSONObject
import retrofit2.Response

object ApiErrorParser {

    fun parse(response: Response<*>): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val parsedMessage = runCatching {
            if (raw.isBlank()) return@runCatching null
            val json = JSONObject(raw)
            val errors = json.optJSONObject("errors")
            if (errors != null && errors.length() > 0) {
                val firstKey = errors.keys().next()
                val arr = errors.optJSONArray(firstKey)
                if (arr != null && arr.length() > 0) {
                    return@runCatching arr.getString(0)
                }
            }
            json.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()

        return when (response.code()) {
            401 -> parsedMessage ?: "Sesi login telah berakhir. Silakan masuk kembali."
            403 -> parsedMessage ?: "Akses ditolak oleh server."
            404 -> parsedMessage ?: "Data tidak ditemukan."
            409 -> parsedMessage ?: "Percobaan ini sudah pernah dikumpulkan."
            413 -> parsedMessage ?: "Ukuran file terlalu besar untuk diunggah ke server."
            422 -> parsedMessage ?: "Data yang dikirim tidak valid."
            429 -> "Terlalu banyak percobaan. Tunggu sebentar lalu coba lagi."
            in 500..599 -> "Terjadi kesalahan pada server (${response.code()})."
            else -> parsedMessage ?: "Permintaan gagal (HTTP ${response.code()})."
        }
    }

    fun handleUnauthorizedIfNeeded(context: Context, response: Response<*>): Boolean {
        if (response.code() == 401) {
            SessionManager.clearSession()
            val intent = Intent(context, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            context.startActivity(intent)
            return true
        }
        return false
    }
}

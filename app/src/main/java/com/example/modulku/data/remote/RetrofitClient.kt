package com.example.modulku.data.remote

import com.example.modulku.data.local.SessionManager
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.URI
import java.util.concurrent.TimeUnit

object RetrofitClient {

    const val SERVER_SCHEME = "https"
    const val SERVER_HOST = "modulku.wasmer.app"
    const val SERVER_ORIGIN = "$SERVER_SCHEME://$SERVER_HOST"
    const val BASE_URL = "$SERVER_ORIGIN/api/"
    const val STORAGE_BASE_URL = "$SERVER_ORIGIN/storage/"

    fun resolveFileUrl(path: String?): String? {
        val trimmed = path?.trim()
        if (trimmed.isNullOrEmpty()) return null

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return rewriteLocalhostForDevice(trimmed)
        }

        val cleanPath = trimmed.trimStart('/')
        return if (cleanPath.startsWith("storage/", ignoreCase = true)) {
            "$SERVER_ORIGIN/$cleanPath"
        } else {
            STORAGE_BASE_URL + cleanPath
        }
    }

    private fun rewriteLocalhostForDevice(url: String): String {
        val parsed = runCatching { URI(url) }.getOrNull()
        if (parsed != null && !parsed.host.isNullOrBlank()) {
            val host = parsed.host.lowercase()
            if (host == "localhost" || host == "127.0.0.1") {
                return runCatching {
                    URI(
                        SERVER_SCHEME,
                        parsed.userInfo,
                        SERVER_HOST,
                        -1,
                        parsed.path,
                        parsed.query,
                        parsed.fragment
                    ).toString()
                }.getOrElse {
                    url.replaceFirst(
                        Regex("(?i)^https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?"),
                        SERVER_ORIGIN
                    )
                }
            }
            return url
        }

        return url.replaceFirst(
            Regex("(?i)^https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?"),
            SERVER_ORIGIN
        )
    }

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()
            .header("Accept", "application/json")

        if (original.header("Authorization") == null) {
            val token = SessionManager.getToken()
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
        }

        chain.proceed(builder.build())
    }

    private val bodyLoggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val headersLoggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.HEADERS
    }

    private val smartLoggingInterceptor = Interceptor { chain ->
        val isMultipart = chain.request().body?.contentType()?.type.equals("multipart", ignoreCase = true)
        if (isMultipart) {
            headersLoggingInterceptor.intercept(chain)
        } else {
            bodyLoggingInterceptor.intercept(chain)
        }
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .addInterceptor(smartLoggingInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()

    val mediaDownloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .build()
    }

    val instance: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val apiService: ApiService by lazy {
        instance.create(ApiService::class.java)
    }
}

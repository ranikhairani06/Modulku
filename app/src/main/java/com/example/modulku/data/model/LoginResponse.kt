package com.example.modulku.data.model

import com.google.gson.annotations.SerializedName

data class LoginResponse(
    val message: String? = null,
    val user: UserData,
    val token: String,
    @SerializedName("token_type")
    val tokenType: String = "Bearer"
)

data class UserData(
    val id: Int,
    val name: String,
    val email: String,
    val role: String,
    val avatar: String? = null,
    @SerializedName("avatar_full_url")
    val avatarFullUrl: String? = null,
    @SerializedName("email_verified_at")
    val emailVerifiedAt: String? = null,
    @SerializedName("created_at")
    val createdAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null
) {
    val isAdmin: Boolean
        get() = role == "admin"

    val isSiswa: Boolean
        get() = role == "siswa"
}

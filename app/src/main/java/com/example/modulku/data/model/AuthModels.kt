package com.example.modulku.data.model

import com.google.gson.annotations.SerializedName

data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    @SerializedName("password_confirmation")
    val passwordConfirmation: String
)

data class ForgotPasswordRequest(
    val email: String
)

data class ResetPasswordRequest(
    val token: String,
    val email: String,
    val password: String,
    @SerializedName("password_confirmation")
    val passwordConfirmation: String
)

data class UpdateProfileRequest(
    val name: String? = null,
    val email: String? = null,
    @SerializedName("remove_avatar")
    val removeAvatar: Boolean? = null
)

data class UpdatePasswordRequest(
    @SerializedName("current_password")
    val currentPassword: String,
    val password: String,
    @SerializedName("password_confirmation")
    val passwordConfirmation: String
)

data class UserResponse(
    val message: String? = null,
    val user: UserData
)

data class MessageResponse(
    val message: String
)

data class ApiDataResponse<T>(
    val data: T,
    val message: String? = null
)

data class PaginationMeta(
    @SerializedName("current_page")
    val currentPage: Int,
    @SerializedName("last_page")
    val lastPage: Int,
    @SerializedName("per_page")
    val perPage: Int,
    val total: Int
)

data class PaginatedResponse<T>(
    val message: String? = null,
    val data: List<T> = emptyList(),
    val meta: PaginationMeta? = null
)

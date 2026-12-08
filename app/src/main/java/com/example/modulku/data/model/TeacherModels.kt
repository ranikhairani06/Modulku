package com.example.modulku.data.model

import com.google.gson.annotations.SerializedName

data class StoreCategoryRequest(
    val name: String,
    val description: String? = null
)

data class StoreSubjectRequest(
    val name: String
)

data class StoreQuizRequest(
    @SerializedName("subject_id")
    val subjectId: Int,
    val title: String,
    val description: String? = null,
    val duration: Int? = null,
    @SerializedName("passing_score")
    val passingScore: Int? = null
)

data class UpdateQuizRequest(
    @SerializedName("subject_id")
    val subjectId: Int? = null,
    val title: String? = null,
    val description: String? = null,
    val duration: Int? = null,
    @SerializedName("passing_score")
    val passingScore: Int? = null
)

data class StoreQuestionOptionInput(
    @SerializedName("option_text")
    val optionText: String,
    @SerializedName("is_correct")
    val isCorrect: Boolean
)

data class StoreQuizQuestionRequest(
    @SerializedName("question_text")
    val questionText: String,
    @SerializedName("question_type")
    val questionType: String,
    val points: Int? = 1,
    val order: Int? = null,
    val options: List<StoreQuestionOptionInput>
)

data class UpdateQuizQuestionRequest(
    @SerializedName("question_text")
    val questionText: String? = null,
    @SerializedName("question_type")
    val questionType: String? = null,
    val points: Int? = null,
    val order: Int? = null,
    val options: List<StoreQuestionOptionInput>? = null
)

data class AdminUserItem(
    val id: Int,
    val name: String,
    val email: String,
    val role: String,
    val avatar: String? = null,
    @SerializedName("avatar_full_url")
    val avatarFullUrl: String? = null,
    @SerializedName("quiz_attempts_count")
    val quizAttemptsCount: Int? = null,
    @SerializedName("completed_materials_count")
    val completedMaterialsCount: Int? = null,
    @SerializedName("bookmarks_count")
    val bookmarksCount: Int? = null,
    @SerializedName("created_at")
    val createdAt: String? = null
)

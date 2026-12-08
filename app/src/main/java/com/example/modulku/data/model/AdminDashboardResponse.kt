package com.example.modulku.data.model

import com.google.gson.annotations.SerializedName

data class AdminDashboardResponse(
    val message: String? = null,
    val data: AdminDashboardData
)

data class AdminDashboardData(
    @SerializedName("total_students")
    val totalStudents: Int = 0,
    @SerializedName("total_categories")
    val totalCategories: Int = 0,
    @SerializedName("total_subjects")
    val totalSubjects: Int = 0,
    @SerializedName("total_materials")
    val totalMaterials: Int = 0,
    @SerializedName("total_quizzes")
    val totalQuizzes: Int = 0,
    @SerializedName("total_attempts")
    val totalAttempts: Int = 0,
    @SerializedName("completed_attempts")
    val completedAttempts: Int = 0,
    @SerializedName("average_score")
    val averageScore: Double = 0.0,
    @SerializedName("recent_attempts")
    val recentAttempts: List<QuizAttempt> = emptyList()
)

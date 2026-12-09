package com.example.modulku.data.model

import com.google.gson.annotations.SerializedName

data class SiswaDashboardResponse(
    val message: String? = null,
    val data: SiswaDashboardData
)

data class SiswaDashboardData(
    @SerializedName("total_materials")
    val totalMaterials: Int = 0,
    @SerializedName("completed_materials")
    val completedMaterials: Int = 0,
    @SerializedName("learning_progress_percentage")
    val learningProgressPercentage: Double = 0.0,
    @SerializedName("bookmarks_count")
    val bookmarksCount: Int = 0,
    @SerializedName("total_quizzes")
    val totalQuizzes: Int = 0,
    @SerializedName("completed_attempts_count")
    val completedAttemptsCount: Int = 0,
    @SerializedName("passed_attempts_count")
    val passedAttemptsCount: Int = 0,
    @SerializedName("average_score")
    val averageScore: Double = 0.0,
    @SerializedName("recent_attempts")
    val recentAttempts: List<QuizAttempt> = emptyList()
)

data class ProgressSummaryResponse(
    val message: String? = null,
    val data: ProgressSummaryData
)

data class ProgressSummaryData(
    @SerializedName("total_materials")
    val totalMaterials: Int = 0,
    @SerializedName("completed_materials")
    val completedMaterials: Int = 0,
    val percentage: Double = 0.0,
    @SerializedName("completed_material_ids")
    val completedMaterialIds: List<Int> = emptyList(),
    val subjects: List<SubjectProgress> = emptyList()
)

data class SubjectProgress(
    @SerializedName("subject_id")
    val subjectId: Int,
    @SerializedName("subject_name")
    val subjectName: String,
    @SerializedName("total_materials")
    val totalMaterials: Int = 0,
    @SerializedName("completed_materials")
    val completedMaterials: Int = 0,
    val percentage: Double = 0.0
)

data class StartAttemptResponse(
    val message: String? = null,
    val data: StartAttemptData
)

data class StartAttemptData(
    val attempt: QuizAttempt,
    @SerializedName("expires_at")
    val expiresAt: String? = null,
    @SerializedName("remaining_seconds")
    val remainingSeconds: Int? = null,
    @SerializedName("saved_answers")
    val savedAnswers: List<SavedAnswerItem> = emptyList(),
    val quiz: QuizPlayData
)

data class SavedAnswerItem(
    @SerializedName("question_id")
    val questionId: Int,
    @SerializedName("selected_option_id")
    val selectedOptionId: Int? = null,
    @SerializedName("is_correct")
    val isCorrect: Boolean? = null,
    @SerializedName("correct_option_id")
    val correctOptionId: Int? = null
)

data class QuizPlayData(
    val id: Int,
    val title: String,
    val duration: Int? = null,
    @SerializedName("passing_score")
    val passingScore: Int = 70,
    val questions: List<Question> = emptyList()
)

data class SaveAnswerRequest(
    @SerializedName("question_id")
    val questionId: Int,
    @SerializedName("selected_option_id")
    val selectedOptionId: Int? = null
)

data class SaveAnswerResponse(
    val message: String? = null,
    val data: SavedAnswerItem
)

data class SubmitAttemptRequest(
    val answers: List<SaveAnswerRequest> = emptyList()
)

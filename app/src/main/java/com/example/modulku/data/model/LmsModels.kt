package com.example.modulku.data.model

import com.google.gson.annotations.SerializedName

data class UserBrief(
    val id: Int,
    val name: String,
    val email: String? = null
)

data class Category(
    val id: Int,
    val name: String,
    val description: String? = null,
    @SerializedName("materials_count")
    val materialsCount: Int? = null,
    @SerializedName("created_at")
    val createdAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

data class Subject(
    val id: Int,
    val name: String,
    @SerializedName("materials_count")
    val materialsCount: Int? = null,
    @SerializedName("quizzes_count")
    val quizzesCount: Int? = null,
    @SerializedName("created_at")
    val createdAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

data class Material(
    val id: Int,
    @SerializedName("category_id")
    val categoryId: Int,
    @SerializedName("subject_id")
    val subjectId: Int,
    @SerializedName("created_by")
    val createdBy: Int,
    val title: String,
    val description: String? = null,
    val content: String? = null,
    @SerializedName("pdf_url")
    val pdfUrl: String? = null,
    @SerializedName("video_url")
    val videoUrl: String? = null,
    @SerializedName("pdf_full_url")
    val pdfFullUrl: String? = null,
    @SerializedName("video_full_url")
    val videoFullUrl: String? = null,
    @SerializedName("is_completed")
    val isCompleted: Boolean? = null,
    @SerializedName("is_bookmarked")
    val isBookmarked: Boolean? = null,
    val category: Category? = null,
    val subject: Subject? = null,
    val creator: UserBrief? = null,
    @SerializedName("created_at")
    val createdAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

data class MaterialProgress(
    val id: Int,
    @SerializedName("user_id")
    val userId: Int,
    @SerializedName("material_id")
    val materialId: Int,
    @SerializedName("is_completed")
    val isCompleted: Boolean = false,
    @SerializedName("completed_at")
    val completedAt: String? = null
)

data class MaterialBookmark(
    val id: Int,
    @SerializedName("user_id")
    val userId: Int,
    @SerializedName("material_id")
    val materialId: Int,
    @SerializedName("created_at")
    val createdAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

data class Quiz(
    val id: Int,
    @SerializedName("subject_id")
    val subjectId: Int,
    @SerializedName("created_by")
    val createdBy: Int,
    val title: String,
    val description: String? = null,
    val duration: Int? = null,
    @SerializedName("passing_score")
    val passingScore: Int = 70,
    @SerializedName("questions_count")
    val questionsCount: Int? = null,
    val subject: Subject? = null,
    val creator: UserBrief? = null,
    val questions: List<Question>? = null,
    @SerializedName("active_attempt")
    val activeAttempt: QuizAttempt? = null,
    @SerializedName("latest_attempt")
    val latestAttempt: QuizAttempt? = null,
    @SerializedName("created_at")
    val createdAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

data class Question(
    val id: Int,
    @SerializedName("quiz_id")
    val quizId: Int,
    @SerializedName("question_text")
    val questionText: String,
    @SerializedName("question_type")
    val questionType: String,
    val points: Int = 1,
    val order: Int = 1,
    val options: List<QuestionOption>? = null
)

data class QuestionOption(
    val id: Int,
    @SerializedName("question_id")
    val questionId: Int,
    @SerializedName("option_text")
    val optionText: String,
    @SerializedName("is_correct")
    val isCorrect: Boolean? = null,
    val order: Int = 1
)

data class QuizSummary(
    val id: Int,
    val title: String,
    @SerializedName("passing_score")
    val passingScore: Int = 70,
    val duration: Int? = null
)

data class QuestionBrief(
    val id: Int,
    @SerializedName("question_text")
    val questionText: String,
    val points: Int = 1
)

data class OptionBrief(
    val id: Int,
    @SerializedName("option_text")
    val optionText: String
)

data class QuizAttempt(
    val id: Int,
    @SerializedName("user_id")
    val userId: Int,
    @SerializedName("quiz_id")
    val quizId: Int,
    val score: String? = null,
    @SerializedName("correct_answers")
    val correctAnswers: Int = 0,
    @SerializedName("total_questions")
    val totalQuestions: Int = 0,
    @SerializedName("started_at")
    val startedAt: String? = null,
    @SerializedName("completed_at")
    val completedAt: String? = null,
    val status: String = "in_progress",
    @SerializedName("is_passed")
    val isPassed: Boolean? = null,
    val quiz: QuizSummary? = null,
    val user: UserBrief? = null,
    val answers: List<AttemptAnswer>? = null
) {
    val scoreValue: Double
        get() = score?.toDoubleOrNull() ?: 0.0
}

data class AttemptAnswer(
    val id: Int,
    @SerializedName("attempt_id")
    val attemptId: Int,
    @SerializedName("question_id")
    val questionId: Int,
    @SerializedName("selected_option_id")
    val selectedOptionId: Int? = null,
    @SerializedName("answer_text")
    val answerText: String? = null,
    @SerializedName("is_correct")
    val isCorrect: Boolean? = null,
    @SerializedName("points_earned")
    val pointsEarned: String? = null,
    val question: QuestionBrief? = null,
    @SerializedName("selected_option")
    val selectedOption: OptionBrief? = null
)

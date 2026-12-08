package com.example.modulku.data.remote

import com.example.modulku.data.model.AdminDashboardResponse
import com.example.modulku.data.model.AdminUserItem
import com.example.modulku.data.model.ApiDataResponse
import com.example.modulku.data.model.Category
import com.example.modulku.data.model.ForgotPasswordRequest
import com.example.modulku.data.model.LoginRequest
import com.example.modulku.data.model.LoginResponse
import com.example.modulku.data.model.Material
import com.example.modulku.data.model.MaterialBookmark
import com.example.modulku.data.model.MaterialProgress
import com.example.modulku.data.model.MeResponse
import com.example.modulku.data.model.MessageResponse
import com.example.modulku.data.model.PaginatedResponse
import com.example.modulku.data.model.ProgressSummaryResponse
import com.example.modulku.data.model.Question
import com.example.modulku.data.model.Quiz
import com.example.modulku.data.model.QuizAttempt
import com.example.modulku.data.model.RegisterRequest
import com.example.modulku.data.model.ResetPasswordRequest
import com.example.modulku.data.model.SaveAnswerRequest
import com.example.modulku.data.model.SaveAnswerResponse
import com.example.modulku.data.model.SiswaDashboardResponse
import com.example.modulku.data.model.StartAttemptResponse
import com.example.modulku.data.model.StoreCategoryRequest
import com.example.modulku.data.model.StoreQuizQuestionRequest
import com.example.modulku.data.model.StoreQuizRequest
import com.example.modulku.data.model.StoreSubjectRequest
import com.example.modulku.data.model.Subject
import com.example.modulku.data.model.SubmitAttemptRequest
import com.example.modulku.data.model.UpdatePasswordRequest
import com.example.modulku.data.model.UpdateProfileRequest
import com.example.modulku.data.model.UpdateQuizQuestionRequest
import com.example.modulku.data.model.UpdateQuizRequest
import com.example.modulku.data.model.UserResponse
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // ===== Public Authentication =====
    @POST("register")
    suspend fun register(
        @Body request: RegisterRequest
    ): Response<LoginResponse>

    @POST("login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<LoginResponse>

    @POST("forgot-password")
    suspend fun forgotPassword(
        @Body request: ForgotPasswordRequest
    ): Response<MessageResponse>

    @POST("reset-password")
    suspend fun resetPassword(
        @Body request: ResetPasswordRequest
    ): Response<MessageResponse>

    // ===== Authenticated User & Profile =====
    @GET("user")
    suspend fun getUser(): Response<MeResponse>

    @PUT("user/profile")
    suspend fun updateProfile(
        @Body request: UpdateProfileRequest
    ): Response<UserResponse>

    @Multipart
    @POST("user/profile")
    suspend fun updateProfileMultipart(
        @Part("name") name: RequestBody? = null,
        @Part("email") email: RequestBody? = null,
        @Part("remove_avatar") removeAvatar: RequestBody? = null,
        @Part avatar: MultipartBody.Part? = null
    ): Response<UserResponse>

    @PUT("user/password")
    suspend fun updatePassword(
        @Body request: UpdatePasswordRequest
    ): Response<MessageResponse>

    @POST("logout")
    suspend fun logout(): Response<MessageResponse>

    // ===== Dashboard =====
    @GET("dashboard")
    suspend fun getAdminDashboard(): Response<AdminDashboardResponse>

    @GET("dashboard")
    suspend fun getSiswaDashboard(): Response<SiswaDashboardResponse>

    // ===== Categories =====
    @GET("categories")
    suspend fun getCategories(
        @Query("all") all: Int? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int? = null,
        @Query("per_page") perPage: Int? = null
    ): Response<PaginatedResponse<Category>>

    @GET("categories/{category}")
    suspend fun getCategoryDetail(
        @Path("category") categoryId: Int
    ): Response<ApiDataResponse<Category>>

    @POST("categories")
    suspend fun createCategory(
        @Body request: StoreCategoryRequest
    ): Response<ApiDataResponse<Category>>

    @PUT("categories/{category}")
    suspend fun updateCategory(
        @Path("category") categoryId: Int,
        @Body request: StoreCategoryRequest
    ): Response<ApiDataResponse<Category>>

    @DELETE("categories/{category}")
    suspend fun deleteCategory(
        @Path("category") categoryId: Int
    ): Response<MessageResponse>

    // ===== Subjects =====
    @GET("subjects")
    suspend fun getSubjects(
        @Query("all") all: Int? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int? = null,
        @Query("per_page") perPage: Int? = null
    ): Response<PaginatedResponse<Subject>>

    @GET("subjects/{subject}")
    suspend fun getSubjectDetail(
        @Path("subject") subjectId: Int
    ): Response<ApiDataResponse<Subject>>

    @POST("subjects")
    suspend fun createSubject(
        @Body request: StoreSubjectRequest
    ): Response<ApiDataResponse<Subject>>

    @PUT("subjects/{subject}")
    suspend fun updateSubject(
        @Path("subject") subjectId: Int,
        @Body request: StoreSubjectRequest
    ): Response<ApiDataResponse<Subject>>

    @DELETE("subjects/{subject}")
    suspend fun deleteSubject(
        @Path("subject") subjectId: Int
    ): Response<MessageResponse>

    // ===== Materials =====
    @GET("materials")
    suspend fun getMaterials(
        @Query("category_id") categoryId: Int? = null,
        @Query("subject_id") subjectId: Int? = null,
        @Query("search") search: String? = null,
        @Query("bookmarked") bookmarked: Int? = null,
        @Query("completed") completed: Int? = null,
        @Query("page") page: Int? = null,
        @Query("per_page") perPage: Int? = null
    ): Response<PaginatedResponse<Material>>

    @GET("materials/{material}")
    suspend fun getMaterialDetail(
        @Path("material") materialId: Int
    ): Response<ApiDataResponse<Material>>

    @Multipart
    @POST("materials")
    suspend fun createMaterial(
        @Part("category_id") categoryId: RequestBody,
        @Part("subject_id") subjectId: RequestBody,
        @Part("title") title: RequestBody,
        @Part("description") description: RequestBody? = null,
        @Part("content") content: RequestBody? = null,
        @Part pdfFile: MultipartBody.Part? = null,
        @Part videoFile: MultipartBody.Part? = null
    ): Response<ApiDataResponse<Material>>

    @Multipart
    @POST("materials/{material}")
    suspend fun updateMaterial(
        @Path("material") materialId: Int,
        @Part("_method") method: RequestBody,
        @Part("category_id") categoryId: RequestBody? = null,
        @Part("subject_id") subjectId: RequestBody? = null,
        @Part("title") title: RequestBody? = null,
        @Part("description") description: RequestBody? = null,
        @Part("content") content: RequestBody? = null,
        @Part("remove_pdf") removePdf: RequestBody? = null,
        @Part("remove_video") removeVideo: RequestBody? = null,
        @Part pdfFile: MultipartBody.Part? = null,
        @Part videoFile: MultipartBody.Part? = null
    ): Response<ApiDataResponse<Material>>

    @DELETE("materials/{material}")
    suspend fun deleteMaterial(
        @Path("material") materialId: Int
    ): Response<MessageResponse>

    // ===== Learning Progress & Bookmarks =====
    @GET("progress")
    suspend fun getProgress(): Response<ProgressSummaryResponse>

    @POST("materials/{material}/complete")
    suspend fun completeMaterial(
        @Path("material") materialId: Int
    ): Response<ApiDataResponse<MaterialProgress>>

    @DELETE("materials/{material}/complete")
    suspend fun incompleteMaterial(
        @Path("material") materialId: Int
    ): Response<MessageResponse>

    @GET("bookmarks")
    suspend fun getBookmarks(
        @Query("page") page: Int? = null,
        @Query("per_page") perPage: Int? = null
    ): Response<PaginatedResponse<Material>>

    @POST("materials/{material}/bookmark")
    suspend fun bookmarkMaterial(
        @Path("material") materialId: Int
    ): Response<ApiDataResponse<MaterialBookmark>>

    @DELETE("materials/{material}/bookmark")
    suspend fun unbookmarkMaterial(
        @Path("material") materialId: Int
    ): Response<MessageResponse>

    // ===== Quizzes & Questions =====
    @GET("quizzes")
    suspend fun getQuizzes(
        @Query("subject_id") subjectId: Int? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int? = null,
        @Query("per_page") perPage: Int? = null
    ): Response<PaginatedResponse<Quiz>>

    @GET("quizzes/{quiz}")
    suspend fun getQuizDetail(
        @Path("quiz") quizId: Int
    ): Response<ApiDataResponse<Quiz>>

    @POST("quizzes")
    suspend fun createQuiz(
        @Body request: StoreQuizRequest
    ): Response<ApiDataResponse<Quiz>>

    @PUT("quizzes/{quiz}")
    suspend fun updateQuiz(
        @Path("quiz") quizId: Int,
        @Body request: UpdateQuizRequest
    ): Response<ApiDataResponse<Quiz>>

    @DELETE("quizzes/{quiz}")
    suspend fun deleteQuiz(
        @Path("quiz") quizId: Int
    ): Response<MessageResponse>

    @POST("quizzes/{quiz}/questions")
    suspend fun createQuestion(
        @Path("quiz") quizId: Int,
        @Body request: StoreQuizQuestionRequest
    ): Response<ApiDataResponse<Question>>

    @PUT("questions/{question}")
    suspend fun updateQuestion(
        @Path("question") questionId: Int,
        @Body request: UpdateQuizQuestionRequest
    ): Response<ApiDataResponse<Question>>

    @DELETE("questions/{question}")
    suspend fun deleteQuestion(
        @Path("question") questionId: Int
    ): Response<MessageResponse>

    // ===== Quiz Attempts =====
    @GET("attempts")
    suspend fun getAttempts(
        @Query("user_id") userId: Int? = null,
        @Query("quiz_id") quizId: Int? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int? = null,
        @Query("per_page") perPage: Int? = null
    ): Response<PaginatedResponse<QuizAttempt>>

    @GET("attempts/{attempt}")
    suspend fun getAttemptDetail(
        @Path("attempt") attemptId: Int
    ): Response<ApiDataResponse<QuizAttempt>>

    @POST("quizzes/{quiz}/attempts")
    suspend fun startQuizAttempt(
        @Path("quiz") quizId: Int
    ): Response<StartAttemptResponse>

    @POST("attempts/{attempt}/answers")
    suspend fun saveAttemptAnswer(
        @Path("attempt") attemptId: Int,
        @Body request: SaveAnswerRequest
    ): Response<SaveAnswerResponse>

    @POST("attempts/{attempt}/submit")
    suspend fun submitQuizAttempt(
        @Path("attempt") attemptId: Int,
        @Body request: SubmitAttemptRequest = SubmitAttemptRequest()
    ): Response<ApiDataResponse<QuizAttempt>>

    // ===== Admin User Management =====
    @GET("users")
    suspend fun getUsers(
        @Query("role") role: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int? = null,
        @Query("per_page") perPage: Int? = null
    ): Response<PaginatedResponse<AdminUserItem>>

    @GET("users/{user}")
    suspend fun getUserDetail(
        @Path("user") userId: Int
    ): Response<ApiDataResponse<AdminUserItem>>

    @DELETE("users/{user}")
    suspend fun deleteUser(
        @Path("user") userId: Int
    ): Response<MessageResponse>
}

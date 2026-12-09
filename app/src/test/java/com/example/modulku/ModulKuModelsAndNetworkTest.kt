package com.example.modulku

import com.example.modulku.data.local.OfflineMediaCache
import com.example.modulku.data.local.SessionManager
import com.example.modulku.data.model.AdminDashboardResponse
import com.example.modulku.data.model.Category
import com.example.modulku.data.model.ForgotPasswordRequest
import com.example.modulku.data.model.LoginRequest
import com.example.modulku.data.model.LoginResponse
import com.example.modulku.data.model.Material
import com.example.modulku.data.model.MeResponse
import com.example.modulku.data.model.PaginatedResponse
import com.example.modulku.data.model.ProgressSummaryResponse
import com.example.modulku.data.model.Question
import com.example.modulku.data.model.QuestionOption
import com.example.modulku.data.model.Quiz
import com.example.modulku.data.model.QuizAttempt
import com.example.modulku.data.model.RegisterRequest
import com.example.modulku.data.model.ResetPasswordRequest
import com.example.modulku.data.model.SaveAnswerRequest
import com.example.modulku.data.model.SaveAnswerResponse
import com.example.modulku.data.model.SiswaDashboardResponse
import com.example.modulku.data.model.StartAttemptResponse
import com.example.modulku.data.model.StoreCategoryRequest
import com.example.modulku.data.model.StoreQuestionOptionInput
import com.example.modulku.data.model.StoreQuizQuestionRequest
import com.example.modulku.data.model.StoreQuizRequest
import com.example.modulku.data.model.StoreSubjectRequest
import com.example.modulku.data.model.Subject
import com.example.modulku.data.model.SubmitAttemptRequest
import com.example.modulku.data.model.UpdatePasswordRequest
import com.example.modulku.data.model.UpdateProfileRequest
import com.example.modulku.data.model.UpdateQuizQuestionRequest
import com.example.modulku.data.model.UpdateQuizRequest
import com.example.modulku.data.remote.ApiService
import com.example.modulku.data.remote.RetrofitClient
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT

class ModulKuModelsAndNetworkTest {

    private val gson = Gson()

    @Test
    fun resolveFileUrl_rewritesLocalhostAnd127ForEmulator() {
        assertNull(RetrofitClient.resolveFileUrl(null))
        assertNull(RetrofitClient.resolveFileUrl("   "))

        assertEquals(
            "${RetrofitClient.SERVER_ORIGIN}/storage/materials/pdfs/modul.pdf",
            RetrofitClient.resolveFileUrl("materials/pdfs/modul.pdf")
        )
        assertEquals(
            "${RetrofitClient.SERVER_ORIGIN}/storage/materials/pdfs/modul.pdf",
            RetrofitClient.resolveFileUrl("/materials/pdfs/modul.pdf")
        )
        assertEquals(
            "${RetrofitClient.SERVER_ORIGIN}/storage/avatars/foto.png",
            RetrofitClient.resolveFileUrl("/storage/avatars/foto.png")
        )
        assertEquals(
            "${RetrofitClient.SERVER_ORIGIN}/storage/materials/pdfs/modul.pdf",
            RetrofitClient.resolveFileUrl("http://127.0.0.1:8000/storage/materials/pdfs/modul.pdf")
        )
        assertEquals(
            "${RetrofitClient.SERVER_ORIGIN}/storage/materials/videos/clip.mp4",
            RetrofitClient.resolveFileUrl("http://localhost:8000/storage/materials/videos/clip.mp4")
        )
        assertEquals(
            "https://cdn.example.com/files/doc.pdf",
            RetrofitClient.resolveFileUrl("https://cdn.example.com/files/doc.pdf")
        )
    }

    @Test
    fun loginAndAuthModels_serializeAndDeserializeCorrectly() {
        val reqJson = gson.toJson(LoginRequest(email = "siswa@modulku.test", password = "secret123"))
        assertTrue(reqJson.contains("\"email\":\"siswa@modulku.test\""))
        assertTrue(reqJson.contains("\"password\":\"secret123\""))
        assertFalse(reqJson.contains("username"))

        val regJson = gson.toJson(
            RegisterRequest(
                name = "Budi",
                email = "budi@modulku.test",
                password = "password123",
                passwordConfirmation = "password123"
            )
        )
        assertTrue(regJson.contains("\"password_confirmation\":\"password123\""))

        val forgotJson = gson.toJson(ForgotPasswordRequest(email = "budi@modulku.test"))
        assertTrue(forgotJson.contains("\"email\":\"budi@modulku.test\""))

        val resetJson = gson.toJson(
            ResetPasswordRequest(
                token = "tok123",
                email = "budi@modulku.test",
                password = "newpassword123",
                passwordConfirmation = "newpassword123"
            )
        )
        assertTrue(resetJson.contains("\"token\":\"tok123\""))
        assertTrue(resetJson.contains("\"password_confirmation\":\"newpassword123\""))

        val updProfileJson = gson.toJson(UpdateProfileRequest(name = "Budi Baru", removeAvatar = true))
        assertTrue(updProfileJson.contains("\"remove_avatar\":true"))

        val updPassJson = gson.toJson(
            UpdatePasswordRequest("oldpass123", "newpass123", "newpass123")
        )
        assertTrue(updPassJson.contains("\"current_password\":\"oldpass123\""))

        val loginJson = """
            {
              "message": "Login berhasil.",
              "user": {
                "id": 2,
                "name": "Budi Santoso",
                "email": "budi@modulku.test",
                "role": "siswa",
                "avatar": "avatars/budi.png",
                "avatar_full_url": "http://127.0.0.1:8000/storage/avatars/budi.png"
              },
              "token": "1|abcToken",
              "token_type": "Bearer"
            }
        """.trimIndent()
        val loginResponse = gson.fromJson(loginJson, LoginResponse::class.java)
        assertEquals("1|abcToken", loginResponse.token)
        assertEquals("Bearer", loginResponse.tokenType)
        assertEquals("siswa", loginResponse.user.role)
        assertTrue(loginResponse.user.isSiswa)
        assertFalse(loginResponse.user.isAdmin)
        assertEquals(
            "${RetrofitClient.SERVER_ORIGIN}/storage/avatars/budi.png",
            RetrofitClient.resolveFileUrl(loginResponse.user.avatarFullUrl)
        )

        val meJson = """{"user":{"id":1,"name":"Admin","email":"admin@modulku.test","role":"admin","avatar":null,"avatar_full_url":null}}"""
        val meResponse = gson.fromJson(meJson, MeResponse::class.java)
        assertTrue(meResponse.user.isAdmin)
        assertEquals("admin@modulku.test", meResponse.user.email)
    }

    @Test
    fun modulKuDomainModels_deserializeBackendPayloads() {
        val catJson = """
            {
              "message": "Daftar kategori berhasil diambil.",
              "data": [{"id": 1, "name": "Kelas 8", "description": "SMP Kelas 8", "materials_count": 4}]
            }
        """.trimIndent()
        val catType = object : TypeToken<PaginatedResponse<Category>>() {}.type
        val catRes: PaginatedResponse<Category> = gson.fromJson(catJson, catType)
        assertEquals("Kelas 8", catRes.data.first().name)
        assertEquals(4, catRes.data.first().materialsCount)

        val subjJson = """
            {
              "message": "Daftar mata pelajaran berhasil diambil.",
              "data": [{"id": 2, "name": "Matematika", "materials_count": 3, "quizzes_count": 2}]
            }
        """.trimIndent()
        val subjType = object : TypeToken<PaginatedResponse<Subject>>() {}.type
        val subjRes: PaginatedResponse<Subject> = gson.fromJson(subjJson, subjType)
        assertEquals("Matematika", subjRes.data.first().name)
        assertEquals(2, subjRes.data.first().quizzesCount)

        val materialListJson = """
            {
              "message": "Daftar materi berhasil diambil.",
              "data": [
                {
                  "id": 10,
                  "category_id": 2,
                  "subject_id": 1,
                  "created_by": 1,
                  "title": "Aljabar Linear",
                  "description": "Pengenalan",
                  "content": "Isi materi",
                  "pdf_url": "materials/pdfs/aljabar.pdf",
                  "video_url": null,
                  "pdf_full_url": "http://127.0.0.1:8000/storage/materials/pdfs/aljabar.pdf",
                  "video_full_url": null,
                  "is_completed": true,
                  "is_bookmarked": false,
                  "category": {"id": 2, "name": "Kelas 8"},
                  "subject": {"id": 1, "name": "Matematika"},
                  "creator": {"id": 1, "name": "Admin"}
                }
              ],
              "meta": {"current_page": 1, "last_page": 1, "per_page": 15, "total": 1}
            }
        """.trimIndent()
        val listType = object : TypeToken<PaginatedResponse<Material>>() {}.type
        val parsedMaterials: PaginatedResponse<Material> = gson.fromJson(materialListJson, listType)
        assertEquals(1, parsedMaterials.data.size)
        assertEquals("Aljabar Linear", parsedMaterials.data[0].title)
        assertEquals(true, parsedMaterials.data[0].isCompleted)
        assertEquals(false, parsedMaterials.data[0].isBookmarked)
        assertNotNull(parsedMaterials.meta)
        assertEquals(1, parsedMaterials.meta?.total)

        val progressJson = """
            {
              "message": "Progres belajar berhasil diambil.",
              "data": {
                "total_materials": 10,
                "completed_materials": 4,
                "percentage": 40.0,
                "completed_material_ids": [1, 2, 3, 4],
                "subjects": [
                  {"subject_id": 1, "subject_name": "Matematika", "total_materials": 5, "completed_materials": 2, "percentage": 40.0}
                ]
              }
            }
        """.trimIndent()
        val progress = gson.fromJson(progressJson, ProgressSummaryResponse::class.java)
        assertEquals(4, progress.data.completedMaterialIds.size)
        assertEquals("Matematika", progress.data.subjects.first().subjectName)

        val adminDashJson = """
            {
              "message": "Ringkasan dashboard admin berhasil diambil.",
              "data": {
                "total_students": 40,
                "total_categories": 5,
                "total_subjects": 6,
                "total_materials": 25,
                "total_quizzes": 8,
                "total_attempts": 100,
                "completed_attempts": 92,
                "average_score": 81.25,
                "recent_attempts": []
              }
            }
        """.trimIndent()
        val adminDash = gson.fromJson(adminDashJson, AdminDashboardResponse::class.java)
        assertEquals(40, adminDash.data.totalStudents)
        assertEquals(81.25, adminDash.data.averageScore, 0.001)

        val siswaDashJson = """
            {
              "message": "Ringkasan dashboard siswa berhasil diambil.",
              "data": {
                "total_materials": 20,
                "completed_materials": 5,
                "learning_progress_percentage": 25.0,
                "bookmarks_count": 3,
                "total_quizzes": 4,
                "completed_attempts_count": 2,
                "passed_attempts_count": 1,
                "average_score": 75.5,
                "recent_attempts": [
                  {
                    "id": 7,
                    "user_id": 2,
                    "quiz_id": 3,
                    "score": "85.00",
                    "correct_answers": 17,
                    "total_questions": 20,
                    "status": "completed",
                    "is_passed": true
                  }
                ]
              }
            }
        """.trimIndent()
        val siswaDash = gson.fromJson(siswaDashJson, SiswaDashboardResponse::class.java)
        assertEquals(25.0, siswaDash.data.learningProgressPercentage, 0.001)
        val attempt: QuizAttempt = siswaDash.data.recentAttempts.first()
        assertEquals(85.0, attempt.scoreValue, 0.001)
        assertEquals(true, attempt.isPassed)

        val quizListJson = """
            {
              "message": "Daftar kuis berhasil diambil.",
              "data": [{"id": 3, "subject_id": 1, "created_by": 1, "title": "Kuis Aljabar", "duration": 30, "passing_score": 70, "questions_count": 10}]
            }
        """.trimIndent()
        val quizType = object : TypeToken<PaginatedResponse<Quiz>>() {}.type
        val quizRes: PaginatedResponse<Quiz> = gson.fromJson(quizListJson, quizType)
        assertEquals(10, quizRes.data.first().questionsCount)

        val startAttemptJson = """
            {
              "message": "Kuis berhasil dimulai.",
              "data": {
                "attempt": {"id": 15, "user_id": 2, "quiz_id": 3, "score": 0, "correct_answers": 0, "total_questions": 1, "status": "in_progress", "is_passed": null},
                "expires_at": "2026-12-02T13:30:00+00:00",
                "remaining_seconds": 1800,
                "saved_answers": [{"question_id": 100, "selected_option_id": 501}],
                "quiz": {
                  "id": 3,
                  "title": "Kuis Aljabar",
                  "duration": 30,
                  "passing_score": 70,
                  "questions": [
                    {
                      "id": 100,
                      "quiz_id": 3,
                      "question_text": "2 + 2 = ?",
                      "question_type": "multiple_choice",
                      "points": 10,
                      "order": 1,
                      "options": [{"id": 501, "question_id": 100, "option_text": "4", "order": 1}]
                    }
                  ]
                }
              }
            }
        """.trimIndent()
        val startAttempt = gson.fromJson(startAttemptJson, StartAttemptResponse::class.java)
        assertEquals(1800, startAttempt.data.remainingSeconds)
        assertEquals(0.0, startAttempt.data.attempt.scoreValue, 0.001)
        assertEquals("2 + 2 = ?", startAttempt.data.quiz.questions.first().questionText)
    }

    @Test
    fun adminAndAttemptRequests_serializeExpectedBackendFields() {
        val catReq = gson.toJson(StoreCategoryRequest(name = "Olimpiade", description = "Khusus lomba"))
        assertTrue(catReq.contains("\"name\":\"Olimpiade\""))

        val subjReq = gson.toJson(StoreSubjectRequest(name = "Fisika"))
        assertEquals("{\"name\":\"Fisika\"}", subjReq)

        val quizReq = gson.toJson(StoreQuizRequest(subjectId = 1, title = "Kuis 1", duration = 20, passingScore = 75))
        assertTrue(quizReq.contains("\"subject_id\":1"))
        assertTrue(quizReq.contains("\"passing_score\":75"))

        val updQuizReq = gson.toJson(UpdateQuizRequest(title = "Kuis Revisi"))
        assertTrue(updQuizReq.contains("\"title\":\"Kuis Revisi\""))

        val questionReqJson = gson.toJson(
            StoreQuizQuestionRequest(
                questionText = "Ibu kota Indonesia?",
                questionType = "multiple_choice",
                points = 10,
                options = listOf(
                    StoreQuestionOptionInput(optionText = "Jakarta", isCorrect = true),
                    StoreQuestionOptionInput(optionText = "Bandung", isCorrect = false)
                )
            )
        )
        assertTrue(questionReqJson.contains("\"question_text\""))
        assertTrue(questionReqJson.contains("\"question_type\":\"multiple_choice\""))
        assertTrue(questionReqJson.contains("\"option_text\":\"Jakarta\""))

        val updQuestionJson = gson.toJson(UpdateQuizQuestionRequest(questionText = "Revisi soal", points = 5))
        assertTrue(updQuestionJson.contains("\"points\":5"))

        val saveAnswerJson = gson.toJson(SaveAnswerRequest(questionId = 100, selectedOptionId = 501))
        assertTrue(saveAnswerJson.contains("\"question_id\":100"))
        assertTrue(saveAnswerJson.contains("\"selected_option_id\":501"))

        val submitJson = gson.toJson(SubmitAttemptRequest(listOf(SaveAnswerRequest(100, 501))))
        assertTrue(submitJson.contains("\"answers\":["))
    }

    @Test
    fun apiService_containsOnlyModulKuEndpointsAndNoLegacyPaths() {
        val paths = mutableListOf<String>()
        val methods = ApiService::class.java.declaredMethods

        methods.forEach { method ->
            method.getAnnotation(GET::class.java)?.value?.let { paths.add("GET:$it") }
            method.getAnnotation(POST::class.java)?.value?.let { paths.add("POST:$it") }
            method.getAnnotation(PUT::class.java)?.value?.let { paths.add("PUT:$it") }
            method.getAnnotation(DELETE::class.java)?.value?.let { paths.add("DELETE:$it") }
        }

        assertTrue(paths.contains("POST:login"))
        assertTrue(paths.contains("POST:register"))
        assertTrue(paths.contains("GET:user"))
        assertTrue(paths.contains("POST:logout"))
        assertTrue(paths.contains("GET:dashboard"))
        assertTrue(paths.contains("GET:categories"))
        assertTrue(paths.contains("POST:categories"))
        assertTrue(paths.contains("GET:subjects"))
        assertTrue(paths.contains("POST:subjects"))
        assertTrue(paths.contains("GET:materials"))
        assertTrue(paths.contains("POST:materials"))
        assertTrue(paths.contains("POST:materials/{material}/complete"))
        assertTrue(paths.contains("DELETE:materials/{material}/complete"))
        assertTrue(paths.contains("GET:bookmarks"))
        assertTrue(paths.contains("POST:materials/{material}/bookmark"))
        assertTrue(paths.contains("DELETE:materials/{material}/bookmark"))
        assertTrue(paths.contains("GET:quizzes"))
        assertTrue(paths.contains("POST:quizzes/{quiz}/questions"))
        assertTrue(paths.contains("POST:quizzes/{quiz}/attempts"))
        assertTrue(paths.contains("POST:attempts/{attempt}/answers"))
        assertTrue(paths.contains("POST:attempts/{attempt}/submit"))
        assertTrue(paths.contains("GET:attempts"))

        // Pastikan tidak ada endpoint LMS-SMP-PAD yang tersisa
        val legacyPrefixes = listOf("teacher/", "student/", "parent/", "auth/", "me")
        paths.forEach { entry ->
            val path = entry.substringAfter(':')
            assertFalse("Endpoint lama masih ada: $entry", legacyPrefixes.any { path == it || path.startsWith(it) })
        }

        // Pastikan createMaterial & updateMaterial menggunakan Multipart
        val createMatMethod = methods.first { it.name == "createMaterial" }
        val updateMatMethod = methods.first { it.name == "updateMaterial" }
        assertNotNull(createMatMethod.getAnnotation(Multipart::class.java))
        assertNotNull(updateMatMethod.getAnnotation(Multipart::class.java))
    }

    @Test
    fun homeActivity_findCategoryByName_resolvesActualApiIdsWithoutHardcoding() {
        val apiCategories = listOf(
            Category(id = 11, name = "Kelas 7"),
            Category(id = 22, name = "  kelas   8 "),
            Category(id = 33, name = "KELAS 9"),
            Category(id = 44, name = "Olimpiade"),
            Category(id = 55, name = "tka")
        )

        assertEquals(11, HomeActivity.findCategoryByName(apiCategories, "Kelas 7")?.id)
        assertEquals(22, HomeActivity.findCategoryByName(apiCategories, "Kelas 8")?.id)
        assertEquals(33, HomeActivity.findCategoryByName(apiCategories, "Kelas 9")?.id)
        assertEquals(44, HomeActivity.findCategoryByName(apiCategories, "Olimpiade")?.id)
        assertEquals(55, HomeActivity.findCategoryByName(apiCategories, "TKA")?.id)
        assertNull(HomeActivity.findCategoryByName(apiCategories, "Kelas 10"))
    }

    @Test
    fun detailMaterial_resolveMediaState_handlesAllFiveMediaConditionsAndInvalidUrls() {
        // 1. Materi tanpa PDF dan video (termasuk null, kosong, dan URL tidak valid)
        val noMedia = DetailMaterialActivity.resolveMediaState(
            pdfUrl = null,
            pdfFullUrl = "   ",
            videoUrl = "null",
            videoFullUrl = "javascript:alert(1)",
            imageUrl = null
        )
        assertFalse(noMedia.hasPdf)
        assertFalse(noMedia.hasVideo)
        assertFalse(noMedia.hasAnyMedia)
        assertFalse(noMedia.hasImage)

        // 2. Materi hanya memiliki PDF
        val pdfOnly = DetailMaterialActivity.resolveMediaState(
            pdfUrl = "materials/pdfs/aljabar.pdf",
            videoUrl = null,
            imageUrl = null
        )
        assertTrue(pdfOnly.hasPdf)
        assertEquals("${RetrofitClient.SERVER_ORIGIN}/storage/materials/pdfs/aljabar.pdf", pdfOnly.pdfUrl)
        assertFalse(pdfOnly.hasVideo)
        assertTrue(pdfOnly.hasAnyMedia)
        assertFalse(pdfOnly.hasImage)

        // 3. Materi hanya memiliki video
        val videoOnly = DetailMaterialActivity.resolveMediaState(
            pdfUrl = "",
            videoUrl = "http://127.0.0.1:8000/storage/materials/videos/clip.mp4",
            imageUrl = null
        )
        assertFalse(videoOnly.hasPdf)
        assertTrue(videoOnly.hasVideo)
        assertEquals("${RetrofitClient.SERVER_ORIGIN}/storage/materials/videos/clip.mp4", videoOnly.videoUrl)
        assertTrue(videoOnly.hasAnyMedia)
        assertFalse(videoOnly.hasImage)

        // 4. Materi memiliki PDF dan video
        val bothMedia = DetailMaterialActivity.resolveMediaState(
            pdfUrl = null,
            pdfFullUrl = "http://localhost:8000/storage/materials/pdfs/modul.pdf",
            videoUrl = "https://cdn.example.com/videos/materi.mp4",
            imageUrl = null
        )
        assertTrue(bothMedia.hasPdf)
        assertTrue(bothMedia.hasVideo)
        assertTrue(bothMedia.hasAnyMedia)
        assertEquals("${RetrofitClient.SERVER_ORIGIN}/storage/materials/pdfs/modul.pdf", bothMedia.pdfUrl)
        assertEquals("https://cdn.example.com/videos/materi.mp4", bothMedia.videoUrl)

        // 5. Materi tanpa gambar & validasi URL tidak valid lainnya
        assertFalse(bothMedia.hasImage)
        assertNull(DetailMaterialActivity.resolveValidMediaUrl("ftp://example.com/file.pdf"))
        assertNull(DetailMaterialActivity.resolveValidMediaUrl("http://"))
        assertNull(DetailMaterialActivity.resolveValidMediaUrl("/storage/"))
        assertNull(DetailMaterialActivity.resolveValidMediaUrl("http://bad host/a.pdf"))
        assertNull(DetailMaterialActivity.resolveValidMediaUrl("#"))
    }

    @Test
    fun sessionManager_sessionExpiresAfterExactlyOneWeek() {
        val oneWeekMs = 7L * 24L * 60L * 60L * 1000L
        assertEquals(oneWeekMs, SessionManager.SESSION_DURATION_MS)

        val loginTime = 1_700_000_000_000L
        val expiresAt = SessionManager.calculateSessionExpiry(loginTime)
        assertEquals(loginTime + oneWeekMs, expiresAt)

        // Masih aktif tepat setelah login dan 1 ms sebelum 1 minggu
        assertTrue(SessionManager.isSessionValid("1|token", expiresAt, loginTime))
        assertTrue(SessionManager.isSessionValid("1|token", expiresAt, expiresAt - 1L))

        // Expired tepat setelah 1 minggu berlalu
        assertFalse(SessionManager.isSessionValid("1|token", expiresAt, expiresAt))
        assertFalse(SessionManager.isSessionValid("1|token", expiresAt, expiresAt + 1000L))

        // Tidak valid jika token kosong atau expiresAt <= 0
        assertFalse(SessionManager.isSessionValid(null, expiresAt, loginTime))
        assertFalse(SessionManager.isSessionValid("   ", expiresAt, loginTime))
        assertFalse(SessionManager.isSessionValid("1|token", 0L, loginTime))
    }

    @Test
    fun offlineMediaCache_generatesDeterministicFilenamesAndDetectsYouTubeUrls() {
        val pdfUrl = "${RetrofitClient.SERVER_ORIGIN}/storage/materials/pdfs/abc123.pdf"
        val pdfName1 = OfflineMediaCache.cacheFileNameForPdf(pdfUrl)
        val pdfName2 = OfflineMediaCache.cacheFileNameForPdf("  $pdfUrl  ")
        assertEquals(pdfName1, pdfName2)
        assertTrue(pdfName1.endsWith(".pdf"))
        assertEquals(68, pdfName1.length) // 64 hex chars + ".pdf"

        val mp4Name = OfflineMediaCache.cacheFileNameForVideo("${RetrofitClient.SERVER_ORIGIN}/storage/materials/videos/clip.mp4")
        val webmName = OfflineMediaCache.cacheFileNameForVideo("${RetrofitClient.SERVER_ORIGIN}/storage/materials/videos/clip.WEBM")
        val unknownExtName = OfflineMediaCache.cacheFileNameForVideo("https://example.com/stream?id=9")
        assertTrue(mp4Name.endsWith(".mp4"))
        assertTrue(webmName.endsWith(".webm"))
        assertTrue(unknownExtName.endsWith(".mp4"))

        // YouTube URL detection
        assertEquals("dQw4w9WgXcQ", OfflineMediaCache.extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", OfflineMediaCache.extractYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?t=12"))
        assertEquals("dQw4w9WgXcQ", OfflineMediaCache.extractYouTubeVideoId("https://m.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", OfflineMediaCache.extractYouTubeVideoId("https://www.youtube.com/embed/dQw4w9WgXcQ"))
        assertTrue(OfflineMediaCache.isYouTubeUrl("https://youtu.be/dQw4w9WgXcQ"))

        // Direct storage video is not YouTube
        assertNull(OfflineMediaCache.extractYouTubeVideoId("${RetrofitClient.SERVER_ORIGIN}/storage/materials/videos/clip.mp4"))
        assertFalse(OfflineMediaCache.isYouTubeUrl("${RetrofitClient.SERVER_ORIGIN}/storage/materials/videos/clip.mp4"))
    }

    @Test
    fun practiceActivity_resolveAnswerFeedback_handlesOptionKeyAndSaveAnswerResponse() {
        val questionWithoutKey = Question(
            id = 10,
            quizId = 3,
            questionText = "Segitiga siku-siku 6 cm dan 8 cm?",
            questionType = "multiple_choice",
            options = listOf(
                QuestionOption(id = 1, questionId = 10, optionText = "6 cm", isCorrect = null, order = 1),
                QuestionOption(id = 2, questionId = 10, optionText = "8 cm", isCorrect = null, order = 2),
                QuestionOption(id = 3, questionId = 10, optionText = "10 cm", isCorrect = null, order = 3),
                QuestionOption(id = 4, questionId = 10, optionText = "14 cm", isCorrect = null, order = 4)
            )
        )

        // Tanpa info kunci jawaban dari server, belum ada feedback merah/hijau
        val noKeyFeedback = PracticeActivity.resolveAnswerFeedback(
            question = questionWithoutKey,
            selectedOptionId = 2
        )
        assertFalse(noKeyFeedback.hasFeedback)
        assertNull(noKeyFeedback.isSelectedCorrect)

        // Dengan correctOptionId (misal dari getQuizDetail atau saveAttemptAnswer)
        val wrongFeedback = PracticeActivity.resolveAnswerFeedback(
            question = questionWithoutKey,
            selectedOptionId = 2,
            knownCorrectOptionId = 3
        )
        assertTrue(wrongFeedback.hasFeedback)
        assertEquals(false, wrongFeedback.isSelectedCorrect)
        assertEquals(3, wrongFeedback.correctOptionId)
        assertEquals(2, wrongFeedback.correctIndex) // C

        val rightFeedback = PracticeActivity.resolveAnswerFeedback(
            question = questionWithoutKey,
            selectedOptionId = 3,
            knownCorrectOptionId = 3
        )
        assertTrue(rightFeedback.hasFeedback)
        assertEquals(true, rightFeedback.isSelectedCorrect)

        // Deserialisasi SaveAnswerResponse yang membawa is_correct & correct_option_id
        val saveResJson = """
            {
              "message": "Jawaban disimpan.",
              "data": {
                "question_id": 10,
                "selected_option_id": 2,
                "is_correct": false,
                "correct_option_id": 3
              }
            }
        """.trimIndent()
        val saveRes = gson.fromJson(saveResJson, SaveAnswerResponse::class.java)
        assertEquals(10, saveRes.data.questionId)
        assertEquals(2, saveRes.data.selectedOptionId)
        assertEquals(false, saveRes.data.isCorrect)
        assertEquals(3, saveRes.data.correctOptionId)
    }
}

package dev.juniorz.buscore.core.network

import dev.juniorz.buscore.core.network.generated.model.ApkUpdateCheckOutput
import dev.juniorz.buscore.core.network.generated.model.AskQuestion
import dev.juniorz.buscore.core.network.generated.model.AudioJobDetailOutput
import dev.juniorz.buscore.core.network.generated.model.CategoryListOutput
import dev.juniorz.buscore.core.network.generated.model.ConceptDetailOutput
import dev.juniorz.buscore.core.network.generated.model.ConceptListOutput
import dev.juniorz.buscore.core.network.generated.model.CurrentUserOutput
import dev.juniorz.buscore.core.network.generated.model.PhotoAnalysisResultOutput
import dev.juniorz.buscore.core.network.generated.model.QaResultOutput
import dev.juniorz.buscore.core.network.generated.model.RefreshRequest
import dev.juniorz.buscore.core.network.generated.model.ReviewResultOutput
import dev.juniorz.buscore.core.network.generated.model.SearchResultOutput
import dev.juniorz.buscore.core.network.generated.model.SessionDetailOutput
import dev.juniorz.buscore.core.network.generated.model.SessionOutput
import dev.juniorz.buscore.core.network.generated.model.SessionPageOutput
import dev.juniorz.buscore.core.network.generated.model.SignInRequest
import dev.juniorz.buscore.core.network.generated.model.SpeakRequest
import dev.juniorz.buscore.core.network.generated.model.SpeechOutput
import dev.juniorz.buscore.core.network.generated.model.StudyQueueOutput
import dev.juniorz.buscore.core.network.generated.model.SubmitReviews
import dev.juniorz.buscore.core.network.generated.model.TopicListOutput
import dev.juniorz.buscore.core.network.generated.model.TranscriptOutput
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** Auth endpoints (mobile: `client = mobile`, tokens in the body). */
interface AuthApi {
    @POST("api/v1/auth/sign-in")
    suspend fun signIn(
        @Body body: SignInRequest,
    ): SessionOutput

    @POST("api/v1/auth/refresh")
    suspend fun refresh(
        @Body body: RefreshRequest,
    ): SessionOutput

    @POST("api/v1/auth/sign-out")
    suspend fun signOut(
        @Body body: RefreshRequest,
    )

    @GET("api/v1/me")
    suspend fun me(): CurrentUserOutput
}

interface CatalogApi {
    @GET("api/v1/categories")
    suspend fun categories(): CategoryListOutput

    @GET("api/v1/categories/{id}/topics")
    suspend fun topics(
        @Path("id") categoryId: String,
    ): TopicListOutput
}

interface SessionsApi {
    @GET("api/v1/sessions")
    suspend fun sessions(
        @Query("topicId") topicId: String?,
        @Query("limit") limit: Int = 100,
    ): SessionPageOutput

    @GET("api/v1/sessions/{id}")
    suspend fun session(
        @Path("id") id: String,
    ): SessionDetailOutput

    @GET("api/v1/sessions/{id}/transcript")
    suspend fun transcript(
        @Path("id") id: String,
    ): TranscriptOutput
}

/** Hybrid search and concepts (already filtered by the caller's grants on the server). */
interface KnowledgeApi {
    @GET("api/v1/search")
    suspend fun search(
        @Query("q") q: String,
        @Query("limit") limit: Int = 30,
    ): SearchResultOutput

    @GET("api/v1/concepts")
    suspend fun concepts(
        @Query("limit") limit: Int = 100,
    ): ConceptListOutput

    @GET("api/v1/concepts/{id}")
    suspend fun concept(
        @Path("id") id: String,
    ): ConceptDetailOutput
}

interface StudyApi {
    @GET("api/v1/study/queue")
    suspend fun queue(
        @Query("limit") limit: Int = 200,
        @Query("horizonHours") horizonHours: Int = 72,
    ): StudyQueueOutput

    @POST("api/v1/study/reviews")
    suspend fun reviews(
        @Body body: SubmitReviews,
    ): ReviewResultOutput
}

interface QaApi {
    @POST("api/v1/qa/ask")
    suspend fun ask(
        @Body body: AskQuestion,
    ): QaResultOutput

    @POST("api/v1/voice/speak")
    suspend fun speak(
        @Body body: SpeakRequest,
    ): SpeechOutput
}

interface AudioJobsApi {
    @GET("api/v1/audio-jobs/{id}")
    suspend fun job(
        @Path("id") id: String,
    ): AudioJobDetailOutput
}

interface ApkApi {
    @GET("api/v1/apk/latest")
    suspend fun latest(
        @Query("channel") channel: String,
        @Query("versionCode") versionCode: Int,
    ): ApkUpdateCheckOutput
}

/** Photo analysis on request (JPEG ≤ 5 MB; the server strips metadata again). */
interface PhotosApi {
    @Multipart
    @POST("api/v1/photos/analyze")
    suspend fun analyze(
        @Part photo: MultipartBody.Part,
        @Part("depth") depth: RequestBody,
        @Part("note") note: RequestBody?,
        @Part("topicId") topicId: RequestBody?,
    ): PhotoAnalysisResultOutput
}

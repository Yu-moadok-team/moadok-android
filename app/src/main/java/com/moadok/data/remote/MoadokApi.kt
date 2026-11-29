package com.moadok.data.remote

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** moadok-server REST API. 세부 규칙은 「모아독 API 명세서」 참고 */
interface MoadokApi {

    // ---------- 인증 ----------
    @POST("api/auth/signup")
    suspend fun signUp(@Body body: SignUpRequest): AuthResponse

    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @POST("api/auth/google")
    suspend fun google(@Body body: GoogleLoginRequest): AuthResponse

    @POST("api/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): AuthResponse

    @POST("api/auth/logout")
    suspend fun logout(): Response<Unit>

    // ---------- 구독 ----------
    @GET("api/subscriptions")
    suspend fun subscriptions(): List<SubscriptionDto>

    @POST("api/subscriptions")
    suspend fun createSubscription(@Body body: SubscriptionRequest): SubscriptionDto

    @POST("api/subscriptions/batch")
    suspend fun createBatch(@Body body: SubscriptionBatchRequest): SubscriptionBatchResponse

    @PUT("api/subscriptions/{id}")
    suspend fun updateSubscription(@Path("id") id: Long, @Body body: SubscriptionRequest): SubscriptionDto

    @PATCH("api/subscriptions/{id}")
    suspend fun changeStatus(@Path("id") id: Long, @Body body: StatusRequest): SubscriptionDto

    @DELETE("api/subscriptions/{id}")
    suspend fun deleteSubscription(@Path("id") id: Long): Response<Unit>

    @GET("api/subscriptions/{id}/payments")
    suspend fun payments(@Path("id") id: Long): List<PaymentDto>

    // ---------- 파티 ----------
    @GET("api/parties")
    suspend fun parties(): List<PartyDto>

    @POST("api/parties")
    suspend fun createParty(@Body body: PartyRequest): PartyDto

    @PUT("api/parties/{id}")
    suspend fun updateParty(@Path("id") id: Long, @Body body: PartyRequest): PartyDto

    @DELETE("api/parties/{id}")
    suspend fun deleteParty(@Path("id") id: Long): Response<Unit>

    @PATCH("api/parties/{partyId}/members/{memberId}")
    suspend fun setPaid(
        @Path("partyId") partyId: Long,
        @Path("memberId") memberId: Long,
        @Body body: PaidRequest
    ): PartyDto

    @GET("api/parties/{id}/history")
    suspend fun partyHistory(@Path("id") id: Long): List<PartyHistoryDto>

    // ---------- 통계 ----------
    /** yearMonth: "2026-11" */
    @GET("api/statistics/monthly")
    suspend fun monthlyStatistics(@Query("yearMonth") yearMonth: String): MonthlyStatisticsDto

    // ---------- 프로필·회원 탈퇴 ----------
    @GET("api/users/me")
    suspend fun profile(): ProfileDto

    @PUT("api/users/me")
    suspend fun updateProfile(@Body body: ProfileRequest): ProfileDto

    @DELETE("api/users/me")
    suspend fun deleteAccount(): Response<Unit>

    // ---------- 이미지 ----------
    /** PNG·JPEG만 가능, 최대 5MB (서버 moadok.images.max-bytes) */
    @Multipart
    @POST("api/images")
    suspend fun uploadImage(@Part file: MultipartBody.Part): ImageDto

    /** 서비스 이름으로 아이콘 후보 조회 (최대 6개, 1~30자) */
    @GET("api/service-icons")
    suspend fun serviceIcons(@Query("serviceName") serviceName: String): List<ServiceIconDto>

    // ---------- 해지 URL ----------
    @GET("api/cancel-urls/{serviceCode}")
    suspend fun cancellationLink(
        @Path("serviceCode") serviceCode: String,
        @Query("viaGooglePlay") viaGooglePlay: Boolean = false
    ): CancellationLinkDto
}

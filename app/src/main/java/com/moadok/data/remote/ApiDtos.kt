package com.moadok.data.remote

/*
 * 서버(moadok-server)와 주고받는 JSON 모양.
 * 필드 이름과 null 가능 여부(?)는 「모아독 API 명세서」와 1:1로 맞춥니다.
 * 날짜는 "yyyy-MM-dd", 일시는 "yyyy-MM-ddTHH:mm:ss" 문자열로 받고 저장소에서 변환합니다.
 */

// ---------- 인증 (/api/auth) ----------
data class SignUpRequest(val email: String, val password: String, val passwordConfirm: String, val name: String)
data class LoginRequest(val email: String, val password: String)
data class GoogleLoginRequest(val idToken: String)
data class RefreshRequest(val refreshToken: String)
data class AuthResponse(
    val userId: Long,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String,
    val expiresIn: Long,
    val newUser: Boolean
)

// ---------- 구독 (/api/subscriptions) ----------
data class SubscriptionRequest(
    val serviceName: String,
    val iconUrl: String?,
    val currency: String?,
    val amount: Long,
    val billingCycle: String,
    val nextPaymentDate: String,
    val paymentMethod: String?,
    val startDate: String?,
    val category: String?,
    val memo: String?,
    val trialEndDate: String? = null
)

data class SubscriptionBatchItem(
    val serviceName: String,
    val iconUrl: String?,
    val currency: String?,
    val amount: Long,
    val billingCycle: String,
    val nextPaymentDate: String,
    val category: String?,
    val paymentMethod: String?,
    /** 메일에서 확인한 지난 결제 (서버가 결제 내역으로 저장) */
    val pastPayments: List<PastPaymentItem>
)

data class PastPaymentItem(val paymentDate: String, val amount: Long)

data class SubscriptionBatchRequest(val subscriptions: List<SubscriptionBatchItem>)
data class SubscriptionBatchResponse(val savedCount: Int, val subscriptions: List<SubscriptionDto>)
data class StatusRequest(val status: String)

data class SubscriptionDto(
    val id: Long,
    val serviceName: String,
    val iconUrl: String?,
    val currency: String,
    val amount: Long,
    val billingCycle: String,
    val nextPaymentDate: String,
    val paymentMethod: String?,
    val startDate: String?,
    val category: String,
    val memo: String?,
    val status: String,
    val canceledDate: String?,
    val source: String,
    val createdAt: String,
    val trialEndDate: String? = null
)

data class PaymentDto(val id: Long, val paymentDate: String, val amount: Long)

// ---------- 파티 (/api/parties) ----------
data class PartyRequest(
    val subscriptionId: Long,
    val role: String,
    val totalAmount: Long?,
    val participantCount: Int,
    val members: List<String>
)

data class PaidRequest(val paid: Boolean)
data class PartyMemberDto(val id: Long, val name: String, val paid: Boolean?)

data class PartyDto(
    val id: Long,
    val subscriptionId: Long,
    val serviceName: String,
    val role: String,
    val totalAmount: Long,
    val participantCount: Int,
    val perPersonAmount: Long,
    val receivableAmount: Long,
    val payableAmount: Long,
    val unpaidCount: Long?,
    val periodAnchor: String,
    val members: List<PartyMemberDto>,
    val createdAt: String,
    val updatedAt: String
)

data class PartyHistoryDto(
    val id: Long,
    val memberId: Long,
    val memberName: String,
    val previousPaid: Boolean,
    val paid: Boolean,
    val reason: String,
    val changedAt: String
)

// ---------- 월 통계 (/api/statistics/monthly) ----------
/** 모든 금액은 원화. 외화는 서버가 결제 당일 환율로 환산 (converted=true 면 환산 금액 포함) */
data class MonthlyStatisticsDto(
    val yearMonth: String,
    val currency: String?,
    val totalAmount: Long,
    val previousAmount: Long?,
    /** 전월 대비 증감률(%). 전월 지출이 0이면 null */
    val changeRate: Double?,
    val converted: Boolean?,
    val unconvertedCount: Int?,
    val categories: List<CategoryStatDto>,
    /** 이번 달 결제가 있는 구독별 내역 (순수 지출의 파티 정산 환산용). 구버전 서버는 null */
    val subscriptions: List<SubscriptionStatDto>? = null
)
data class CategoryStatDto(val category: String, val amount: Long, val count: Long)
data class SubscriptionStatDto(
    val subscriptionId: Long,
    val currency: String?,
    val paymentCount: Int,
    /** 원래 통화 합계 */
    val amount: Long,
    /** 결제일 환율로 환산한 원화 합계 */
    val krwAmount: Long
)

// ---------- 프로필·회원 탈퇴 (/api/users/me) ----------
/** imageId: POST /api/images 로 받은 id. null 이면 사진 없음 */
data class ProfileRequest(val name: String, val imageId: String?)
/** imageUrl: "/api/images/{id}" 형태의 서버 상대 경로 */
data class ProfileDto(val name: String?, val imageUrl: String?)

// ---------- 이미지 (/api/images) ----------
data class ImageDto(val id: String, val imageUrl: String)

// ---------- 서비스 아이콘 (/api/service-icons) ----------
/** verified: 지원 서비스의 확인된 아이콘이면 true (자동 선택), 이름 검색 결과면 false */
data class ServiceIconDto(val imageUrl: String, val sourceUrl: String, val verified: Boolean?)

// ---------- 해지 URL (/api/cancel-urls) ----------
/** cancellationUrl: 서버에 등록되지 않은 서비스면 null */
data class CancellationLinkDto(val serviceCode: String, val serviceName: String, val cancellationUrl: String?)

// ---------- 에러 응답 (공통) ----------
data class FieldErrorDto(val field: String, val reason: String)
data class ErrorDto(val status: Int, val code: String, val message: String, val errors: List<FieldErrorDto>?)

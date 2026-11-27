package com.moadok.data.mail

/**
 * Google Play로 결제한 앱 구독 메일 (예: Alight Motion).
 *
 * Google Play는 "결제 경로"이고 구독 서비스는 메일 안의 앱이에요.
 * 영수증 제목이 "Google Play 주문 영수증(…)"이라 앱 이름은 본문(또는 갱신 안내 제목)에서 뽑아요.
 * 판매자명(예: Splice Video Editor Srl)은 서비스명이 아니라서 쓰지 않아요.
 */
object GooglePlayMail {

    /** 저장 시 결제 수단. CancellationPolicy.isGooglePlay()가 이 값을 보고 Play 구독 관리로 연결해요 */
    const val PAYMENT_METHOD = "Google Play"

    /** Play 결제 수단 표기. 본문에서 카드를 찾으면 "Google Play · VISA 5678" */
    fun paymentMethod(card: String?): String =
        if (card.isNullOrBlank()) PAYMENT_METHOD else "$PAYMENT_METHOD · $card"

    // 일회성 앱 구매 영수증도 같은 제목으로 오므로, 정기 결제 메일만 통과시켜요
    private val SUBSCRIPTION = Regex("""정기\s*(결제|구독)|구독이\s*갱신|subscription""", RegexOption.IGNORE_CASE)

    // 영수증 상품 줄: "Annual Subscription (Alight Motion) ₩28,800/연"  →  플랜 (앱) 가격
    private val PRODUCT_LINE = Regex(
        """^[ \t]*([^\n()]+?)[ \t]*\(([^()\n]+)\)[ \t]*(?:₩|US\$|\$|[0-9])""",
        RegexOption.MULTILINE
    )

    // 갱신 안내 제목: "Alight Motion 정기 결제가 2026년 6월 20일에 갱신됩니다"
    private val SUBJECT_RENEWAL = Regex("""^(.+?)\s*정기\s*결제가""")

    // 갱신 안내 본문: "신청하신 Alight Motion(Annual Subscription) 정기 구독이"  →  앱 (플랜)
    private val BODY_RENEWAL = Regex("""신청하신\s+([^\n(]+?)\s*\(([^()\n]+)\)""")

    // 괄호 앞뒤 중 "플랜 설명" 쪽을 가려내는 단어 (앱 이름이 아닌 쪽)
    private val PLAN = Regex(
        """subscription|monthly|annual|yearly|weekly|plan|구독|월간|연간|멤버십|이용권""",
        RegexOption.IGNORE_CASE
    )

    fun isSubscription(text: String): Boolean = SUBSCRIPTION.containsMatchIn(text)

    /** 앱 이름. 못 찾으면 null → 검토 화면에서 "앱 이름 확인 필요"로 표시 */
    fun appName(subject: String, text: String): String? {
        PRODUCT_LINE.find(text)?.let { pick(it) }?.let { return it }
        SUBJECT_RENEWAL.find(subject.trim())?.let { clean(it.groupValues[1]) }?.let { return it }
        BODY_RENEWAL.find(text)?.let { pick(it) }?.let { return it }
        return null
    }

    private fun pick(m: MatchResult): String? {
        val outside = m.groupValues[1]
        val inside = m.groupValues[2]
        val name = when {
            PLAN.containsMatchIn(inside) && !PLAN.containsMatchIn(outside) -> outside
            PLAN.containsMatchIn(outside) && !PLAN.containsMatchIn(inside) -> inside
            else -> inside   // 영수증 기본 형식 "플랜 (앱)"
        }
        return clean(name)
    }

    private fun clean(s: String): String? = s.replace(' ', ' ').trim().ifBlank { null }
}

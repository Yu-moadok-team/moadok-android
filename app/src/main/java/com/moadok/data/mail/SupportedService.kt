package com.moadok.data.mail

/** 지원 서비스. 실제 서비스/발신 도메인은 기능명세서 FN-05 기준으로 수정하세요. */
enum class SupportedService(
    val displayName: String,
    val senders: List<String>,
    val subjectKeywords: List<String>
) {
    NETFLIX("Netflix", listOf("netflix.com"), listOf("결제", "영수증", "receipt", "payment")),
    YOUTUBE_PREMIUM("YouTube Premium", listOf("youtube.com", "google.com"), listOf("YouTube Premium", "유튜브 프리미엄")),
    DISNEY_PLUS("Disney+", listOf("disneyplus.com", "disney.com"), listOf("결제", "영수증", "receipt", "payment")),
    CLAUDE("Claude", listOf("anthropic.com", "mail.anthropic.com"), listOf("receipt", "영수증", "payment", "invoice")),
    GOOGLE_AI("Google AI", listOf("google.com"), listOf("Google AI", "Gemini", "Google One")),
    // 결제 완료·결제 예정 메일 모두 "[TVING] 정기결제 … 안내" 제목으로 와요
    TVING("TVING", listOf("tving.com"), listOf("정기결제")),

    /**
     * 구독 서비스가 아니라 "결제 경로". Google Play로 결제한 앱 구독(예: Alight Motion)의 메일을 찾아요.
     * 실제 구독 이름은 GooglePlayMail.appName()으로 본문에서 뽑아요.
     */
    GOOGLE_PLAY("Google Play", listOf("googleplay-noreply@google.com"), listOf("주문 영수증", "정기 결제"));

    fun buildQuery(afterDate: String): String {
        val from = senders.joinToString(" OR ")
        val subject = subjectKeywords.joinToString(" OR ") { "\"$it\"" }
        return "from:($from) subject:($subject) after:$afterDate"
    }

    companion object {
        /**
         * 구독 이름이 고정 서비스와 같으면 그 서비스 (예: Play로 결제한 "YouTube Premium" → YOUTUBE_PREMIUM).
         * 같은 구독이 서비스 메일과 Play 메일로 두 번 잡혀도 한 건으로 묶기 위해 써요.
         */
        fun fromName(name: String): SupportedService? =
            entries.firstOrNull { it != GOOGLE_PLAY && it.displayName.equals(name.trim(), ignoreCase = true) }
    }
}
package com.moadok.data.mail

/** 지원 서비스 5개. 실제 서비스/발신 도메인은 기능명세서 FN-05 기준으로 수정하세요. */
enum class SupportedService(
    val displayName: String,
    val senders: List<String>,
    val subjectKeywords: List<String>
) {
    NETFLIX("Netflix", listOf("netflix.com"), listOf("결제", "영수증", "receipt", "payment")),
    YOUTUBE_PREMIUM("YouTube Premium", listOf("youtube.com", "google.com"), listOf("YouTube Premium", "유튜브 프리미엄")),
    DISNEY_PLUS("Disney+", listOf("disneyplus.com", "disney.com"), listOf("결제", "영수증", "receipt", "payment")),
    CLAUDE("Claude", listOf("anthropic.com", "mail.anthropic.com"), listOf("receipt", "영수증", "payment", "invoice")),
    GOOGLE_AI("Google AI", listOf("google.com"), listOf("Google AI", "Gemini", "Google One"));

    fun buildQuery(afterDate: String): String {
        val from = senders.joinToString(" OR ")
        val subject = subjectKeywords.joinToString(" OR ") { "\"$it\"" }
        return "from:($from) subject:($subject) after:$afterDate"
    }
}
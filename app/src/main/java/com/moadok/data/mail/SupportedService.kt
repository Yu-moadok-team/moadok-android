package com.moadok.data.mail

/** 지원 서비스 5개. 실제 서비스/발신 도메인은 기능명세서 FN-05 기준으로 수정하세요. */
enum class SupportedService(
    val displayName: String,
    val senders: List<String>,
    val subjectKeywords: List<String>
) {
    NETFLIX("넷플릭스", listOf("netflix.com"), listOf("결제", "영수증", "receipt", "payment")),
    YOUTUBE("유튜브 프리미엄", listOf("youtube.com", "google.com"), listOf("결제", "영수증", "receipt")),
    SPOTIFY("스포티파이", listOf("spotify.com"), listOf("결제", "영수증", "receipt")),
    WAVVE("웨이브", listOf("wavve.com"), listOf("결제", "영수증")),
    TVING("티빙", listOf("tving.com"), listOf("결제", "영수증"));

    /** Gmail 검색식: 발신자 AND 제목 키워드 AND 기간 */
    fun buildQuery(afterDate: String): String {
        val from = senders.joinToString(" OR ")
        val subject = subjectKeywords.joinToString(" OR ")
        return "from:($from) subject:($subject) after:$afterDate"
    }
}
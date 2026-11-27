package com.moadok.data.mail

/**
 * 메일 본문에서 결제 수단(카드 브랜드 + 끝 4자리, 간편결제 이름)을 뽑아요.
 *
 * 샘플 형식
 * - Google Play: "결제 방법:\n\nVISA: 5678"          → "VISA 5678"
 * - Stripe(Claude): "Payment method - 5678"         → "카드 5678" (text/plain 에는 브랜드가 없음)
 * - TVING 표: "... 결제 방법 ... KAKAO Pay 변경하기>" → "KAKAO Pay"
 *
 * 카드번호 전체는 메일에 나오지 않고, 나와도 끝 4자리만 남겨요.
 */
object PaymentMethodExtractor {

    // 끝 4자리. 뒤에 날짜 구분자가 오면 연도(2026.06.30)라서 제외
    private const val LAST4 = """(\d{4})(?![\d.,/년-])"""

    private const val BRAND =
        """VISA|Visa|Master\s?[Cc]ard|MASTER\s?CARD|AMEX|American\s+Express|JCB|UnionPay|Discover|Diners(?:\s+Club)?|[가-힣]{1,6}카드"""

    // VISA: 5678 / Mastercard •••• 5678 / 신한카드 1234 / Visa ending in 5678 / 국민카드(1234)
    private val BRAND_LAST4 = Regex(
        """($BRAND)\s*[:\-–(]?\s*(?:ending\s+in\s+|끝\s*자리\s*:?\s*)?(?:[*•·xX]+[\s-]*){0,4}$LAST4"""
    )

    // 결제 수단 라벨
    private val LABEL = Regex(
        """Payment\s+method|결제\s*(?:수단|방법)|지불\s*(?:수단|방법)""",
        RegexOption.IGNORE_CASE
    )

    // 라벨 뒤 마스킹된 끝 4자리: "Payment method - 5678", "결제 수단: **** 5678"
    private val LABEL_LAST4 = Regex("""^\s*[:\-–]?\s*(?:[*•·xX]+[\s-]*){0,4}$LAST4""")

    // 간편결제·기타 수단
    private val WALLET = Regex(
        """KAKAO\s?Pay|카카오\s?페이|NAVER\s?Pay|네이버\s?페이|Toss\s?Pay|토스\s?페이|PAYCO|페이코|""" +
            """Samsung\s?Pay|삼성\s?페이|Apple\s?Pay|애플\s?페이|PayPal|페이팔|휴대폰\s?결제|""" +
            """신용\s?카드|체크\s?카드|계좌\s?이체""",
        RegexOption.IGNORE_CASE
    )

    private const val RANGE = 200   // 표 형식은 라벨과 값 사이에 다른 칸이 끼어 있어서 넉넉히

    fun extract(raw: String): String? {
        val text = raw.replace(' ', ' ').replace(' ', ' ').replace(' ', ' ')
        val labels = LABEL.findAll(text).toList()

        // 1) 라벨 근처의 "브랜드 + 끝 4자리"
        labels.firstNotNullOfOrNull { l -> BRAND_LAST4.find(window(text, l.range.last + 1)) }
            ?.let { return card(it) }

        // 2) 라벨 바로 뒤 끝 4자리 (브랜드는 본문 어딘가에 있으면 사용)
        labels.firstNotNullOfOrNull { l -> LABEL_LAST4.find(text.substring(l.range.last + 1)) }
            ?.let { m ->
                val brand = Regex("""\b(VISA|Mastercard|MasterCard|AMEX|JCB|UnionPay)\b""", RegexOption.IGNORE_CASE)
                    .find(text)?.value
                return "${brand?.let(::brandName) ?: "카드"} ${m.groupValues[1]}"
            }

        // 3) 라벨 근처의 간편결제 이름
        labels.firstNotNullOfOrNull { l -> WALLET.find(window(text, l.range.last + 1)) }
            ?.let { return it.value.trim() }

        // 4) 라벨이 없어도 "VISA: 5678" 같은 카드 표기가 있으면 사용
        return BRAND_LAST4.find(text)?.let(::card)
    }

    private fun window(text: String, from: Int) = text.substring(from, minOf(text.length, from + RANGE))

    private fun card(m: MatchResult) = "${brandName(m.groupValues[1])} ${m.groupValues[2]}"

    private fun brandName(raw: String): String {
        val b = raw.replace(Regex("""\s+"""), " ").trim()
        return when {
            b.equals("visa", true) -> "VISA"
            b.replace(" ", "").equals("mastercard", true) -> "Mastercard"
            b.equals("amex", true) || b.equals("american express", true) -> "AMEX"
            else -> b
        }
    }
}

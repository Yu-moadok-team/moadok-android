package com.moadok.data.mail

import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 메일 본문(일반 텍스트)에서 금액·결제일·주기를 뽑는 공통 규칙.
 * 규칙별 우선순위와 이유는 docs/메일파싱_구조.md 참고.
 */
object PaymentTextExtractor {

    data class Money(val amount: BigDecimal, val currency: String)

    // ---- 금액 ----

    // 앞 표기: ₩17,000 / $20.00 / US$20.00 / KRW 17,000   뒤 표기: 17,000원 / 17,000 KRW
    private val MONEY = Regex(
        """(₩|US\$|\$|KRW|USD)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(원|KRW|USD)"""
    )

    // 통화 표시 없는 금액 (TVING 표의 "17,000"). 천 단위 쉼표가 있어야 해서 날짜·포인트("0")는 제외됨
    private val BARE_AMOUNT = Regex("""(?<![\d.,])\d{1,3}(?:,\d{3})+(?![\d,])""")

    // 금액 라벨 우선순위: 실제 결제액 > 합계. "Subtotal", "Total excluding tax"는 세금 전 금액이라 제외
    private val AMOUNT_LABELS = listOf(
        Regex("""Amount\s*paid|실\s*결제\s*금액|결제\s*예정\s*금액|결제\s*금액|청구\s*금액""", RegexOption.IGNORE_CASE),
        Regex("""\bTotal\b(?!\s+excluding)|합계|총\s*금액|\bAmount\b""", RegexOption.IGNORE_CASE),
    )

    // 통화 없는 금액은 한국어 라벨 뒤에서만 인정 (원화로 간주)
    private val KO_AMOUNT_LABEL = Regex("""결제\s*(?:예정\s*)?금액|청구\s*금액|합계|총\s*금액""")

    private const val LABEL_RANGE = 40   // 라벨 바로 뒤에 값이 오는 형식
    private const val TABLE_RANGE = 80   // 표 형식: 라벨 줄 다음에 값 줄이 오므로 더 멀리 봄

    // ---- 날짜 ----

    private const val MON = """(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\.?"""
    private const val NUM_DATE = """(\d{4})\s*[년.\-/]\s*(\d{1,2})\s*[월.\-/]\s*(\d{1,2})"""

    private val DATE_NUM = Regex(NUM_DATE)                                                     // 2026년 10월 6일 / 2026. 10. 6. / 2026-10-06
    private val DATE_EN = Regex("""$MON\s+(\d{1,2}),?\s+(\d{4})""", RegexOption.IGNORE_CASE)     // Oct 6, 2026
    private val DATE_EN_DMY = Regex("""(\d{1,2})\s+$MON,?\s+(\d{4})""", RegexOption.IGNORE_CASE) // 6 November 2026

    // 이번 결제일 라벨. "다음 결제일", "결제 예정일"은 다음 결제일이라 제외
    private val DATE_LABEL = Regex(
        """(?<!다음\s?)(?:결제|청구)\s*일|결제\s*날짜|주문\s*날짜|Date\s*paid|\bPaid\b|\bDate\b|\bBilled\b""",
        RegexOption.IGNORE_CASE
    )

    // 이용 기간: 2025.10.17~2025.11.17 / 2026.05.30 ~ 2026.06.29
    private val PERIOD_NUM = Regex("""$NUM_DATE\s*[일.]?\s*[~–—]\s*$NUM_DATE""")

    // 이용 기간: Jun 9–Jul 9, 2026 / Jun 9, 2026 - Jul 9, 2026
    private val PERIOD_EN = Regex(
        """$MON\s+(\d{1,2})(?:,?\s+(\d{4}))?\s*[–—~-]\s*$MON\s+(\d{1,2}),?\s+(\d{4})""",
        RegexOption.IGNORE_CASE
    )

    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    // ---- 주기 ----

    // 가격 뒤 단위: ₩28,800/연 / $20.00 / month
    private val PRICE_PER = Regex("""[0-9]\s*/\s*(월|연|년|month|mo(?![a-z])|year|yr)""", RegexOption.IGNORE_CASE)
    private val YEARLY_UNIT = Regex("""연|년|year|yr""", RegexOption.IGNORE_CASE)

    private val YEARLY_KW = Regex("""연간|매년|annual|yearly|per\s+year""", RegexOption.IGNORE_CASE)
    private val MONTHLY_KW = Regex("""월간|매월|monthly|per\s+month|1개월|개월마다""", RegexOption.IGNORE_CASE)

    // ================================================================

    /** 금액: ① 결제액 라벨 ② 합계 라벨 ③ 한국어 라벨 뒤 통화 없는 숫자 ④ 본문 첫 금액 */
    fun money(raw: String): Money? {
        val text = normalize(raw)
        for (label in AMOUNT_LABELS) {
            findAfterLabel(text, label, MONEY, LABEL_RANGE)?.let { parseMoney(it) }?.let { return it }
        }
        findAfterLabel(text, KO_AMOUNT_LABEL, BARE_AMOUNT, TABLE_RANGE)?.let { m ->
            m.value.replace(",", "").toBigDecimalOrNull()?.let { return Money(it, "KRW") }
        }
        return MONEY.find(text)?.let { parseMoney(it) }
    }

    /** 이번 결제일: ① 결제일 라벨 뒤 날짜 ② 이용 기간 시작일 ③ 본문 첫 날짜 */
    fun date(raw: String): LocalDate? {
        val text = normalize(raw)
        DATE_LABEL.findAll(text).firstNotNullOfOrNull { label ->
            parseDate(text.substring(label.range.last + 1).take(LABEL_RANGE))
        }?.let { return it }
        period(text)?.let { return it.first }
        return parseDate(text)
    }

    /** 주기: ① 이용 기간 길이 ② 가격 단위(/월, /연) ③ 키워드 (먼저 나온 쪽) */
    fun cycle(raw: String): BillingCycle? {
        val text = normalize(raw)
        period(text)?.let { (start, end) -> cycleOfDays(ChronoUnit.DAYS.between(start, end)) }?.let { return it }
        PRICE_PER.find(text)?.let {
            return if (YEARLY_UNIT.matches(it.groupValues[1])) BillingCycle.YEARLY else BillingCycle.MONTHLY
        }
        // 광고 문구("연간 요금제로 바꾸면…")는 보통 본문 아래쪽에 있어서, 먼저 나온 키워드를 씀
        val yearly = YEARLY_KW.find(text)?.range?.first
        val monthly = MONTHLY_KW.find(text)?.range?.first
        return when {
            yearly == null && monthly == null -> null
            monthly == null -> BillingCycle.YEARLY
            yearly == null -> BillingCycle.MONTHLY
            yearly < monthly -> BillingCycle.YEARLY
            else -> BillingCycle.MONTHLY
        }
    }

    // ---- 내부 ----

    /** HtmlCompat이 &nbsp;를  로 바꾸는데, 정규식 \s는  과 매칭되지 않음 */
    private fun normalize(text: String): String =
        text.replace(' ', ' ').replace(' ', ' ').replace(' ', ' ')

    private fun findAfterLabel(text: String, label: Regex, value: Regex, range: Int): MatchResult? {
        for (l in label.findAll(text)) {
            val start = l.range.last + 1
            val m = value.find(text, start) ?: continue
            if (m.range.first - start <= range) return m
        }
        return null
    }

    private fun parseMoney(m: MatchResult): Money? {
        val symbol = m.groupValues[1].ifEmpty { m.groupValues[4] }
        val number = m.groupValues[2].ifEmpty { m.groupValues[3] }.replace(",", "")
        val amount = number.toBigDecimalOrNull() ?: return null
        val currency = if (symbol == "$" || symbol == "US$" || symbol == "USD") "USD" else "KRW"
        return Money(amount, currency)
    }

    /** 본문에서 가장 먼저 나온 날짜 (형식 무관) */
    private fun parseDate(text: String): LocalDate? =
        listOfNotNull(
            DATE_NUM.find(text)?.let { it.range.first to { ymd(it.groupValues[1], it.groupValues[2], it.groupValues[3]) } },
            DATE_EN.find(text)?.let { it.range.first to { mdy(it.groupValues[1], it.groupValues[2], it.groupValues[3]) } },
            DATE_EN_DMY.find(text)?.let { it.range.first to { mdy(it.groupValues[2], it.groupValues[1], it.groupValues[3]) } },
        ).sortedBy { it.first }.firstNotNullOfOrNull { it.second() }

    /** 이용 기간 (시작일, 종료일) */
    private fun period(text: String): Pair<LocalDate, LocalDate>? {
        PERIOD_NUM.find(text)?.let {
            val g = it.groupValues
            val start = ymd(g[1], g[2], g[3])
            val end = ymd(g[4], g[5], g[6])
            if (start != null && end != null && end.isAfter(start)) return start to end
        }
        PERIOD_EN.find(text)?.let {
            val g = it.groupValues
            val end = mdy(g[4], g[5], g[6]) ?: return null
            // "Jun 9–Jul 9, 2026"처럼 시작 연도가 없으면 종료 연도 사용 (12월~1월이면 전년도)
            var start = mdy(g[1], g[2], g[3].ifEmpty { g[6] }) ?: return null
            if (g[3].isEmpty() && start.isAfter(end)) start = start.minusYears(1)
            if (end.isAfter(start)) return start to end
        }
        return null
    }

    private fun cycleOfDays(days: Long): BillingCycle? = when (days) {
        in 26..33 -> BillingCycle.MONTHLY     // 한 달 (끝날 포함/미포함, 2월 차이 허용)
        in 358..372 -> BillingCycle.YEARLY
        else -> null
    }

    private fun ymd(y: String, m: String, d: String): LocalDate? =
        runCatching { LocalDate.of(y.toInt(), m.toInt(), d.toInt()) }.getOrNull()

    private fun mdy(mon: String, d: String, y: String): LocalDate? {
        val month = MONTHS.indexOf(mon.take(3).lowercase()) + 1
        if (month == 0) return null
        return runCatching { LocalDate.of(y.toInt(), month, d.toInt()) }.getOrNull()
    }
}

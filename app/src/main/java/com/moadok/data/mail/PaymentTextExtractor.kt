package com.moadok.data.mail

import java.math.BigDecimal
import java.time.LocalDate

object PaymentTextExtractor {

    data class Money(val amount: BigDecimal, val currency: String)

    // ₩17,000 / 17,000원 / $20.00 / US$20.00
    private val MONEY = Regex(
        """(₩|US\$|\$|KRW|USD)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)|([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*원"""
    )

    // 2026년 10월 6일 / 2026. 10. 6. / 2026-10-06
    private val DATE_NUM = Regex("""(\d{4})\s*[년.\-/]\s*(\d{1,2})\s*[월.\-/]\s*(\d{1,2})""")

    // Oct 6, 2026 / October 6, 2026
    private val DATE_EN = Regex(
        """(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\.?\s+(\d{1,2}),?\s+(\d{4})""",
        RegexOption.IGNORE_CASE
    )

    private val MONTHS = listOf("jan","feb","mar","apr","may","jun","jul","aug","sep","oct","nov","dec")

    private val AMOUNT_LABEL = Regex("""결제\s*금액|청구\s*금액|합계|총\s*금액|Total|Amount\s*paid|Amount""", RegexOption.IGNORE_CASE)
    private val DATE_LABEL = Regex("""결제\s*일|결제\s*날짜|청구\s*일|Date\s*paid|Paid|Date|Billed""", RegexOption.IGNORE_CASE)

    private const val LABEL_RANGE = 40

    fun money(text: String): Money? =
        findAfterLabel(text, AMOUNT_LABEL)?.let { parseMoney(it) }
            ?: MONEY.find(text)?.let { parseMoney(it) }

    fun date(text: String): LocalDate? {
        val labeled = DATE_LABEL.findAll(text).firstNotNullOfOrNull { label ->
            val tail = text.substring(label.range.last + 1).take(LABEL_RANGE)
            parseDate(tail)
        }
        return labeled ?: parseDate(text)
    }

    fun cycle(text: String): BillingCycle? = when {
        Regex("""연간|매년|annual|yearly|per year|/\s*year""", RegexOption.IGNORE_CASE)
            .containsMatchIn(text) -> BillingCycle.YEARLY
        Regex("""월간|매월|monthly|per month|/\s*month|1개월""", RegexOption.IGNORE_CASE)
            .containsMatchIn(text) -> BillingCycle.MONTHLY
        else -> null
    }

    // ---- 내부 ----

    private fun findAfterLabel(text: String, label: Regex): MatchResult? {
        for (l in label.findAll(text)) {
            val start = l.range.last + 1
            val m = MONEY.find(text, start) ?: continue
            if (m.range.first - start <= LABEL_RANGE) return m
        }
        return null
    }

    private fun parseMoney(m: MatchResult): Money? {
        val symbol = m.groupValues[1]
        val number = (m.groupValues[2].ifEmpty { m.groupValues[3] }).replace(",", "")
        val amount = number.toBigDecimalOrNull() ?: return null
        val currency = if (symbol == "$" || symbol == "US$" || symbol == "USD") "USD" else "KRW"
        return Money(amount, currency)
    }

    private fun parseDate(text: String): LocalDate? {
        DATE_NUM.find(text)?.let {
            val (y, mo, d) = it.destructured
            return runCatching { LocalDate.of(y.toInt(), mo.toInt(), d.toInt()) }.getOrNull()
        }
        DATE_EN.find(text)?.let {
            val (mon, d, y) = it.destructured
            val month = MONTHS.indexOf(mon.lowercase()) + 1
            return runCatching { LocalDate.of(y.toInt(), month, d.toInt()) }.getOrNull()
        }
        return null
    }
}
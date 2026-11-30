package com.moadok.data.mail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/**
 * 실제 결제 메일 샘플(파싱샘플eml) 기반 파싱 테스트 (FN-05, FN-06)
 *
 * 픽스처: app/src/test/resources/mail-samples 폴더의 .txt 파일
 *   tools/eml2fixture.py 로 .eml 을 변환한 것 (MailBodyReader와 같은 규칙으로 본문 추출)
 *
 * 새 샘플 추가 방법:
 *   1) 파싱샘플eml/<서비스>/ 에 .eml 넣기 (개인정보 마스킹)
 *   2) python tools/eml2fixture.py ../파싱샘플eml app/src/test/resources/mail-samples
 *   3) 아래 PAYMENT_SAMPLES 또는 NON_PAYMENT_SAMPLES 에 정답 한 줄 추가
 *
 * 정답값은 사람이 메일을 읽고 정한 값이에요.
 *   - paymentDate: 이번 결제가 일어난(예정인) 날짜. "다음 결제일"이 아님
 *   - amount: 실제 청구 금액 (세금 포함 합계)
 */
class PaymentMailSamplesTest {

    data class Sample(
        val file: String,
        val amount: String,
        val currency: String,
        val paymentDate: LocalDate,
        val cycle: BillingCycle
    )

    data class Fixture(val from: String, val subject: String, val body: String)

    private fun load(file: String): Fixture {
        val raw = javaClass.classLoader!!.getResource("mail-samples/$file")
            ?.readText(Charsets.UTF_8)
            ?.replace("\r\n", "\n")   // Windows 체크아웃(autocrlf)에서도 헤더/본문 구분이 되도록
            ?: error("픽스처 없음: $file (tools/eml2fixture.py 로 생성하세요)")
        val (head, body) = raw.split("\n\n", limit = 2)
        val headers = head.lines().associate { it.substringBefore(": ") to it.substringAfter(": ") }
        return Fixture(headers["From"].orEmpty(), headers["Subject"].orEmpty(), body)
    }

    /** 필드별 [정답, 파싱값] */
    private fun compare(s: Sample): Map<String, Pair<Any?, Any?>> {
        val text = load(s.file).body
        val money = PaymentTextExtractor.money(text)
        return linkedMapOf(
            "금액" to (BigDecimal(s.amount) to money?.amount),
            "통화" to (s.currency to money?.currency),
            "결제일" to (s.paymentDate to PaymentTextExtractor.date(text)),
            "주기" to (s.cycle to PaymentTextExtractor.cycle(text))
        )
    }

    private fun same(a: Any?, b: Any?) =
        if (a is BigDecimal && b is BigDecimal) a.compareTo(b) == 0 else a == b

    private fun check(file: String) {
        val sample = PAYMENT_SAMPLES.first { it.file == file }
        val wrong = compare(sample).filter { (_, v) -> !same(v.first, v.second) }
        if (wrong.isNotEmpty()) {
            fail(wrong.entries.joinToString("\n", "[$file]\n") { (k, v) -> "  $k: 정답=${v.first}, 파싱=${v.second}" })
        }
    }

    // ------------------------------------------------------------------
    // 1. 샘플별 파싱 결과
    // ------------------------------------------------------------------

    @Test fun claude_영수증_01() = check("claude__sample-claude-01.txt")
    @Test fun claude_영수증_02() = check("claude__sample-claude-02.txt")
    @Test fun claude_영수증_03() = check("claude__sample-claude-03.txt")
    @Test fun claude_영수증_04() = check("claude__smaple-claude-04.txt")

    @Test fun tving_결제완료_2025_10_17() = check("tving__TVING_결제완료_2025-10-17.txt")
    @Test fun tving_결제완료_2026_05_30() = check("tving__TVING_결제완료_2026-05-30.txt")
    @Test fun tving_결제예정_2026_05_23() = check("tving__TVING_결제예정_2026-05-23.txt")
    @Test fun tving_결제예정_2026_07_23() = check("tving__TVING_결제예정_2026-07-23.txt")

    @Test fun alightmotion_googleplay결제_영수증_2023_06_21() = check("alightmotion__GooglePlay_영수증_2023-06-21.txt")
    @Test fun alightmotion_googleplay결제_영수증_2025_06_21() = check("alightmotion__GooglePlay_영수증_2025-06-21.txt")
    @Test fun alightmotion_갱신예정_2026_06_20() = check("alightmotion__AlightMotion_갱신예정_2026-06-20.txt")

    // ------------------------------------------------------------------
    // 2. 정확도 (FN-06 완료 조건: 90% 이상, 필드 단위)
    // ------------------------------------------------------------------

    @Test
    fun 필드_정확도_90퍼센트_이상() {
        val results = PAYMENT_SAMPLES.associateWith { compare(it) }
        val total = results.values.sumOf { it.size }
        val correct = results.values.sumOf { m -> m.values.count { same(it.first, it.second) } }
        val rate = correct * 100.0 / total

        println("=== 파싱 정확도: $correct / $total (${"%.1f".format(rate)}%) ===")
        results.forEach { (s, m) ->
            val marks = m.entries.joinToString("  ") { (k, v) -> "$k ${if (same(v.first, v.second)) "O" else "X"}" }
            println("${s.file.padEnd(52)} $marks")
        }
        assertTrue("파싱 정확도 ${"%.1f".format(rate)}% (기준 90%)", rate >= 90.0)
    }

    // ------------------------------------------------------------------
    // 3. 메일 검색 단계 (FN-05): 어떤 메일이 검색에 걸리는지
    //    Gmail 검색(from:/subject:)을 로컬에서 근사: 발신 도메인 포함 + 제목 키워드 포함
    // ------------------------------------------------------------------

    private fun matchedService(f: Fixture): SupportedService? =
        SupportedService.entries.firstOrNull { s ->
            s.senders.any { f.from.contains(it, ignoreCase = true) } &&
                s.subjectKeywords.any { f.subject.contains(it, ignoreCase = true) }
        }

    @Test
    fun 결제_메일은_지원_서비스로_검색됨() {
        val missed = PAYMENT_SAMPLES.filter { matchedService(load(it.file)) == null }
        if (missed.isNotEmpty()) {
            fail(missed.joinToString("\n", "검색에 안 걸리는 결제 메일 ${missed.size}건:\n") {
                val f = load(it.file); "  ${it.file}  (From=${f.from}, Subject=${f.subject})"
            })
        }
    }

    @Test
    fun claude_영수증은_CLAUDE로_검색됨() {
        PAYMENT_SAMPLES.filter { it.file.startsWith("claude__") }.forEach {
            assertTrue(it.file, matchedService(load(it.file)) == SupportedService.CLAUDE)
        }
    }

    // ------------------------------------------------------------------
    // 4. Google Play로 결제한 앱 구독 (구독 = 메일 속 앱, 결제 경로 = Google Play)
    // ------------------------------------------------------------------

    private val playSamples = PAYMENT_SAMPLES.filter { it.file.startsWith("alightmotion__") }

    @Test
    fun googleplay결제_메일은_GOOGLE_PLAY로_검색됨() {
        playSamples.forEach {
            assertEquals(it.file, SupportedService.GOOGLE_PLAY, matchedService(load(it.file)))
        }
    }

    @Test
    fun googleplay결제_메일에서_앱_이름_추출() {
        playSamples.forEach {
            val f = load(it.file)
            assertEquals(it.file, "Alight Motion", GooglePlayMail.appName(f.subject, f.body))
        }
    }

    @Test
    fun googleplay결제_메일은_정기결제로_판정() {
        playSamples.forEach { assertTrue(it.file, GooglePlayMail.isSubscription(load(it.file).body)) }
    }

    @Test
    fun 판매자명은_앱_이름으로_쓰지_않음() {
        playSamples.forEach {
            val f = load(it.file)
            assertNotEquals(it.file, "Splice Video Editor Srl", GooglePlayMail.appName(f.subject, f.body))
        }
    }

    @Test
    fun 결제가_아닌_메일은_검색에서_제외됨() {
        // 구독 시작 환영·취소 안내 메일. 같은 결제의 영수증이 따로 오므로 잡히면 중복/오등록
        NON_PAYMENT_SAMPLES.forEach {
            val f = load(it)
            assertTrue("$it 가 ${matchedService(f)} 로 검색됨 (Subject=${f.subject})", matchedService(f) == null)
        }
    }

    companion object {
        private val M = BillingCycle.MONTHLY
        private val Y = BillingCycle.YEARLY

        val PAYMENT_SAMPLES = listOf(
            // Claude (Stripe 영수증, text/plain) - 월 $20 + VAT 10% = $22.00
            Sample("claude__sample-claude-01.txt", "22.00", "USD", LocalDate.of(2026, 6, 9), M),
            Sample("claude__sample-claude-02.txt", "22.00", "USD", LocalDate.of(2026, 9, 9), M),
            Sample("claude__sample-claude-03.txt", "22.00", "USD", LocalDate.of(2026, 10, 9), M),
            Sample("claude__smaple-claude-04.txt", "22.00", "USD", LocalDate.of(2026, 11, 9), M),

            // TVING (HTML 표). 결제일 = 이용 기간 시작일 ("결제 예정일"은 다음 결제일)
            Sample("tving__TVING_결제완료_2025-10-17.txt", "17000", "KRW", LocalDate.of(2025, 10, 17), M),
            Sample("tving__TVING_결제완료_2026-05-30.txt", "5500", "KRW", LocalDate.of(2026, 5, 30), M),
            // 결제 예정 안내: 결제일 = 예정일
            Sample("tving__TVING_결제예정_2026-05-23.txt", "5500", "KRW", LocalDate.of(2026, 5, 30), M),
            Sample("tving__TVING_결제예정_2026-07-23.txt", "5500", "KRW", LocalDate.of(2026, 7, 30), M),

            // Alight Motion 구독 (Google Play로 결제한 앱 구독, 연간)
            // 구독 서비스 = Alight Motion, 결제 경로 = Google Play, 판매자(Splice Video Editor Srl)는 서비스명 아님
            Sample("alightmotion__GooglePlay_영수증_2023-06-21.txt", "28800", "KRW", LocalDate.of(2023, 6, 21), Y),
            Sample("alightmotion__GooglePlay_영수증_2025-06-21.txt", "28800", "KRW", LocalDate.of(2025, 6, 21), Y),
            Sample("alightmotion__AlightMotion_갱신예정_2026-06-20.txt", "28800", "KRW", LocalDate.of(2026, 6, 20), Y),
        )

        val NON_PAYMENT_SAMPLES = listOf(
            "claude__sample-claude-cancel-01.txt",
            "claude__sample-claude-sub-01.txt",
            "claude__sample-claude-sub-02.txt",
        )
    }
}

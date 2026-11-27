package com.moadok.data.mail

import java.time.LocalDate

class PaymentMailParser(private val reader: MailBodyReader) {

    /** 서비스별 템플릿. 샘플 메일에 맞춰 서비스별 규칙을 추가하기. null을 돌려주면 결제 메일이 아니라서 결과에서 제외 */
    private fun interface Template {
        fun parse(mail: PaymentMail, text: String, receivedDate: LocalDate): ParsedPayment?
    }

    private fun base(mail: PaymentMail, text: String, receivedDate: LocalDate): ParsedPayment {
        val money = PaymentTextExtractor.money(text)
        return ParsedPayment(
            mailId = mail.id,
            service = mail.service,
            amount = money?.amount,
            currency = money?.currency,
            // 본문에서 못 찾으면 메일 수신일을 결제일로 사용
            paymentDate = PaymentTextExtractor.date(text) ?: receivedDate,
            cycle = PaymentTextExtractor.cycle(text),
            paymentMethod = PaymentMethodExtractor.extract(text)
        )
    }

    private val common = Template(::base)

    /** Google Play 결제: 정기 결제 메일만, 구독 이름은 본문의 앱 이름 */
    private val googlePlay = Template { mail, text, receivedDate ->
        if (!GooglePlayMail.isSubscription(text)) return@Template null   // 일회성 앱 구매 영수증
        val parsed = base(mail, text, receivedDate)
        parsed.copy(
            serviceName = GooglePlayMail.appName(mail.subject, text).orEmpty(),
            // "Google Play · VISA 5678". 앞의 "Google Play"로 해지 버튼이 Play 구독 관리로 연결돼요
            paymentMethod = GooglePlayMail.paymentMethod(parsed.paymentMethod)
        )
    }

    // 3주차: 2개만 활성화 (실제 샘플 확보된 서비스로 교체), 4주차: 5개 전부
    private val templates: Map<SupportedService, Template> = mapOf(
        SupportedService.NETFLIX to common,
        SupportedService.CLAUDE to common,
        SupportedService.TVING to common,
        SupportedService.GOOGLE_PLAY to googlePlay,
        // SupportedService.YOUTUBE_PREMIUM to common,
        // SupportedService.DISNEY_PLUS to common,
        // SupportedService.GOOGLE_AI to common,
    )

    suspend fun parse(mails: List<PaymentMail>): List<ParsedPayment> =
        mails.mapNotNull { mail ->
            val template = templates[mail.service]
            val content = if (template != null) runCatching { reader.read(mail.id) }.getOrNull() else null

            if (template == null || content == null) {
                // 템플릿 없음 또는 본문 읽기 실패 → "확인 필요"
                failed(mail)
            } else {
                template.parse(mail, content.text, content.receivedDate)
                // content(본문)는 여기서 버려지고 어디에도 저장되지 않음
            }
        }

    private fun failed(mail: PaymentMail): ParsedPayment {
        val isPlay = mail.service == SupportedService.GOOGLE_PLAY
        return ParsedPayment(
            mail.id, mail.service, null, null, null, null,
            // Play는 본문 없이도 갱신 안내 제목에서 앱 이름을 알 수 있으면 사용
            serviceName = if (isPlay) GooglePlayMail.appName(mail.subject, "").orEmpty() else mail.service.displayName,
            paymentMethod = if (isPlay) GooglePlayMail.PAYMENT_METHOD else null
        )
    }
}

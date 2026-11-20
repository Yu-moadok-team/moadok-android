package com.moadok.data.mail

class PaymentMailParser(private val reader: MailBodyReader) {

    /** 서비스별 템플릿. 샘플 메일에 맞춰 서비스별 규칙을 추가하기. */
    private fun interface Template {
        fun parse(mail: PaymentMail, text: String, receivedDate: java.time.LocalDate): ParsedPayment
    }

    private val common = Template { mail, text, receivedDate ->
        val money = PaymentTextExtractor.money(text)
        ParsedPayment(
            mailId = mail.id,
            service = mail.service,
            amount = money?.amount,
            currency = money?.currency,
            // 본문에서 못 찾으면 메일 수신일을 결제일로 사용
            paymentDate = PaymentTextExtractor.date(text) ?: receivedDate,
            cycle = PaymentTextExtractor.cycle(text)
        )
    }

    // 3주차: 2개만 활성화 (실제 샘플 확보된 서비스로 교체), 4주차: 5개 전부
    private val templates: Map<SupportedService, Template> = mapOf(
        SupportedService.NETFLIX to common,
        SupportedService.CLAUDE to common,
        // SupportedService.YOUTUBE_PREMIUM to common,
        // SupportedService.DISNEY_PLUS to common,
        // SupportedService.GOOGLE_AI to common,
    )

    suspend fun parse(mails: List<PaymentMail>): List<ParsedPayment> =
        mails.map { mail ->
            val template = templates[mail.service]
            val content = if (template != null) runCatching { reader.read(mail.id) }.getOrNull() else null

            if (template == null || content == null) {
                // 템플릿 없음 또는 본문 읽기 실패 → "확인 필요"
                ParsedPayment(mail.id, mail.service, null, null, null, null)
            } else {
                template.parse(mail, content.text, content.receivedDate)
                // content(본문)는 여기서 버려지고 어디에도 저장되지 않음
            }
        }
}
package com.moadok.data.mail

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.google.api.services.gmail.Gmail
import java.io.IOException
import android.util.Log

class PaymentMailSearcher(private val authManager: MailAuthManager) {

    /** 최근 12개월 (D-03) 기준 시작일. Gmail 형식: yyyy/MM/dd */
    private fun afterDate(): String {
        val cal = Calendar.getInstance().apply { add(Calendar.MONTH, -SEARCH_MONTHS) }
        return SimpleDateFormat("yyyy/MM/dd", Locale.US).format(cal.time)
    }

    /** 5개 서비스 전체 검색. 연동 해제 상태면 빈 맵 */
    suspend fun searchAll(maxPerService: Int = 50): Map<SupportedService, List<PaymentMail>> =
        withContext(Dispatchers.IO) {
            val gmail = authManager.buildGmail() ?: return@withContext emptyMap()
            val after = afterDate()

            SupportedService.entries.associateWith { service ->
                searchOne(gmail, service, after, maxPerService)
            }
        }

    suspend fun search(): PaymentMailResult = withContext(Dispatchers.IO) {
        if (authManager.buildGmail() == null) return@withContext PaymentMailResult.NotLinked
        try {
            val all = searchAll().values.flatten()
            if (all.isEmpty()) PaymentMailResult.Empty else PaymentMailResult.Success(all)
        } catch (e: IOException) {
            Log.e("MailSearch", "검색 실패", e)
            PaymentMailResult.NetworkError
        }
    }

    private fun searchOne(
        gmail: Gmail,
        service: SupportedService,
        after: String,
        max: Int
    ): List<PaymentMail> {
        val result = mutableListOf<PaymentMail>()
        var pageToken: String? = null

        do {
            val response = gmail.users().messages().list("me")
                .setQ(service.buildQuery(after))
                .setMaxResults(max.toLong())
                .setPageToken(pageToken)
                .execute()

            for (msg in response.messages.orEmpty()) {
                if (result.size >= max) return result

                // 본문은 읽지 않고 헤더(발신자·제목·날짜)만 가져옴
                val detail = gmail.users().messages().get("me", msg.id)
                    .setFormat("metadata")
                    .setMetadataHeaders(listOf("From", "Subject", "Date"))
                    .execute()
                val headers = detail.payload?.headers.orEmpty().associate { it.name to it.value }

                result += PaymentMail(
                    id = msg.id,
                    service = service,
                    sender = headers["From"].orEmpty(),
                    subject = headers["Subject"].orEmpty(),
                    date = headers["Date"].orEmpty()
                )
            }
            pageToken = response.nextPageToken
        } while (pageToken != null && result.size < max)

        return result
    }

    companion object {
        const val SEARCH_MONTHS = 12
    }
}
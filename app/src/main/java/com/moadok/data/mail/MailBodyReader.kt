package com.moadok.data.mail

import androidx.core.text.HtmlCompat
import com.google.api.services.gmail.model.MessagePart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MailBodyReader(private val authManager: MailAuthManager) {

    data class MailContent(val text: String, val receivedDate: LocalDate)

    suspend fun read(mailId: String): MailContent? = withContext(Dispatchers.IO) {
        val gmail = authManager.buildGmail() ?: return@withContext null
        val msg = gmail.users().messages().get("me", mailId).setFormat("full").execute()

        val date = Instant.ofEpochMilli(msg.internalDate)
            .atZone(ZoneId.systemDefault()).toLocalDate()

        MailContent(extractText(msg.payload), date)
    }

    /** text/plain 우선, 없으면 text/html을 일반 텍스트로 변환 */
    private fun extractText(payload: MessagePart?): String {
        val plain = findPart(payload, "text/plain")
        if (!plain.isNullOrBlank()) return plain
        val html = findPart(payload, "text/html") ?: return ""
        return HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
    }

    private fun findPart(part: MessagePart?, mimeType: String): String? {
        if (part == null) return null
        val data = part.body?.decodeData()
        if (part.mimeType == mimeType && data != null) return String(data, Charsets.UTF_8)
        for (child in part.parts.orEmpty()) {
            findPart(child, mimeType)?.let { return it }
        }
        return null
    }
}
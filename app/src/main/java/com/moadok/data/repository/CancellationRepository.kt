package com.moadok.data.repository

import com.moadok.data.model.Subscription
import java.net.URI
import java.util.Locale

sealed interface CancellationResult {
    data class Ready(val url: String, val isHelpPage: Boolean = false) : CancellationResult
    data object NotAvailable : CancellationResult
    data class Failure(val message: String) : CancellationResult
}

interface CancellationRepository {
    suspend fun findDestination(subscription: Subscription): CancellationResult
}

/** Shared by the UI and remote adapter: never hand untrusted intent/file/javascript URLs to Android. */
object CancellationPolicy {
    const val PLAY_SUBSCRIPTIONS = "https://play.google.com/store/account/subscriptions"

    fun isGooglePlay(subscription: Subscription): Boolean {
        val method = subscription.paymentMethod.orEmpty().lowercase(Locale.ROOT).replace(Regex("[\\s_-]"), "")
        return listOf("googleplay", "구글플레이", "플레이스토어").any { it in method }
    }

    fun safeUrl(url: String): String? = runCatching {
        val uri = URI(url)
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (uri.scheme != "https" || uri.userInfo != null || (uri.port != -1 && uri.port != 443) ||
            !host.contains('.') || host.endsWith(".local") || host.endsWith(".localhost") ||
            host.matches(Regex("[0-9.]+"))) null else uri.toASCIIString()
    }.getOrNull()
}

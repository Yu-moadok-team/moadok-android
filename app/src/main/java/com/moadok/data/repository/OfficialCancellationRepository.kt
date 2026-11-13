package com.moadok.data.repository

import com.moadok.data.model.Subscription
import java.util.Locale

/** Offline fallback for the existing mock build. Source pages are listed in FE1_PATCH_GUIDE.md. */
class OfficialCancellationRepository : CancellationRepository {
    override suspend fun findDestination(subscription: Subscription): CancellationResult {
        if (CancellationPolicy.isGooglePlay(subscription)) return CancellationResult.Ready(CancellationPolicy.PLAY_SUBSCRIPTIONS)
        val name = subscription.serviceName.lowercase(Locale.ROOT).replace(Regex("[\\s_-]"), "")
        val url = when (name) {
            "netflix", "넷플릭스" -> "https://help.netflix.com/ko/node/407"
            "youtubepremium", "youtubemusic", "youtubemusicpremium", "유튜브프리미엄" -> "https://support.google.com/youtube/answer/6308278?hl=ko"
            "disney+", "disneyplus", "디즈니+", "디즈니플러스" -> "https://help.disneyplus.com/article/disneyplus-cancel"
            "claude", "claudepro", "claudemax", "클로드" -> "https://support.claude.com/en/articles/8325617-how-do-i-cancel-my-paid-claude-subscription"
            "googleai", "googleaipro", "googleaiultra", "googleone", "구글ai" -> "https://support.google.com/googleone/answer/9056360?hl=ko"
            else -> return CancellationResult.NotAvailable
        }
        return CancellationResult.Ready(url, isHelpPage = true)
    }
}

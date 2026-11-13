package com.moadok.data.repository

import com.moadok.data.model.Subscription
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlinx.coroutines.runBlocking

class CancellationPolicyTest {
    private fun sub(method: String?) = Subscription(id = "1", serviceName = "테스트", amount = 1000,
        nextPaymentDate = LocalDate.of(2026, 11, 20), paymentMethod = method)

    @Test fun acceptsOrdinaryHttpsUrl() {
        assertEquals("https://example.com/cancel?plan=1", CancellationPolicy.safeUrl("https://example.com/cancel?plan=1"))
    }
    @Test fun rejectsNonHttpsAndIntentSchemes() {
        listOf("http://example.com", "javascript:alert(1)", "file:///data/data", "intent://example.com").forEach {
            assertNull(CancellationPolicy.safeUrl(it))
        }
    }
    @Test fun rejectsCredentialsMalformedUrlsAndLocalAddresses() {
        listOf("https://user:password@example.com", "https://localhost", "https://127.0.0.1", "https://example.local", "https://example.com:8080", "not a URL").forEach {
            assertNull(CancellationPolicy.safeUrl(it))
        }
    }
    @Test fun detectsGooglePlayWithSpacingAndKoreanLabels() {
        listOf("Google Play", "google-play", "구글 플레이", "플레이스토어").forEach { assertTrue(CancellationPolicy.isGooglePlay(sub(it))) }
    }
    @Test fun ordinaryCardAndAppleAreNotGooglePlay() {
        listOf(null, "신한카드 1234", "App Store", "Google Pay").forEach { assertFalse(CancellationPolicy.isGooglePlay(sub(it))) }
    }
    @Test fun fiveSupportedServicesHaveSafeOfficialFallbacks() = runBlocking {
        val repository = OfficialCancellationRepository()
        listOf("Netflix", "YouTube Premium", "Disney+", "Claude Pro", "Google AI Pro").forEach { name ->
            val result = repository.findDestination(sub(null).copy(serviceName = name))
            assertTrue(result is CancellationResult.Ready)
            assertNotNull(CancellationPolicy.safeUrl((result as CancellationResult.Ready).url))
            assertTrue(result.isHelpPage)
        }
    }
    @Test fun unknownServiceHasNoInventedCancellationUrl() = runBlocking {
        assertEquals(CancellationResult.NotAvailable, OfficialCancellationRepository().findDestination(sub(null)))
    }
    @Test fun googlePlayTakesPriorityEvenForUnknownServices() = runBlocking {
        assertEquals(CancellationResult.Ready(CancellationPolicy.PLAY_SUBSCRIPTIONS),
            OfficialCancellationRepository().findDestination(sub("Google Play")))
    }
    @Test fun supportedKoreanAliasIsResolved() = runBlocking {
        val result = OfficialCancellationRepository().findDestination(sub(null).copy(serviceName = "넷플릭스"))
        assertEquals("https://help.netflix.com/ko/node/407", (result as CancellationResult.Ready).url)
    }
}

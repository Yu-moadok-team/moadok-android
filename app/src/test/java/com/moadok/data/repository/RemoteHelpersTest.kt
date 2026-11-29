package com.moadok.data.repository

import com.moadok.data.remote.ApiClient
import com.moadok.data.repository.remote.RemoteAuthRepository
import com.moadok.data.repository.remote.RemoteCancellationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteHelpersTest {

    @Test
    fun serviceCodeUsesSupportedServiceCodeOrRawName() {
        assertEquals("DISNEY_PLUS", RemoteCancellationRepository.serviceCodeOf("Disney+"))
        assertEquals("YOUTUBE_PREMIUM", RemoteCancellationRepository.serviceCodeOf(" youtube premium "))
        // 미지원 서비스·한글 이름은 서버 normalize 에 맡김
        assertEquals("넷플릭스", RemoteCancellationRepository.serviceCodeOf("넷플릭스"))
        assertEquals("UNKNOWN", RemoteCancellationRepository.serviceCodeOf("  "))
    }

    @Test
    fun imageIdIsLastPathSegment() {
        assertEquals(
            "3f2b0c1e-0000-4000-8000-000000000001",
            RemoteAuthRepository.imageIdOf("/api/images/3f2b0c1e-0000-4000-8000-000000000001")
        )
        assertNull(RemoteAuthRepository.imageIdOf(null))
    }

    @Test
    fun absoluteUrlJoinsServerPath() {
        assertEquals("http://10.0.2.2:8080/api/images/abc", ApiClient.absoluteUrl("/api/images/abc"))
        assertEquals("https://upload.wikimedia.org/x.png", ApiClient.absoluteUrl("https://upload.wikimedia.org/x.png"))
        assertNull(ApiClient.absoluteUrl(""))
    }
}

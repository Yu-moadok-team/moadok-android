package com.moadok.data.repository

import com.moadok.data.repository.remote.RemoteCancellationRepository
import org.junit.Assert.assertEquals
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
}

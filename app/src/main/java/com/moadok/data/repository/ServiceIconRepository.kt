package com.moadok.data.repository

import com.moadok.data.remote.MoadokApi
import kotlinx.coroutines.CancellationException

/** FN-23 아이콘 후보. verified=true 면 지원 서비스의 확인된 아이콘이라 자동으로 선택해도 됨 */
data class ServiceIcon(val imageUrl: String, val sourceUrl: String, val verified: Boolean)

interface ServiceIconRepository {
    /** 이름으로 아이콘 후보 검색. 실패·서버 미연동이면 빈 목록 */
    suspend fun search(serviceName: String): List<ServiceIcon>
}

object NoServiceIconRepository : ServiceIconRepository {
    override suspend fun search(serviceName: String): List<ServiceIcon> = emptyList()
}

class RemoteServiceIconRepository(private val api: MoadokApi) : ServiceIconRepository {
    override suspend fun search(serviceName: String): List<ServiceIcon> {
        val name = serviceName.trim()
        // 서버 검증 조건: 1~30자, 글자나 숫자 포함
        if (name.isEmpty() || name.length > 30 || name.none { it.isLetterOrDigit() }) return emptyList()
        return try {
            api.serviceIcons(name)
                .filter { it.imageUrl.startsWith("https://") }
                .map { ServiceIcon(it.imageUrl, it.sourceUrl, it.verified == true) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }
}

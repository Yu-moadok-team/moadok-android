package com.moadok.data.repository

import com.moadok.data.remote.ApiClient
import com.moadok.data.remote.MoadokApi
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** FN-23 아이콘 후보. verified=true 면 지원 서비스의 확인된 아이콘이라 자동으로 선택해도 됨 */
data class ServiceIcon(val imageUrl: String, val sourceUrl: String, val verified: Boolean)

interface ServiceIconRepository {
    /** 이름으로 아이콘 후보 검색. 실패·서버 미연동이면 빈 목록 */
    suspend fun search(serviceName: String): List<ServiceIcon>

    /**
     * FN-23 직접 이미지 추가: 정사각형 JPEG 를 서버에 올리고 구독에 저장할 아이콘 주소("/api/images/{id}")를 돌려줌.
     * 서버 주소가 바뀌어도 쓸 수 있게 상대 경로로 저장하고, 화면에서 [iconImageUrl]로 전체 주소로 바꿈
     */
    suspend fun upload(jpeg: ByteArray): Result<String>
}

object NoServiceIconRepository : ServiceIconRepository {
    override suspend fun search(serviceName: String): List<ServiceIcon> = emptyList()
    override suspend fun upload(jpeg: ByteArray): Result<String> =
        Result.failure(IllegalStateException("서버에 연결되지 않아 이미지를 올릴 수 없어요"))
}

/** 업로드한 아이콘 경로 접두사. 이 경로만 우리 서버(http 개발 서버 포함)에서 불러옴 */
const val UPLOADED_ICON_PREFIX = "/api/images/"

/**
 * 아이콘 주소 → 실제로 불러올 주소. https 외부 이미지 또는 우리 서버에 올린 이미지만 허용하고 나머지는 null(첫 글자 아바타).
 * 서버에 저장되는 iconUrl 은 다른 클라이언트가 보낸 임의 문자열일 수 있어 http·file 등은 막음
 */
fun iconImageUrl(iconUrl: String?): String? = when {
    iconUrl == null -> null
    iconUrl.startsWith("https://") -> iconUrl
    iconUrl.startsWith(UPLOADED_ICON_PREFIX) && !iconUrl.contains("..") -> ApiClient.absoluteUrl(iconUrl)
    else -> null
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

    override suspend fun upload(jpeg: ByteArray): Result<String> = try {
        val part = MultipartBody.Part.createFormData("file", "icon.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
        Result.success(UPLOADED_ICON_PREFIX + api.uploadImage(part).id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

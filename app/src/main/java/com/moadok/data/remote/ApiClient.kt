package com.moadok.data.remote

import com.google.gson.Gson
import com.moadok.data.session.SessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException

object ApiClient {

    /** 에뮬레이터 → PC 서버. 실기기는 "http://<PC 내부 IP>:8080/" 로 바꾸고 network_security_config 에도 추가 */
    const val BASE_URL = "http://10.0.2.2:8080/"

    private const val RETRIED_HEADER = "X-Moadok-Retried"

    fun create(session: SessionManager): MoadokApi {
        // 모든 요청에 액세스 토큰을 붙임
        val addToken = Interceptor { chain ->
            val token = session.accessToken()
            val request = if (token == null) chain.request()
            else chain.request().newBuilder().header("Authorization", "Bearer $token").build()
            chain.proceed(request)
        }

        // 401(토큰 만료)이면 리프레시 토큰으로 새 토큰을 받아 한 번만 다시 시도.
        // 재발급 호출은 토큰을 붙이지 않는 별도 클라이언트로 보냄
        val plainApi = retrofit(OkHttpClient()).create(MoadokApi::class.java)
        val refreshOn401 = Authenticator { _, response ->
            if (response.request.header(RETRIED_HEADER) != null) return@Authenticator null
            val refresh = session.refreshToken() ?: return@Authenticator null
            val renewed = runCatching { runBlocking { plainApi.refresh(RefreshRequest(refresh)) } }.getOrNull()
            if (renewed == null) {
                session.clear()
                return@Authenticator null
            }
            session.saveTokens(renewed.accessToken, renewed.refreshToken)
            response.request.newBuilder()
                .header("Authorization", "Bearer ${renewed.accessToken}")
                .header(RETRIED_HEADER, "1")
                .build()
        }

        // 통신 내용을 Logcat 에 출력 (태그: okhttp). 시연 후에는 NONE 으로 — 토큰이 로그에 찍힘
        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }

        val client = OkHttpClient.Builder()
            .addInterceptor(addToken)
            .authenticator(refreshOn401)
            .addInterceptor(logging)
            .build()
        return retrofit(client).create(MoadokApi::class.java)
    }

    private fun retrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    /** 서버가 주는 상대 경로("/api/images/…")를 이미지 로딩용 전체 주소로 바꿈 */
    fun absoluteUrl(path: String?): String? = when {
        path.isNullOrBlank() -> null
        path.startsWith("http://") || path.startsWith("https://") -> path
        else -> BASE_URL.trimEnd('/') + "/" + path.trimStart('/')
    }

    /** 서버 에러 응답에서 화면에 보여줄 문구를 꺼냄 */
    fun errorMessage(e: Throwable): String {
        if (e is IOException) return "서버에 연결할 수 없어요. 서버가 켜져 있는지 확인해 주세요"
        val body = (e as? HttpException)?.response()?.errorBody()?.string()
            ?: return "요청에 실패했어요"
        val error = runCatching { Gson().fromJson(body, ErrorDto::class.java) }.getOrNull()
        return error?.errors?.firstOrNull()?.reason ?: error?.message ?: "요청에 실패했어요"
    }
}

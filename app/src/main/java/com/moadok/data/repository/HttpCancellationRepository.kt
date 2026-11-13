package com.moadok.data.repository

import com.moadok.data.model.Subscription
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.ByteArrayOutputStream

/**
 * Optional BE adapter. No endpoint is guessed. Supply the team's actual endpointFor and parser
 * in AppContainer once the API contract is available. Default parser expects {"url": "https://..."}.
 * requestHeaders must provide real auth headers; mock session values must not be sent to a server.
 */
class HttpCancellationRepository(
    private val endpointFor: (Subscription) -> String,
    private val requestHeaders: () -> Map<String, String> = { emptyMap() },
    private val parseUrl: (String) -> String? = { body ->
        JSONObject(body).optString("url").takeIf { it.isNotBlank() && it != "null" }
    }
) : CancellationRepository {
    override suspend fun findDestination(subscription: Subscription): CancellationResult {
        if (CancellationPolicy.isGooglePlay(subscription)) return CancellationResult.Ready(CancellationPolicy.PLAY_SUBSCRIPTIONS)
        return withContext(Dispatchers.IO) {
            try {
                val endpoint = CancellationPolicy.safeUrl(endpointFor(subscription))
                    ?: return@withContext CancellationResult.Failure("해지 안내 주소 설정을 확인해 주세요")
                val connection = URL(endpoint).openConnection() as HttpURLConnection
                try {
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 10_000
                    connection.instanceFollowRedirects = false
                    connection.setRequestProperty("Accept", "application/json")
                    requestHeaders().forEach { (key, value) -> connection.setRequestProperty(key, value) }
                    when (connection.responseCode) {
                        204, 404 -> CancellationResult.NotAvailable
                        401, 403 -> CancellationResult.Failure("다시 로그인한 뒤 시도해 주세요")
                        in 200..299 -> {
                            // InputStream.readNBytes is not available on every minSdk 26 device.
                            val bytes = connection.inputStream.use { input ->
                                val output = ByteArrayOutputStream()
                                val buffer = ByteArray(4096)
                                while (output.size() <= 65_536) {
                                    val read = input.read(buffer, 0, minOf(buffer.size, 65_537 - output.size()))
                                    if (read < 0) break
                                    output.write(buffer, 0, read)
                                }
                                output.toByteArray()
                            }
                            if (bytes.size > 65_536) return@withContext CancellationResult.Failure("해지 안내를 불러오지 못했어요. 다시 시도해 주세요")
                            val url = parseUrl(bytes.toString(Charsets.UTF_8))
                            if (url == null) CancellationResult.NotAvailable
                            else CancellationPolicy.safeUrl(url)?.let { CancellationResult.Ready(it) }
                                ?: CancellationResult.Failure("올바른 해지 안내 주소가 아니에요")
                        }
                        else -> CancellationResult.Failure("해지 안내를 불러오지 못했어요. 다시 시도해 주세요")
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (_: Exception) {
                CancellationResult.Failure("해지 안내를 불러오지 못했어요. 네트워크 연결을 확인하고 다시 시도해 주세요")
            }
        }
    }
}

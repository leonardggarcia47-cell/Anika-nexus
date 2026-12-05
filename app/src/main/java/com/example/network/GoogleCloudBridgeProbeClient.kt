package com.example.network

import com.example.domain.GoogleBackendToolsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class CloudBridgeProbeResult(
    val url: String,
    val method: String,
    val statusCode: Int,
    val isSuccessful: Boolean,
    val latencyMs: Long,
    val attachedBearerAuth: Boolean,
    val attachedAppCheckHeader: Boolean,
    val responseHeadersSummary: String,
    val responseBodyPreview: String
)

class FirebaseGatewayAuthInterceptor(
    private val idTokenProvider: () -> String?,
    private val appCheckTokenProvider: () -> String?
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val builder = chain.request().newBuilder()
            .header("Accept", "application/json")
        idTokenProvider()?.takeIf { it.isNotBlank() }?.let { token ->
            builder.header("Authorization", "Bearer $token")
        }
        appCheckTokenProvider()?.takeIf { it.isNotBlank() }?.let { appCheck ->
            builder.header("X-Firebase-AppCheck", appCheck)
        }
        return chain.proceed(builder.build())
    }
}

class GoogleCloudBridgeProbeClient {

    suspend fun probeGateway(
        rawUrl: String,
        method: String,
        jsonBody: String,
        idToken: String?,
        appCheckToken: String?
    ): Result<CloudBridgeProbeResult> = withContext(Dispatchers.IO) {
        val validUrlRes = GoogleBackendToolsEngine.validateCloudRunGatewayUrl(rawUrl)
        if (validUrlRes.isFailure) {
            return@withContext Result.failure(validUrlRes.exceptionOrNull()!!)
        }
        val targetUrl = validUrlRes.getOrThrow()

        val hasBearer = !idToken.isNullOrBlank()
        val hasAppCheck = !appCheckToken.isNullOrBlank()

        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(
                FirebaseGatewayAuthInterceptor(
                    idTokenProvider = { idToken },
                    appCheckTokenProvider = { appCheckToken }
                )
            )
            .build()

        val normalizedMethod = if (method.equals("POST", ignoreCase = true)) "POST" else "GET"
        val requestBuilder = Request.Builder().url(targetUrl)
        if (normalizedMethod == "POST") {
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val payload = jsonBody.ifBlank { "{}" }.toRequestBody(mediaType)
            requestBuilder.post(payload)
        } else {
            requestBuilder.get()
        }

        val startMs = System.currentTimeMillis()
        runCatching {
            client.newCall(requestBuilder.build()).execute().use { response ->
                val elapsed = System.currentTimeMillis() - startMs
                val bodyText = response.body?.string().orEmpty()
                val headersText = response.headers.joinToString("\n") { (k, v) -> "$k: $v" }
                    .ifBlank { "<no headers>" }
                CloudBridgeProbeResult(
                    url = targetUrl,
                    method = normalizedMethod,
                    statusCode = response.code,
                    isSuccessful = response.isSuccessful,
                    latencyMs = elapsed,
                    attachedBearerAuth = hasBearer,
                    attachedAppCheckHeader = hasAppCheck,
                    responseHeadersSummary = headersText.take(1200),
                    responseBodyPreview = bodyText.ifBlank { "<empty body>" }.take(2000)
                )
            }
        }
    }
}

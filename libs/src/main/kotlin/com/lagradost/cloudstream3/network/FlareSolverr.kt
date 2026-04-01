package com.lagradost.cloudstream3.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okio.Buffer
import java.io.IOException

// ---------------------------------------------------------------------------
// FlareSolverr request / response models
// ---------------------------------------------------------------------------

@Serializable
private data class SolverRequest(
    val cmd: String,
    val url: String,
    val maxTimeout: Int,
    val session: String? = null,
    val headers: List<HeaderEntry>? = null,
    val postData: String? = null,
)

@Serializable
private data class HeaderEntry(val name: String, val value: String)

@Serializable
private data class SolverResponse(
    val status: String,
    val message: String = "",
    val solution: Solution? = null,
)

@Serializable
private data class Solution(
    val url: String = "",
    val status: Int = 200,
    val headers: List<HeaderEntry> = emptyList(),
    val response: String = "",
    val cookies: List<Cookie> = emptyList(),
    @SerialName("userAgent") val userAgent: String = "",
)

@Serializable
private data class Cookie(
    val name: String,
    val value: String,
    val domain: String = "",
    val path: String = "/",
    val expires: Double = -1.0,
    val httpOnly: Boolean = false,
    val secure: Boolean = false,
    val sameSite: String = "Lax",
)

// ---------------------------------------------------------------------------
// Interceptor
// ---------------------------------------------------------------------------

/**
 * OkHttp interceptor that routes requests through FlareSolverr
 * to bypass Cloudflare bot protection (JS challenges, CAPTCHAs).
 *
 * FlareSolverr must be running locally or on a reachable host.
 * Default: http://localhost:8191
 *
 * Usage:
 *   val client = OkHttpClient.Builder()
 *       .addInterceptor(FlareSolverrInterceptor())
 *       .build()
 *
 * @param flareSolverrUrl    Base URL of the FlareSolverr instance
 * @param sessionId          Optional persistent session ID (reuses browser cookies/state)
 * @param maxTimeout         Max wait time in ms for FlareSolverr to solve the challenge
 * @param bypassOnlyOnBlock  If true, only route through FlareSolverr on 403/503 responses;
 *                           if false, always proxy through FlareSolverr
 */
open class FlareSolverrInterceptor(
    private val flareSolverrUrl: String = "http://localhost:8191",
    private val sessionId: String? = null,
    private val maxTimeout: Int = 60000,
    private val bypassOnlyOnBlock: Boolean = true,
) : Interceptor {

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    // Separate client to avoid infinite recursion when the interceptor
    // calls FlareSolverr — this client has no interceptors attached.
    private val solverClient = OkHttpClient()

    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()

        if (bypassOnlyOnBlock) {
            val originalResponse = chain.proceed(originalRequest)
            if (originalResponse.code !in CLOUDFLARE_BLOCK_CODES) return originalResponse
            originalResponse.close()
        }

        return try {
            solveWithFlareSolverr(originalRequest)
        } catch (e: IOException) {
            chain.proceed(originalRequest) // FlareSolverr unreachable or failed, proceed normally
        }
    }

    @Throws(IOException::class)
    private fun solveWithFlareSolverr(request: Request): Response {
        val method = request.method.lowercase()
        if (method !in SUPPORTED_METHODS) {
            throw IOException("FlareSolverrInterceptor: unsupported method '$method'")
        }

        // --- Build request payload ---
        val forwardedHeaders = request.headers
            .filter { (name, _) -> name.lowercase() != "host" }
            .map { (name, value) -> HeaderEntry(name, value) }
            .takeIf { it.isNotEmpty() }

        val postData = if (method == "post") {
            request.body?.let { body ->
                val buffer = Buffer()
                body.writeTo(buffer)
                buffer.readUtf8()
            }
        } else null

        val payload = SolverRequest(
            cmd = "request.$method",
            url = request.url.toString(),
            maxTimeout = maxTimeout,
            session = sessionId,
            headers = forwardedHeaders,
            postData = postData,
        )

        // --- Call FlareSolverr ---
        val solverRequest = Request.Builder()
            .url("$flareSolverrUrl/v1")
            .post(json.encodeToString(payload).toRequestBody(jsonMediaType))
            .build()

        val rawResponse = solverClient.newCall(solverRequest).execute()
        val rawBody = rawResponse.body?.string()
            ?: throw IOException("FlareSolverrInterceptor: empty response from FlareSolverr")

        if (!rawResponse.isSuccessful) {
            throw IOException(
                "FlareSolverrInterceptor: solver returned HTTP ${rawResponse.code} — $rawBody"
            )
        }

        // --- Deserialize response ---
        val solverResponse = runCatching { json.decodeFromString<SolverResponse>(rawBody) }
            .getOrElse { throw IOException("FlareSolverrInterceptor: failed to parse response — $rawBody", it) }

        if (solverResponse.status != "ok") {
            throw IOException(
                "FlareSolverrInterceptor: solver status '${solverResponse.status}' — ${solverResponse.message}"
            )
        }

        val solution = solverResponse.solution
            ?: throw IOException("FlareSolverrInterceptor: response missing 'solution' field")

        // --- Reconstruct OkHttp Response ---
        val headersBuilder = Headers.Builder()
        solution.headers.forEach { (name, value) ->
            runCatching { headersBuilder.add(name, value) }
        }
        solution.cookies.forEach { cookie ->
            val cookieStr = buildString {
                append("${cookie.name}=${cookie.value}")
                if (cookie.domain.isNotBlank()) append("; Domain=${cookie.domain}")
                if (cookie.path.isNotBlank()) append("; Path=${cookie.path}")
                if (cookie.secure) append("; Secure")
                if (cookie.httpOnly) append("; HttpOnly")
            }
            runCatching { headersBuilder.add("Set-Cookie", cookieStr) }
        }

        val responseMediaType = headersBuilder.build()["content-type"]
            ?.toMediaType()
            ?: "text/html; charset=utf-8".toMediaType()

        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(solution.status)
            .message(HTTP_STATUS_MESSAGES[solution.status] ?: "Unknown")
            .headers(headersBuilder.build())
            .body(ResponseBody.Companion.create(responseMediaType, solution.response.toByteArray()))
            .build()
    }

    companion object {
        private val CLOUDFLARE_BLOCK_CODES = setOf(403, 503)
        private val SUPPORTED_METHODS = setOf("get", "post")
        private val HTTP_STATUS_MESSAGES = mapOf(
            200 to "OK", 201 to "Created", 204 to "No Content",
            301 to "Moved Permanently", 302 to "Found",
            400 to "Bad Request", 401 to "Unauthorized", 403 to "Forbidden",
            404 to "Not Found", 500 to "Internal Server Error", 503 to "Service Unavailable",
        )
    }
}
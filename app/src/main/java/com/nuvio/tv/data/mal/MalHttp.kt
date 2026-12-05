package com.nuvio.tv.data.mal

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class MalHttpResponse(val status: Int, val body: String)

/** The one network seam of the MyAnimeList code, so tests can answer requests without a server. */
interface MalHttp {
    @Throws(IOException::class)
    suspend fun request(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        formBody: String? = null
    ): MalHttpResponse
}

class OkHttpMalHttp(private val client: OkHttpClient) : MalHttp {
    override suspend fun request(
        method: String,
        url: String,
        headers: Map<String, String>,
        formBody: String?
    ): MalHttpResponse = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url)
        headers.forEach { (name, value) -> builder.header(name, value) }
        val body = formBody?.toRequestBody(FORM_MEDIA_TYPE)
        builder.method(method, body ?: if (method == "GET") null else "".toRequestBody(FORM_MEDIA_TYPE))
        client.newCall(builder.build()).execute().use { response ->
            MalHttpResponse(response.code, response.body?.string().orEmpty())
        }
    }

    private companion object {
        val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded".toMediaType()
    }
}

data class MalConfig(val clientId: String, val redirectUri: String = MAL_REDIRECT_URI) {
    val isConfigured: Boolean get() = clientId.isNotBlank()
}

const val MAL_REDIRECT_URI = "http://localhost/callback"

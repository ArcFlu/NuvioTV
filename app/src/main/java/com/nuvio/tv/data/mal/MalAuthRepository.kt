package com.nuvio.tv.data.mal

import android.util.Log
import com.nuvio.tv.core.profile.ProfileManager
import java.net.URLEncoder
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val MAL_AUTHORIZE_URL = "https://myanimelist.net/v1/oauth2/authorize"
private const val MAL_TOKEN_URL = "https://myanimelist.net/v1/oauth2/token"
internal const val MAL_API_BASE = "https://api.myanimelist.net/v2"
private const val PENDING_MAX_AGE_MS = 10 * 60 * 1000L
private const val REFRESH_SKEW_MS = 60 * 1000L
private const val LOG_TAG = "MalAuth"
private const val PKCE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

@Serializable
internal data class MalAuthState(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtMillis: Long = 0L,
    val username: String? = null,
    val pendingVerifier: String? = null,
    val pendingState: String? = null,
    val pendingStartedAtMillis: Long = 0L
) {
    val isAuthenticated: Boolean
        get() = !accessToken.isNullOrBlank() && !refreshToken.isNullOrBlank()
}

data class MalAuthUiState(
    val credentialsConfigured: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isAwaitingCallback: Boolean = false,
    val username: String? = null,
    val errorMessage: String? = null
)

sealed interface MalSignInResult {
    data object Success : MalSignInResult
    data class Failure(val reason: String) : MalSignInResult
}

@Serializable
private data class MalTokenResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null
)

@Serializable
private data class MalUserResponse(val name: String? = null)

internal sealed interface MalCallback {
    data class Code(val code: String) : MalCallback
    data class Failure(val reason: String) : MalCallback
}

private fun String.urlEncoded(): String = URLEncoder.encode(this, "UTF-8")

/** MAL only supports the "plain" PKCE method, so the challenge equals the verifier. */
internal fun buildMalAuthorizeUrl(clientId: String, redirectUri: String, verifier: String, state: String): String =
    "$MAL_AUTHORIZE_URL?response_type=code" +
        "&client_id=${clientId.urlEncoded()}" +
        "&code_challenge=${verifier.urlEncoded()}" +
        "&code_challenge_method=plain" +
        "&state=${state.urlEncoded()}" +
        "&redirect_uri=${redirectUri.urlEncoded()}"

/** Reads the address the browser was sent to after the user clicked Allow. */
internal fun parseMalCallback(pasted: String, expectedState: String?): MalCallback {
    val trimmed = pasted.trim()
    val url = (if (trimmed.contains("://")) trimmed else "http://$trimmed").toHttpUrlOrNull()
        ?: return MalCallback.Failure("That is not a valid address")
    url.queryParameter("error")?.let { return MalCallback.Failure(it) }
    val code = url.queryParameter("code")?.takeIf { it.isNotBlank() }
        ?: return MalCallback.Failure("The address has no authorization code")
    if (expectedState.isNullOrBlank() || url.queryParameter("state") != expectedState) {
        return MalCallback.Failure("Sign-in state mismatch; start again")
    }
    return MalCallback.Code(code)
}

internal enum class MalTokenResponseAction { ACCEPT, INVALIDATE, TRANSIENT_FAILURE }

/** A 400/401 on refresh means the refresh token is dead; anything else keeps credentials. */
internal fun malTokenResponseAction(status: Int): MalTokenResponseAction = when (status) {
    in 200..299 -> MalTokenResponseAction.ACCEPT
    400, 401 -> MalTokenResponseAction.INVALIDATE
    else -> MalTokenResponseAction.TRANSIENT_FAILURE
}

private fun randomPkceString(length: Int, random: SecureRandom): String =
    buildString(length) { repeat(length) { append(PKCE_ALPHABET[random.nextInt(PKCE_ALPHABET.length)]) } }

@Singleton
class MalAuthRepository(
    private val http: MalHttp,
    private val config: MalConfig,
    private val storage: MalAuthStorage,
    private val activeProfileId: StateFlow<Int>,
    private val nowEpochMs: () -> Long = System::currentTimeMillis
) {
    @Inject
    constructor(
        http: MalHttp,
        config: MalConfig,
        storage: MalAuthStorage,
        profiles: ProfileManager
    ) : this(http, config, storage, profiles.activeProfileId, System::currentTimeMillis)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val refreshMutex = Mutex()
    private val random = SecureRandom()
    private val lock = Any()
    private var loadedProfileId = -1
    private var authState = MalAuthState()
    private var lastError: String? = null

    private val _uiState = MutableStateFlow(MalAuthUiState(credentialsConfigured = config.isConfigured))
    val uiState: StateFlow<MalAuthUiState> = _uiState.asStateFlow()

    /** Epoch millis when the pending sign-in stops being accepted, or null when none is open. */
    val pendingExpiresAtMillis: Long?
        get() = synchronized(lock) {
            authState.takeIf { it.pendingVerifier != null }?.let { it.pendingStartedAtMillis + PENDING_MAX_AGE_MS }
        }

    init {
        synchronized(lock) { ensureLoaded() }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            activeProfileId.collect { synchronized(lock) { loadFromDisk(it) } }
        }
    }

    fun hasRequiredCredentials(): Boolean = config.isConfigured

    /** Starts sign-in and returns the address to open on a phone, or null when unconfigured. */
    fun startSignIn(): String? = synchronized(lock) {
        ensureLoaded()
        if (!config.isConfigured) {
            lastError = "MyAnimeList client id is not configured"
            publish()
            return null
        }
        val verifier = randomPkceString(64, random)
        val state = randomPkceString(24, random)
        authState = authState.copy(
            pendingVerifier = verifier,
            pendingState = state,
            pendingStartedAtMillis = nowEpochMs()
        )
        lastError = null
        persist()
        publish()
        buildMalAuthorizeUrl(config.clientId, config.redirectUri, verifier, state)
    }

    /** The authorize address of the sign-in in progress, or null when none is open or it expired. */
    fun pendingAuthorizeUrl(): String? = synchronized(lock) {
        ensureLoaded()
        val verifier = authState.pendingVerifier ?: return null
        val state = authState.pendingState ?: return null
        if (nowEpochMs() - authState.pendingStartedAtMillis > PENDING_MAX_AGE_MS) return null
        buildMalAuthorizeUrl(config.clientId, config.redirectUri, verifier, state)
    }

    fun cancelSignIn() = synchronized(lock) {
        ensureLoaded()
        authState = authState.copy(pendingVerifier = null, pendingState = null, pendingStartedAtMillis = 0L)
        lastError = null
        persist()
        publish()
    }

    /** Finishes sign-in from the address the browser was sent to after Allow. */
    suspend fun completeSignIn(pastedAddress: String): MalSignInResult {
        val pending = synchronized(lock) { ensureLoaded(); authState }
        val verifier = pending.pendingVerifier
        if (verifier == null || nowEpochMs() - pending.pendingStartedAtMillis > PENDING_MAX_AGE_MS) {
            return fail("Sign-in expired; start again")
        }
        val code = when (val parsed = parseMalCallback(pastedAddress, pending.pendingState)) {
            is MalCallback.Code -> parsed.code
            is MalCallback.Failure -> return fail(parsed.reason)
        }
        val token = requestToken(
            "client_id=${config.clientId.urlEncoded()}&grant_type=authorization_code" +
                "&code=${code.urlEncoded()}&code_verifier=${verifier.urlEncoded()}" +
                "&redirect_uri=${config.redirectUri.urlEncoded()}"
        ) ?: return fail("MyAnimeList sign-in failed")
        synchronized(lock) {
            authState = token.applyTo(authState).copy(
                pendingVerifier = null,
                pendingState = null,
                pendingStartedAtMillis = 0L
            )
            lastError = null
            persist()
            publish()
        }
        refreshUsername()
        return MalSignInResult.Success
    }

    fun disconnect() = synchronized(lock) {
        ensureLoaded()
        authState = MalAuthState()
        lastError = null
        persist()
        publish()
    }

    /** The signed-in MAL username, loading the stored sign-in first; null when signed out. */
    fun signedInUsername(): String? = synchronized(lock) {
        ensureLoaded()
        authState.username?.takeIf { it.isNotBlank() }
    }

    /** Bearer headers with a fresh token, or null when signed out or the refresh failed. */
    suspend fun authorizedHeaders(): Map<String, String>? {
        synchronized(lock) { ensureLoaded() }
        if (!synchronized(lock) { authState.isAuthenticated }) return null
        if (!refreshIfNeeded()) return null
        val token = synchronized(lock) { authState.accessToken }?.takeIf { it.isNotBlank() } ?: return null
        return mapOf("Authorization" to "Bearer $token")
    }

    private fun fail(reason: String): MalSignInResult.Failure = synchronized(lock) {
        lastError = reason
        publish()
        MalSignInResult.Failure(reason)
    }

    private suspend fun refreshIfNeeded(): Boolean = refreshMutex.withLock {
        val (expiresAt, refresh) = synchronized(lock) { authState.expiresAtMillis to authState.refreshToken }
        if (expiresAt - nowEpochMs() > REFRESH_SKEW_MS) return true
        refresh ?: return false
        val response = tokenRequest(
            "client_id=${config.clientId.urlEncoded()}&grant_type=refresh_token" +
                "&refresh_token=${refresh.urlEncoded()}"
        ) ?: return false
        when (malTokenResponseAction(response.status)) {
            MalTokenResponseAction.ACCEPT -> {
                val parsed = runCatching { json.decodeFromString<MalTokenResponse>(response.body) }.getOrNull()
                    ?.takeIf { !it.accessToken.isNullOrBlank() }
                    ?: return false
                synchronized(lock) {
                    authState = parsed.applyTo(authState)
                    persist()
                    publish()
                }
                true
            }
            MalTokenResponseAction.INVALIDATE -> {
                Log.w(LOG_TAG, "MyAnimeList refresh token rejected; signing out")
                synchronized(lock) {
                    authState = MalAuthState()
                    lastError = "MyAnimeList session expired; sign in again"
                    persist()
                    publish()
                }
                false
            }
            MalTokenResponseAction.TRANSIENT_FAILURE -> false
        }
    }

    private suspend fun tokenRequest(form: String): MalHttpResponse? = try {
        http.request(
            method = "POST",
            url = MAL_TOKEN_URL,
            headers = mapOf("Content-Type" to "application/x-www-form-urlencoded", "Accept" to "application/json"),
            formBody = form
        )
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }

    private suspend fun requestToken(form: String): MalTokenResponse? {
        val response = tokenRequest(form) ?: return null
        if (malTokenResponseAction(response.status) != MalTokenResponseAction.ACCEPT) return null
        return runCatching { json.decodeFromString<MalTokenResponse>(response.body) }.getOrNull()
            ?.takeIf { !it.accessToken.isNullOrBlank() && !it.refreshToken.isNullOrBlank() }
    }

    private suspend fun refreshUsername() {
        val headers = authorizedHeaders() ?: return
        val response = try {
            http.request("GET", "$MAL_API_BASE/users/@me", headers)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            return
        }
        if (response.status !in 200..299) return
        val name = runCatching { json.decodeFromString<MalUserResponse>(response.body).name }.getOrNull()
        synchronized(lock) {
            authState = authState.copy(username = name)
            persist()
            publish()
        }
    }

    private fun MalTokenResponse.applyTo(state: MalAuthState): MalAuthState = state.copy(
        accessToken = accessToken,
        refreshToken = refreshToken ?: state.refreshToken,
        expiresAtMillis = nowEpochMs() + (expiresIn ?: 3600L) * 1_000L
    )

    private fun ensureLoaded() {
        loadFromDisk(activeProfileId.value)
    }

    private fun loadFromDisk(profileId: Int) {
        if (loadedProfileId == profileId) return
        loadedProfileId = profileId
        authState = storage.load(profileId)
            ?.let { runCatching { json.decodeFromString<MalAuthState>(it) }.getOrNull() }
            ?: MalAuthState()
        lastError = null
        publish()
    }

    private fun persist() {
        storage.save(loadedProfileId, json.encodeToString(MalAuthState.serializer(), authState))
    }

    private fun publish() {
        _uiState.value = MalAuthUiState(
            credentialsConfigured = config.isConfigured,
            isAuthenticated = authState.isAuthenticated,
            isAwaitingCallback = !authState.isAuthenticated && authState.pendingVerifier != null,
            username = authState.username,
            errorMessage = lastError
        )
    }
}

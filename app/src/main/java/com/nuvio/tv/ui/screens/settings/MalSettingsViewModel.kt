package com.nuvio.tv.ui.screens.settings

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.R
import com.nuvio.tv.core.qr.QrCodeGenerator
import com.nuvio.tv.core.server.DeviceIpAddress
import com.nuvio.tv.core.server.MalSignInServer
import com.nuvio.tv.data.mal.MalAuthRepository
import com.nuvio.tv.data.mal.MalSignInResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MalPhoneSignIn(val url: String, val qrCode: Bitmap, val expiresAtEpochMs: Long?)

data class MalSettingsUiState(
    val credentialsConfigured: Boolean = false,
    val isConnected: Boolean = false,
    val username: String? = null,
    val phoneSignIn: MalPhoneSignIn? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class MalSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: MalAuthRepository
) : ViewModel() {
    private var server: MalSignInServer? = null
    private val phone = MutableStateFlow<MalPhoneSignIn?>(null)
    private val localError = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MalSettingsUiState> = combine(auth.uiState, phone, localError) { account, phoneSignIn, error ->
        MalSettingsUiState(
            credentialsConfigured = account.credentialsConfigured,
            isConnected = account.isAuthenticated,
            username = account.username,
            phoneSignIn = phoneSignIn.takeIf { !account.isAuthenticated },
            errorMessage = error ?: account.errorMessage
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        MalSettingsUiState(credentialsConfigured = auth.hasRequiredCredentials())
    )

    fun onConnect() {
        stopServer()
        localError.value = null
        if (!auth.hasRequiredCredentials()) return
        val ip = DeviceIpAddress.get(context)
        if (ip == null) {
            localError.value = context.getString(R.string.error_network_required)
            return
        }
        if (auth.startSignIn() == null) return
        val started = MalSignInServer.startOnAvailablePort(
            authorizeUrl = auth::pendingAuthorizeUrl,
            onAddress = { address ->
                when (val result = auth.completeSignIn(address)) {
                    MalSignInResult.Success -> {
                        // The phone is still waiting for this answer, so the page goes away a moment later.
                        viewModelScope.launch {
                            delay(PAGE_CLOSE_DELAY_MS)
                            stopServer()
                        }
                        null
                    }
                    is MalSignInResult.Failure -> result.reason
                }
            }
        )
        if (started == null) {
            auth.cancelSignIn()
            localError.value = context.getString(R.string.error_server_ports_unavailable)
            return
        }
        server = started
        val url = "http://$ip:${started.listeningPort}/?t=${started.token}"
        phone.value = MalPhoneSignIn(url, QrCodeGenerator.generate(url, 512), auth.pendingExpiresAtMillis)
    }

    /** Closes the phone page and drops the sign-in in progress. */
    fun onCancel() {
        stopServer()
        if (!auth.uiState.value.isAuthenticated) auth.cancelSignIn()
    }

    fun onDisconnect() {
        stopServer()
        auth.disconnect()
    }

    private fun stopServer() {
        server?.stop()
        server = null
        phone.update { null }
    }

    private companion object {
        const val PAGE_CLOSE_DELAY_MS = 2_000L
    }

    override fun onCleared() {
        server?.stop()
        server = null
        super.onCleared()
    }
}

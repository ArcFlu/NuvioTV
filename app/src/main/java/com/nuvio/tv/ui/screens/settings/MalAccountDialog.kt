package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay

/**
 * MyAnimeList sends the browser to http://localhost/callback, which a TV cannot receive, so the
 * sign-in finishes on a phone: the QR opens a page served by the TV that links to MyAnimeList and
 * takes the address the phone ends up on.
 */
@Composable
internal fun MalAccountDialog(
    state: MalSettingsUiState,
    onStartConnection: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state.isConnected) {
        NuvioDialog(
            onDismiss = onDismiss,
            title = stringResource(R.string.mal_name),
            subtitle = stringResource(
                R.string.mal_connected_as,
                state.username ?: stringResource(R.string.mal_account_fallback)
            ),
            width = 560.dp,
            suppressFirstKeyUp = false
        ) {
            Text(
                text = stringResource(R.string.mal_connected_description),
                style = MaterialTheme.typography.bodyMedium,
                color = NuvioTheme.colors.TextSecondary
            )
            SettingsDialogActionRow {
                SettingsDialogActionButton(text = stringResource(R.string.action_close), onClick = onDismiss)
                SettingsDialogActionButton(
                    text = stringResource(R.string.trakt_disconnect),
                    onClick = onDisconnect,
                    primary = true
                )
            }
        }
        return
    }
    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.mal_name),
        width = 720.dp,
        titleTextAlign = TextAlign.Center,
        suppressFirstKeyUp = false
    ) {
        val phone = state.phoneSignIn
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
        ) {
            if (phone != null) {
                Text(
                    text = stringResource(R.string.mal_awaiting_instruction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NuvioTheme.colors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Image(
                    bitmap = remember(phone.qrCode) { phone.qrCode.asImageBitmap() },
                    contentDescription = stringResource(R.string.mal_qr_description),
                    modifier = Modifier.size(180.dp),
                    contentScale = ContentScale.Fit
                )
                Text(
                    text = phone.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = NuvioTheme.colors.TextTertiary,
                    textAlign = TextAlign.Center
                )
                phone.expiresAtEpochMs?.let { expiresAt ->
                    val now by produceState(System.currentTimeMillis(), expiresAt) {
                        while (true) {
                            value = System.currentTimeMillis()
                            delay(1_000L)
                        }
                    }
                    Text(
                        text = stringResource(
                            R.string.trakt_code_expires,
                            formatTrackingDuration((expiresAt - now).coerceAtLeast(0L))
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = NuvioTheme.colors.TextSecondary
                    )
                }
            } else {
                Text(
                    text = state.errorMessage ?: if (state.credentialsConfigured) {
                        stringResource(R.string.tracking_status_disconnected)
                    } else {
                        stringResource(R.string.mal_missing_client)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.errorMessage != null || !state.credentialsConfigured) {
                        NuvioTheme.colors.Error
                    } else {
                        NuvioTheme.colors.TextSecondary
                    },
                    textAlign = TextAlign.Center
                )
            }
            if (phone != null && state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = NuvioTheme.colors.Error,
                    textAlign = TextAlign.Center
                )
            }
        }
        SettingsDialogActionRow(horizontalAlignment = Alignment.CenterHorizontally) {
            SettingsDialogActionButton(text = stringResource(R.string.action_cancel), onClick = onDismiss)
            if (phone == null) {
                SettingsDialogActionButton(
                    text = stringResource(R.string.action_retry),
                    onClick = onStartConnection,
                    primary = true,
                    enabled = state.credentialsConfigured
                )
            }
        }
    }
}

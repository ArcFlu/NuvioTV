package com.nuvio.tv.ui.screens.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.core.tracking.TrackingRatings
import com.nuvio.tv.data.mal.MalRatePrompt
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class MalRatePhase { ASK, SAVING, DONE }

private val MalAccent = Color(0xFF78A5FF)

/** Moves the score one step, staying inside 1..10. */
internal fun stepMalScore(score: Int, delta: Int): Int =
    (score + delta).coerceIn(1, TrackingRatings.MAX)

/**
 * The card shown when an anime ends: Left/Down lowers the score, Right/Up raises it, OK saves and
 * Back skips. [onSave] returns whether MyAnimeList accepted the score; [onDismiss] closes the card.
 */
@Composable
internal fun MalRatingOverlay(
    prompt: MalRatePrompt,
    onSave: suspend (Int) -> Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var score by remember(prompt.malId) { mutableIntStateOf(prompt.initialScore.coerceIn(1, TrackingRatings.MAX)) }
    var phase by remember(prompt.malId) { mutableStateOf(MalRatePhase.ASK) }
    var saved by remember(prompt.malId) { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val labels = stringArrayResource(R.array.mal_rate_labels)

    LaunchedEffect(prompt.malId) {
        repeat(3) { withFrameNanos { } }
        runCatching { focusRequester.requestFocus() }
    }
    LaunchedEffect(phase) {
        if (phase == MalRatePhase.DONE) {
            delay(1_500L)
            onDismiss()
        }
    }
    BackHandler(enabled = phase != MalRatePhase.SAVING) { onDismiss() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .zIndex(4f)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent phase != MalRatePhase.ASK
                when (phase) {
                    MalRatePhase.SAVING -> true
                    MalRatePhase.DONE -> {
                        if (event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter) {
                            onDismiss()
                        }
                        true
                    }
                    MalRatePhase.ASK -> when (event.key) {
                        Key.DirectionLeft, Key.DirectionDown -> { score = stepMalScore(score, -1); true }
                        Key.DirectionRight, Key.DirectionUp -> { score = stepMalScore(score, 1); true }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            phase = MalRatePhase.SAVING
                            scope.launch {
                                saved = onSave(score)
                                phase = MalRatePhase.DONE
                            }
                            true
                        }
                        else -> false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(820.dp)
                .background(Color(0xF00E0C16), RoundedCornerShape(28.dp))
                .padding(horizontal = 40.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.mal_rate_title).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MalAccent,
                fontWeight = FontWeight.ExtraBold
            )
            if (phase == MalRatePhase.DONE) {
                Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(if (saved) R.string.mal_rate_saved else R.string.mal_rate_failed),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }
                return@Column
            }
            Text(
                text = prompt.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(TrackingRatings.MAX) { index ->
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(14.dp)
                            .background(
                                if (index < score) MalAccent else Color.White.copy(alpha = 0.18f),
                                RoundedCornerShape(7.dp)
                            )
                    )
                }
            }
            Text(
                text = if (phase == MalRatePhase.SAVING) {
                    stringResource(R.string.mal_rate_saving)
                } else {
                    labels.getOrElse(score - 1) { "" }
                },
                style = MaterialTheme.typography.titleLarge,
                color = Color.White.copy(alpha = 0.9f)
            )
            Text(
                text = stringResource(R.string.mal_rate_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = NuvioTheme.colors.TextSecondary
            )
        }
    }
}

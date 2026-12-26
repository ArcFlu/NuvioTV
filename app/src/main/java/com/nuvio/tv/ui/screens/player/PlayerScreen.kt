@file:OptIn(
    ExperimentalTvMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class
)

package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.ui.util.towardEnd
import com.nuvio.tv.ui.util.isRtlLayout
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.layout.boundsInWindow
import android.graphics.RectF
import com.nuvio.tv.ui.screens.detail.formatPlaybackTime
import com.nuvio.tv.ui.theme.NuvioMotion
import kotlinx.coroutines.delay

import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.accentBrush

import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Toc
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.nuvio.tv.data.repository.SkipInterval
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.positionInWindow
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.Tracks
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.party.PartyAction
import com.nuvio.tv.core.party.PartyMedia
import com.nuvio.tv.core.party.PartyNotice
import com.nuvio.tv.core.party.PartySync
import com.nuvio.tv.ui.screens.party.ConfirmDialog
import com.nuvio.tv.ui.screens.party.PartyPanel
import com.nuvio.tv.ui.screens.party.PartyStatusPill
import com.nuvio.tv.core.player.PlayerWindowBackdrop
import com.nuvio.tv.ui.util.contentTextDirection
import com.nuvio.tv.ui.util.keepLtr
import com.nuvio.tv.ui.util.localizeEpisodeTitle
import com.nuvio.tv.data.local.InternalPlayerEngine
import com.nuvio.tv.data.local.LibassRenderMode
import com.nuvio.tv.data.local.SubtitleStyleSettings
import com.nuvio.tv.data.local.StreamAutoPlayMode
import com.nuvio.tv.domain.model.StreamBadge
import com.nuvio.tv.domain.model.Subtitle
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.components.LoadingIndicator
import android.text.format.DateFormat
import com.nuvio.tv.ui.util.rememberRawSvgPainter
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.media3.exoplayer.ExoPlayer
import com.nuvio.tv.libass.media.widget.AssSubtitleSurfaceView
import kotlin.math.abs
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

private const val PLAYER_CONTROLS_FADE_DURATION_MS = 200

// Control-bar transparency: a light, short bottom scrim and translucent tracks so the video shows through.
private val PLAYER_CONTROLS_SCRIM_HEIGHT = 130.dp
private val COMPACT_CONTROL_SIZE = 36.dp
// The glow fades out just past the icon; the label under it starts below the glow and ends clear of the screen edge.
private const val CONTROL_GLOW_RADIUS_RATIO = 0.42f
private val COMPACT_LABEL_GAP = 22.dp
private val VOD_CONTROLS_BOTTOM_PADDING = 34.dp
private const val PLAYER_CONTROLS_SCRIM_MAX_ALPHA = 0.35f
private const val PLAYER_SEEK_TRACK_ALPHA = 0.28f
private const val PLAYER_SEEK_TRACK_FOCUSED_ALPHA = 0.36f
private const val PLAYER_TEXT_SHADOW_ALPHA = 0.4f
private const val PLAYER_LABEL_SHADOW_ALPHA = 0.6f
private const val PLAYER_LABEL_PILL_ALPHA = 0.25f
private const val PLAYER_ICON_BACKDROP_ALPHA = 0.28f
private val PLAYER_TEXT_SHADOW_BLUR = 2.dp
private val PLAYER_CONTROLS_TEXT_SHADOW = Shadow(
    color = Color.Black.copy(alpha = PLAYER_TEXT_SHADOW_ALPHA),
    offset = Offset(0f, 1f),
    blurRadius = 4f
)

private fun PlayerUiState.returnFocusSeasonEpisode(completed: Boolean): Pair<Int?, Int?> {
    val next = nextEpisode?.takeIf {
        it.hasAired && !(it.released.isNullOrBlank() && it.available == false)
    }
    return if (completed && next != null) {
        next.season to next.episode
    } else {
        currentSeason to currentEpisode
    }
}

internal fun playerBackTreatsSkipAsAutoPlay(
    streamAutoPlayMode: StreamAutoPlayMode,
    preferBingeGroupForNextEpisode: Boolean
): Boolean = streamAutoPlayMode != StreamAutoPlayMode.MANUAL || preferBingeGroupForNextEpisode

internal fun playerBackOpensCurrentEpisodeStreams(
    episodeChangedInPlace: Boolean,
    autoPlayEnabled: Boolean
): Boolean = episodeChangedInPlace && !autoPlayEnabled

/** Whether the player moved on to another episode since it opened on [initialSeason] / [initialEpisode]. */
internal fun playerEpisodeChangedInPlace(
    initialSeason: Int?,
    initialEpisode: Int?,
    currentSeason: Int?,
    currentEpisode: Int?
): Boolean = (currentSeason != null || currentEpisode != null) &&
    (currentSeason != initialSeason || currentEpisode != initialEpisode)

/**
 * Whether Back from a playback error opens the streams of the episode now playing, rather than the
 * Stream screen below the player, which lists the episode playback started with.
 */
internal fun playerErrorBackOpensCurrentEpisodeStreams(
    currentVideoId: String?,
    episodeChangedInPlace: Boolean
): Boolean = episodeChangedInPlace && !currentVideoId.isNullOrBlank()

@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel = hiltViewModel(),
    onBackPress: (currentVideoId: String?, currentSeason: Int?, currentEpisode: Int?, autoPlayEnabled: Boolean, playbackCompleted: Boolean) -> Unit,
    onPlaybackErrorBack: (currentVideoId: String?, currentSeason: Int?, currentEpisode: Int?) -> Unit =
        { _, _, _ -> onBackPress(null, null, null, false, false) },
    onPlaybackEnded: ((nextVideoId: String?, nextSeason: Int?, nextEpisode: Int?, exitReason: PlayerExitReason?) -> Unit)? = null,
    onPlayRecommendation: (PostPlayRecommendation, manualSelection: Boolean) -> Unit = { _, _ -> },
    onOpenRecommendationDetails: (PostPlayRecommendation) -> Unit = {},
    onOpenPartyMedia: (PartyMedia) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val playerBadges = rememberPlayerBadges(viewModel, uiState)
    val partyState by viewModel.party.state.collectAsState()
    val partyPlayback by viewModel.party.playback.collectAsState()
    val partyAvailable by viewModel.party.available.collectAsState()
    val partyCanUse by viewModel.party.canUse.collectAsState()
    val partyProfile by viewModel.party.profile.collectAsState()
    var partyNotice by remember { mutableStateOf<PartyNotice?>(null) }
    LaunchedEffect(Unit) {
        viewModel.party.notices.collectLatest { next ->
            partyNotice = next
            kotlinx.coroutines.delay(3000)
            partyNotice = null
        }
    }
    val postPlayRecommendationState by viewModel.postPlayRecommendationUiState.collectAsState()
    val effectiveAutoplayEnabled by viewModel.effectiveAutoplayEnabled.collectAsState(initial = false)
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val isRtl = isRtlLayout()
    val containerFocusRequester = remember { FocusRequester() }
    var containerHasFocus by remember { mutableStateOf(false) }
    val playPauseFocusRequester = remember { FocusRequester() }
    val progressBarFocusRequester = remember { FocusRequester() }
    val episodesFocusRequester = remember { FocusRequester() }
    val chaptersFocusRequester = remember { FocusRequester() }
    val subtitleSyncFocusRequester = remember { FocusRequester() }
    val streamsFocusRequester = remember { FocusRequester() }
    val sourceStreamsFocusRequester = remember { FocusRequester() }
    val skipIntroFocusRequester = remember { FocusRequester() }
    val streamInfoFocusRequester = remember { FocusRequester() }
    val postPlayRecommendationFocusRequester = remember { FocusRequester() }
    val postPlayRecommendationPlayerWindowFocusRequester = remember { FocusRequester() }
    var skipButtonActuallyVisible by remember { mutableStateOf(false) }
    var restoreStreamInfoFocus by remember { mutableStateOf(false) }
    var focusPlayAfterMoreBack by remember { mutableStateOf(false) }
    var focusButtonsOnShow by remember { mutableStateOf(false) }
    var hideControlsAfterStreamInfo by remember { mutableStateOf(false) }
    val nextEpisodeFocusRequester = remember { FocusRequester() }
    var subtitleDelayFocusTarget by remember { mutableStateOf(SubtitleDelayFocusTarget.SLIDER) }
    val subtitleDelayResetFocusRequester = remember { FocusRequester() }
    val subtitleDelaySyncLineFocusRequester = remember { FocusRequester() }
    var subtitleTimingConsumeNextConfirmKeyUp by remember { mutableStateOf(false) }
    var reportCodeVisible by remember { mutableStateOf(false) }
    var exitDispatched by remember { mutableStateOf(false) }
    var externalHandoffInProgress by remember { mutableStateOf(false) }
    val autoPlayEnabledForBack = playerBackTreatsSkipAsAutoPlay(
        streamAutoPlayMode = uiState.streamAutoPlayMode,
        preferBingeGroupForNextEpisode = uiState.streamAutoPlayPreferBingeGroupForNextEpisode
    )

    val exitPlayer: () -> Unit = exitPlayer@{
        if (exitDispatched) return@exitPlayer
        exitDispatched = true
        val timeline = viewModel.playbackTimeline.value
        viewModel.stopAndRelease()
        val completed = postPlayRecommendationState.isVisible || uiState.playbackEnded ||
            (!timeline.isLive &&
                timeline.duration > 0L &&
                (timeline.currentPosition.toFloat() / timeline.duration.toFloat()) >= WatchProgress.COMPLETED_THRESHOLD)
        val (focusSeason, focusEpisode) = uiState.returnFocusSeasonEpisode(completed)
        onBackPress(
            uiState.currentVideoId,
            focusSeason,
            focusEpisode,
            autoPlayEnabledForBack,
            completed
        )
    }
    val exitPlayerFromError: () -> Unit = exitPlayerFromError@{
        if (exitDispatched) return@exitPlayerFromError
        exitDispatched = true
        viewModel.stopAndRelease()
        onPlaybackErrorBack(uiState.currentVideoId, uiState.currentSeason, uiState.currentEpisode)
    }
    val dismissStreamInfoOverlay = {
        viewModel.onEvent(PlayerEvent.OnDismissStreamInfo)
    }
    val returnToPlayerFromPostPlay = {
        viewModel.returnToPlayerFromPostPlay()
    }

    val currentOnPlaybackEnded by rememberUpdatedState(onPlaybackEnded)
    val currentOnBackPress by rememberUpdatedState(onBackPress)
    val currentOnPlayRecommendation by rememberUpdatedState(onPlayRecommendation)
    val currentOnOpenRecommendationDetails by rememberUpdatedState(onOpenRecommendationDetails)
    val nextEpisodeForEndPrompt = uiState.nextEpisode?.takeIf {
        it.hasAired && !(it.released.isNullOrBlank() && it.available == false)
    }
    val shouldConfirmNextEpisodeOnEnd =
        uiState.playbackEnded &&
            uiState.error == null &&
            (uiState.streamAutoPlayMode != StreamAutoPlayMode.MANUAL ||
                uiState.streamAutoPlayPreferBingeGroupForNextEpisode) &&
            !uiState.streamAutoPlayNextEpisodeEnabled &&
            nextEpisodeForEndPrompt != null
    val returnToDetailsFromEndPrompt = {
        viewModel.stopAndRelease()
        val (focusSeason, focusEpisode) = uiState.returnFocusSeasonEpisode(completed = true)
        currentOnBackPress(
            uiState.currentVideoId,
            focusSeason,
            focusEpisode,
            true,
            true
        )
    }
    val continueToNextEpisodeFromEndPrompt = {
        val next = nextEpisodeForEndPrompt
        if (next != null) {
            viewModel.stopAndRelease()
            val cb = currentOnPlaybackEnded
            if (cb != null) {
                cb(next.videoId, next.season, next.episode, null)
            } else {
                val (focusSeason, focusEpisode) = uiState.returnFocusSeasonEpisode(completed = true)
                currentOnBackPress(
                    uiState.currentVideoId,
                    focusSeason,
                    focusEpisode,
                    false,
                    true
                )
            }
        }
    }

    LaunchedEffect(uiState.playbackIssueReportStatus, uiState.playbackIssueReportId) {
        if (uiState.playbackIssueReportStatus == PlaybackIssueReportStatus.Sent &&
            !uiState.playbackIssueReportId.isNullOrBlank()
        ) {
            reportCodeVisible = true
            viewModel.scheduleHideControls()
            viewModel.onUserInteraction()
            delay(5000)
            reportCodeVisible = false
        } else if (uiState.playbackIssueReportStatus != PlaybackIssueReportStatus.Sent) {
            reportCodeVisible = false
        }
    }

    val handleBackPress = handleBackPress@{
        if (externalHandoffInProgress) return@handleBackPress
        if (postPlayRecommendationState.canReturnToPlayer && !uiState.playbackEnded) {
            returnToPlayerFromPostPlay()
            viewModel.hideControls()
        } else if (postPlayRecommendationState.isVisible || postPlayRecommendationState.isLoadingRecommendation) {
            exitPlayer()
        } else if (shouldConfirmNextEpisodeOnEnd) {
            returnToDetailsFromEndPrompt()
        } else if (uiState.error != null) {
            exitPlayerFromError()
        } else if (uiState.subtitleSyncPanel != null && uiState.showSubtitleOverlay) {
            viewModel.onEvent(PlayerEvent.OnDismissSubtitleSyncPanel)
        } else if (uiState.showAudioOverlay || uiState.showSubtitleOverlay) {
            viewModel.onEvent(PlayerEvent.OnDismissTransientOverlay)
        } else if (uiState.showStreamInfoOverlay) {
            dismissStreamInfoOverlay()
            if (hideControlsAfterStreamInfo) {
                viewModel.hideControls()
            } else if (uiState.showControls) {
                restoreStreamInfoFocus = true
                viewModel.onEvent(PlayerEvent.OnShowMoreDialog)
            }
            hideControlsAfterStreamInfo = false
        } else if (uiState.showPauseOverlay) {
            exitPlayer()
        } else if (uiState.showMoreDialog) {
            focusPlayAfterMoreBack = true
            viewModel.onEvent(PlayerEvent.OnDismissMoreDialog)
        } else if (uiState.showSubtitleTimingDialog) {
            viewModel.onEvent(PlayerEvent.OnDismissSubtitleTimingDialog)
        } else if (uiState.showSubtitleDelayOverlay) {
            viewModel.onEvent(PlayerEvent.OnHideSubtitleDelayOverlay)
        } else if (uiState.showSubtitleStylePanel) {
            viewModel.onEvent(PlayerEvent.OnDismissSubtitleStylePanel)
        } else if (uiState.showPartyPanel) {
            viewModel.onEvent(PlayerEvent.OnDismissPartyPanel)
        } else if (uiState.showSourcesPanel) {
            if (uiState.currentStreamUrl.isNullOrBlank()) {
                exitPlayer()
            } else {
                viewModel.onEvent(PlayerEvent.OnDismissSourcesPanel)
            }
        } else if (uiState.showChaptersPanel) {
            viewModel.onEvent(PlayerEvent.OnDismissChaptersPanel)
        } else if (uiState.showEpisodesPanel) {
            if (uiState.showEpisodeStreams) {
                viewModel.onEvent(PlayerEvent.OnBackFromEpisodeStreams)
            } else {
                viewModel.onEvent(PlayerEvent.OnDismissEpisodesPanel)
            }
        } else if (uiState.postPlayMode is PostPlayMode.AutoPlay &&
            postPlayRecommendationState.recommendation == null
        ) {
            viewModel.onEvent(PlayerEvent.OnDismissNextEpisodeCard)
            if (skipButtonActuallyVisible) {
                runCatching { skipIntroFocusRequester.requestFocus() }
            } else {
                runCatching { containerFocusRequester.requestFocus() }
            }
        } else if (viewModel.isPausedByViewer() && uiState.postPlayMode !is PostPlayMode.StillWatching) {
            // Down clears the paused picture, so Back means leave. Open menus were closed above.
            exitPlayer()
        } else if (skipButtonActuallyVisible && !uiState.showControls) {
            viewModel.onEvent(PlayerEvent.OnDismissSkipIntro)
        } else if (uiState.postPlayMode is PostPlayMode.StillWatching) {
            viewModel.onEvent(PlayerEvent.OnDismissStillWatchingPrompt)
        } else if (uiState.showControls) {
            viewModel.hideControls()
        } else {
            exitPlayer()
        }
    }

    BackHandler {
        handleBackPress()
    }

    LaunchedEffect(
        uiState.playbackEnded,
        uiState.error,
        uiState.pendingExitReason,
        shouldConfirmNextEpisodeOnEnd,
        postPlayRecommendationState.blocksNaturalCompletion,
        uiState.malRateCheckPending,
        uiState.malRatePrompt
    ) {
        val explicitReason = uiState.pendingExitReason
        val shouldDispatchNatural = uiState.playbackEnded &&
            uiState.error == null &&
            uiState.postPlayMode?.blocksNaturalCompletion() != true &&
            !postPlayRecommendationState.blocksNaturalCompletion &&
            !shouldConfirmNextEpisodeOnEnd &&
            !uiState.malRateCheckPending &&
            uiState.malRatePrompt == null &&
            explicitReason == null
        when {
            explicitReason == PlayerExitReason.StillWatchingPrompt -> {
                viewModel.stopAndRelease()
                val cb = currentOnPlaybackEnded
                if (cb != null) {
                    cb(null, null, null, PlayerExitReason.StillWatchingPrompt)
                } else {
                    val (focusSeason, focusEpisode) = uiState.returnFocusSeasonEpisode(completed = true)
                    currentOnBackPress(
                        uiState.currentVideoId,
                        focusSeason,
                        focusEpisode,
                        autoPlayEnabledForBack,
                        true
                    )
                }
                viewModel.consumePendingExitReason()
            }
            shouldDispatchNatural -> {
                viewModel.stopAndRelease()
                val next = uiState.nextEpisode?.takeIf {
                    it.hasAired && !(it.released.isNullOrBlank() && it.available == false)
                }
                val cb = currentOnPlaybackEnded
                if (cb != null) {
                    cb(next?.videoId, next?.season, next?.episode, null)
                } else {
                    val (focusSeason, focusEpisode) = uiState.returnFocusSeasonEpisode(completed = true)
                    currentOnBackPress(
                        uiState.currentVideoId,
                        focusSeason,
                        focusEpisode,
                        autoPlayEnabledForBack,
                        true
                    )
                }
            }
        }
    }

    // Handle lifecycle events
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.pauseForLifecycle()
                }
                Lifecycle.Event.ON_STOP -> {
                    // This back stack entry also stops when the player is navigated away from or
                    // exited, where the normal release has to run; only act when the app itself
                    // left the foreground.
                    val hostActivity = context as? androidx.activity.ComponentActivity
                    if (
                        hostActivity != null &&
                        isAppBackgroundStop(
                            isFinishing = hostActivity.isFinishing,
                            isChangingConfigurations = hostActivity.isChangingConfigurations,
                            hostState = hostActivity.lifecycle.currentState
                        )
                    ) {
                        viewModel.stopScrobbleForBackground()
                        viewModel.releaseForBackground()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    // Re-create the MediaSession so media controls work in foreground.
                    // Don't auto-resume playback — let the user press play.
                    viewModel.resumeForLifecycle()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Bump UI thread priority to THREAD_PRIORITY_DISPLAY (-4) while the player is active.
    // The Linux scheduler favors the thread under CPU pressure (background addon prefetch,
    // Trakt sync, image decode), reducing dropped frames at scene cuts and during decoder
    // spin-up. Restored on dispose so non-player screens stay at default priority.
    DisposableEffect(Unit) {
        val tid = android.os.Process.myTid()
        val previousPriority = runCatching { android.os.Process.getThreadPriority(tid) }.getOrDefault(0)
        runCatching {
            android.os.Process.setThreadPriority(tid, android.os.Process.THREAD_PRIORITY_DISPLAY)
        }
        onDispose {
            runCatching {
                android.os.Process.setThreadPriority(tid, previousPriority)
            }
        }
    }

    // Frame rate matching lifecycle.
    val activity = LocalContext.current as? android.app.Activity
    LaunchedEffect(activity) {
        viewModel.attachHostActivity(activity)
        viewModel.startInitialPlaybackIfNeeded()
    }
    DisposableEffect(activity) {
        onDispose {
            viewModel.attachHostActivity(null)
        }
    }
    LaunchedEffect(uiState.frameRateMatchingMode) {
        if (activity != null &&
            uiState.frameRateMatchingMode == com.nuvio.tv.data.local.FrameRateMatchingMode.OFF
        ) {
            com.nuvio.tv.core.player.FrameRateUtils.restoreOriginalDisplayMode(activity)
        }
    }
    // Restore original display mode when leaving the player
    val currentFrameRateMatchingMode by rememberUpdatedState(uiState.frameRateMatchingMode)
    DisposableEffect(activity) {
        onDispose {
            if (activity != null) {
                if (currentFrameRateMatchingMode == com.nuvio.tv.data.local.FrameRateMatchingMode.START_STOP) {
                    com.nuvio.tv.core.player.FrameRateUtils.restoreOriginalDisplayMode(activity)
                } else {
                    com.nuvio.tv.core.player.FrameRateUtils.cleanupDisplayListener()
                    com.nuvio.tv.core.player.FrameRateUtils.clearOriginalDisplayMode()
                }
            }
        }
    }

    // Request focus for key events when controls visibility or panel state changes
    LaunchedEffect(
        uiState.showControls,
        uiState.showEpisodesPanel,
        uiState.showSourcesPanel,
        uiState.showChaptersPanel,
        uiState.showPartyPanel,
        uiState.showSubtitleStylePanel,
        uiState.showSubtitleDelayOverlay,
        uiState.showSubtitleTimingDialog,
        uiState.showAudioOverlay,
        uiState.showSubtitleOverlay,
        (uiState.showSpeedDialog || uiState.showDiscTitlesDialog),
        shouldConfirmNextEpisodeOnEnd,
        postPlayRecommendationState.isVisible,
    ) {
        if (shouldConfirmNextEpisodeOnEnd || postPlayRecommendationState.isVisible) return@LaunchedEffect
        if (uiState.error != null) return@LaunchedEffect
        if (uiState.showPartyPanel) return@LaunchedEffect
        if (uiState.showControls && !uiState.showEpisodesPanel && !uiState.showSourcesPanel && !uiState.showChaptersPanel &&
            !uiState.showAudioOverlay && !uiState.showSubtitleOverlay &&
            !uiState.showSubtitleStylePanel && !uiState.showSubtitleDelayOverlay &&
            !uiState.showSubtitleTimingDialog &&
            !(uiState.showSpeedDialog || uiState.showDiscTitlesDialog)
        ) {
            // Wait for AnimatedVisibility animation to complete before focusing: the seek bar by
            // default, the button row when the controls were brought up with Down (or there is no bar).
            kotlinx.coroutines.delay(250)
            val targetRequester = if (focusButtonsOnShow || viewModel.playbackTimeline.value.isLive) {
                playPauseFocusRequester
            } else {
                progressBarFocusRequester
            }
            focusButtonsOnShow = false
            try {
                targetRequester.requestFocus()
            } catch (e: Exception) {
                // Focus requester may not be ready yet
            }
        } else if (!uiState.showControls) {
            // When controls are hidden, let skip intro button take focus if visible
            val skipVisible = uiState.activeSkipInterval != null && !uiState.skipIntervalDismissed
            val nextEpisodeVisible = uiState.postPlayMode is PostPlayMode.AutoPlay
            if (!skipVisible && !nextEpisodeVisible) {
                try {
                    containerFocusRequester.requestFocus()
                } catch (e: Exception) {
                    // Focus requester may not be ready yet
                }
            }
            // If skip or next episode card is visible, their own LaunchedEffect will request focus
        }
    }

    // Initial focus on container - the LaunchedEffect above will handle focusing controls
    LaunchedEffect(Unit) {
        if (uiState.error == null) {
            containerFocusRequester.requestFocus()
        }
    }
    LaunchedEffect(uiState.showSubtitleDelayOverlay) {
        subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SLIDER
    }
    LaunchedEffect(uiState.showSubtitleTimingDialog) {
        if (!uiState.showSubtitleTimingDialog) {
            subtitleTimingConsumeNextConfirmKeyUp = false
        }
    }
    LaunchedEffect(uiState.showStreamInfoOverlay, uiState.showControls, uiState.showMoreDialog) {
        if (!uiState.showStreamInfoOverlay && uiState.showControls && uiState.showMoreDialog && restoreStreamInfoFocus) {
            delay(250)
            runCatching { streamInfoFocusRequester.requestFocus() }
            restoreStreamInfoFocus = false
        }
    }
    val moreDialogOpen by rememberUpdatedState(uiState.showMoreDialog)
    val controlsVisibleForMoreBack by rememberUpdatedState(uiState.showControls)
    val playerHasError by rememberUpdatedState(uiState.error != null)
    LaunchedEffect(focusPlayAfterMoreBack) {
        if (!focusPlayAfterMoreBack) return@LaunchedEffect
        runCatching { playPauseFocusRequester.requestFocus() }
        delay(200)
        if (!moreDialogOpen && controlsVisibleForMoreBack && !playerHasError) {
            playPauseFocusRequester.requestFocusAfterFrames(frames = 0)
        }
        focusPlayAfterMoreBack = false
    }

    val transparentLetterbox = uiState.transparentLetterbox &&
        uiState.internalPlayerEngine != InternalPlayerEngine.MVP_PLAYER
    DisposableEffect(transparentLetterbox) {
        if (!transparentLetterbox) {
            return@DisposableEffect onDispose {}
        }
        PlayerWindowBackdrop.acquireTransparent()
        onDispose { PlayerWindowBackdrop.releaseTransparent() }
    }

    // Controls and menus drawn over HDR video get the HDR brightness when the user enables it;
    // the video surface and its subtitles are never inside this layer.
    val playerControlsDim = Modifier.playerControlsBrightness(uiState.playerControlsBrightness)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (transparentLetterbox) Modifier else Modifier.background(Color.Black))
            .focusRequester(containerFocusRequester)
            .onFocusChanged { containerHasFocus = it.isFocused }
            .focusable(enabled = uiState.error == null)
            .onPreviewKeyEvent { keyEvent ->
                // Consume the confirm KEY_UP that opened the subtitle timing dialog before
                // the newly focused "Sync" button can treat it as a second click. Preview
                // is required: after open, focus moves into the dialog so onKeyEvent on
                // this container no longer receives the release.
                if (subtitleTimingConsumeNextConfirmKeyUp &&
                    keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER ||
                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
                ) {
                    subtitleTimingConsumeNextConfirmKeyUp = false
                    return@onPreviewKeyEvent true
                }

                val postPlayHandlesBack = postPlayRecommendationState.isVisible ||
                    postPlayRecommendationState.isLoadingRecommendation ||
                    postPlayRecommendationState.isTrailerPlaying
                if (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ESCAPE ||
                    (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK && !postPlayHandlesBack)
                ) {
                    return@onPreviewKeyEvent when (keyEvent.nativeKeyEvent.action) {
                        KeyEvent.ACTION_DOWN -> true
                        KeyEvent.ACTION_UP -> {
                            handleBackPress()
                            true
                        }
                        else -> true
                    }
                }

                val keyCode = keyEvent.nativeKeyEvent.keyCode
                if (keyCode != KeyEvent.KEYCODE_CAPTIONS && keyCode != KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK) {
                    return@onPreviewKeyEvent false
                }

                if (keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_UP) {
                    return@onPreviewKeyEvent true
                }

                if (keyCode == KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK) {
                    if (
                        !uiState.showSubtitleDelayOverlay &&
                        !uiState.showEpisodesPanel &&
                        !uiState.showSourcesPanel && !uiState.showChaptersPanel &&
                        !uiState.showPartyPanel &&
                        !uiState.showAudioOverlay &&
                        !uiState.showSubtitleOverlay &&
                        !uiState.showSubtitleStylePanel &&
                        !uiState.showSubtitleTimingDialog &&
                        !(uiState.showSpeedDialog || uiState.showDiscTitlesDialog)
                    ) {
                        viewModel.onEvent(PlayerEvent.OnShowAudioOverlay)
                    }
                    return@onPreviewKeyEvent true
                }

                if (uiState.showSubtitleDelayOverlay) {
                    viewModel.onEvent(PlayerEvent.OnHideSubtitleDelayOverlay)
                } else if (
                    !uiState.showEpisodesPanel &&
                    !uiState.showSourcesPanel && !uiState.showChaptersPanel &&
                    !uiState.showPartyPanel &&
                    !uiState.showAudioOverlay &&
                    !uiState.showSubtitleOverlay &&
                    !uiState.showSubtitleStylePanel &&
                    !uiState.showSubtitleTimingDialog &&
                    !(uiState.showSpeedDialog || uiState.showDiscTitlesDialog)
                ) {
                    viewModel.onEvent(PlayerEvent.OnShowSubtitleOverlay)
                }
                true
            }
            .onKeyEvent { keyEvent ->
                // KEY_UP confirm for Sync Line is consumed in onPreviewKeyEvent so it still
                // runs after focus moves into the timing dialog.
                if (uiState.showSubtitleDelayOverlay) {
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                        when (subtitleDelayFocusTarget) {
                            SubtitleDelayFocusTarget.SLIDER -> {
                                when (keyEvent.nativeKeyEvent.keyCode) {
                                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                                        viewModel.onEvent(PlayerEvent.OnAdjustSubtitleDelay(-SUBTITLE_DELAY_STEP_MS))
                                        return@onKeyEvent true
                                    }
                                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                        viewModel.onEvent(PlayerEvent.OnAdjustSubtitleDelay(SUBTITLE_DELAY_STEP_MS))
                                        return@onKeyEvent true
                                    }
                                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                                        subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SYNC_LINE
                                        return@onKeyEvent true
                                    }
                                    KeyEvent.KEYCODE_DPAD_CENTER,
                                    KeyEvent.KEYCODE_ENTER,
                                    KeyEvent.KEYCODE_NUMPAD_ENTER,
                                    KeyEvent.KEYCODE_DPAD_UP -> {
                                        return@onKeyEvent true
                                    }
                                }
                            }
                            SubtitleDelayFocusTarget.RESET -> {
                                val towardSyncLine = if (isRtl) {
                                    KeyEvent.KEYCODE_DPAD_LEFT
                                } else {
                                    KeyEvent.KEYCODE_DPAD_RIGHT
                                }
                                val awayFromSyncLine = if (isRtl) {
                                    KeyEvent.KEYCODE_DPAD_RIGHT
                                } else {
                                    KeyEvent.KEYCODE_DPAD_LEFT
                                }
                                when (keyEvent.nativeKeyEvent.keyCode) {
                                    KeyEvent.KEYCODE_DPAD_CENTER,
                                    KeyEvent.KEYCODE_ENTER,
                                    KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                        viewModel.onEvent(PlayerEvent.OnResetSubtitleDelay())
                                        subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SLIDER
                                        return@onKeyEvent true
                                    }
                                    KeyEvent.KEYCODE_DPAD_UP -> {
                                        subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SLIDER
                                        return@onKeyEvent true
                                    }
                                    towardSyncLine -> {
                                        subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SYNC_LINE
                                        return@onKeyEvent true
                                    }
                                    KeyEvent.KEYCODE_DPAD_DOWN,
                                    awayFromSyncLine -> {
                                        return@onKeyEvent true
                                    }
                                }
                            }
                            SubtitleDelayFocusTarget.SYNC_LINE -> {
                                val towardReset = if (isRtl) {
                                    KeyEvent.KEYCODE_DPAD_RIGHT
                                } else {
                                    KeyEvent.KEYCODE_DPAD_LEFT
                                }
                                val awayFromReset = if (isRtl) {
                                    KeyEvent.KEYCODE_DPAD_LEFT
                                } else {
                                    KeyEvent.KEYCODE_DPAD_RIGHT
                                }
                                when (keyEvent.nativeKeyEvent.keyCode) {
                                    KeyEvent.KEYCODE_DPAD_CENTER,
                                    KeyEvent.KEYCODE_ENTER,
                                    KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                        subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SLIDER
                                        // KEY_DOWN open: swallow the trailing KEY_UP so the
                                        // dialog's Sync control does not treat it as a click.
                                        subtitleTimingConsumeNextConfirmKeyUp = true
                                        viewModel.onEvent(PlayerEvent.OnShowSubtitleTimingDialog)
                                        return@onKeyEvent true
                                    }
                                    KeyEvent.KEYCODE_DPAD_UP -> {
                                        subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SLIDER
                                        return@onKeyEvent true
                                    }
                                    towardReset -> {
                                        subtitleDelayFocusTarget = SubtitleDelayFocusTarget.RESET
                                        return@onKeyEvent true
                                    }
                                    KeyEvent.KEYCODE_DPAD_DOWN,
                                    awayFromReset -> {
                                        return@onKeyEvent true
                                    }
                                }
                            }
                        }
                    }
                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                        (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                            keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)
                    ) {
                        return@onKeyEvent true
                    }
                    if (keyEvent.nativeKeyEvent.keyCode != KeyEvent.KEYCODE_BACK) {
                        // While open, consume all non-back keys to avoid accidental dismissal.
                        return@onKeyEvent true
                    }
                }

                // When a side panel or dialog is open, let it handle all keys
                val panelOrDialogOpen = uiState.showEpisodesPanel || uiState.showSourcesPanel || uiState.showPartyPanel ||
                        uiState.showChaptersPanel ||
                        uiState.showAudioOverlay || uiState.showSubtitleOverlay ||
                        uiState.showSubtitleStylePanel || (uiState.showSpeedDialog || uiState.showDiscTitlesDialog) ||
                        uiState.showSubtitleDelayOverlay || uiState.showSubtitleTimingDialog ||
                        uiState.showMoreDialog ||
                        shouldConfirmNextEpisodeOnEnd ||
                        uiState.postPlayMode is PostPlayMode.StillWatching ||
                        postPlayRecommendationState.isVisible ||
                        uiState.error != null
                if (panelOrDialogOpen) return@onKeyEvent false

                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP) {
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT,
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (!uiState.showControls) {
                                viewModel.onEvent(PlayerEvent.OnCommitPreviewSeek)
                                return@onKeyEvent true
                            }
                        }
                    }
                    return@onKeyEvent false
                }

                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    // Back is left to the back handler, which exits.
                    if (uiState.showPauseOverlay && keyEvent.nativeKeyEvent.keyCode != KeyEvent.KEYCODE_BACK) {
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            KeyEvent.KEYCODE_DPAD_CENTER,
                            KeyEvent.KEYCODE_ENTER,
                            KeyEvent.KEYCODE_NUMPAD_ENTER,
                            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                                // Resume directly from pause overlay in one click.
                                viewModel.onEvent(PlayerEvent.OnSetPlaybackPaused(paused = false))
                            }
                            KeyEvent.KEYCODE_MEDIA_PAUSE,
                            KeyEvent.KEYCODE_MEDIA_STOP -> {
                            }
                            // Straight back to the picture, with no controls over it.
                            KeyEvent.KEYCODE_DPAD_UP,
                            KeyEvent.KEYCODE_DPAD_DOWN -> viewModel.hideControls()
                            else -> {
                                viewModel.onEvent(PlayerEvent.OnDismissPauseOverlay)
                            }
                        }
                        return@onKeyEvent true
                    }
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            if (!uiState.showControls) {
                                viewModel.onEvent(PlayerEvent.OnPlayPause)
                                true
                            } else {
                                // Let the focused button handle it
                                false
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT,
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            val overlayButtonsCoexist = skipButtonActuallyVisible &&
                                uiState.postPlayMode is PostPlayMode.AutoPlay
                            if (!uiState.showControls && !overlayButtonsCoexist) {
                                val isLeft =
                                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                                val deltaMs = PlayerScrubRates.deltaMsForKeyRepeat(
                                    repeatCount = keyEvent.nativeKeyEvent.repeatCount,
                                    forward = !isLeft
                                )
                                viewModel.onEvent(PlayerEvent.OnPreviewSeekBy(deltaMs))
                                true
                            } else {
                                // Let focus system handle navigation when controls are visible
                                // or both skip and next-episode buttons are on screen
                                false
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                                val upTargetVisible = skipButtonActuallyVisible || uiState.postPlayMode is PostPlayMode.AutoPlay
                                if (!uiState.showControls && keyEvent.nativeKeyEvent.repeatCount > 0) {
                                    // Still holding the press that put the controls away.
                                } else if (containerHasFocus && uiState.showControls && !upTargetVisible ||
                                    viewModel.isDismissRightAfterPauseClear()
                                ) {
                                    // Up puts the controls away like Down, even before the bar has taken focus.
                                    viewModel.hideControls()
                                } else if (!uiState.showControls) {
                                    if (uiState.pendingPreviewSeekPosition != null) {
                                        viewModel.onEvent(PlayerEvent.OnCommitPreviewSeek)
                                    }
                                    focusButtonsOnShow = false
                                    viewModel.onEvent(PlayerEvent.OnToggleControls)
                                } else {
                                    try {
                                        progressBarFocusRequester.requestFocus()
                                    } catch (_: Exception) {
                                        val skipVisible = skipButtonActuallyVisible
                                        if (skipVisible) {
                                            try {
                                                skipIntroFocusRequester.requestFocus()
                                            } catch (_: Exception) {
                                            }
                                        } else if (uiState.postPlayMode is PostPlayMode.AutoPlay) {
                                            try {
                                                nextEpisodeFocusRequester.requestFocus()
                                            } catch (_: Exception) {
                                            }
                                        } else {
                                            viewModel.hideControls()
                                        }
                                    }
                                }
                                true
                            }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!uiState.showControls && keyEvent.nativeKeyEvent.repeatCount > 0) {
                                // Still holding the press that put the controls away.
                                true
                            } else if (containerHasFocus && uiState.showControls ||
                                viewModel.isDismissRightAfterPauseClear()
                            ) {
                                // Down puts the controls away, even before the bar has taken focus.
                                viewModel.hideControls()
                                true
                            } else if (!uiState.showControls) {
                                if (uiState.pendingPreviewSeekPosition != null) {
                                    viewModel.onEvent(PlayerEvent.OnCommitPreviewSeek)
                                }
                                // The buttons are the bottom row, so Down lands on them and Down again hides.
                                focusButtonsOnShow = true
                                viewModel.onEvent(PlayerEvent.OnToggleControls)
                                true
                            } else {
                                // Let focus system handle navigation when controls are visible
                                false
                            }
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            viewModel.onEvent(PlayerEvent.OnPlayPause)
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY -> {
                            viewModel.onEvent(PlayerEvent.OnSetPlaybackPaused(paused = false))
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            viewModel.onEvent(PlayerEvent.OnSetPlaybackPaused(paused = true))
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_STOP -> {
                            viewModel.onEvent(PlayerEvent.OnPlayPause)
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_NEXT,
                        KeyEvent.KEYCODE_CHANNEL_UP,
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                        KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            if (uiState.chapters.isEmpty()) {
                                false
                            } else {
                                val forward = keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_NEXT ||
                                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_CHANNEL_UP
                                viewModel.onEvent(PlayerEvent.OnSkipChapter(forward))
                                true
                            }
                        }
                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            viewModel.onEvent(
                                PlayerEvent.OnSeekBy(
                                    PlayerScrubRates.deltaMsForKeyRepeat(
                                        repeatCount = keyEvent.nativeKeyEvent.repeatCount,
                                        forward = true
                                    )
                                )
                            )
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_REWIND -> {
                            viewModel.onEvent(
                                PlayerEvent.OnSeekBy(
                                    PlayerScrubRates.deltaMsForKeyRepeat(
                                        repeatCount = keyEvent.nativeKeyEvent.repeatCount,
                                        forward = false
                                    )
                                )
                            )
                            true
                        }
                        KeyEvent.KEYCODE_INFO -> {
                            if (uiState.showStreamInfoOverlay) {
                                viewModel.onEvent(PlayerEvent.OnDismissStreamInfo)
                                if (hideControlsAfterStreamInfo) {
                                    viewModel.hideControls()
                                } else if (uiState.showControls) {
                                    restoreStreamInfoFocus = true
                                    viewModel.onEvent(PlayerEvent.OnShowMoreDialog)
                                }
                                hideControlsAfterStreamInfo = false
                            } else {
                                hideControlsAfterStreamInfo = !uiState.showControls
                                viewModel.onEvent(PlayerEvent.OnShowStreamInfo)
                            }
                            true
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        val postPlayRecommendationPlayerWidth by animateFloatAsState(
            targetValue = if (postPlayRecommendationState.isVisible) 0.32f else 1f,
            animationSpec = tween(durationMillis = POST_PLAY_RECOMMENDATION_TRANSITION_MS),
            label = "postPlayRecommendationPlayerWidth"
        )
        val postPlayRecommendationPlayerPadding by animateDpAsState(
            targetValue = if (postPlayRecommendationState.isVisible) NuvioTheme.spacing.xxl else 0.dp,
            animationSpec = tween(durationMillis = POST_PLAY_RECOMMENDATION_TRANSITION_MS),
            label = "postPlayRecommendationPlayerPadding"
        )
        val postPlayRecommendationPlayerCornerRadius by animateDpAsState(
            targetValue = if (postPlayRecommendationState.isVisible) 12.dp else 0.dp,
            animationSpec = tween(durationMillis = POST_PLAY_RECOMMENDATION_TRANSITION_MS),
            label = "postPlayRecommendationPlayerCornerRadius"
        )
        val postPlayRecommendationPlayerBorderAlpha by animateFloatAsState(
            targetValue = if (postPlayRecommendationState.isVisible) 0.2f else 0f,
            animationSpec = tween(durationMillis = POST_PLAY_RECOMMENDATION_TRANSITION_MS),
            label = "postPlayRecommendationPlayerBorderAlpha"
        )
        val playerSurfaceShape = RoundedCornerShape(postPlayRecommendationPlayerCornerRadius)
        val playerSurfaceIsFullscreen = !postPlayRecommendationState.isVisible &&
            postPlayRecommendationPlayerWidth >= 0.999f
        var subtitleControlsClearancePx by remember { mutableFloatStateOf(0f) }
        var progressBarSubtitleClearancePx by remember { mutableFloatStateOf(0f) }
        var controlsTitleRightPx by remember { mutableFloatStateOf(0f) }
        var controlsIconsLeftPx by remember { mutableFloatStateOf(0f) }
        var subtitleTextMetrics by remember { mutableStateOf<SubtitleTextMetrics?>(null) }
        val skipClearancePx = remember { mutableFloatStateOf(0f) }
        var postPlayClearancePx by remember { mutableFloatStateOf(0f) }
        var seekClearancePx by remember { mutableFloatStateOf(0f) }
        val subtitleClearanceGapPx = with(LocalDensity.current) { SUBTITLE_CONTROLS_GAP.toPx() }
        val postPlayOverlayMode = uiState.postPlayMode.takeIf {
            uiState.error == null &&
                !postPlayRecommendationState.isVisible &&
                postPlayRecommendationState.recommendation == null &&
                !shouldConfirmNextEpisodeOnEnd &&
                !uiState.showLoadingOverlay &&
                !uiState.showPauseOverlay &&
                !uiState.showStreamInfoOverlay &&
                !uiState.showEpisodesPanel &&
                !uiState.showSourcesPanel && !uiState.showChaptersPanel &&
                !uiState.showPartyPanel &&
                !uiState.showAudioOverlay &&
                !uiState.showSubtitleOverlay &&
                !uiState.showSubtitleStylePanel &&
                !uiState.showSubtitleDelayOverlay &&
                !uiState.showSubtitleTimingDialog &&
                !(uiState.showSpeedDialog || uiState.showDiscTitlesDialog) &&
                !uiState.showMoreDialog
        }
        val seekOverlayVisible = uiState.showSeekOverlay && !uiState.showControls && uiState.error == null &&
            !uiState.showLoadingOverlay && !uiState.showPauseOverlay &&
            !uiState.showSubtitleDelayOverlay && !uiState.showSubtitleTimingDialog &&
            !uiState.showMoreDialog &&
            !uiState.isLive
        val playerControlsVisible = uiState.showControls && uiState.error == null &&
            !uiState.showLoadingOverlay && !uiState.showPauseOverlay &&
            !uiState.showStreamInfoOverlay &&
            !uiState.showSubtitleStylePanel &&
            !uiState.showSubtitleDelayOverlay &&
            !uiState.showEpisodesPanel &&
            !uiState.showSourcesPanel && !uiState.showChaptersPanel &&
            !uiState.showPartyPanel &&
            !uiState.showAudioOverlay &&
            !uiState.showSubtitleOverlay &&
            !(uiState.showSpeedDialog || uiState.showDiscTitlesDialog) &&
            !postPlayRecommendationState.isVisible &&
            uiState.postPlayMode !is PostPlayMode.StillWatching
        val latestPlayerControlsVisible by rememberUpdatedState(playerControlsVisible)
        LaunchedEffect(playerControlsVisible) {
            if (!playerControlsVisible) {
                subtitleControlsClearancePx = 0f
                progressBarSubtitleClearancePx = 0f
                controlsTitleRightPx = 0f
                controlsIconsLeftPx = 0f
            }
        }
        val fallbackSubtitleLiftPx = with(LocalDensity.current) { SUBTITLE_CONTROLS_LIFT.toPx() }
        val playerSurfaceModifier = Modifier
            .align(Alignment.TopEnd)
            .padding(end = postPlayRecommendationPlayerPadding, top = postPlayRecommendationPlayerPadding)
            .fillMaxWidth(postPlayRecommendationPlayerWidth)
            .aspectRatio(16f / 9f)
            .clip(playerSurfaceShape)
            .border(
                BorderStroke(1.dp, Color.White.copy(alpha = postPlayRecommendationPlayerBorderAlpha)),
                playerSurfaceShape
            )
            .then(
                if (transparentLetterbox && playerSurfaceIsFullscreen) Modifier
                else Modifier.background(Color.Black)
            )
            .zIndex(
                if (postPlayRecommendationState.isVisible || postPlayRecommendationPlayerWidth < 0.999f) {
                    2.2f
                } else {
                    0f
                }
            )

        if (!exitDispatched &&
            !postPlayRecommendationState.isTrailerPlaying &&
            (!postPlayRecommendationState.isVisible || !postPlayRecommendationState.hasAutoPlayedTrailer)
        ) {
            LaunchedEffect(postPlayRecommendationState.isVisible, uiState.showPauseOverlay) {
                val playerView = viewModel.controller.exoPlayerView
                val vis = when {
                    postPlayRecommendationState.isVisible -> android.view.View.GONE
                    // A dimmed line under the pause details reads as a glitch; any key brings it back.
                    uiState.showPauseOverlay -> android.view.View.INVISIBLE
                    else -> android.view.View.VISIBLE
                }
                playerView?.subtitleView?.visibility = vis
                // The libass layer is slid away, not removed: while paused it would not be drawn again.
                playerView?.findViewById<android.view.View>(R.id.libass_overlay_container_gl)?.let {
                    it.translationX = if (uiState.showPauseOverlay) it.width.toFloat() else 0f
                }
            }

            Box(modifier = playerSurfaceModifier) {
                val renderedSubtitleStyle = uiState.effectiveSubtitleStyle
                val subtitleTrackKey = remember(
                    uiState.selectedSubtitleTrackIndex,
                    uiState.selectedAddonSubtitle
                ) {
                    listOf(uiState.selectedSubtitleTrackIndex, uiState.selectedAddonSubtitle)
                }
                var subtitleLiftPx by remember { mutableFloatStateOf(0f) }
                SubtitleLiftEffect(
                    viewModel = viewModel,
                    selectedSubtitleTrackIndex = uiState.selectedSubtitleTrackIndex,
                    selectedAddonSubtitle = uiState.selectedAddonSubtitle,
                    renderedSubtitleStyle = renderedSubtitleStyle,
                    subtitleTextMetrics = subtitleTextMetrics,
                    previewConfiguredSubtitlePosition = uiState.showSubtitleOverlay || uiState.showSubtitleStylePanel,
                    playerControlsVisible = playerControlsVisible,
                    isPlaying = uiState.isPlaying,
                    subtitleControlsClearancePx = subtitleControlsClearancePx,
                    progressBarSubtitleClearancePx = progressBarSubtitleClearancePx,
                    controlsTitleRightPx = controlsTitleRightPx,
                    controlsIconsLeftPx = controlsIconsLeftPx,
                    fallbackSubtitleLiftPx = fallbackSubtitleLiftPx,
                    skipButtonActuallyVisible = skipButtonActuallyVisible,
                    skipClearancePx = skipClearancePx,
                    postPlayVisible = postPlayOverlayMode != null,
                    postPlayClearancePx = postPlayClearancePx,
                    seekOverlayVisible = seekOverlayVisible,
                    seekClearancePx = seekClearancePx,
                    onSubtitleLiftChanged = { subtitleLiftPx = it }
                )
                if (uiState.internalPlayerEngine == InternalPlayerEngine.MVP_PLAYER) {
                    MpvPlayerSurface(
                        viewModel = viewModel,
                        isPlaying = uiState.isPlaying,
                        isBuffering = uiState.isBuffering,
                        aspectMode = uiState.aspectMode,
                        subtitleStyle = uiState.effectiveSubtitleStyle,
                        assSubtitleStyle = uiState.effectiveAssSubtitleStyle,
                        subtitleLiftPx = subtitleLiftPx,
                        subtitleTrackKey = subtitleTrackKey,
                        onSubtitleTextMetricsChanged = { subtitleTextMetrics = it },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    viewModel.exoPlayer?.let { player ->
                        ExoPlayerSurface(
                            player = player,
                            controller = viewModel.controller,
                            isPlaying = uiState.isPlaying,
                            isBuffering = uiState.isBuffering,
                            aspectMode = uiState.aspectMode,
                            tunnelingEnabled = uiState.tunnelingEnabled,
                            tunneledSurfaceFill = uiState.tunneledSurfaceFill,
                            useLibass = uiState.useLibass,
                            libassRenderMode = uiState.libassRenderMode,
                            libassOverlayHidden = postPlayRecommendationState.isVisible,
                            letterboxMaskEnabled = !(transparentLetterbox && playerSurfaceIsFullscreen),
                            subtitleStyle = uiState.effectiveSubtitleStyle,
                            assSubtitleStyle = uiState.effectiveAssSubtitleStyle,
                            subtitleLiftPx = subtitleLiftPx,
                            onBindSubtitleView = viewModel::bindExoSubtitleView,
                            onSubtitleTextMetricsChanged = { subtitleTextMetrics = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (!postPlayRecommendationState.isVisible && !uiState.showPauseOverlay) {
                    val fallbackSubtitleTextSizePx = with(LocalDensity.current) {
                        (SUBTITLE_BASE_TEXT_SP * renderedSubtitleStyle.size / 100f).sp.toPx()
                    }
                    StyledSubtitleOverlayHost(
                        viewModel = viewModel,
                        style = renderedSubtitleStyle,
                        textSizePx = subtitleTextMetrics?.textSizePx ?: fallbackSubtitleTextSizePx,
                        liftPx = subtitleLiftPx,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (postPlayRecommendationState.canReturnToPlayer) {
                    PostPlayRecommendationPlayerWindow(
                        focusRequester = postPlayRecommendationPlayerWindowFocusRequester,
                        downFocusRequester = postPlayRecommendationFocusRequester,
                        onBack = handleBackPress,
                        onClick = {
                            returnToPlayerFromPostPlay()
                            if (!uiState.showControls) {
                                viewModel.onEvent(PlayerEvent.OnToggleControls)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (!exitDispatched) {
            PostPlayRecommendationOverlay(
                state = postPlayRecommendationState,
                currentTitle = uiState.contentName ?: uiState.title,
                showManualPlayOption = effectiveAutoplayEnabled,
                playFocusRequester = postPlayRecommendationFocusRequester,
                playerWindowFocusRequester = postPlayRecommendationPlayerWindowFocusRequester,
                onBack = handleBackPress,
                onForceExit = { exitPlayer() },
                onStopTrailer = viewModel::onPostPlayTrailerEnded,
                onPlay = { recommendation ->
                    if (!exitDispatched) {
                        exitDispatched = true
                        viewModel.stopAndRelease()
                        currentOnPlayRecommendation(recommendation, false)
                    }
                },
                onPlayManually = { recommendation ->
                    if (!exitDispatched) {
                        exitDispatched = true
                        viewModel.stopAndRelease()
                        currentOnPlayRecommendation(recommendation, true)
                    }
                },
                onOpenDetails = { recommendation ->
                    if (!exitDispatched) {
                        exitDispatched = true
                        viewModel.stopAndRelease()
                        currentOnOpenRecommendationDetails(recommendation)
                    }
                },
                onPlayTrailer = viewModel::playPostPlayTrailer,
                onTrailerEnded = viewModel::onPostPlayTrailerEnded,
                onPreviousRecommendation = viewModel::showPreviousPostPlayRecommendation,
                onNextRecommendation = viewModel::showNextPostPlayRecommendation,
                mdbListRatingOrder = postPlayRecommendationState.mdbListRatingOrder,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
            )
        }

        LoadingOverlay(
            visible = (uiState.showLoadingOverlay || uiState.showEpisodeAutoPlayLoadingOverlay) &&
                uiState.error == null && !postPlayRecommendationState.isVisible,
            backdropUrl = uiState.backdrop,
            logoUrl = uiState.logo,
            title = uiState.title,
            message = if (uiState.isEpisodeAutoPlaySearching) {
                stringResource(R.string.stream_finding_source).takeIf { uiState.showPlayerLoadingStatus }
            } else {
                uiState.loadingMessage.takeIf { uiState.showPlayerLoadingStatus || uiState.isTorrentStream }
            },
            progress = uiState.loadingProgress.takeUnless { uiState.isEpisodeAutoPlaySearching },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2f)
        )

        if (uiState.playbackIssueReportsEnabled &&
            uiState.showLoadingOverlay &&
            uiState.error == null &&
            uiState.loadingIssueReportVisible &&
            !postPlayRecommendationState.isVisible
        ) {
            LoadingIssueReportAction(
                elapsedMs = uiState.loadingIssueElapsedMs,
                reportStatus = uiState.playbackIssueReportStatus,
                reportId = uiState.playbackIssueReportId,
                reportError = uiState.playbackIssueReportError,
                onReport = { viewModel.onEvent(PlayerEvent.OnReportPlaybackIssue) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 72.dp)
                    .zIndex(2.4f)
            )
        }

        PauseOverlay(
            visible = uiState.showPauseOverlay && uiState.error == null &&
                !uiState.showLoadingOverlay && !postPlayRecommendationState.isVisible,
            onClose = { viewModel.onEvent(PlayerEvent.OnDismissPauseOverlay) },
            title = uiState.title,
            logo = uiState.logo,
            episodeTitle = uiState.currentEpisodeTitle,
            season = uiState.currentSeason,
            episode = uiState.currentEpisode,
            year = uiState.releaseYear,
            type = uiState.contentType,
            description = uiState.description,
            cast = uiState.castMembers,
            showClock = !uiState.isLive,
            timeline = viewModel.playbackTimeline,
            playbackSpeed = uiState.playbackSpeed,
            progressBar = if (uiState.isLive) {
                null
            } else {
                {
                    SeekOverlayHost(
                        viewModel = viewModel,
                        chapters = uiState.chapters,
                        showChapterTitle = false
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2.5f)
                .then(playerControlsDim)
        )

        StreamInfoOverlay(
            visible = uiState.showStreamInfoOverlay && uiState.error == null &&
                !uiState.showLoadingOverlay && !postPlayRecommendationState.isVisible,
            onClose = dismissStreamInfoOverlay,
            data = uiState.streamInfoData,
            hudEnabled = uiState.playerStatsHudEnabled,
            hudButtonShown = uiState.playerStatsHudButtonAvailable,
            onToggleHud = { viewModel.onEvent(PlayerEvent.OnTogglePlayerStatsHud) },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2.6f)
                .then(playerControlsDim)
        )

        if (uiState.playerStatsHudEnabled && uiState.playerStatsHudButtonAvailable && uiState.error == null) {
            PlayerDebugStatsOverlay(
                viewModel = viewModel,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = NuvioTheme.spacing.xl, top = NuvioTheme.spacing.xl)
                    .zIndex(2.75f)
                    .then(playerControlsDim)
            )
        }

        // Torrent stats overlay (top-right corner)
        TorrentOverlay(
            visible = uiState.isTorrentStream && uiState.showTorrentStats &&
                !uiState.hideTorrentStats && uiState.error == null && !postPlayRecommendationState.isVisible,
            downloadSpeed = uiState.torrentDownloadSpeed,
            uploadSpeed = uiState.torrentUploadSpeed,
            peers = uiState.torrentPeers,
            seeds = uiState.torrentSeeds,
            totalProgress = uiState.torrentTotalProgress,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = NuvioTheme.spacing.lg, end = NuvioTheme.spacing.lg)
                .zIndex(2.7f)
                .then(playerControlsDim)
        )

        // Buffering indicator — isolated in its own composable scope so that
        // isBuffering state changes only recompose this small subtree instead
        // of the entire PlayerScreen.
        PlayerBufferingIndicator(
            isBuffering = uiState.isBuffering && !postPlayRecommendationState.isVisible,
            showLoadingOverlay = uiState.showLoadingOverlay,
            isTorrentStream = uiState.isTorrentStream,
            torrentBufferingMessage = uiState.torrentBufferingMessage,
            torrentBufferingProgress = uiState.torrentBufferingProgress,
            modifier = playerControlsDim
        )

        // Error state
        if (uiState.error != null) {
            ErrorOverlay(
                message = uiState.error!!,
                showPlayWithoutAudioAction = uiState.canPlayWithoutAudio,
                onPlayWithoutAudio = { viewModel.onEvent(PlayerEvent.OnPlayWithoutAudio) },
                showSwitchToMpvAction = uiState.showSwitchToMpvErrorAction &&
                    uiState.internalPlayerEngine != InternalPlayerEngine.MVP_PLAYER,
                onSwitchToMpv = { viewModel.onEvent(PlayerEvent.OnSwitchToMpvPlayer) },
                showReportAction = uiState.playbackIssueReportsEnabled,
                reportStatus = uiState.playbackIssueReportStatus,
                reportId = uiState.playbackIssueReportId,
                reportError = uiState.playbackIssueReportError,
                onReport = { viewModel.onEvent(PlayerEvent.OnReportPlaybackIssue) },
                onBack = exitPlayerFromError
            )
        }

        val endPromptEpisode = nextEpisodeForEndPrompt.takeIf { shouldConfirmNextEpisodeOnEnd }
        if (endPromptEpisode != null) {
            NextEpisodeEndPromptOverlay(
                nextEpisode = endPromptEpisode,
                onContinue = continueToNextEpisodeFromEndPrompt,
                onReturnToDetails = returnToDetailsFromEndPrompt,
                modifier = playerControlsDim
            )
        }

        uiState.malRatePrompt?.let { prompt ->
            MalRatingOverlay(
                prompt = prompt,
                onSave = viewModel::submitMalRating,
                onDismiss = viewModel::dismissMalRatePrompt
            )
        }

        val skipButtonBottomPaddingState = animateDpAsState(
            targetValue = if (uiState.showControls) 110.dp else 30.dp,
            animationSpec = tween(durationMillis = NuvioMotion.tokens.durations.fast),
            label = "skipButtonBottomPadding"
        )

        // Skip Intro button (bottom-left, lifted when controls are visible)
        val skipIntroCanFocus = isSkipIntroCanFocus(
            subtitleOverlayVisible = uiState.showSubtitleOverlay,
        )
        SkipIntroButton(
            interval = if (uiState.showPauseOverlay || uiState.showLoadingOverlay || postPlayRecommendationState.isVisible) {
                null
            } else {
                uiState.activeSkipInterval
            },
            dismissed = uiState.skipIntervalDismissed,
            targetsPostCredits = uiState.activeSkipTargetsPostCredits,
            controlsVisible = uiState.showControls,
            autoHideTimeoutMs = uiState.skipIntroButtonSeconds * 1000,
            // Autoplay next-episode card owns focus; subtitle menu must keep D-pad focus (#2874).
            suppressFocus = (uiState.postPlayMode is PostPlayMode.AutoPlay &&
                postPlayRecommendationState.recommendation == null) || !skipIntroCanFocus,
            canFocus = skipIntroCanFocus,
            onSkip = {
                if (uiState.showControls) {
                    runCatching { playPauseFocusRequester.requestFocus() }
                }
                viewModel.onEvent(PlayerEvent.OnSkipIntro)
            },
            onDismiss = { viewModel.onEvent(PlayerEvent.OnDismissSkipIntro) },
            onVisibilityChanged = { skipButtonActuallyVisible = it },
            onFocused = { viewModel.scheduleHideControls() },
            focusRequester = skipIntroFocusRequester,
            downFocusRequester = if (uiState.showControls) progressBarFocusRequester else null,
            upFocusRequester = if (uiState.showSubtitleDelayOverlay || uiState.showSubtitleTimingDialog) {
                if (subtitleDelayFocusTarget == SubtitleDelayFocusTarget.RESET) {
                    subtitleDelayResetFocusRequester
                } else {
                    subtitleDelaySyncLineFocusRequester
                }
            } else {
                null
            },
            rightFocusRequester = if (uiState.postPlayMode is PostPlayMode.AutoPlay) nextEpisodeFocusRequester else null,
            onHideControls = {
                if (uiState.showControls) viewModel.hideControls()
                else viewModel.onEvent(PlayerEvent.OnToggleControls)
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = NuvioTheme.spacing.xxl)
                .offset { IntOffset(0, -skipButtonBottomPaddingState.value.roundToPx()) }
                .zIndex(2.1f)
                .then(playerControlsDim)
                .reportSubtitleClearance(subtitleClearanceGapPx) { skipClearancePx.floatValue = it }
        )
        PostPlayOverlay(
            mode = postPlayOverlayMode,
            controlsVisible = uiState.showControls,
            blurUnwatchedEpisodes = uiState.blurUnwatchedEpisodes,
            nextEpisodeFocusRequester = nextEpisodeFocusRequester,
            progressBarFocusRequester = if (uiState.showControls) progressBarFocusRequester else null,
            leftFocusRequester = if (skipButtonActuallyVisible) skipIntroFocusRequester else null,
            onPlayNext = { viewModel.onEvent(PlayerEvent.OnPlayNextEpisode) },
            onContinueStillWatching = { viewModel.onEvent(PlayerEvent.OnStillWatchingContinue) },
            onDismissStillWatching = { viewModel.onEvent(PlayerEvent.OnDismissStillWatchingPrompt) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 26.dp, bottom = if (uiState.showControls) 110.dp else 30.dp)
                .zIndex(2.1f)
                .then(playerControlsDim)
                .reportSubtitleClearance(subtitleClearanceGapPx) { postPlayClearancePx = it },
        )

        // Parental guide overlay (shows when video first starts playing)
        ParentalGuideOverlay(
            warnings = uiState.parentalWarnings,
            isVisible = uiState.showParentalGuide,
            onAnimationComplete = {
                viewModel.onEvent(PlayerEvent.OnParentalGuideHide)
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .then(playerControlsDim)
        )

        DisplayModeOverlay(
            info = uiState.displayModeInfo,
            isVisible = uiState.showDisplayModeInfo,
            onAnimationComplete = {
                viewModel.onEvent(PlayerEvent.OnHideDisplayModeInfo)
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .zIndex(2.2f)
                .then(playerControlsDim)
        )

        val showClockOverlay = uiState.showControls &&
            uiState.osdClockEnabled &&
            uiState.error == null &&
            !uiState.showLoadingOverlay &&
            !uiState.showPauseOverlay &&
            !uiState.showEpisodesPanel &&
            !uiState.showSourcesPanel && !uiState.showChaptersPanel &&
            !uiState.showPartyPanel &&
            !uiState.showAudioOverlay &&
            !uiState.showSubtitleOverlay &&
            !uiState.showSubtitleStylePanel &&
            !(uiState.showSpeedDialog || uiState.showDiscTitlesDialog) &&
            !uiState.showMoreDialog &&
            !uiState.showDisplayModeInfo &&
            !postPlayRecommendationState.isVisible

        AnimatedVisibility(
            visible = showClockOverlay,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(150)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 28.dp, top = NuvioTheme.spacing.xl)
                .zIndex(2.15f)
                .then(playerControlsDim)
        ) {
            PlayerClockOverlayHost(
                viewModel = viewModel,
                playbackSpeed = uiState.playbackSpeed
            )
        }

        // Controls overlay
        AnimatedVisibility(
            visible = playerControlsVisible,
            enter = fadeIn(animationSpec = tween(PLAYER_CONTROLS_FADE_DURATION_MS)),
            exit = fadeOut(animationSpec = tween(PLAYER_CONTROLS_FADE_DURATION_MS)),
            modifier = playerControlsDim
        ) {
            val context = LocalContext.current
            PlayerControlsOverlay(
                uiState = uiState,
                playerBadges = playerBadges,
                viewModel = viewModel,
                subtitleReportingActive = playerControlsVisible,
                onSubtitleClearanceChanged = {
                    if (latestPlayerControlsVisible) subtitleControlsClearancePx = it
                },
                onSubtitleControlBoundsChanged = { progressBarClearance, titleRight, iconsLeft ->
                    if (latestPlayerControlsVisible) {
                        progressBarSubtitleClearancePx = progressBarClearance
                        controlsTitleRightPx = titleRight
                        controlsIconsLeftPx = iconsLeft
                    }
                },
                playPauseFocusRequester = playPauseFocusRequester,
                progressBarFocusRequester = progressBarFocusRequester,
                streamInfoFocusRequester = streamInfoFocusRequester,
                reportCodeVisible = reportCodeVisible,
                progressBarUpFocusRequester = when {
                    skipButtonActuallyVisible -> skipIntroFocusRequester
                    uiState.postPlayMode is PostPlayMode.AutoPlay -> nextEpisodeFocusRequester
                    else -> null
                },
                onPlayPause = { viewModel.onEvent(PlayerEvent.OnPlayPause) },
                onPlayNextEpisode = { viewModel.onEvent(PlayerEvent.OnPlayNextEpisode) },
                onSeekForward = { viewModel.onEvent(PlayerEvent.OnSeekForward) },
                onSeekBackward = { viewModel.onEvent(PlayerEvent.OnSeekBackward) },
                onSeekTo = { viewModel.onEvent(PlayerEvent.OnSeekTo(it)) },
                onShowChaptersPanel = { viewModel.onEvent(PlayerEvent.OnShowChaptersPanel) },
                onShowEpisodesPanel = { viewModel.onEvent(PlayerEvent.OnShowEpisodesPanel) },
                onShowSourcesPanel = { viewModel.onEvent(PlayerEvent.OnShowSourcesPanel) },
                onShowPartyPanel = if (partyAvailable && viewModel.canUseParty) {
                    { viewModel.onEvent(PlayerEvent.OnShowPartyPanel) }
                } else {
                    null
                },
                partyActive = partyState.party != null,
                onShowAudioDialog = { viewModel.onEvent(PlayerEvent.OnShowAudioOverlay) },
                onShowSubtitleDialog = { viewModel.onEvent(PlayerEvent.OnShowSubtitleOverlay) },
                onToggleSubtitles = { viewModel.onEvent(PlayerEvent.OnToggleSubtitles) },
                onShowSpeedDialog = { viewModel.onEvent(PlayerEvent.OnShowSpeedDialog) },
                onShowDiscTitles = { viewModel.onEvent(PlayerEvent.OnShowDiscTitles) },
                onToggleAspectRatio = {
                    Log.d("PlayerScreen", "onToggleAspectRatio called - dispatching event")
                    viewModel.onEvent(PlayerEvent.OnToggleAspectRatio)
                },
                onSwitchPlayerEngine = { viewModel.onEvent(PlayerEvent.OnSwitchInternalPlayerEngine) },
                onReportPlaybackIssue = { viewModel.onEvent(PlayerEvent.OnReportPlaybackIssue) },
                onToggleMoreActions = {
                    if (uiState.showMoreDialog) {
                        viewModel.onEvent(PlayerEvent.OnDismissMoreDialog)
                    } else {
                        viewModel.onEvent(PlayerEvent.OnShowMoreDialog)
                    }
                },
                onOpenInExternalPlayer = {
                    if (!externalHandoffInProgress) {
                        externalHandoffInProgress = true
                        val timeline = viewModel.playbackTimeline.value
                        val completed = !timeline.isLive &&
                            timeline.duration > 0L &&
                            (timeline.currentPosition.toFloat() / timeline.duration.toFloat()) >= WatchProgress.COMPLETED_THRESHOLD
                        viewModel.launchInExternalPlayer(context, timeline.currentPosition) { launched ->
                            externalHandoffInProgress = false
                            if (launched && !exitDispatched) {
                                exitDispatched = true
                                val (focusSeason, focusEpisode) = uiState.returnFocusSeasonEpisode(completed)
                                currentOnBackPress(
                                    uiState.currentVideoId,
                                    focusSeason,
                                    focusEpisode,
                                    autoPlayEnabledForBack,
                                    completed
                                )
                            }
                        }
                    }
                }.takeUnless { uiState.isServerStream },
                onShowStreamInfo = {
                    restoreStreamInfoFocus = true
                    viewModel.onEvent(PlayerEvent.OnShowStreamInfo)
                },
                onResetHideTimer = {
                    viewModel.scheduleHideControls()
                    viewModel.onUserInteraction()
                },
                onHideControls = { viewModel.hideControls() },
                onBack = { exitPlayer() },
                skipButtonVisible = skipButtonActuallyVisible,
                topLeftTaken = uiState.showParentalGuide ||
                    (uiState.playerStatsHudEnabled && uiState.playerStatsHudButtonAvailable)
            )
        }

        // Aspect ratio indicator (floating pill)
        AnimatedVisibility(
            visible = uiState.showAspectRatioIndicator,
            enter = fadeIn(animationSpec = tween(200)),
            exit = fadeOut(animationSpec = tween(200)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
                .then(playerControlsDim)
        ) {
            AspectRatioIndicator(text = uiState.aspectRatioIndicatorText)
        }

        AnimatedVisibility(
            visible = uiState.showStreamSourceIndicator,
            enter = fadeIn(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
            exit = fadeOut(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 128.dp)
                .then(playerControlsDim)
        ) {
            StreamSourceIndicator(text = uiState.streamSourceIndicatorText)
        }

        partyState.party?.let { party ->
            val waitingNames = if (partyPlayback?.paused == true && partyPlayback?.waiting == true) {
                PartySync.waitingMemberIds(party, emptySet())
                    .filter { it != party.memberId }
                    .mapNotNull { id -> party.member(id)?.displayName }
            } else {
                emptyList()
            }
            val noticeText = partyNotice?.let { notice -> partyNoticeText(notice) }
            val partyPausedBehind = uiState.partyBehind && !uiState.isPlaying && !uiState.isBuffering
            PartyStatusPill(
                visible = (uiState.showControls || waitingNames.isNotEmpty() || !party.connected || noticeText != null || partyPausedBehind) &&
                    !uiState.showPartyPanel && uiState.error == null,
                members = party.members,
                message = when {
                    !party.connected -> stringResource(R.string.party_reconnecting)
                    waitingNames.isNotEmpty() -> stringResource(R.string.party_waiting_for, waitingNames.joinToString())
                    partyPlayback?.waiting == true -> stringResource(R.string.party_waiting)
                    noticeText != null -> noticeText
                    partyPausedBehind -> stringResource(R.string.party_paused_for_you)
                    uiState.partyBehind -> uiState.partyBehindMs?.let { stringResource(R.string.party_behind, formatPlaybackTime(it)) }
                    else -> null
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 28.dp)
                    .then(playerControlsDim)
            )
        }

        AnimatedVisibility(
            visible = uiState.showPlayerEngineSwitchInfo && uiState.error == null,
            enter = fadeIn(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
            exit = fadeOut(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
            modifier = Modifier
                .align(Alignment.Center)
                .zIndex(2.35f)
                .then(playerControlsDim)
        ) {
            PlayerEngineSwitchIndicator(
                title = stringResource(R.string.player_engine_switching_title),
                message = uiState.playerEngineSwitchInfoText
            )
        }

        // Seek-only overlay (progress bar + time) when controls are hidden
        AnimatedVisibility(
            visible = uiState.showSubtitleDelayOverlay &&
                !uiState.showControls &&
                uiState.error == null &&
                !uiState.showLoadingOverlay &&
                !uiState.showPauseOverlay &&
                !uiState.showSubtitleStylePanel &&
                !uiState.showEpisodesPanel &&
                !uiState.showSourcesPanel && !uiState.showChaptersPanel &&
                !uiState.showPartyPanel &&
                !uiState.showAudioOverlay &&
                !uiState.showSubtitleOverlay &&
                !uiState.showSubtitleTimingDialog &&
                !(uiState.showSpeedDialog || uiState.showDiscTitlesDialog),
            enter = fadeIn(animationSpec = tween(120)),
            exit = fadeOut(animationSpec = tween(120)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 44.dp)
                .zIndex(2.3f)
                .then(playerControlsDim)
        ) {
            SubtitleDelayOverlay(
                subtitleDelayMs = uiState.subtitleDelayMs,
                isResetButtonFocused = subtitleDelayFocusTarget == SubtitleDelayFocusTarget.RESET,
                isSyncLineButtonFocused = subtitleDelayFocusTarget == SubtitleDelayFocusTarget.SYNC_LINE,
                isSliderFocused = subtitleDelayFocusTarget == SubtitleDelayFocusTarget.SLIDER,
                resetFocusRequester = subtitleDelayResetFocusRequester,
                syncLineFocusRequester = subtitleDelaySyncLineFocusRequester,
                onResetFocused = { subtitleDelayFocusTarget = SubtitleDelayFocusTarget.RESET },
                onSyncLineFocused = { subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SYNC_LINE },
                onResetDelay = {
                    viewModel.onEvent(PlayerEvent.OnResetSubtitleDelay())
                    subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SLIDER
                },
                onOpenSyncByLine = {
                    subtitleDelayFocusTarget = SubtitleDelayFocusTarget.SLIDER
                    // Card onClick already runs on confirm KEY_UP — no trailing release
                    // to swallow. KEY_DOWN open (SYNC_LINE branch above) sets the flag.
                    viewModel.onEvent(PlayerEvent.OnShowSubtitleTimingDialog)
                }
            )
        }

        AnimatedVisibility(
            visible = seekOverlayVisible,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(150)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .reportSubtitleClearance(subtitleClearanceGapPx) { seekClearancePx = it }
                .then(playerControlsDim)
        ) {
            SeekOverlayHost(
                viewModel = viewModel,
                chapters = uiState.chapters,
                showChapterTitle = uiState.showChapterTitle
            )
        }

        // Chapters side panel (slides in from right, over a scrim)
        AnimatedVisibility(
            visible = uiState.showChaptersPanel && uiState.chapters.isNotEmpty() && uiState.error == null,
            enter = fadeIn(animationSpec = tween(120)),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }
        AnimatedVisibility(
            visible = uiState.showChaptersPanel && uiState.chapters.isNotEmpty() && uiState.error == null,
            enter = slideInHorizontally(animationSpec = tween(220), initialOffsetX = { it.towardEnd(isRtl) }),
            exit = slideOutHorizontally(animationSpec = tween(220), targetOffsetX = { it.towardEnd(isRtl) }),
            modifier = playerControlsDim
        ) {
            val chaptersTimeline by viewModel.playbackTimeline.collectAsState()
            Box(modifier = Modifier.fillMaxSize()) {
                ChaptersSidePanel(
                    chapters = uiState.chapters,
                    positionMs = chaptersTimeline.currentPosition,
                    durationMs = chaptersTimeline.duration,
                    focusRequester = chaptersFocusRequester,
                    onChapterSelected = { viewModel.onEvent(PlayerEvent.OnSelectChapter(it)) },
                    onClose = { viewModel.onEvent(PlayerEvent.OnDismissChaptersPanel) },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        // Episodes/streams side panel (slides in from right)
        AnimatedVisibility(
            visible = uiState.showEpisodesPanel && uiState.error == null &&
                !uiState.showEpisodeAutoPlayLoadingOverlay,
            enter = fadeIn(animationSpec = tween(120)),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            // Scrim (fades in/out, no slide)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }

        // Panel itself (slides in from right)
        AnimatedVisibility(
            visible = uiState.showEpisodesPanel && uiState.error == null &&
                !uiState.showEpisodeAutoPlayLoadingOverlay,
            enter = slideInHorizontally(
                animationSpec = tween(220),
                initialOffsetX = { it.towardEnd(isRtl) }
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(220),
                targetOffsetX = { it.towardEnd(isRtl) }
            ),
            modifier = playerControlsDim
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                EpisodesSidePanel(
                    uiState = uiState,
                    episodesFocusRequester = episodesFocusRequester,
                    streamsFocusRequester = streamsFocusRequester,
                    onClose = { viewModel.onEvent(PlayerEvent.OnDismissEpisodesPanel) },
                    onBackToEpisodes = { viewModel.onEvent(PlayerEvent.OnBackFromEpisodeStreams) },
                    onReloadEpisodeStreams = { viewModel.onEvent(PlayerEvent.OnReloadEpisodeStreams) },
                    onSeasonSelected = { viewModel.onEvent(PlayerEvent.OnEpisodeSeasonSelected(it)) },
                    onAddonFilterSelected = { viewModel.onEvent(PlayerEvent.OnEpisodeAddonFilterSelected(it)) },
                    onEpisodeSelected = { viewModel.onEvent(PlayerEvent.OnEpisodeSelected(it)) },
                    onEpisodeManualPlay = {
                        viewModel.onEvent(PlayerEvent.OnEpisodeSelected(it, manualSelection = true))
                    },
                    onStreamSelected = { viewModel.onEvent(PlayerEvent.OnEpisodeStreamSelected(it)) },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        // Sources panel scrim
        AnimatedVisibility(
            visible = uiState.showSourcesPanel && uiState.error == null,
            enter = fadeIn(animationSpec = tween(120)),
            exit = fadeOut(animationSpec = tween(120))
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }

        // Sources panel (slides in from right)
        AnimatedVisibility(
            visible = uiState.showSourcesPanel && uiState.error == null,
            enter = slideInHorizontally(
                animationSpec = tween(220),
                initialOffsetX = { it.towardEnd(isRtl) }
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(220),
                targetOffsetX = { it.towardEnd(isRtl) }
            ),
            modifier = playerControlsDim
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                StreamSourcesSidePanel(
                    uiState = uiState,
                    currentFilename = viewModel.playerStreamFilename(),
                    streamsFocusRequester = sourceStreamsFocusRequester,
                    onClose = {
                        if (uiState.currentStreamUrl.isNullOrBlank()) {
                            exitPlayer()
                        } else {
                            viewModel.onEvent(PlayerEvent.OnDismissSourcesPanel)
                        }
                    },
                    onReload = { viewModel.onEvent(PlayerEvent.OnReloadSourceStreams) },
                    onAddonFilterSelected = { viewModel.onEvent(PlayerEvent.OnSourceAddonFilterSelected(it)) },
                    onStreamSelected = { viewModel.onEvent(PlayerEvent.OnSourceStreamSelected(it)) },
                    onExpandStreams = { viewModel.controller.expandSourceFilteredStreamsIfNeeded() },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        AnimatedVisibility(
            visible = uiState.showPartyPanel && uiState.error == null,
            enter = fadeIn(animationSpec = tween(120)),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }

        AnimatedVisibility(
            visible = uiState.showPartyPanel && uiState.error == null,
            enter = slideInHorizontally(
                animationSpec = tween(220),
                initialOffsetX = { it.towardEnd(isRtl) }
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(220),
                targetOffsetX = { it.towardEnd(isRtl) }
            ),
            modifier = playerControlsDim
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                PartyPanel(
                    state = partyState,
                    profile = partyProfile,
                    playerMedia = viewModel.partyMedia,
                    isSupported = partyAvailable,
                    canStart = partyCanUse,
                    canShareStream = viewModel.currentPartyStream() != null,
                    onStart = { viewModel.startParty() },
                    onSwitchParty = { viewModel.switchParty() },
                    onWatchWithParty = {
                        partyState.party?.media?.let { media ->
                            viewModel.onEvent(PlayerEvent.OnDismissPartyPanel)
                            viewModel.stopAndRelease()
                            onOpenPartyMedia(media)
                        }
                    },
                    onLeave = {
                        viewModel.onEvent(PlayerEvent.OnDismissPartyPanel)
                        viewModel.party.leave()
                    },
                    onEnd = {
                        viewModel.onEvent(PlayerEvent.OnDismissPartyPanel)
                        viewModel.party.end()
                    },
                    onRemove = { member -> viewModel.party.removeMember(member.id) },
                    onHostOnlyChange = { enabled -> viewModel.party.setHostOnly(enabled) },
                    onSharingChange = { enabled -> viewModel.party.setSharing(enabled) },
                    behindMs = if (uiState.partyBehind) uiState.partyBehindMs ?: 0L else null,
                    onCatchUp = {
                        viewModel.catchUpParty()
                        viewModel.onEvent(PlayerEvent.OnDismissPartyPanel)
                    },
                    onClose = { viewModel.onEvent(PlayerEvent.OnDismissPartyPanel) },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        // Subtitle style panel scrim
        AnimatedVisibility(
            visible = uiState.showSubtitleStylePanel && uiState.error == null,
            enter = fadeIn(animationSpec = tween(120)),
            exit = fadeOut(animationSpec = tween(120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
            )
        }

        // Subtitle style panel
        AnimatedVisibility(
            visible = uiState.showSubtitleStylePanel && uiState.error == null,
            enter = slideInVertically(
                animationSpec = tween(220),
                initialOffsetY = { -it }
            ),
            exit = slideOutVertically(
                animationSpec = tween(220),
                targetOffsetY = { -it }
            ),
            modifier = playerControlsDim
        ) {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                val isUsingMpv = uiState.internalPlayerEngine == InternalPlayerEngine.MVP_PLAYER
                val supportsAssStyleCustomization = uiState.isAssSubtitleSelected && isUsingMpv
                val isAssStyleRestricted = uiState.isAssSubtitleStyleActive &&
                    !(supportsAssStyleCustomization && uiState.editableSubtitleStyle.customizeAss)

                SubtitleStyleSidePanel(
                    subtitleStyle = uiState.editableSubtitleStyle,
                    isEditingHdrStyle = uiState.isEditingHdrSubtitleStyle,
                    onEvent = { event ->
                        val allowed = !isAssStyleRestricted ||
                            event is PlayerEvent.OnSetSubtitleSize ||
                            (supportsAssStyleCustomization && event is PlayerEvent.OnSetSubtitleCustomizeAss)
                        if (allowed) viewModel.onEvent(event)
                    },
                    isStyleDisabledByLibass = isAssStyleRestricted,
                    supportsAssStyleCustomization = supportsAssStyleCustomization,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                )
            }
        }

        // Audio track dialog
        AudioSelectionOverlay(
            visible = uiState.showAudioOverlay,
            tracks = uiState.serverAudioTracks.ifEmpty { uiState.audioTracks },
            selectedIndex = uiState.serverAudioTracks.firstOrNull { it.isSelected }?.index ?: uiState.selectedAudioTrackIndex,
            audioDelayMs = uiState.audioDelayMs,
            audioAmplificationDb = uiState.audioAmplificationDb,
            isAmplificationAvailable = uiState.isAudioAmplificationAvailable,
            persistAmplification = uiState.persistAudioAmplification,
            centerMixLevelDb = uiState.centerMixLevelDb,
            isCenterMixAvailable = uiState.isCenterMixAvailable,
            nightMode = uiState.nightMode,
            isNightModeAvailable = uiState.isNightModeAvailable,
            onTrackSelected = { viewModel.onEvent(PlayerEvent.OnSelectAudioTrack(it)) },
            onAudioDelayChange = { viewModel.onEvent(PlayerEvent.OnSetAudioDelayMs(it)) },
            onAmplificationChange = { viewModel.onEvent(PlayerEvent.OnSetAudioAmplificationDb(it)) },
            onPersistAmplificationChange = {
                viewModel.onEvent(PlayerEvent.OnSetPersistAudioAmplification(it))
            },
            onCenterMixLevelChange = {
                viewModel.onEvent(PlayerEvent.OnSetCenterMixLevelDb(it))
            },
            onNightModeChange = { viewModel.onEvent(PlayerEvent.OnSetNightMode(it)) },
            onDismiss = { viewModel.onEvent(PlayerEvent.OnDismissTransientOverlay) },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2.6f)
                .then(playerControlsDim)
        )

        SubtitleSelectionOverlay(
            visible = uiState.showSubtitleOverlay,
            internalTracks = uiState.serverSubtitleTracks.ifEmpty { uiState.subtitleTracks },
            selectedInternalIndex = if (uiState.serverSubtitleTracks.isEmpty()) {
                uiState.selectedSubtitleTrackIndex
            } else {
                uiState.serverSubtitleTracks.firstOrNull { it.isSelected }?.index ?: -1
            },
            addonSubtitles = uiState.addonSubtitles,
            selectedAddonSubtitle = uiState.selectedAddonSubtitle,
            subtitleStyle = uiState.editableSubtitleStyle,
            isEditingHdrStyle = uiState.isEditingHdrSubtitleStyle,
            subtitleDelayMs = uiState.subtitleDelayMs,
            installedSubtitleAddonOrder = uiState.installedSubtitleAddonOrder,
            isLoadingAddons = uiState.isLoadingAddonSubtitles,
            useLibass = uiState.useLibass,
            isUsingMpv = uiState.internalPlayerEngine == InternalPlayerEngine.MVP_PLAYER,
            onInternalTrackSelected = { viewModel.onEvent(PlayerEvent.OnSelectSubtitleTrack(it)) },
            onAddonSubtitleSelected = { viewModel.onEvent(PlayerEvent.OnSelectAddonSubtitle(it)) },
            onDisableSubtitles = { viewModel.onEvent(PlayerEvent.OnDisableSubtitles) },
            isSyncPanelOpen = uiState.subtitleSyncPanel != null,
            onOpenSyncPanel = { viewModel.onEvent(PlayerEvent.OnOpenSubtitleSyncPanel) },
            onEvent = { viewModel.onEvent(it) },
            onDismiss = { viewModel.onEvent(PlayerEvent.OnDismissTransientOverlay) },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2.6f)
                .then(playerControlsDim)
        )

        var lastSubtitleSyncPanel by remember { mutableStateOf<SubtitleSyncPanelState?>(null) }
        uiState.subtitleSyncPanel?.let { lastSubtitleSyncPanel = it }
        AnimatedVisibility(
            visible = uiState.subtitleSyncPanel != null && uiState.showSubtitleOverlay && uiState.error == null,
            enter = slideInHorizontally(animationSpec = tween(220), initialOffsetX = { it.towardEnd(isRtl) }),
            exit = slideOutHorizontally(animationSpec = tween(220), targetOffsetX = { it.towardEnd(isRtl) }),
            modifier = Modifier
                .zIndex(2.7f)
                .then(playerControlsDim)
        ) {
            val subtitleSyncTimeline by viewModel.playbackTimeline.collectAsState()
            Box(modifier = Modifier.fillMaxSize()) {
                lastSubtitleSyncPanel?.let { panel ->
                    SubtitleSyncSidePanel(
                        panel = panel,
                        positionMs = subtitleSyncTimeline.currentPosition,
                        userDelayMs = uiState.subtitleDelayMs,
                        isOpen = uiState.subtitleSyncPanel != null,
                        focusRequester = subtitleSyncFocusRequester,
                        onAction = { viewModel.onEvent(PlayerEvent.OnApplySubtitleSyncAction(it)) },
                        onClose = { viewModel.onEvent(PlayerEvent.OnDismissSubtitleSyncPanel) },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }

        PlayerOverlayScaffold(
            visible = uiState.showSubtitleTimingDialog &&
                uiState.error == null &&
                !uiState.showLoadingOverlay &&
                !uiState.showPauseOverlay &&
                !uiState.showEpisodesPanel &&
                !uiState.showSourcesPanel && !uiState.showChaptersPanel &&
                !uiState.showPartyPanel &&
                !uiState.showAudioOverlay &&
                !uiState.showSubtitleOverlay &&
                !uiState.showSubtitleStylePanel &&
                !uiState.showSubtitleDelayOverlay &&
                !(uiState.showSpeedDialog || uiState.showDiscTitlesDialog) &&
                !uiState.showMoreDialog,
            onDismiss = { viewModel.onEvent(PlayerEvent.OnDismissSubtitleTimingDialog) },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2.35f)
                .then(playerControlsDim),
            captureKeys = false,
            contentPadding = PaddingValues(top = 44.dp)
        ) {
            SubtitleTimingDialogHost(
                viewModel = viewModel,
                modifier = Modifier.align(Alignment.TopCenter),
                subtitleDelayMs = uiState.subtitleDelayMs,
                selectedAddonSubtitle = uiState.selectedAddonSubtitle,
                cues = uiState.subtitleAutoSyncCues,
                capturedVideoMs = uiState.subtitleAutoSyncCapturedVideoMs,
                statusMessage = uiState.subtitleAutoSyncStatus,
                errorMessage = uiState.subtitleAutoSyncError,
                isLoadingCues = uiState.subtitleAutoSyncLoading,
                onCaptureNow = { viewModel.onEvent(PlayerEvent.OnCaptureSubtitleAutoSyncTime) },
                onCueSelected = { cue ->
                    viewModel.onEvent(PlayerEvent.OnApplySubtitleAutoSyncCue(cue.startTimeMs))
                }
            )
        }

        if (uiState.showDiscTitlesDialog) {
            DiscTitlesDialog(
                titles = uiState.discTitles,
                currentTitle = uiState.currentDiscTitle,
                onTitleSelected = { viewModel.onEvent(PlayerEvent.OnSelectDiscTitle(it)) },
                onDismiss = { viewModel.onEvent(PlayerEvent.OnDismissTransientOverlay) }
            )
        }

        if (uiState.showSpeedDialog) {
            SpeedSelectionDialog(
                currentSpeed = uiState.playbackSpeed,
                onSpeedSelected = { viewModel.onEvent(PlayerEvent.OnSetPlaybackSpeed(it)) },
                onDismiss = { viewModel.onEvent(PlayerEvent.OnDismissTransientOverlay) },
                brightness = uiState.playerControlsBrightness
            )
        }
    }
}

@Composable
private fun MpvPlayerSurface(
    viewModel: PlayerViewModel,
    isPlaying: Boolean,
    isBuffering: Boolean,
    aspectMode: AspectMode,
    subtitleStyle: SubtitleStyleSettings,
    assSubtitleStyle: SubtitleStyleSettings,
    subtitleLiftPx: Float,
    subtitleTrackKey: Any?,
    onSubtitleTextMetricsChanged: (SubtitleTextMetrics?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestAspectMode by rememberUpdatedState(aspectMode)
    val latestSubtitleStyle by rememberUpdatedState(subtitleStyle)
    val latestMetricsCallback by rememberUpdatedState(onSubtitleTextMetricsChanged)
    val mpvView = remember(context) {
        NuvioMpvSurfaceView(context).apply {
            isFocusable = false
            isFocusableInTouchMode = false
        }
    }

    AndroidView(
        factory = { mpvView },
        modifier = modifier.focusProperties { canFocus = false }
    )

    DisposableEffect(viewModel, mpvView) {
        viewModel.attachMpvView(mpvView)
        onDispose {
            viewModel.attachMpvView(null)
        }
    }

    DisposableEffect(mpvView) {
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            mpvView.applyAspectMode(latestAspectMode)
            latestMetricsCallback(mpvView.subtitleTextMetrics(latestSubtitleStyle))
        }
        mpvView.addOnLayoutChangeListener(listener)
        onDispose {
            mpvView.removeOnLayoutChangeListener(listener)
        }
    }

    LaunchedEffect(mpvView, isPlaying, isBuffering) {
        val shouldKeepScreenOn = isPlaying || isBuffering
        if (mpvView.keepScreenOn != shouldKeepScreenOn) {
            mpvView.keepScreenOn = shouldKeepScreenOn
        }
    }

    LaunchedEffect(mpvView, aspectMode) {
        mpvView.applyAspectMode(aspectMode)
    }

    LaunchedEffect(mpvView, subtitleStyle, assSubtitleStyle, subtitleLiftPx) {
        val height = mpvView.height
        mpvView.subtitleLiftFraction = if (subtitleLiftPx > 0f && height > 0) {
            (subtitleLiftPx / height).toDouble()
        } else {
            0.0
        }
        mpvView.applySubtitleStyle(subtitleStyle, assSubtitleStyle)
    }

    LaunchedEffect(mpvView, subtitleStyle, subtitleTrackKey) {
        latestMetricsCallback(mpvView.subtitleTextMetrics(subtitleStyle))
    }
}

@Composable
private fun ExoPlayerSurface(
    player: ExoPlayer,
    controller: PlayerRuntimeController,
    isPlaying: Boolean,
    isBuffering: Boolean,
    aspectMode: AspectMode,
    tunnelingEnabled: Boolean,
    tunneledSurfaceFill: Boolean,
    useLibass: Boolean,
    libassRenderMode: LibassRenderMode,
    libassOverlayHidden: Boolean,
    letterboxMaskEnabled: Boolean,
    subtitleStyle: SubtitleStyleSettings,
    assSubtitleStyle: SubtitleStyleSettings,
    subtitleLiftPx: Float,
    onBindSubtitleView: (androidx.media3.ui.SubtitleView?) -> Unit = {},
    onSubtitleTextMetricsChanged: (SubtitleTextMetrics?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestAspectMode by rememberUpdatedState(aspectMode)
    val latestTunnelingEnabled by rememberUpdatedState(tunnelingEnabled)
    val latestTunneledSurfaceFill by rememberUpdatedState(tunneledSurfaceFill)
    val latestBindSubtitleView by rememberUpdatedState(onBindSubtitleView)
    val latestSubtitleStyle by rememberUpdatedState(subtitleStyle)
    val latestAssSubtitleStyle by rememberUpdatedState(assSubtitleStyle)
    val latestSubtitleLiftPx by rememberUpdatedState(subtitleLiftPx)
    val latestMetricsCallback by rememberUpdatedState(onSubtitleTextMetricsChanged)
    val playerView = remember(context, player) {
        PlayerView(context).apply {
            useController = false
            isFocusable = false
            isFocusableInTouchMode = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            keepScreenOn = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
            enableComposeSurfaceSyncWorkaroundIfAvailable()
            this.player = player
        }
    }

    AndroidView(
        factory = { playerView },
        modifier = modifier.focusProperties { canFocus = false },
        update = {
            it.syncLibassOverlay(
                player = player,
                enabled = useLibass && !libassOverlayHidden,
                renderMode = libassRenderMode
            )
            it.syncLetterboxMask(
                letterboxMaskEnabled && useLibass && libassRenderMode == LibassRenderMode.OVERLAY
            )
            latestBindSubtitleView(it.subtitleView)
        }
    )

    DisposableEffect(playerView, player) {
        if (playerView.player !== player) {
            playerView.player = player
        }
        latestBindSubtitleView(playerView.subtitleView)
        onDispose {
            latestBindSubtitleView(null)
            if (playerView.player === player) {
                playerView.player = null
            }
        }
    }

    DisposableEffect(playerView) {
        controller.exoPlayerView = playerView
        onDispose {
            if (controller.exoPlayerView === playerView) {
                controller.exoPlayerView = null
            }
        }
    }

    DisposableEffect(player, playerView) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                controller.videoAspectRatio = if (videoSize.width > 0 && videoSize.height > 0) {
                    videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio / videoSize.height.toFloat()
                } else {
                    0f
                }
                playerView.post {
                    playerView.syncExoSurfaceLayout(
                        tunnelingEnabled = latestTunnelingEnabled,
                        tunneledSurfaceFill = latestTunneledSurfaceFill,
                        aspectMode = latestAspectMode
                    )
                }
            }

            override fun onRenderedFirstFrame() {
                playerView.post {
                    playerView.syncExoSurfaceLayout(
                        tunnelingEnabled = latestTunnelingEnabled,
                        tunneledSurfaceFill = latestTunneledSurfaceFill,
                        aspectMode = latestAspectMode
                    )
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                // Re-apply subtitle style when tracks change so style is applied
                // even when subtitles are enabled after initial player setup.
                playerView.post {
                    playerView.applySubtitleStyleIfNeeded(
                        latestSubtitleStyle,
                        latestAssSubtitleStyle,
                        latestSubtitleLiftPx,
                        force = true
                    )
                }
            }
        }
        player.addListener(listener)
        playerView.post {
            playerView.syncExoSurfaceLayout(
                tunnelingEnabled = latestTunnelingEnabled,
                tunneledSurfaceFill = latestTunneledSurfaceFill,
                aspectMode = latestAspectMode
            )
        }
        onDispose {
            player.removeListener(listener)
        }
    }

    DisposableEffect(playerView) {
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            playerView.post {
                playerView.syncExoSurfaceLayout(
                    tunnelingEnabled = latestTunnelingEnabled,
                    tunneledSurfaceFill = latestTunneledSurfaceFill,
                    aspectMode = latestAspectMode
                )
            }
        }
        val removeListener = addExoAspectLayoutChangeListener(playerView, listener)
        onDispose {
            removeListener()
        }
    }

    LaunchedEffect(playerView, isPlaying, isBuffering) {
        val shouldKeepScreenOn = isPlaying || isBuffering
        if (playerView.keepScreenOn != shouldKeepScreenOn) {
            playerView.keepScreenOn = shouldKeepScreenOn
        }
    }

    LaunchedEffect(playerView, aspectMode, tunnelingEnabled, tunneledSurfaceFill) {
        playerView.syncExoSurfaceLayout(
            tunnelingEnabled = tunnelingEnabled,
            tunneledSurfaceFill = tunneledSurfaceFill,
            aspectMode = aspectMode
        )
    }

    LaunchedEffect(playerView, player, useLibass, libassRenderMode, libassOverlayHidden) {
        playerView.syncLibassOverlay(
            player = player,
            enabled = useLibass && !libassOverlayHidden,
            renderMode = libassRenderMode
        )
    }

    DisposableEffect(playerView) {
        val callback: (SubtitleTextMetrics?) -> Unit = { latestMetricsCallback(it) }
        playerView.setTag(R.id.player_view_subtitle_metrics_callback_tag, callback)
        onDispose {
            playerView.setTag(R.id.player_view_subtitle_metrics_callback_tag, null)
        }
    }

    LaunchedEffect(playerView, subtitleStyle, assSubtitleStyle, subtitleLiftPx) {
        playerView.applySubtitleStyleIfNeeded(subtitleStyle, assSubtitleStyle, subtitleLiftPx)
    }
}

private fun PlayerView.enableComposeSurfaceSyncWorkaroundIfAvailable() {
    runCatching {
        javaClass
            .getMethod("setEnableComposeSurfaceSyncWorkaround", java.lang.Boolean.TYPE)
            .invoke(this, false)
    }
}

private fun PlayerView.applyExoAspectMode(mode: AspectMode) {
    setTag(R.id.player_view_aspect_mode_tag, mode)
    applyExoAspectMode(this, mode)
}

private fun PlayerView.syncExoSurfaceLayout(
    tunnelingEnabled: Boolean,
    tunneledSurfaceFill: Boolean,
    aspectMode: AspectMode
) {
    val targetResizeMode = PlayerDisplayModeUtils.exoSurfaceResizeMode(
        tunnelingEnabled = tunnelingEnabled,
        tunneledSurfaceFill = tunneledSurfaceFill
    )
    if (resizeMode != targetResizeMode) {
        resizeMode = targetResizeMode
    }
    val appliedAspectMode = aspectModeAppliedToExoSurface(tunnelingEnabled, aspectMode)
    applyExoAspectMode(appliedAspectMode)
    setTag(
        R.id.player_view_libass_geometry_context_tag,
        LibassOverlayGeometryContext(
            requestedAspectMode = aspectMode,
            appliedAspectMode = appliedAspectMode,
            tunnelingEnabled = tunnelingEnabled,
            tunneledSurfaceFill = tunneledSurfaceFill
        )
    )
    syncLibassOverlayGeometry()
    reportSubtitleTextMetrics()
}

private data class LibassOverlayGeometryContext(
    val requestedAspectMode: AspectMode,
    val appliedAspectMode: AspectMode,
    val tunnelingEnabled: Boolean,
    val tunneledSurfaceFill: Boolean
)

private const val LIBASS_OVERLAY_GEOMETRY_TAG = "LibassOverlayGeometry"

private fun PlayerView.syncLibassOverlayGeometry() {
    val overlay = findViewById<android.widget.FrameLayout>(R.id.libass_overlay_container_gl)
    val assOverlayView = overlay?.findAssOverlayChild()
    val contentFrame = findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
    val exoPlayer = player as? ExoPlayer
    val assHandler = exoPlayer?.getAssHandlerCompat()
    val context = getTag(R.id.player_view_libass_geometry_context_tag) as? LibassOverlayGeometryContext
    val videoSize = exoPlayer?.videoSize
    val overlayWidth = overlay?.width ?: 0
    val overlayHeight = overlay?.height ?: 0
    val videoBounds = contentFrame?.let(::transformedChildBoundsInParent)
    val margins = videoBounds?.let { libassOverlayMargins(overlayWidth, overlayHeight, it) }

    if (assOverlayView == null || assHandler == null || margins == null) {
        logLibassOverlayGeometry(
            "event=skip overlay=${overlayWidth}x${overlayHeight} hasOverlay=${assOverlayView != null} " +
                "handler=${assHandler != null} videoBounds=$videoBounds"
        )
        return
    }

    assHandler.setMargins(margins.top, margins.bottom, margins.left, margins.right)
    assHandler.setUseMargins(false)
    assOverlayView.invalidateSubtitles()
    logLibassOverlayGeometry(
        "event=apply requested=${context?.requestedAspectMode} applied=${context?.appliedAspectMode} " +
            "tunneling=${context?.tunnelingEnabled} tunneledFill=${context?.tunneledSurfaceFill} " +
            "overlay=${overlayWidth}x${overlayHeight} video=${videoSize?.width}x${videoSize?.height} " +
            "par=${videoSize?.pixelWidthHeightRatio} content=${describeRect(videoBounds)} " +
            "margins=top:${margins.top},bottom:${margins.bottom},left:${margins.left},right:${margins.right}"
    )
}

private fun PlayerView.logLibassOverlayGeometry(message: String) {
    if (!BuildConfig.IS_DEBUG_BUILD) return
    if (getTag(R.id.player_view_libass_geometry_snapshot_tag) == message) return
    setTag(R.id.player_view_libass_geometry_snapshot_tag, message)
    Log.d(LIBASS_OVERLAY_GEOMETRY_TAG, message)
}

private fun describeRect(rect: RectF?): String =
    rect?.let { "${it.left},${it.top},${it.right},${it.bottom}" } ?: "null"

private data class SubtitleAppliedConfig(
    val style: SubtitleStyleSettings,
    val assSize: Int,
    val isAss: Boolean,
    val liftPx: Float
)

private val SUBTITLE_CONTROLS_LIFT = 130.dp
private val SUBTITLE_CONTROLS_GAP = 8.dp
private val SUBTITLE_TITLE_MARGIN = 16.dp
private const val EXO_SUBTITLE_INNER_PADDING_RATIO = 0.125f

@Composable
private fun SubtitleLiftEffect(
    viewModel: PlayerViewModel,
    selectedSubtitleTrackIndex: Int,
    selectedAddonSubtitle: Subtitle?,
    renderedSubtitleStyle: SubtitleStyleSettings,
    subtitleTextMetrics: SubtitleTextMetrics?,
    previewConfiguredSubtitlePosition: Boolean,
    playerControlsVisible: Boolean,
    isPlaying: Boolean,
    subtitleControlsClearancePx: Float,
    progressBarSubtitleClearancePx: Float,
    controlsTitleRightPx: Float,
    controlsIconsLeftPx: Float,
    fallbackSubtitleLiftPx: Float,
    skipButtonActuallyVisible: Boolean,
    skipClearancePx: FloatState,
    postPlayVisible: Boolean,
    postPlayClearancePx: Float,
    seekOverlayVisible: Boolean,
    seekClearancePx: Float,
    onSubtitleLiftChanged: (Float) -> Unit
) {
    val latestOnSubtitleLiftChanged by rememberUpdatedState(onSubtitleLiftChanged)
    val subtitleCueState by viewModel.controller.subtitleCueTracker.state.collectAsState()
    val styledSubtitleTypeface = rememberSubtitleTypeface(renderedSubtitleStyle.fontId)
    val measuredSubtitleTextMetrics = remember(
        subtitleTextMetrics,
        renderedSubtitleStyle.usesStyledRenderer,
        styledSubtitleTypeface
    ) {
        subtitleTextMetrics?.let { metrics ->
            if (renderedSubtitleStyle.usesStyledRenderer) metrics.forStyledRenderer(styledSubtitleTypeface) else metrics
        }
    }
    val subtitleWidthKey = listOf(selectedSubtitleTrackIndex, selectedAddonSubtitle, measuredSubtitleTextMetrics)
    // Only the line on screen matters: the hold below keeps the lift from dropping while the controls stay up.
    val subtitleMeasurePaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val subtitleBlockPx = remember(subtitleWidthKey, subtitleCueState) {
        measuredSubtitleTextMetrics?.let { metrics ->
            subtitleLineWidthForLiftPx(subtitleCueState) { measureSubtitleBlockPx(subtitleMeasurePaint, it, metrics) }
        }
    }
    val subtitleTitleMarginPx = with(LocalDensity.current) { SUBTITLE_TITLE_MARGIN.toPx() }
    val subtitleFitsBesideControls = measuredSubtitleTextMetrics?.let {
        subtitleFitsBesideControls(
            subtitleBlockPx, it.centerXPx, controlsTitleRightPx, controlsIconsLeftPx, subtitleTitleMarginPx
        )
    } == true
    val effectiveControlsClearancePx = effectiveSubtitleControlsClearancePx(
        fullClearancePx = subtitleControlsClearancePx,
        progressBarClearancePx = progressBarSubtitleClearancePx,
        fitsBesideControls = subtitleFitsBesideControls
    )
    var heldControlsClearancePx by remember { mutableFloatStateOf(0f) }
    val controlsClearanceMeasured = playerControlsVisible && subtitleControlsClearancePx > 0f && controlsIconsLeftPx > 0f
    LaunchedEffect(controlsClearanceMeasured, effectiveControlsClearancePx) {
        heldControlsClearancePx = if (controlsClearanceMeasured) {
            maxOf(heldControlsClearancePx, effectiveControlsClearancePx)
        } else {
            0f
        }
    }
    val targetSubtitleLiftPx = computeSubtitleLiftPx(
        previewConfiguredPosition = previewConfiguredSubtitlePosition,
        controlsVisible = controlsClearanceMeasured,
        controlsClearancePx = maxOf(heldControlsClearancePx, effectiveControlsClearancePx),
        fallbackControlsLiftPx = fallbackSubtitleLiftPx,
        skipVisible = skipButtonActuallyVisible,
        skipClearancePx = skipClearancePx.floatValue,
        postPlayVisible = postPlayVisible,
        postPlayClearancePx = postPlayClearancePx,
        seekVisible = seekOverlayVisible,
        seekClearancePx = seekClearancePx
    )
    var subtitleLiftPx by remember { mutableFloatStateOf(0f) }
    var pendingDropCueVersion by remember { mutableStateOf<Long?>(null) }
    var subtitleDropTimedOut by remember { mutableStateOf(false) }
    var controlsHideAnimationFinished by remember { mutableStateOf(false) }
    LaunchedEffect(playerControlsVisible) {
        controlsHideAnimationFinished = false
        if (!playerControlsVisible) {
            delay(PLAYER_CONTROLS_FADE_DURATION_MS.toLong())
            controlsHideAnimationFinished = true
        }
    }
    val applySubtitleLiftImmediately = shouldApplySubtitleLiftImmediately(
        isPlaying = isPlaying,
        previewConfiguredPosition = previewConfiguredSubtitlePosition,
        controlsVisible = playerControlsVisible || !controlsHideAnimationFinished
    )
    LaunchedEffect(
        targetSubtitleLiftPx,
        subtitleCueState,
        applySubtitleLiftImmediately,
        subtitleDropTimedOut
    ) {
        val decision = nextSubtitleLift(
            targetLiftPx = targetSubtitleLiftPx,
            appliedLiftPx = subtitleLiftPx,
            cueVersion = subtitleCueState.version,
            cueVisible = subtitleCueState.visible,
            applyImmediately = applySubtitleLiftImmediately,
            pendingDropCueVersion = pendingDropCueVersion,
            dropTimedOut = subtitleDropTimedOut
        )
        subtitleLiftPx = decision.appliedLiftPx
        latestOnSubtitleLiftChanged(decision.appliedLiftPx)
        pendingDropCueVersion = decision.pendingDropCueVersion
        if (decision.pendingDropCueVersion == null) subtitleDropTimedOut = false
    }
    LaunchedEffect(pendingDropCueVersion) {
        if (pendingDropCueVersion != null) {
            delay(SUBTITLE_LIFT_DROP_TIMEOUT_MS)
            subtitleDropTimedOut = true
        }
    }
}

@Composable
private fun StyledSubtitleOverlayHost(
    viewModel: PlayerViewModel,
    style: SubtitleStyleSettings,
    textSizePx: Float,
    liftPx: Float,
    modifier: Modifier = Modifier
) {
    val styledSubtitleCues by viewModel.controller.styledSubtitles.cues.collectAsState()
    StyledSubtitleOverlay(
        cues = styledSubtitleCues,
        style = style,
        textSizePx = textSizePx,
        liftPx = liftPx,
        modifier = modifier
    )
}

@Composable
private fun Modifier.reportRightEdge(key: String, rights: MutableMap<String, Float>): Modifier {
    DisposableEffect(key, rights) {
        onDispose { rights.remove(key) }
    }
    return onGloballyPositioned { rights[key] = it.boundsInWindow().right }
}

private fun Modifier.reportSubtitleClearance(gapPx: Float, onClearance: (Float) -> Unit): Modifier =
    onGloballyPositioned { coordinates ->
        val rootHeight = coordinates.findRootCoordinates().size.height
        if (rootHeight > 0 && coordinates.size.height > 0) {
            onClearance((rootHeight - coordinates.boundsInRoot().top + gapPx).coerceAtLeast(0f))
        }
    }

private fun PlayerView.isAssOrSsaSubtitleSelected(): Boolean =
    PlayerSubtitleUtils.isAssOrSsaSelected(
        tracks = player?.currentTracks,
        sidecarKey = subtitleView?.getTag(R.id.player_view_sidecar_generation_tag) as? String,
        hasExternalLibassTrack = (player as? ExoPlayer)?.getAssHandlerCompat()?.hasExternalTrack() == true
    )

private fun PlayerView.applySubtitleStyleIfNeeded(
    subtitleStyle: SubtitleStyleSettings,
    assSubtitleStyle: SubtitleStyleSettings,
    liftPx: Float,
    force: Boolean = false
) {
    val isAss = isAssOrSsaSubtitleSelected()
    val config = SubtitleAppliedConfig(subtitleStyle, assSubtitleStyle.size, isAss, liftPx)
    if (!force && getTag(R.id.player_view_subtitle_style_tag) == config) {
        return
    }
    (player as? ExoPlayer)?.getAssHandlerCompat()?.applyAssFontScaleCompat(
        (assSubtitleStyle.size / 100f).coerceIn(0.5f, 3.0f)
    )
    findViewById<android.widget.FrameLayout>(R.id.libass_overlay_container_gl)
        ?.findAssOverlayChild()
        ?.invalidateSubtitles()
    // ASS/SSA tracks are drawn by the libass overlay at their own script position and ignore the
    // SubtitleView padding, so lift that overlay with a translation (layout does not reset it).
    findViewById<android.view.View>(R.id.libass_overlay_container_gl)?.animate()
        ?.translationY(-liftPx)?.setDuration(150)?.start()
    val subView = subtitleView
    if (subView == null) {
        // SubtitleView not yet available (no track selected yet). Don't set the
        // tag so that when subtitles become active the style is re-applied.
        return
    }
    setTag(R.id.player_view_subtitle_style_tag, config)
    subView.apply {
        val scaledFontSize = SUBTITLE_BASE_TEXT_SP * (subtitleStyle.size / 100f)
        setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, scaledFontSize)
        setApplyEmbeddedFontSizes(false)

        val typeface = if (subtitleStyle.bold) {
            android.graphics.Typeface.DEFAULT_BOLD
        } else {
            android.graphics.Typeface.DEFAULT
        }

        val edgeType = if (subtitleStyle.outlineEnabled) {
            androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE
        } else {
            androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_NONE
        }

        setStyle(
            androidx.media3.ui.CaptionStyleCompat(
                subtitleStyle.textColor,
                subtitleStyle.backgroundColor,
                android.graphics.Color.TRANSPARENT,
                edgeType,
                subtitleStyle.outlineColor,
                typeface
            )
        )

        setApplyEmbeddedStyles(!isAss)

        val applyPosition = {
            // Lift through the view's bottom padding: cues that carry their own line position ignore
            // setBottomPaddingFraction, which left subtitles drawn over the controls.
            val placement = subtitleBottomPlacement(height, subtitleStyle.verticalOffset, 0f)
            setPadding(paddingLeft, paddingTop, paddingRight, maxOf(placement.paddingPx, liftPx.toInt()))
            setBottomPaddingFraction(placement.fraction)
        }
        if (height > 0) applyPosition() else post { applyPosition() }
    }
    if (subView.width > 0) reportSubtitleTextMetrics() else post { reportSubtitleTextMetrics() }
}

private fun PlayerView.reportSubtitleTextMetrics() {
    @Suppress("UNCHECKED_CAST")
    val callback = getTag(R.id.player_view_subtitle_metrics_callback_tag) as? (SubtitleTextMetrics?) -> Unit ?: return
    callback(exoSubtitleTextMetrics())
}

private fun PlayerView.exoSubtitleTextMetrics(): SubtitleTextMetrics? {
    val applied = getTag(R.id.player_view_subtitle_style_tag) as? SubtitleAppliedConfig ?: return null
    if (applied.isAss) return null
    val subView = subtitleView ?: return null
    if (subView.width <= 0) return null
    val textSizePx = android.util.TypedValue.applyDimension(
        android.util.TypedValue.COMPLEX_UNIT_SP,
        SUBTITLE_BASE_TEXT_SP * (applied.style.size / 100f),
        resources.displayMetrics
    )
    val innerPaddingPx = textSizePx * EXO_SUBTITLE_INNER_PADDING_RATIO
    val location = IntArray(2)
    subView.getLocationInWindow(location)
    return SubtitleTextMetrics(
        textSizePx = textSizePx,
        bold = applied.style.bold,
        scaleX = 1f,
        innerPaddingPx = innerPaddingPx,
        wrapWidthPx = (subView.width - subView.paddingLeft - subView.paddingRight - innerPaddingPx * 2f).coerceAtLeast(0f),
        centerXPx = location[0] + subView.width / 2f
    )
}

private fun measureSubtitleBlockPx(
    paint: android.graphics.Paint,
    text: String,
    metrics: SubtitleTextMetrics
): Float {
    paint.textSize = metrics.textSizePx
    paint.typeface = android.graphics.Typeface.create(
        metrics.typeface ?: android.graphics.Typeface.DEFAULT,
        if (metrics.bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
    )
    return subtitleBlockWidthPx(text, metrics) { paint.measureText(it) }
}

private fun PlayerView.syncLibassOverlay(
    player: ExoPlayer,
    enabled: Boolean,
    renderMode: LibassRenderMode = LibassRenderMode.VIDEO_EFFECT
) {
    val containerId = R.id.libass_overlay_container_gl
    val overlayContainer = findViewById<android.widget.FrameLayout>(containerId) ?: return
    // Overlay is needed when libass is enabled AND the user chose OVERLAY mode.
    // OVERLAY mode skips setVideoEffects entirely so HDR passthrough is preserved.
    // VIDEO_EFFECT (default) draws subtitles onto the video frame - no overlay needed.
    val needsOverlay = enabled && renderMode == LibassRenderMode.OVERLAY
    val boundPlayer = getTag(R.id.libass_overlay_bound_player) as? ExoPlayer
    val hasOverlayChild = overlayContainer.hasAssOverlayChild()

    if (!needsOverlay) {
        if (hasOverlayChild) {
            overlayContainer.removeAssOverlayChildren()
        }
        if (boundPlayer != null) {
            boundPlayer.getAssHandlerCompat()?.videoFrameCallback = null
            setTag(R.id.libass_overlay_bound_player, null)
        }
        return
    }

    val assHandler = player.getAssHandlerCompat() ?: return
    if (boundPlayer === player && hasOverlayChild) {
        return
    }

    overlayContainer.removeAssOverlayChildren()
    // SurfaceView with atlas GL pipeline for best performance.
    // AssPositionRenderer provides position updates when VideoFrameMetadataListener
    // is not active (tunneled playback).
    val surfaceView = AssSubtitleSurfaceView(overlayContainer.context, assHandler)
    assHandler.videoFrameCallback = { presentationTimeUs, releaseTimeNs ->
        surfaceView.requestRender(presentationTimeUs, releaseTimeNs)
    }
    overlayContainer.addView(
        surfaceView,
        android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
    )
    setTag(R.id.libass_overlay_bound_player, player)
    post { syncLibassOverlayGeometry() }
}

private fun android.widget.FrameLayout.hasAssOverlayChild(): Boolean {
    for (index in 0 until childCount) {
        val child = getChildAt(index)
        if (child is AssSubtitleSurfaceView) {
            return true
        }
    }
    return false
}

private fun android.widget.FrameLayout.findAssOverlayChild(): AssSubtitleSurfaceView? {
    for (index in 0 until childCount) {
        val child = getChildAt(index)
        if (child is AssSubtitleSurfaceView) {
            return child
        }
    }
    return null
}

private fun android.widget.FrameLayout.removeAssOverlayChildren() {
    for (index in childCount - 1 downTo 0) {
        val child = getChildAt(index)
        if (child is AssSubtitleSurfaceView) {
            removeViewAt(index)
        }
    }
}

@Composable
private fun PlayerControlsOverlay(
    uiState: PlayerUiState,
    playerBadges: List<StreamBadge>,
    viewModel: PlayerViewModel,
    playPauseFocusRequester: FocusRequester,
    progressBarFocusRequester: FocusRequester,
    streamInfoFocusRequester: FocusRequester,
    progressBarUpFocusRequester: FocusRequester? = null,
    onPlayPause: () -> Unit,
    onPlayNextEpisode: () -> Unit,
    onSeekForward: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onShowChaptersPanel: () -> Unit,
    onShowEpisodesPanel: () -> Unit,
    onShowSourcesPanel: () -> Unit,
    onShowPartyPanel: (() -> Unit)?,
    partyActive: Boolean,
    onShowAudioDialog: () -> Unit,
    onShowSubtitleDialog: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onShowSpeedDialog: () -> Unit,
    onShowDiscTitles: () -> Unit,
    onToggleAspectRatio: () -> Unit,
    onSwitchPlayerEngine: () -> Unit,
    onReportPlaybackIssue: () -> Unit,
    onToggleMoreActions: () -> Unit,
    onOpenInExternalPlayer: (() -> Unit)?,
    onShowStreamInfo: () -> Unit,
    onResetHideTimer: () -> Unit,
    onHideControls: () -> Unit,
    onBack: () -> Unit,
    reportCodeVisible: Boolean,
    skipButtonVisible: Boolean = false,
    topLeftTaken: Boolean = false,
    subtitleReportingActive: Boolean = true,
    onSubtitleClearanceChanged: (Float) -> Unit = {},
    onSubtitleControlBoundsChanged: (Float, Float, Float) -> Unit = { _, _, _ -> }
) {
    val density = LocalDensity.current
    val clearanceOffsetPx = with(density) { (NuvioTheme.spacing.xl - SUBTITLE_CONTROLS_GAP).toPx() }
    val subtitleGapPx = with(density) { SUBTITLE_CONTROLS_GAP.toPx() }
    val latestClearanceCallback by rememberUpdatedState(onSubtitleClearanceChanged)
    val latestControlBoundsCallback by rememberUpdatedState(onSubtitleControlBoundsChanged)
    val titleRights = remember { mutableStateMapOf<String, Float>() }
    var progressBarClearancePx by remember { mutableFloatStateOf(0f) }
    val titleRightPx = titleRights.values.maxOrNull() ?: 0f
    var controlsClearancePx by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(subtitleReportingActive, controlsClearancePx) {
        if (subtitleReportingActive && controlsClearancePx > 0f) latestClearanceCallback(controlsClearancePx)
    }
    var iconsLeftPx by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(subtitleReportingActive, progressBarClearancePx, titleRightPx, iconsLeftPx) {
        if (subtitleReportingActive) latestControlBoundsCallback(progressBarClearancePx, titleRightPx, iconsLeftPx)
    }
    val customPlayPainter = rememberRawSvgPainter(R.raw.ic_player_play)
    val customPausePainter = rememberRawSvgPainter(R.raw.ic_player_pause)
    val customSubtitlePainter = rememberRawSvgPainter(R.raw.ic_player_subtitles)
    val customAudioPainter = rememberRawSvgPainter(R.raw.ic_player_audio_filled)
    val customSourcePainter = rememberRawSvgPainter(R.raw.ic_player_source)
    val customAspectPainter = rememberRawSvgPainter(R.raw.ic_player_aspect_ratio)
    val customEpisodesPainter = rememberRawSvgPainter(R.raw.ic_player_episodes)
    var showEngineSwitchConfirm by remember { mutableStateOf(false) }
    val isLivePlayback = uiState.isLive
    val bottomGradientBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                1f to Color.Black.copy(alpha = PLAYER_CONTROLS_SCRIM_MAX_ALPHA)
            )
        )
    }
    // VOD: the bar is the top row and the buttons sit under it, between the times. Up from the bar and
    // Down from the buttons hide the controls. Live has no bar, so its buttons keep a row of their own.
    val buttonsUpTarget = if (isLivePlayback) progressBarUpFocusRequester else progressBarFocusRequester
    val compactControls = !isLivePlayback
    val canPause = uiState.isPlaying || uiState.isExoBufferingWithPlayIntent

    // Tracks, sources, episodes and the rest.
    val controlIcons: @Composable () -> Unit = {
        Row(
            modifier = Modifier.onGloballyPositioned { iconsLeftPx = it.boundsInRoot().left },
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val hasEpisodeContext = uiState.currentSeason != null && uiState.currentEpisode != null
            val hasSubtitleControl = uiState.subtitleTracks.isNotEmpty() || uiState.addonSubtitles.isNotEmpty()
            val hasAudioControl = uiState.audioTracks.isNotEmpty()
            val showNextEpisodeButton = uiState.nextEpisode?.hasAired == true &&
                (uiState.postPlayMode as? PostPlayMode.AutoPlay)?.let {
                    !it.searching && it.countdownSec == null
                } != false
            val visibleControls = playerControlSpecs(
                PlayerControlFlags(
                    nextEpisode = showNextEpisodeButton,
                    subtitles = hasSubtitleControl,
                    audio = hasAudioControl,
                    chapters = uiState.chapters.isNotEmpty() && !isLivePlayback,
                    discTitles = uiState.discTitles.size > 1 && uiState.internalPlayerEngine != InternalPlayerEngine.MVP_PLAYER,
                    episodes = hasEpisodeContext,
                    party = onShowPartyPanel != null,
                    externalPlayer = onOpenInExternalPlayer != null,
                    issueReports = uiState.playbackIssueReportsEnabled
                )
            ).map { it.id }.toSet()
            // Always visible: the buttons used on almost every watch. The rest sit behind "...".
            if (PlayerControlId.NEXT_EPISODE in visibleControls) {
                ControlButton(
                    compact = compactControls,
                    icon = Icons.Default.SkipNext,
                    contentDescription = stringResource(R.string.next_episode_label),
                    label = stringResource(R.string.player_label_next_episode),
                    onClick = onPlayNextEpisode,
                    upFocusRequester = buttonsUpTarget,
                    onDownKey = onHideControls,
                    onFocused = onResetHideTimer
                )
            }

            if (PlayerControlId.SUBTITLES in visibleControls) {
                ControlButton(
                    compact = compactControls,
                    icon = Icons.Default.ClosedCaption,
                    iconPainter = customSubtitlePainter,
                    contentDescription = stringResource(R.string.cd_subtitles),
                    onClick = onShowSubtitleDialog,
                    onLongClick = onToggleSubtitles,
                    upFocusRequester = buttonsUpTarget,
                    onDownKey = onHideControls,
                    onFocused = onResetHideTimer
                )
            }

            if (PlayerControlId.AUDIO in visibleControls) {
                ControlButton(
                    compact = compactControls,
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    iconPainter = customAudioPainter,
                    contentDescription = stringResource(R.string.cd_audio_tracks),
                    label = stringResource(R.string.player_label_audio),
                    onClick = onShowAudioDialog,
                    upFocusRequester = buttonsUpTarget,
                    onDownKey = onHideControls,
                    onFocused = onResetHideTimer
                )
            }

            val moreDialogRtl = isRtlLayout()
            AnimatedVisibility(
                visible = uiState.showMoreDialog,
                enter = slideInHorizontally(
                    animationSpec = tween(NuvioMotion.tokens.durations.fast),
                    initialOffsetX = { (it / 2).towardEnd(moreDialogRtl) }
                ) + fadeIn(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
                exit = slideOutHorizontally(
                    animationSpec = tween(160),
                    targetOffsetX = { (it / 2).towardEnd(moreDialogRtl) }
                ) + fadeOut(animationSpec = tween(160))
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
            if (PlayerControlId.CHAPTERS in visibleControls) {
                ControlButton(
                    compact = compactControls,
                    icon = Icons.AutoMirrored.Filled.Toc,
                    contentDescription = stringResource(R.string.player_chapters),
                    onClick = onShowChaptersPanel,
                    upFocusRequester = buttonsUpTarget,
                    onDownKey = onHideControls,
                    onFocused = onResetHideTimer
                )
            }

            if (PlayerControlId.SOURCES in visibleControls) {
            ControlButton(
                compact = compactControls,
                icon = Icons.Default.SwapHoriz,
                iconPainter = customSourcePainter,
                contentDescription = stringResource(R.string.cd_sources),
                onClick = onShowSourcesPanel,
                upFocusRequester = buttonsUpTarget,
                onDownKey = onHideControls,
                onFocused = onResetHideTimer
            )
            }

            // In the main row: a disc's extras are easy to miss behind the more-actions button.
            if (PlayerControlId.DISC_TITLES in visibleControls) {
                ControlButton(
                    compact = compactControls,
                    icon = Icons.Default.Album,
                    contentDescription = stringResource(R.string.player_disc_titles),
                    onClick = onShowDiscTitles,
                    upFocusRequester = buttonsUpTarget,
                    onDownKey = onHideControls,
                    onFocused = onResetHideTimer
                )
            }

            if (PlayerControlId.EPISODES in visibleControls) {
                ControlButton(
                    compact = compactControls,
                    icon = Icons.AutoMirrored.Filled.List,
                    iconPainter = customEpisodesPainter,
                    contentDescription = stringResource(R.string.cd_episodes),
                    onClick = onShowEpisodesPanel,
                    upFocusRequester = buttonsUpTarget,
                    onDownKey = onHideControls,
                    onFocused = onResetHideTimer
                )
            }

            if (PlayerControlId.PARTY in visibleControls && onShowPartyPanel != null) {
                ControlButton(
                    compact = compactControls,
                    icon = Icons.Rounded.Groups,
                    contentDescription = stringResource(R.string.party_title),
                    onClick = onShowPartyPanel,
                    upFocusRequester = buttonsUpTarget,
                    onDownKey = onHideControls,
                    onFocused = onResetHideTimer,
                    contentColor = if (partyActive) NuvioTheme.colors.Secondary else Color.White
                )
            }

                    if (PlayerControlId.SPEED in visibleControls) {
                    ControlButton(
                        compact = compactControls,
                        icon = Icons.Default.Speed,
                        contentDescription = stringResource(R.string.cd_playback_speed),
                        label = stringResource(R.string.player_label_speed),
                        onClick = {
                            onShowSpeedDialog()
                        },
                        upFocusRequester = buttonsUpTarget,
                        onDownKey = onHideControls,
                        onFocused = onResetHideTimer
                    )
                    }
                    if (PlayerControlId.ASPECT in visibleControls) {
                    ControlButton(
                        compact = compactControls,
                        icon = Icons.Default.AspectRatio,
                        iconPainter = customAspectPainter,
                        contentDescription = stringResource(R.string.cd_aspect_ratio),
                        onClick = {
                            onToggleAspectRatio()
                        },
                        upFocusRequester = buttonsUpTarget,
                        onDownKey = onHideControls,
                        onFocused = onResetHideTimer
                    )
                    }
                    if (PlayerControlId.SWAP_ENGINE in visibleControls) {
                    ControlButton(
                        compact = compactControls,
                        icon = Icons.Default.SwapHoriz,
                        contentDescription = stringResource(R.string.cd_switch_player_engine),
                        onClick = { showEngineSwitchConfirm = true },
                        upFocusRequester = buttonsUpTarget,
                        onDownKey = onHideControls,
                        onFocused = onResetHideTimer
                    )
                    }
                    onOpenInExternalPlayer?.takeIf { PlayerControlId.EXTERNAL_PLAYER in visibleControls }?.let { openInExternalPlayer ->
                        ControlButton(
                            compact = compactControls,
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.cd_open_external_player),
                            onClick = openInExternalPlayer,
                            upFocusRequester = buttonsUpTarget,
                            onDownKey = onHideControls,
                            onFocused = onResetHideTimer
                        )
                    }
                    if (PlayerControlId.INFO in visibleControls) {
                    ControlButton(
                        compact = compactControls,
                        icon = Icons.Default.Info,
                        contentDescription = stringResource(R.string.cd_stream_info),
                        onClick = {
                            onShowStreamInfo()
                        },
                        focusRequester = streamInfoFocusRequester,
                        upFocusRequester = buttonsUpTarget,
                        onDownKey = onHideControls,
                        onFocused = onResetHideTimer
                    )
                    }
                    if (PlayerControlId.REPORT in visibleControls) {
                        ReportControlButton(
                            compact = compactControls,
                            reportId = uiState.playbackIssueReportId,
                            showReportId = reportCodeVisible,
                            onClick = onReportPlaybackIssue,
                            enabled = uiState.playbackIssueReportStatus != PlaybackIssueReportStatus.Sending &&
                                uiState.playbackIssueReportStatus != PlaybackIssueReportStatus.Sent,
                            upFocusRequester = buttonsUpTarget,
                            onDownKey = onHideControls,
                            onFocused = onResetHideTimer
                        )
                    }
                }
            }

            ControlButton(
                compact = compactControls,
                icon = Icons.Default.MoreHoriz,
                contentDescription = if (uiState.showMoreDialog) stringResource(R.string.cd_close_more_actions) else stringResource(R.string.cd_more_actions),
                onClick = onToggleMoreActions,
                focusRequester = playPauseFocusRequester,
                upFocusRequester = buttonsUpTarget,
                onDownKey = onHideControls,
                onFocused = onResetHideTimer
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!isLivePlayback && !topLeftTaken) {
            PlayerTitleBlock(uiState = uiState, playerBadges = playerBadges, modifier = Modifier.align(Alignment.TopStart))
        }

        // Bottom gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PLAYER_CONTROLS_SCRIM_HEIGHT)
                .align(Alignment.BottomCenter)
                .background(bottomGradientBrush)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .onGloballyPositioned { coordinates ->
                    val rootHeight = coordinates.findRootCoordinates().size.height
                    val top = coordinates.boundsInRoot().top
                    if (rootHeight > 0) {
                        controlsClearancePx = (rootHeight - top - clearanceOffsetPx).coerceAtLeast(0f)
                    }
                }
                .padding(
                start = NuvioTheme.spacing.xxl,
                end = NuvioTheme.spacing.xxl,
                top = NuvioTheme.spacing.xl,
                bottom = if (isLivePlayback) NuvioTheme.spacing.xl else VOD_CONTROLS_BOTTOM_PADDING
            )
        ) {
            val skipIntroVisible = uiState.activeSkipInterval != null

            // Live only: channel title and buttons — always LTR regardless of locale
            if (isLivePlayback) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.Bottom
            ) {
                // Left: the channel title. For VOD the title is at the top left, where it cannot push subtitles up.
                AnimatedVisibility(
                    modifier = Modifier.weight(1f).padding(end = NuvioTheme.spacing.md),
                    visible = !skipIntroVisible,
                    enter = fadeIn(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
                    exit = fadeOut(animationSpec = tween(NuvioMotion.tokens.durations.fast))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (isLivePlayback) {
                            val displayName = if (uiState.currentSeason != null && uiState.currentEpisode != null) {
                                uiState.contentName ?: uiState.title
                            } else {
                                uiState.title
                            }

                            val titleLogo = uiState.logo
                            var titleLogoFailed by remember(titleLogo) { mutableStateOf(false) }
                            if (!titleLogo.isNullOrBlank() && !titleLogoFailed) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(titleLogo)
                                        .memoryCacheKey(titleLogo)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = displayName,
                                    contentScale = ContentScale.Fit,
                                    alignment = Alignment.BottomStart,
                                    modifier = Modifier
                                        .height(64.dp)
                                        .widthIn(max = 360.dp)
                                        .reportRightEdge("name", titleRights),
                                    onError = { titleLogoFailed = true }
                                )
                            } else {
                                Text(
                                    text = displayName,
                                    modifier = Modifier.reportRightEdge("name", titleRights),
                                    style = MaterialTheme.typography.headlineLarge.copy(shadow = PLAYER_CONTROLS_TEXT_SHADOW),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (uiState.currentSeason != null && uiState.currentEpisode != null) {
                                val seasonEpisodeCode = stringResource(
                                    R.string.season_episode_format,
                                    uiState.currentSeason,
                                    uiState.currentEpisode
                                )
                                val appContext = LocalContext.current
                                val localizedEpisodeTitle = uiState.currentEpisodeTitle
                                    ?.takeIf { it.isNotBlank() }
                                    ?.localizeEpisodeTitle(appContext)
                                val episodeInfo = if (localizedEpisodeTitle != null) {
                                    "$seasonEpisodeCode • $localizedEpisodeTitle"
                                } else {
                                    seasonEpisodeCode
                                }
                                Text(
                                    text = episodeInfo,
                                    modifier = Modifier.reportRightEdge("episode", titleRights),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        textDirection = (localizedEpisodeTitle ?: seasonEpisodeCode).contentTextDirection(),
                                        shadow = PLAYER_CONTROLS_TEXT_SHADOW
                                    ),
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (playerBadges.isNotEmpty()) {
                            PlayerBadges(
                                badges = playerBadges,
                                modifier = Modifier
                                    .padding(vertical = NuvioTheme.spacing.xs)
                                    .reportRightEdge("badges", titleRights)
                            )
                        }

                        if (isLivePlayback && !uiState.releaseYear.isNullOrBlank()) {
                            Text(
                                text = uiState.releaseYear.orEmpty(),
                                modifier = Modifier.reportRightEdge("year", titleRights),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.68f)
                            )
                        }
                    }
                }

                controlIcons()

                // Right side - Time display only
                PlayerControlsTimeTextHost(viewModel = viewModel)
            }
            }

            Spacer(modifier = Modifier.height(NuvioTheme.spacing.md))
            }

            if (!isLivePlayback) {
                // Progress bar — always LTR regardless of locale
                DisposableEffect(Unit) {
                    onDispose { progressBarClearancePx = 0f }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    // Column: the host stacks the chapter title above the bar.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coordinates ->
                                val rootHeight = coordinates.findRootCoordinates().size.height
                                if (rootHeight > 0) {
                                    progressBarClearancePx =
                                        (rootHeight - coordinates.boundsInRoot().top + subtitleGapPx).coerceAtLeast(0f)
                                }
                            }
                    ) {
                        PlayerControlsProgressBarHost(
                            viewModel = viewModel,
                            chapters = uiState.chapters,
                            showChapterTitle = uiState.showChapterTitle,
                            focusRequester = progressBarFocusRequester,
                            upFocusRequester = progressBarUpFocusRequester,
                            downFocusRequester = playPauseFocusRequester,
                            onUpKey = onHideControls,
                            onFocused = onResetHideTimer,
                            onClick = onPlayPause,
                            playPausePainter = if (canPause) customPausePainter else customPlayPainter,
                            controls = controlIcons
                        )
                    }
                }

            } else {
            }
        }
    }

    if (showEngineSwitchConfirm) {
        val targetEngine = if (uiState.internalPlayerEngine == InternalPlayerEngine.MVP_PLAYER) {
            R.string.playback_engine_exoplayer
        } else {
            R.string.playback_engine_mvplayer
        }
        ConfirmDialog(
            title = stringResource(R.string.player_engine_switch_title, stringResource(targetEngine)),
            message = stringResource(R.string.player_engine_switch_message),
            confirmLabel = stringResource(R.string.action_switch),
            onConfirm = {
                showEngineSwitchConfirm = false
                onSwitchPlayerEngine()
            },
            onDismiss = { showEngineSwitchConfirm = false }
        )
    }
}

/** Series and episode (or the film) at the top left: clear of the subtitles, and gone with the controls. */
@Composable
private fun PlayerTitleBlock(uiState: PlayerUiState, playerBadges: List<StreamBadge>, modifier: Modifier = Modifier) {
    val season = uiState.currentSeason
    val episode = uiState.currentEpisode
    val isEpisode = season != null && episode != null
    val name = if (isEpisode) uiState.contentName ?: uiState.title else uiState.title
    Column(
        modifier = modifier
            .fillMaxWidth(0.7f)
            .padding(start = NuvioTheme.spacing.xxl, top = NuvioTheme.spacing.xl)
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                textDirection = name.contentTextDirection(),
                shadow = PLAYER_CONTROLS_TEXT_SHADOW
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (season != null && episode != null) {
            val code = stringResource(R.string.season_episode_format, season, episode)
            val episodeTitle = uiState.currentEpisodeTitle
                ?.takeIf { it.isNotBlank() }
                ?.localizeEpisodeTitle(LocalContext.current)
            Text(
                text = if (episodeTitle != null) "$code • $episodeTitle" else code,
                style = MaterialTheme.typography.bodyMedium.copy(
                    textDirection = (episodeTitle ?: code).contentTextDirection(),
                    shadow = PLAYER_CONTROLS_TEXT_SHADOW
                ),
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (playerBadges.isNotEmpty()) {
            PlayerBadges(badges = playerBadges, modifier = Modifier.padding(top = NuvioTheme.spacing.xs))
        }
    }
}

@Composable
private fun PlayerControlsProgressBarHost(
    viewModel: PlayerViewModel,
    chapters: List<PlayerChapter>,
    showChapterTitle: Boolean,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onUpKey: (() -> Unit)? = null,
    onDownKey: (() -> Unit)? = null,
    onFocused: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    playPausePainter: Painter? = null,
    controls: (@Composable () -> Unit)? = null
) {
    val playbackTimeline by viewModel.playbackTimeline.collectAsState()

    val previewUiState by viewModel.uiState.collectAsState()
    val seekBarGeometry = remember { SeekBarGeometry() }
    SeekThumbnailCard(
        viewModel.seekThumbnails, previewUiState.pendingPreviewSeekPosition,
        playbackTimeline.duration, chapters, seekBarGeometry
    )
    if (showChapterTitle) {
        ChapterTitle(chapters = chapters, positionMs = playbackTimeline.currentPosition)
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        // Not a focus target: OK on the bar plays or pauses, and this shows what it will do next.
        if (playPausePainter != null) {
            Icon(
                painter = playPausePainter,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(NuvioTheme.spacing.xl)
            )
            Spacer(modifier = Modifier.width(NuvioTheme.spacing.md))
        }
        ProgressBar(
            chapters = chapters,
            currentPosition = playbackTimeline.currentPosition,
            duration = playbackTimeline.duration,
            onSeekPreview = { delta ->
                viewModel.onEvent(PlayerEvent.OnPreviewSeekBy(delta))
            },
            onSeekCommit = {
                viewModel.onEvent(PlayerEvent.OnCommitPreviewSeek)
            },
            focusRequester = focusRequester,
            upFocusRequester = upFocusRequester,
            downFocusRequester = downFocusRequester,
            onUpKey = onUpKey,
            onDownKey = onDownKey,
            onFocused = onFocused,
            onClick = onClick,
            bufferedPosition = playbackTimeline.bufferedPosition,
            skipIntervals = previewUiState.skipIntervals,
            modifier = Modifier.weight(1f).trackSeekBar(seekBarGeometry)
        )
    }
    // Times sit under the bar so the bar itself runs margin to margin, with the buttons between them. The
    // height is the same without buttons (seeking with the controls hidden), so the bar never moves.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(COMPACT_CONTROL_SIZE).padding(start = if (playPausePainter != null) NuvioTheme.spacing.xl + NuvioTheme.spacing.md else 0.dp)
    ) {
        Text(
            text = formatTime(playbackTimeline.currentPosition),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum", shadow = PLAYER_CONTROLS_TEXT_SHADOW),
            color = Color.White,
            maxLines = 1
        )
        Spacer(modifier = Modifier.weight(1f))
        if (controls != null) {
            controls()
            Spacer(modifier = Modifier.width(NuvioTheme.spacing.lg))
        }
        Text(
            text = formatTime((playbackTimeline.duration - playbackTimeline.currentPosition).coerceAtLeast(0L)),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum", shadow = PLAYER_CONTROLS_TEXT_SHADOW),
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun PlayerControlsTimeTextHost(viewModel: PlayerViewModel) {
    val playbackTimeline by viewModel.playbackTimeline.collectAsState()
    // VOD shows elapsed and remaining beside the bar; only live keeps a text here.
    if (!playbackTimeline.isLive) return
    val timeText = stringResource(R.string.player_live_watched, formatTime(playbackTimeline.watchedDurationMs))

    Text(
        text = timeText,
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.9f)
    )
}

@Composable
private fun ReportControlButton(
    compact: Boolean,
    reportId: String?,
    showReportId: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    upFocusRequester: FocusRequester?,
    onDownKey: () -> Unit,
    onFocused: () -> Unit,
    downFocusRequester: FocusRequester? = null
) {
    Box(contentAlignment = Alignment.Center) {
        ControlButton(
            compact = compact,
            icon = Icons.Default.BugReport,
            contentDescription = stringResource(R.string.player_report_issue),
            onClick = onClick,
            enabled = enabled,
            upFocusRequester = upFocusRequester,
            downFocusRequester = downFocusRequester,
            onDownKey = onDownKey,
            onFocused = onFocused
        )
        AnimatedVisibility(
            visible = showReportId && !reportId.isNullOrBlank(),
            enter = fadeIn(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
            exit = fadeOut(animationSpec = tween(NuvioMotion.tokens.durations.fast)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-30).dp)
        ) {
            Text(
                text = reportId.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun ControlButton(
    icon: ImageVector,
    iconPainter: Painter? = null,
    contentDescription: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    enabled: Boolean = true,
    onDownKey: (() -> Unit)? = null,
    onFocused: (() -> Unit)? = null,
    contentColor: Color = Color.White,
    /** Smaller, with the label underneath: for the row between the times, where a label above would cover the bar. */
    compact: Boolean = false,
    size: Dp = if (compact) COMPACT_CONTROL_SIZE else NuvioTheme.spacing.xxxl,
    downFocusRequester: FocusRequester? = null,
    label: String = contentDescription
) {
    var isFocused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val labelGapPx = with(density) { (if (compact) COMPACT_LABEL_GAP else 14.dp).roundToPx() }
    // Keeps the label inside the screen: a button near an edge would otherwise push it out of bounds.
    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.roundToPx() }
    val labelEdgeMarginPx = with(density) { 24.dp.roundToPx() }
    val buttonLeftInWindow = remember { intArrayOf(0) }
    // One short tween drives scale, alpha and glow; it is read in graphicsLayer/drawBehind, so a focus move does not recompose the row.
    val focusAnim by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(70),
        label = "controlFocus"
    )
    // Label shows only once focus has settled and hides at once on the next move.
    var labelVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isFocused) {
        if (isFocused) {
            delay(150)
            labelVisible = true
        } else {
            labelVisible = false
        }
    }
    val glowColor = NuvioTheme.colors.Secondary
    // The Box is the Popup's anchor, so the label is centred on this button and sits a fixed gap above it.
    Box(
        modifier = Modifier
            .size(size)
            .onGloballyPositioned { buttonLeftInWindow[0] = it.positionInWindow().x.toInt() }
            .graphicsLayer {
                val scale = 1f + 0.18f * focusAnim
                scaleX = scale
                scaleY = scale
                alpha = 0.7f + 0.3f * focusAnim
            }
            .drawBehind {
                if (focusAnim < 1f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Black.copy(alpha = PLAYER_ICON_BACKDROP_ALPHA * (1f - focusAnim)), Color.Transparent),
                            radius = this.size.minDimension * 0.7f
                        )
                    )
                }
                if (focusAnim > 0f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = 0.34f * focusAnim), Color.Transparent),
                            radius = this.size.minDimension * CONTROL_GLOW_RADIUS_RATIO
                        ),
                        radius = this.size.minDimension * CONTROL_GLOW_RADIUS_RATIO
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
    if (labelVisible) {
        // Plain in-tree overlay (no Popup window, which was created and destroyed on every focus move):
        // zero-size layout, so no layout shift; placed centered above the button.
        val labelSlide = with(density) { 4.dp.roundToPx() } * if (compact) -1 else 1
        val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
        Box(
            modifier = Modifier.layout { measurable, _ ->
                // Keep the label centred on the button: near a screen edge, wrap onto two lines
                // instead of sliding sideways.
                val centerX = buttonLeftInWindow[0] + size.roundToPx() / 2
                val maxLabelWidth = (2 * minOf(centerX - labelEdgeMarginPx, screenWidthPx - labelEdgeMarginPx - centerX))
                    .coerceIn(0, (screenWidthPx - 2 * labelEdgeMarginPx).coerceAtLeast(0))
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints(maxWidth = maxLabelWidth))
                layout(0, 0) {
                    val left = buttonLeftInWindow[0]
                    val clamped = controlLabelLeftPx(left, size.roundToPx(), placeable.width, screenWidthPx, labelEdgeMarginPx)
                    placeable.place(
                        // The zero-size layout is centred in the button Box, so its origin is the button centre.
                        x = clamped - (left + size.roundToPx() / 2),
                        y = if (compact) labelGapPx else -placeable.height - labelGapPx
                    )
                }
            }
        ) {
            AnimatedVisibility(
                visibleState = visibleState,
                enter = fadeIn(tween(80)) + slideInVertically(tween(80)) { labelSlide },
                exit = ExitTransition.None
            ) {
                Text(
                    text = label,
                    style = NuvioTheme.textStyles.metadata.copy(
                        lineHeight = NuvioTheme.textStyles.metadata.fontSize * 1.2f,
                        shadow = Shadow(Color.Black.copy(alpha = PLAYER_LABEL_SHADOW_ALPHA), Offset(0f, 1f), 6f)
                    ),
                    color = Color.White,
                    maxLines = 2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = PLAYER_LABEL_PILL_ALPHA), RoundedCornerShape(50))
                        .padding(horizontal = NuvioTheme.spacing.sm, vertical = NuvioTheme.spacing.xxs)
                )
            }
        }
    }

    IconButton(
        onClick = onClick,
        onLongClick = onLongClick,
        enabled = enabled,
        modifier = Modifier
            .size(size)
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                else Modifier
            )
            .then(
                if (upFocusRequester != null) {
                    Modifier.focusProperties { up = upFocusRequester }
                } else {
                    Modifier
                }
            )
            .onPreviewKeyEvent { keyEvent ->
                if (
                    upFocusRequester != null &&
                    keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_UP
                ) {
                    try {
                        upFocusRequester.requestFocus()
                    } catch (_: Exception) {}
                    true
                } else if (
                    (downFocusRequester != null || onDownKey != null) &&
                    keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                ) {
                    if (downFocusRequester != null) {
                        try {
                            downFocusRequester.requestFocus()
                        } catch (_: Exception) {}
                    } else {
                        onDownKey?.invoke()
                    }
                    true
                } else {
                    false
                }
            }
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused?.invoke()
            },
        // No box or ring: the focused control scales up over a soft radial accent glow (drawn on the Box) and goes to full opacity.
        colors = IconButtonDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.Transparent,
            pressedContainerColor = NuvioTheme.colors.Secondary.copy(alpha = 0.2f),
            contentColor = contentColor,
            focusedContentColor = contentColor,
            pressedContentColor = contentColor
        ),
        border = IconButtonDefaults.border(focusedBorder = Border.None, pressedBorder = Border.None),
        scale = IconButtonDefaults.scale(focusedScale = 1f),
        shape = IconButtonDefaults.shape(shape = CircleShape)
    ) {
        if (iconPainter != null) {
            Icon(
                painter = iconPainter,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (compact) 20.dp else NuvioTheme.spacing.xl)
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (compact) 23.dp else 28.dp)
            )
        }
    }
    }
}

@Composable
private fun ProgressBar(
    currentPosition: Long,
    duration: Long,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: () -> Unit,
    focusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onUpKey: (() -> Unit)? = null,
    onDownKey: (() -> Unit)? = null,
    onFocused: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    /** Position (ms) up to which content is buffered. Pass 0 to skip the overlay. */
    bufferedPosition: Long = 0L,
    /** Each chapter after the first gets a mark where it starts. */
    chapters: List<PlayerChapter> = emptyList(),
    /** Intro, recap and outro stretches, drawn as bands on the bar. */
    skipIntervals: List<SkipInterval> = emptyList(),
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    val accentBrush = NuvioTheme.palette.accentBrush()
    val skipBandColor = NuvioTheme.colors.Secondary
    val seekBarLabel = stringResource(R.string.cd_seek_bar)
    val progress = if (duration > 0) {
        (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val bufferedProgress = if (duration > 0 && bufferedPosition > currentPosition) {
        (bufferedPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(100),
        label = "progress"
    )
    val animatedBufferedProgress by animateFloatAsState(
        targetValue = bufferedProgress,
        animationSpec = tween(200),
        label = "bufferedProgress"
    )
    var isFocused by remember { mutableStateOf(false) }
    val barThickness by animateDpAsState(
        targetValue = if (isFocused) NuvioTheme.spacing.md else 4.dp,
        animationSpec = tween(150),
        label = "barThickness"
    )
    val knobRadius by animateDpAsState(
        targetValue = if (isFocused) 8.dp else 5.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "knobRadius"
    )
    val knobHalo by animateFloatAsState(
        targetValue = if (isFocused) 0.28f else 0f,
        animationSpec = tween(150),
        label = "knobHalo"
    )

    Box(
        modifier = modifier
            .height(NuvioTheme.spacing.md)
            .drawWithContent {
                drawContent()
                // The knob: a small dot at rest, larger with a soft halo while the bar has focus.
                if (duration > 0) {
                    val x = size.width * animatedProgress
                    val cy = size.height / 2f
                    if (knobHalo > 0f) {
                        drawCircle(Color.White.copy(alpha = knobHalo), radius = knobRadius.toPx() + 5.dp.toPx(), center = Offset(x, cy))
                    }
                    drawCircle(Color.White, radius = knobRadius.toPx(), center = Offset(x, cy))
                }
            }
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                else Modifier
            )
            .then(
                if (upFocusRequester != null || downFocusRequester != null) {
                    Modifier.focusProperties {
                        upFocusRequester?.let { up = it }
                        downFocusRequester?.let { down = it }
                    }
                } else {
                    Modifier
                }
            )
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused?.invoke()
            }
            .focusable()
            .semantics {
                contentDescription = seekBarLabel
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
            }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_UP) {
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT,
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            onSeekCommit()
                            return@onPreviewKeyEvent true
                        }
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            if (onClick != null) return@onPreviewKeyEvent true
                        }
                    }
                    return@onPreviewKeyEvent false
                }

                // testing additional key handling for DPAD_LEFT and DPAD_RIGHT to allow seek in focus (check)
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                            if (onClick != null) {
                                // Ignore key-repeat so holding OK doesn't toggle repeatedly.
                                if (keyEvent.nativeKeyEvent.repeatCount == 0) onClick()
                                true
                            } else {
                                false
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (downFocusRequester != null) {
                                try {
                                    downFocusRequester.requestFocus()
                                } catch (_: Exception) {
                                }
                                true
                            } else if (onDownKey != null) {
                                // The bar is the lowest row: Down puts the controls away.
                                onDownKey.invoke()
                                true
                            } else {
                                false
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            if (upFocusRequester != null) {
                                try {
                                    upFocusRequester.requestFocus()
                                } catch (_: Exception) {
                                }
                                true
                            } else if (onUpKey != null) {
                                onUpKey.invoke()
                                true
                            } else {
                                false
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            onSeekPreview(
                                PlayerScrubRates.deltaMsForKeyRepeat(
                                    repeatCount = keyEvent.nativeKeyEvent.repeatCount,
                                    forward = false
                                )
                            )
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            onSeekPreview(
                                PlayerScrubRates.deltaMsForKeyRepeat(
                                    repeatCount = keyEvent.nativeKeyEvent.repeatCount,
                                    forward = true
                                )
                            )
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barThickness)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    if (isFocused) Color.White.copy(alpha = PLAYER_SEEK_TRACK_FOCUSED_ALPHA)
                    else Color.White.copy(alpha = PLAYER_SEEK_TRACK_ALPHA)
                )
                .playerProgressFill(
                    progress = { animatedProgress },
                    bufferedProgress = { animatedBufferedProgress },
                    bufferedColor = NuvioTheme.colors.Secondary,
                    playedBrush = accentBrush
                )
                // Chapter marks, drawn over the fill.
                .drawBehind {
                    if (skipIntervals.isNotEmpty() && duration > 0) {
                        skipIntervals.forEach { interval ->
                            val from = (interval.startTime * 1000.0 / duration).toFloat().coerceIn(0f, 1f)
                            val to = (interval.endTime * 1000.0 / duration).toFloat().coerceIn(0f, 1f)
                            if (to > from) {
                                drawRect(
                                    color = skipBandColor.copy(alpha = 0.85f),
                                    topLeft = Offset(size.width * from, 0f),
                                    size = Size(size.width * (to - from), size.height)
                                )
                            }
                        }
                    }
                    if (chapters.isNotEmpty() && duration > 0) {
                        val markWidth = 2.dp.toPx()
                        chapters.forEach { chapter ->
                            val fraction = chapter.startMs.toFloat() / duration.toFloat()
                            if (fraction <= 0f || fraction >= 1f) return@forEach
                            drawRect(
                                color = Color.Black.copy(alpha = 0.6f),
                                topLeft = Offset(size.width * fraction - markWidth / 2f, 0f),
                                size = Size(markWidth, size.height)
                            )
                        }
                    }
                }
        )
    }
}

/** The name of the chapter at [positionMs], or "Chapter N" when the file gives it none. */
@Composable
private fun ChapterTitle(chapters: List<PlayerChapter>, positionMs: Long) {
    val index = PlayerChapters.indexAt(chapters, positionMs)
    if (index < 0) return
    Text(
        text = chapters[index].title ?: stringResource(R.string.player_chapter_number, index + 1),
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.9f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(bottom = NuvioTheme.spacing.xs)
    )
}

/**
 * What shows when the seek keys are pressed with the controls hidden: the controls' own bar row (play
 * or pause icon, elapsed time, bar, remaining time, chapter title and the picture card), anchored and
 * padded like the controls, so the bar does not move when they open.
 */
@Composable
private fun SeekOverlayHost(
    viewModel: PlayerViewModel,
    chapters: List<PlayerChapter>,
    showChapterTitle: Boolean
) {
    val uiState by viewModel.uiState.collectAsState()
    val barFocusRequester = remember { FocusRequester() }
    val playPainter = rememberRawSvgPainter(R.raw.ic_player_play)
    val pausePainter = rememberRawSvgPainter(R.raw.ic_player_pause)
    val canPause = uiState.isPlaying || uiState.isExoBufferingWithPlayIntent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = NuvioTheme.spacing.xxl,
                end = NuvioTheme.spacing.xxl,
                top = NuvioTheme.spacing.xl,
                bottom = VOD_CONTROLS_BOTTOM_PADDING
            )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            PlayerControlsProgressBarHost(
                viewModel = viewModel,
                chapters = chapters,
                showChapterTitle = showChapterTitle,
                focusRequester = barFocusRequester,
                playPausePainter = if (canPause) pausePainter else playPainter
            )
        }
    }
}

@Composable
private fun PlayerClockOverlay(
    currentPosition: Long,
    duration: Long,
    playbackSpeed: Float,
    isLive: Boolean = false
) {
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    val timeFormatter = remember(context) { DateFormat.getTimeFormat(context) }

    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            val delayMs = (1_000L - (current % 1_000L)).coerceAtLeast(250L)
            delay(delayMs)
        }
    }

    val effectiveSpeed = playbackSpeed.takeIf { it > 0f } ?: 1f
    val remainingMediaMs = (duration - currentPosition).coerceAtLeast(0L)
    val remainingMs = kotlin.math.ceil(remainingMediaMs.toDouble() / effectiveSpeed.toDouble()).toLong()
    val endTimeText = if (duration > 0L) {
        timeFormatter.format(Date(nowMs + remainingMs))
    } else {
        "--:--"
    }

    Column(
        modifier = Modifier
            .padding(horizontal = NuvioTheme.spacing.xxs, vertical = NuvioTheme.spacing.xxs),
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = timeFormatter.format(Date(nowMs)),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White.copy(alpha = 0.96f)
        )
        if (!isLive) {
            Text(
                text = stringResource(R.string.player_ends_at, endTimeText),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                color = Color.White.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun PlayerClockOverlayHost(viewModel: PlayerViewModel, playbackSpeed: Float) {
    val playbackTimeline by viewModel.playbackTimeline.collectAsState()

    PlayerClockOverlay(
        currentPosition = playbackTimeline.currentPosition,
        duration = playbackTimeline.duration,
        playbackSpeed = playbackSpeed,
        isLive = playbackTimeline.isLive
    )
}

@Composable
private fun SubtitleTimingDialogHost(
    viewModel: PlayerViewModel,
    modifier: Modifier = Modifier,
    subtitleDelayMs: Int,
    selectedAddonSubtitle: Subtitle?,
    cues: List<SubtitleSyncCue>,
    capturedVideoMs: Long?,
    statusMessage: String?,
    errorMessage: String?,
    isLoadingCues: Boolean,
    onCaptureNow: () -> Unit,
    onCueSelected: (SubtitleSyncCue) -> Unit
) {
    val playbackTimeline by viewModel.playbackTimeline.collectAsState()

    SubtitleTimingDialog(
        modifier = modifier,
        currentPositionMs = playbackTimeline.currentPosition,
        subtitleDelayMs = subtitleDelayMs,
        selectedAddonSubtitle = selectedAddonSubtitle,
        cues = cues,
        capturedVideoMs = capturedVideoMs,
        statusMessage = statusMessage,
        errorMessage = errorMessage,
        isLoadingCues = isLoadingCues,
        onCaptureNow = onCaptureNow,
        onCueSelected = onCueSelected
    )
}

@Composable
private fun AspectRatioIndicator(text: String) {
    val customAspectPainter = rememberRawSvgPainter(R.raw.ic_player_aspect_ratio)

    // Floating pill indicator for aspect ratio changes
    Row(
        modifier = Modifier
            .background(
                color = Color.Black.copy(alpha = 0.85f),
                shape = RoundedCornerShape(NuvioTheme.spacing.xl)
            )
            .padding(horizontal = 20.dp, vertical = NuvioTheme.spacing.md),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon background circle
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    color = Color(0xFF3B3B3B),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = customAspectPainter,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(NuvioTheme.spacing.md))

        // Text
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White
        )
    }
}

@Composable
private fun StreamSourceIndicator(text: String) {
    Row(
        modifier = Modifier
            .background(
                color = Color.Black.copy(alpha = 0.82f),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(horizontal = 14.dp, vertical = NuvioTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayerEngineSwitchIndicator(
    title: String,
    message: String
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.86f))
            .padding(horizontal = 22.dp, vertical = NuvioTheme.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(NuvioTheme.spacing.sm))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center
        )
    }
}

private enum class SubtitleDelayFocusTarget {
    SLIDER,
    RESET,
    SYNC_LINE
}

@Composable
private fun SubtitleDelayOverlay(
    subtitleDelayMs: Int,
    isResetButtonFocused: Boolean,
    isSyncLineButtonFocused: Boolean,
    isSliderFocused: Boolean,
    onResetDelay: () -> Unit,
    onOpenSyncByLine: () -> Unit,
    resetFocusRequester: FocusRequester,
    syncLineFocusRequester: FocusRequester,
    onResetFocused: () -> Unit = {},
    onSyncLineFocused: () -> Unit = {}
) {
    val fraction = ((subtitleDelayMs - SUBTITLE_DELAY_MIN_MS).toFloat() /
        (SUBTITLE_DELAY_MAX_MS - SUBTITLE_DELAY_MIN_MS).toFloat()).coerceIn(0f, 1f)
    val sliderAccent = if (isSliderFocused) Color(0xFF4AA3FF) else Color.White

    Column(
        modifier = Modifier
            .fillMaxWidth(0.6f)
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xCC0F0F0F))
            .padding(horizontal = 26.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.player_subtitle_delay),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
            Text(
                text = formatSubtitleDelay(subtitleDelayMs).keepLtr(),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White.copy(alpha = 0.95f)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(NuvioTheme.spacing.xl)
        ) {
            val thumbWidth = 22.dp
            val thumbOffset = (maxWidth - thumbWidth) * fraction

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(NuvioTheme.spacing.xs)
                    .clip(RoundedCornerShape(NuvioTheme.radii.xxs))
                    .align(AbsoluteAlignment.CenterLeft)
                    .background(Color.White.copy(alpha = 0.15f))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(5) { index ->
                    val tickHeight = if (index == 2) 13.dp else 9.dp
                    Box(
                        modifier = Modifier
                            .width(NuvioTheme.spacing.hairline)
                            .height(tickHeight)
                            .background(sliderAccent.copy(alpha = if (isSliderFocused) 0.52f else 0.22f))
                    )
                }
            }

            Box(
                modifier = Modifier
                    .absoluteOffset(x = thumbOffset)
                    .align(AbsoluteAlignment.CenterLeft)
                    .width(thumbWidth)
                    .height(NuvioTheme.spacing.sm)
                    .clip(RoundedCornerShape(NuvioTheme.radii.sm))
                    .background(sliderAccent.copy(alpha = 0.95f))
            )
        }

        Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Card(
                onClick = onResetDelay,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(resetFocusRequester)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            onResetFocused()
                        }
                    },
                colors = CardDefaults.colors(
                    containerColor = if (isResetButtonFocused) {
                        Color.White.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.11f)
                    },
                    focusedContainerColor = Color.White.copy(alpha = 0.22f)
                ),
                shape = CardDefaults.shape(RoundedCornerShape(NuvioTheme.radii.md))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.subtitle_delay_reset),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }

            Card(
                onClick = onOpenSyncByLine,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(syncLineFocusRequester)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            onSyncLineFocused()
                        }
                    },
                colors = CardDefaults.colors(
                    containerColor = if (isSyncLineButtonFocused) {
                        Color.White.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.11f)
                    },
                    focusedContainerColor = Color.White.copy(alpha = 0.22f)
                ),
                shape = CardDefaults.shape(RoundedCornerShape(NuvioTheme.radii.md))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.player_sync_line),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingIssueReportAction(
    elapsedMs: Long,
    reportStatus: PlaybackIssueReportStatus,
    reportId: String?,
    reportError: String?,
    onReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(NuvioTheme.radii.lg))
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = NuvioTheme.spacing.lg, vertical = NuvioTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
    ) {
        val reportMessage = when (reportStatus) {
            PlaybackIssueReportStatus.Sent -> stringResource(R.string.player_report_issue_sent, reportId.orEmpty())
            PlaybackIssueReportStatus.Failed -> reportError ?: stringResource(R.string.player_report_issue_failed)
            PlaybackIssueReportStatus.Sending -> stringResource(R.string.player_report_issue_sending)
            PlaybackIssueReportStatus.Idle -> {
                val elapsedSeconds = (elapsedMs / 1000L).coerceAtLeast(1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                context.resources.getQuantityString(
                    R.plurals.player_report_loading_issue_prompt,
                    elapsedSeconds,
                    elapsedSeconds
                )
            }
        }
        Text(
            text = reportMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.86f),
            textAlign = TextAlign.Center
        )
        DialogButton(
            text = when (reportStatus) {
                PlaybackIssueReportStatus.Sending -> stringResource(R.string.player_report_issue_sending_button)
                PlaybackIssueReportStatus.Sent -> stringResource(R.string.player_report_issue_sent_button)
                else -> stringResource(R.string.player_report_loading_issue)
            },
            onClick = onReport,
            isPrimary = false,
            enabled = reportStatus != PlaybackIssueReportStatus.Sending &&
                reportStatus != PlaybackIssueReportStatus.Sent,
            modifier = Modifier.focusRequester(focusRequester)
        )
    }
}

@Composable
private fun ErrorOverlay(
    message: String,
    showPlayWithoutAudioAction: Boolean = false,
    onPlayWithoutAudio: (() -> Unit)? = null,
    showSwitchToMpvAction: Boolean = false,
    onSwitchToMpv: (() -> Unit)? = null,
    showReportAction: Boolean,
    reportStatus: PlaybackIssueReportStatus,
    reportId: String?,
    reportError: String?,
    onReport: () -> Unit,
    onBack: () -> Unit
) {
    val exitFocusRequester = remember { FocusRequester() }
    val reportFocusRequester = remember { FocusRequester() }
    val mpvFocusRequester = remember { FocusRequester() }
    val playWithoutAudioFocusRequester = remember { FocusRequester() }
    val onSwitchMpvAction = onSwitchToMpv.takeIf { showSwitchToMpvAction }
    val onPlayWithoutAudioAction = onPlayWithoutAudio.takeIf { showPlayWithoutAudioAction }
    val targetFocusRequester = when {
        onPlayWithoutAudioAction != null -> playWithoutAudioFocusRequester
        onSwitchMpvAction != null -> mpvFocusRequester
        else -> exitFocusRequester
    }

    var targetButtonPlaced by remember(onSwitchMpvAction != null, onPlayWithoutAudioAction != null) {
        mutableStateOf(false)
    }
    var mpvFocused by remember(onSwitchMpvAction != null) { mutableStateOf(false) }
    var reportFocused by remember(onSwitchMpvAction != null) { mutableStateOf(false) }
    var playWithoutAudioFocused by remember(onPlayWithoutAudioAction != null) { mutableStateOf(false) }
    var exitFocused by remember(onSwitchMpvAction != null) { mutableStateOf(false) }
    val hasOverlayFocus = mpvFocused || reportFocused || playWithoutAudioFocused || exitFocused

    LaunchedEffect(targetButtonPlaced, onSwitchMpvAction != null, onPlayWithoutAudioAction != null) {
        if (!targetButtonPlaced) return@LaunchedEffect
        val focused = targetFocusRequester.requestFocusAfterFrames(frames = 0)
        if (!focused) {
            targetFocusRequester.requestFocusAfterFrames(frames = 2)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.9f))
            .zIndex(3f)
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                val isDirection = when (event.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_DPAD_RIGHT -> true
                    else -> false
                }
                if (!isDirection || hasOverlayFocus) return@onPreviewKeyEvent false
                runCatching { targetFocusRequester.requestFocus() }.isSuccess
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.focusGroup(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.lg)
        ) {
            Text(
                text = stringResource(R.string.player_error_title),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = NuvioTheme.spacing.xxl)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )

            Spacer(modifier = Modifier.height(NuvioTheme.spacing.lg))

            val reportMessage = when (reportStatus) {
                PlaybackIssueReportStatus.Idle -> null
                PlaybackIssueReportStatus.Sending -> stringResource(R.string.player_report_issue_sending)
                PlaybackIssueReportStatus.Sent -> stringResource(R.string.player_report_issue_sent, reportId.orEmpty())
                PlaybackIssueReportStatus.Failed -> reportError ?: stringResource(R.string.player_report_issue_failed)
            }
            if (showReportAction && reportMessage != null) {
                Text(
                    text = reportMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when (reportStatus) {
                        PlaybackIssueReportStatus.Sent -> NuvioTheme.colors.Secondary
                        PlaybackIssueReportStatus.Failed -> Color(0xFFFF8A80)
                        else -> Color.White.copy(alpha = 0.7f)
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = NuvioTheme.spacing.xxl)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.lg),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onPlayWithoutAudioAction != null) {
                    PlayerOverlayButton(
                        text = stringResource(R.string.player_play_without_audio),
                        onClick = onPlayWithoutAudioAction,
                        primary = onSwitchMpvAction == null,
                        modifier = Modifier
                            .focusRequester(playWithoutAudioFocusRequester)
                            .onPlaced { targetButtonPlaced = true }
                            .onFocusChanged { playWithoutAudioFocused = it.isFocused }
                            .focusProperties {
                                if (onSwitchMpvAction != null) start = mpvFocusRequester
                                end = if (showReportAction) reportFocusRequester else exitFocusRequester
                            }
                    )
                }
                if (onSwitchMpvAction != null) {
                    PlayerOverlayButton(
                        text = stringResource(R.string.player_switch_to_mpv),
                        onClick = onSwitchMpvAction,
                        primary = true,
                        modifier = Modifier
                            .focusRequester(mpvFocusRequester)
                            .onPlaced { targetButtonPlaced = true }
                            .onFocusChanged { mpvFocused = it.isFocused }
                            .focusProperties {
                                end = when {
                                    onPlayWithoutAudioAction != null -> playWithoutAudioFocusRequester
                                    showReportAction -> reportFocusRequester
                                    else -> exitFocusRequester
                                }
                            }
                    )
                }
                if (showReportAction) {
                    PlayerOverlayButton(
                        text = when (reportStatus) {
                            PlaybackIssueReportStatus.Sending -> stringResource(R.string.player_report_issue_sending_button)
                            PlaybackIssueReportStatus.Sent -> stringResource(R.string.player_report_issue_sent_button)
                            else -> stringResource(R.string.player_report_issue)
                        },
                        onClick = onReport,
                        primary = false,
                        enabled = reportStatus != PlaybackIssueReportStatus.Sending &&
                            reportStatus != PlaybackIssueReportStatus.Sent,
                        modifier = Modifier
                            .focusRequester(reportFocusRequester)
                            .onFocusChanged { reportFocused = it.isFocused }
                            .focusProperties {
                                start = when {
                                    onPlayWithoutAudioAction != null -> playWithoutAudioFocusRequester
                                    onSwitchMpvAction != null -> mpvFocusRequester
                                    else -> FocusRequester.Default
                                }
                                end = exitFocusRequester
                            }
                    )
                }
                PlayerOverlayButton(
                    text = stringResource(R.string.player_go_back),
                    onClick = onBack,
                    primary = onSwitchMpvAction == null,
                    modifier = Modifier
                        .focusRequester(exitFocusRequester)
                        .onPlaced {
                            if (onSwitchMpvAction == null && onPlayWithoutAudioAction == null) {
                                targetButtonPlaced = true
                            }
                        }
                        .onFocusChanged { exitFocused = it.isFocused }
                        .focusProperties {
                            start = when {
                                showReportAction -> reportFocusRequester
                                onPlayWithoutAudioAction != null -> playWithoutAudioFocusRequester
                                onSwitchMpvAction != null -> mpvFocusRequester
                                else -> FocusRequester.Default
                            }
                        }
                )
            }
        }
    }
}

@Composable
internal fun PlayerOverlayButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(NuvioTheme.spacing.xxl)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.colors(
            containerColor = if (primary) Color.White else NuvioTheme.colors.BackgroundCard,
            focusedContainerColor = if (primary) Color.White else NuvioTheme.colors.Secondary,
            contentColor = if (primary) Color.Black else NuvioTheme.colors.TextPrimary,
            focusedContentColor = if (primary) Color.Black else NuvioTheme.colors.OnSecondary
        ),
        shape = ButtonDefaults.shape(shape = shape),
        border = ButtonDefaults.border(
            focusedBorder = Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = shape
            )
        ),
        contentPadding = PaddingValues(
            horizontal = NuvioTheme.spacing.lg,
            vertical = 14.dp
        ),
        scale = ButtonDefaults.scale()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SpeedSelectionDialog(
    currentSpeed: Float,
    onSpeedSelected: (Float) -> Unit,
    onDismiss: () -> Unit,
    brightness: Float = 1f
) {
    val selectedIndex = remember(currentSpeed) {
        PLAYBACK_SPEEDS.indices.minByOrNull { index ->
            abs(PLAYBACK_SPEEDS[index] - currentSpeed)
        } ?: 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val speedFocusRequesters = remember {
        PLAYBACK_SPEEDS.map { FocusRequester() }
    }

    LaunchedEffect(selectedIndex) {
        runCatching { speedFocusRequesters[selectedIndex].requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        // The dialog is its own window, so the player's controls dim does not reach it.
        Box(
            modifier = Modifier
                .playerControlsBrightness(brightness)
                .width(300.dp)
                .clip(RoundedCornerShape(NuvioTheme.radii.xl))
                .background(NuvioTheme.colors.BackgroundElevated)
        ) {
            Column(
                modifier = Modifier.padding(NuvioTheme.spacing.xl)
            ) {
                Text(
                    text = stringResource(R.string.player_speed_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = NuvioTheme.colors.TextPrimary,
                    modifier = Modifier.padding(bottom = NuvioTheme.spacing.lg)
                )

                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm),
                    contentPadding = PaddingValues(top = NuvioTheme.spacing.xs)
                ) {
                    itemsIndexed(PLAYBACK_SPEEDS) { index, speed ->
                        SpeedItem(
                            modifier = Modifier.focusRequester(speedFocusRequesters[index]),
                            speed = speed,
                            isSelected = speed == currentSpeed,
                            onClick = { onSpeedSelected(speed) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscTitlesDialog(
    titles: List<DiscTitle>,
    currentTitle: String?,
    onTitleSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedIndex = remember(titles, currentTitle) {
        titles.indexOfFirst { it.name == currentTitle }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val focusRequesters = remember(titles.size) { titles.map { FocusRequester() } }

    LaunchedEffect(selectedIndex) {
        runCatching { focusRequesters[selectedIndex].requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(NuvioTheme.radii.xl))
                .background(NuvioTheme.colors.BackgroundElevated)
        ) {
            Column(
                modifier = Modifier.padding(NuvioTheme.spacing.xl)
            ) {
                Text(
                    text = stringResource(R.string.player_disc_titles),
                    style = MaterialTheme.typography.headlineSmall,
                    color = NuvioTheme.colors.TextPrimary,
                    modifier = Modifier.padding(bottom = NuvioTheme.spacing.lg)
                )

                LazyColumn(
                    // A disc can carry many titles: the list scrolls within the screen.
                    modifier = Modifier.heightIn(max = 380.dp),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm),
                    // Room for the focused card's border at either end of the list.
                    contentPadding = PaddingValues(vertical = NuvioTheme.spacing.sm)
                ) {
                    itemsIndexed(titles) { index, title ->
                        DiscTitleItem(
                            modifier = Modifier.focusRequester(focusRequesters[index]),
                            title = title,
                            isSelected = title.name == currentTitle,
                            onClick = { onTitleSelected(title.name) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscTitleItem(
    modifier: Modifier = Modifier,
    title: DiscTitle,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.colors(
            containerColor = if (isSelected) NuvioTheme.colors.Secondary.copy(alpha = 0.2f) else NuvioTheme.colors.BackgroundCard,
            focusedContainerColor = NuvioTheme.colors.FocusBackground
        ),
        shape = CardDefaults.shape(shape = RoundedCornerShape(NuvioTheme.radii.sm))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(NuvioTheme.spacing.lg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val minutes = (title.durationMs / 60_000L).toInt()
                Text(
                    text = if (title.isFeature) {
                        stringResource(R.string.player_disc_title_feature, minutes)
                    } else {
                        stringResource(R.string.player_disc_title_extra, minutes)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = NuvioTheme.colors.TextPrimary
                )
                val details = buildList {
                    add(title.name.substringBeforeLast('.'))
                    add(pluralStringResource(R.plurals.player_disc_title_clips, title.clipCount, title.clipCount))
                    if (title.audioLanguages.isNotEmpty()) {
                        add(title.audioLanguages.joinToString(", ") { it.uppercase(Locale.ROOT) })
                    }
                    if (title.subtitleLanguages.isNotEmpty()) {
                        add(stringResource(R.string.player_disc_title_subtitles, title.subtitleLanguages.joinToString(", ") { it.uppercase(Locale.ROOT) }))
                    }
                }
                Text(
                    text = details.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = NuvioTheme.colors.TextSecondary,
                    maxLines = 2
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = NuvioTheme.colors.Primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MoreActionsDialog(
    onPlaybackSpeed: () -> Unit,
    onToggleAspectRatio: () -> Unit,
    onOpenInExternalPlayer: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(NuvioTheme.radii.xl))
                .background(NuvioTheme.colors.BackgroundElevated)
        ) {
            Column(
                modifier = Modifier.padding(NuvioTheme.spacing.xl),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.player_more_actions_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = NuvioTheme.colors.TextPrimary,
                    modifier = Modifier.padding(bottom = NuvioTheme.spacing.sm)
                )

                MoreActionItem(
                    text = stringResource(R.string.player_more_speed),
                    onClick = onPlaybackSpeed
                )
                MoreActionItem(
                    text = stringResource(R.string.player_more_aspect_ratio),
                    onClick = onToggleAspectRatio
                )
                MoreActionItem(
                    text = stringResource(R.string.player_more_open_external),
                    onClick = onOpenInExternalPlayer
                )
            }
        }
    }
}

@Composable
private fun MoreActionItem(
    text: String,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        colors = CardDefaults.colors(
            containerColor = NuvioTheme.colors.BackgroundCard,
            focusedContainerColor = NuvioTheme.colors.FocusBackground
        ),
        shape = CardDefaults.shape(shape = RoundedCornerShape(10.dp))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = NuvioTheme.colors.TextPrimary,
            modifier = Modifier.padding(horizontal = NuvioTheme.spacing.lg, vertical = 14.dp)
        )
    }
}

@Composable
private fun SpeedItem(
    modifier: Modifier = Modifier,
    speed: Float,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        colors = CardDefaults.colors(
            containerColor = if (isSelected) NuvioTheme.colors.Secondary.copy(alpha = 0.2f) else NuvioTheme.colors.BackgroundCard,
            focusedContainerColor = NuvioTheme.colors.FocusBackground
        ),
        shape = CardDefaults.shape(shape = RoundedCornerShape(NuvioTheme.radii.sm))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(NuvioTheme.spacing.lg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (speed == 1f) stringResource(R.string.player_speed_normal) else "${speed}x",
                style = MaterialTheme.typography.bodyLarge,
                color = if (isSelected) NuvioTheme.colors.Primary else NuvioTheme.colors.TextPrimary
            )

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.cd_selected),
                    tint = NuvioTheme.colors.Secondary,
                    modifier = Modifier.size(NuvioTheme.spacing.xl)
                )
            }
        }
    }
}

@Composable
internal fun DialogButton(
    text: String,
    onClick: () -> Unit,
    isPrimary: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.colors(
            containerColor = if (isPrimary) NuvioTheme.colors.Secondary else NuvioTheme.colors.BackgroundCard,
            contentColor = if (isPrimary) NuvioTheme.colors.OnSecondary else NuvioTheme.colors.TextSecondary,
            focusedContainerColor = if (isPrimary) NuvioTheme.colors.SecondaryVariant else NuvioTheme.colors.FocusBackground,
            focusedContentColor = if (isPrimary) NuvioTheme.colors.OnSecondaryVariant else NuvioTheme.colors.Primary
        ),
        border = ButtonDefaults.border(
            focusedBorder = Border(
                border = if (isPrimary) {
                    BorderStroke(NuvioTheme.spacing.xxs, NuvioTheme.colors.SecondaryVariant)
                } else {
                    NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs)
                },
                shape = RoundedCornerShape(NuvioTheme.radii.md)
            )
        ),
        shape = ButtonDefaults.shape(RoundedCornerShape(NuvioTheme.radii.md)),
        scale = ButtonDefaults.scale(focusedScale = 1f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun partyNoticeText(notice: PartyNotice): String = when (notice.action) {
    PartyAction.Paused -> stringResource(R.string.party_action_paused, notice.name)
    PartyAction.Resumed -> stringResource(R.string.party_action_resumed, notice.name)
    PartyAction.Seeked -> stringResource(R.string.party_action_seeked, notice.name, formatTime(notice.positionMs))
    PartyAction.Speed -> stringResource(R.string.party_action_speed, notice.name, formatSpeedLabel(notice.rate))
}

private fun formatSpeedLabel(rate: Float): String =
    if (rate % 1f == 0f) "${rate.toInt()}x" else "${rate}x"

internal fun formatTime(millis: Long): String {
    if (millis <= 0) return "0:00"

    val hours = TimeUnit.MILLISECONDS.toHours(millis)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
    val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60

    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

private fun formatSubtitleDelay(delayMs: Int): String {
    return String.format(Locale.US, "%+.3fs", delayMs / 1000f)
}

/**
 * Buffering indicator extracted into its own composable to isolate
 * recomposition scope. When [isBuffering] toggles, only this subtree
 * is recomposed — the rest of [PlayerScreen] is skipped by Compose.
 */
@Composable
private fun PlayerBufferingIndicator(
    isBuffering: Boolean,
    showLoadingOverlay: Boolean,
    isTorrentStream: Boolean,
    torrentBufferingMessage: String?,
    torrentBufferingProgress: Float,
    modifier: Modifier = Modifier
) {
    if (!isBuffering || showLoadingOverlay) return

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (isTorrentStream && torrentBufferingMessage != null) {
            // Torrent rebuffer: spinner + download stats + progress bar
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LoadingIndicator()
                Spacer(modifier = Modifier.height(NuvioTheme.spacing.md))
                Text(
                    text = torrentBufferingMessage,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.8f)
                )
                if (torrentBufferingProgress > 0f) {
                    Spacer(modifier = Modifier.height(NuvioTheme.spacing.sm))
                    Box(
                        modifier = Modifier
                            .width(200.dp)
                            .height(3.dp)
                            .background(
                                color = Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(NuvioTheme.radii.xxs)
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(torrentBufferingProgress.coerceIn(0f, 1f))
                                .height(3.dp)
                                .background(
                                    color = Color.White.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(NuvioTheme.radii.xxs)
                                )
                        )
                    }
                }
            }
        } else {
            LoadingIndicator()
        }
    }
}

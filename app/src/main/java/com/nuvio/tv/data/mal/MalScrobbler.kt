package com.nuvio.tv.data.mal

import android.util.Log
import com.nuvio.tv.core.tracking.TrackingCapability
import com.nuvio.tv.core.tracking.TrackingMediaReference
import com.nuvio.tv.core.tracking.TrackingProvider
import com.nuvio.tv.core.tracking.TrackingProviderDescriptor
import com.nuvio.tv.core.tracking.TrackingProviderId
import com.nuvio.tv.core.tracking.TrackingScrobbleAction
import com.nuvio.tv.core.tracking.TrackingScrobbleEvent
import com.nuvio.tv.core.tracking.TrackingScrobbler
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val LOG_TAG = "MalScrobbler"
private const val WATCHED_THRESHOLD_PERCENT = 80.0

internal data class MalUpdate(val status: String, val numWatchedEpisodes: Int?)

/**
 * Decides what to write to the user's MAL list. Never moves progress backwards and never
 * touches a completed entry that is already at or past [episode].
 */
internal fun planMalUpdate(
    current: MalListStatus?,
    totalEpisodes: Int,
    episode: Int?,
    action: TrackingScrobbleAction,
    progressPercent: Double
): MalUpdate? {
    val currentStatus = current?.status
    val watched = current?.numEpisodesWatched ?: 0
    return when {
        action == TrackingScrobbleAction.START ->
            if (currentStatus == null || currentStatus == MalStatus.PLAN_TO_WATCH) {
                MalUpdate(MalStatus.WATCHING, null)
            } else {
                null
            }
        action == TrackingScrobbleAction.STOP && progressPercent >= WATCHED_THRESHOLD_PERCENT -> {
            val target = (episode ?: 1).let { if (totalEpisodes > 0) it.coerceAtMost(totalEpisodes) else it }
            val finished = totalEpisodes > 0 && target >= totalEpisodes
            when {
                currentStatus == MalStatus.COMPLETED && watched >= target -> null
                target <= watched && !(finished && currentStatus != MalStatus.COMPLETED) -> null
                finished -> MalUpdate(MalStatus.COMPLETED, target)
                else -> MalUpdate(MalStatus.WATCHING, target)
            }
        }
        else -> null
    }
}

/**
 * Whether the finish-of-anime rating card should be shown: the playback was the last episode of an
 * anime MAL lists as finished airing and the user has not scored it yet.
 */
internal fun shouldAskMalRating(info: MalAnimeInfo, episode: Int?): Boolean {
    if (info.status != MalStatus.FINISHED_AIRING) return false
    if ((info.myListStatus?.score ?: 0) > 0) return false
    if (info.numEpisodes <= 0) return false
    return (episode ?: 1) >= info.numEpisodes
}

@Singleton
class MalScrobbler @Inject constructor(
    private val api: MalApi,
    private val resolver: MalIdResolver
) : TrackingScrobbler {
    override val providerId = TrackingProviderId.MAL

    override suspend fun scrobble(action: TrackingScrobbleAction, event: TrackingScrobbleEvent) {
        if (action == TrackingScrobbleAction.PAUSE) return
        apply(event.media, action, event.progressPercent)
    }

    private suspend fun apply(media: TrackingMediaReference, action: TrackingScrobbleAction, progress: Double) {
        val malId = resolver.resolve(media.ids, media.episode?.season) ?: return
        val info = api.anime(malId) ?: return
        val update = planMalUpdate(
            current = info.myListStatus,
            totalEpisodes = info.numEpisodes,
            episode = media.episode?.number,
            action = action,
            progressPercent = progress
        )
        Log.i(
            LOG_TAG,
            "mal=$malId action=${action.wireValue} episode=${media.episode?.number} " +
                "season=${media.episode?.season} progress=$progress current=${info.myListStatus?.status}/" +
                "${info.myListStatus?.numEpisodesWatched} total=${info.numEpisodes} -> ${update ?: "no change"}"
        )
        if (update != null) api.updateStatus(malId, update)
    }
}

@Singleton
class MalTrackingProvider @Inject constructor(
    auth: MalAuthRepository,
    override val scrobbler: MalScrobbler
) : TrackingProvider {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val descriptor = TrackingProviderDescriptor(
        id = TrackingProviderId.MAL,
        displayName = "MyAnimeList",
        capabilities = setOf(
            TrackingCapability.AUTHENTICATION,
            TrackingCapability.SCROBBLE,
            TrackingCapability.RATINGS
        )
    )

    override val isAuthenticated = auth.uiState
        .map { it.isAuthenticated }
        .stateIn(scope, SharingStarted.Eagerly, auth.uiState.value.isAuthenticated)
}

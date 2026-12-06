package com.nuvio.tv.data.mal

import android.util.Log
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.core.tracking.TrackingMediaReference
import com.nuvio.tv.core.tracking.TrackingMutationResult
import com.nuvio.tv.core.tracking.TrackingProviderId
import com.nuvio.tv.core.tracking.TrackingRatingProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private const val LOG_TAG = "MalRatings"

/**
 * Lets Nuvio's rate action (the details page) write the user's MyAnimeList score for anime. Ids
 * resolve through ani.zip and scores are read from the user's list entry, both lazily and cached.
 * A manual rating sends only the score, so the list status and progress stay as they are.
 */
@Singleton
class MalRatings @Inject constructor(
    private val api: MalApi,
    private val resolver: MalIdResolver,
    private val profiles: ProfileManager
) : TrackingRatingProvider {
    override val providerId = TrackingProviderId.MAL

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val malIds = mutableMapOf<String, Long?>()
    private val resolving = mutableSetOf<String>()
    private val scores = mutableMapOf<Long, Int>()
    private val loadingScores = mutableSetOf<Long>()
    private val version = MutableStateFlow(0)

    override val changes: Flow<Any?> = version

    override fun supports(media: TrackingMediaReference): Boolean {
        if (media.episode != null || !media.hasResolvableIdentity) return false
        return malIdOrResolve(media) != null
    }

    override fun rating(media: TrackingMediaReference): Double? {
        val malId = malIdOrResolve(media) ?: return null
        val known = synchronized(lock) { scores[malId] }
        if (known == null) loadScore(malId)
        return known?.let(::malScoreToRating)
    }

    override suspend fun rate(profileId: Int, media: TrackingMediaReference, rating: Int?): TrackingMutationResult {
        if (profileId != profiles.activeProfileId.value) return TrackingMutationResult(1, notFoundCount = 1)
        val malId = resolver.resolve(media.ids, season = null)
            ?: return TrackingMutationResult(1, notFoundCount = 1)
        if (!api.setScore(malId, rating ?: 0)) return TrackingMutationResult(1, notFoundCount = 1)
        recordScore(malId, rating ?: 0)
        return TrackingMutationResult(attemptedCount = 1)
    }

    /** Remembers a score saved elsewhere (the finish-of-anime card) so the details page shows it. */
    internal fun recordScore(malId: Long, score: Int) {
        synchronized(lock) { scores[malId] = score }
        version.value += 1
    }

    private fun malIdOrResolve(media: TrackingMediaReference): Long? {
        media.ids.mal?.let { return it }
        val key = media.stableKey
        val (known, cached, start) = synchronized(lock) {
            val has = malIds.containsKey(key)
            Triple(has, malIds[key], !has && resolving.add(key))
        }
        if (known) return cached
        if (start) {
            scope.launch {
                val id = try {
                    resolver.resolve(media.ids, season = null)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    Log.w(LOG_TAG, "MyAnimeList id lookup failed", error)
                    synchronized(lock) { resolving.remove(key) }
                    return@launch
                }
                synchronized(lock) {
                    malIds[key] = id
                    resolving.remove(key)
                }
                version.value += 1
            }
        }
        return null
    }

    private fun loadScore(malId: Long) {
        if (!synchronized(lock) { loadingScores.add(malId) }) return
        scope.launch {
            try {
                val info = api.anime(malId)
                Log.d(LOG_TAG, "mal=$malId score lookup status=${info?.myListStatus?.status} score=${info?.myListStatus?.score}")
                val score = info?.myListStatus?.score ?: return@launch
                synchronized(lock) { scores[malId] = score }
                version.value += 1
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Log.w(LOG_TAG, "MyAnimeList score lookup failed", error)
            } finally {
                synchronized(lock) { loadingScores.remove(malId) }
            }
        }
    }
}

package com.nuvio.tv.data.mal

import android.util.Log
import com.nuvio.tv.core.tracking.TrackingMediaReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

private const val LOG_TAG = "MalRatingPrompter"
const val MAL_RATE_DEFAULT_SCORE = 8

/** What the finish-of-anime rating card shows and saves. */
data class MalRatePrompt(
    val malId: Long,
    val title: String,
    val initialScore: Int = MAL_RATE_DEFAULT_SCORE
)

/**
 * Decides whether the player asks for a MyAnimeList score when an anime finishes, and saves the
 * answer. Does nothing for a title that is not an anime or an account that is not connected.
 */
@Singleton
class MalRatingPrompter @Inject constructor(
    private val auth: MalAuthRepository,
    private val api: MalApi,
    private val resolver: MalIdResolver,
    private val ratings: MalRatings
) {
    val isConnected: Boolean
        get() = auth.uiState.value.isAuthenticated

    /** The card to show after [media] ended, or null when no rating should be asked. */
    suspend fun promptFor(media: TrackingMediaReference): MalRatePrompt? {
        if (!isConnected) return null
        return try {
            val malId = resolver.resolve(media.ids, media.episode?.season) ?: return null
            val info = api.anime(malId) ?: return null
            if (!shouldAskMalRating(info, media.episode?.number)) {
                Log.d(LOG_TAG, "mal=$malId not asked status=${info.status} score=${info.myListStatus?.score}")
                return null
            }
            MalRatePrompt(malId = malId, title = info.title)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(LOG_TAG, "rating check failed", error)
            null
        }
    }

    suspend fun submit(prompt: MalRatePrompt, score: Int): Boolean = try {
        val saved = api.rateFinished(prompt.malId, score)
        if (saved) ratings.recordScore(prompt.malId, score)
        saved
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w(LOG_TAG, "rating save failed", error)
        false
    }
}

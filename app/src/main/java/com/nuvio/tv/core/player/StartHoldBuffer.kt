package com.nuvio.tv.core.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.upstream.DefaultAllocator

/**
 * Lets the player load further ahead than usual while the start of playback is held for the
 * subtitle sync, which can only listen to audio that has been loaded. Bounded by time and memory;
 * the normal limits apply again as soon as [active] is off.
 */
class StartHoldBuffer(private val maxBytes: Long = defaultMaxBytes()) {
    @Volatile
    var active: Boolean = false
        set(value) {
            field = value
            full = false
        }

    /** The hold has loaded all it may: waiting longer brings no new audio. */
    @Volatile
    var full: Boolean = false
        private set

    fun wantsMore(bufferedDurationUs: Long, allocatedBytes: Long): Boolean {
        if (!active) return false
        val more = bufferedDurationUs < MAX_BUFFERED_US && allocatedBytes < maxBytes
        full = !more
        return more
    }

    companion object {
        /** Openings can have few lines: replayed starts needed up to about five minutes of audio. */
        const val MAX_BUFFERED_US = 300_000_000L
        private const val MAX_BYTES = 160L * 1024L * 1024L

        internal fun defaultMaxBytes(heapBytes: Long = Runtime.getRuntime().maxMemory()): Long =
            minOf(MAX_BYTES, heapBytes * 2 / 5)
    }
}

/** The stock buffer with a 1.5 s back buffer, plus the longer look-ahead of [startHold]. */
@OptIn(UnstableApi::class)
class StockLoadControl(private val startHold: StartHoldBuffer) : DefaultLoadControl(
    DefaultAllocator(/* trimOnReset= */ true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
    DEFAULT_MIN_BUFFER_MS,
    DEFAULT_MAX_BUFFER_MS,
    DEFAULT_BUFFER_FOR_PLAYBACK_MS,
    DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
    DEFAULT_TARGET_BUFFER_BYTES,
    DEFAULT_PRIORITIZE_TIME_OVER_SIZE_THRESHOLDS,
    /* backBufferDurationMs= */ 1_500,
    /* retainBackBufferFromKeyframe= */ true,
) {
    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
        val normal = super.shouldContinueLoading(parameters)
        return startHold.wantsMore(parameters.bufferedDurationUs, allocator.totalBytesAllocated.toLong()) || normal
    }
}

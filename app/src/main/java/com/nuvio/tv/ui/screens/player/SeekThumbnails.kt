package com.nuvio.tv.ui.screens.player

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Picture for the seek bar while the user scrubs, like Stremio Origin's seek card.
 *
 * Frames come from the stream itself: Origin's FFmpeg library through JNI ([SeekThumbNative], about
 * 1.3 s a picture over debrid, nearly all of it the network round trip), or MediaMetadataRetriever
 * where that is missing or refuses a file. Two sets are kept: the pictures asked for while scrubbing
 * (24 recent) and a spread over the whole file read in the background, so the card always has
 * something near. The two are read by separate workers, each with its own open file, so a scrub never
 * waits behind the spread. Plain HTTP(S) files only: HLS, local torrent/usenet servers and live
 * streams get no picture and the card stays time-only.
 */
class SeekThumbnailProvider(private val scope: CoroutineScope) {

    data class Frame(val slot: Long, val bitmap: Bitmap)
    private data class Request(val slot: Long, val url: String, val headers: Map<String, String>)

    /** Bumped each time a picture is added, so the card looks the cache up again. */
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()
    @Volatile private var pending: Request? = null

    private val cache = LruCache<Long, Bitmap>(CACHE_SLOTS)
    private val grid = ConcurrentHashMap<Long, Bitmap>()
    @Volatile private var gridStepSlots = 0L
    @Volatile private var failedUrl: String? = null
    private val nativeRefused: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private var pictureUrl: String? = null

    private val scrubEngine = Engine("scrub")
    private val spreadEngine = Engine("spread")
    private var requestJob: Job? = null
    private var warmJob: Job? = null
    private var warmUrl: String? = null

    /** What the pictures belong to: another stream starts over. */
    private fun useStream(url: String) {
        if (pictureUrl == url) return
        pictureUrl = url
        cache.evictAll()
        grid.clear()
        gridStepSlots = 0L
        failedUrl = null
    }

    /**
     * The best picture for [positionMs]: one read for that moment (within 15 s before it) if there
     * is one, else the closest picture loaded anywhere, before or after (the spread is sparse at
     * first, so a position can be a long way from the nearest one). Null only before the first
     * picture arrives.
     */
    fun nearest(positionMs: Long): Frame? {
        val slot = positionMs.coerceAtLeast(0L) / SLOT_MS
        for (back in 0..MAX_BACK_SLOTS) {
            val s = slot - back
            if (s < 0) break
            cache.get(s)?.let { return Frame(s, it) }
            grid[s]?.let { return Frame(s, it) }
        }
        var best: Frame? = null
        var bestDistance = Long.MAX_VALUE
        fun consider(s: Long, bitmap: Bitmap) {
            val distance = kotlin.math.abs(s - slot)
            // On a tie the earlier picture wins: it is what the player would show.
            if (distance < bestDistance || (distance == bestDistance && s < slot)) {
                best = Frame(s, bitmap)
                bestDistance = distance
            }
        }
        for ((s, bitmap) in grid) consider(s, bitmap)
        for ((s, bitmap) in cache.snapshot()) consider(s, bitmap)
        return best
    }

    /**
     * Ask for the picture at [positionMs]. Only the latest ask is read; a read already running is
     * never cancelled, so every finished picture is kept. Main thread only.
     */
    fun request(positionMs: Long, url: String, headers: Map<String, String>) {
        if (!isSupported(url)) return
        useStream(url)
        if (url == failedUrl) return
        val slot = positionMs.coerceAtLeast(0L) / SLOT_MS
        pending = Request(slot, url, headers)
        if (requestJob?.isActive == true) return
        requestJob = scope.launch {
            delay(DEBOUNCE_MS)
            while (isActive) {
                val r = pending ?: break
                pending = null
                if (cache.get(r.slot) != null || grid.containsKey(r.slot)) continue
                val bitmap = withContext(NonCancellable + scrubEngine.dispatcher) {
                    scrubEngine.read(r.slot, r.url, r.headers, "scrub")
                }
                if (bitmap != null) {
                    cache.put(r.slot, bitmap)
                    _version.value = _version.value + 1
                }
            }
        }
    }

    /**
     * After 20 s of play, read a spread of pictures over the file's whole length, coarse first and
     * outward from where playback is, on
     * its own worker. Called whenever playback starts; a pass already running for this stream is left
     * alone, so pauses and seeks do not restart it, and it carries on while paused.
     */
    fun warmAfterSteadyPlay(
        url: String,
        headers: Map<String, String>,
        durationMs: () -> Long,
        positionMs: () -> Long
    ) {
        if (!isSupported(url)) return
        useStream(url)
        if (url == failedUrl) return
        if (warmJob?.isActive == true && warmUrl == url) return
        warmJob?.cancel()
        warmUrl = url
        warmJob = scope.launch {
            delay(WARM_DELAY_MS)
            val total = durationMs()
            if (total <= 0L) return@launch
            val step = (total / SLOT_MS / GRID_TARGET).coerceIn(MIN_GRID_STEP_SLOTS, MAX_GRID_STEP_SLOTS)
            gridStepSlots = step
            val count = (total / SLOT_MS) / step + 1
            val here = positionMs().coerceAtLeast(0L) / SLOT_MS
            for (slot in spreadOrder(count, step, here)) {
                if (!isActive || failedUrl == url) break
                if (grid.containsKey(slot)) continue
                val bitmap = withContext(NonCancellable + spreadEngine.dispatcher) {
                    spreadEngine.read(slot, url, headers, "spread")
                }
                if (bitmap != null) {
                    grid[slot] = bitmap
                    _version.value = _version.value + 1
                }
                delay(GRID_GAP_MS)
            }
        }
    }

    /**
     * The grid slots in the order to read them: every 8th first, then every 4th, 2nd and the rest,
     * and within each round starting at the playhead and working outward, so the part of the file
     * you are most likely to scrub to next comes first.
     */
    private fun spreadOrder(count: Long, step: Long, playheadSlot: Long): List<Long> {
        val seen = HashSet<Long>()
        val order = ArrayList<Long>()
        for (stride in longArrayOf(8, 4, 2, 1)) {
            val round = ArrayList<Long>()
            var i = 0L
            while (i < count) {
                if (seen.add(i)) round.add(i)
                i += stride
            }
            round.sortBy { kotlin.math.abs(it * step - playheadSlot) }
            order.addAll(round.map { it * step })
        }
        return order
    }

    fun release() {
        requestJob?.cancel()
        warmJob?.cancel()
        scrubEngine.shutDown()
        spreadEngine.shutDown()
        cache.evictAll()
        grid.clear()
    }

    private fun isSupported(url: String): Boolean {
        val lower = url.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (lower.contains(".m3u8")) return false
        val host = android.net.Uri.parse(url).host?.lowercase().orEmpty()
        return host != "localhost" && host != "127.0.0.1" && host != "::1"
    }

    /** One worker thread with its own open file: the native reader, or the system retriever as fallback. */
    private inner class Engine(private val name: String) {
        val dispatcher = Executors.newSingleThreadExecutor { r ->
            Thread(r, "seek-thumbs-$name").apply { isDaemon = true }
        }.asCoroutineDispatcher()
        private var retriever: MediaMetadataRetriever? = null
        private var nativeHandle = 0L
        private var reader: SeekRangeReader? = null
        private val out = ByteArray(WIDTH_PX * WIDTH_PX * 4)
        private var openUrl: String? = null
        private var failures = 0
        private var idleJob: Job? = null

        /** Runs on this engine's thread. */
        fun read(slot: Long, url: String, headers: Map<String, String>, why: String): Bitmap? {
            val bitmap = try {
                ensureOpen(url, headers)
                if (nativeHandle != 0L) readNative(slot, why) else readSystem(slot, why)
            } catch (e: Exception) {
                Log.w(TAG, "$name: no seek pictures for this stream: ${e.javaClass.simpleName}")
                failedUrl = url
                close()
                null
            }
            scheduleIdleClose()
            return bitmap
        }

        private fun ensureOpen(url: String, headers: Map<String, String>) {
            if (openUrl == url) return
            close()
            if (SeekThumbNative.available && !nativeRefused.contains(url)) {
                try {
                    val r = SeekRangeReader(url, headers)
                    val handle = SeekThumbNative.open(r, r.size(), 2)
                    if (handle != 0L) {
                        reader = r
                        nativeHandle = handle
                        openUrl = url
                        failures = 0
                        Log.d(TAG, "$name: using ${SeekThumbNative.version()}")
                        return
                    }
                    Log.w(TAG, "$name: native reader refused this file (${SeekThumbNative.lastError()}), using the system retriever")
                    r.close()
                } catch (e: Exception) {
                    Log.w(TAG, "$name: native reader failed (${e.javaClass.simpleName} ${e.message}), using the system retriever")
                }
                nativeRefused.add(url)
            }
            retriever = MediaMetadataRetriever().apply { setDataSource(url, headers) }
            openUrl = url
        }

        private fun readNative(slot: Long, why: String): Bitmap? {
            val started = android.os.SystemClock.elapsedRealtime()
            val requestsBefore = reader?.requests ?: 0
            val netBefore = reader?.networkMs ?: 0L
            val dims = IntArray(2)
            val key = DoubleArray(1)
            val code = SeekThumbNative.get(nativeHandle, slot * SLOT_MS / 1000.0, WIDTH_PX, out, dims, key)
            val elapsed = android.os.SystemClock.elapsedRealtime() - started
            val reads = "${(reader?.requests ?: 0) - requestsBefore} reads, ${(reader?.networkMs ?: 0L) - netBefore} ms network"
            if (code != 0 || dims[0] <= 0 || dims[1] <= 0) {
                Log.d(TAG, "$why slot=$slot $elapsed ms ($reads) failed: ${SeekThumbNative.lastError()}")
                // Twice in a row: this file does not suit the native reader, so use the system retriever.
                if (++failures >= 2) {
                    Log.w(TAG, "$name: native reader keeps failing on this file, using the system retriever")
                    openUrl?.let { nativeRefused.add(it) }
                    close()
                }
                return null
            }
            failures = 0
            val bmp = Bitmap.createBitmap(dims[0], dims[1], Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(out, 0, dims[0] * dims[1] * 4))
            Log.d(TAG, "$why slot=$slot $elapsed ms ($reads) key=${"%.1f".format(key[0])}s ${bmp.width}x${bmp.height} luma=${meanLuma(bmp)}")
            return bmp
        }

        private fun readSystem(slot: Long, why: String): Bitmap? {
            val started = android.os.SystemClock.elapsedRealtime()
            val bmp = retriever?.getScaledFrameAtTime(
                slot * SLOT_MS * 1000L,
                MediaMetadataRetriever.OPTION_PREVIOUS_SYNC,
                WIDTH_PX,
                HEIGHT_PX
            )
            Log.d(TAG, "$why slot=$slot ${android.os.SystemClock.elapsedRealtime() - started} ms (system) " +
                if (bmp == null) "no frame" else "${bmp.width}x${bmp.height} luma=${meanLuma(bmp)}")
            return bmp
        }

        private fun meanLuma(b: Bitmap): Int {
            var sum = 0L
            var n = 0
            for (y in 4 until b.height step b.height / 6) for (x in 4 until b.width step b.width / 6) {
                val c = b.getPixel(x, y)
                sum += ((c shr 16) and 255) * 3 + ((c shr 8) and 255) * 6 + (c and 255)
                n++
            }
            return if (n == 0) 0 else (sum / n / 10).toInt()
        }

        private fun scheduleIdleClose() {
            idleJob?.cancel()
            idleJob = scope.launch {
                delay(IDLE_RELEASE_MS)
                withContext(dispatcher) { close() }
            }
        }

        /** Closes the open file; runs on this engine's thread. */
        fun close() {
            try {
                retriever?.release()
            } catch (_: Exception) {
            }
            retriever = null
            if (nativeHandle != 0L) {
                try {
                    SeekThumbNative.close(nativeHandle)
                } catch (_: Throwable) {
                }
                nativeHandle = 0L
            }
            reader?.close()
            reader = null
            openUrl = null
        }

        fun shutDown() {
            idleJob?.cancel()
            if (nativeHandle != 0L) SeekThumbNative.stop(nativeHandle)
            dispatcher.executor.execute { close() }
        }
    }

    private companion object {
        const val TAG = "SeekThumbnails"
        const val SLOT_MS = 5_000L
        const val MAX_BACK_SLOTS = 3
        const val CACHE_SLOTS = 24
        const val DEBOUNCE_MS = 150L
        const val WARM_DELAY_MS = 20_000L
        const val IDLE_RELEASE_MS = 25_000L
        const val GRID_TARGET = 80L
        const val MIN_GRID_STEP_SLOTS = 3L
        const val MAX_GRID_STEP_SLOTS = 24L
        const val GRID_GAP_MS = 400L
        const val WIDTH_PX = 192
        const val HEIGHT_PX = 108
    }
}

/** Where the seek bar is on screen, so the card can sit exactly over the knob in either layout. */
internal class SeekBarGeometry {
    var leftPx by mutableFloatStateOf(0f)
    var widthPx by mutableFloatStateOf(0f)
}

internal fun Modifier.trackSeekBar(geometry: SeekBarGeometry?): Modifier =
    if (geometry == null) this else this.onGloballyPositioned {
        geometry.leftPx = it.positionInRoot().x
        geometry.widthPx = it.size.width.toFloat()
    }

@Composable
internal fun SeekThumbnailCard(
    provider: SeekThumbnailProvider,
    previewPositionMs: Long?,
    durationMs: Long,
    chapters: List<PlayerChapter> = emptyList(),
    bar: SeekBarGeometry,
    modifier: Modifier = Modifier
) {
    // The last picture shown in this scrub, kept (dimmed) while the next one is read, so the card
    // never flashes a black box between pictures.
    val lastShown = remember { arrayOfNulls<SeekThumbnailProvider.Frame>(1) }
    val position = previewPositionMs
    if (position == null) {
        lastShown[0] = null
        return
    }
    provider.version.collectAsState().value
    val current = provider.nearest(position)
    if (current != null) lastShown[0] = current
    val shown = current ?: lastShown[0]
    if (durationMs <= 0L) return
    val fraction = (position.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    // Follows the knob with the bar's own timing, so a key press glides instead of jumping.
    val animatedFraction = animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(100),
        label = "seekCardFraction"
    )
    val exact = current?.slot == position / 5_000L

    var boxLeftPx by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.dp)
            .onGloballyPositioned { boxLeftPx = it.positionInRoot().x }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity)
                    )
                    // Centre on the knob (bar left + fraction of bar width), kept on screen.
                    val centre = bar.leftPx + animatedFraction.value * bar.widthPx - boxLeftPx
                    val x = (centre - placeable.width / 2f)
                        .coerceIn(0f, (constraints.maxWidth - placeable.width).coerceAtLeast(0).toFloat())
                    layout(placeable.width, 0) { placeable.place(x.toInt(), -placeable.height) }
                }
                .padding(bottom = 12.dp)
        ) {
            if (shown != null) {
                Crossfade(
                    targetState = shown,
                    animationSpec = tween(120),
                    label = "seekCardPicture"
                ) { frame ->
                    Image(
                        bitmap = remember(frame.bitmap) { frame.bitmap.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(192.dp)
                            .height(108.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black)
                            .alpha(
                                when {
                                    current == null -> 0.35f
                                    exact -> 1f
                                    else -> 0.55f
                                }
                            )
                    )
                }
            }
            val chapterIndex = PlayerChapters.indexAt(chapters, position)
            val chapterName = chapters.getOrNull(chapterIndex)?.title
            Text(
                text = listOfNotNull(formatSeekTime(position), chapterName).joinToString("  ·  "),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(192.dp).padding(top = 6.dp)
            )
        }
    }
}

private fun formatSeekTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

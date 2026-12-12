package com.nuvio.tv.ui.screens.player

import android.os.SystemClock
import android.util.Log
import android.util.LruCache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * The byte source behind [SeekThumbNative]: ranged OkHttp reads of the stream in 1 MB blocks, kept
 * (16 of them), with the debrid redirect resolved once and the connection reused. Called from the
 * native side on the provider's worker thread only.
 */
internal class SeekRangeReader(
    private val url: String,
    private val headers: Map<String, String>,
    private val client: OkHttpClient = PlayerPlaybackNetworking.playbackHttpClient
) {
    @Volatile var requests = 0
        private set
    @Volatile var networkMs = 0L
        private set

    private var resolvedUrl: String = url
    private var totalSize = -1L
    private val blocks = LruCache<Long, ByteArray>(MAX_BLOCKS)

    /** The file's size in bytes (reads the first block); -1 when the server does not say. */
    @Synchronized
    fun size(): Long {
        if (totalSize < 0) block(0)
        return totalSize
    }

    /** Called from JNI: bytes read into [buffer], 0 at the end, -1 when it failed. */
    @Synchronized
    fun read(position: Long, buffer: ByteArray, length: Int): Int {
        return try {
            val total = if (totalSize < 0) Long.MAX_VALUE else totalSize
            if (position >= total) return 0
            var copied = 0
            var pos = position
            while (copied < length && pos < total) {
                val index = pos / BLOCK
                val data = block(index)
                val inBlock = (pos - index * BLOCK).toInt()
                if (inBlock >= data.size) break
                val n = minOf(length - copied, data.size - inBlock)
                System.arraycopy(data, inBlock, buffer, copied, n)
                copied += n
                pos += n
            }
            copied
        } catch (e: IOException) {
            Log.w(TAG, "read at $position failed: ${e.javaClass.simpleName} ${e.message}")
            -1
        }
    }

    private fun block(index: Long): ByteArray {
        blocks.get(index)?.let { return it }
        val start = index * BLOCK
        val began = SystemClock.elapsedRealtime()
        val bytes = try {
            fetch(resolvedUrl, start)
        } catch (e: IOException) {
            if (resolvedUrl == url) throw e
            // The redirect target may refuse later requests: go back to the original address.
            resolvedUrl = url
            fetch(url, start)
        }
        requests++
        networkMs += SystemClock.elapsedRealtime() - began
        blocks.put(index, bytes)
        return bytes
    }

    private fun fetch(address: String, start: Long): ByteArray {
        val builder = Request.Builder().url(address)
        headers.forEach { (k, v) -> builder.header(k, v) }
        val last = if (totalSize > 0) minOf(start + BLOCK - 1, totalSize - 1) else start + BLOCK - 1
        builder.header("Range", "bytes=$start-$last")
        client.newCall(builder.build()).execute().use { response ->
            if (response.code != 206) throw IOException("range read answered ${response.code}")
            if (address == url) resolvedUrl = response.request.url.toString()
            response.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                ?.let { totalSize = it }
            // Some servers close the last block early: keep what arrived rather than losing the index.
            val source = response.body?.source() ?: return ByteArray(0)
            val out = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            try {
                while (true) {
                    val n = source.read(chunk)
                    if (n < 0) break
                    out.write(chunk, 0, n)
                }
            } catch (e: IOException) {
                if (out.size() == 0) throw e
            }
            return out.toByteArray()
        }
    }

    fun close() {
        blocks.evictAll()
    }

    private companion object {
        const val TAG = "SeekThumbnails"
        const val BLOCK = 1024 * 1024L
        const val MAX_BLOCKS = 16
    }
}

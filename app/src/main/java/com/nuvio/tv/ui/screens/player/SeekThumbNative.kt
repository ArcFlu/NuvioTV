package com.nuvio.tv.ui.screens.player

/**
 * Stremio Origin's thumbnail library (a minimal FFmpeg + dav1d, tools/seekthumb) behind JNI: opens an
 * MP4/MKV/AVI/TS file through [SeekRangeReader], decodes the one keyframe at or before a time in
 * software and scales it down to RGBA. [available] is false where the library for the device's ABI
 * is missing, and the provider then falls back to MediaMetadataRetriever.
 */
internal object SeekThumbNative {
    val available: Boolean = try {
        System.loadLibrary("sbthumb")
        true
    } catch (_: Throwable) {
        false
    }

    /** A handle (0 when the file cannot be read; see [lastError]). */
    @JvmStatic external fun open(reader: SeekRangeReader, size: Long, threads: Int): Long

    /** 0 on success: [dims] = width and height, [out] holds RGBA, [key] = the keyframe's time in seconds. */
    @JvmStatic external fun get(
        handle: Long,
        seconds: Double,
        width: Int,
        out: ByteArray,
        dims: IntArray,
        key: DoubleArray
    ): Int

    /** Breaks off the read in progress; callable from any thread. */
    @JvmStatic external fun stop(handle: Long)

    @JvmStatic external fun close(handle: Long)
    @JvmStatic external fun lastError(): String
    @JvmStatic external fun version(): String
}

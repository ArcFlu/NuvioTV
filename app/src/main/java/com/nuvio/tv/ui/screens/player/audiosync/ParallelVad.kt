package com.nuvio.tv.ui.screens.player.audiosync

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.LinkedBlockingQueue

/**
 * Speech detection for blocks of audio on several threads, for when playback waits for it: one
 * core of a TV stick hears only a few times faster than real time.
 *
 * Every block starts with some audio from before it, which only warms up the detector's state.
 */
internal class ParallelVad(
    private val weights: SileroVadWeights,
    private val workers: Int = DEFAULT_WORKERS,
    threadSetup: () -> Unit = {},
) {
    private val pool: ExecutorService = Executors.newFixedThreadPool(workers) { task ->
        Thread({ threadSetup(); task.run() }, "NuvioAudioSyncVad").apply { isDaemon = true }
    }
    private val detectors = LinkedBlockingQueue<SileroVad>().apply { repeat(workers) { add(SileroVad(weights)) } }

    /** Probabilities of [chunks] after [warmup]; [onResult] runs on the worker first. */
    fun submit(warmup: List<FloatArray>, chunks: List<FloatArray>, onResult: (FloatArray) -> Unit): Future<FloatArray> =
        pool.submit<FloatArray> {
            val vad = detectors.take()
            try {
                vad.reset()
                for (chunk in warmup) vad.process(chunk)
                FloatArray(chunks.size) { vad.process(chunks[it]) }.also(onResult)
            } finally {
                detectors.add(vad)
            }
        }

    /** Finishes what was submitted, then ends the threads. */
    fun close() = pool.shutdown()

    companion object {
        /** Leaves one of the usual four cores to the player. */
        const val DEFAULT_WORKERS = 3
    }
}

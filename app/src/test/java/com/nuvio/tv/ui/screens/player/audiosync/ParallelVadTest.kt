package com.nuvio.tv.ui.screens.player.audiosync

import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ParallelVadTest {
    private val weights = SileroVadWeights.read(
        listOf("src/main/res/raw/silero_vad_v5_16k.bin", "app/src/main/res/raw/silero_vad_v5_16k.bin")
            .map(::File).first(File::exists).inputStream(),
    )

    /** Voiced bursts (a harmonic buzz with moving formants) between quiet noise. */
    private fun speechLike(seconds: Int): FloatArray {
        val random = Random(7)
        return FloatArray(seconds * RATE) { i ->
            val t = i / RATE.toDouble()
            val voiced = (t % 3.0) < 1.7 && (t % 0.35) < 0.27
            val noise = (random.nextFloat() - 0.5f) * 0.01f
            if (!voiced) return@FloatArray noise
            val pitch = 130 + 25 * sin(2 * PI * 0.7 * t)
            var value = 0.0
            for (harmonic in 1..18) {
                val frequency = pitch * harmonic
                val formant = 500 + 250 * sin(2 * PI * 2.3 * t)
                value += sin(2 * PI * frequency * t) / (1 + abs(frequency - formant) / 180)
            }
            (value * 0.09).toFloat() + noise
        }
    }

    private class Heard : SpeechAnalyzer.ChunkListener {
        val frames = ArrayList<Int>()
        override fun onChunk(frame: Int, chunk: FloatArray, probability: Float) { frames += frame }
        override fun onReset() = Unit
    }

    private fun analyse(audio: FloatArray, heard: Heard, parallelFrom: Int?, parallelTo: Int = Int.MAX_VALUE): SpeechTimeline {
        val timeline = SpeechTimeline()
        val analyzer = SpeechAnalyzer(SileroVad(weights), timeline).apply { chunkListener = heard }
        val parallel = ParallelVad(weights)
        var offset = 0
        val block = 1_024
        while (offset < audio.size) {
            analyzer.parallel = parallel.takeIf { parallelFrom != null && offset in parallelFrom until parallelTo }
            val count = minOf(block, audio.size - offset)
            analyzer.accept(audio.copyOfRange(offset, offset + count), count, RATE, offset * 1_000_000L / RATE)
            offset += count
        }
        analyzer.finishBlocks()
        parallel.close()
        return timeline
    }

    @Test
    fun `parallel detection hears the same speech in the same order`() {
        val audio = speechLike(40)
        val serialHeard = Heard()
        val serial = analyse(audio, serialHeard, parallelFrom = null).snapshot(0, 1_240)
        for ((from, to) in listOf(0 to Int.MAX_VALUE, 0 to 20 * RATE, 9 * RATE to 26 * RATE)) {
            val heard = Heard()
            val other = analyse(audio, heard, from, to).snapshot(0, 1_240)
            assertEquals(serialHeard.frames, heard.frames)
            val known = serial.indices.filter { !serial[it].isNaN() }
            assertTrue(known.size > 1_200 && known.none { other[it].isNaN() })
            val differing = known.count { (serial[it] >= 0.5f) != (other[it] >= 0.5f) }
            // This buzz sits near the speech threshold; on spoken Korean and English 0.2 to 0.7 % differed.
            assertTrue(differing <= known.size / 20, "$differing of ${known.size} frames differ")
        }
    }

    @Test
    fun `audio from before a reset is not recorded afterwards`() {
        val audio = speechLike(12)
        val timeline = SpeechTimeline()
        val parallel = ParallelVad(weights, workers = 1)
        val analyzer = SpeechAnalyzer(SileroVad(weights), timeline).apply { this.parallel = parallel }
        analyzer.accept(audio, audio.size, RATE, 0L)
        analyzer.reset()
        timeline.clear()
        val recorded = timeline.knownFrameCount()
        parallel.close()
        Thread.sleep(300)
        assertEquals(recorded, timeline.knownFrameCount())
    }

    private companion object {
        const val RATE = 16_000
    }
}

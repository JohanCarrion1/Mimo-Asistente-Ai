package com.kai.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.sin

/**
 * Plays a short synthesized melody through MediaPlayer so the "Encender música"
 * drawer action actually produces audio with no bundled assets or internet.
 * Pressing the action again stops playback.
 */
class MusicPlayer(context: Context) {

    private val appContext = context.applicationContext
    private var player: MediaPlayer? = null
    private var playing = false

    /** Returns true when playback started (false after it was stopped). */
    fun toggle(): Boolean {
        if (playing) {
            stop()
            return false
        }
        start()
        return true
    }

    fun stop() {
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
        playing = false
    }

    private fun start() {
        val file = runCatching { melodyWavFile() }.getOrNull() ?: return
        runCatching {
            stop()
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener { stop() }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
            }
            mp.start()
            player = mp
            playing = true
        }
    }

    private fun melodyWavFile(): File {
        val dir = File(appContext.cacheDir, "kai_audio").apply { mkdirs() }
        val file = File(dir, "kai_melody.wav")
        file.delete()
        FileOutputStream(file).use { it.write(WavSynth.melody()) }
        return file
    }
}

/** Minimal 16-bit mono WAV synthesiser for a short, pleasant arpeggio. */
object WavSynth {

    private const val SAMPLE_RATE = 22050
    private const val AMPLITUDE = 11000

    // A little C-major arpeggio with rests, enough to be recognizably "music".
    private val melodyNotes = intArrayOf(
        60, -1, 64, -1, 67, -1, 72, -1, 76, 79, 84, -1, 79, 76, 72, 67, 64, 60,
    )
    private const val NOTE_SECONDS = 0.30

    fun melody(): ByteArray {
        val noteSamples = (SAMPLE_RATE * NOTE_SECONDS).toInt()
        val totalSamples = melodyNotes.size * noteSamples
        val pcm = IntArray(totalSamples)

        melodyNotes.forEachIndexed { i, midi ->
            val base = i * noteSamples
            if (midi < 0) return@forEachIndexed
            val freq = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
            val step = 2.0 * PI * freq / SAMPLE_RATE
            val attack = noteSamples / 3
            for (s in 0 until noteSamples) {
                val envelope = when {
                    s < attack -> s.toDouble() / attack
                    else -> 1.0 - 0.7 * (s - attack).toDouble() / (noteSamples - attack)
                }
                val sample = sin(step * s) * envelope
                pcm[base + s] = (sample * AMPLITUDE).toInt()
            }
        }

        return wavBytes(pcm)
    }

    private fun wavBytes(pcm: IntArray): ByteArray {
        val dataSize = pcm.size * 2
        val totalSize = 44 + dataSize
        val out = ByteArray(totalSize)
        writeString(out, 0, "RIFF")
        writeInt(out, 4, totalSize - 8)
        writeString(out, 8, "WAVE")
        writeString(out, 12, "fmt ")
        writeInt(out, 16, 16) // fmt chunk size
        writeShort(out, 20, 1) // PCM
        writeShort(out, 22, 1) // mono
        writeInt(out, 24, SAMPLE_RATE)
        writeInt(out, 28, SAMPLE_RATE * 2) // byte rate
        writeShort(out, 32, 2) // block align
        writeShort(out, 34, 16) // bits per sample
        writeString(out, 36, "data")
        writeInt(out, 40, dataSize)
        pcm.forEachIndexed { i, sample ->
            val lo = sample and 0xFF
            val hi = (sample shr 8) and 0xFF
            out[44 + i * 2] = lo.toByte()
            out[45 + i * 2] = hi.toByte()
        }
        return out
    }

    private fun writeString(b: ByteArray, offset: Int, s: String) {
        s.toByteArray().forEachIndexed { i, v -> b[offset + i] = v }
    }

    private fun writeInt(b: ByteArray, offset: Int, value: Int) {
        b[offset] = (value and 0xFF).toByte()
        b[offset + 1] = ((value shr 8) and 0xFF).toByte()
        b[offset + 2] = ((value shr 16) and 0xFF).toByte()
        b[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeShort(b: ByteArray, offset: Int, value: Int) {
        b[offset] = (value and 0xFF).toByte()
        b[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }
}
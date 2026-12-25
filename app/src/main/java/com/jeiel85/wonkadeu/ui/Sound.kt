package com.jeiel85.wonkadeu.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** What the table asks to hear. The screen knows only this, so that it can be drawn where nothing can sound (the previews). */
interface Sounds {
    /** A card is laid on the pile. */
    fun card()
    /** Cards are taken from the deck. */
    fun take()
    /** An attack card is laid. */
    fun attack()
    fun won()
    fun lost()
}

/** Cards on a wooden table and a few notes, made here instead of shipped as files. */
class Sound(context: Context) : Sounds {
    var on = true
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val dir = context.cacheDir
    @Volatile private var snap: Int? = null
    @Volatile private var slide: Int? = null
    @Volatile private var thump: Int? = null
    @Volatile private var up: Int? = null
    @Volatile private var down: Int? = null

    init {
        // Making the waves takes a moment on a slow phone, so the game starts without waiting for them.
        thread(name = "sound", priority = Thread.MIN_PRIORITY) {
            /** A hiss that is the same every time: a number between -1 and 1 for each sample. */
            fun hiss(t: Double) = (sin((t * RATE).toInt() * 12.9898) * 43758.5453).let { it - Math.floor(it) } * 2 - 1
            // A card snapped down: a short dull tap with a little paper in it.
            snap = load("snap-v1", .12) { t -> (sin(2 * PI * 300 * t) * exp(-70 * t) + .5 * hiss(t) * exp(-120 * t)) * (t / .001).coerceAtMost(1.0) * .55 }
            // Cards drawn across the table: paper sliding.
            slide = load("slide-v1", .22) { t -> hiss(t) * sin(PI * t / .22) * exp(-9 * t) * .3 }
            thump = load("thump-v1", .3) { t -> (sin(2 * PI * (190 - 240 * t) * t) * exp(-16 * t) + .3 * hiss(t) * exp(-90 * t)) * (t / .002).coerceAtMost(1.0) * .6 }
            /** A soft struck note. */
            fun note(t: Double, at: Double, pitch: Double) = if (t < at) 0.0 else (t - at).let { d -> (sin(2 * PI * pitch * d) + .3 * sin(4 * PI * pitch * d)) * exp(-4.5 * d) * (d / .004).coerceAtMost(1.0) }
            up = load("up-v1", 1.6) { t -> (note(t, 0.0, 523.3) + note(t, .16, 659.3) + note(t, .32, 784.0)) * .26 }
            down = load("down-v1", 1.4) { t -> (note(t, 0.0, 440.0) + note(t, .22, 349.2)) * .26 }
        }
    }

    override fun card() = play(snap, .55f)
    override fun take() = play(slide, .55f)
    override fun attack() = play(thump, .6f)
    override fun won() = play(up, .55f)
    override fun lost() = play(down, .5f)
    fun release() = pool.release()

    private fun play(id: Int?, volume: Float) { if (on && id != null) pool.play(id, volume, volume, 1, 0, 1f) }

    private fun load(name: String, seconds: Double, wave: (Double) -> Double): Int? = try {
        val file = File(dir, "$name.wav"); val n = (RATE * seconds).toInt()
        // Written once and kept; a half-written file from a killed app never gets the final name.
        if (!file.exists()) {
            val part = File.createTempFile(name, ".part", dir)
            DataOutputStream(part.outputStream().buffered()).use { o ->
                fun le(v: Int, bytes: Int) = repeat(bytes) { o.write(v shr (8 * it)) }
                o.writeBytes("RIFF"); le(36 + n * 2, 4); o.writeBytes("WAVEfmt "); le(16, 4); le(1, 2); le(1, 2); le(RATE, 4); le(RATE * 2, 4); le(2, 2); le(16, 2); o.writeBytes("data"); le(n * 2, 4)
                for (i in 0 until n) le((wave(i / RATE.toDouble()).coerceIn(-1.0, 1.0) * ((n - i) / 1500.0).coerceAtMost(1.0) * 32000).toInt(), 2)
            }
            if (!part.renameTo(file)) throw IOException("cannot rename $part")
        }
        pool.load(file.path, 1)
    } catch (e: IOException) { Log.w("Wonkadeu", "no sound: $name could not be written", e); null }

    private companion object { const val RATE = 22050 }
}

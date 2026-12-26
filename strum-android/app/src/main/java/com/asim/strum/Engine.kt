package com.asim.strum

import android.content.res.AssetManager
import android.media.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.pow
import kotlin.random.Random

private const val RATE = 48000

/** One audio thread owns the clock. Chord, capo, BPM and pattern are only read by it, never reset it. */
class Engine(private val assets: AssetManager) {
    @Volatile var chord = Chord(7, Quality.MAJOR)
    @Volatile var capo = 0
    @Volatile var bpm = 90
    @Volatile var pattern = PATTERNS.getValue("Folk")
    @Volatile var playing = false
    val tap = AtomicBoolean(false)
    val usingSamples = assets.list("samples").orEmpty().any { it.endsWith(".wav") }
    @Volatile private var alive = true

    private class Voice(val data: FloatArray, val string: Int, val start: Long, val gain: Float) {
        var pos = 0
        var fade = 1f
        var fadeStep = 0f
    }

    private val thread = Thread(::run, "audio").apply { priority = Thread.MAX_PRIORITY; start() }

    fun release() { alive = false; thread.join() }

    private fun run() {
        val bank = loadBank()
        val buf = FloatArray(192)
        val format = AudioFormat.Builder().setSampleRate(RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(format)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT))
            .build()
        track.play()
        val voices = ArrayList<Voice>()
        var frame = 0L
        var next = 0.0
        var step = 0
        var wasPlaying = false

        fun strum(at: Long, stroke: Char) {
            val notes = pitches(chord.frets, capo)
            var order = (0..5).filter { notes[it] != X }
            if (stroke == 'U') order = order.reversed().take(4)
            val level = when (stroke) { 'A' -> 1f; 'U' -> 0.55f; else -> 0.75f }
            order.forEachIndexed { i, s ->
                val start = at + i * RATE * (10 + Random.nextInt(4)) / 1000
                val v = Voice(bank.getValue(notes[s]), s, start, level * (0.85f + Random.nextFloat() * 0.3f))
                if (stroke == 'M') v.fadeStep = 1f / (RATE * 0.08f)
                voices.add(v)
            }
        }

        while (alive) {
            val isPlaying = playing
            if (isPlaying && !wasPlaying) { next = frame.toDouble(); step = 0 }
            wasPlaying = isPlaying
            if (tap.getAndSet(false) && !isPlaying) strum(frame, 'D')
            if (isPlaying && next < frame + buf.size) {
                val p = pattern
                val stroke = p[step % p.length]
                if (stroke != '.') strum(next.toLong(), stroke)
                next += RATE * 30.0 / bpm // one eighth note
                step++
            }
            for (i in buf.indices) {
                var mix = 0f
                for (v in voices) {
                    if (frame < v.start || v.pos >= v.data.size || v.fade <= 0f) continue
                    // A new attack on a string damps the old note over 5 ms, so no clicks.
                    if (v.pos == 0) for (o in voices) if (o !== v && o.string == v.string && o.pos > 0) o.fadeStep = 1f / (RATE * 0.005f)
                    mix += v.data[v.pos++] * v.gain * v.fade
                    v.fade -= v.fadeStep
                }
                buf[i] = (mix * 0.22f).coerceIn(-1f, 1f)
                frame++
            }
            voices.removeAll { it.pos >= it.data.size || it.fade <= 0f }
            track.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING)
        }
        track.release()
    }

    /** MIDI 40..90 covers every chord here with capo 0..12. */
    private fun loadBank(): Map<Int, FloatArray> {
        val files = assets.list("samples").orEmpty().filter { it.endsWith(".wav") }
            .mapNotNull { f -> f.removeSuffix(".wav").toIntOrNull()?.let { it to readWav("samples/$f") } }.toMap()
        return (40..90).associateWith { midi ->
            val base = files.keys.minByOrNull { kotlin.math.abs(it - midi) }
            if (base == null) testTone(midi) else resample(files.getValue(base), 2.0.pow((midi - base) / 12.0))
        }
    }

    private fun resample(src: FloatArray, ratio: Double) = FloatArray((src.size / ratio).toInt()) {
        val x = it * ratio
        val i = x.toInt()
        val a = src[i]
        val b = if (i + 1 < src.size) src[i + 1] else 0f
        a + (b - a) * (x - i).toFloat()
    }

    /** 16-bit PCM WAV, downmixed to mono and converted to 48 kHz. */
    private fun readWav(path: String): FloatArray {
        val b = ByteBuffer.wrap(assets.open(path).use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
        var at = 12
        var channels = 1
        var rate = RATE
        while (at + 8 <= b.limit()) {
            val id = String(b.array(), at, 4)
            val size = b.getInt(at + 4)
            if (id == "fmt ") {
                require(b.getShort(at + 8).toInt() == 1 && b.getShort(at + 22).toInt() == 16) { "$path must be 16-bit PCM" }
                channels = b.getShort(at + 10).toInt()
                rate = b.getInt(at + 12)
            }
            if (id == "data") {
                val mono = FloatArray(size / 2 / channels) { n ->
                    var sum = 0f
                    for (c in 0 until channels) sum += b.getShort(at + 8 + (n * channels + c) * 2) / 32768f
                    sum / channels
                }
                return resample(mono, rate.toDouble() / RATE)
            }
            at += 8 + size + size % 2
        }
        error("No audio data in $path")
    }

    /** Temporary plucked-string synth so the app makes sound before you add recordings. */
    private fun testTone(midi: Int): FloatArray {
        val n = (RATE / (440.0 * 2.0.pow((midi - 69) / 12.0))).toInt()
        val out = FloatArray(RATE * 5 / 2)
        for (i in out.indices) out[i] = if (i <= n) Random.nextFloat() - 0.5f else 0.498f * (out[i - n] + out[i - n - 1])
        return out
    }
}

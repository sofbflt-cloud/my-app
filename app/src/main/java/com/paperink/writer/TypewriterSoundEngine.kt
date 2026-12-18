package com.paperink.writer

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Small original, procedurally generated typewriter sounds.
 * Audio is created locally and cached; no bundled third-party recordings.
 */
class TypewriterSoundEngine(context: Context) {
    private val pool: SoundPool
    private val sounds = mutableMapOf<String, Int>()
    private val ready = mutableSetOf<Int>()
    private val root = File(context.cacheDir, "paper-ink-sounds").apply { mkdirs() }

    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(attributes)
            .build()

        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) ready.add(sampleId)
        }

        load("soft-key", makeWav("soft-key", 22050, 1740.0, 0.055, 2))
        load("classic-key", makeWav("classic-key", 22050, 2260.0, 0.072, 4))
        load("heavy-key", makeWav("heavy-key", 22050, 980.0, 0.095, 6))
        load("space", makeWav("space", 22050, 520.0, 0.075, 3))
        load("delete", makeWav("delete", 22050, 1320.0, 0.048, 2))
        load("return", makeWav("return", 22050, 640.0, 0.46, 7))
        load("bell", makeBell())
    }

    fun playKey(profile: Int = 1, volume: Float = .48f) {
        val name = when (profile.coerceIn(0, 2)) {
            0 -> "soft-key"
            1 -> "classic-key"
            else -> "heavy-key"
        }
        play(name, volume)
    }

    fun playSpace(volume:Float=.36f) {
        play("space",volume)
    }

    fun playDelete(profile:Int=1) {
        val volume=when(profile.coerceIn(0,2)) {
            0 -> .24f
            1 -> .34f
            else -> .44f
        }
        play("delete",volume)
    }

    fun playReturn(profile: Int = 1, bell: Boolean = true) {
        play("return", if (profile == 0) .42f else .62f)
        if (bell) play("bell", .34f)
    }

    private fun play(name: String, volume: Float) {
        val id = sounds[name] ?: return
        // Never replay buffered keystrokes after loading: delayed bursts sound
        // wrong and can mask the user's next input. The next key plays normally.
        if (ready.contains(id)) playNow(name, volume)
    }

    private fun playNow(name: String, volume: Float) {
        val id = sounds[name] ?: return
        if (!ready.contains(id)) return
        pool.play(id, volume, volume, 1, 0, 1f)
    }

    private fun load(name: String, bytes: ByteArray) {
        val file = File(root, "$name.wav")
        if (!file.exists() || file.length() != bytes.size.toLong()) {
            FileOutputStream(file).use { it.write(bytes) }
        }
        sounds[name] = pool.load(file.absolutePath, 1)
    }

    private fun makeWav(
        name: String,
        sampleRate: Int,
        frequency: Double,
        duration: Double,
        texture: Int
    ): ByteArray {
        val count = (sampleRate * duration).toInt().coerceAtLeast(1)
        val pcm = ByteArray(count * 2)
        var seed = name.hashCode().toLong() xor 0x51A7C3L
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val envelope = exp(-t * (if (texture > 4) 42.0 else 58.0))
            seed = (seed * 1103515245L + 12345L) and 0x7fffffff
            val noise = ((seed / 32768L) % 65536L - 32768L) / 32768.0
            val fundamental = sin(2.0 * PI * frequency * t)
            val overtone = sin(2.0 * PI * frequency * 1.73 * t) * .28
            val transient = if (t < .009) noise * (texture * .10) else noise * .045
            val sample = ((fundamental * .52 + overtone + transient) * envelope * 10500.0)
                .toInt().coerceIn(-32768, 32767)
            pcm[i * 2] = (sample and 0xff).toByte()
            pcm[i * 2 + 1] = ((sample shr 8) and 0xff).toByte()
        }
        return wrapWav(pcm, sampleRate)
    }

    private fun makeBell(): ByteArray {
        val sampleRate = 22050
        val duration = .62
        val count = (sampleRate * duration).toInt()
        val pcm = ByteArray(count * 2)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val envelope = exp(-t * 5.6)
            val ring = sin(2.0 * PI * 880.0 * t) * .7 +
                sin(2.0 * PI * 1320.0 * t) * .22 +
                sin(2.0 * PI * 1760.0 * t) * .08
            val sample = (ring * envelope * 10500.0).toInt().coerceIn(-32768, 32767)
            pcm[i * 2] = (sample and 0xff).toByte()
            pcm[i * 2 + 1] = ((sample shr 8) and 0xff).toByte()
        }
        return wrapWav(pcm, sampleRate)
    }

    private fun wrapWav(pcm: ByteArray, sampleRate: Int): ByteArray {
        val bytes = java.io.ByteArrayOutputStream(44 + pcm.size)
        val out = DataOutputStream(bytes)
        fun text(s: String) = out.writeBytes(s)
        fun le16(v: Int) {
            out.writeByte(v and 0xff)
            out.writeByte((v shr 8) and 0xff)
        }
        fun le32(v: Int) {
            le16(v and 0xffff)
            le16((v shr 16) and 0xffff)
        }
        text("RIFF"); le32(36 + pcm.size); text("WAVE")
        text("fmt "); le32(16); le16(1); le16(1)
        le32(sampleRate); le32(sampleRate * 2); le16(2); le16(16)
        text("data"); le32(pcm.size)
        out.write(pcm)
        out.flush()
        return bytes.toByteArray()
    }

    fun release() {
        ready.clear()
        sounds.clear()
        pool.release()
    }
}

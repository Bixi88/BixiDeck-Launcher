package com.example.decklauncher

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.pow
import kotlin.math.sin

/**
 * Effetti sonori veri: i suoni integrati vengono sintetizzati (nessun file da distribuire),
 * quelli importati arrivano dai file scelti dall'utente. 8 categorie, l'ultima è la musica di sottofondo.
 */
class SoundEngine(private val context: Context, private val repo: AppRepository) {

    companion object {
        const val CATS = 8
        const val MUSIC = 7
        const val BUILTIN = 6
        private const val SR = 22050
        val PREFIX = listOf("S", "WT", "SP", "GN", "LG", "GN", "IS")
        val MUSIC_NAMES = listOf("B-BIT", "AMBIENT", "BATTLE", "CARTOON", "CATHEDRAL", "CHIP")
    }

    private val dir = File(context.filesDir, "synth").apply { mkdirs() }
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(attrs).build()
    private val ids = ConcurrentHashMap<String, Int>()
    private val ready = ConcurrentHashMap.newKeySet<Int>()
    private val volumes = FloatArray(CATS) { repo.getFloat("vol_$it", 0.8f) }
    private val selections = IntArray(CATS) { repo.getInt("snd_sel_$it", if (it == MUSIC) 0 else 1) }

    private var music: MediaPlayer? = null
    private var preview: MediaPlayer? = null

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status -> if (status == 0) ready.add(sampleId) }
        Thread {
            try {
                for (cat in 0 until MUSIC) pathFor(cat, selections[cat])?.let { load(it) }
            } catch (e: Exception) {
            }
        }.start()
    }

    // ---------------------------------------------------------------- elenco campioni

    fun labels(cat: Int): List<String> {
        val base = if (cat == MUSIC) MUSIC_NAMES else (1..BUILTIN).map { "${PREFIX[cat]}$it" }
        return listOf("NESSUNO") + base + repo.soundImports(cat).map { it.name.uppercase().take(10) }
    }

    fun selection(cat: Int): Int = selections[cat]

    fun isImport(idx: Int): Boolean = idx > BUILTIN

    fun volume(cat: Int): Float = volumes[cat]

    fun setVolume(cat: Int, v: Float) {
        volumes[cat] = v
        repo.setFloat("vol_$cat", v)
        if (cat == MUSIC) music?.setVolume(v, v)
    }

    fun select(cat: Int, idx: Int) {
        selections[cat] = idx
        repo.setInt("snd_sel_$cat", idx)
        if (cat == MUSIC) {
            startMusic()
        } else {
            Thread { pathFor(cat, idx)?.let { load(it) } }.start()
        }
    }

    fun importFile(cat: Int, uri: Uri): SoundImport? = repo.importSound(cat, uri)

    fun removeImport(cat: Int, idx: Int) {
        if (!isImport(idx)) return
        repo.removeSoundImport(cat, idx - BUILTIN - 1)
        when {
            selections[cat] == idx -> select(cat, 0)
            selections[cat] > idx -> { selections[cat] = selections[cat] - 1; repo.setInt("snd_sel_$cat", selections[cat]) }
        }
    }

    private fun pathFor(cat: Int, idx: Int): String? {
        if (idx <= 0) return null
        if (idx <= BUILTIN) return builtinFile(cat, idx).absolutePath
        return repo.soundImports(cat).getOrNull(idx - BUILTIN - 1)?.file
    }

    private fun load(path: String): Int = ids.getOrPut(path) { pool.load(path, 1) }

    // ---------------------------------------------------------------- riproduzione

    fun play(cat: Int) {
        if (cat == MUSIC || cat !in 0 until CATS) return
        val vol = volumes[cat]
        if (vol <= 0.001f) return
        val path = pathFor(cat, selections[cat]) ?: return
        val id = load(path)
        if (id in ready) pool.play(id, vol, vol, 1, 0, 1f)
    }

    /** Prova il campione scelto: restituisce la durata in ms (0 = niente da riprodurre). */
    fun preview(cat: Int): Int {
        stopPreview()
        if (cat == MUSIC) {
            startMusic()
            return if (music != null) 6000 else 0
        }
        val path = pathFor(cat, selections[cat]) ?: return 0
        return try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(attrs)
            mp.setDataSource(path)
            mp.prepare()
            val v = volumes[cat]
            mp.setVolume(v, v)
            mp.setOnCompletionListener { p ->
                try { p.release() } catch (e: Exception) { }
                if (preview === p) preview = null
            }
            mp.start()
            preview = mp
            mp.duration.coerceIn(150, 8000)
        } catch (e: Exception) {
            0
        }
    }

    fun stopPreview() {
        try { preview?.release() } catch (e: Exception) { }
        preview = null
    }

    // ---------------------------------------------------------------- musica di sottofondo

    fun startMusic() {
        stopMusic()
        val random = repo.getBool(LauncherState.KEY_RANDOM_MUSIC, false)
        var path = pathFor(MUSIC, selections[MUSIC])
        if (random) {
            val imports = repo.soundImports(MUSIC)
            if (imports.isNotEmpty()) path = imports.random().file
        }
        if (path == null) return
        val v = volumes[MUSIC]
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            mp.setDataSource(path)
            mp.isLooping = !random
            mp.setVolume(v, v)
            mp.setOnCompletionListener { if (random) startMusic() }
            mp.prepare()
            mp.start()
            music = mp
        } catch (e: Exception) {
            music = null
        }
    }

    private fun stopMusic() {
        try { music?.release() } catch (e: Exception) { }
        music = null
    }

    fun pauseMusic() {
        try { if (music?.isPlaying == true) music?.pause() } catch (e: Exception) { }
    }

    fun resumeMusic() {
        val m = music
        if (m == null) {
            startMusic()
        } else {
            try { if (!m.isPlaying) m.start() } catch (e: Exception) { startMusic() }
        }
    }

    fun release() {
        stopPreview()
        stopMusic()
        try { pool.release() } catch (e: Exception) { }
    }

    // ---------------------------------------------------------------- sintesi

    private fun builtinFile(cat: Int, k: Int): File {
        val f = File(dir, "b${cat}_$k.wav")
        if (!f.exists() || f.length() < 100) writeWav(f, if (cat == MUSIC) music(k) else synth(cat, k))
        return f
    }

    private fun hz(semi: Double): Double = 261.63 * 2.0.pow(semi / 12.0)

    private fun tone(buf: FloatArray, startMs: Int, lenMs: Int, f0: Double, f1: Double, wave: Int, amp: Float) {
        val start = startMs * SR / 1000
        val len = lenMs * SR / 1000
        var phase = 0.0
        val attack = SR * 0.004
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / len
            val f = f0 + (f1 - f0) * t
            phase += 2.0 * PI * f / SR
            val env = (minOf(1.0, i / attack) * (1.0 - t).pow(1.6)).toFloat()
            val s = when (wave) {
                0 -> sin(phase)
                1 -> if (sin(phase) >= 0.0) 0.6 else -0.6
                else -> (2.0 / PI) * asin(sin(phase))
            }
            buf[idx] += (s * env * amp).toFloat()
        }
    }

    private fun synth(cat: Int, k: Int): FloatArray {
        val wave = (k - 1) % 3
        val shift = (k - 1).toDouble()
        val total = when (cat) {
            0 -> 650
            1 -> 260
            2 -> 220
            3 -> 90
            4 -> 800
            5 -> 70
            else -> 260
        }
        val buf = FloatArray(total * SR / 1000)
        when (cat) {
            0 -> listOf(0.0, 4.0, 7.0, 12.0).forEachIndexed { i, n ->
                tone(buf, i * 110, if (i == 3) 260 else 160, hz(n + shift), hz(n + shift), wave, 0.45f)
            }
            1 -> {
                tone(buf, 0, 240, hz(shift), hz(shift + 12), 0, 0.5f)
                tone(buf, 0, 240, hz(shift + 7), hz(shift + 19), 2, 0.18f)
            }
            2 -> tone(buf, 0, 200, hz(shift + 14), hz(shift + 2), 2, 0.5f)
            3 -> tone(buf, 0, 70, hz(shift + 19), hz(shift + 17), 1, 0.3f)
            4 -> listOf(0.0, 4.0, 7.0, 12.0, 16.0).forEachIndexed { i, n ->
                tone(buf, i * 90, if (i == 4) 330 else 140, hz(n + shift), hz(n + shift), wave, 0.4f)
            }
            5 -> tone(buf, 0, 55, hz(shift + 24), hz(shift + 22), 2, 0.3f)
            else -> {
                tone(buf, 0, 100, hz(shift + 7), hz(shift + 7), wave, 0.4f)
                tone(buf, 70, 170, hz(shift + 14), hz(shift + 14), wave, 0.4f)
            }
        }
        return buf
    }

    /** Piccolo loop musicale (arpeggio + basso su 4 accordi). */
    private fun music(k: Int): FloatArray {
        val bpm = 84 + k * 7
        val stepMs = (60000 / bpm) / 2
        val bars = listOf(0.0, -4.0, -7.0, -2.0).map { it + (k - 1) * 2.0 - 12.0 }
        val pattern = listOf(0.0, 7.0, 12.0, 7.0, 3.0, 10.0, 15.0, 10.0)
        val totalMs = stepMs * 8 * bars.size + 400
        val buf = FloatArray(totalMs * SR / 1000)
        val wave = (k - 1) % 3
        bars.forEachIndexed { b, root ->
            tone(buf, b * 8 * stepMs, stepMs * 6, hz(root - 12), hz(root - 12), 0, 0.28f)
            pattern.forEachIndexed { s, n ->
                tone(buf, (b * 8 + s) * stepMs, stepMs, hz(root + n), hz(root + n), wave, 0.16f)
            }
        }
        return buf
    }

    private fun writeWav(f: File, data: FloatArray) {
        var peak = 0f
        for (v in data) peak = maxOf(peak, abs(v))
        val gain = if (peak > 0.9f) 0.9f / peak else 1f
        val pcm = ByteArray(data.size * 2)
        for (i in data.indices) {
            val s = (data[i] * gain * 32767f).toInt().coerceIn(-32768, 32767)
            pcm[2 * i] = (s and 0xff).toByte()
            pcm[2 * i + 1] = ((s shr 8) and 0xff).toByte()
        }
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt(36 + pcm.size)
        h.put("WAVE".toByteArray()); h.put("fmt ".toByteArray()); h.putInt(16)
        h.putShort(1.toShort()); h.putShort(1.toShort()); h.putInt(SR); h.putInt(SR * 2)
        h.putShort(2.toShort()); h.putShort(16.toShort())
        h.put("data".toByteArray()); h.putInt(pcm.size)
        FileOutputStream(f).use { o -> o.write(h.array()); o.write(pcm) }
    }
}

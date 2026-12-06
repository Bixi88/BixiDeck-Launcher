package com.example.decklauncher

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Controllo e download degli aggiornamenti dalle release GitHub del progetto (solo api.github.com). */
object Updater {
    data class Info(val build: Int, val tag: String, val url: String, val size: Long)

    /** Ultima release pubblicata (tag "build-N" + APK allegato). Lancia IOException se qualcosa non va. */
    fun fetchLatest(repo: String): Info {
        if (repo.isBlank()) throw IOException("repo sconosciuto")
        val c = URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "DeckLauncher")
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name")
            val build = Regex("\\d+").find(tag)?.value?.toIntOrNull() ?: throw IOException("tag non valido")
            val assets = json.optJSONArray("assets") ?: throw IOException("nessun file")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) {
                    return Info(build, tag, a.getString("browser_download_url"), a.optLong("size"))
                }
            }
            throw IOException("nessun APK nella release")
        } finally {
            c.disconnect()
        }
    }

    /** Scarica l'APK in cache (se già completo lo riusa). [onProgress] riceve 0..1 solo quando cambia la percentuale. */
    fun download(cacheDir: File, info: Info, onProgress: (Float) -> Unit): File {
        val dir = File(cacheDir, "updates").also { it.mkdirs() }
        val target = File(dir, "deck-launcher-${info.build}.apk")
        dir.listFiles()?.forEach { if (it != target) it.delete() }
        if (target.exists() && info.size > 0 && target.length() == info.size) return target

        val tmp = File(dir, "download.tmp")
        val c = URL(info.url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "DeckLauncher")
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val total = if (c.contentLengthLong > 0) c.contentLengthLong else info.size
            var done = 0L
            var lastPct = -1
            c.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt()
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct / 100f)
                            }
                        }
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) throw IOException("rename fallito")
        return target
    }
}

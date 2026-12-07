package com.example.decklauncher

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Ricerca online della copertina a partire dal NOME inserito dall'utente.
 * Fonti: Steam (copertina verticale 600x900, senza chiave) e Libretro thumbnails (box art delle ROM).
 * Nessuna chiave API, nessuna dipendenza esterna.
 */
object CoverSearch {
    private const val UA = "BixiDeck/1.0"
    private const val MIN_SCORE = 0.75
    private const val MAX_BYTES = 8 * 1024 * 1024

    private val listingCache = HashMap<String, List<String>>()

    /** Etichetta piattaforma del launcher -> cartella di thumbnails.libretro.com. */
    private val LIBRETRO = mapOf(
        "NES" to "Nintendo - Nintendo Entertainment System",
        "SNES" to "Nintendo - Super Nintendo Entertainment System",
        "GAME BOY" to "Nintendo - Game Boy",
        "GB COLOR" to "Nintendo - Game Boy Color",
        "GBA" to "Nintendo - Game Boy Advance",
        "N64" to "Nintendo - Nintendo 64",
        "NDS" to "Nintendo - Nintendo DS",
        "3DS" to "Nintendo - Nintendo 3DS",
        "MEGA DRIVE" to "Sega - Mega Drive - Genesis",
        "32X" to "Sega - 32X",
        "MASTER SYSTEM" to "Sega - Master System - Mark III",
        "GAME GEAR" to "Sega - Game Gear",
        "PC ENGINE" to "NEC - PC Engine - TurboGrafx 16",
        "ATARI 2600" to "Atari - 2600",
        "ATARI 7800" to "Atari - 7800",
        "LYNX" to "Atari - Lynx",
        "NEO GEO POCKET" to "SNK - Neo Geo Pocket",
        "WONDERSWAN" to "Bandai - WonderSwan",
        // ROM in archivi/immagini: la piattaforma è il nome della cartella, in maiuscolo
        "PSX" to "Sony - PlayStation",
        "PS1" to "Sony - PlayStation",
        "PLAYSTATION" to "Sony - PlayStation",
        "PS2" to "Sony - PlayStation 2",
        "PSP" to "Sony - PlayStation Portable",
        "GAMECUBE" to "Nintendo - GameCube",
        "GC" to "Nintendo - GameCube",
        "WII" to "Nintendo - Wii",
        "DREAMCAST" to "Sega - Dreamcast",
        "SATURN" to "Sega - Saturn",
    )

    /**
     * Elenco di URL candidati, dal più adatto al meno adatto.
     * La ricerca usa esattamente [query] (il titolo scritto dall'utente).
     */
    fun candidates(query: String, platform: String, isRom: Boolean): List<String> {
        val q = query.trim()
        if (tokens(q).isEmpty()) return emptyList()
        val out = ArrayList<String>()
        if (isRom) out += try { libretro(q, platform) } catch (e: Exception) { emptyList() }
        out += try { steam(q) } catch (e: Exception) { emptyList() }
        return out.distinct()
    }

    /**
     * Immagini ORIZZONTALI per lo sfondo del tema Switch, dalla più adatta alla meno adatta.
     * ROM: schermate di gioco di Libretro, poi Steam. Giochi: grafica "hero" di Steam.
     */
    fun backdropCandidates(query: String, platform: String, isRom: Boolean): List<String> {
        val q = query.trim()
        if (tokens(q).isEmpty()) return emptyList()
        val out = ArrayList<String>()
        if (isRom) out += try { libretro(q, platform, "Named_Snaps", 3) } catch (e: Exception) { emptyList() }
        out += try { steamHeroes(q) } catch (e: Exception) { emptyList() }
        return out.distinct()
    }

    /** Scarica e decodifica un'immagine (ridotta se enorme). Null se non disponibile. */
    fun download(url: String): Bitmap? {
        val c = open(url) ?: return null
        return try {
            if (c.responseCode != 200) return null
            val bytes = c.inputStream.use { readCapped(it) } ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (e: Exception) {
            null
        } finally {
            c.disconnect()
        }
    }

    /** Riduce l'immagine a [max] px sul lato lungo (per tenere leggero l'elenco di anteprime). */
    fun downscale(src: Bitmap, max: Int): Bitmap {
        val biggest = maxOf(src.width, src.height)
        if (biggest <= max) return src
        val k = max / biggest.toFloat()
        return Bitmap.createScaledBitmap(
            src, (src.width * k).toInt().coerceAtLeast(1), (src.height * k).toInt().coerceAtLeast(1), true,
        )
    }

    // ---------------------------------------------------------------- Steam

    private fun steamIds(q: String): List<Int> {
        val body = getText("https://store.steampowered.com/api/storesearch/?term=${enc(q)}&l=english&cc=us") ?: return emptyList()
        val items = JSONObject(body).optJSONArray("items") ?: return emptyList()
        val scored = ArrayList<Pair<Double, Int>>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val id = item.optInt("id", 0)
            if (id <= 0) continue
            val s = score(q, item.optString("name"))
            if (s >= MIN_SCORE) scored.add(s to id)
        }
        return scored.sortedByDescending { it.first }.take(5).map { it.second }
    }

    private fun steam(q: String): List<String> {
        val ids = steamIds(q)
        val base = "https://cdn.cloudflare.steamstatic.com/steam/apps"
        // Prima le copertine verticali, poi (ultima spiaggia) le immagini orizzontali.
        return ids.map { "$base/$it/library_600x900.jpg" } + ids.map { "$base/$it/header.jpg" }
    }

    /** Grafica orizzontale larga (1920x620) e, in ultima istanza, l'intestazione del negozio. */
    private fun steamHeroes(q: String): List<String> {
        val ids = steamIds(q).take(3)
        val base = "https://cdn.cloudflare.steamstatic.com/steam/apps"
        return ids.map { "$base/$it/library_hero.jpg" } + ids.map { "$base/$it/header.jpg" }
    }

    // ---------------------------------------------------------------- Libretro

    private fun libretro(q: String, platform: String, dir: String = "Named_Boxarts", limit: Int = 6): List<String> {
        val folder = LIBRETRO[platform.trim().uppercase()] ?: return emptyList()
        val base = "https://thumbnails.libretro.com/${folder.replace(" ", "%20")}/$dir/"
        val names = listing(folder, base)
        if (names.isEmpty()) return emptyList()
        val scored = ArrayList<Triple<Double, Int, String>>()
        for (href in names) {
            val decoded = Uri.decode(href).removeSuffix(".png")
            val plain = decoded.replace(Regex("\\s*[(\\[][^)\\]]*[)\\]]"), "")
            val s = score(q, plain)
            if (s < MIN_SCORE) continue
            val region = when {
                decoded.contains("(Europe") -> 0
                decoded.contains("(USA") -> 1
                else -> 2
            }
            scored.add(Triple(s, region, href))
        }
        return scored
            .sortedWith(compareByDescending<Triple<Double, Int, String>> { it.first }.thenBy { it.second })
            .take(limit)
            .map { base + it.third }
    }

    private fun listing(folder: String, base: String): List<String> {
        synchronized(listingCache) { listingCache[base]?.let { return it } }
        val html = getText(base, 4 * 1024 * 1024) ?: return emptyList()
        val list = Regex("href=\"([^\"]+?\\.png)\"").findAll(html).map { it.groupValues[1] }.toList()
        if (list.isNotEmpty()) synchronized(listingCache) { listingCache[base] = list }
        return list
    }

    // ---------------------------------------------------------------- somiglianza nomi

    private fun tokens(s: String): Set<String> =
        s.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
            .split(' ').filter { it.isNotEmpty() }.toSet()

    /** 0..1. I numeri devono coincidere (così "Gioco 2" non viene scambiato con "Gioco"). */
    private fun score(query: String, candidate: String): Double {
        val x = tokens(query)
        val y = tokens(candidate)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        val nx = x.filter { t -> t.all { it.isDigit() } }.toSet()
        val ny = y.filter { t -> t.all { it.isDigit() } }.toSet()
        if (nx != ny) return 0.0
        val common = x.intersect(y).size
        val dice = 2.0 * common / (x.size + y.size)
        // "FIFA 23" deve trovare anche "EA SPORTS FIFA 23"
        return if (x.size >= 2 && y.containsAll(x)) maxOf(dice, 0.8) else dice
    }

    // ---------------------------------------------------------------- rete

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun open(url: String): HttpURLConnection? = try {
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 15000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
        }
    } catch (e: Exception) {
        null
    }

    private fun getText(url: String, cap: Int = 1024 * 1024): String? {
        val c = open(url) ?: return null
        return try {
            if (c.responseCode != 200) return null
            val bytes = c.inputStream.use { readCapped(it, cap) } ?: return null
            String(bytes, Charsets.UTF_8)
        } catch (e: Exception) {
            null
        } finally {
            c.disconnect()
        }
    }

    private fun readCapped(input: java.io.InputStream, cap: Int = MAX_BYTES): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > cap) return null
        }
        return out.toByteArray()
    }
}

package com.example.decklauncher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class EntryKind { APP, ROM, SHORTCUT }

/**
 * Una voce della Raccolta: un'app installata, una ROM trovata nella cartella scelta
 * oppure una scorciatoia di un'altra app.
 */
data class AppEntry(
    val id: String,
    val label: String,
    val kind: EntryKind = EntryKind.APP,
    val packageName: String = id,
    val installTime: Long = 0L,
    val isGame: Boolean = false,
    val platform: String = "",
    /** ROM: URI del documento. Scorciatoia: id della scorciatoia. */
    val extra: String = "",
)

class AppIcon(val image: ImageBitmap, val color: Color, val custom: Boolean = false)

class SoundImport(val file: String, val name: String)

/** Tutto resta in locale: lista app dal PackageManager, preferenze in SharedPreferences private. */
class AppRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("deck", Context.MODE_PRIVATE)
    private val iconCache = ConcurrentHashMap<String, AppIcon>()
    private val coverDir = File(context.filesDir, "covers").apply { mkdirs() }
    private val soundDir = File(context.filesDir, "sounds").apply { mkdirs() }
    private val backdropDir = File(context.filesDir, "backdrops").apply { mkdirs() }

    // ---------------------------------------------------------------- app

    fun loadApps(): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        val out = ArrayList<AppEntry>()
        for (ri in infos) {
            val pkg = ri.activityInfo.packageName
            if (pkg == context.packageName) continue
            val ai = ri.activityInfo.applicationInfo
            val custom = prefs.getString("title_$pkg", null)
            val label = if (!custom.isNullOrBlank()) custom else ri.loadLabel(pm).toString()
            val installed = try {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0).firstInstallTime
            } catch (e: Exception) {
                0L
            }
            @Suppress("DEPRECATION")
            val game = ai.category == ApplicationInfo.CATEGORY_GAME ||
                (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            out.add(AppEntry(id = pkg, label = label, kind = EntryKind.APP, packageName = pkg, installTime = installed, isGame = game))
        }
        return out.distinctBy { it.id }.sortedBy { it.label.lowercase() }
    }

    fun loadIcon(entry: AppEntry): AppIcon? {
        iconCache[entry.id]?.let { return it }
        coverFile(entry.id)?.let { f ->
            val bmp = BitmapFactory.decodeFile(f.absolutePath)
            if (bmp != null) return makeIcon(bmp, entry.id, true)
        }
        if (entry.kind != EntryKind.APP) return null
        return try {
            val drawable = context.packageManager.getApplicationIcon(entry.packageName)
            val size = 256
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(bmp))
            makeIcon(bmp, entry.id, false)
        } catch (e: Exception) {
            null
        }
    }

    private fun makeIcon(bmp: Bitmap, key: String, custom: Boolean): AppIcon {
        val px = Bitmap.createScaledBitmap(bmp, 1, 1, true).getPixel(0, 0)
        val avg = Color(px).copy(alpha = 1f)
        // Scurisce verso il blu notte per mantenere lo stile uniforme
        val tint = androidx.compose.ui.graphics.lerp(avg, Color(0xFF0A1A66), 0.35f)
        return AppIcon(bmp.asImageBitmap(), tint, custom).also { iconCache[key] = it }
    }

    // ---------------------------------------------------------------- preferiti, recenti, nascosti

    fun loadFavorites(): Set<String> = prefs.getStringSet(KEY_FAV, emptySet())?.toSet() ?: emptySet()

    fun saveFavorites(value: Set<String>) {
        prefs.edit().putStringSet(KEY_FAV, value).apply()
    }

    fun loadHidden(): Set<String> = prefs.getStringSet(KEY_HIDDEN, emptySet())?.toSet() ?: emptySet()

    fun saveHidden(value: Set<String>) {
        prefs.edit().putStringSet(KEY_HIDDEN, value).apply()
    }

    fun loadRecents(): List<String> =
        (prefs.getString(KEY_RECENT, "") ?: "").split("\n").filter { it.isNotBlank() }

    fun saveRecents(value: List<String>) {
        prefs.edit().putString(KEY_RECENT, value.joinToString("\n")).apply()
    }

    // ---------------------------------------------------------------- titoli e copertine personalizzati

    fun setTitle(id: String, title: String) {
        prefs.edit().putString("title_$id", title).apply()
    }

    fun clearTitle(id: String) {
        prefs.edit().remove("title_$id").apply()
    }

    /** Titolo originale della voce, senza l'eventuale titolo personalizzato. */
    fun defaultLabel(e: AppEntry): String = try {
        when (e.kind) {
            EntryKind.APP -> {
                val pm = context.packageManager
                pm.getApplicationInfo(e.packageName, 0).loadLabel(pm).toString()
            }
            EntryKind.ROM -> loadRomsRaw().firstOrNull { it.id == e.id }?.label ?: e.label
            EntryKind.SHORTCUT -> {
                val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
                val q = LauncherApps.ShortcutQuery()
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
                    .setPackage(e.packageName)
                    .setShortcutIds(listOf(e.extra))
                la.getShortcuts(q, Process.myUserHandle())?.firstOrNull()?.shortLabel?.toString() ?: e.label
            }
        }
    } catch (ex: Exception) {
        e.label
    }

    fun coverFile(id: String): File? =
        prefs.getString("cover_$id", null)?.let { File(it) }?.takeIf { it.exists() }

    fun hasCover(id: String): Boolean = coverFile(id) != null

    fun coverCount(): Int = prefs.all.keys.count { it.startsWith("cover_") && coverFile(it.removePrefix("cover_")) != null }

    fun setCover(id: String, uri: Uri): Boolean {
        val bmp = decodeScaled(uri, 640) ?: return false
        return setCoverBitmap(id, bmp)
    }

    /** Salva una copertina già in memoria (usata dalla ricerca online). Riduce a max 640 px. */
    fun setCoverBitmap(id: String, src: Bitmap, max: Int = 640): Boolean {
        val biggest = maxOf(src.width, src.height)
        val bmp = if (biggest > max) {
            val k = max / biggest.toFloat()
            Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1), (src.height * k).toInt().coerceAtLeast(1), true)
        } else src
        return try {
            val hash = id.hashCode().toLong() and 0xffffffffL
            val f = File(coverDir, "c_${hash}_${System.currentTimeMillis()}.png")
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            coverFile(id)?.delete()
            prefs.edit().putString("cover_$id", f.absolutePath).apply()
            iconCache.remove(id)
            true
        } catch (e: Exception) {
            false
        }
    }

    // ---------------------------------------------------------------- sfondi orizzontali (tema Switch)

    private fun backdropFile(id: String, ext: String): File {
        val d = java.security.MessageDigest.getInstance("SHA-1").digest(id.toByteArray())
        return File(backdropDir, d.joinToString("") { "%02x".format(it) } + "." + ext)
    }

    fun loadBackdrop(id: String): Bitmap? {
        val f = backdropFile(id, "jpg")
        return if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    }

    /**
     * Sfondo orizzontale di un gioco: dalla cache su disco, altrimenti scaricato (Steam / Libretro) e salvato.
     * Le app normali non vengono mai cercate online. Da chiamare FUORI dal thread principale.
     */
    fun fetchBackdrop(e: AppEntry, allowNetwork: Boolean): Bitmap? {
        loadBackdrop(e.id)?.let { return it }
        if (!allowNetwork) return null
        if (e.kind == EntryKind.SHORTCUT || (e.kind == EntryKind.APP && !e.isGame)) return null
        val miss = backdropFile(e.id, "miss")
        // Un tentativo andato a vuoto non si ripete per qualche ora (rete assente, gioco non trovato)
        if (miss.exists() && System.currentTimeMillis() - miss.lastModified() < 6L * 3600_000L) return null
        val urls = CoverSearch.backdropCandidates(e.label, e.platform, e.kind == EntryKind.ROM)
        for (url in urls) {
            val bmp = CoverSearch.download(url) ?: continue
            if (bmp.width < bmp.height) continue
            return try {
                val small = CoverSearch.downscale(bmp, 1280)
                FileOutputStream(backdropFile(e.id, "jpg")).use { small.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                small
            } catch (ex: Exception) {
                null
            }
        }
        try { miss.writeText("") } catch (ex: Exception) { /* niente cache: riproverà */ }
        return null
    }

    fun clearBackdrops() {
        backdropDir.listFiles()?.forEach { it.delete() }
    }

    fun clearCover(id: String) {
        coverFile(id)?.delete()
        prefs.edit().remove("cover_$id").apply()
        iconCache.remove(id)
    }

    fun clearAllCovers() {
        prefs.all.keys.filter { it.startsWith("cover_") }.forEach { clearCover(it.removePrefix("cover_")) }
    }

    private fun decodeScaled(uri: Uri, max: Int): Bitmap? {
        return try {
            val cr = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > max * 2 || bounds.outHeight / sample > max * 2) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val biggest = maxOf(raw.width, raw.height)
            if (biggest > max) {
                val k = max / biggest.toFloat()
                Bitmap.createScaledBitmap(raw, (raw.width * k).toInt().coerceAtLeast(1), (raw.height * k).toInt().coerceAtLeast(1), true)
            } else raw
        } catch (e: Exception) {
            null
        }
    }

    // ---------------------------------------------------------------- ROM (caricatore giochi retrò)

    private fun loadRomsRaw(): List<AppEntry> =
        (prefs.getString("roms", "") ?: "").split("\n").filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 3) null
            else AppEntry(
                id = "rom:" + p[2], label = p[0], kind = EntryKind.ROM, packageName = "",
                isGame = true, platform = p[1], extra = p[2],
            )
        }

    fun loadRoms(): List<AppEntry> = loadRomsRaw().map { e ->
        val custom = prefs.getString("title_${e.id}", null)
        if (!custom.isNullOrBlank()) e.copy(label = custom) else e
    }

    private fun saveRomsRaw(list: List<AppEntry>) {
        prefs.edit().putString("roms", list.joinToString("\n") { "${it.label}\t${it.platform}\t${it.extra}" }).apply()
    }

    fun saveRoms(list: List<AppEntry>) = saveRomsRaw(list)

    fun removeRom(id: String) {
        saveRomsRaw(loadRomsRaw().filter { it.id != id })
    }

    fun clearRoms() {
        prefs.edit().remove("roms").apply()
    }

    fun treeName(tree: Uri): String = try {
        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        context.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "CARTELLA"
    } catch (e: Exception) {
        "CARTELLA"
    }

    /** Scansiona la cartella scelta (max 5 livelli) cercando file ROM conosciuti. */
    fun scanRoms(tree: Uri): List<AppEntry> {
        val out = ArrayList<AppEntry>()
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        fun walk(docId: String, dirName: String, depth: Int) {
            if (depth > 5 || out.size >= 4000) return
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            context.contentResolver.query(children, cols, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(id, name, depth + 1)
                    } else {
                        val ext = name.substringAfterLast('.', "").lowercase()
                        val platform = platformFor(ext, dirName) ?: continue
                        val doc = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString()
                        val pretty = name.substringBeforeLast('.').replace('_', ' ').trim()
                        out.add(AppEntry(id = "rom:$doc", label = pretty, kind = EntryKind.ROM, packageName = "", isGame = true, platform = platform, extra = doc))
                    }
                }
            }
        }
        try {
            walk(DocumentsContract.getTreeDocumentId(tree), treeName(tree), 0)
        } catch (e: Exception) {
        }
        return out.distinctBy { it.id }.sortedBy { it.label.lowercase() }
    }

    private fun platformFor(ext: String, dir: String): String? {
        ROM_EXT[ext]?.let { return it }
        return if (ext in ARCHIVE_EXT && dir.isNotBlank()) dir.uppercase(Locale.ROOT) else null
    }

    /** Immagini della cartella scelta, per l'abbinamento automatico delle copertine. */
    fun listImages(tree: Uri): List<Pair<String, Uri>> {
        val out = ArrayList<Pair<String, Uri>>()
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        fun walk(docId: String, depth: Int) {
            if (depth > 2 || out.size >= 3000) return
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            context.contentResolver.query(children, cols, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) walk(id, depth + 1)
                    else if (mime.startsWith("image/")) {
                        out.add(name.substringBeforeLast('.') to DocumentsContract.buildDocumentUriUsingTree(tree, id))
                    }
                }
            }
        }
        try {
            walk(DocumentsContract.getTreeDocumentId(tree), 0)
        } catch (e: Exception) {
        }
        return out
    }

    private fun norm(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    /** Abbina le immagini ai titoli (stesso nome, ignorando maiuscole e simboli). */
    fun applyArtwork(tree: Uri, entries: List<AppEntry>): Int {
        val images = listImages(tree).associate { norm(it.first) to it.second }
        var n = 0
        for (e in entries) {
            val uri = images[norm(e.label)] ?: continue
            if (setCover(e.id, uri)) n++
        }
        return n
    }

    // ---------------------------------------------------------------- scorciatoie

    /** Funziona solo se BixiDeck è il launcher predefinito (limite di Android). */
    fun loadShortcuts(packages: List<String>): List<AppEntry> {
        return try {
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            if (!la.hasShortcutHostPermission()) return emptyList()
            val user = Process.myUserHandle()
            val out = ArrayList<AppEntry>()
            for (pkg in packages) {
                val q = LauncherApps.ShortcutQuery()
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
                    .setPackage(pkg)
                val list = la.getShortcuts(q, user) ?: continue
                for (si in list) {
                    val id = "sc:$pkg/${si.id}"
                    val original = si.shortLabel?.toString() ?: continue
                    val custom = prefs.getString("title_$id", null)
                    val label = if (!custom.isNullOrBlank()) custom else original
                    try {
                        val d = la.getShortcutIconDrawable(si, 0)
                        if (d != null) {
                            val size = 256
                            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                            d.setBounds(0, 0, size, size)
                            d.draw(Canvas(bmp))
                            makeIcon(bmp, id, false)
                        }
                    } catch (e: Exception) {
                    }
                    out.add(AppEntry(id = id, label = label, kind = EntryKind.SHORTCUT, packageName = pkg, extra = si.id))
                    if (out.size >= 300) return out
                }
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ---------------------------------------------------------------- analisi

    fun analyze(favorites: Int, hidden: Int): List<Pair<String, String>> {
        val pm = context.packageManager
        val apps = loadApps()
        val now = System.currentTimeMillis()
        var total = 0L
        var biggestName = "-"
        var biggest = -1L
        var games = 0
        var system = 0
        var recent = 0
        for (a in apps) {
            val ai = try {
                pm.getApplicationInfo(a.packageName, 0)
            } catch (e: Exception) {
                continue
            }
            val size = try { File(ai.sourceDir).length() } catch (e: Exception) { 0L }
            total += size
            if (size > biggest) { biggest = size; biggestName = a.label }
            if (a.isGame) games++
            if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) system++
            if (a.installTime > 0 && now - a.installTime < 30L * 86_400_000L) recent++
        }
        val stat = try { StatFs(Environment.getDataDirectory().path) } catch (e: Exception) { null }
        val free = stat?.availableBytes ?: 0L
        val all = stat?.totalBytes ?: 0L
        return listOf(
            "APP NELLA RACCOLTA" to apps.size.toString(),
            "GIOCHI RICONOSCIUTI" to games.toString(),
            "APP DI SISTEMA" to system.toString(),
            "INSTALLATE NEGLI ULTIMI 30 GIORNI" to recent.toString(),
            "PREFERITE" to favorites.toString(),
            "NASCOSTE" to hidden.toString(),
            "SPAZIO OCCUPATO DAGLI APK" to mb(total),
            "APK PIÙ GRANDE" to "${biggestName.uppercase(Locale.ROOT)} (${mb(maxOf(biggest, 0L))})",
            "ARCHIVIAZIONE LIBERA" to "${mb(free)} / ${mb(all)}",
        )
    }

    private fun mb(bytes: Long): String {
        val v = bytes / 1_048_576.0
        return if (v >= 1024) String.format(Locale.US, "%.1f GB", v / 1024.0) else String.format(Locale.US, "%.1f MB", v)
    }

    // ---------------------------------------------------------------- suoni importati

    fun soundImports(cat: Int): List<SoundImport> =
        (prefs.getString("imp_$cat", "") ?: "").split("\n").filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 2) null else SoundImport(p[0], p[1])
        }.filter { File(it.file).exists() }

    private fun saveSoundImports(cat: Int, list: List<SoundImport>) {
        prefs.edit().putString("imp_$cat", list.joinToString("\n") { "${it.file}\t${it.name}" }).apply()
    }

    fun importSound(cat: Int, uri: Uri): SoundImport? {
        return try {
            var name = "SUONO"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0) ?: name
            }
            val ext = name.substringAfterLast('.', "snd")
            val f = File(soundDir, "s${cat}_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(f).use { out -> input.copyTo(out) }
            } ?: return null
            if (f.length() > 40L * 1024 * 1024 || f.length() == 0L) {
                f.delete()
                return null
            }
            val imp = SoundImport(f.absolutePath, name.substringBeforeLast('.').take(24))
            saveSoundImports(cat, soundImports(cat) + imp)
            imp
        } catch (e: Exception) {
            null
        }
    }

    fun removeSoundImport(cat: Int, index: Int) {
        val list = soundImports(cat)
        val target = list.getOrNull(index) ?: return
        try { File(target.file).delete() } catch (e: Exception) { }
        saveSoundImports(cat, list.filterIndexed { i, _ -> i != index })
    }

    // ---------------------------------------------------------------- preferenze

    fun getBool(key: String, def: Boolean): Boolean = prefs.getBoolean(key, def)
    fun setBool(key: String, value: Boolean) { prefs.edit().putBoolean(key, value).apply() }

    fun getInt(key: String, def: Int): Int = prefs.getInt(key, def)
    fun setInt(key: String, value: Int) { prefs.edit().putInt(key, value).apply() }

    fun getFloat(key: String, def: Float): Float = prefs.getFloat(key, def)
    fun setFloat(key: String, value: Float) { prefs.edit().putFloat(key, value).apply() }

    fun getString(key: String, def: String): String = prefs.getString(key, def) ?: def
    fun setString(key: String, value: String) { prefs.edit().putString(key, value).apply() }

    private companion object {
        const val KEY_FAV = "favorites"
        const val KEY_HIDDEN = "hidden"
        const val KEY_RECENT = "recents_v2"

        val ROM_EXT = mapOf(
            "nes" to "NES", "fds" to "NES", "sfc" to "SNES", "smc" to "SNES",
            "gb" to "GAME BOY", "gbc" to "GB COLOR", "gba" to "GBA",
            "n64" to "N64", "z64" to "N64", "v64" to "N64", "nds" to "NDS", "3ds" to "3DS", "cia" to "3DS",
            "md" to "MEGA DRIVE", "gen" to "MEGA DRIVE", "smd" to "MEGA DRIVE", "32x" to "32X",
            "sms" to "MASTER SYSTEM", "gg" to "GAME GEAR", "pce" to "PC ENGINE",
            "a26" to "ATARI 2600", "a78" to "ATARI 7800", "lnx" to "LYNX",
            "ngp" to "NEO GEO POCKET", "ngc" to "NEO GEO POCKET", "ws" to "WONDERSWAN", "wsc" to "WONDERSWAN",
        )
        val ARCHIVE_EXT = setOf("zip", "7z", "chd", "iso", "cue", "bin", "cso", "pbp", "rvz", "gcm", "wbfs")
    }
}

package com.example.decklauncher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

data class AppEntry(val packageName: String, val label: String)

class AppIcon(val image: ImageBitmap, val color: Color)

/** Tutto resta in locale: lista app dal PackageManager, preferiti/recenti in SharedPreferences private. */
class AppRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("deck", Context.MODE_PRIVATE)
    private val iconCache = ConcurrentHashMap<String, AppIcon>()

    fun loadApps(): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return infos
            .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun loadIcon(packageName: String): AppIcon? {
        iconCache[packageName]?.let { return it }
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val size = 256
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(bmp))
            val px = Bitmap.createScaledBitmap(bmp, 1, 1, true).getPixel(0, 0)
            val avg = Color(px).copy(alpha = 1f)
            // Scurisce verso il blu notte per mantenere lo stile uniforme
            val tint = androidx.compose.ui.graphics.lerp(avg, Color(0xFF0A1A66), 0.45f)
            AppIcon(bmp.asImageBitmap(), tint).also { iconCache[packageName] = it }
        } catch (e: Exception) {
            null
        }
    }

    fun loadFavorites(): Set<String> = prefs.getStringSet(KEY_FAV, emptySet())?.toSet() ?: emptySet()

    fun saveFavorites(value: Set<String>) {
        prefs.edit().putStringSet(KEY_FAV, value).apply()
    }

    fun loadRecents(): List<String> =
        (prefs.getString(KEY_RECENT, "") ?: "").split(",").filter { it.isNotBlank() }

    fun saveRecents(value: List<String>) {
        prefs.edit().putString(KEY_RECENT, value.joinToString(",")).apply()
    }

    private companion object {
        const val KEY_FAV = "favorites"
        const val KEY_RECENT = "recents"
    }
}

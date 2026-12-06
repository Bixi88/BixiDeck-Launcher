package com.example.decklauncher

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs

/** Pannello laterale aperto sopra la schermata corrente. */
enum class DeckPanel { NONE, PREFERENCES, SOUNDS, FOLDERS, GAMEPAD, INFO }

/** Icona disegnata dentro il riquadro della griglia Impostazioni. */
enum class TileKind {
    PREFERENCES, APPEARANCE, LED, THEME_HORIZON, THEME_SPADES, THEME_REVERIE, THEME_WHITE,
    SOUNDS, RETRO_LOADER, FOLDERS, ARTWORK, PLAY_PC, ANALYZE_STORE, TOUCH_TESTER, GAMEPAD_TESTER,
    BLUETOOTH, SCREEN, SYSTEM_SETTINGS, INFO, COMMUNITY,
}

data class SettingsTile(
    val label: String,
    val kind: TileKind,
    val color: Long,
    val pro: Boolean = false,
)

data class SettingsSection(val title: String, val tiles: List<SettingsTile>)

/** Tutta la navigazione passa da qui: chiave del gamepad -> azione. */
class LauncherState(
    private val repo: AppRepository,
    private val onLaunch: (String) -> Boolean,
    private val onSystem: (TileKind) -> Unit,
) {
    val tabNames = listOf("PREFERITI", "RACCOLTA", "ACCESSORI")

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var favorites by mutableStateOf(repo.loadFavorites())
        private set
    var recents by mutableStateOf(repo.loadRecents())
        private set
    var tab by mutableIntStateOf(1)
        private set
    var selected by mutableIntStateOf(0)
        private set
    /** Incrementato da onResume per ricaricare la lista app (installazioni/rimozioni). */
    var refreshTick by mutableIntStateOf(0)
        private set

    // ---------------------------------------------------------------- griglia impostazioni

    val sections: List<SettingsSection> = buildSections()

    var gridRow by mutableIntStateOf(0)
        private set
    var gridCol by mutableIntStateOf(0)
        private set

    // ---------------------------------------------------------------- pannelli

    var panel by mutableStateOf(DeckPanel.NONE)
        private set
    var prefFocus by mutableIntStateOf(0)
        private set
    var soundFocus by mutableIntStateOf(0)
        private set
    var folderFocus by mutableIntStateOf(0)
        private set

    var toast by mutableStateOf<String?>(null)
        internal set

    // ---------------------------------------------------------------- preferenze

    var language by mutableStateOf(repo.getString(KEY_LANG, "SISTEMA PREDEFINITO"))
        private set
    var fullscreen by mutableStateOf(repo.getBool(KEY_FULLSCREEN, true))
        private set
    var vibration by mutableStateOf(repo.getBool(KEY_VIBRATION, true))
        private set
    var dex by mutableStateOf(repo.getBool(KEY_DEX, false))
        private set
    var statusBarMode by mutableIntStateOf(repo.getInt(KEY_STATUSBAR, 2))
        private set
    var navButtons by mutableIntStateOf(repo.getInt(KEY_NAVBUTTONS, 4))
        private set
    var orientation by mutableIntStateOf(repo.getInt(KEY_ORIENTATION, 0))
        private set
    var foldersEnabled by mutableStateOf(repo.getBool(KEY_FOLDERS, false))
        private set
    var folderAll by mutableStateOf(repo.getBool(KEY_FOLDER_ALL, true))
        private set
    var folderFavorites by mutableStateOf(repo.getBool(KEY_FOLDER_FAV, false))
        private set
    var folderShortcuts by mutableStateOf(repo.getBool(KEY_FOLDER_SHORT, false))
        private set
    var randomMusic by mutableStateOf(repo.getBool(KEY_RANDOM_MUSIC, false))
        private set

    val soundNames = listOf(
        "SUONO DI AVVIO",
        "SUONO DI TRANSIZIONE DELLA FINESTRA",
        "SUONO DEL PANNELLO SCORREVOLE",
        "SUONO DI NAVIGAZIONE NELLA RACCOLTA DI GIOCHI",
        "SUONO DI AVVIO DEL GIOCO",
        "SUONO DI NAVIGAZIONE GENERALE",
        "SUONO DI SELEZIONE DELL'ELEMENTO",
        "MUSICA DI SOTTOFONDO",
    )

    val soundSamplePrefix = listOf("S", "WT", "SP", "GN", "LG", "GN", "IS", "")

    val soundVolumes = mutableStateListOf<Float>().also { list ->
        soundNames.indices.forEach { i -> list.add(repo.getFloat("vol_$i", 0.8f)) }
    }

    var playingSound by mutableIntStateOf(-1)
        private set

    /** Progresso 0..1 della barra di riproduzione del campione in prova. */
    var playingProgress by mutableFloatStateOf(0f)
        private set

    // ---------------------------------------------------------------- tester gamepad

    val pressed = mutableStateMapOf<Int, Boolean>()
    var stickL by mutableStateOf(Offset.Zero)
        private set
    var stickR by mutableStateOf(Offset.Zero)
        private set
    var gamepadConnected by mutableStateOf(false)
        private set

    // ---------------------------------------------------------------- lista app

    val visible: List<AppEntry>
        get() = visibleFor(tab)

    /** Lista per una scheda precisa (serve alla transizione tra schede, quando due schede sono visibili insieme). */
    fun visibleFor(t: Int): List<AppEntry> = when (t) {
        0 -> apps.filter { it.packageName in favorites }
        2 -> emptyList()
        else -> apps
    }

    val current: AppEntry? get() = visible.getOrNull(selected)

    val focusedTile: SettingsTile? get() = sections.getOrNull(gridRow)?.tiles?.getOrNull(gridCol)

    fun requestRefresh() { refreshTick++ }

    fun updateApps(list: List<AppEntry>) {
        apps = list
        clamp()
    }

    fun detectGamepad(context: Context) {
        val ids = InputDevice.getDeviceIds()
        var found = false
        for (id in ids) {
            val dev = InputDevice.getDevice(id) ?: continue
            if (dev.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK ||
                dev.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
            ) {
                found = true
                break
            }
        }
        gamepadConnected = found
        if (!found && panel == DeckPanel.GAMEPAD) {
            pressed.clear()
            stickL = Offset.Zero
            stickR = Offset.Zero
        }
    }

    // ---------------------------------------------------------------- raccolta

    fun move(delta: Int) {
        if (tab == TAB_SETTINGS) return
        val n = visible.size
        if (n == 0) return
        selected = (selected + delta).coerceIn(0, n - 1)
    }

    fun select(index: Int) {
        if (tab == TAB_SETTINGS) return
        selected = index.coerceIn(0, (visible.size - 1).coerceAtLeast(0))
    }

    fun changeTab(delta: Int) {
        tab = (tab + delta + tabNames.size) % tabNames.size
        selected = 0
        gridRow = 0
        gridCol = 0
    }

    fun goToTab(index: Int) {
        tab = index.coerceIn(0, tabNames.size - 1)
        selected = 0
        gridRow = 0
        gridCol = 0
    }

    fun launchAt(index: Int) {
        val app = visible.getOrNull(index) ?: return
        launch(app.packageName)
    }

    fun launchSelected() {
        if (tab == TAB_SETTINGS) return
        current?.let { launch(it.packageName) }
    }

    fun launchRandom() {
        if (tab == TAB_SETTINGS) return
        val list = visible
        if (list.isEmpty()) return
        val i = list.indices.random()
        selected = i
        launch(list[i].packageName)
    }

    fun toggleFavorite(packageName: String? = current?.packageName) {
        if (tab == TAB_SETTINGS) return
        val p = packageName ?: return
        favorites = if (p in favorites) favorites - p else favorites + p
        repo.saveFavorites(favorites)
        clamp()
    }

    private fun launch(packageName: String) {
        if (onLaunch(packageName)) {
            recents = (listOf(packageName) + recents.filter { it != packageName }).take(30)
            repo.saveRecents(recents)
        }
    }

    private fun clamp() {
        selected = selected.coerceIn(0, (visible.size - 1).coerceAtLeast(0))
    }

    // ---------------------------------------------------------------- griglia: movimento

    /** Fuoco della griglia impostato dal tocco. */
    fun setGridFocus(row: Int, col: Int) {
        sections.getOrNull(row)?.let { section ->
            gridRow = row
            gridCol = col.coerceIn(0, section.tiles.size - 1)
        }
    }

    private fun moveGrid(dx: Int, dy: Int) {
        if (dy != 0) {
            val next = (gridRow + dy).coerceIn(0, sections.size - 1)
            gridRow = next
            gridCol = gridCol.coerceIn(0, sections[next].tiles.size - 1)
        }
        if (dx != 0) {
            val row = sections[gridRow]
            gridCol = (gridCol + dx).coerceIn(0, row.tiles.size - 1)
        }
    }

    fun openFocusedTile() {
        val tile = focusedTile ?: return
        when (tile.kind) {
            TileKind.PREFERENCES -> openPanel(DeckPanel.PREFERENCES)
            TileKind.SOUNDS -> openPanel(DeckPanel.SOUNDS)
            TileKind.FOLDERS -> openPanel(DeckPanel.FOLDERS)
            TileKind.GAMEPAD_TESTER -> openPanel(DeckPanel.GAMEPAD)
            TileKind.INFO -> openPanel(DeckPanel.INFO)
            TileKind.BLUETOOTH, TileKind.SCREEN, TileKind.SYSTEM_SETTINGS -> onSystem(tile.kind)
            else -> toast = "IN ARRIVO"
        }
    }

    fun openPanel(p: DeckPanel) {
        panel = p
        prefFocus = 0
        soundFocus = 0
        folderFocus = 0
        when (p) {
            DeckPanel.PREFERENCES -> if (dex) prefFocus = 3
            else -> Unit
        }
    }

    fun closePanel() {
        panel = DeckPanel.NONE
        pressed.clear()
    }

    /** Tasto Back: chiude il pannello o torna alla Raccolta. */
    fun handleBack(): Boolean {
        if (panel != DeckPanel.NONE) {
            closePanel()
            return true
        }
        if (tab == TAB_SETTINGS) {
            goToTab(1)
            return true
        }
        return false
    }

    fun clearToast() { toast = null }

    // ---------------------------------------------------------------- preferenze: azioni

    fun movePref(delta: Int) {
        prefFocus = (prefFocus + delta).coerceIn(0, PREF_ROWS - 1)
    }

    fun activatePref() {
        when (prefFocus) {
            0 -> {
                val langs = listOf("SISTEMA PREDEFINITO", "ITALIANO", "ENGLISH")
                val i = (langs.indexOf(language).coerceAtLeast(0) + 1) % langs.size
                language = langs[i]
                repo.setString(KEY_LANG, language)
            }
            1 -> applyFullscreen(!fullscreen)
            2 -> applyVibration(!vibration)
            3 -> applyDex(!dex)
            4 -> onSystem(TileKind.SYSTEM_SETTINGS)
            in 5..7 -> setStatusBar(prefFocus - 5)
            in 8..12 -> applyNavButtons(prefFocus - 8)
            in 13..15 -> applyOrientation(prefFocus - 13)
            16 -> resetPrefs()
        }
    }

    /** Sinistra/destra: cambia la scelta del gruppo su cui è il fuoco. */
    fun adjustPref(delta: Int) {
        when (prefFocus) {
            in 5..7 -> setStatusBar((statusBarMode + delta).coerceIn(0, 2))
            in 8..12 -> applyNavButtons((navButtons + delta).coerceIn(0, 4))
            in 13..15 -> applyOrientation((orientation + delta).coerceIn(0, 2))
        }
    }

    fun applyFullscreen(v: Boolean) { fullscreen = v; repo.setBool(KEY_FULLSCREEN, v) }
    fun applyVibration(v: Boolean) { vibration = v; repo.setBool(KEY_VIBRATION, v) }
    fun applyDex(v: Boolean) { dex = v; repo.setBool(KEY_DEX, v) }
    fun setStatusBar(v: Int) { statusBarMode = v; repo.setInt(KEY_STATUSBAR, v) }
    fun applyNavButtons(v: Int) { navButtons = v; repo.setInt(KEY_NAVBUTTONS, v) }
    fun applyOrientation(v: Int) { orientation = v; repo.setInt(KEY_ORIENTATION, v) }

    fun resetPrefs() {
        applyFullscreen(true)
        applyVibration(true)
        applyDex(false)
        setStatusBar(2)
        applyNavButtons(4)
        applyOrientation(0)
        randomMusic = false
        repo.setBool(KEY_RANDOM_MUSIC, false)
        repoToggleFolders(false, true, false, false)
        toast = "PREDEFINITI RIPRISTINATI"
    }

    // ---------------------------------------------------------------- cartelle

    fun moveFolder(delta: Int) {
        folderFocus = (folderFocus + delta).coerceIn(0, FOLDER_ROWS - 1)
    }

    fun activateFolder() {
        when (folderFocus) {
            0 -> applyFoldersEnabled(!foldersEnabled)
            1 -> repoToggleFolders(foldersEnabled, !folderAll, folderFavorites, folderShortcuts)
            2 -> repoToggleFolders(foldersEnabled, folderAll, !folderFavorites, folderShortcuts)
            3 -> repoToggleFolders(foldersEnabled, folderAll, folderFavorites, !folderShortcuts)
        }
    }

    fun applyFoldersEnabled(v: Boolean) {
        foldersEnabled = v
        repo.setBool(KEY_FOLDERS, v)
    }

    private fun repoToggleFolders(enabled: Boolean, all: Boolean, fav: Boolean, shortcuts: Boolean) {
        foldersEnabled = enabled
        folderAll = all
        folderFavorites = fav
        folderShortcuts = shortcuts
        repo.setBool(KEY_FOLDERS, enabled)
        repo.setBool(KEY_FOLDER_ALL, all)
        repo.setBool(KEY_FOLDER_FAV, fav)
        repo.setBool(KEY_FOLDER_SHORT, shortcuts)
    }

    // ---------------------------------------------------------------- effetti sonori

    fun moveSound(delta: Int) {
        soundFocus = (soundFocus + delta).coerceIn(0, SOUND_ROWS - 1)
    }

    fun adjustSoundVolume(delta: Int) {
        if (soundFocus >= soundVolumes.size) return
        val v = (soundVolumes[soundFocus] + delta * 0.05f).coerceIn(0f, 1f)
        soundVolumes[soundFocus] = v
        repo.setFloat("vol_$soundFocus", v)
    }

    fun activateSound() {
        if (soundFocus >= soundVolumes.size) {
            randomMusic = !randomMusic
            repo.setBool(KEY_RANDOM_MUSIC, randomMusic)
            return
        }
        playingSound = soundFocus
        playingProgress = 0f
    }

    fun advancePlaying(p: Float) {
        playingProgress = p
        if (p >= 1f) {
            playingSound = -1
            playingProgress = 0f
        }
    }

    // ---------------------------------------------------------------- input

    /** @return true se la chiave è stata consumata. */
    fun onKeyDown(keyCode: Int, first: Boolean): Boolean {
        pressed[keyCode] = true
        if (!first) return panel != DeckPanel.NONE || tab == TAB_SETTINGS

        when (panel) {
            DeckPanel.PREFERENCES -> {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> movePref(-1)
                    KeyEvent.KEYCODE_DPAD_DOWN -> movePref(1)
                    KeyEvent.KEYCODE_DPAD_LEFT -> adjustPref(-1)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> adjustPref(1)
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> activatePref()
                    KeyEvent.KEYCODE_BUTTON_B -> closePanel()
                    else -> return false
                }
                return true
            }
            DeckPanel.SOUNDS -> {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> moveSound(-1)
                    KeyEvent.KEYCODE_DPAD_DOWN -> moveSound(1)
                    KeyEvent.KEYCODE_DPAD_LEFT -> adjustSoundVolume(-1)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> adjustSoundVolume(1)
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> activateSound()
                    KeyEvent.KEYCODE_BUTTON_B -> closePanel()
                    else -> return false
                }
                return true
            }
            DeckPanel.FOLDERS -> {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> moveFolder(-1)
                    KeyEvent.KEYCODE_DPAD_DOWN -> moveFolder(1)
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> activateFolder()
                    KeyEvent.KEYCODE_BUTTON_Y -> toast = "IN ARRIVO"
                    KeyEvent.KEYCODE_BUTTON_B -> closePanel()
                    else -> return false
                }
                return true
            }
            DeckPanel.GAMEPAD, DeckPanel.INFO -> {
                when (keyCode) {
                    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_A -> closePanel()
                    else -> return false
                }
                return true
            }
            DeckPanel.NONE -> Unit
        }

        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_PAGE_UP -> changeTab(-1)
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_PAGE_DOWN -> changeTab(1)
            KeyEvent.KEYCODE_BUTTON_B -> if (tab == TAB_SETTINGS) goToTab(1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                if (tab == TAB_SETTINGS) openFocusedTile() else launchSelected()
            KeyEvent.KEYCODE_DPAD_LEFT -> if (tab == TAB_SETTINGS) moveGrid(-1, 0) else move(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (tab == TAB_SETTINGS) moveGrid(1, 0) else move(1)
            KeyEvent.KEYCODE_DPAD_UP -> if (tab == TAB_SETTINGS) moveGrid(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> if (tab == TAB_SETTINGS) moveGrid(0, 1)
            KeyEvent.KEYCODE_BUTTON_X -> if (tab != TAB_SETTINGS) toggleFavorite()
            KeyEvent.KEYCODE_BUTTON_Y -> if (tab != TAB_SETTINGS) launchRandom()
            else -> return false
        }
        return true
    }

    fun onKeyUp(keyCode: Int) {
        pressed.remove(keyCode)
    }

    fun updateSticks(lx: Float, ly: Float, rx: Float, ry: Float) {
        stickL = Offset(lx.coerceIn(-1f, 1f), ly.coerceIn(-1f, 1f))
        stickR = Offset(rx.coerceIn(-1f, 1f), ry.coerceIn(-1f, 1f))
    }

    /** Ripete il movimento della levetta sinistra come la croce direzionale. */
    fun stickStep(dx: Float, dy: Float) {
        if (abs(dx) < 0.6f && abs(dy) < 0.6f) return
        if (panel == DeckPanel.NONE && tab == TAB_SETTINGS) {
            if (abs(dx) > abs(dy)) moveGrid(if (dx < 0) -1 else 1, 0) else moveGrid(0, if (dy < 0) -1 else 1)
        } else if (panel == DeckPanel.NONE) {
            if (abs(dx) > 0.6f) move(if (dx < 0) -1 else 1)
        }
    }

    private fun buildSections(): List<SettingsSection> = listOf(
        SettingsSection(
            "Personalizzazione",
            listOf(
                SettingsTile("Preferenze", TileKind.PREFERENCES, 0xFF2BE07A),
                SettingsTile("Aspetto", TileKind.APPEARANCE, 0xFFFF5A3C, pro = true),
                SettingsTile("LED bordo schermo", TileKind.LED, 0xFF090A10, pro = true),
                SettingsTile("Tema - Horizon", TileKind.THEME_HORIZON, 0xFFFF7A48, pro = true),
                SettingsTile("Tema - Spades", TileKind.THEME_SPADES, 0xFF7B3BFF, pro = true),
                SettingsTile("Tema - Reverie", TileKind.THEME_REVERIE, 0xFF1F7BFF, pro = true),
                SettingsTile("Tema - White", TileKind.THEME_WHITE, 0xFFF1F1F6, pro = true),
            ),
        ),
        SettingsSection(
            "Utilità",
            listOf(
                SettingsTile("Effetti Sonori", TileKind.SOUNDS, 0xFF2AC7F0),
                SettingsTile("Caricatore giochi retrò", TileKind.RETRO_LOADER, 0xFFFF4A2E, pro = true),
                SettingsTile("Cartelle", TileKind.FOLDERS, 0xFF54B562, pro = true),
                SettingsTile("Scaricatore artwork giochi", TileKind.ARTWORK, 0xFFE2E533, pro = true),
                SettingsTile("Gioca su PC (di GameDeck)", TileKind.PLAY_PC, 0xFF0A0B12, pro = true),
                SettingsTile("Analizza store di sistema", TileKind.ANALYZE_STORE, 0xFF86E02A),
                SettingsTile("Tester touchscreen", TileKind.TOUCH_TESTER, 0xFF2EDCE0, pro = true),
                SettingsTile("Tester gamepad", TileKind.GAMEPAD_TESTER, 0xFF7A3BFF),
                SettingsTile("Bluetooth", TileKind.BLUETOOTH, 0xFF1533E0),
                SettingsTile("Schermo", TileKind.SCREEN, 0xFF5E1578),
                SettingsTile("Impostazioni di sistema", TileKind.SYSTEM_SETTINGS, 0xFF1E2129),
                SettingsTile("Informazioni", TileKind.INFO, 0xFFFF8A1F),
            ),
        ),
        SettingsSection(
            "Community",
            listOf(
                SettingsTile("Community", TileKind.COMMUNITY, 0xFF2A3050, pro = true),
            ),
        ),
    )

    companion object {
        const val TAB_SETTINGS = 2
        const val PREF_ROWS = 17
        const val FOLDER_ROWS = 4
        const val SOUND_ROWS = 9

        const val KEY_LANG = "p_lang"
        const val KEY_FULLSCREEN = "p_fullscreen"
        const val KEY_VIBRATION = "p_vibration"
        const val KEY_DEX = "p_dex"
        const val KEY_STATUSBAR = "p_statusbar"
        const val KEY_NAVBUTTONS = "p_navbuttons"
        const val KEY_ORIENTATION = "p_orientation"
        const val KEY_FOLDERS = "p_folders"
        const val KEY_FOLDER_ALL = "p_folder_all"
        const val KEY_FOLDER_FAV = "p_folder_fav"
        const val KEY_FOLDER_SHORT = "p_folder_short"
        const val KEY_RANDOM_MUSIC = "p_random_music"
    }
}

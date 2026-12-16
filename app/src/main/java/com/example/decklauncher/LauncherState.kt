package com.example.decklauncher

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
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
enum class DeckPanel {
    NONE, PREFERENCES, SOUNDS, FOLDERS, GAMEPAD, INFO,
    OPTIONS, APPEARANCE, TOUCH, ANALYZE, PLAYPC, RETRO, ARTWORK, COVERPICK, HIDDEN,
}

/** Una copertina trovata online, già scaricata, nel selettore manuale. */
class PickItem(val url: String, val bitmap: Bitmap)

/** Icona disegnata dentro il riquadro della griglia Impostazioni. */
enum class TileKind {
    PREFERENCES, APPEARANCE,
    THEME_HORIZON, THEME_SPADES, THEME_REVERIE, THEME_WHITE,
    THEME_ORION, THEME_TARGET, THEME_AURORA, THEME_MALEVOLOUS, THEME_PORTAL,
    SOUNDS, RETRO_LOADER, FOLDERS, HIDDEN_GAMES, ARTWORK, PLAY_PC, ANALYZE_STORE, TOUCH_TESTER, GAMEPAD_TESTER,
    BLUETOOTH, SCREEN, SYSTEM_SETTINGS, INFO,
}

data class SettingsTile(
    val label: String,
    val kind: TileKind,
    val color: Long,
)

data class SettingsSection(val title: String, val tiles: List<SettingsTile>)

data class FolderDef(val key: String, val label: String)

/** Ponte verso l'Activity: tutto ciò che richiede Android (intent, selettori file, vibrazione...). */
interface DeckHost {
    fun launchPackage(pkg: String): Boolean
    fun launchRom(uri: String): Boolean
    fun launchShortcut(pkg: String, id: String): Boolean
    fun openSystem(kind: TileKind)
    fun requestDefaultLauncher()
    fun applyPrefs()
    fun uninstall(pkg: String)
    fun openStore(pkg: String)
    fun openAppDetails(pkg: String)
    fun pickAudio(onPick: (Uri) -> Unit)
    fun pickImage(onPick: (Uri) -> Unit)
    fun pickFolder(onPick: (Uri) -> Unit)
    fun vibrate()
    fun runBg(work: () -> Unit)
    fun post(block: () -> Unit)
    fun cacheDirPath(): String
    fun installApk(path: String)
}

enum class RowIcon { NONE, PLAY, PLUS, PRESENT, SORT, STAR, HIDE, TRASH, STORE, INFO, PREFS, FOLDER, IMAGE, RESET, EDIT, SEARCH }

/** Righe dei pannelli a elenco (Opzioni gioco, Aspetto, LED, Analisi, ...). */
sealed class PRow {
    open val focusable: Boolean get() = true

    class Header(val text: String) : PRow() { override val focusable: Boolean get() = false }
    class Note(val text: String) : PRow() { override val focusable: Boolean get() = false }
    class Info(val label: String, val value: String) : PRow() { override val focusable: Boolean get() = false }
    class Cover(val entry: AppEntry) : PRow() { override val focusable: Boolean get() = false }
    /**
     * Mini mockup della schermata iniziale: sta a destra delle [span] righe che lo seguono
     * (size: 0 piccole, 1 normali, 2 grandi).
     */
    class CardPreview(val size: Int, val span: Int = 3) : PRow() { override val focusable: Boolean get() = false }
    class Check(val label: String, val checked: Boolean, val onToggle: () -> Unit) : PRow()
    class Choice(val label: String, val selected: Boolean, val dot: androidx.compose.ui.graphics.Color? = null, val onPick: () -> Unit) : PRow()
    class Action(
        val label: String,
        val icon: RowIcon,
        val trailing: String = "",
        /** 0 nessuna, 1 freccia giù, 2 freccia su */
        val chevron: Int = 0,
        val onRun: () -> Unit,
    ) : PRow()
    class Slider(val label: String, val value: Float, val onChange: (Float) -> Unit) : PRow()
    class Edit(val label: String, val value: String, val onChange: (String) -> Unit) : PRow()
}

/** Tutta la navigazione passa da qui: chiave del gamepad -> azione. */
class LauncherState(
    val repo: AppRepository,
    val sound: SoundEngine,
    private val host: DeckHost,
) {
    val tabNames = listOf("PREFERITI", "RACCOLTA", "ACCESSORI")

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var roms by mutableStateOf(repo.loadRoms())
        private set
    var shortcuts by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var favorites by mutableStateOf(repo.loadFavorites())
        private set
    var recents by mutableStateOf(repo.loadRecents())
        private set
    var hidden by mutableStateOf(repo.loadHidden())
        private set
    var showHidden by mutableStateOf(false)
        private set
    var sortMode by mutableIntStateOf(repo.getInt(KEY_SORT, 0))
        private set
    var tab by mutableIntStateOf(1)
        private set
    var selected by mutableIntStateOf(0)
        private set
    /** Incrementato da onResume per ricaricare la lista app (installazioni/rimozioni). */
    var refreshTick by mutableIntStateOf(0)
        private set
    /** Incrementato quando cambia una copertina personalizzata. */
    var coverTick by mutableIntStateOf(0)
        private set

    // ---------------------------------------------------------------- griglia impostazioni

    val sections: List<SettingsSection> = buildSections()

    var gridRow by mutableIntStateOf(0)
        private set
    var gridCol by mutableIntStateOf(0)
        private set

    /** Ultima colonna lasciata in ogni riga: salendo/scendendo si torna su quella tile. */
    private val rowMemory = IntArray(sections.size)

    // ---------------------------------------------------------------- pannelli

    var panel by mutableStateOf(DeckPanel.NONE)
        private set
    var prefFocus by mutableIntStateOf(0)
        private set
    var soundFocus by mutableIntStateOf(0)
        private set
    var folderFocus by mutableIntStateOf(0)
        private set
    var listFocus by mutableIntStateOf(0)
        private set

    var toast by mutableStateOf<String?>(null)
        internal set

    fun showToast(text: String) { toast = text }

    // ---------------------------------------------------------------- animazione di accensione

    var splashEnabled by mutableStateOf(repo.getBool(KEY_SPLASH, true))
        private set
    var splashActive by mutableStateOf(false)
        private set
    /** Secondi trascorsi dall'inizio dell'animazione (pilotato da PowerOnSplash). */
    var splashClock by mutableFloatStateOf(0f)
        internal set
    /** true quando lista e copertine delle prime carte sono pronte: solo allora le carte possono entrare. */
    /** Incrementato a ogni avvio dell'animazione: fa ripartire lo scorrimento finale del carosello. */
    var splashRun by mutableIntStateOf(0)
        private set
    var splashReady by mutableStateOf(false)
        internal set
    /** true dopo il primo caricamento completo di app e ROM. */
    var loadedOnce by mutableStateOf(false)
        internal set
    /** Posizione (in coordinate root) della firma BIXIDECK in basso: lì atterra il logo. */
    var signaturePos by mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)

    /** Opacità di barra di stato, tab, titolo e comandi: compaiono dopo l'arrivo del logo. */
    val splashChrome: Float
        get() = if (!splashActive) 1f else io(ph(splashClock, 3.15f, 4.15f))

    /** 1 = carta fuori schermo a destra, 0 = al suo posto (entrano una dopo l'altra). */
    fun cardEnter(index: Int): Float {
        if (!splashActive) return 0f
        // entrano una dopo l'altra a partire da 2 carte prima di quella selezionata (da lì il carosello scorre fino ad essa)
        val first = (selected - 2).coerceAtLeast(0)
        val d = 3.1f + (index - first).coerceIn(0, 9) * .07f
        return 1f - outc(ph(splashClock, d, d + .75f))
    }

    fun startSplash() {
        if (!splashEnabled || splashActive) return
        splashRun++
        splashClock = 0f
        splashReady = false
        splashActive = true
    }

    fun endSplash() {
        splashActive = false
    }

    fun skipSplash() = endSplash()

    fun applySplash(v: Boolean) {
        splashEnabled = v
        repo.setBool(KEY_SPLASH, v)
        if (!v) endSplash()
    }

    // ---------------------------------------------------------------- preferenze

    var fullscreen by mutableStateOf(repo.getBool(KEY_FULLSCREEN, true))
        private set
    var vibration by mutableStateOf(repo.getBool(KEY_VIBRATION, true))
        private set
    var dex by mutableStateOf(repo.getBool(KEY_DEX, false))
        private set
    var statusBarMode by mutableIntStateOf(repo.getInt(KEY_STATUSBAR, 2))
        private set
    // 0 = Xbox, 1 = PlayStation (i vecchi valori salvati vengono ricondotti a queste due scelte)
    var navButtons by mutableIntStateOf(if (repo.getInt(KEY_NAVBUTTONS, 0) == 1) 1 else 0)
        private set
    var foldersEnabled by mutableStateOf(repo.getBool(KEY_FOLDERS, false))
        private set
    var folderAll by mutableStateOf(repo.getBool(KEY_FOLDER_ALL, true))
        private set
    var folderFavorites by mutableStateOf(repo.getBool(KEY_FOLDER_FAV, false))
        private set
    var folderGames by mutableStateOf(repo.getBool(KEY_FOLDER_GAMES, false))
        private set
    var folderShortcuts by mutableStateOf(repo.getBool(KEY_FOLDER_SHORT, false))
        private set
    var folderIndex by mutableIntStateOf(0)
        private set
    var randomMusic by mutableStateOf(repo.getBool(KEY_RANDOM_MUSIC, false))
        private set

    // ---------------------------------------------------------------- aspetto, tema

    var themeId by mutableIntStateOf(repo.getInt(KEY_THEME, 0))
        private set
    @set:JvmName("assignCardSize")
    var cardSize by mutableIntStateOf(repo.getInt(KEY_CARD_SIZE, 1))
        private set
    @set:JvmName("assignReflections")
    var reflections by mutableStateOf(repo.getBool(KEY_REFLECTIONS, true))
        private set
    @set:JvmName("assignShowTitle")
    var showTitle by mutableStateOf(repo.getBool(KEY_SHOW_TITLE, true))
        private set
    @set:JvmName("assignClock24")
    var clock24 by mutableStateOf(repo.getBool(KEY_CLOCK24, true))
        private set
    @set:JvmName("assignBatteryPct")
    var batteryPct by mutableStateOf(repo.getBool(KEY_BATT_PCT, false))
        private set

    // ---------------------------------------------------------------- effetti sonori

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

    val soundVolumes = mutableStateListOf<Float>().also { list ->
        soundNames.indices.forEach { i -> list.add(sound.volume(i)) }
    }
    val soundSel = mutableStateListOf<Int>().also { list ->
        soundNames.indices.forEach { i -> list.add(sound.selection(i)) }
    }
    /** Incrementato quando cambia l'elenco dei campioni (importazione/eliminazione). */
    var soundTick by mutableIntStateOf(0)
        private set

    var playingSound by mutableIntStateOf(-1)
        private set
    var playingStamp by mutableIntStateOf(0)
        private set
    var playingDuration by mutableIntStateOf(1000)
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
    var triggerL by mutableFloatStateOf(0f)
        private set
    var triggerR by mutableFloatStateOf(0f)
        private set
    var gamepadConnected by mutableStateOf(false)
        private set
    var gamepadName by mutableStateOf("")
        private set
    var polar by mutableStateOf(false)
        private set
    private var lastBPress = 0L

    // ---------------------------------------------------------------- opzioni gioco

    var optionsTarget by mutableStateOf<AppEntry?>(null)
        private set
    var presentationOpen by mutableStateOf(false)
        private set
    var sortOpen by mutableStateOf(false)
        private set
    var titleDraft by mutableStateOf("")
        private set
    var editing by mutableStateOf(false)
        private set
    var editTick by mutableIntStateOf(0)
        private set

    // ---------------------------------------------------------------- analisi, retro, PC

    var analysis by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set
    var romTreeName by mutableStateOf(repo.getString("rom_tree_name", ""))
        private set

    private val streamingApps = listOf(
        "MOONLIGHT" to "com.limelight",
        "MOONLIGHT (NOIR)" to "com.limelight.noir",
        "STEAM LINK" to "com.valvesoftware.steamlink",
        "PARSEC" to "com.parsecgaming.parsec",
        "GEFORCE NOW" to "com.nvidia.geforcenow",
        "XBOX CLOUD GAMING" to "com.gamepass",
        "SUNSHINE / APOLLO" to "com.limelight.root",
    )

    // ---------------------------------------------------------------- lista app

    val allEntries: List<AppEntry>
        get() = apps + roms + shortcuts

    val visible: List<AppEntry>
        get() = visibleFor(tab)

    /** Lista per una scheda precisa (serve alla transizione tra schede, quando due schede sono visibili insieme). */
    fun visibleFor(t: Int): List<AppEntry> {
        if (t == TAB_SETTINGS) return emptyList()
        var list = allEntries
        if (!showHidden) list = list.filter { it.id !in hidden }
        list = if (t == 0) list.filter { it.id in favorites } else applyFolder(list)
        return sorted(list)
    }

    private fun sorted(list: List<AppEntry>): List<AppEntry> = when (sortMode) {
        1 -> {
            val rank = HashMap<String, Int>()
            recents.forEachIndexed { i, id -> rank[id] = i }
            list.sortedWith(compareBy<AppEntry> { rank[it.id] ?: Int.MAX_VALUE }.thenBy { it.label.lowercase() })
        }
        2 -> list.sortedWith(compareByDescending<AppEntry> { it.installTime }.thenBy { it.label.lowercase() })
        else -> list.sortedBy { it.label.lowercase() }
    }

    private fun applyFolder(list: List<AppEntry>): List<AppEntry> {
        val key = currentFolder.key
        return when {
            key == "fav" -> list.filter { it.id in favorites }
            key == "games" -> list.filter { it.isGame }
            key == "shortcuts" -> list.filter { it.kind == EntryKind.SHORTCUT }
            key.startsWith("p:") -> list.filter { it.kind == EntryKind.ROM && it.platform == key.removePrefix("p:") }
            else -> list
        }
    }

    val folders: List<FolderDef>
        get() {
            if (!foldersEnabled) return listOf(FolderDef("all", "TUTTI"))
            val l = ArrayList<FolderDef>()
            if (folderAll) l.add(FolderDef("all", "TUTTI"))
            if (folderFavorites) l.add(FolderDef("fav", "PREFERITE"))
            if (folderGames) l.add(FolderDef("games", "GIOCHI"))
            if (folderShortcuts) l.add(FolderDef("shortcuts", "SCORCIATOIE"))
            roms.map { it.platform }.distinct().sorted().forEach { l.add(FolderDef("p:$it", it)) }
            if (l.isEmpty()) l.add(FolderDef("all", "TUTTI"))
            return l
        }

    val currentFolder: FolderDef
        get() = folders.let { it.getOrElse(folderIndex) { _ -> it[0] } }

    val current: AppEntry? get() = visible.getOrNull(selected)

    val focusedTile: SettingsTile? get() = sections.getOrNull(gridRow)?.tiles?.getOrNull(gridCol)

    fun requestRefresh() { refreshTick++ }

    fun updateAll(a: List<AppEntry>, r: List<AppEntry>, s: List<AppEntry>) {
        apps = a
        roms = r
        shortcuts = s
        clamp()
        loadedOnce = true
    }

    fun detectGamepad(context: Context) {
        val ids = InputDevice.getDeviceIds()
        var found = false
        var name = ""
        for (id in ids) {
            val dev = InputDevice.getDevice(id) ?: continue
            if (dev.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK ||
                dev.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD
            ) {
                found = true
                name = dev.name ?: ""
                break
            }
        }
        gamepadConnected = found
        gamepadName = name
        if (!found && panel == DeckPanel.GAMEPAD) {
            pressed.clear()
            stickL = Offset.Zero
            stickR = Offset.Zero
        }
    }

    private fun sfx(cat: Int) { sound.play(cat) }

    private fun tick() { if (vibration) host.vibrate() }

    // ---------------------------------------------------------------- raccolta

    fun move(delta: Int) {
        if (tab == TAB_SETTINGS) return
        val n = visible.size
        if (n == 0) return
        val next = (selected + delta).coerceIn(0, n - 1)
        if (next != selected) {
            selected = next
            sfx(3)
            tick()
        }
    }

    fun select(index: Int) {
        if (tab == TAB_SETTINGS) return
        val next = index.coerceIn(0, (visible.size - 1).coerceAtLeast(0))
        if (next != selected) {
            selected = next
            sfx(3)
            tick()
        }
    }

    fun changeTab(delta: Int) {
        tab = (tab + delta + tabNames.size) % tabNames.size
        selected = 0
        gridRow = 0
        gridCol = 0
        rowMemory.fill(0)
        sfx(1)
        tick()
    }

    fun goToTab(index: Int) {
        val next = index.coerceIn(0, tabNames.size - 1)
        if (next != tab) sfx(1)
        tab = next
        selected = 0
        gridRow = 0
        gridCol = 0
        rowMemory.fill(0)
    }

    /** Tasto Home: chiude i pannelli e torna all'inizio della Raccolta. */
    fun goHome() {
        panel = DeckPanel.NONE
        editing = false
        goToTab(1)
        folderIndex = 0
    }

    fun setFolder(index: Int) {
        val n = folders.size
        if (n <= 1) return
        val next = ((index % n) + n) % n
        if (next != folderIndex) {
            folderIndex = next
            selected = 0
            sfx(3)
            tick()
        }
    }

    fun changeFolder(delta: Int) {
        if (tab != 1 || !foldersEnabled) return
        setFolder(folderIndex + delta)
    }

    fun launchAt(index: Int) {
        val e = visible.getOrNull(index) ?: return
        launch(e)
    }

    fun launchSelected() {
        if (tab == TAB_SETTINGS) return
        current?.let { launch(it) }
    }

    /** Y / triangolo: aggiunge o toglie dai preferiti l'app selezionata. */
    fun toggleFavoriteCurrent() {
        if (tab == TAB_SETTINGS) return
        val e = current ?: return
        val wasFav = e.id in favorites
        toggleFavoriteId(e.id)
        sfx(6)
        toast = if (wasFav) "RIMOSSO DAI PREFERITI" else "AGGIUNTO AI PREFERITI"
    }

    fun toggleFavoriteId(id: String) {
        favorites = if (id in favorites) favorites - id else favorites + id
        repo.saveFavorites(favorites)
        clamp()
    }

    private fun launch(e: AppEntry) {
        val ok = when (e.kind) {
            EntryKind.APP -> host.launchPackage(e.packageName)
            EntryKind.ROM -> host.launchRom(e.extra)
            EntryKind.SHORTCUT -> host.launchShortcut(e.packageName, e.extra)
        }
        if (ok) {
            sfx(4)
            recents = (listOf(e.id) + recents.filter { it != e.id }).take(60)
            repo.saveRecents(recents)
        } else {
            toast = "IMPOSSIBILE AVVIARE"
        }
    }

    private fun clamp() {
        selected = selected.coerceIn(0, (visible.size - 1).coerceAtLeast(0))
        folderIndex = folderIndex.coerceIn(0, folders.size - 1)
    }

    // ---------------------------------------------------------------- griglia: movimento

    /** Fuoco della griglia impostato dal tocco. */
    fun setGridFocus(row: Int, col: Int) {
        sections.getOrNull(row)?.let { section ->
            gridRow = row
            gridCol = col.coerceIn(0, section.tiles.size - 1)
            rowMemory[row] = gridCol
        }
    }

    private fun moveGrid(dx: Int, dy: Int) {
        val oldR = gridRow
        val oldC = gridCol
        if (dy != 0) {
            val next = (gridRow + dy).coerceIn(0, sections.size - 1)
            if (next != gridRow) {
                rowMemory[gridRow] = gridCol // ricorda dove stavo nella riga che lascio
                gridRow = next
                gridCol = rowMemory[next].coerceIn(0, sections[next].tiles.size - 1)
            }
        }
        if (dx != 0) {
            val row = sections[gridRow]
            gridCol = (gridCol + dx).coerceIn(0, row.tiles.size - 1)
            rowMemory[gridRow] = gridCol
        }
        if (oldR != gridRow || oldC != gridCol) {
            sfx(5)
            tick()
        }
    }

    /** Passo di riga dato dal trascinamento col dito (+1 = riga sotto, -1 = riga sopra). */
    fun stepGridRow(dy: Int) = moveGrid(0, dy)

    fun openFocusedTile() {
        val tile = focusedTile ?: return
        sfx(6)
        themeIdForTile(tile.kind)?.let {
            applyTheme(it)
            return
        }
        when (tile.kind) {
            TileKind.PREFERENCES -> openPanel(DeckPanel.PREFERENCES)
            TileKind.APPEARANCE -> openPanel(DeckPanel.APPEARANCE)
            TileKind.SOUNDS -> openPanel(DeckPanel.SOUNDS)
            TileKind.FOLDERS -> openPanel(DeckPanel.FOLDERS)
            TileKind.HIDDEN_GAMES -> openPanel(DeckPanel.HIDDEN)
            TileKind.RETRO_LOADER -> openPanel(DeckPanel.RETRO)
            TileKind.ARTWORK -> openPanel(DeckPanel.ARTWORK)
            TileKind.PLAY_PC -> openPanel(DeckPanel.PLAYPC)
            TileKind.ANALYZE_STORE -> openPanel(DeckPanel.ANALYZE)
            TileKind.TOUCH_TESTER -> openPanel(DeckPanel.TOUCH)
            TileKind.GAMEPAD_TESTER -> openPanel(DeckPanel.GAMEPAD)
            TileKind.INFO -> openPanel(DeckPanel.INFO)
            TileKind.BLUETOOTH, TileKind.SCREEN, TileKind.SYSTEM_SETTINGS -> host.openSystem(tile.kind)
            else -> Unit
        }
    }

    fun openPanel(p: DeckPanel) {
        panel = p
        prefFocus = 0
        soundFocus = 0
        folderFocus = 0
        listFocus = 0
        editing = false
        if (p == DeckPanel.PREFERENCES && dex) prefFocus = 3
        if (p == DeckPanel.ANALYZE) refreshAnalysis()
        sfx(2)
    }

    fun closePanel() {
        if (panel == DeckPanel.COVERPICK) {
            leavePicker()
            return
        }
        if (panel != DeckPanel.NONE) sfx(2)
        panel = DeckPanel.NONE
        editing = false
        pressed.clear()
        sound.stopPreview()
    }

    /** Tasto Back: chiude il pannello o torna alla Raccolta. */
    fun handleBack(): Boolean {
        if (editing) {
            editing = false
            return true
        }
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

    // ---------------------------------------------------------------- tema e aspetto

    fun applyTheme(id: Int) {
        themeId = id.coerceIn(0, DeckThemes.lastIndex)
        repo.setInt(KEY_THEME, themeId)
        toast = "TEMA: ${DeckThemes[themeId].name}"
    }

    fun setCardSize(v: Int) { cardSize = v; repo.setInt(KEY_CARD_SIZE, v) }
    fun setReflections(v: Boolean) { reflections = v; repo.setBool(KEY_REFLECTIONS, v) }
    fun setShowTitle(v: Boolean) { showTitle = v; repo.setBool(KEY_SHOW_TITLE, v) }
    fun setClock24(v: Boolean) { clock24 = v; repo.setBool(KEY_CLOCK24, v) }
    fun setBatteryPct(v: Boolean) { batteryPct = v; repo.setBool(KEY_BATT_PCT, v) }

    // ---------------------------------------------------------------- aggiornamenti

    var updStatus by mutableIntStateOf(UPD_IDLE)
        private set
    var updInfo by mutableStateOf<Updater.Info?>(null)
        private set
    var updProgress by mutableFloatStateOf(0f)
        private set

    /** Cerca una release più recente. [silent] = controllo automatico all'avvio (niente messaggi se non c'è nulla). */
    fun checkForUpdates(silent: Boolean) {
        if (updStatus == UPD_CHECKING || updStatus == UPD_DOWNLOADING) return
        updStatus = UPD_CHECKING
        host.runBg {
            val result = try { Updater.fetchLatest(BuildConfig.UPDATE_REPO) } catch (e: Exception) { null }
            host.post {
                if (result == null) {
                    updStatus = UPD_ERROR
                    if (!silent) toast = "CONTROLLO AGGIORNAMENTI NON RIUSCITO"
                } else if (result.build > BuildConfig.BUILD_NUMBER) {
                    updInfo = result
                    updStatus = UPD_AVAILABLE
                    toast = "AGGIORNAMENTO DISPONIBILE: BUILD ${result.build}"
                } else {
                    updInfo = result
                    updStatus = UPD_LATEST
                    if (!silent) toast = "SEI GIÀ ALL'ULTIMA VERSIONE"
                }
            }
        }
    }

    /** Scarica l'APK e avvia l'installazione di sistema (sopra la versione attuale, senza disinstallare). */
    fun startUpdate() {
        val info = updInfo ?: return
        if (updStatus == UPD_DOWNLOADING) return
        updStatus = UPD_DOWNLOADING
        updProgress = 0f
        host.runBg {
            try {
                val file = Updater.download(java.io.File(host.cacheDirPath()), info) { p -> host.post { updProgress = p } }
                host.post {
                    updStatus = UPD_AVAILABLE
                    host.installApk(file.absolutePath)
                }
            } catch (e: Exception) {
                host.post {
                    updStatus = UPD_AVAILABLE
                    toast = "DOWNLOAD NON RIUSCITO"
                }
            }
        }
    }

    fun updateAction() {
        when (updStatus) {
            UPD_AVAILABLE -> startUpdate()
            UPD_CHECKING, UPD_DOWNLOADING -> Unit
            else -> checkForUpdates(false)
        }
    }

    // ---------------------------------------------------------------- preferenze: azioni

    fun movePref(delta: Int) {
        val next = (prefFocus + delta).coerceIn(0, PREF_ROWS - 1)
        if (next != prefFocus) { prefFocus = next; sfx(5); tick() }
    }

    fun activatePref() {
        sfx(6)
        when (prefFocus) {
            0 -> updateAction()
            1 -> applyFullscreen(!fullscreen)
            2 -> applyVibration(!vibration)
            3 -> applyDex(!dex)
            4 -> host.requestDefaultLauncher()
            in 5..7 -> setStatusBar(prefFocus - 5)
            in 8..9 -> applyNavButtons(prefFocus - 8)
            10 -> resetPrefs()
        }
    }

    /** Primo elemento della sezione successiva (dir > 0) o precedente (dir < 0). */
    private fun jumpTarget(starts: List<Int>, cur: Int, dir: Int): Int {
        if (starts.isEmpty()) return cur
        return if (dir > 0) {
            starts.firstOrNull { it > cur } ?: cur
        } else {
            val curStart = starts.lastOrNull { it <= cur } ?: starts.first()
            val idx = starts.indexOf(curStart)
            if (idx <= 0) curStart else starts[idx - 1]
        }
    }

    /** Sinistra/destra nelle Preferenze: salta alla prima voce della sezione precedente/successiva. */
    fun jumpPref(dir: Int) {
        val next = jumpTarget(PREF_SECTION_STARTS, prefFocus, dir)
        if (next != prefFocus) { prefFocus = next; sfx(5); tick() }
    }

    /** Sinistra/destra nei pannelli a elenco: salta tra le sezioni (separate dalle intestazioni). */
    fun jumpList(dir: Int) {
        val starts = mutableListOf<Int>()
        var fi = 0
        var fresh = true
        for (r in panelRows(panel)) {
            if (r is PRow.Header) { fresh = true; continue }
            if (!r.focusable) continue
            if (fresh) { starts.add(fi); fresh = false }
            fi++
        }
        val next = jumpTarget(starts, listFocus, dir)
        if (next != listFocus) { listFocus = next; sfx(5); tick() }
    }

    fun jumpFolder(dir: Int) {
        val next = jumpTarget(listOf(0, 1), folderFocus, dir)
        if (next != folderFocus) { folderFocus = next; sfx(5); tick() }
    }

    fun tapPref(index: Int) {
        prefFocus = index
        activatePref()
    }

    fun applyFullscreen(v: Boolean) { fullscreen = v; repo.setBool(KEY_FULLSCREEN, v); host.applyPrefs() }
    fun applyVibration(v: Boolean) { vibration = v; repo.setBool(KEY_VIBRATION, v); if (v) host.vibrate() }
    fun applyDex(v: Boolean) { dex = v; repo.setBool(KEY_DEX, v); host.applyPrefs() }
    fun setStatusBar(v: Int) { statusBarMode = v; repo.setInt(KEY_STATUSBAR, v); host.applyPrefs() }
    fun applyNavButtons(v: Int) { navButtons = v; repo.setInt(KEY_NAVBUTTONS, v) }

    fun resetPrefs() {
        applyFullscreen(true)
        applyVibration(true)
        applyDex(false)
        setStatusBar(2)
        applyNavButtons(0)
        toast = "PREDEFINITI RIPRISTINATI"
    }

    // ---------------------------------------------------------------- cartelle

    fun moveFolder(delta: Int) {
        val next = (folderFocus + delta).coerceIn(0, FOLDER_ROWS - 1)
        if (next != folderFocus) { folderFocus = next; sfx(5); tick() }
    }

    fun activateFolder() {
        sfx(6)
        when (folderFocus) {
            0 -> setFolderFlags(!foldersEnabled, folderAll, folderFavorites, folderGames, folderShortcuts)
            1 -> setFolderFlags(foldersEnabled, !folderAll, folderFavorites, folderGames, folderShortcuts)
            2 -> setFolderFlags(foldersEnabled, folderAll, !folderFavorites, folderGames, folderShortcuts)
            3 -> setFolderFlags(foldersEnabled, folderAll, folderFavorites, !folderGames, folderShortcuts)
            4 -> setFolderFlags(foldersEnabled, folderAll, folderFavorites, folderGames, !folderShortcuts)
        }
    }

    fun tapFolder(index: Int) {
        folderFocus = index
        activateFolder()
    }

    private fun setFolderFlags(enabled: Boolean, all: Boolean, fav: Boolean, games: Boolean, shortcuts: Boolean) {
        foldersEnabled = enabled
        folderAll = all
        folderFavorites = fav
        folderGames = games
        folderShortcuts = shortcuts
        repo.setBool(KEY_FOLDERS, enabled)
        repo.setBool(KEY_FOLDER_ALL, all)
        repo.setBool(KEY_FOLDER_FAV, fav)
        repo.setBool(KEY_FOLDER_GAMES, games)
        repo.setBool(KEY_FOLDER_SHORT, shortcuts)
        folderIndex = 0
        if (shortcuts && enabled) toast = "LE SCORCIATOIE FUNZIONANO SOLO COME LAUNCHER PREDEFINITO"
    }

    // ---------------------------------------------------------------- effetti sonori

    fun moveSound(delta: Int) {
        val next = (soundFocus + delta).coerceIn(0, SOUND_ROWS - 1)
        if (next != soundFocus) { soundFocus = next; sfx(5); tick() }
    }

    fun setVolume(i: Int, v: Float) {
        if (i !in soundVolumes.indices) return
        val nv = v.coerceIn(0f, 1f)
        soundVolumes[i] = nv
        sound.setVolume(i, nv)
    }

    fun adjustSoundVolume(delta: Int) {
        if (soundFocus >= soundVolumes.size) return
        setVolume(soundFocus, soundVolumes[soundFocus] + delta * 0.05f)
    }

    fun soundLabels(i: Int): List<String> {
        @Suppress("UNUSED_VARIABLE")
        val t = soundTick
        return sound.labels(i)
    }

    fun selectSample(i: Int, idx: Int) {
        val n = soundLabels(i).size
        val v = idx.coerceIn(0, n - 1)
        sound.select(i, v)
        soundSel[i] = v
        if (i != SoundEngine.MUSIC) sound.play(i)
    }

    fun stepSample(delta: Int) {
        if (soundFocus >= soundSel.size) return
        selectSample(soundFocus, soundSel[soundFocus] + delta)
    }

    fun playSoundAt(i: Int) {
        if (i !in soundNames.indices) return
        val ms = sound.preview(i)
        if (ms > 0) {
            playingStamp++
            playingDuration = ms
            playingSound = i
            playingProgress = 0f
        } else {
            toast = "NESSUN SUONO SELEZIONATO"
        }
    }

    fun activateSound() {
        if (soundFocus >= soundVolumes.size) {
            randomMusic = !randomMusic
            repo.setBool(KEY_RANDOM_MUSIC, randomMusic)
            sound.startMusic()
            return
        }
        playSoundAt(soundFocus)
    }

    fun tapSoundRandom() {
        soundFocus = soundVolumes.size
        activateSound()
    }

    fun importSoundFor(i: Int) {
        host.pickAudio { uri ->
            host.runBg {
                val imp = sound.importFile(i, uri)
                host.post {
                    if (imp != null) {
                        soundTick++
                        selectSample(i, soundLabels(i).size - 1)
                        toast = "SUONO IMPORTATO"
                    } else {
                        toast = "FILE AUDIO NON VALIDO"
                    }
                }
            }
        }
    }

    fun deleteImported(i: Int) {
        if (i !in soundSel.indices) return
        val idx = soundSel[i]
        if (!sound.isImport(idx)) {
            toast = "SI ELIMINANO SOLO I SUONI IMPORTATI"
            return
        }
        sound.removeImport(i, idx)
        soundSel[i] = sound.selection(i)
        soundTick++
        toast = "SUONO ELIMINATO"
    }

    fun advancePlaying(p: Float) {
        playingProgress = p
        if (p >= 1f) {
            playingSound = -1
            playingProgress = 0f
        }
    }

    // ---------------------------------------------------------------- opzioni gioco

    fun openOptions() {
        if (tab == TAB_SETTINGS) return
        val e = current
        if (e == null) {
            toast = "NESSUN GIOCO SELEZIONATO"
            return
        }
        optionsTarget = e
        presentationOpen = false
        sortOpen = false
        titleDraft = e.label
        openPanel(DeckPanel.OPTIONS)
    }

    private fun optionRows(): List<PRow> {
        val e = optionsTarget ?: return emptyList()
        return buildList {
            add(PRow.Action("GIOCA", RowIcon.PLAY) { closePanel(); launch(e) })
            add(PRow.Action("IMPORTA GIOCHI", RowIcon.PLUS) { openPanel(DeckPanel.RETRO) })
            add(PRow.Action("PRESENTAZIONE GIOCO", RowIcon.PRESENT, chevron = if (presentationOpen) 2 else 1) {
                presentationOpen = !presentationOpen
            })
            if (presentationOpen) {
                add(PRow.Header("COPERTINA GIOCO"))
                add(PRow.Cover(e))
                add(PRow.Action("IMPORTA LOGO DA FILE", RowIcon.IMAGE) { importCover(e) })
                add(PRow.Action("CERCA COPERTINA ONLINE", RowIcon.SEARCH) { openCoverPicker(e) })
                add(PRow.Edit("MODIFICA TITOLO", titleDraft) { titleDraft = it })
                add(PRow.Action("REIMPOSTA PREDEFINITI", RowIcon.RESET) { resetPresentation(e) })
            }
            add(PRow.Action("ORDINA PER", RowIcon.SORT, chevron = if (sortOpen) 2 else 1) { sortOpen = !sortOpen })
            if (sortOpen) {
                add(PRow.Choice("NOME", sortMode == 0) { setSort(0) })
                add(PRow.Choice("GIOCATI DI RECENTE", sortMode == 1) { setSort(1) })
                add(PRow.Choice("AGGIUNTI DI RECENTE", sortMode == 2) { setSort(2) })
            }
            val fav = e.id in favorites
            add(PRow.Action(if (fav) "RIMUOVI DAI PREFERITI" else "AGGIUNGI AI PREFERITI", RowIcon.STAR) {
                toggleFavoriteId(e.id)
                toast = if (fav) "RIMOSSO DAI PREFERITI" else "AGGIUNTO AI PREFERITI"
            })
            val isHidden = e.id in hidden
            add(PRow.Action(if (isHidden) "MOSTRA GIOCO" else "NASCONDI GIOCO", RowIcon.HIDE) { toggleHidden(e) })
            when (e.kind) {
                EntryKind.APP -> {
                    add(PRow.Action("DISINSTALLA GIOCO", RowIcon.TRASH) { closePanel(); host.uninstall(e.packageName) })
                    add(PRow.Action("VEDI SU GPLAY", RowIcon.STORE) { closePanel(); host.openStore(e.packageName) })
                    add(PRow.Action("INFORMAZIONI", RowIcon.INFO) { closePanel(); host.openAppDetails(e.packageName) })
                }
                EntryKind.ROM -> {
                    add(PRow.Action("RIMUOVI DALLA LISTA", RowIcon.TRASH) {
                        repo.removeRom(e.id)
                        roms = repo.loadRoms()
                        closePanel()
                        clamp()
                        toast = "ROM RIMOSSA DALLA LISTA"
                    })
                    add(PRow.Action("INFORMAZIONI", RowIcon.INFO) { toast = "${e.platform}: ${e.label}" })
                }
                EntryKind.SHORTCUT -> {
                    add(PRow.Action("INFORMAZIONI", RowIcon.INFO) { closePanel(); host.openAppDetails(e.packageName) })
                }
            }
            val hiddenCount = allEntries.count { it.id in hidden }
            add(PRow.Action("GIOCHI NASCOSTI", RowIcon.HIDE, trailing = if (hiddenCount > 0) hiddenCount.toString() else "") {
                openPanel(DeckPanel.HIDDEN)
            })
            add(PRow.Action("MOSTRA GIOCHI NASCOSTI", RowIcon.HIDE, trailing = if (showHidden) "SÌ" else "NO") {
                showHidden = !showHidden
                clamp()
            })
            add(PRow.Action("PREFERENZE", RowIcon.PREFS) { openPanel(DeckPanel.PREFERENCES) })
        }
    }

    private fun setSort(m: Int) {
        sortMode = m
        repo.setInt(KEY_SORT, m)
        selected = 0
    }

    /** Elenco dei giochi nascosti: da qui si può far tornare visibile quello che si è nascosto per sbaglio. */
    private fun hiddenRows(): List<PRow> = buildList {
        add(PRow.Header("GIOCHI NASCOSTI"))
        val items = allEntries.filter { it.id in hidden }.sortedBy { it.label.lowercase() }
        if (items.isEmpty()) {
            add(PRow.Note("NESSUN GIOCO NASCOSTO."))
        } else {
            add(PRow.Note("SCEGLI I GIOCHI DA FAR TORNARE VISIBILI."))
            items.forEach { e -> add(PRow.Action(e.label.uppercase(), RowIcon.HIDE, trailing = "MOSTRA") { unhide(e) }) }
            add(PRow.Header("TUTTI"))
            add(PRow.Action("MOSTRA TUTTI", RowIcon.RESET) { unhideAll() })
        }
    }

    private fun unhide(e: AppEntry) {
        hidden = hidden - e.id
        repo.saveHidden(hidden)
        clamp()
        listFocus = listFocus.coerceAtMost((focusables(DeckPanel.HIDDEN).size - 1).coerceAtLeast(0))
        toast = "GIOCO VISIBILE"
    }

    private fun unhideAll() {
        hidden = emptySet()
        repo.saveHidden(hidden)
        clamp()
        listFocus = 0
        toast = "GIOCHI VISIBILI"
    }

    private fun toggleHidden(e: AppEntry) {
        val wasHidden = e.id in hidden
        hidden = if (wasHidden) hidden - e.id else hidden + e.id
        repo.saveHidden(hidden)
        clamp()
        toast = if (wasHidden) "GIOCO VISIBILE" else "GIOCO NASCOSTO"
        if (!wasHidden && !showHidden) closePanel()
    }

    private fun importCover(e: AppEntry) {
        host.pickImage { uri ->
            host.runBg {
                val ok = repo.setCover(e.id, uri)
                host.post {
                    coverTick++
                    toast = if (ok) "COPERTINA IMPOSTATA" else "IMMAGINE NON VALIDA"
                }
            }
        }
    }

    // ---------------------------------------------------------------- selettore manuale delle copertine

    var pickItems by mutableStateOf<List<PickItem>>(emptyList())
        private set
    var pickIndex by mutableIntStateOf(0)
        private set
    var pickQuery by mutableStateOf("")
        private set
    var pickStatus by mutableStateOf("")
        private set
    var pickLoading by mutableStateOf(false)
        private set
    private var pickEntry: AppEntry? = null
    private var pickToken = 0
    private var pickReturnFocus = 0

    /** Cerca col titolo scritto nel campo e mostra tutte le copertine trovate, da scorrere con sinistra/destra. */
    fun openCoverPicker(e: AppEntry) {
        val q = titleDraft.trim()
        if (q.isEmpty()) {
            toast = "SCRIVI UN TITOLO"
            return
        }
        val token = ++pickToken
        pickEntry = e
        pickQuery = q
        pickItems = emptyList()
        pickIndex = 0
        pickStatus = "RICERCA IN CORSO..."
        pickLoading = true
        pickReturnFocus = listFocus
        openPanel(DeckPanel.COVERPICK)
        host.runBg {
            val cands = CoverSearch.candidates(q, e.platform, e.kind == EntryKind.ROM)
            for (url in cands) {
                if (token != pickToken) return@runBg
                val bmp = CoverSearch.download(url)?.let { CoverSearch.downscale(it, 640) } ?: continue
                host.post {
                    if (token == pickToken) {
                        pickItems = pickItems + PickItem(url, bmp)
                        pickStatus = ""
                    }
                }
            }
            host.post {
                if (token == pickToken) {
                    pickLoading = false
                    if (pickItems.isEmpty()) pickStatus = "NESSUNA COPERTINA TROVATA"
                }
            }
        }
    }

    fun pickMove(delta: Int) {
        val n = pickItems.size
        if (n <= 1) return
        pickIndex = (pickIndex + delta).mod(n)
        sfx(5)
        tick()
    }

    fun pickApply() {
        val e = pickEntry ?: return
        val item = pickItems.getOrNull(pickIndex) ?: return
        host.runBg {
            val ok = repo.setCoverBitmap(e.id, item.bitmap)
            host.post {
                if (ok) coverTick++
                toast = if (ok) "COPERTINA IMPOSTATA" else "IMPOSTAZIONE NON RIUSCITA"
                leavePicker()
            }
        }
    }

    /** Torna alle opzioni del gioco (non chiude tutto) e interrompe i download in corso. */
    fun leavePicker() {
        if (panel != DeckPanel.COVERPICK) return
        pickToken++
        pickLoading = false
        pickItems = emptyList()
        panel = DeckPanel.OPTIONS
        listFocus = pickReturnFocus
        sfx(2)
    }

    private fun resetPresentation(e: AppEntry) {
        repo.clearTitle(e.id)
        repo.clearCover(e.id)
        val original = repo.defaultLabel(e)
        titleDraft = original
        optionsTarget = e.copy(label = original)
        if (e.kind == EntryKind.ROM) roms = repo.loadRoms()
        coverTick++
        requestRefresh()
        toast = "VALORI PREDEFINITI RIPRISTINATI"
    }

    fun startEdit() {
        editing = true
        editTick++
    }

    fun changeTitleDraft(s: String) { titleDraft = s }

    fun commitTitle() {
        if (!editing) return
        editing = false
        val e = optionsTarget ?: return
        val t = titleDraft.trim()
        if (t.isNotEmpty() && t != e.label) {
            repo.setTitle(e.id, t)
            optionsTarget = e.copy(label = t)
            if (e.kind == EntryKind.ROM) roms = repo.loadRoms()
            requestRefresh()
            toast = "TITOLO AGGIORNATO"
        }
    }

    // ---------------------------------------------------------------- pannelli a elenco

    fun panelRows(p: DeckPanel): List<PRow> = when (p) {
        DeckPanel.OPTIONS -> optionRows()
        DeckPanel.APPEARANCE -> appearanceRows()
        DeckPanel.ANALYZE -> analyzeRows()
        DeckPanel.PLAYPC -> playPcRows()
        DeckPanel.RETRO -> retroRows()
        DeckPanel.ARTWORK -> artworkRows()
        DeckPanel.HIDDEN -> hiddenRows()
        else -> emptyList()
    }

    private fun focusables(p: DeckPanel): List<PRow> = panelRows(p).filter { it.focusable }

    fun moveList(delta: Int) {
        val n = focusables(panel).size
        if (n == 0) return
        val next = (listFocus + delta).coerceIn(0, n - 1)
        if (next != listFocus) { listFocus = next; sfx(5); tick() }
    }

    fun activateList() {
        val r = focusables(panel).getOrNull(listFocus) ?: return
        when (r) {
            is PRow.Check -> { sfx(6); r.onToggle() }
            is PRow.Choice -> { sfx(6); r.onPick() }
            is PRow.Action -> { sfx(6); r.onRun() }
            is PRow.Edit -> startEdit()
            else -> Unit
        }
    }

    fun tapRow(focusIndex: Int) {
        listFocus = focusIndex
        activateList()
    }

    private fun appearanceRows(): List<PRow> = buildList {
        add(PRow.Header("DIMENSIONE DELLE CARTE"))
        add(PRow.CardPreview(cardSize, 3))
        add(PRow.Choice("PICCOLE", cardSize == 0) { setCardSize(0) })
        add(PRow.Choice("NORMALI", cardSize == 1) { setCardSize(1) })
        add(PRow.Choice("GRANDI", cardSize == 2) { setCardSize(2) })
        add(PRow.Header("ELEMENTI"))
        add(PRow.Check("RIFLESSI SOTTO LE CARTE", reflections) { setReflections(!reflections) })
        add(PRow.Check("MOSTRA IL TITOLO DEL GIOCO", showTitle) { setShowTitle(!showTitle) })
        add(PRow.Check("OROLOGIO A 24 ORE", clock24) { setClock24(!clock24) })
        add(PRow.Check("PERCENTUALE DELLA BATTERIA", batteryPct) { setBatteryPct(!batteryPct) })
    }

    private fun analyzeRows(): List<PRow> = buildList {
        add(PRow.Header("ANALISI DEL SISTEMA"))
        if (analysis.isEmpty()) add(PRow.Note("ANALISI IN CORSO...")) else analysis.forEach { add(PRow.Info(it.first, it.second)) }
        add(PRow.Action("AGGIORNA", RowIcon.RESET) { refreshAnalysis() })
    }

    fun refreshAnalysis() {
        analysis = emptyList()
        val fav = favorites.size
        val hid = hidden.size
        host.runBg {
            val result = repo.analyze(fav, hid)
            host.post { analysis = result }
        }
    }

    private fun playPcRows(): List<PRow> = buildList {
        add(PRow.Header("GIOCA SU PC"))
        add(PRow.Note("BIXIDECK AVVIA LE APP DI STREAMING INSTALLATE SUL TELEFONO. COLLEGA IL PC E GIOCA CON IL GAMEPAD."))
        val installed = apps.map { it.packageName }.toSet()
        streamingApps.forEach { (name, pkg) ->
            if (pkg in installed) {
                add(PRow.Action(name, RowIcon.PLAY, trailing = "AVVIA") { closePanel(); launch(apps.first { it.packageName == pkg }) })
            } else {
                add(PRow.Action(name, RowIcon.STORE, trailing = "INSTALLA") { host.openStore(pkg) })
            }
        }
    }

    private fun retroRows(): List<PRow> = buildList {
        add(PRow.Header("CARTELLA DELLE ROM"))
        add(PRow.Info("CARTELLA", if (romTreeName.isBlank()) "NESSUNA" else romTreeName.uppercase()))
        add(PRow.Info("ROM TROVATE", roms.size.toString()))
        add(PRow.Action("SCEGLI CARTELLA", RowIcon.FOLDER) { pickRomFolder() })
        add(PRow.Action("RIESEGUI LA SCANSIONE", RowIcon.RESET) { rescanRoms() })
        val byPlatform = roms.groupBy { it.platform }.toSortedMap()
        if (byPlatform.isNotEmpty()) {
            add(PRow.Header("PIATTAFORME"))
            byPlatform.forEach { (p, l) -> add(PRow.Info(p, l.size.toString())) }
        }
        add(PRow.Action("RIMUOVI TUTTE LE ROM", RowIcon.TRASH) {
            repo.clearRoms()
            repo.setString("rom_tree", "")
            repo.setString("rom_tree_name", "")
            romTreeName = ""
            roms = emptyList()
            clamp()
            toast = "ROM RIMOSSE"
        })
        add(PRow.Note("LE ROM COMPAIONO NELLA RACCOLTA, UNA CARTELLA PER PIATTAFORMA SE ABILITI LE CARTELLE. ALL'AVVIO ANDROID CHIEDE CON QUALE EMULATORE APRIRLE."))
    }

    fun pickRomFolder() {
        host.pickFolder { uri -> scanRomTree(uri) }
    }

    private fun scanRomTree(uri: Uri) {
        toast = "SCANSIONE IN CORSO..."
        host.runBg {
            val list = repo.scanRoms(uri)
            val name = repo.treeName(uri)
            repo.saveRoms(list)
            repo.setString("rom_tree", uri.toString())
            repo.setString("rom_tree_name", name)
            host.post {
                romTreeName = name
                roms = repo.loadRoms()
                clamp()
                toast = "ROM TROVATE: ${list.size}"
            }
        }
    }

    private fun rescanRoms() {
        val s = repo.getString("rom_tree", "")
        if (s.isBlank()) {
            toast = "SCEGLI PRIMA UNA CARTELLA"
            return
        }
        scanRomTree(Uri.parse(s))
    }

    private fun artworkRows(): List<PRow> = buildList {
        add(PRow.Header("SCARICATORE ARTWORK"))
        add(PRow.Note("SCEGLI UNA CARTELLA DI IMMAGINI: OGNI FILE VIENE ABBINATO AL GIOCO CON LO STESSO NOME (ES. BALATRO.PNG)."))
        val coversNow = if (coverTick >= 0) repo.coverCount() else 0
        add(PRow.Info("COPERTINE PERSONALIZZATE", coversNow.toString()))
        add(PRow.Action("SCEGLI CARTELLA IMMAGINI", RowIcon.IMAGE) { pickArtworkFolder() })
        add(PRow.Action("RIMUOVI TUTTE LE COPERTINE", RowIcon.TRASH) {
            repo.clearAllCovers()
            coverTick++
            toast = "COPERTINE RIMOSSE"
        })
    }

    private fun pickArtworkFolder() {
        host.pickFolder { uri ->
            toast = "ABBINAMENTO IN CORSO..."
            val entries = allEntries
            host.runBg {
                val n = repo.applyArtwork(uri, entries)
                host.post {
                    coverTick++
                    toast = "COPERTINE ABBINATE: $n"
                }
            }
        }
    }

    // ---------------------------------------------------------------- input

    private var lastRepeat = 0L
    private var lastFolderStep = 0L
    private var ltDown = false
    private var rtDown = false

    /** L2/R2 in Raccolta: cartella precedente/successiva (anti-rimbalzo: alcuni controller mandano sia tasto che asse). */
    fun folderStep(delta: Int) {
        if (panel != DeckPanel.NONE || tab != 1 || !foldersEnabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastFolderStep < 220) return
        lastFolderStep = now
        changeFolder(delta)
    }

    /** Grilletti analogici (controller che non inviano il tasto L2/R2): scatto al superamento della soglia. */
    fun triggerAxes(lt: Float, rt: Float) {
        if (lt > 0.7f) { if (!ltDown) { ltDown = true; folderStep(-1) } } else if (lt < 0.3f) ltDown = false
        if (rt > 0.7f) { if (!rtDown) { rtDown = true; folderStep(1) } } else if (rt < 0.3f) rtDown = false
    }

    private fun handleRepeat(keyCode: Int): Boolean {
        if (panel != DeckPanel.NONE) return true
        if (tab == TAB_SETTINGS) return true
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            val now = SystemClock.uptimeMillis()
            if (now - lastRepeat > 110) {
                lastRepeat = now
                move(if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1)
            }
            return true
        }
        return false
    }

    private fun isConfirm(k: Int) =
        k == KeyEvent.KEYCODE_BUTTON_A || k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER

    /** @return true se la chiave è stata consumata. */
    fun onKeyDown(keyCode: Int, first: Boolean): Boolean {
        if (editing) return false
        if (panel == DeckPanel.GAMEPAD) pressed[keyCode] = true
        if (!first) return handleRepeat(keyCode)

        when (panel) {
            DeckPanel.PREFERENCES -> {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> movePref(-1)
                    KeyEvent.KEYCODE_DPAD_DOWN -> movePref(1)
                    KeyEvent.KEYCODE_DPAD_LEFT -> jumpPref(-1)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> jumpPref(1)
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
                    KeyEvent.KEYCODE_BUTTON_L1 -> stepSample(-1)
                    KeyEvent.KEYCODE_BUTTON_R1 -> stepSample(1)
                    KeyEvent.KEYCODE_BUTTON_X -> if (soundFocus < soundVolumes.size) importSoundFor(soundFocus)
                    KeyEvent.KEYCODE_BUTTON_Y -> if (soundFocus < soundVolumes.size) deleteImported(soundFocus)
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
                    KeyEvent.KEYCODE_DPAD_LEFT -> jumpFolder(-1)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> jumpFolder(1)
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> activateFolder()
                    KeyEvent.KEYCODE_BUTTON_Y -> openPanel(DeckPanel.RETRO)
                    KeyEvent.KEYCODE_BUTTON_B -> closePanel()
                    else -> return false
                }
                return true
            }
            DeckPanel.OPTIONS, DeckPanel.APPEARANCE, DeckPanel.ANALYZE,
            DeckPanel.PLAYPC, DeckPanel.RETRO, DeckPanel.ARTWORK, DeckPanel.HIDDEN -> {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> moveList(-1)
                    KeyEvent.KEYCODE_DPAD_DOWN -> moveList(1)
                    KeyEvent.KEYCODE_DPAD_LEFT -> jumpList(-1)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> jumpList(1)
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> activateList()
                    KeyEvent.KEYCODE_BUTTON_B -> closePanel()
                    else -> return false
                }
                return true
            }
            DeckPanel.COVERPICK -> {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_L1 -> pickMove(-1)
                    KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_R1 -> pickMove(1)
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> pickApply()
                    KeyEvent.KEYCODE_BUTTON_B -> leavePicker()
                    else -> return false
                }
                return true
            }
            DeckPanel.TOUCH -> {
                if (keyCode == KeyEvent.KEYCODE_BUTTON_B) {
                    closePanel()
                    return true
                }
                return false
            }
            DeckPanel.GAMEPAD -> {
                // B due volte di fila per uscire: così A, B e tutti gli altri tasti si possono provare
                if (keyCode == KeyEvent.KEYCODE_BUTTON_B) {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastBPress < 600) {
                        lastBPress = 0L
                        closePanel()
                        return true
                    }
                    lastBPress = now
                }
                return KeyEvent.isGamepadButton(keyCode) ||
                    (keyCode >= KeyEvent.KEYCODE_DPAD_UP && keyCode <= KeyEvent.KEYCODE_DPAD_CENTER)
            }
            DeckPanel.INFO -> {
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
            KeyEvent.KEYCODE_BUTTON_L2 -> folderStep(-1)
            KeyEvent.KEYCODE_BUTTON_R2 -> folderStep(1)
            KeyEvent.KEYCODE_BUTTON_B -> if (tab == TAB_SETTINGS) goToTab(1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                if (tab == TAB_SETTINGS) openFocusedTile() else launchSelected()
            KeyEvent.KEYCODE_DPAD_LEFT -> if (tab == TAB_SETTINGS) moveGrid(-1, 0) else move(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (tab == TAB_SETTINGS) moveGrid(1, 0) else move(1)
            KeyEvent.KEYCODE_DPAD_UP -> if (tab == TAB_SETTINGS) moveGrid(0, -1)
            KeyEvent.KEYCODE_DPAD_DOWN -> if (tab == TAB_SETTINGS) moveGrid(0, 1)
            KeyEvent.KEYCODE_BUTTON_X -> if (tab != TAB_SETTINGS) openOptions()
            KeyEvent.KEYCODE_BUTTON_START -> if (tab != TAB_SETTINGS) openOptions()
            KeyEvent.KEYCODE_BUTTON_Y -> if (tab != TAB_SETTINGS) toggleFavoriteCurrent()
            else -> return false
        }
        return true
    }

    fun onKeyUp(keyCode: Int) {
        pressed.remove(keyCode)
    }

    fun togglePolar() { polar = !polar }

    fun updateSticks(lx: Float, ly: Float, rx: Float, ry: Float, lt: Float, rt: Float) {
        stickL = Offset(lx.coerceIn(-1f, 1f), ly.coerceIn(-1f, 1f))
        stickR = Offset(rx.coerceIn(-1f, 1f), ry.coerceIn(-1f, 1f))
        triggerL = lt.coerceIn(0f, 1f)
        triggerR = rt.coerceIn(0f, 1f)
    }

    /** Ripete il movimento della levetta sinistra come la croce direzionale. */
    fun stickStep(dx: Float, dy: Float) {
        if (abs(dx) < 0.6f && abs(dy) < 0.6f) return
        if (panel == DeckPanel.GAMEPAD || panel == DeckPanel.TOUCH || editing) return
        val code = if (abs(dx) > abs(dy)) {
            if (dx < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        } else {
            if (dy < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
        }
        // Nella Raccolta la levetta scorre solo in orizzontale
        if (panel == DeckPanel.NONE && tab != TAB_SETTINGS && code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return
        onKeyDown(code, true)
    }

    private fun buildSections(): List<SettingsSection> = listOf(
        SettingsSection(
            "Personalizzazione",
            listOf(
                SettingsTile("Preferenze", TileKind.PREFERENCES, 0xFF2BE07A),
                SettingsTile("Aspetto", TileKind.APPEARANCE, 0xFFFF5A3C),
                SettingsTile("Tema - Horizon", TileKind.THEME_HORIZON, 0xFFFF7A48),
                SettingsTile("Tema - Spades", TileKind.THEME_SPADES, 0xFF7B3BFF),
                SettingsTile("Tema - Reverie", TileKind.THEME_REVERIE, 0xFF1F7BFF),
                SettingsTile("Tema - White", TileKind.THEME_WHITE, 0xFFF1F1F6),
                SettingsTile("Tema - Orion", TileKind.THEME_ORION, 0xFF05060C),
                SettingsTile("Tema - Target", TileKind.THEME_TARGET, 0xFF8A0F1E),
                SettingsTile("Tema - Aurora", TileKind.THEME_AURORA, 0xFF2EF2A0),
                SettingsTile("Tema - Malevolous", TileKind.THEME_MALEVOLOUS, 0xFFB02BFF),
                SettingsTile("Tema - Portal", TileKind.THEME_PORTAL, 0xFF06304D),
            ),
        ),
        SettingsSection(
            "Utilità",
            listOf(
                SettingsTile("Effetti Sonori", TileKind.SOUNDS, 0xFF2AC7F0),
                SettingsTile("Caricatore giochi retrò", TileKind.RETRO_LOADER, 0xFFFF4A2E),
                SettingsTile("Cartelle", TileKind.FOLDERS, 0xFF54B562),
                SettingsTile("Giochi nascosti", TileKind.HIDDEN_GAMES, 0xFF6B4EFF),
                SettingsTile("Scaricatore artwork giochi", TileKind.ARTWORK, 0xFFE2E533),
                SettingsTile("Gioca su PC", TileKind.PLAY_PC, 0xFF0A0B12),
                SettingsTile("Analizza store di sistema", TileKind.ANALYZE_STORE, 0xFF86E02A),
                SettingsTile("Tester touchscreen", TileKind.TOUCH_TESTER, 0xFF2EDCE0),
                SettingsTile("Tester gamepad", TileKind.GAMEPAD_TESTER, 0xFF7A3BFF),
                SettingsTile("Bluetooth", TileKind.BLUETOOTH, 0xFF1533E0),
                SettingsTile("Schermo", TileKind.SCREEN, 0xFF5E1578),
                SettingsTile("Impostazioni di sistema", TileKind.SYSTEM_SETTINGS, 0xFF1E2129),
                SettingsTile("Informazioni", TileKind.INFO, 0xFFFF8A1F),
            ),
        ),
    )

    companion object {
        const val TAB_SETTINGS = 2
        const val PREF_ROWS = 11
        /** Prima riga di ogni sezione delle Preferenze: aggiornamenti, generale, barra di stato, pulsanti, reimposta. */
        val PREF_SECTION_STARTS = listOf(0, 1, 5, 8, 10)
        const val UPD_IDLE = 0
        const val UPD_CHECKING = 1
        const val UPD_AVAILABLE = 2
        const val UPD_LATEST = 3
        const val UPD_DOWNLOADING = 4
        const val UPD_ERROR = 5
        const val FOLDER_ROWS = 5
        const val SOUND_ROWS = 9

        const val KEY_FULLSCREEN = "p_fullscreen"
        const val KEY_VIBRATION = "p_vibration"
        const val KEY_DEX = "p_dex"
        const val KEY_SPLASH = "p_splash"
        const val KEY_STATUSBAR = "p_statusbar"
        const val KEY_NAVBUTTONS = "p_navbuttons"
        const val KEY_FOLDERS = "p_folders"
        const val KEY_FOLDER_ALL = "p_folder_all"
        const val KEY_FOLDER_FAV = "p_folder_fav"
        const val KEY_FOLDER_GAMES = "p_folder_games"
        const val KEY_FOLDER_SHORT = "p_folder_short"
        const val KEY_RANDOM_MUSIC = "p_random_music"
        const val KEY_SORT = "p_sort"
        const val KEY_THEME = "p_theme"
        const val KEY_CARD_SIZE = "p_card_size"
        const val KEY_REFLECTIONS = "p_reflections"
        const val KEY_SHOW_TITLE = "p_show_title"
        const val KEY_CLOCK24 = "p_clock24"
        const val KEY_BATT_PCT = "p_batt_pct"
    }
}

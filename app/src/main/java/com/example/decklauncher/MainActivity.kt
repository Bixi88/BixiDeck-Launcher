package com.example.decklauncher

import android.app.role.RoleManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Color
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity(), DeckHost {

    private lateinit var repo: AppRepository
    private lateinit var sound: SoundEngine
    private lateinit var state: LauncherState
    private var lastStickMove = 0L
    private val consumedKeys = mutableSetOf<Int>()
    private val main = Handler(Looper.getMainLooper())
    private var pendingPick: ((Uri) -> Unit)? = null

    private val pickDoc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val cb = pendingPick
        pendingPick = null
        if (uri != null) cb?.invoke(uri)
    }
    private val pickTree = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val cb = pendingPick
        pendingPick = null
        if (uri != null) cb?.invoke(uri)
    }
    private val roleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    private val inputListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) { state.detectGamepad(this@MainActivity) }
        override fun onInputDeviceRemoved(deviceId: Int) { state.detectGamepad(this@MainActivity) }
        override fun onInputDeviceChanged(deviceId: Int) { state.detectGamepad(this@MainActivity) }
    }

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        repo = AppRepository(applicationContext)
        sound = SoundEngine(applicationContext, repo)
        state = LauncherState(repo, sound, this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                state.handleBack()
            }
        })
        // Avvio (anche riaprendo il launcher dopo averlo chiuso): parte l'animazione di accensione
        state.startSplash()
        setContent { LauncherScreen(state) }
    }

    /**
     * Schermo spento mentre il launcher era in primo piano: prepara l'animazione, che parte
     * alla riaccensione. Se invece in primo piano c'era un'altra app (es. un gioco), il launcher
     * era già in pausa con lo schermo acceso e qui non scatta nulla.
     */
    private fun armSplashIfScreenOff() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        if (!pm.isInteractive) state.startSplash()
    }

    override fun onResume() {
        super.onResume()
        state.requestRefresh()
        state.detectGamepad(this)
        applyPrefs()
        getSystemService(InputManager::class.java)?.registerInputDeviceListener(inputListener, null)
        sound.resumeMusic()
    }

    override fun onPause() {
        super.onPause()
        armSplashIfScreenOff()
        sound.pauseMusic()
        sound.stopPreview()
        getSystemService(InputManager::class.java)?.unregisterInputDeviceListener(inputListener)
    }

    override fun onStop() {
        super.onStop()
        armSplashIfScreenOff()
    }

    override fun onDestroy() {
        super.onDestroy()
        sound.release()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Tasto Home premuto mentre siamo già aperti: torna all'inizio
        if (intent.hasCategory(Intent.CATEGORY_HOME)) state.goHome()
    }

    // ---------------------------------------------------------------- DeckHost

    override fun applyPrefs() {
        val dex = repo.getBool(LauncherState.KEY_DEX, false)
        // Orientamento fisso: sempre landscape (salvo modalità DeX)
        requestedOrientation = if (dex) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        applySystemBars()
    }

    /** Schermo intero nasconde la barra di navigazione; la barra di stato dipende dalla modalità scelta. */
    private fun applySystemBars() {
        val fullscreen = repo.getBool(LauncherState.KEY_FULLSCREEN, true) && !repo.getBool(LauncherState.KEY_DEX, false)
        val showStatus = repo.getInt(LauncherState.KEY_STATUSBAR, 2) == 1
        if (Build.VERSION.SDK_INT >= 30) {
            val c = window.insetsController ?: return
            if (showStatus) c.show(WindowInsets.Type.statusBars()) else c.hide(WindowInsets.Type.statusBars())
            if (fullscreen) c.hide(WindowInsets.Type.navigationBars()) else c.show(WindowInsets.Type.navigationBars())
            c.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            if (!showStatus) flags = flags or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_FULLSCREEN
            if (fullscreen) {
                flags = flags or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = flags
        }
    }

    override fun launchPackage(pkg: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    override fun launchRom(uri: String): Boolean {
        val u = Uri.parse(uri)
        val view = Intent(Intent.ACTION_VIEW)
            .setDataAndType(u, "application/octet-stream")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        view.clipData = ClipData.newRawUri("rom", u)
        return try {
            startActivity(Intent.createChooser(view, "Apri con").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            false
        }
    }

    override fun launchShortcut(pkg: String, id: String): Boolean {
        return try {
            val la = getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            la.startShortcut(pkg, id, null, null, Process.myUserHandle())
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Collegamenti di sistema (nessun permesso richiesto: sono schermate di Impostazioni). */
    override fun openSystem(kind: TileKind) {
        val action = when (kind) {
            TileKind.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            TileKind.SCREEN -> Settings.ACTION_DISPLAY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        openSettings(action)
    }

    private fun openSettings(action: String) {
        try {
            startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (ignored: Exception) {
            }
        }
    }

    override fun requestDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    state.showToast("BIXIDECK È GIÀ IL LAUNCHER PREDEFINITO")
                } else {
                    try {
                        roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    } catch (e: Exception) {
                        openSettings(Settings.ACTION_HOME_SETTINGS)
                    }
                }
                return
            }
        }
        openSettings(Settings.ACTION_HOME_SETTINGS)
    }

    override fun uninstall(pkg: String) {
        try {
            startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            state.showToast("IMPOSSIBILE DISINSTALLARE")
        }
    }

    override fun openStore(pkg: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e2: Exception) {
                state.showToast("NESSUNO STORE DISPONIBILE")
            }
        }
    }

    override fun openAppDetails(pkg: String) {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            state.showToast("IMPOSSIBILE APRIRE LE INFORMAZIONI")
        }
    }

    override fun pickAudio(onPick: (Uri) -> Unit) {
        pendingPick = onPick
        pickDoc.launch(arrayOf("audio/*"))
    }

    override fun pickImage(onPick: (Uri) -> Unit) {
        pendingPick = onPick
        pickDoc.launch(arrayOf("image/*"))
    }

    override fun pickFolder(onPick: (Uri) -> Unit) {
        pendingPick = { uri ->
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) {
            }
            onPick(uri)
        }
        pickTree.launch(null)
    }

    override fun vibrate() {
        try {
            // Impulso più lungo (35 ms) e alla massima intensità, se il motore la supporta
            val v = vibrator ?: return
            val amp = if (v.hasAmplitudeControl()) 255 else VibrationEffect.DEFAULT_AMPLITUDE
            v.vibrate(VibrationEffect.createOneShot(35, amp))
        } catch (e: Exception) {
        }
    }

    override fun runBg(work: () -> Unit) {
        Thread {
            try {
                work()
            } catch (e: Exception) {
            }
        }.start()
    }

    override fun post(block: () -> Unit) {
        main.post { block() }
    }

    override fun cacheDirPath(): String = cacheDir.absolutePath

    /** Avvia l'installatore di sistema sull'APK scaricato (aggiorna l'app esistente, stessa firma). */
    override fun installApk(path: String) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
                state.showToast("CONSENTI L'INSTALLAZIONE DA QUESTA APP, POI RIPREMI AGGIORNA")
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return
            }
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fileprovider", java.io.File(path))
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            state.showToast("IMPOSSIBILE AVVIARE L'INSTALLAZIONE")
        }
    }

    // ---------------------------------------------------------------- input

    // Intercettiamo i tasti prima della gerarchia di view, così il focus di Compose non li "ruba".
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Durante l'animazione di accensione qualsiasi tasto la salta (volume/power restano al sistema)
        if (state.splashActive) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE,
                KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_HOME -> return super.dispatchKeyEvent(event)
            }
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) state.skipSplash()
            return true
        }
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                val handled = state.onKeyDown(event.keyCode, event.repeatCount == 0)
                if (handled) consumedKeys.add(event.keyCode)
                return handled || super.dispatchKeyEvent(event)
            }
            KeyEvent.ACTION_UP -> {
                state.onKeyUp(event.keyCode)
                if (consumedKeys.remove(event.keyCode)) return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    // Levetta sinistra: alternativa alla croce direzionale, levette e grilletti per il tester
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (state.splashActive) return true
        val isStick = event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (isStick && event.action == MotionEvent.ACTION_MOVE) {
            val lx = event.getAxisValue(MotionEvent.AXIS_X)
            val ly = event.getAxisValue(MotionEvent.AXIS_Y)
            val rx = event.getAxisValue(MotionEvent.AXIS_Z)
            val ry = event.getAxisValue(MotionEvent.AXIS_RZ)
            val lt = maxOf(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE))
            val rt = maxOf(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS))
            state.updateSticks(lx, ly, rx, ry, lt, rt)
            state.triggerAxes(lt, rt)

            val now = SystemClock.uptimeMillis()
            if ((kotlin.math.abs(lx) > 0.6f || kotlin.math.abs(ly) > 0.6f) && now - lastStickMove > 170) {
                lastStickMove = now
                state.stickStep(lx, ly)
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }
}

package com.example.decklauncher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {

    private lateinit var repo: AppRepository
    private lateinit var state: LauncherState
    private var lastStickMove = 0L
    private val consumedKeys = mutableSetOf<Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        repo = AppRepository(applicationContext)
        state = LauncherState(repo, ::launchApp, ::openSystemPanel)
        setContent { LauncherScreen(state, repo) }
    }

    override fun onResume() {
        super.onResume()
        state.requestRefresh()
        state.detectGamepad(this)
        applySystemBars()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Tasto Home premuto mentre siamo già aperti: torna all'inizio
        if (intent.hasCategory(Intent.CATEGORY_HOME)) state.select(0)
    }

    /** 0 = nessuna barra, 1 = barre di sistema, 2 = solo status bar disegnata dall'app. */
    private fun applySystemBars() {
        val mode = repo.getInt(LauncherState.KEY_STATUSBAR, 2)
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val controller = window.insetsController ?: return
            if (mode == 1) {
                controller.show(WindowInsets.Type.systemBars())
            } else {
                controller.hide(WindowInsets.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (mode == 1) {
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            } else {
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            }
        }
    }

    private fun launchApp(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Collegamenti di sistema (nessun permesso richiesto: sono schermate di Impostazioni). */
    private fun openSystemPanel(kind: TileKind) {
        val action = when (kind) {
            TileKind.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            TileKind.SCREEN -> Settings.ACTION_DISPLAY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        try {
            startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (ignored: Exception) {
            }
        }
    }

    // Intercettiamo i tasti prima della gerarchia di view, così il focus di Compose non li "ruba".
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                val handled = state.onKeyDown(event.keyCode, event.repeatCount == 0)
                if (handled) consumedKeys.add(event.keyCode)
                return handled || super.dispatchKeyEvent(event)
            }
            KeyEvent.ACTION_UP -> {
                if (consumedKeys.remove(event.keyCode)) {
                    state.onKeyUp(event.keyCode)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && state.handleBack()) return true
        return super.onKeyDown(keyCode, event)
    }

    // Levetta sinistra: alternativa alla croce direzionale, levetta destra per il tester
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val isStick = event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (isStick && event.action == MotionEvent.ACTION_MOVE) {
            val lx = event.getAxisValue(MotionEvent.AXIS_X)
            val ly = event.getAxisValue(MotionEvent.AXIS_Y)
            val rx = event.getAxisValue(MotionEvent.AXIS_Z)
            val ry = event.getAxisValue(MotionEvent.AXIS_RZ)
            state.updateSticks(lx, ly, rx, ry)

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

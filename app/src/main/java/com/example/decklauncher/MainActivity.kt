package com.example.decklauncher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {

    private lateinit var repo: AppRepository
    private lateinit var state: LauncherState
    private var lastStickMove = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        repo = AppRepository(applicationContext)
        state = LauncherState(repo, ::launchApp)
        setContent { LauncherScreen(state, repo) }
    }

    override fun onResume() {
        super.onResume()
        state.requestRefresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Tasto Home premuto mentre siamo già aperti: torna all'inizio
        if (intent.hasCategory(Intent.CATEGORY_HOME)) state.select(0)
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

    // Intercettiamo i tasti prima della gerarchia di view, così il focus di Compose non li "ruba".
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && handleKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    private fun handleKey(event: KeyEvent): Boolean {
        val first = event.repeatCount == 0
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> state.move(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> state.move(1)
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_PAGE_UP -> if (first) state.changeTab(-1)
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_PAGE_DOWN -> if (first) state.changeTab(1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                if (first) state.launchSelected()
            KeyEvent.KEYCODE_BUTTON_X -> if (first) state.toggleFavorite()
            KeyEvent.KEYCODE_BUTTON_Y -> if (first) state.launchRandom()
            else -> return false
        }
        return true
    }

    // Levetta sinistra come alternativa alla croce direzionale
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val isStick = event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (isStick && event.action == MotionEvent.ACTION_MOVE) {
            val x = event.getAxisValue(MotionEvent.AXIS_X)
            val now = SystemClock.uptimeMillis()
            if (kotlin.math.abs(x) > 0.6f && now - lastStickMove > 170) {
                lastStickMove = now
                state.move(if (x < 0) -1 else 1)
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }
}

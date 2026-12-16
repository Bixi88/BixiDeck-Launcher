package com.example.decklauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.lerp as colorLerp
import androidx.compose.ui.unit.lerp as dpLerp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.snap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import android.provider.Settings
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.snapshotFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- palette

internal val BgTop = Color(0xFF06081C)
internal val BgMid = Color(0xFF080D31)
internal val BgGlow = Color(0xFF12235F)
internal val PanelBlue = Color(0xFF151A4E)
internal val PanelLine = Color(0xFF2A2F5E)
internal var Cyan by mutableStateOf(Color(0xFF2ED9F2))
internal val TextMain = Color(0xFFEFF2FF)
internal val TextDim = Color(0xFF8792B8)
internal val TextSoft = Color(0xFF5A67A0)
internal val TileBg = Color(0xFF3B4054)
internal val TileBorder = Color(0xFF747A8E)
internal val BlueFill = Color(0xFF2C4BFF)
internal val Yellow = Color(0xFFFFD93D)

internal val PixelFamily = FontFamily(Font(R.font.zpix, FontWeight.Normal))

// ---------------------------------------------------------------- root

internal val LocalNavScheme = compositionLocalOf { 0 }

/** Etichetta di un tasto frontale (A/B/X/Y): 0 = Xbox, 1 = PlayStation. */
internal fun faceLabel(scheme: Int, key: String): String =
    if (scheme == 1) {
        when (key) {
            "A" -> "X"
            "B" -> "○"
            "X" -> "□"
            "Y" -> "△"
            else -> key
        }
    } else key

/** Etichetta di spalla/grilletto: Xbox = LB/LT/RB/RT, PlayStation = L1/L2/R1/R2. */
internal fun shoulderLabel(scheme: Int, key: String): String =
    if (scheme == 1) key else {
        when (key) {
            "L1" -> "LB"
            "R1" -> "RB"
            "L2" -> "LT"
            "R2" -> "RT"
            else -> key
        }
    }

@Composable
fun LauncherScreen(state: LauncherState) {
    val repo = state.repo
    val theme = DeckThemes[state.themeId.coerceIn(0, DeckThemes.lastIndex)]
    SideEffect { Cyan = theme.accent }

    LaunchedEffect(state.refreshTick, state.foldersEnabled, state.folderShortcuts) {
        val loaded = withContext(Dispatchers.Default) {
            val a = repo.loadApps()
            val r = repo.loadRoms()
            val s = if (state.foldersEnabled && state.folderShortcuts) repo.loadShortcuts(a.map { it.packageName }) else emptyList()
            Triple(a, r, s)
        }
        state.updateAll(loaded.first, loaded.second, loaded.third)
    }
    LaunchedEffect(state.toast) {
        if (state.toast != null) {
            delay(1800)
            state.clearToast()
        }
    }
    LaunchedEffect(state.playingSound, state.playingStamp) {
        if (state.playingSound >= 0) {
            val dur = state.playingDuration.coerceAtLeast(200)
            var elapsed = 0
            while (elapsed < dur && state.playingSound >= 0) {
                delay(40)
                elapsed += 40
                state.advancePlaying((elapsed / dur.toFloat()).coerceAtMost(1f))
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(500)
        state.sound.play(0)
    }
    // Animazione di accensione: prima si caricano lista e copertine delle prime carte, poi entrano
    LaunchedEffect(state.splashActive) {
        if (!state.splashActive) return@LaunchedEffect
        withTimeoutOrNull(5000) {
            snapshotFlow { state.loadedOnce }.first { it }
            val firstCards = listOf(0, 1).flatMap { state.visibleFor(it).take(14) }
            withContext(Dispatchers.Default) {
                firstCards.map { e -> async { repo.loadIcon(e) } }.awaitAll()
            }
        }
        state.splashReady = true
    }

    // Controllo automatico degli aggiornamenti all'avvio (silenzioso se non c'è nulla di nuovo)
    LaunchedEffect(Unit) {
        delay(3000)
        state.checkForUpdates(true)
    }
    var lastToast by remember { mutableStateOf("") }
    state.toast?.let { lastToast = it }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(theme.top, theme.mid, theme.glow)))
        // Nessun padding laterale: sfondo, aloni, velo dei pannelli e barra in basso
        // coprono tutta la larghezza (anche sotto il notch), come nell'app di riferimento.
    ) {
        val screenW = maxWidth
        val u: Dp = maxHeight // tutte le misure sono frazioni dell'altezza schermo
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()

        CompositionLocalProvider(LocalNavScheme provides state.navButtons) {
            // Aloni di sfondo
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(theme.glowA.copy(alpha = 0.47f), Color(0x00000000)),
                            center = Offset(wPx * 0.82f, hPx * 0.42f),
                            radius = hPx * 1.25f,
                        )
                    )
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(theme.glowB.copy(alpha = 0.2f), Color(0x00000000)),
                            center = Offset(wPx * 0.2f, hPx * 0.95f),
                            radius = hPx * 0.9f,
                        )
                    )
            )

            // Corpo: dissolvenza tra una scheda e l'altra (come nell'app di riferimento)
            AnimatedContent(
                targetState = state.tab,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(260, delayMillis = 120, easing = FastOutSlowInEasing)) +
                        scaleIn(tween(300, delayMillis = 120, easing = FastOutSlowInEasing), initialScale = 0.985f) +
                        slideInHorizontally(tween(300, delayMillis = 120, easing = FastOutSlowInEasing)) { dir * it / 30 }) togetherWith
                        fadeOut(tween(120)) using SizeTransform(clip = false) { _, _ -> snap() }
                },
                label = "body",
            ) { tab ->
                if (tab == LauncherState.TAB_SETTINGS) SettingsGrid(state, u, screenW)
                else CollectionBody(state, u, screenW, tab)
            }

            if (state.statusBarMode == 2) {
                Box(Modifier.graphicsLayer { alpha = state.splashChrome }) { StatusBar(u, state.clock24, state.batteryPct) }
            }
            TabPill(
                state, u,
                Modifier.align(Alignment.TopCenter).padding(top = u * 0.056f).graphicsLayer { alpha = state.splashChrome },
            )
            BaseFooter(state, u, Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = state.splashChrome })
            PanelHost(state, u, screenW)

            AnimatedVisibility(
                visible = state.toast != null,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(160)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 },
                exit = fadeOut(tween(200)),
            ) { ToastBox(lastToast, u) }

            if (state.splashActive) PowerOnSplash(state, screenW, u, theme.glowA)
        }
    }
}

// ---------------------------------------------------------------- testo

@Composable
internal fun Px(
    text: String,
    size: TextUnit,
    color: Color = TextMain,
    maxLines: Int = 1,
    align: TextAlign = TextAlign.Start,
    letterSpacing: TextUnit = 0.sp,
    bold: Boolean = false,
    modifier: Modifier = Modifier,
    lineHeightMult: Float = 1.35f,
) {
    BasicText(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            color = color,
            fontFamily = PixelFamily,
            fontSize = size,
            letterSpacing = letterSpacing,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            lineHeight = size * lineHeightMult,
            textAlign = align,
        ),
    )
}

// ---------------------------------------------------------------- status bar

@Composable
internal fun StatusBar(u: Dp, clock24: Boolean, showPct: Boolean) {
    var clock by remember { mutableStateOf("") }
    var wifi by remember { mutableStateOf(true) }
    var bt by remember { mutableStateOf(false) }
    var air by remember { mutableStateOf(false) }
    val cr = LocalContext.current.contentResolver
    LaunchedEffect(clock24) {
        val fmt = SimpleDateFormat(if (clock24) "HH:mm" else "h:mm a", Locale.getDefault())
        while (true) {
            clock = fmt.format(Date())
            wifi = try { Settings.Global.getInt(cr, "wifi_on", 1) != 0 } catch (e: Exception) { true }
            bt = try { Settings.Global.getInt(cr, "bluetooth_on", 0) != 0 } catch (e: Exception) { false }
            air = try { Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) != 0 } catch (e: Exception) { false }
            delay(1000)
        }
    }
    val level = rememberBatteryLevel()

    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = u * 0.05f, end = u * 0.05f, top = u * 0.02f)
            .height(u * 0.05f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Px(clock, sp(u * 0.04f), Ice, letterSpacing = 1.sp)
        Spacer(Modifier.weight(1f))
        Row(
            horizontalArrangement = Arrangement.spacedBy(u * 0.018f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(u * 0.04f).alpha(if (bt) 1f else 0.25f)) { BluetoothGlyph() }
            Box(Modifier.size(u * 0.045f).alpha(if (wifi && !air) 1f else 0.25f)) { WifiGlyph() }
            if (showPct && level >= 0) Px("$level%", sp(u * 0.032f), Ice)
            Box(Modifier.size(u * 0.062f)) { BatteryGlyph(level) }
        }
    }
}

@Composable
internal fun WifiGlyph() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.9f
        for (i in 0..2) {
            val r = h * (0.3f + 0.27f * i)
            drawArc(
                color = Ice,
                startAngle = -135f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(w * 0.13f),
            )
        }
        drawCircle(Ice, w * 0.07f, Offset(cx, cy - h * 0.02f))
    }
}

internal val Ice = Color(0xFFDCE3F5)

@Composable
internal fun rememberBatteryLevel(): Int {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(-1) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                val l = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val s = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                if (l >= 0 && s > 0) level = (l * 100 / s)
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return level
}

@Composable
internal fun BluetoothGlyph() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.05f)
            lineTo(w * 0.5f, h * 0.95f)
            moveTo(w * 0.5f, h * 0.05f)
            lineTo(w * 0.84f, h * 0.32f)
            lineTo(w * 0.18f, h * 0.72f)
            moveTo(w * 0.5f, h * 0.95f)
            lineTo(w * 0.84f, h * 0.68f)
            lineTo(w * 0.18f, h * 0.28f)
        }
        drawPath(path, Ice, style = Stroke(w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Icona "segnale" come nel riferimento: triangolo pieno con tacche. */
@Composable
internal fun SignalGlyph() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.92f, h * 0.86f)
            lineTo(w * 0.08f, h * 0.86f)
            close()
        }
        drawPath(path, Ice, style = Stroke(w * 0.1f, join = StrokeJoin.Round))
    }
}

@Composable
internal fun VolumeGlyph() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val body = Path().apply {
            moveTo(w * 0.04f, h * 0.34f)
            lineTo(w * 0.28f, h * 0.34f)
            lineTo(w * 0.5f, h * 0.1f)
            lineTo(w * 0.5f, h * 0.9f)
            lineTo(w * 0.28f, h * 0.66f)
            lineTo(w * 0.04f, h * 0.66f)
            close()
        }
        drawPath(body, Ice)
        val center = Offset(w * 0.52f, h * 0.5f)
        for (i in 0..1) {
            val r = w * (0.16f + 0.14f * i)
            drawArc(
                color = Ice,
                startAngle = -52f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(w * 0.09f, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
internal fun BatteryGlyph(level: Int) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val bodyW = w * 0.86f
        val bodyH = h * 0.5f
        val top = (h - bodyH) / 2f
        val stroke = w * 0.07f
        drawRoundRect(
            color = Ice,
            topLeft = Offset(0f, top),
            size = Size(bodyW, bodyH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.09f),
            style = Stroke(stroke),
        )
        drawRoundRect(
            color = Ice,
            topLeft = Offset(bodyW + w * 0.02f, h * 0.34f),
            size = Size(w * 0.1f, h * 0.3f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.03f),
        )
        val ratio = if (level < 0) 0.7f else (level / 100f).coerceIn(0.05f, 1f)
        drawRoundRect(
            color = Ice,
            topLeft = Offset(stroke + w * 0.04f, top + stroke + h * 0.02f),
            size = Size((bodyW - stroke * 2f - w * 0.08f) * ratio, bodyH - stroke * 2f - h * 0.04f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.04f),
        )
    }
}

// ---------------------------------------------------------------- barra schede

@Composable
internal fun TabPill(state: LauncherState, u: Dp, modifier: Modifier = Modifier) {
    val pill = RoundedCornerShape(50)
    Row(
        modifier
            .clip(pill)
            .background(Color(0xE6050A2A))
            .border(1.5.dp, Color(0xFF1C2754), pill)
            .padding(horizontal = u * 0.037f, vertical = u * 0.021f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShoulderChip("L1", u)
        Spacer(Modifier.width(u * 0.046f))
        state.tabNames.forEachIndexed { i, name ->
            TabItem(name, i == state.tab, u) { state.goToTab(i) }
            if (i < state.tabNames.lastIndex) Spacer(Modifier.width(u * 0.055f))
        }
        Spacer(Modifier.width(u * 0.046f))
        ShoulderChip("R1", u)
    }
}

@Composable
internal fun TabItem(name: String, active: Boolean, u: Dp, onTap: () -> Unit) {
    val t by animateFloatAsState(if (active) 1f else 0f, tween(240, easing = FastOutSlowInEasing), label = "tab")
    Column(
        Modifier.pointerInput(Unit) { detectTapGestures { onTap() } },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(u * 0.057f), contentAlignment = Alignment.Center) {
            Px(
                name,
                sp(u * (0.032f + 0.013f * t)),
                colorLerp(TextDim, TextMain, t),
                letterSpacing = 1.sp,
                bold = t > 0.5f,
            )
        }
        Spacer(Modifier.height(u * 0.01f))
        Box(
            Modifier
                .height(u * 0.015f)
                .width(u * 0.081f * t)
                .clip(RoundedCornerShape(50))
                .background(Cyan)
        )
    }
}

@Composable
internal fun ShoulderChip(label: String, u: Dp) {
    val r = RoundedCornerShape(u * 0.016f)
    Box(
        Modifier
            .width(u * 0.098f)
            .height(u * 0.054f)
            .clip(r)
            .border(1.5.dp, Color(0xFF55608F), r)
            .background(Color(0x33101834)),
        contentAlignment = Alignment.Center,
    ) {
        Px(shoulderLabel(LocalNavScheme.current, label), sp(u * 0.032f), Color(0xFFC3CCEA))
    }
}

// ---------------------------------------------------------------- raccolta

/**
 * Geometria delle carte in pixel, funzione di UNA sola posizione animata (`pos`, frazionaria).
 * Niente LazyRow e niente larghezze animate nel layout: le carte hanno dimensione fissa e si
 * muovono solo con graphicsLayer (traslazione + scala), quindi scorrimento e allargamento della
 * carta selezionata non si contrastano più (era questa la causa della vibrazione).
 */
/** Secondo dell'animazione in cui il carosello inizia a scorrere verso l'ultima selezione (insieme all'entrata delle carte). */
internal const val INTRO_SCROLL_AT = 3.1f

internal class CardGeo(val u: Float, val cs: Float) {
    val wn = u * 0.246f * cs
    val ws = u * 0.352f * cs
    val gap = u * 0.02f
    val anchor = u * 0.139f
    val topSel = u * 0.330f
    val topUn = u * 0.4315f
    val hs = ws * 1.52f
    val reflGap = u * 0.006f
    val reflH = hs * 0.3f
    val boxH = hs + reflGap + reflH

    fun weight(i: Int, pos: Float): Float = (1f - abs(i - pos)).coerceIn(0f, 1f)

    private fun sAt(i: Int, pos: Float): Float {
        val f = floor(pos).toInt()
        val fr = pos - f
        val cum = (if (i > f) 1f - fr else 0f) + (if (i > f + 1) fr else 0f)
        return i * (wn + gap) + (ws - wn) * cum
    }

    private fun sPos(pos: Float): Float {
        val f = floor(pos).toInt()
        val fr = pos - f
        return f * (wn + gap) + fr * (wn + gap + (ws - wn) * (1f - fr))
    }

    fun x(i: Int, pos: Float): Float = anchor + sAt(i, pos) - sPos(pos)
    fun scale(i: Int, pos: Float): Float = (wn + (ws - wn) * weight(i, pos)) / ws
    fun top(i: Int, pos: Float): Float = topUn + (topSel - topUn) * weight(i, pos)
}

@Composable
internal fun CollectionBody(state: LauncherState, u: Dp, screenW: Dp, tab: Int) {
    val items = state.visibleFor(tab)
    val active = state.tab == tab
    // Durante l'uscita dalla scheda il corpo vecchio non deve rincorrere la nuova selezione
    var held by remember { mutableIntStateOf(state.selected) }
    SideEffect { if (active && held != state.selected) held = state.selected }
    val sel = (if (active) state.selected else held).coerceIn(0, (items.size - 1).coerceAtLeast(0))

    val density = LocalDensity.current
    val wScreenPx = with(density) { screenW.toPx() }
    val cs = when (state.cardSize) {
        0 -> 0.88f
        2 -> 1.12f
        else -> 1f
    }
    val geo = remember(u, cs) { CardGeo(with(density) { u.toPx() }, cs) }
    // Con l'animazione di accensione il carosello parte dalla prima carta (entrano tutte),
    // poi scorre fino all'ultima selezione ricordata.
    val pos = remember { Animatable(if (state.splashActive) 0f else sel.toFloat()) }
    var intro by remember { mutableStateOf(false) }
    val selNow by rememberUpdatedState(sel)
    LaunchedEffect(state.splashRun) {
        if (!state.splashActive) return@LaunchedEffect
        intro = true
        try {
            // Aspetta che la lista sia pronta, poi parte da 2 carte prima di quella ricordata:
            // il carosello fa passare al massimo 3 carte (l'ultima è quella selezionata)
            snapshotFlow { !state.splashActive || state.splashReady }.first { it }
            val target = selNow.coerceAtLeast(0)
            val start = (target - 2).coerceAtLeast(0)
            pos.snapTo(start.toFloat())
            snapshotFlow { !state.splashActive || state.splashClock >= INTRO_SCROLL_AT }.first { it }
            if (!state.splashActive || target == start) {
                pos.snapTo(target.toFloat())
            } else {
                // un unico movimento continuo: parte subito e rallenta fino a fermarsi sulla carta ricordata
                val ms = 800 + 130 * (target - start)
                pos.animateTo(target.toFloat(), tween(ms, easing = LinearOutSlowInEasing))
            }
        } finally {
            intro = false
        }
    }
    LaunchedEffect(sel, items.size, intro) {
        if (state.splashActive || intro) return@LaunchedEffect
        val target = sel.toFloat()
        if (pos.value > (items.size - 1).coerceAtLeast(0)) pos.snapTo(target)
        pos.animateTo(target, spring(dampingRatio = 1f, stiffness = 520f))
    }
    val count = remember(u, screenW, cs) {
        ceil((screenW.value - u.value * 0.139f) / (u.value * 0.2f * cs)).toInt() + 3
    }
    val firstIndex by remember { derivedStateOf { (floor(pos.value).toInt() - 1).coerceAtLeast(0) } }

    val itemsNow by rememberUpdatedState(items)
    val hitFn: (Offset) -> Int = { off ->
        var found = -1
        val n = itemsNow.size
        val ps = pos.value
        val f = floor(ps).toInt()
        val from = (f - 2).coerceAtLeast(0)
        val to = (f + count).coerceAtMost(n - 1)
        for (i in from..to) {
            val s = geo.scale(i, ps)
            val x = geo.x(i, ps)
            val y = geo.top(i, ps)
            if (off.x >= x && off.x <= x + geo.ws * s && off.y >= y && off.y <= y + geo.hs * s) found = i
        }
        found
    }
    val hit by rememberUpdatedState(hitFn)

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(geo) {
                // Scorrimento touch: trascinando a sinistra/destra la selezione avanza/torna indietro
                var acc = 0f
                val step = geo.wn * 0.55f
                detectHorizontalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = { acc = 0f },
                    onDragCancel = { acc = 0f },
                ) { change, dx ->
                    change.consume()
                    if (state.tab != tab) return@detectHorizontalDragGestures
                    acc += dx
                    while (acc <= -step) { state.move(1); acc += step }
                    while (acc >= step) { state.move(-1); acc -= step }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { off ->
                        val i = hit(off)
                        if (state.tab == tab && i >= 0) {
                            if (i == state.selected) state.launchAt(i) else state.select(i)
                        }
                    },
                    onLongPress = { off ->
                        val i = hit(off)
                        if (state.tab == tab && i >= 0) itemsNow.getOrNull(i)?.let { state.toggleFavoriteId(it.id) }
                    },
                )
            }
    ) {
        if (state.showTitle && items.isNotEmpty()) {
            Box(Modifier.graphicsLayer { alpha = state.splashChrome }) {
                val shown = if (intro) pos.value.roundToInt().coerceIn(0, (items.size - 1).coerceAtLeast(0)) else sel
                CollectionTitle(shown, items.getOrNull(shown)?.label.orEmpty(), u, screenW)
            }
        }
        if (tab == 1 && state.foldersEnabled && state.folders.size > 1) {
            FolderChips(state, u, Modifier.align(Alignment.TopEnd))
        }

        val last = (firstIndex + count).coerceAtMost(items.size - 1)
        for (i in firstIndex..last) {
            val e = items[i]
            key(e.id) {
                AppCard(
                    entry = e,
                    index = i,
                    pos = pos,
                    geo = geo,
                    repo = state.repo,
                    coverTick = state.coverTick,
                    favorite = tab != 0 && e.id in state.favorites,
                    reflections = state.reflections,
                    u = u,
                    // scostamento extra: le carte che sporgono a sinistra non devono restare visibili sul bordo destro
                    enterOffset = { state.cardEnter(i) * (wScreenPx + geo.ws * 2f) },
                )
            }
        }
        if (items.isEmpty()) {
            Px(
                if (tab == 0) "NESSUN PREFERITO\nTIENI PREMUTA UNA CARTA\nO PREMI Y IN RACCOLTA" else "NESSUNA APP",
                sp(u * 0.04f),
                TextDim,
                maxLines = 3,
                align = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

/** Titolo: scivola lateralmente nella direzione del movimento, senza ridimensionare il contenitore. */
@Composable
internal fun CollectionTitle(sel: Int, title: String, u: Dp, screenW: Dp) {
    val w = screenW * 0.6f
    AnimatedContent(
        targetState = sel to title,
        modifier = Modifier
            .padding(start = u * 0.135f, top = u * 0.206f)
            .height(u * 0.1f)
            .width(w),
        contentAlignment = Alignment.CenterStart,
        transitionSpec = {
            val dir = if (targetState.first >= initialState.first) 1 else -1
            (fadeIn(tween(200, delayMillis = 70)) +
                slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { dir * it / 12 }) togetherWith
                (fadeOut(tween(110)) +
                    slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -dir * it / 12 }) using
                SizeTransform(clip = false) { _, _ -> snap() }
        },
        label = "title",
    ) { pair ->
        Px(pair.second, sp(u * 0.062f), TextMain, bold = true, modifier = Modifier.width(w))
    }
}

@Composable
internal fun FolderChips(state: LauncherState, u: Dp, modifier: Modifier = Modifier) {
    val list = state.folders
    val n = list.size
    val start = (state.folderIndex - 2).coerceIn(0, (n - 5).coerceAtLeast(0))
    val end = (start + 5).coerceAtMost(n)
    Row(
        modifier.padding(top = u * 0.212f, end = u * 0.06f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(u * 0.012f),
    ) {
        ShoulderChip("L2", u)
        Px(if (start > 0) "‹" else " ", sp(u * 0.034f), TextDim)
        for (i in start until end) {
            val f = list[i]
            val on = i == state.folderIndex
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) Cyan else Color(0x66101834))
                    .pointerInput(i) { detectTapGestures { state.setFolder(i) } }
                    .padding(horizontal = u * 0.02f, vertical = u * 0.008f),
            ) {
                Px(f.label, sp(u * 0.026f), if (on) Color(0xFF04101E) else TextMain, bold = on)
            }
        }
        Px(if (end < n) "›" else " ", sp(u * 0.034f), TextDim)
        ShoulderChip("R2", u)
    }
}

@Composable
internal fun AppCard(
    entry: AppEntry,
    index: Int,
    pos: Animatable<Float, AnimationVector1D>,
    geo: CardGeo,
    repo: AppRepository,
    coverTick: Int,
    favorite: Boolean,
    reflections: Boolean,
    u: Dp,
    enterOffset: () -> Float = { 0f },
) {
    val density = LocalDensity.current
    val icon by produceState<AppIcon?>(null, entry.id, coverTick) {
        value = withContext(Dispatchers.Default) { repo.loadIcon(entry) }
    }
    val iconAlpha by animateFloatAsState(if (icon != null) 1f else 0f, tween(200), label = "iconA")
    // 0 = non selezionata, 1 = selezionata: cambia solo per le (al massimo) due carte coinvolte
    val p by remember(index, pos, geo) { derivedStateOf { geo.weight(index, pos.value) } }

    val wDp = with(density) { geo.ws.toDp() }
    val hDp = with(density) { geo.hs.toDp() }
    val boxH = with(density) { geo.boxH.toDp() }
    val reflGap = with(density) { geo.reflGap.toDp() }
    val shape = RoundedCornerShape(u * 0.024f)
    val cornerPx = geo.u * 0.024f
    val glowR = geo.u * 0.05f
    val ratio = geo.wn / geo.ws

    Box(
        Modifier
            .size(wDp, boxH)
            .graphicsLayer {
                val ps = pos.value
                val s = geo.scale(index, ps)
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = geo.x(index, ps) + enterOffset()
                translationY = geo.top(index, ps)
                scaleX = s
                scaleY = s
            }
    ) {
        Box(
            Modifier
                .size(wDp, hDp)
                .cardGlow({ p }, glowR, cornerPx)
                .clip(shape)
        ) {
            CardFace(entry, icon, u, iconAlpha)
            if (favorite) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(u * 0.012f)
                        .size(u * 0.05f)
                        .clip(CircleShape)
                        .background(Color(0xCC000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Px("★", sp(u * 0.03f), Yellow)
                }
            }
        }
        // Bordo: spessore e colore seguono la selezione
        Box(
            Modifier
                .size(wDp, hDp)
                .drawBehind {
                    val pv = p
                    val s = ratio + (1f - ratio) * pv
                    val bw = geo.u * (0.002f + 0.0075f * pv) / s
                    drawRoundRect(
                        color = colorLerp(Color(0x22FFFFFF), Color.White, pv),
                        topLeft = Offset(bw / 2f, bw / 2f),
                        size = Size(size.width - bw, size.height - bw),
                        cornerRadius = CornerRadius(cornerPx),
                        style = Stroke(bw),
                    )
                }
        )
        if (reflections) {
            Reflection(
                entry, icon, iconAlpha, u, hDp,
                with(density) { geo.reflH.toDp() },
                { p },
                Modifier.offset(y = hDp + reflGap).width(wDp),
            )
        }
    }
}

/** Alone morbido attorno a un rettangolo arrotondato (indipendente dalla versione di Android). */
internal fun Modifier.softGlow(color: Color, radius: Dp, corner: Dp, strength: Float): Modifier =
    drawBehind {
        if (strength <= 0.01f) return@drawBehind
        val r = radius.toPx()
        val cr = corner.toPx()
        val steps = 9
        for (i in 1..steps) {
            val f = i / steps.toFloat()
            val grow = r * f
            drawRoundRect(
                color = color.copy(alpha = strength * (1f - f) * (1f - f) * 0.34f),
                topLeft = Offset(-grow, -grow),
                size = Size(size.width + grow * 2f, size.height + grow * 2f),
                cornerRadius = CornerRadius(cr + grow),
            )
        }
    }

/** Come softGlow, ma l'intensità viene letta nella fase di disegno (nessuna ricomposizione). */
internal fun Modifier.cardGlow(strength: () -> Float, radiusPx: Float, cornerPx: Float): Modifier =
    drawBehind {
        val st = strength()
        if (st <= 0.01f) return@drawBehind
        val steps = 9
        for (i in 1..steps) {
            val f = i / steps.toFloat()
            val grow = radiusPx * f
            drawRoundRect(
                color = Color.White.copy(alpha = st * (1f - f) * (1f - f) * 0.34f),
                topLeft = Offset(-grow, -grow),
                size = Size(size.width + grow * 2f, size.height + grow * 2f),
                cornerRadius = CornerRadius(cornerPx + grow),
            )
        }
    }

@Composable
internal fun Reflection(
    app: AppEntry,
    icon: AppIcon?,
    iconAlpha: Float,
    u: Dp,
    cardH: Dp,
    reflH: Dp,
    p: () -> Float,
    modifier: Modifier,
) {
    Box(
        modifier
            .height(reflH)
            .graphicsLayer { clip = true; alpha = 0.28f + 0.17f * p() }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black,
                        0.35f to Color.Black.copy(alpha = 0.45f),
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
    ) {
        // Specchio verticale attorno al centro: in alto compare il fondo della carta
        Box(
            Modifier
                .fillMaxWidth()
                .height(cardH)
                .graphicsLayer { scaleY = -1f }
        ) {
            CardFace(app, icon, u, iconAlpha)
        }
    }
}

internal fun entryColor(e: AppEntry): Color {
    val key = if (e.platform.isNotEmpty()) e.platform else e.label
    val hue = (key.hashCode() and 0xffff) % 360
    return Color.hsv(hue.toFloat(), 0.5f, 0.45f)
}

@Composable
internal fun CardFace(app: AppEntry, icon: AppIcon?, u: Dp, iconAlpha: Float = 1f) {
    val base = icon?.color ?: entryColor(app)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(base, base.copy(alpha = 0.92f), Color(0xFF0A1038)))),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon.image,
                contentDescription = app.label,
                contentScale = if (icon.custom) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = iconAlpha },
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Px(app.label.take(1).uppercase(), sp(u * 0.1f), TextMain)
                if (app.platform.isNotEmpty()) {
                    Px(app.platform, sp(u * 0.03f), TextDim, align = TextAlign.Center, maxLines = 2)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- footer

@Composable
internal fun BaseFooter(state: LauncherState, u: Dp, modifier: Modifier = Modifier) {
    val settings = state.tab == LauncherState.TAB_SETTINGS
    val barAlpha by animateFloatAsState(if (settings) 1f else 0f, tween(260), label = "footBar")
    val side = u * 0.083f
    val hintsAlpha by animateFloatAsState(if (state.panel == DeckPanel.NONE) 1f else 0f, tween(180), label = "hintsAlpha")

    Box(modifier.fillMaxWidth().height(u * 0.2f)) {
        // Sfumatura scura (Preferiti / Raccolta)
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - barAlpha }
                .background(Brush.verticalGradient(listOf(Color(0x00000000), Color(0xCC02030F))))
        )
        // Barra piena (Accessori)
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(u * 0.139f)
                .graphicsLayer { alpha = barAlpha }
                .background(Brush.verticalGradient(listOf(Color(0xE60B1550), Color(0xF2070C3C))))
        )
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(u * 0.139f)
                .padding(horizontal = side),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .graphicsLayer { alpha = if (state.splashActive) 0f else 1f }
                    .onGloballyPositioned { state.signaturePos = it.positionInRoot() }
            ) { Signature(u) }
            Spacer(Modifier.weight(1f))
            AnimatedContent(
                targetState = settings,
                modifier = Modifier.graphicsLayer { alpha = hintsAlpha },
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                label = "hints",
            ) { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HintKey({ DpadGlyph(u * 0.055f) }, null, u)
                    HintLabel("NAVIGA", u)
                    if (s) {
                        Spacer(Modifier.width(u * 0.048f))
                        HintKey(null, "A", u, light = true)
                        HintLabel("SELEZIONE", u)
                    } else {
                        Spacer(Modifier.width(u * 0.03f))
                        HintPill("X", "OPZIONI", u) { state.openOptions() }
                        Spacer(Modifier.width(u * 0.019f))
                        HintPill("Y", "PREFERITI", u) { state.toggleFavoriteCurrent() }
                        Spacer(Modifier.width(u * 0.019f))
                        HintPill("A", "GIOCA", u) { state.launchSelected() }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Signature(u: Dp) {
    Px("BIXIDECK", sp(u * 0.036f), Color(0xFF7C8AE0), letterSpacing = 1.sp, bold = true)
}

@Composable
internal fun HintKey(
    glyph: (@Composable () -> Unit)?,
    letter: String?,
    u: Dp,
    light: Boolean = false,
    diameter: Dp = u * 0.07f,
) {
    if (glyph != null) {
        Box(Modifier.size(diameter), contentAlignment = Alignment.Center) { glyph() }
    } else {
        Box(
            Modifier
                .size(diameter)
                .clip(CircleShape)
                .background(if (light) Color(0xFF56619A) else Color(0xFF4A5170)),
            contentAlignment = Alignment.Center,
        ) {
            val scheme = LocalNavScheme.current
            val raw = letter.orEmpty()
            val label = if (raw == "A" || raw == "B" || raw == "X" || raw == "Y") faceLabel(scheme, raw) else shoulderLabel(scheme, raw)
            if (label.startsWith("#")) {
                DotsGlyph(label.removePrefix("#"), diameter * 0.62f)
            } else {
                Px(label, sp(diameter * 0.52f), Color(0xFFE6EAFA), bold = true)
            }
        }
    }
    Spacer(Modifier.width(u * 0.016f))
}

/** Quattro puntini a losanga: si accende quello del tasto indicato (stile "pallini"). */
@Composable
internal fun DotsGlyph(which: String, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val r = w * 0.13f
        fun dot(x: Float, y: Float, key: String) {
            drawCircle(if (key == which) Color.White else Color(0x669AA4C4), r, Offset(w * x, w * y))
        }
        dot(0.5f, 0.15f, "Y")
        dot(0.15f, 0.5f, "X")
        dot(0.85f, 0.5f, "B")
        dot(0.5f, 0.85f, "A")
    }
}

@Composable
internal fun HintPill(letter: String, label: String, u: Dp, onTap: (() -> Unit)? = null) {
    Row(
        Modifier
            .height(u * 0.104f)
            .clip(RoundedCornerShape(50))
            .background(Color(0x990F1A48))
            .then(if (onTap != null) Modifier.pointerInput(Unit) { detectTapGestures { onTap() } } else Modifier)
            .padding(start = u * 0.02f, end = u * 0.033f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HintKey(null, letter, u, diameter = u * 0.063f)
        Px(label, sp(u * 0.028f), Color(0xFFE3E8F8), letterSpacing = 1.sp, bold = true)
    }
}

@Composable
internal fun HintLabel(text: String, u: Dp) {
    Px(text, sp(u * 0.028f), Color(0xFFE3E8F8), letterSpacing = 1.sp, bold = true)
}

@Composable
internal fun DpadGlyph(size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val arm = w * 0.3f
        val color = Color(0xFFD7DDEE)
        drawRoundRect(color, Offset(w * 0.35f, 0f), Size(arm, h), androidx.compose.ui.geometry.CornerRadius(w * 0.08f))
        drawRoundRect(color, Offset(0f, h * 0.35f), Size(w, arm), androidx.compose.ui.geometry.CornerRadius(w * 0.08f))
    }
}

// ---------------------------------------------------------------- griglia impostazioni

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun SettingsGrid(state: LauncherState, u: Dp, screenW: Dp) {
    val rowStates = remember(state.sections) { state.sections.map { LazyListState() } }

    // Le tile partono sempre dopo il foro della fotocamera (bordo sinistro in landscape)
    val cutLeft = WindowInsets.displayCutout.asPaddingValues().calculateLeftPadding(LayoutDirection.Ltr)
    val tileStart = maxOf(u * 0.08f, cutLeft + u * 0.03f)
    val titleStart = maxOf(u * 0.056f, cutLeft + u * 0.01f)

    // Scorrimento verticale: la sezione col fuoco si ancora sotto la barra delle schede;
    // l'ultima riga si ferma sopra la barra in basso (niente spazio vuoto in fondo).
    val density = LocalDensity.current
    val rowPx = with(density) { (u * 0.532f).toPx() }
    val topPx = with(density) { (u * 0.1855f).toPx() }
    val bottomPx = with(density) { (u * 0.139f).toPx() }
    val viewPx = with(density) { u.toPx() }
    val maxScrollPx = (topPx + rowPx * state.sections.size + bottomPx - viewPx).coerceAtLeast(0f)
    val targetScroll = (rowPx * state.gridRow).coerceAtMost(maxScrollPx)
    val scrollPx by animateFloatAsState(targetScroll, tween(320, easing = FastOutSlowInEasing), label = "gridScroll")
    // Scorrimento orizzontale: la tile col fuoco (ingrandita) deve vedersi sempre per intero
    LaunchedEffect(state.gridRow, state.gridCol) {
        val rs = rowStates.getOrNull(state.gridRow) ?: return@LaunchedEffect
        val col = state.gridCol
        if (col == 0) {
            rs.animateScrollToItem(0)
            return@LaunchedEffect
        }
        val tilePx = with(density) { (u * 0.252f).toPx() }
        val pitch = tilePx + with(density) { (u * 0.07f).toPx() }
        val startPad = with(density) { tileStart.toPx() }
        val margin = with(density) { (u * 0.04f).toPx() }
        val viewW = with(density) { screenW.toPx() }
        val scroll = rs.firstVisibleItemIndex * pitch + rs.firstVisibleItemScrollOffset
        val left = startPad + col * pitch - scroll
        val right = left + tilePx
        when {
            left < margin -> rs.animateScrollBy(left - margin)
            right > viewW - margin -> rs.animateScrollBy(right - (viewW - margin))
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var acc = 0f
                val step = rowPx * 0.3f
                detectVerticalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = { acc = 0f },
                    onDragCancel = { acc = 0f },
                ) { _, dy ->
                    acc += dy
                    // più il gesto è lungo/veloce, più righe scorrono
                    while (acc <= -step) { state.stepGridRow(1); acc += step }
                    while (acc >= step) { state.stepGridRow(-1); acc -= step }
                }
            }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .offset { IntOffset(0, (topPx - scrollPx).roundToInt()) }
        ) {
            state.sections.forEachIndexed { row, section ->
                Column(Modifier.fillMaxWidth().height(u * 0.532f)) {
                    Box(
                        Modifier.height(u * 0.073f).padding(start = titleStart),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Px(section.title, sp(u * 0.05f), TextMain, bold = true, letterSpacing = 0.5.sp)
                    }
                    LazyRow(
                        state = rowStates[row],
                        flingBehavior = rememberSnapFlingBehavior(rowStates[row]),
                        modifier = Modifier.height(u * 0.431f),
                        contentPadding = PaddingValues(
                            start = tileStart,
                            end = u * 0.08f,
                            top = u * 0.055f,
                            bottom = u * 0.041f,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(u * 0.07f),
                        verticalAlignment = Alignment.Top,
                    ) {
                        itemsIndexed(section.tiles) { col, tile ->
                            TileView(
                                tile = tile,
                                u = u,
                                focused = row == state.gridRow && col == state.gridCol,
                                onTap = {
                                    state.setGridFocus(row, col)
                                    state.openFocusedTile()
                                },
                            )
                        }
                    }
                    RowScrollBar(rowStates[row], section.tiles.size, u, screenW)
                }
            }
        }

        // barra di scorrimento verticale
        val total = state.sections.size
        val trackH = u * 0.6f
        val thumbH = u * 0.19f
        val frac by animateFloatAsState(
            if (total <= 1) 0f else state.gridRow / (total - 1f),
            tween(320, easing = FastOutSlowInEasing),
            label = "vbar",
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = u * 0.2f, end = u * 0.004f)
                .width(u * 0.009f)
                .height(trackH)
        ) {
            Box(
                Modifier
                    .offset(y = (trackH - thumbH) * frac)
                    .fillMaxWidth()
                    .height(thumbH)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC9AA3C0))
            )
        }
    }
}

/** Barra sotto ogni riga: segue lo scorrimento orizzontale (come nell'app originale). */
@Composable
internal fun RowScrollBar(rs: LazyListState, cols: Int, u: Dp, screenW: Dp) {
    if (cols <= 5) {
        Spacer(Modifier.height(u * 0.009f))
        return
    }
    val thumbW = screenW * (3.4f / cols).coerceIn(0.2f, 0.6f)
    val frac by remember(rs, cols) {
        derivedStateOf {
            val first = rs.layoutInfo.visibleItemsInfo.firstOrNull()
            val idx = if (first == null) 0f else first.index + (-first.offset).toFloat() / first.size.coerceAtLeast(1)
            if (!rs.canScrollForward) 1f else (idx / (cols - 4).coerceAtLeast(1)).coerceIn(0f, 0.98f)
        }
    }
    Box(Modifier.fillMaxWidth().height(u * 0.009f)) {
        Box(
            Modifier
                .offset(x = u * 0.028f + (screenW - u * 0.056f - thumbW) * frac)
                .width(thumbW)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF6B7391))
        )
    }
}

@Composable
internal fun TileView(tile: SettingsTile, u: Dp, focused: Boolean, onTap: () -> Unit) {
    val scale by animateFloatAsState(
        if (focused) 1.18f else 1f,
        spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "tileScale",
    )
    val f by animateFloatAsState(if (focused) 1f else 0f, tween(170), label = "tileFocus")
    val w = u * 0.252f
    val h = u * 0.335f
    val iconSize = w * 0.75f
    val shape = RoundedCornerShape(u * 0.052f)

    Column(
        Modifier
            .width(w)
            .height(h)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .softGlow(Color.White, u * 0.022f, u * 0.052f, f * 0.7f)
            .border(
                dpLerp(u * 0.004f, u * 0.0065f, f),
                colorLerp(Color(0xFF6E7899), Color(0xFFB5BED8), f),
                shape,
            )
            .clip(shape)
            .background(colorLerp(Color(0xB0404C70), Color(0xD04D5A80), f))
            .pointerInput(tile.label) { detectTapGestures { onTap() } }
            .padding(top = u * 0.0315f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(u * 0.04f))
                .background(tileGradient(tile)),
            contentAlignment = Alignment.Center,
        ) {
            TileGlyph(tile.kind, Modifier.size(iconSize * 0.55f))
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = u * 0.01f),
            contentAlignment = Alignment.Center,
        ) {
            Px(
                tile.label,
                sp(u * 0.032f),
                TextMain,
                maxLines = 2,
                align = TextAlign.Center,
                bold = true,
                letterSpacing = 0.5.sp,
                lineHeightMult = 1.15f,
            )
        }
    }
}

internal fun tileGradient(tile: SettingsTile): Brush {
    themeIdForTile(tile.kind)?.let { id ->
        val t = DeckThemes[id]
        return Brush.verticalGradient(listOf(t.glowA, t.mid, t.top))
    }
    return Brush.verticalGradient(listOf(Color(tile.color), Color(tile.color).copy(alpha = 0.82f)))
}

@Composable
internal fun TileGlyph(kind: TileKind, modifier: Modifier) {
    val tint = if (kind == TileKind.THEME_WHITE) Color(0xFF3A3A48) else Color.White
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        val s = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            TileKind.PREFERENCES -> {
                for (i in 0..2) {
                    val y = h * (0.2f + 0.3f * i)
                    drawLine(tint, Offset(w * 0.12f, y), Offset(w * 0.88f, y), stroke, StrokeCap.Round)
                    drawCircle(tint, w * 0.1f, Offset(w * (0.32f + 0.18f * i), y))
                }
            }
            TileKind.APPEARANCE -> {
                val gap = w * 0.08f
                val cell = (w - gap) / 2f
                drawRoundRect(tint, Offset(0f, 0f), Size(cell, cell), androidx.compose.ui.geometry.CornerRadius(w * 0.12f))
                drawRoundRect(tint, Offset(cell + gap, 0f), Size(cell, cell), androidx.compose.ui.geometry.CornerRadius(w * 0.12f))
                drawRoundRect(tint, Offset(0f, cell + gap), Size(cell, cell), androidx.compose.ui.geometry.CornerRadius(w * 0.12f))
                drawRoundRect(tint, Offset(cell + gap, cell + gap), Size(cell, cell), androidx.compose.ui.geometry.CornerRadius(w * 0.12f))
            }
            TileKind.SOUNDS -> {
                val body = Path().apply {
                    moveTo(w * 0.05f, h * 0.35f)
                    lineTo(w * 0.3f, h * 0.35f)
                    lineTo(w * 0.55f, h * 0.12f)
                    lineTo(w * 0.55f, h * 0.88f)
                    lineTo(w * 0.3f, h * 0.65f)
                    lineTo(w * 0.05f, h * 0.65f)
                    close()
                }
                drawPath(body, tint)
                for (i in 0..1) {
                    val r = w * (0.18f + 0.16f * i)
                    drawArc(
                        tint, -50f, 100f, false,
                        Offset(w * 0.55f - r, h * 0.5f - r), Size(r * 2f, r * 2f),
                        style = Stroke(w * 0.08f, cap = StrokeCap.Round),
                    )
                }
            }
            TileKind.RETRO_LOADER -> {
                drawRoundRect(tint, Offset(w * 0.08f, h * 0.12f), Size(w * 0.84f, h * 0.76f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f), style = Stroke(w * 0.09f))
                drawRoundRect(tint, Offset(w * 0.24f, h * 0.26f), Size(w * 0.5f, h * 0.3f), androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
                drawCircle(tint, w * 0.06f, Offset(w * 0.25f, h * 0.72f))
                drawCircle(tint, w * 0.06f, Offset(w * 0.75f, h * 0.72f))
            }
            TileKind.FOLDERS -> {
                val p = Path().apply {
                    moveTo(w * 0.08f, h * 0.28f)
                    lineTo(w * 0.42f, h * 0.28f)
                    lineTo(w * 0.5f, h * 0.4f)
                    lineTo(w * 0.92f, h * 0.4f)
                    lineTo(w * 0.92f, h * 0.82f)
                    lineTo(w * 0.08f, h * 0.82f)
                    close()
                }
                drawPath(p, tint)
            }
            TileKind.ARTWORK -> {
                drawRoundRect(tint, Offset(w * 0.06f, h * 0.1f), Size(w * 0.88f, h * 0.6f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f), style = Stroke(w * 0.08f))
                drawLine(tint, Offset(w * 0.5f, h * 0.82f), Offset(w * 0.5f, h * 0.56f), stroke, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.38f, h * 0.68f), Offset(w * 0.5f, h * 0.8f), stroke, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.62f, h * 0.68f), Offset(w * 0.5f, h * 0.8f), stroke, StrokeCap.Round)
            }
            TileKind.PLAY_PC -> {
                drawRoundRect(tint, Offset(w * 0.05f, h * 0.1f), Size(w * 0.9f, h * 0.66f), androidx.compose.ui.geometry.CornerRadius(w * 0.05f), style = Stroke(w * 0.08f))
                drawLine(tint, Offset(w * 0.5f, h * 0.76f), Offset(w * 0.5f, h * 0.92f), stroke, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.3f, h * 0.92f), Offset(w * 0.7f, h * 0.92f), stroke, StrokeCap.Round)
                drawLine(Color(0xFF2C4BFF), Offset(w * 0.42f, h * 0.24f), Offset(w * 0.42f, h * 0.62f), stroke, StrokeCap.Round)
            }
            TileKind.HIDDEN_GAMES -> {
                drawOval(tint, Offset(w * 0.06f, h * 0.26f), Size(w * 0.88f, h * 0.48f), style = Stroke(w * 0.085f))
                drawCircle(tint, w * 0.12f, Offset(w * 0.5f, h * 0.5f))
                drawLine(tint, Offset(w * 0.15f, h * 0.85f), Offset(w * 0.85f, h * 0.15f), stroke, StrokeCap.Round)
            }
            TileKind.ANALYZE_STORE -> {
                val p = Path().apply {
                    moveTo(w * 0.05f, h * 0.58f)
                    lineTo(w * 0.28f, h * 0.58f)
                    lineTo(w * 0.42f, h * 0.22f)
                    lineTo(w * 0.58f, h * 0.82f)
                    lineTo(w * 0.7f, h * 0.44f)
                    lineTo(w * 0.95f, h * 0.44f)
                }
                drawPath(p, tint, style = Stroke(w * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            TileKind.TOUCH_TESTER -> {
                drawCircle(tint, w * 0.16f, Offset(w * 0.62f, h * 0.3f), style = Stroke(w * 0.07f))
                drawCircle(tint, w * 0.3f, Offset(w * 0.45f, h * 0.52f), style = Stroke(w * 0.07f))
            }
            TileKind.GAMEPAD_TESTER -> {
                drawRoundRect(tint, Offset(w * 0.05f, h * 0.3f), Size(w * 0.9f, h * 0.42f), androidx.compose.ui.geometry.CornerRadius(w * 0.16f))
                drawRoundRect(Color(0xFF7A3BFF), Offset(w * 0.2f, h * 0.44f), Size(w * 0.18f, h * 0.14f), androidx.compose.ui.geometry.CornerRadius(w * 0.02f))
                drawCircle(Color(0xFF7A3BFF), w * 0.045f, Offset(w * 0.7f, h * 0.5f))
                drawCircle(Color(0xFF7A3BFF), w * 0.045f, Offset(w * 0.82f, h * 0.5f))
            }
            TileKind.BLUETOOTH -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    lineTo(w * 0.5f, h * 0.92f)
                    moveTo(w * 0.5f, h * 0.08f)
                    lineTo(w * 0.82f, h * 0.34f)
                    lineTo(w * 0.2f, h * 0.7f)
                    moveTo(w * 0.5f, h * 0.92f)
                    lineTo(w * 0.82f, h * 0.66f)
                    lineTo(w * 0.2f, h * 0.3f)
                }
                drawPath(p, tint, style = Stroke(w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            TileKind.SCREEN -> {
                drawRoundRect(tint, Offset(w * 0.05f, h * 0.16f), Size(w * 0.9f, h * 0.6f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f), style = Stroke(w * 0.1f))
                drawRoundRect(tint, Offset(w * 0.3f, h * 0.84f), Size(w * 0.4f, h * 0.08f), androidx.compose.ui.geometry.CornerRadius(w * 0.03f))
            }
            TileKind.SYSTEM_SETTINGS -> {
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45).toDouble())
                    val cx = w * 0.5f + (w * 0.42f * Math.cos(a)).toFloat()
                    val cy = h * 0.5f + (h * 0.42f * Math.sin(a)).toFloat()
                    drawRoundRect(tint, Offset(cx - w * 0.07f, cy - w * 0.07f), Size(w * 0.14f, w * 0.14f), androidx.compose.ui.geometry.CornerRadius(w * 0.03f))
                }
                drawCircle(tint, w * 0.26f, Offset(w * 0.5f, h * 0.5f))
                drawCircle(Color(0xFF1E2129), w * 0.1f, Offset(w * 0.5f, h * 0.5f))
            }
            TileKind.INFO -> {
                drawCircle(tint, w * 0.07f, Offset(w * 0.5f, h * 0.22f))
                drawRoundRect(tint, Offset(w * 0.42f, h * 0.4f), Size(w * 0.16f, h * 0.42f), androidx.compose.ui.geometry.CornerRadius(w * 0.03f))
            }
            else -> {
                // temi: rettangolo con gradiente
                drawRoundRect(tint.copy(alpha = 0.9f), Offset(w * 0.06f, h * 0.12f), Size(w * 0.88f, h * 0.76f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f), style = Stroke(w * 0.07f))
            }
        }
    }
}

// ---------------------------------------------------------------- pannelli

@Composable
internal fun PanelHost(state: LauncherState, u: Dp, screenW: Dp) {
    var lastPanel by remember { mutableStateOf(DeckPanel.NONE) }
    LaunchedEffect(state.panel) {
        if (state.panel != DeckPanel.NONE) lastPanel = state.panel
    }
    val shown = if (state.panel != DeckPanel.NONE) state.panel else lastPanel
    val open = state.panel != DeckPanel.NONE
    val progress by animateFloatAsState(
        if (open) 1f else 0f,
        tween(if (open) 330 else 240, easing = FastOutSlowInEasing),
        label = "panel",
    )
    if (shown == DeckPanel.NONE || progress <= 0.01f) return

    val pw = when (shown) {
        DeckPanel.TOUCH -> screenW
        DeckPanel.OPTIONS -> screenW * 0.34f
        else -> screenW * 0.815f
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f * progress))
                .pointerInput(Unit) { detectTapGestures { state.closePanel() } }
        )
        Box(
            Modifier
                .fillMaxHeight()
                .width(pw)
                .align(Alignment.CenterEnd)
                .offset(x = pw * (1f - progress))
                .background(
                    if (shown == DeckPanel.GAMEPAD || shown == DeckPanel.TOUCH) Brush.verticalGradient(listOf(Color(0xFF05060B), Color(0xFF05060B)))
                    else Brush.verticalGradient(listOf(Color(0xFF0D1676), Color(0xFF070C54)))
                )
                .border(1.dp, PanelLine)
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            when (shown) {
                DeckPanel.PREFERENCES -> PreferencesPanel(state, u, pw)
                DeckPanel.SOUNDS -> SoundsPanel(state, u, pw)
                DeckPanel.FOLDERS -> FoldersPanel(state, u, pw, screenW)
                DeckPanel.GAMEPAD -> GamepadPanel(state, u, pw)
                DeckPanel.INFO -> InfoPanel(state, u, pw)
                DeckPanel.COVERPICK -> CoverPickerPanel(state, u, pw)
                DeckPanel.TOUCH -> TouchPanel(state, u, pw)
                DeckPanel.OPTIONS, DeckPanel.APPEARANCE, DeckPanel.ANALYZE,
                DeckPanel.PLAYPC, DeckPanel.RETRO, DeckPanel.ARTWORK, DeckPanel.HIDDEN -> ListPanel(state, shown, u, pw)
                DeckPanel.NONE -> Unit
            }
        }
    }
}

@Composable
internal fun PanelFooter(
    state: LauncherState,
    u: Dp,
    pw: Dp,
    rightHints: @Composable () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(u * 0.139f)
            .background(Brush.verticalGradient(listOf(Color(0xE60A1352), Color(0xF2070D40)))),
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = pw * 0.05f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .height(u * 0.104f)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF2A3470))
                    .pointerInput(Unit) { detectTapGestures { state.closePanel() } }
                    .padding(start = u * 0.02f, end = u * 0.033f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HintKey(null, "B", u, diameter = u * 0.063f)
                Px("INDIETRO", sp(u * 0.026f), TextMain, letterSpacing = 1.sp, bold = true)
            }
            Spacer(Modifier.weight(1f))
            rightHints()
        }
    }
}

@Composable
internal fun NavHints(u: Dp) {
    HintKey({ DpadGlyph(u * 0.055f) }, null, u)
    HintLabel("NAVIGA", u)
    Spacer(Modifier.width(u * 0.048f))
    HintKey(null, "A", u, light = true)
    HintLabel("SELEZIONA", u)
}

// ---------------------------------------------------------------- preferenze

@Composable
internal fun PreferencesPanel(state: LauncherState, ru: Dp, pw: Dp) {
    val u = ru * 1.85f
    val scroll = rememberScrollState()
    val positions = remember { mutableStateMapOf<Int, Int>() }

    LaunchedEffect(state.prefFocus) {
        positions[state.prefFocus]?.let { y ->
            scroll.animateScrollTo((y - u.value * 0.25f).toInt().coerceAtLeast(0))
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(start = pw * 0.075f, end = pw * 0.06f, top = u * 0.07f, bottom = u * 0.1f)
        ) {
            val mark = { index: Int ->
                Modifier
                    .onGloballyPositioned { positions[index] = it.positionInParent().y.toInt() }
                    .fillMaxWidth()
                    .pointerInput(index) { detectTapGestures { state.tapPref(index) } }
            }

            SectionHeader("AGGIORNAMENTI", u)
            PrefRow(0, state.prefFocus, mark(0), u) {
                val label = when (state.updStatus) {
                    LauncherState.UPD_CHECKING -> "CONTROLLO IN CORSO..."
                    LauncherState.UPD_AVAILABLE -> "SCARICA E INSTALLA BUILD ${state.updInfo?.build ?: ""}"
                    LauncherState.UPD_DOWNLOADING -> "SCARICAMENTO ${(state.updProgress * 100).toInt()}%"
                    else -> "CERCA AGGIORNAMENTI"
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(u * 0.006f))
                        .background(Color(0xFF1B2160))
                        .border(1.dp, Color(0xFF33428F), RoundedCornerShape(u * 0.006f))
                        .padding(horizontal = u * 0.02f, vertical = u * 0.012f),
                ) { Px(label, sp(u * 0.02f), TextMain) }
            }
            val ver = "BUILD ${BuildConfig.BUILD_NUMBER} DEL ${BuildConfig.BUILD_DATE}"
            Note(
                when (state.updStatus) {
                    LauncherState.UPD_LATEST -> "SEI ALL'ULTIMA VERSIONE ($ver)."
                    LauncherState.UPD_ERROR -> "CONTROLLO NON RIUSCITO: VERIFICA LA CONNESSIONE A INTERNET."
                    LauncherState.UPD_AVAILABLE -> "VERSIONE INSTALLATA: $ver. ANDROID TI CHIEDERÀ DI CONFERMARE L'INSTALLAZIONE."
                    else -> "VERSIONE INSTALLATA: $ver."
                },
                u,
                pw * 0.82f,
            )

            Spacer(Modifier.height(u * 0.018f))
            SectionHeader("GENERALE", u)
            PrefRow(1, state.prefFocus, mark(1), u) {
                CheckRow(state.fullscreen, "MODALITÀ SCHERMO INTERO", u)
            }
            PrefRow(2, state.prefFocus, mark(2), u) {
                CheckRow(state.vibration, "VIBRAZIONE", u)
            }
            PrefRow(3, state.prefFocus, mark(3), u) {
                CheckRow(
                    state.dex,
                    "COMPATIBILITÀ SAMSUNG DEX\n(DISABILITA LA FUNZIONE DI AVVIO PREDEFINITA)",
                    u,
                )
            }
            PrefRow(4, state.prefFocus, mark(4), u) {
                Box(
                    Modifier
                        .width(pw * 0.36f)
                        .clip(RoundedCornerShape(u * 0.008f))
                        .background(Color(0xFF1B2160))
                        .border(1.dp, Color(0xFF33428F), RoundedCornerShape(u * 0.008f))
                        .padding(vertical = u * 0.012f),
                    contentAlignment = Alignment.Center,
                ) {
                    Px("IMPOSTA COME LAUNCHER\nPREDEFINITO", sp(u * 0.02f), TextMain, maxLines = 2, align = TextAlign.Center)
                }
            }
            Note(
                "*ANDROID RICHIEDE CHE BIXIDECK SIA CONFIGURATO COME LAUNCHER PRINCIPALE PER AVVIARE LE SCORCIATOIE DA ALTRE APP.",
                u,
                pw * 0.82f,
            )

            Spacer(Modifier.height(u * 0.018f))
            SectionHeader("BARRA DI STATO DI SISTEMA", u)
            PrefRow(5, state.prefFocus, mark(5), u) { RadioRow(state.statusBarMode == 0, "NESSUNO", u) }
            PrefRow(6, state.prefFocus, mark(6), u) { RadioRow(state.statusBarMode == 1, "NATIVO", u) }
            PrefRow(7, state.prefFocus, mark(7), u) { RadioRow(state.statusBarMode == 2, "PERSONALIZZATO", u) }

            Spacer(Modifier.height(u * 0.018f))
            SectionHeader("PULSANTI DI NAVIGAZIONE", u)
            PrefRow(8, state.prefFocus, mark(8), u) {
                NavGlyphRow(listOf("X", "Y", "A", "B"), state.navButtons == 0, u)
            }
            PrefRow(9, state.prefFocus, mark(9), u) {
                NavGlyphRow(listOf("□", "△", "X", "○"), state.navButtons == 1, u)
            }

            Spacer(Modifier.height(u * 0.02f))
            PrefRow(10, state.prefFocus, mark(10), u) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(u * 0.006f))
                        .background(Color(0xFF1B2160))
                        .border(1.dp, Color(0xFF33428F), RoundedCornerShape(u * 0.006f))
                        .padding(horizontal = u * 0.02f, vertical = u * 0.012f),
                ) { Px("REIMPOSTA PREDEFINITI", sp(u * 0.02f), TextMain) }
            }
        }
        PanelFooter(state, ru, pw) { NavHints(ru) }
    }
}

@Composable
internal fun SectionHeader(text: String, u: Dp) {
    Px(text, sp(u * 0.022f), TextMain, letterSpacing = 1.sp, bold = true)
    Spacer(Modifier.height(u * 0.014f))
}

@Composable
internal fun PrefRow(index: Int, focus: Int, modifier: Modifier, u: Dp, content: @Composable () -> Unit) {
    val focused = focus == index
    val bg by animateColorAsState(
        if (focused) Color(0x1AFFFFFF) else Color.Transparent,
        tween(150),
        label = "prefBg",
    )
    Row(
        modifier
            .padding(vertical = u * 0.004f)
            .clip(RoundedCornerShape(u * 0.006f))
            .background(bg)
            .padding(horizontal = u * 0.012f, vertical = u * 0.004f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(u * 0.004f)
                .height(u * 0.03f)
                .background(if (focused) Cyan else Color.Transparent)
        )
        Spacer(Modifier.width(u * 0.012f))
        content()
    }
    Spacer(Modifier.height(u * 0.036f))
}

@Composable
internal fun SelectBox(text: String, u: Dp, width: Dp) {
    Row(
        Modifier
            .width(width)
            .clip(RoundedCornerShape(u * 0.008f))
            .background(Color(0xFF1B2160))
            .border(1.dp, Color(0xFF33428F), RoundedCornerShape(u * 0.008f))
            .padding(horizontal = u * 0.014f, vertical = u * 0.012f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Px(text, sp(u * 0.02f), TextMain)
        Spacer(Modifier.weight(1f))
        Canvas(Modifier.size(u * 0.018f)) {
            val p = Path().apply {
                moveTo(0f, size.height * 0.35f)
                lineTo(size.width, size.height * 0.35f)
                lineTo(size.width / 2f, size.height * 0.75f)
                close()
            }
            drawPath(p, TextMain)
        }
    }
}

@Composable
internal fun CheckRow(checked: Boolean, label: String, u: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CheckBox(checked, u)
        Spacer(Modifier.width(u * 0.026f))
        Px(label, sp(u * 0.02f), TextMain, maxLines = 3)
    }
}

@Composable
internal fun CheckBox(checked: Boolean, u: Dp) {
    val size = u * 0.028f
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(u * 0.004f))
            .background(if (checked) Cyan else Color.Transparent)
            .border(1.5.dp, if (checked) Cyan else Color(0xFF9AA4C4), RoundedCornerShape(u * 0.004f)),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Canvas(Modifier.size(size * 0.7f)) {
                val w = this.size.width
                val h = this.size.height
                val stroke = Stroke(w * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val p = Path().apply {
                    moveTo(w * 0.08f, h * 0.52f)
                    lineTo(w * 0.38f, h * 0.82f)
                    lineTo(w * 0.94f, h * 0.18f)
                }
                drawPath(p, Color(0xFF07142E), style = stroke)
            }
        }
    }
}

@Composable
internal fun RadioRow(selected: Boolean, label: String, u: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Radio(selected, u)
        Spacer(Modifier.width(u * 0.026f))
        Px(label, sp(u * 0.02f), TextMain)
    }
}

@Composable
internal fun Radio(selected: Boolean, u: Dp) {
    val size = u * 0.03f
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .border(1.5.dp, if (selected) Cyan else Color(0xFF9AA4C4), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(size * 0.42f).clip(CircleShape).background(Cyan))
        }
    }
}

@Composable
internal fun NavGlyphRow(glyphs: List<String>, selected: Boolean, u: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Radio(selected, u)
        Spacer(Modifier.width(u * 0.016f))
        Row(horizontalArrangement = Arrangement.spacedBy(u * 0.008f)) {
            glyphs.forEach { glyph ->
                Box(
                    Modifier
                        .size(u * 0.032f)
                        .clip(CircleShape)
                        .background(Color(0xFF2B3364)),
                    contentAlignment = Alignment.Center,
                ) {
                    Px(glyph, sp(u * 0.016f), TextMain)
                }
            }
        }
    }
}

@Composable
internal fun Note(text: String, u: Dp, width: Dp) {
    Spacer(Modifier.height(u * 0.008f))
    Px(text, sp(u * 0.014f), TextSoft, maxLines = 4, modifier = Modifier.width(width))
}

// ---------------------------------------------------------------- effetti sonori

@Composable
internal fun SoundsPanel(state: LauncherState, ru: Dp, pw: Dp) {
    val u = ru * 1.85f
    val scroll = rememberScrollState()
    val positions = remember { mutableStateMapOf<Int, Int>() }

    LaunchedEffect(state.soundFocus) {
        positions[state.soundFocus]?.let { y ->
            scroll.animateScrollTo((y - u.value * 0.1f).toInt().coerceAtLeast(0))
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(start = pw * 0.035f, end = pw * 0.03f, top = u * 0.026f, bottom = u * 0.1f)
        ) {
            state.soundNames.forEachIndexed { index, name ->
                val focused = state.soundFocus == index
                val labels = state.soundLabels(index)
                Column(
                    Modifier
                        .onGloballyPositioned { positions[index] = it.positionInParent().y.toInt() }
                        .clip(RoundedCornerShape(u * 0.008f))
                        .background(if (focused) Color(0x12FFFFFF) else Color.Transparent)
                        .padding(vertical = u * 0.008f, horizontal = u * 0.01f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Px(name, sp(u * 0.019f), TextMain, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(u * 0.014f))
                        Box(Modifier.size(u * 0.024f)) { VolumeGlyph() }
                        Spacer(Modifier.width(u * 0.012f))
                        SoundSlider(state.soundVolumes[index], u, pw * 0.22f) { state.setVolume(index, it) }
                    }
                    Spacer(Modifier.height(u * 0.012f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlayButton(
                            active = state.playingSound == index,
                            u = u,
                            onTap = { state.playSoundAt(index) },
                        )
                        Spacer(Modifier.width(u * 0.012f))
                        HatchedBar(
                            progress = if (state.playingSound == index) state.playingProgress else 0f,
                            u = u,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(u * 0.012f))
                        Box(
                            Modifier
                                .size(u * 0.026f)
                                .pointerInput(index) { detectTapGestures { state.deleteImported(index) } }
                        ) { TrashGlyph() }
                    }
                    Spacer(Modifier.height(u * 0.01f))
                    SampleRow(
                        index = index,
                        labels = labels,
                        selected = state.soundSel[index],
                        u = u,
                        onSelect = { state.selectSample(index, it) },
                        onImport = { state.importSoundFor(index) },
                    )
                }
                Spacer(Modifier.height(u * 0.012f))
            }

            Spacer(Modifier.height(u * 0.008f))
            Row(
                Modifier
                    .onGloballyPositioned { positions[state.soundVolumes.size] = it.positionInParent().y.toInt() }
                    .clip(RoundedCornerShape(u * 0.006f))
                    .background(if (state.soundFocus == state.soundVolumes.size) Color(0x12FFFFFF) else Color.Transparent)
                    .pointerInput(Unit) { detectTapGestures { state.tapSoundRandom() } }
                    .padding(u * 0.008f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckBox(state.randomMusic, u)
                Spacer(Modifier.width(u * 0.014f))
                Px("RIPRODUZIONE CASUALE DEI BRANI IMPORTATI", sp(u * 0.018f), TextMain)
            }
        }
        PanelFooter(state, ru, pw) {
            val sc = LocalNavScheme.current
            Px(
                "${shoulderLabel(sc, "L1")} ${shoulderLabel(sc, "R1")} CAMPIONE   ${faceLabel(sc, "X")} IMPORTA   ${faceLabel(sc, "Y")} ELIMINA",
                sp(ru * 0.022f),
                TextDim,
                letterSpacing = 0.5.sp,
            )
            Spacer(Modifier.width(ru * 0.03f))
            NavHints(ru)
        }
    }
}

@Composable
internal fun SoundSlider(value: Float, u: Dp, width: Dp, onChange: (Float) -> Unit) {
    Box(
        Modifier
            .width(width)
            .height(u * 0.022f)
            .pointerInput(Unit) { detectTapGestures { o -> onChange((o.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ -> onChange((change.position.x / size.width).coerceIn(0f, 1f)) }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(u * 0.006f)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF2A3160))
        )
        Box(
            Modifier
                .fillMaxWidth(value.coerceIn(0f, 1f))
                .height(u * 0.006f)
                .clip(RoundedCornerShape(50))
                .background(Cyan)
        )
        Box(
            Modifier
                .offset(x = width * value.coerceIn(0f, 1f) - u * 0.008f)
                .size(u * 0.018f)
                .clip(CircleShape)
                .background(Color(0xFFEAF6FF))
        )
    }
}

@Composable
internal fun PlayButton(active: Boolean, u: Dp, onTap: () -> Unit) {
    Box(
        Modifier
            .size(u * 0.038f)
            .clip(CircleShape)
            .background(if (active) Cyan else Color(0xFF22C4E8))
            .pointerInput(Unit) { detectTapGestures { onTap() } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(u * 0.018f)) {
            val w = size.width
            val h = size.height
            val p = Path().apply {
                moveTo(w * 0.15f, 0f)
                lineTo(w, h * 0.5f)
                lineTo(w * 0.15f, h)
                close()
            }
            drawPath(p, Color(0xFF06131F))
        }
    }
}

@Composable
internal fun HatchedBar(progress: Float, u: Dp, modifier: Modifier = Modifier) {
    Box(modifier.height(u * 0.014f), contentAlignment = Alignment.CenterStart) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (progress > 0f) {
                drawRect(Cyan.copy(alpha = 0.9f), size = Size(w * progress, h))
            }
            var x = 0f
            while (x < w) {
                drawLine(Color(0xFF39406B), Offset(x, 0f), Offset(x, h), 1f)
                x += h * 0.8f
            }
        }
    }
}

@Composable
internal fun TrashGlyph() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val c = Color(0xFF8E98BE)
        drawRoundRect(c, Offset(w * 0.18f, h * 0.22f), Size(w * 0.64f, h * 0.66f), CornerRadius(w * 0.06f), style = Stroke(w * 0.08f))
        drawLine(c, Offset(w * 0.1f, h * 0.18f), Offset(w * 0.9f, h * 0.18f), w * 0.09f, StrokeCap.Round)
        drawLine(c, Offset(w * 0.38f, h * 0.34f), Offset(w * 0.38f, h * 0.74f), w * 0.07f)
        drawLine(c, Offset(w * 0.62f, h * 0.34f), Offset(w * 0.62f, h * 0.74f), w * 0.07f)
    }
}

@Composable
internal fun SampleRow(
    index: Int,
    labels: List<String>,
    selected: Int,
    u: Dp,
    onSelect: (Int) -> Unit,
    onImport: () -> Unit,
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(u * 0.05f)
                .clip(RoundedCornerShape(u * 0.01f))
                .background(Color(0xFF18205A))
                .border(1.dp, Color(0xFF2C3C86), RoundedCornerShape(u * 0.01f))
                .pointerInput(index) { detectTapGestures { onImport() } },
            contentAlignment = Alignment.Center,
        ) { Px("+", sp(u * 0.026f), Color(0xFFB9C6FF)) }
        Spacer(Modifier.width(u * 0.012f))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(u * 0.008f),
            contentPadding = PaddingValues(end = u * 0.02f),
        ) {
            items(labels.size) { i ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(width = u * 0.062f, height = u * 0.044f)
                            .clip(RoundedCornerShape(u * 0.008f))
                            .background(sampleBrush(index, i))
                            .then(
                                if (selected == i) Modifier.border(2.dp, Color.White, RoundedCornerShape(u * 0.008f))
                                else Modifier.border(1.dp, Color(0x22000000), RoundedCornerShape(u * 0.008f))
                            )
                            .pointerInput(i) { detectTapGestures { onSelect(i) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected == i) {
                            Box(
                                Modifier
                                    .size(u * 0.016f)
                                    .clip(CircleShape)
                                    .border(1.5.dp, Color.White, CircleShape)
                            )
                        }
                    }
                    Px(labels[i], sp(u * 0.011f), TextDim, maxLines = 1)
                }
            }
        }
    }
}

internal fun sampleBrush(category: Int, index: Int): Brush {
    if (index == 0) return Brush.linearGradient(listOf(Color(0xFFE0B33B), Color(0xFF8B6BC0), Color(0xFF3B2A86)))
    val palette = listOf(
        Color(0xFF3B2A16), Color(0xFF8B3BE0), Color(0xFFE04B3B), Color(0xFF3BC7E0),
        Color(0xFF8CE03B), Color(0xFFE0B33B), Color(0xFFE03B8C), Color(0xFF3B6BE0),
    )
    val base = palette[(category * 3 + index) % palette.size]
    return Brush.linearGradient(listOf(base, base.copy(alpha = 0.55f), Color(0xFF1A2A6A)))
}

// ---------------------------------------------------------------- cartelle

@Composable
internal fun FoldersPanel(state: LauncherState, ru: Dp, pw: Dp, screenW: Dp) {
    val u = ru * 1.85f
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).padding(start = pw * 0.05f, end = pw * 0.04f, top = u * 0.04f)) {
            Column(Modifier.weight(1f)) {
                FolderRow(0, state.folderFocus, u, { state.tapFolder(0) }) { CheckRow(state.foldersEnabled, "ABILITA CARTELLE", u) }
                Spacer(Modifier.height(u * 0.03f))
                Px("INCLUDI CARTELLA", sp(u * 0.024f), TextMain, bold = true)
                Spacer(Modifier.height(u * 0.022f))
                FolderRow(1, state.folderFocus, u, { state.tapFolder(1) }) { CheckRow(state.folderAll, "TUTTI", u) }
                FolderRow(2, state.folderFocus, u, { state.tapFolder(2) }) { CheckRow(state.folderFavorites, "APP PREFERITE", u) }
                FolderRow(3, state.folderFocus, u, { state.tapFolder(3) }) { CheckRow(state.folderGames, "GIOCHI", u) }
                FolderRow(4, state.folderFocus, u, { state.tapFolder(4) }) { CheckRow(state.folderShortcuts, "SCORCIATOIE", u) }
                Spacer(Modifier.height(u * 0.018f))
                Px(
                    "*ANDROID RICHIEDE CHE BIXIDECK SIA CONFIGURATO COME LAUNCHER PRINCIPALE PER AVVIARE LE SCORCIATOIE DA ALTRE APP.",
                    sp(u * 0.014f),
                    TextSoft,
                    maxLines = 4,
                    modifier = Modifier.width(pw * 0.32f),
                )
                Spacer(Modifier.height(u * 0.012f))
                Px(
                    "**LE CARTELLE FUNZIONANO INSIEME ALLE PIATTAFORME TROVATE DAL CARICATORE GIOCHI RETRÒ. NELLA RACCOLTA SI CAMBIA CARTELLA CON L2/R2.",
                    sp(u * 0.014f),
                    TextSoft,
                    maxLines = 4,
                    modifier = Modifier.width(pw * 0.32f),
                )
            }

            Box(
                Modifier
                    .width(1.5.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF39406E))
                    .padding(horizontal = u * 0.02f)
            )
            Spacer(Modifier.width(u * 0.03f))

            Column(Modifier.weight(1f)) {
                Px("ANTEPRIMA", sp(u * 0.024f), TextMain, bold = true)
                Spacer(Modifier.height(u * 0.016f))
                FoldersPreview(u, pw * 0.38f)
            }
        }
        PanelFooter(state, ru, pw) {
            NavHints(ru)
            Spacer(Modifier.width(u * 0.03f))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .border(2.dp, Cyan, RoundedCornerShape(50))
                    .background(Color(0x2222D9F2))
                    .pointerInput(Unit) { detectTapGestures { state.openPanel(DeckPanel.RETRO) } }
                    .padding(horizontal = u * 0.014f, vertical = u * 0.008f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HintKey(null, "Y", ru, light = true)
                HintLabel("IMPORTA ROM", ru)
            }
        }
    }
}

@Composable
internal fun FolderRow(index: Int, focus: Int, u: Dp, onTap: () -> Unit, content: @Composable () -> Unit) {
    val focused = focus == index
    Row(
        Modifier
            .clip(RoundedCornerShape(u * 0.006f))
            .background(if (focused) Color(0x14FFFFFF) else Color.Transparent)
            .pointerInput(index) { detectTapGestures { onTap() } }
            .padding(horizontal = u * 0.012f, vertical = u * 0.01f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(u * 0.004f)
                .height(u * 0.026f)
                .background(if (focused) Cyan else Color.Transparent)
        )
        Spacer(Modifier.width(u * 0.012f))
        content()
    }
    Spacer(Modifier.height(u * 0.014f))
}

@Composable
internal fun FoldersPreview(u: Dp, width: Dp) {
    val cards = listOf(
        Color(0xFFB9B9D8), Color(0xFF7FA9DD), Color(0xFFCFCFCF),
        Color(0xFF4B5FA8), Color(0xFFB7A6D6), Color(0xFF14214F),
    )
    Box(
        Modifier
            .width(width)
            .height(width * 0.58f)
            .clip(RoundedCornerShape(u * 0.004f))
            .background(Color(0xFF0A1130))
    ) {
        Column(Modifier.fillMaxSize().padding(u * 0.012f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF151B40))
                        .padding(horizontal = u * 0.01f, vertical = u * 0.004f),
                ) { Px("L1  PREFERITI  RACCOLTA  ACCESSORI  R1", sp(u * 0.009f), TextDim) }
            }
            Spacer(Modifier.height(u * 0.008f))
            Px("Balatro", sp(u * 0.012f), TextMain)
            Spacer(Modifier.height(u * 0.006f))
            Row(horizontalArrangement = Arrangement.spacedBy(u * 0.004f)) {
                cards.forEachIndexed { i, color ->
                    Box(
                        Modifier
                            .size(width = width * 0.09f, height = width * 0.17f)
                            .clip(RoundedCornerShape(u * 0.004f))
                            .background(color)
                            .then(if (i == 0) Modifier.border(1.dp, Color.White, RoundedCornerShape(u * 0.004f)) else Modifier)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Px("BIXIDECK", sp(u * 0.008f), TextDim)
                Spacer(Modifier.weight(1f))
                Px("NAVIGA   X OPZIONI   A GIOCA", sp(u * 0.008f), TextDim)
            }
        }
    }
}

// ---------------------------------------------------------------- tester gamepad

@Composable
internal fun GamepadPanel(state: LauncherState, ru: Dp, pw: Dp) {
    val u = ru * 1.35f
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight

        fun down(code: Int): Boolean = state.pressed[code] == true

        Canvas(Modifier.fillMaxSize()) {
            drawRoundRect(
                Color(0xFF141420),
                Offset(w.value * 0.03f, h.value * 0.04f),
                Size(w.value * 0.94f, h.value * 0.8f),
                androidx.compose.ui.geometry.CornerRadius(u.value * 0.03f),
                style = Stroke(2f),
            )
        }

        // L2 / R2
        Px("L2", sp(u * 0.03f), BlueFill, bold = true, modifier = Modifier.offset(x = w * 0.1f, y = h * 0.06f))
        Px("R2", sp(u * 0.03f), BlueFill, bold = true, modifier = Modifier.offset(x = w * 0.86f, y = h * 0.06f))
        Canvas(
            Modifier
                .offset(x = w * 0.07f, y = h * 0.11f)
                .width(w * 0.26f)
                .height(u * 0.02f)
        ) {
            drawLine(BlueFill, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 3f)
            drawLine(BlueFill, Offset(0f, 0f), Offset(0f, size.height), 3f)
            drawLine(BlueFill, Offset(size.width, 0f), Offset(size.width, size.height), 3f)
            drawRect(BlueFill, Offset(0f, size.height * 0.2f), Size(size.width * state.triggerL, size.height * 0.6f))
        }
        Canvas(
            Modifier
                .offset(x = w * 0.73f, y = h * 0.11f)
                .width(w * 0.26f)
                .height(u * 0.02f)
        ) {
            drawLine(BlueFill, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), 3f)
            drawLine(BlueFill, Offset(0f, 0f), Offset(0f, size.height), 3f)
            drawLine(BlueFill, Offset(size.width, 0f), Offset(size.width, size.height), 3f)
            drawRect(BlueFill, Offset(size.width * (1f - state.triggerR), size.height * 0.2f), Size(size.width * state.triggerR, size.height * 0.6f))
        }

        // L1 / SELECT / R1 / START
        GamepadKey("L1", down(KeyEvent.KEYCODE_BUTTON_L1), u, Modifier.offset(x = w * 0.06f, y = h * 0.16f).width(w * 0.28f))
        GamepadKey("SELECT", down(KeyEvent.KEYCODE_BUTTON_SELECT), u, Modifier.offset(x = w * 0.06f, y = h * 0.28f).width(w * 0.28f))
        GamepadKey("R1", down(KeyEvent.KEYCODE_BUTTON_R1), u, Modifier.offset(x = w * 0.72f, y = h * 0.16f).width(w * 0.28f))
        GamepadKey("START", down(KeyEvent.KEYCODE_BUTTON_START), u, Modifier.offset(x = w * 0.72f, y = h * 0.28f).width(w * 0.28f))

        // Canale
        Box(
            Modifier
                .offset(x = w * 0.41f, y = h * 0.08f)
                .width(w * 0.36f)
                .height(h * 0.24f)
                .border(2.dp, Color(0xFF3348A8))
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(u * 0.06f)
                    .background(Color(0xFF2B3160))
                    .padding(horizontal = u * 0.012f),
                contentAlignment = Alignment.CenterStart,
            ) {
                Px(
                    if (state.gamepadConnected) "GAMEPAD COLLEGATO" else "GAMEPAD NON CONNESSO",
                    sp(u * 0.024f),
                    TextMain,
                    bold = true,
                )
            }
            Column(Modifier.padding(start = u * 0.012f, top = u * 0.07f)) {
                if (state.gamepadConnected) {
                    Px(state.gamepadName.uppercase(), sp(u * 0.017f), TextDim)
                    fun f(v: Float) = String.format(java.util.Locale.US, "%.2f", v)
                    fun line(name: String, o: Offset): String =
                        if (state.polar) {
                            val r = kotlin.math.sqrt(o.x * o.x + o.y * o.y)
                            val a = Math.toDegrees(kotlin.math.atan2(-o.y.toDouble(), o.x.toDouble())).toInt()
                            "$name R=${f(r)} A=$a"
                        } else {
                            "$name X=${f(o.x)} Y=${f(o.y)}"
                        }
                    Px(line("SX", state.stickL), sp(u * 0.017f), TextMain)
                    Px(line("DX", state.stickR), sp(u * 0.017f), TextMain)
                    Px("L2=${f(state.triggerL)} R2=${f(state.triggerR)}", sp(u * 0.017f), TextMain)
                } else {
                    Px("COLLEGA UN GAMEPAD PER PROVARLO", sp(u * 0.017f), TextDim)
                    Px("PREMI B DUE VOLTE PER USCIRE", sp(u * 0.017f), TextDim)
                }
            }
        }

        // D-pad
        val dpadX = w * 0.06f
        val dpadY = h * 0.42f
        val dpadW = w * 0.2f
        GamepadDpad(state, u, Modifier.offset(x = dpadX, y = dpadY).width(dpadW).height(dpadW * 0.95f))

        // Stick sinistro
        GamepadStick(state.stickL, u, Modifier.offset(x = w * 0.3f, y = h * 0.42f).size(dpadW * 0.9f))
        // Polar
        Box(
            Modifier
                .offset(x = w * 0.5f, y = h * 0.5f)
                .size(u * 0.04f)
                .pointerInput(Unit) { detectTapGestures { state.togglePolar() } },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(u * 0.026f)
                    .clip(CircleShape)
                    .background(Color(0xFFD8D8D8))
            )
        }
        Px(if (state.polar) "Polare" else "Cartesiano", sp(u * 0.016f), TextDim, modifier = Modifier.offset(x = w * 0.47f, y = h * 0.57f))

        // Stick destro
        GamepadStick(state.stickR, u, Modifier.offset(x = w * 0.56f, y = h * 0.42f).size(dpadW * 0.9f))

        // Tasti frontali
        val faceX = w * 0.76f
        val faceY = h * 0.42f
        val btn = dpadW * 0.34f
        FaceButton("Y", down(KeyEvent.KEYCODE_BUTTON_Y), u, Modifier.offset(x = faceX + btn * 0.9f, y = faceY).size(btn))
        FaceButton("X", down(KeyEvent.KEYCODE_BUTTON_X), u, Modifier.offset(x = faceX, y = faceY + btn * 0.9f).size(btn))
        FaceButton("B", down(KeyEvent.KEYCODE_BUTTON_B), u, Modifier.offset(x = faceX + btn * 1.8f, y = faceY + btn * 0.9f).size(btn))
        FaceButton("A", down(KeyEvent.KEYCODE_BUTTON_A), u, Modifier.offset(x = faceX + btn * 0.9f, y = faceY + btn * 1.8f).size(btn))

        Box(Modifier.align(Alignment.BottomCenter)) { PanelFooter(state, ru, pw) { } }
    }
}

@Composable
internal fun GamepadKey(label: String, pressed: Boolean, u: Dp, modifier: Modifier) {
    Box(
        modifier
            .height(u * 0.055f)
            .clip(RoundedCornerShape(u * 0.008f))
            .background(if (pressed) Color(0xFF7D92FF) else BlueFill),
        contentAlignment = Alignment.Center,
    ) {
        Px(label, sp(u * 0.022f), TextMain, bold = true)
    }
}

@Composable
internal fun GamepadDpad(state: LauncherState, u: Dp, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val armW = w * 0.28f
        val armH = h * 0.34f
        fun pill(left: Float, top: Float, ww: Float, hh: Float, pressed: Boolean) {
            drawRoundRect(
                color = if (pressed) BlueFill else Color(0xFF2C4BFF).copy(alpha = 0.35f),
                topLeft = Offset(left, top),
                size = Size(ww, hh),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(ww * 0.35f),
                style = Stroke(w * 0.028f),
            )
            if (pressed) {
                drawRoundRect(
                    color = BlueFill,
                    topLeft = Offset(left, top),
                    size = Size(ww, hh),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(ww * 0.35f),
                )
            }
        }
        pill(w * 0.36f, h * 0.02f, armW, armH, state.pressed[KeyEvent.KEYCODE_DPAD_UP] == true)
        pill(w * 0.36f, h * 0.64f, armW, armH, state.pressed[KeyEvent.KEYCODE_DPAD_DOWN] == true)
        pill(w * 0.02f, h * 0.33f, armH, armW, state.pressed[KeyEvent.KEYCODE_DPAD_LEFT] == true)
        pill(w * 0.64f, h * 0.33f, armH, armW, state.pressed[KeyEvent.KEYCODE_DPAD_RIGHT] == true)
        drawLine(Color(0xFF2A3560), Offset(w * 0.5f, h * 0.4f), Offset(w * 0.5f, h * 0.6f), 1f)
        drawLine(Color(0xFF2A3560), Offset(w * 0.4f, h * 0.5f), Offset(w * 0.6f, h * 0.5f), 1f)
    }
}

@Composable
internal fun GamepadStick(stick: Offset, u: Dp, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val r = w * 0.4f
        val c = Offset(w * 0.5f, h * 0.5f)
        drawCircle(Color(0xFF2C4BFF), r, c, style = Stroke(w * 0.028f))
        drawLine(Color(0xFF2A3560), Offset(c.x, c.y - r * 1.25f), Offset(c.x, c.y + r * 1.25f), 1f)
        drawLine(Color(0xFF2A3560), Offset(c.x - r * 1.25f, c.y), Offset(c.x + r * 1.25f, c.y), 1f)
        val offset = Offset(stick.x * r * 0.55f, stick.y * r * 0.55f)
        drawCircle(Color(0xFF3C5BFF), r * 0.2f, c + offset)
    }
}

@Composable
internal fun FaceButton(label: String, pressed: Boolean, u: Dp, modifier: Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(if (pressed) BlueFill else Color.Transparent)
            .border(2.dp, BlueFill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Px(label, sp(u * 0.022f), TextMain, bold = true)
    }
}

// ---------------------------------------------------------------- informazioni

@Composable
internal fun InfoPanel(state: LauncherState, ru: Dp, pw: Dp) {
    val u = ru * 1.85f
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).padding(start = pw * 0.06f, top = u * 0.06f)) {
            Px("BIXIDECK", sp(u * 0.04f), TextMain, bold = true)
            Spacer(Modifier.height(u * 0.02f))
            val sc = LocalNavScheme.current
            InfoLine("VERSIONE", BuildConfig.VERSION_NAME, u)
            InfoLine("BUILD", "${BuildConfig.BUILD_NUMBER} DEL ${BuildConfig.BUILD_DATE}", u)
            InfoLine(
                "NAVIGAZIONE",
                "GAMEPAD (${shoulderLabel(sc, "L1")}/${shoulderLabel(sc, "R1")}, D-PAD, ${faceLabel(sc, "A")}/${faceLabel(sc, "B")}/${faceLabel(sc, "X")}/${faceLabel(sc, "Y")})",
                u,
            )
            InfoLine("PERMESSI", "VIBRAZIONE, INTERNET, INSTALLAZIONE APP", u)
            InfoLine("RETE", "SOLO CONTROLLO AGGIORNAMENTI", u)
            InfoLine("PREFERITI E IMPOSTAZIONI", "SOLO IN LOCALE", u)
            InfoLine("FILE E CARTELLE", "SELETTORE DI SISTEMA", u)
            Spacer(Modifier.height(u * 0.02f))
            Px(
                "L'APP DISEGNA LA PROPRIA BARRA DI STATO. USA INTERNET SOLO PER GLI AGGIORNAMENTI.",
                sp(u * 0.016f),
                TextSoft,
                maxLines = 3,
            )
        }
        PanelFooter(state, ru, pw) { NavHints(ru) }
    }
}

@Composable
internal fun InfoLine(label: String, value: String, u: Dp) {
    Row(Modifier.padding(vertical = u * 0.008f)) {
        Box(Modifier.width(u * 0.28f)) { Px(label, sp(u * 0.019f), TextDim) }
        Px(value, sp(u * 0.019f), TextMain)
    }
}

// ---------------------------------------------------------------- toast

@Composable
internal fun ToastBox(text: String, u: Dp) {
    Box(
        Modifier
            .padding(bottom = u * 0.2f)
            .clip(RoundedCornerShape(u * 0.02f))
            .background(Color(0xEE0B1030))
            .border(1.dp, Color(0xFF3A4580), RoundedCornerShape(u * 0.02f))
            .padding(horizontal = u * 0.05f, vertical = u * 0.026f),
    ) {
        Px(text, sp(u * 0.034f), TextMain, bold = true)
    }
}

/** Dp -> Sp coerente con la densità (ignora la scala font di sistema per mantenere il layout). */
@Composable
internal fun sp(value: Dp): TextUnit = with(LocalDensity.current) { value.toSp() }

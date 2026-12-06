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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- palette

private val BgTop = Color(0xFF06081C)
private val BgMid = Color(0xFF080D31)
private val BgGlow = Color(0xFF12235F)
private val PanelBlue = Color(0xFF151A4E)
private val PanelLine = Color(0xFF2A2F5E)
private val Cyan = Color(0xFF2ED9F2)
private val TextMain = Color(0xFFEFF2FF)
private val TextDim = Color(0xFF8792B8)
private val TextSoft = Color(0xFF5A67A0)
private val TileBg = Color(0xFF3B4054)
private val TileBorder = Color(0xFF747A8E)
private val BlueFill = Color(0xFF2C4BFF)
private val Yellow = Color(0xFFFFD93D)

private val PixelFamily = FontFamily(Font(R.font.zpix, FontWeight.Normal))

// ---------------------------------------------------------------- root

@Composable
fun LauncherScreen(state: LauncherState, repo: AppRepository) {
    LaunchedEffect(state.refreshTick) {
        val list = withContext(Dispatchers.Default) { repo.loadApps() }
        state.updateApps(list)
    }
    LaunchedEffect(state.toast) {
        if (state.toast != null) {
            delay(1500)
            state.clearToast()
        }
    }
    LaunchedEffect(state.playingSound) {
        if (state.playingSound >= 0) {
            var p = 0f
            while (p < 1f && state.playingSound >= 0) {
                delay(40)
                p += 0.035f
                state.advancePlaying(p)
            }
        }
    }
    var lastToast by remember { mutableStateOf("") }
    state.toast?.let { lastToast = it }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, BgMid, BgGlow)))
            // Solo i lati (notch in landscape): in verticale usiamo sempre l'altezza intera
            // dello schermo, così le proporzioni restano identiche con o senza barre di sistema.
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    ) {
        val screenW = maxWidth
        val u: Dp = maxHeight // tutte le misure sono frazioni dell'altezza schermo
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()

        // Aloni azzurri di sfondo
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x773A62F0), Color(0x00000000)),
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
                        colors = listOf(Color(0x331B3BC0), Color(0x00000000)),
                        center = Offset(wPx * 0.2f, hPx * 0.95f),
                        radius = hPx * 0.9f,
                    )
                )
        )

        // Corpo: scorre di lato quando si cambia scheda
        AnimatedContent(
            targetState = state.tab,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 7 * dir } +
                    fadeIn(tween(260))) togetherWith
                    (slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 7 * dir } +
                        fadeOut(tween(160)))
            },
            label = "body",
        ) { tab ->
            if (tab == LauncherState.TAB_SETTINGS) SettingsGrid(state, u, screenW)
            else CollectionBody(state, repo, u, screenW, tab)
        }

        StatusBar(u)
        TabPill(state, u, Modifier.align(Alignment.TopCenter).padding(top = u * 0.056f))
        BaseFooter(state, u, Modifier.align(Alignment.BottomCenter))
        PanelHost(state, u, screenW)

        AnimatedVisibility(
            visible = state.toast != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(160)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 },
            exit = fadeOut(tween(200)),
        ) { ToastBox(lastToast, u) }
    }
}

// ---------------------------------------------------------------- testo

@Composable
private fun Px(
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
private fun StatusBar(u: Dp) {
    var clock by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clock = fmt.format(Date())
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
            Box(Modifier.size(u * 0.04f)) { BluetoothGlyph() }
            Box(Modifier.size(u * 0.045f)) { WifiGlyph() }
            Box(Modifier.size(u * 0.04f)) { SignalGlyph() }
            Box(Modifier.size(u * 0.062f)) { BatteryGlyph(level) }
        }
    }
}

@Composable
private fun WifiGlyph() {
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

private val Ice = Color(0xFFDCE3F5)

@Composable
private fun rememberBatteryLevel(): Int {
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
private fun BluetoothGlyph() {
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
private fun SignalGlyph() {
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
private fun VolumeGlyph() {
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
private fun BatteryGlyph(level: Int) {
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
private fun TabPill(state: LauncherState, u: Dp, modifier: Modifier = Modifier) {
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
private fun TabItem(name: String, active: Boolean, u: Dp, onTap: () -> Unit) {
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
private fun ShoulderChip(label: String, u: Dp) {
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
        Px(label, sp(u * 0.032f), Color(0xFFC3CCEA))
    }
}

// ---------------------------------------------------------------- raccolta

@Composable
private fun CollectionBody(state: LauncherState, repo: AppRepository, u: Dp, screenW: Dp, tab: Int) {
    val items = state.visibleFor(tab)
    val listState = rememberLazyListState()
    val title = items.getOrNull(state.selected)?.label.orEmpty()

    // La carta selezionata resta ancorata a sinistra, le altre scorrono
    LaunchedEffect(state.selected, items.size) {
        if (items.isNotEmpty()) listState.animateScrollToItem(state.selected.coerceAtMost(items.size - 1))
    }

    Box(Modifier.fillMaxSize()) {
        // Titolo: dissolvenza incrociata quando cambia il gioco
        AnimatedContent(
            targetState = title,
            modifier = Modifier.padding(start = u * 0.135f, top = u * 0.206f).height(u * 0.1f),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
            label = "title",
        ) { t ->
            Px(t, sp(u * 0.062f), TextMain, bold = true, modifier = Modifier.padding(end = u * 0.1f))
        }

        LazyRow(
            state = listState,
            modifier = Modifier
                .padding(top = u * 0.3f)
                .fillMaxWidth()
                .height(u * 0.7f),
            contentPadding = PaddingValues(start = u * 0.139f, end = screenW * 0.6f),
            horizontalArrangement = Arrangement.spacedBy(u * 0.02f),
            verticalAlignment = Alignment.Top,
        ) {
            itemsIndexed(items, key = { _, app -> app.packageName }) { index, app ->
                AppCard(
                    app = app,
                    repo = repo,
                    selected = index == state.selected,
                    favorite = app.packageName in state.favorites,
                    u = u,
                    onTap = {
                        if (index == state.selected) state.launchAt(index) else state.select(index)
                    },
                    onLongPress = { state.toggleFavorite(app.packageName) },
                )
            }
        }
        if (items.isEmpty()) {
            Px(
                if (tab == 0) "NESSUN PREFERITO\nPREMI X" else "NESSUNA APP",
                sp(u * 0.04f),
                TextDim,
                maxLines = 2,
                align = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun CollectionTitle(text: String, u: Dp, side: Dp) {
    Px(
        text,
        sp(u * 0.045f),
        Color(0xFF97A2DE),
        maxLines = 1,
        modifier = Modifier.padding(start = side),
    )
}

@Composable
private fun AppCard(
    app: AppEntry,
    repo: AppRepository,
    selected: Boolean,
    favorite: Boolean,
    u: Dp,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val icon by produceState<AppIcon?>(null, app.packageName) {
        value = withContext(Dispatchers.Default) { repo.loadIcon(app.packageName) }
    }
    // 0 = non selezionata, 1 = selezionata: tutto (misure, bordo, alone) segue questo valore
    val p by animateFloatAsState(
        if (selected) 1f else 0f,
        tween(230, easing = FastOutSlowInEasing),
        label = "sel",
    )
    val w = dpLerp(u * 0.246f, u * 0.352f, p)
    val h = w * 1.52f
    val top = dpLerp(u * 0.1345f, u * 0.033f, p)
    val shape = RoundedCornerShape(u * 0.024f)

    Column(
        Modifier
            .width(w)
            .padding(top = top)
            .pointerInput(app.packageName) {
                detectTapGestures(onTap = { onTap() }, onLongPress = { onLongPress() })
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(h)
                .softGlow(Color.White, u * 0.05f, u * 0.024f, p)
                .border(dpLerp(u * 0.002f, u * 0.0095f, p), colorLerp(Color(0x22FFFFFF), Color.White, p), shape)
                .clip(shape)
        ) {
            CardFace(app, icon, u, selected)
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
        Reflection(app, icon, u, h, p)
    }
}

/** Alone morbido attorno a un rettangolo arrotondato (indipendente dalla versione di Android). */
private fun Modifier.softGlow(color: Color, radius: Dp, corner: Dp, strength: Float): Modifier =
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

@Composable
private fun Reflection(app: AppEntry, icon: AppIcon?, u: Dp, cardH: Dp, p: Float) {
    val reflH = cardH * 0.3f
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = u * 0.006f)
            .height(reflH)
            .graphicsLayer { clip = true; alpha = 0.28f + 0.17f * p }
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
            CardFace(app, icon, u, false)
        }
    }
}

@Composable
private fun CardFace(app: AppEntry, icon: AppIcon?, u: Dp, selected: Boolean) {
    val base = icon?.color ?: Color(0xFF1A2258)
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
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Px(app.label.take(1).uppercase(), sp(u * 0.1f), TextMain)
        }
    }
}

// ---------------------------------------------------------------- footer

@Composable
private fun BaseFooter(state: LauncherState, u: Dp, modifier: Modifier = Modifier) {
    val settings = state.tab == LauncherState.TAB_SETTINGS
    val barAlpha by animateFloatAsState(if (settings) 1f else 0f, tween(260), label = "footBar")
    val side = u * 0.083f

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
            Signature(u)
            Spacer(Modifier.weight(1f))
            AnimatedContent(
                targetState = settings,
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
                        HintPill("X", "OPZIONI", u) { state.toggleFavorite() }
                        Spacer(Modifier.width(u * 0.019f))
                        HintPill("Y", "RIPRODUCI CASUALE", u) { state.launchRandom() }
                        Spacer(Modifier.width(u * 0.019f))
                        HintPill("A", "GIOCA", u) { state.launchSelected() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Signature(u: Dp) {
    Px("GAMEDECK", sp(u * 0.036f), Color(0xFF7C8AE0), letterSpacing = 1.sp, bold = true)
}

@Composable
private fun HintKey(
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
            Px(letter.orEmpty(), sp(diameter * 0.52f), Color(0xFFE6EAFA), bold = true)
        }
    }
    Spacer(Modifier.width(u * 0.016f))
}

@Composable
private fun HintPill(letter: String, label: String, u: Dp, onTap: (() -> Unit)? = null) {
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
private fun HintLabel(text: String, u: Dp) {
    Px(text, sp(u * 0.028f), Color(0xFFE3E8F8), letterSpacing = 1.sp, bold = true)
}

@Composable
private fun DpadGlyph(size: Dp) {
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

@Composable
private fun SettingsGrid(state: LauncherState, u: Dp, screenW: Dp) {
    val listState = rememberLazyListState()
    val rowStates = remember(state.sections) { state.sections.map { LazyListState() } }

    // Scorrimento verticale: la sezione col fuoco si ancora in alto
    LaunchedEffect(state.gridRow) {
        listState.animateScrollToItem(state.gridRow)
    }
    // Scorrimento orizzontale: solo se il riquadro uscirebbe dallo schermo
    LaunchedEffect(state.gridRow, state.gridCol) {
        val rs = rowStates.getOrNull(state.gridRow) ?: return@LaunchedEffect
        val vis = rs.layoutInfo.visibleItemsInfo
        if (vis.isEmpty()) return@LaunchedEffect
        val col = state.gridCol
        if (col <= vis.first().index) {
            rs.animateScrollToItem(col)
        } else if (col >= vis.last().index) {
            rs.animateScrollToItem((col - (vis.size - 2)).coerceAtLeast(0))
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = u * 0.1855f, bottom = u * 0.7f),
        ) {
            itemsIndexed(state.sections) { row, section ->
                Column(Modifier.fillMaxWidth().height(u * 0.532f)) {
                    Box(
                        Modifier.height(u * 0.073f).padding(start = u * 0.056f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Px(section.title, sp(u * 0.05f), TextMain, bold = true, letterSpacing = 0.5.sp)
                    }
                    LazyRow(
                        state = rowStates[row],
                        modifier = Modifier.height(u * 0.431f),
                        contentPadding = PaddingValues(
                            start = u * 0.08f,
                            end = screenW * 0.25f,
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
private fun RowScrollBar(rs: LazyListState, cols: Int, u: Dp, screenW: Dp) {
    if (cols <= 5) {
        Spacer(Modifier.height(u * 0.009f))
        return
    }
    val thumbW = screenW * (3.4f / cols).coerceIn(0.2f, 0.6f)
    val frac by remember(rs, cols) {
        derivedStateOf {
            val first = rs.layoutInfo.visibleItemsInfo.firstOrNull()
            val idx = if (first == null) 0f else first.index + (-first.offset).toFloat() / first.size.coerceAtLeast(1)
            (idx / (cols - 4).coerceAtLeast(1)).coerceIn(0f, 1f)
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
private fun TileView(tile: SettingsTile, u: Dp, focused: Boolean, onTap: () -> Unit) {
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
            if (tile.pro) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .background(Yellow)
                        .padding(horizontal = u * 0.011f, vertical = u * 0.003f),
                ) {
                    Px("PRO", sp(u * 0.02f), Color(0xFF1A1400), bold = true, lineHeightMult = 1.1f)
                }
            }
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

private fun tileGradient(tile: SettingsTile): Brush = when (tile.kind) {
    TileKind.THEME_HORIZON -> Brush.verticalGradient(listOf(Color(0xFFFF8A4C), Color(0xFF6A2BC9)))
    TileKind.THEME_SPADES -> Brush.verticalGradient(listOf(Color(0xFF2B3B8F), Color(0xFF06070E)))
    TileKind.THEME_REVERIE -> Brush.verticalGradient(listOf(Color(0xFF3F6BFF), Color(0xFF0A0C18)))
    TileKind.THEME_WHITE -> Brush.verticalGradient(listOf(Color(0xFFF4F4F8), Color(0xFFD9D9E4)))
    TileKind.LED -> Brush.verticalGradient(listOf(Color(0xFF0B0C12), Color(0xFF0B0C12)))
    else -> Brush.verticalGradient(listOf(Color(tile.color), Color(tile.color).copy(alpha = 0.82f)))
}

@Composable
private fun TileGlyph(kind: TileKind, modifier: Modifier) {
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
            TileKind.LED -> {
                drawRoundRect(
                    Color(0xFF3C4258),
                    Offset(w * 0.05f, h * 0.18f),
                    Size(w * 0.9f, h * 0.64f),
                    androidx.compose.ui.geometry.CornerRadius(w * 0.1f),
                    style = Stroke(w * 0.08f),
                )
                drawRect(Color(0xFF22E6FF), Offset(w * 0.02f, h * 0.28f), Size(w * 0.05f, h * 0.2f))
                drawRect(Color(0xFFFF3B7A), Offset(w * 0.93f, h * 0.52f), Size(w * 0.05f, h * 0.2f))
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
            TileKind.COMMUNITY -> {
                drawCircle(tint, w * 0.16f, Offset(w * 0.3f, h * 0.36f), style = s)
                drawCircle(tint, w * 0.16f, Offset(w * 0.7f, h * 0.36f), style = s)
                drawArc(tint, 200f, 140f, false, Offset(w * 0.12f, h * 0.5f), Size(w * 0.36f, h * 0.36f), style = s)
                drawArc(tint, 200f, 140f, false, Offset(w * 0.52f, h * 0.5f), Size(w * 0.36f, h * 0.36f), style = s)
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
private fun PanelHost(state: LauncherState, u: Dp, screenW: Dp) {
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

    val pw = screenW * 0.815f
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
                    if (shown == DeckPanel.GAMEPAD) Brush.verticalGradient(listOf(Color(0xFF05060B), Color(0xFF05060B)))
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
                DeckPanel.NONE -> Unit
            }
        }
    }
}

@Composable
private fun PanelFooter(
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
private fun NavHints(u: Dp) {
    HintKey({ DpadGlyph(u * 0.055f) }, null, u)
    HintLabel("NAVIGA", u)
    Spacer(Modifier.width(u * 0.048f))
    HintKey(null, "A", u, light = true)
    HintLabel("SELEZIONA", u)
}

// ---------------------------------------------------------------- preferenze

@Composable
private fun PreferencesPanel(state: LauncherState, ru: Dp, pw: Dp) {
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
            }

            SectionHeader("GENERALE", u)
            PrefRow(0, state.prefFocus, mark(0), u) {
                Column {
                    Px("LINGUA", sp(u * 0.019f), TextDim)
                    Spacer(Modifier.height(u * 0.008f))
                    SelectBox(state.language, u, pw * 0.38f)
                }
            }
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
                "*ANDROID RICHIEDE CHE GAMEDECK SIA CONFIGURATO COME LAUNCHER PRINCIPALE PER AVVIARE LE SCORCIATOIE DA ALTRE APP.",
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
            PrefRow(10, state.prefFocus, mark(10), u) {
                NavGlyphRow(listOf("●", "●", "●", "●"), state.navButtons == 2, u)
            }
            PrefRow(11, state.prefFocus, mark(11), u) {
                RadioRow(state.navButtons == 3, "LB, LT, RB, RT", u)
            }
            PrefRow(12, state.prefFocus, mark(12), u) {
                RadioRow(state.navButtons == 4, "L1, L2, R1, R2", u)
            }

            Spacer(Modifier.height(u * 0.018f))
            SectionHeader("ORIENTAMENTO", u)
            PrefRow(13, state.prefFocus, mark(13), u) {
                RadioRow(state.orientation == 0, "LANDSCAPE PREDEFINITO", u)
            }
            PrefRow(14, state.prefFocus, mark(14), u) {
                RadioRow(state.orientation == 1, "LANDSCAPE INVERSO", u)
            }
            PrefRow(15, state.prefFocus, mark(15), u) {
                RadioRow(state.orientation == 2, "RILEVAMENTO AUTOMATICO LANDSCAPE", u)
            }

            Spacer(Modifier.height(u * 0.02f))
            PrefRow(16, state.prefFocus, mark(16), u) {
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
private fun SectionHeader(text: String, u: Dp) {
    Px(text, sp(u * 0.022f), TextMain, letterSpacing = 1.sp, bold = true)
    Spacer(Modifier.height(u * 0.014f))
}

@Composable
private fun PrefRow(index: Int, focus: Int, modifier: Modifier, u: Dp, content: @Composable () -> Unit) {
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
private fun SelectBox(text: String, u: Dp, width: Dp) {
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
private fun CheckRow(checked: Boolean, label: String, u: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CheckBox(checked, u)
        Spacer(Modifier.width(u * 0.026f))
        Px(label, sp(u * 0.02f), TextMain, maxLines = 3)
    }
}

@Composable
private fun CheckBox(checked: Boolean, u: Dp) {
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
private fun RadioRow(selected: Boolean, label: String, u: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Radio(selected, u)
        Spacer(Modifier.width(u * 0.026f))
        Px(label, sp(u * 0.02f), TextMain)
    }
}

@Composable
private fun Radio(selected: Boolean, u: Dp) {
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
private fun NavGlyphRow(glyphs: List<String>, selected: Boolean, u: Dp) {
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
private fun Note(text: String, u: Dp, width: Dp) {
    Spacer(Modifier.height(u * 0.008f))
    Px(text, sp(u * 0.014f), TextSoft, maxLines = 4, modifier = Modifier.width(width))
}

// ---------------------------------------------------------------- effetti sonori

@Composable
private fun SoundsPanel(state: LauncherState, ru: Dp, pw: Dp) {
    val u = ru * 1.85f
    val scroll = rememberScrollState()
    val positions = remember { mutableStateMapOf<Int, Int>() }
    val sampleSelection = remember { mutableStateMapOf<Int, Int>() }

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
                        SoundSlider(state.soundVolumes[index], u, pw * 0.22f)
                    }
                    Spacer(Modifier.height(u * 0.012f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlayButton(
                            active = state.playingSound == index,
                            progress = if (state.playingSound == index) state.playingProgress else 0f,
                            u = u,
                        )
                        Spacer(Modifier.width(u * 0.012f))
                        HatchedBar(
                            progress = if (state.playingSound == index) state.playingProgress else 0f,
                            u = u,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(u * 0.012f))
                        Box(Modifier.size(u * 0.026f)) { TrashGlyph() }
                    }
                    Spacer(Modifier.height(u * 0.01f))
                    SampleRow(
                        index = index,
                        prefix = state.soundSamplePrefix[index],
                        selected = sampleSelection[index] ?: 0,
                        u = u,
                        onSelect = { sampleSelection[index] = it },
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
                    .pointerInput(Unit) { detectTapGestures { state.activateSound() } }
                    .padding(u * 0.008f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckBox(state.randomMusic, u)
                Spacer(Modifier.width(u * 0.014f))
                Px("RIPRODUZIONE CASUALE DEI BRANI IMPORTATI", sp(u * 0.018f), TextMain)
            }
        }
        PanelFooter(state, ru, pw) { NavHints(ru) }
    }
}

@Composable
private fun SoundSlider(value: Float, u: Dp, width: Dp) {
    Box(Modifier.width(width).height(u * 0.022f), contentAlignment = Alignment.CenterStart) {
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
private fun PlayButton(active: Boolean, progress: Float, u: Dp) {
    Box(
        Modifier
            .size(u * 0.038f)
            .clip(CircleShape)
            .background(if (active) Cyan else Color(0xFF22C4E8)),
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
private fun HatchedBar(progress: Float, u: Dp, modifier: Modifier = Modifier) {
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
private fun TrashGlyph() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val c = Color(0xFF8E98BE)
        drawRoundRect(c, Offset(w * 0.18f, h * 0.22f), Size(w * 0.64f, h * 0.66f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f), style = Stroke(w * 0.08f))
        drawLine(c, Offset(w * 0.1f, h * 0.18f), Offset(w * 0.9f, h * 0.18f), w * 0.09f, StrokeCap.Round)
        drawLine(c, Offset(w * 0.38f, h * 0.34f), Offset(w * 0.38f, h * 0.74f), w * 0.07f)
        drawLine(c, Offset(w * 0.62f, h * 0.34f), Offset(w * 0.62f, h * 0.74f), w * 0.07f)
    }
}

@Composable
private fun SampleRow(
    index: Int,
    prefix: String,
    selected: Int,
    u: Dp,
    onSelect: (Int) -> Unit,
) {
    val names = listOf("NESSUNO") + if (prefix.isEmpty())
        listOf("B-BIT", "AMBIENT", "BATTLE", "CARTOON", "CATHEDRAL", "CHIP")
    else
        (1..6).map { "$prefix$it" }

    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(u * 0.05f)
                .clip(RoundedCornerShape(u * 0.01f))
                .background(Color(0xFF18205A))
                .border(1.dp, Color(0xFF2C3C86), RoundedCornerShape(u * 0.01f)),
            contentAlignment = Alignment.Center,
        ) { Px("+", sp(u * 0.026f), Color(0xFFB9C6FF)) }
        Spacer(Modifier.width(u * 0.012f))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(u * 0.008f),
            contentPadding = PaddingValues(end = u * 0.02f),
        ) {
            items(names.size) { i ->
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
                    Px(names[i], sp(u * 0.011f), TextDim, maxLines = 1)
                }
            }
        }
    }
}

private fun sampleBrush(category: Int, index: Int): Brush {
    val palette = listOf(
        Color(0xFF3B2A16), Color(0xFF8B3BE0), Color(0xFFE04B3B), Color(0xFF3BC7E0),
        Color(0xFF8CE03B), Color(0xFFE0B33B), Color(0xFFE03B8C), Color(0xFF3B6BE0),
    )
    val base = palette[(category * 3 + index) % palette.size]
    return Brush.linearGradient(listOf(base, base.copy(alpha = 0.55f), Color(0xFF1A2A6A)))
}

// ---------------------------------------------------------------- cartelle

@Composable
private fun FoldersPanel(state: LauncherState, ru: Dp, pw: Dp, screenW: Dp) {
    val u = ru * 1.85f
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).padding(start = pw * 0.05f, end = pw * 0.04f, top = u * 0.04f)) {
            Column(Modifier.weight(1f)) {
                FolderRow(0, state.folderFocus, u) { CheckRow(state.foldersEnabled, "ABILITA CARTELLE", u) }
                Spacer(Modifier.height(u * 0.03f))
                Px("INCLUDI CARTELLA", sp(u * 0.024f), TextMain, bold = true)
                Spacer(Modifier.height(u * 0.022f))
                FolderRow(1, state.folderFocus, u) { CheckRow(state.folderAll, "TUTTI", u) }
                FolderRow(2, state.folderFocus, u) { CheckRow(state.folderFavorites, "APP PREFERITE", u) }
                FolderRow(3, state.folderFocus, u) { CheckRow(state.folderShortcuts, "SCORCIATOIE", u) }
                Spacer(Modifier.height(u * 0.018f))
                Px(
                    "*ANDROID RICHIEDE CHE GAMEDECK SIA CONFIGURATO COME LAUNCHER PRINCIPALE PER AVVIARE LE SCORCIATOIE DA ALTRE APP.",
                    sp(u * 0.014f),
                    TextSoft,
                    maxLines = 4,
                    modifier = Modifier.width(pw * 0.32f),
                )
                Spacer(Modifier.height(u * 0.012f))
                Px(
                    "**LE CARTELLE FUNZIONANO INSIEME ALLE PIATTAFORME CONFIGURATE DALL'ACCESSORIO RETRO GAME LOADER.",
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
                Spacer(Modifier.height(u * 0.02f))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(u * 0.006f))
                        .background(Yellow)
                        .padding(horizontal = u * 0.016f, vertical = u * 0.008f),
                ) {
                    Px("QUESTA È UNA MODALITÀ DEMO", sp(u * 0.016f), Color(0xFF1A1400), bold = true)
                }
            }
        }
        PanelFooter(state, ru, pw) {
            NavHints(ru)
            Spacer(Modifier.width(u * 0.03f))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .border(2.dp, Yellow, RoundedCornerShape(50))
                    .background(Color(0x22FFD93D))
                    .pointerInput(Unit) { detectTapGestures { state.toast = "IN ARRIVO" } }
                    .padding(horizontal = u * 0.014f, vertical = u * 0.008f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HintKey(null, "Y", ru, light = true)
                HintLabel("OTTIENI PRO PASS", ru)
            }
        }
    }
}

@Composable
private fun FolderRow(index: Int, focus: Int, u: Dp, content: @Composable () -> Unit) {
    val focused = focus == index
    Row(
        Modifier
            .clip(RoundedCornerShape(u * 0.006f))
            .background(if (focused) Color(0x14FFFFFF) else Color.Transparent)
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
private fun FoldersPreview(u: Dp, width: Dp) {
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
                Px("GAMEDECK", sp(u * 0.008f), TextDim)
                Spacer(Modifier.weight(1f))
                Px("NAVIGA   X OPZIONI   A GIOCA", sp(u * 0.008f), TextDim)
            }
        }
    }
}

// ---------------------------------------------------------------- tester gamepad

@Composable
private fun GamepadPanel(state: LauncherState, ru: Dp, pw: Dp) {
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
        }

        // D-pad
        val dpadX = w * 0.06f
        val dpadY = h * 0.42f
        val dpadW = w * 0.2f
        GamepadDpad(state, u, Modifier.offset(x = dpadX, y = dpadY).width(dpadW).height(dpadW * 0.95f))

        // Stick sinistro
        GamepadStick(state.stickL, u, Modifier.offset(x = w * 0.3f, y = h * 0.42f).size(dpadW * 0.9f))
        // Polar
        Box(Modifier.offset(x = w * 0.5f, y = h * 0.5f).size(u * 0.04f), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(u * 0.026f)
                    .clip(CircleShape)
                    .background(Color(0xFFD8D8D8))
            )
        }
        Px("Polare", sp(u * 0.016f), TextDim, modifier = Modifier.offset(x = w * 0.49f, y = h * 0.57f))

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
private fun GamepadKey(label: String, pressed: Boolean, u: Dp, modifier: Modifier) {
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
private fun GamepadDpad(state: LauncherState, u: Dp, modifier: Modifier) {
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
private fun GamepadStick(stick: Offset, u: Dp, modifier: Modifier) {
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
private fun FaceButton(label: String, pressed: Boolean, u: Dp, modifier: Modifier) {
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
private fun InfoPanel(state: LauncherState, ru: Dp, pw: Dp) {
    val u = ru * 1.85f
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).padding(start = pw * 0.06f, top = u * 0.06f)) {
            Px("GAMEDECK", sp(u * 0.04f), TextMain, bold = true)
            Spacer(Modifier.height(u * 0.02f))
            InfoLine("VERSIONE", "0.1.0", u)
            InfoLine("NAVIGAZIONE", "GAMEPAD (L1/R1, D-PAD, A/B/X/Y)", u)
            InfoLine("PERMESSI", "NESSUNO", u)
            InfoLine("RETE", "NESSUNA", u)
            InfoLine("PREFERITI E IMPOSTAZIONI", "SOLO IN LOCALE", u)
            Spacer(Modifier.height(u * 0.02f))
            Px(
                "L'APP DISEGNA LA PROPRIA BARRA DI STATO E NON ACCEDE A INTERNET.",
                sp(u * 0.016f),
                TextSoft,
                maxLines = 3,
            )
        }
        PanelFooter(state, ru, pw) { NavHints(ru) }
    }
}

@Composable
private fun InfoLine(label: String, value: String, u: Dp) {
    Row(Modifier.padding(vertical = u * 0.008f)) {
        Box(Modifier.width(u * 0.28f)) { Px(label, sp(u * 0.019f), TextDim) }
        Px(value, sp(u * 0.019f), TextMain)
    }
}

// ---------------------------------------------------------------- toast

@Composable
private fun ToastBox(text: String, u: Dp) {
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
private fun sp(value: Dp): TextUnit = with(LocalDensity.current) { value.toSp() }

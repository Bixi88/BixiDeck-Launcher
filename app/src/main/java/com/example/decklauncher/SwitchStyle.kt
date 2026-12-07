package com.example.decklauncher

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as colorLerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * TEMA "SWITCH"
 * Tutto il layout alternativo della home vive in questo file: le altre schermate (Accessori, pannelli)
 * restano quelle di sempre e prendono solo i colori del tema.
 *
 *  - tile quadrate e basse; quella selezionata è più larga e LUNGA, con bordo doppio nel colore d'accento;
 *  - il titolo parte subito a destra della tile selezionata, sopra le tile quadrate (che lasciano spazio);
 *  - niente riflessi;
 *  - barra in alto con tre icone (Preferiti, Raccolta, Accessori): il nome compare solo sotto l'icona attiva;
 *  - sfondo orizzontale del gioco selezionato (scaricato e tenuto in cache), con ripiego sfocato.
 */

/** Vero quando è attivo il tema Switch. */
internal val LocalSwitchStyle = compositionLocalOf { false }

// ---------------------------------------------------------------- geometria

/**
 * Geometria delle tile in pixel, funzione di UNA sola posizione animata (`pos`, frazionaria),
 * come [CardGeo], ma con tile quadrate (lato wn) e selezionata più larga (ws) e lunga (hs).
 * Tutte le tile condividono la stessa linea centrale verticale: la selezionata sporge sopra e sotto.
 */
internal class SwitchGeo(val u: Float, val cs: Float) {
    val wn = u * 0.205f * cs
    val ws = wn * 1.14f
    val hs = ws * 1.38f
    val gap = u * 0.022f
    val anchor = u * 0.139f
    val cy = u * 0.515f

    /** Bordo superiore delle tile quadrate (il titolo sta sopra questa linea). */
    val topUn = cy - wn / 2f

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
    fun w(i: Int, pos: Float): Float = wn + (ws - wn) * weight(i, pos)
    fun h(i: Int, pos: Float): Float = wn + (hs - wn) * weight(i, pos)
    fun top(i: Int, pos: Float): Float = cy - h(i, pos) / 2f
}

// ---------------------------------------------------------------- corpo (Preferiti / Raccolta)

@Composable
internal fun SwitchCollectionBody(state: LauncherState, u: Dp, screenW: Dp, tab: Int) {
    val items = state.visibleFor(tab)
    val active = state.tab == tab
    // Durante l'uscita dalla scheda il corpo vecchio non deve rincorrere la nuova selezione
    var held by remember { mutableIntStateOf(state.selected) }
    SideEffect { if (active && held != state.selected) held = state.selected }
    val sel = (if (active) state.selected else held).coerceIn(0, (items.size - 1).coerceAtLeast(0))

    val density = LocalDensity.current
    val cs = when (state.cardSize) {
        0 -> 0.88f
        2 -> 1.12f
        else -> 1f
    }
    val geo = remember(u, cs) { SwitchGeo(with(density) { u.toPx() }, cs) }
    val pos = remember { Animatable(sel.toFloat()) }
    LaunchedEffect(sel, items.size) {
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
            val x = geo.x(i, ps)
            val y = geo.top(i, ps)
            if (off.x >= x && off.x <= x + geo.w(i, ps) && off.y >= y && off.y <= y + geo.h(i, ps)) found = i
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
            SwitchTitle(sel, items.getOrNull(sel)?.label.orEmpty(), geo, u, screenW)
        }
        if (tab == 1 && state.foldersEnabled && state.folders.size > 1) {
            FolderChips(state, u, Modifier.align(Alignment.TopEnd))
        }

        val last = (firstIndex + count).coerceAtMost(items.size - 1)
        for (i in firstIndex..last) {
            val e = items[i]
            key(e.id) {
                SwitchCard(
                    entry = e,
                    index = i,
                    pos = pos,
                    geo = geo,
                    repo = state.repo,
                    coverTick = state.coverTick,
                    favorite = tab != 0 && e.id in state.favorites,
                    u = u,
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

/**
 * Titolo: parte subito a destra della tile selezionata e sta sopra le tile quadrate,
 * che essendo più basse lasciano lo spazio per le lettere. Scivola lateralmente al cambio di selezione.
 */
@Composable
internal fun SwitchTitle(sel: Int, title: String, geo: SwitchGeo, u: Dp, screenW: Dp) {
    val density = LocalDensity.current
    val x = with(density) { (geo.anchor + geo.ws + geo.gap).toDp() }
    val boxH = u * 0.075f
    val y = with(density) { geo.topUn.toDp() } - boxH - u * 0.012f
    val w = (screenW - x - u * 0.05f).coerceAtLeast(u * 0.2f)
    AnimatedContent(
        targetState = sel to title,
        modifier = Modifier
            .offset(x = x, y = y)
            .height(boxH)
            .width(w),
        contentAlignment = Alignment.BottomStart,
        transitionSpec = {
            val dir = if (targetState.first >= initialState.first) 1 else -1
            (fadeIn(tween(200, delayMillis = 70)) +
                slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { dir * it / 12 }) togetherWith
                (fadeOut(tween(110)) +
                    slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -dir * it / 12 }) using
                SizeTransform(clip = false) { _, _ -> snap() }
        },
        label = "swTitle",
    ) { pair ->
        Px(pair.second, sp(u * 0.05f), TextMain, bold = true, modifier = Modifier.width(w))
    }
}

// ---------------------------------------------------------------- tile

@Composable
internal fun SwitchCard(
    entry: AppEntry,
    index: Int,
    pos: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    geo: SwitchGeo,
    repo: AppRepository,
    coverTick: Int,
    favorite: Boolean,
    u: Dp,
) {
    val icon by produceState<AppIcon?>(null, entry.id, coverTick) {
        value = withContext(Dispatchers.Default) { repo.loadIcon(entry) }
    }
    val iconAlpha by animateFloatAsState(if (icon != null) 1f else 0f, tween(200), label = "swIconA")
    // 0 = non selezionata, 1 = selezionata
    val p by remember(index, pos, geo) { derivedStateOf { geo.weight(index, pos.value) } }
    val shape = RoundedCornerShape(u * 0.014f)
    val cornerPx = geo.u * 0.014f

    Box(
        Modifier
            // Dimensione e posizione seguono la stessa `pos`: nessuna interazione con il resto del layout
            .layout { measurable, _ ->
                val ps = pos.value
                val w = geo.w(index, ps).roundToInt().coerceAtLeast(1)
                val h = geo.h(index, ps).roundToInt().coerceAtLeast(1)
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { placeable.place(0, 0) }
            }
            .graphicsLayer {
                val ps = pos.value
                translationX = geo.x(index, ps)
                translationY = geo.top(index, ps)
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
        ) {
            CardFace(entry, icon, u, iconAlpha)
            if (favorite) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(u * 0.01f)
                        .size(u * 0.045f)
                        .clip(CircleShape)
                        .background(Color(0xCC000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Px("★", sp(u * 0.027f), Yellow)
                }
            }
        }
        // Bordo: filo chiaro su tutte, doppio bordo con alone nel colore d'accento sulla selezionata
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val pv = p
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.16f * (1f - pv)),
                        cornerRadius = CornerRadius(cornerPx),
                        style = Stroke(1.5.dp.toPx()),
                    )
                    if (pv > 0.01f) {
                        val accent = Cyan
                        val bw = geo.u * 0.0075f
                        val gap = geo.u * 0.0045f
                        val off = gap + bw / 2f
                        val glowSteps = 6
                        val glowR = geo.u * 0.04f
                        for (k in 1..glowSteps) {
                            val f = k / glowSteps.toFloat()
                            val grow = off + bw / 2f + glowR * f
                            drawRoundRect(
                                color = accent.copy(alpha = pv * (1f - f) * (1f - f) * 0.16f),
                                topLeft = Offset(-grow, -grow),
                                size = Size(size.width + grow * 2f, size.height + grow * 2f),
                                cornerRadius = CornerRadius(cornerPx + grow),
                            )
                        }
                        drawRoundRect(
                            color = accent.copy(alpha = pv),
                            topLeft = Offset(-off, -off),
                            size = Size(size.width + off * 2f, size.height + off * 2f),
                            cornerRadius = CornerRadius(cornerPx + off),
                            style = Stroke(bw),
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = pv),
                            cornerRadius = CornerRadius(cornerPx),
                            style = Stroke(geo.u * 0.0025f),
                        )
                    }
                }
        )
    }
}

// ---------------------------------------------------------------- barra in alto

/**
 * Sostituisce la barra a pillola: L1, tondino BixiDeck, separatore e tre icone.
 * Il nome della sezione compare SOTTO l'icona attiva e solo per quella.
 */
@Composable
internal fun SwitchTopBar(state: LauncherState, u: Dp, modifier: Modifier = Modifier) {
    val cell = u * 0.075f
    Row(
        modifier.padding(start = u * 0.06f, top = u * 0.05f),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.height(cell), contentAlignment = Alignment.Center) { ShoulderChip("L1", u) }
        Spacer(Modifier.width(u * 0.03f))
        Box(
            Modifier
                .size(cell)
                .clip(CircleShape)
                .background(Color(0xFF2A2F45))
                .border(1.5.dp, Color(0xFF55608F), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Px("B", sp(u * 0.04f), TextMain, bold = true)
        }
        Spacer(Modifier.width(u * 0.025f))
        Box(
            Modifier
                .padding(top = u * 0.01f)
                .width(1.5.dp)
                .height(cell - u * 0.02f)
                .background(Color(0x66FFFFFF))
        )
        Spacer(Modifier.width(u * 0.025f))
        state.tabNames.forEachIndexed { i, name ->
            SwitchTabIcon(i, name, i == state.tab, u) { state.goToTab(i) }
            if (i < state.tabNames.lastIndex) Spacer(Modifier.width(u * 0.02f))
        }
        Spacer(Modifier.width(u * 0.03f))
        Box(Modifier.height(cell), contentAlignment = Alignment.Center) { ShoulderChip("R1", u) }
    }
}

@Composable
internal fun SwitchTabIcon(index: Int, name: String, active: Boolean, u: Dp, onTap: () -> Unit) {
    val t by animateFloatAsState(if (active) 1f else 0f, tween(220, easing = FastOutSlowInEasing), label = "swTab")
    val cell = u * 0.075f
    Column(
        Modifier.pointerInput(Unit) { detectTapGestures { onTap() } },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(cell)) {
            val w = size.width
            if (t > 0.01f) {
                drawCircle(
                    Cyan.copy(alpha = t),
                    radius = w / 2f - w * 0.04f,
                    center = Offset(w / 2f, w / 2f),
                    style = Stroke(w * 0.07f),
                )
            }
            val g = w * 0.44f
            switchGlyph(index, (w - g) / 2f, (w - g) / 2f, g, colorLerp(Color(0xFF9AA2BD), Color.White, t))
        }
        // Nome: visibile solo con l'icona in focus, centrato sotto di essa (può essere più largo dell'icona)
        Box(
            Modifier
                .width(cell)
                .height(u * 0.05f)
                .graphicsLayer { alpha = t },
            contentAlignment = Alignment.TopCenter,
        ) {
            Px(
                name,
                sp(u * 0.03f),
                TextMain,
                bold = true,
                letterSpacing = 1.sp,
                modifier = Modifier.wrapContentWidth(Alignment.CenterHorizontally, unbounded = true),
            )
        }
    }
}

/** Icone disegnate a mano (come tutti i glifi del progetto): 0 stella, 1 griglia, 2 ingranaggio. */
private fun DrawScope.switchGlyph(index: Int, ox: Float, oy: Float, g: Float, color: Color) {
    when (index) {
        0 -> {
            val cx = ox + g / 2f
            val cy = oy + g * 0.54f
            val big = g * 0.5f
            val small = big * 0.46f
            val star = Path().apply {
                for (k in 0 until 10) {
                    val a = -PI / 2.0 + k * PI / 5.0
                    val r = if (k % 2 == 0) big else small
                    val px = cx + (r * cos(a)).toFloat()
                    val py = cy + (r * sin(a)).toFloat()
                    if (k == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(star, color, style = Fill)
            drawPath(star, color, style = Stroke(g * 0.08f, join = StrokeJoin.Round))
        }
        1 -> {
            val gap = g * 0.12f
            val cell = (g - gap) / 2f
            val r = CornerRadius(g * 0.1f)
            for (row in 0..1) for (col in 0..1) {
                drawRoundRect(
                    color,
                    Offset(ox + col * (cell + gap), oy + row * (cell + gap)),
                    Size(cell, cell),
                    r,
                )
            }
        }
        else -> {
            val c = Offset(ox + g / 2f, oy + g / 2f)
            val ring = g * 0.27f
            drawCircle(color, ring, c, style = Stroke(g * 0.15f))
            for (k in 0 until 8) {
                val a = k * PI / 4.0
                val dx = cos(a).toFloat()
                val dy = sin(a).toFloat()
                drawLine(
                    color,
                    Offset(c.x + dx * (ring + g * 0.05f), c.y + dy * (ring + g * 0.05f)),
                    Offset(c.x + dx * g * 0.5f, c.y + dy * g * 0.5f),
                    strokeWidth = g * 0.17f,
                    cap = StrokeCap.Butt,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- sfondo

private class BackdropSource(val photo: ImageBitmap?, val icon: AppIcon?)

/**
 * Sfondo della home nel tema Switch: l'immagine orizzontale del gioco selezionato.
 * Ordine: cache su disco, poi (dopo una breve attesa, così lo scorrimento veloce non scarica nulla)
 * ricerca online. Per le app senza immagine (o senza rete) si ripiega sull'icona ingrandita e sfocata.
 */
@Composable
internal fun SwitchBackdropHost(state: LauncherState, modifier: Modifier = Modifier) {
    val visible = state.tab != LauncherState.TAB_SETTINGS
    val current = state.visibleFor(state.tab).getOrNull(state.selected)
    var last by remember { mutableStateOf<AppEntry?>(null) }
    SideEffect { if (current != null && last?.id != current.id) last = current }
    val entry = current ?: last

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(300)),
        exit = fadeOut(tween(200)),
    ) {
        SwitchBackdrop(state, entry)
    }
}

@Composable
private fun SwitchBackdrop(state: LauncherState, entry: AppEntry?) {
    val repo = state.repo
    val icon by produceState<AppIcon?>(null, entry?.id, state.coverTick) {
        value = if (entry == null) null else withContext(Dispatchers.Default) { repo.loadIcon(entry) }
    }
    val photo by produceState<ImageBitmap?>(null, entry?.id, state.dynamicBackdrop) {
        val e = entry
        if (e == null || !state.dynamicBackdrop) {
            value = null
            return@produceState
        }
        // 1) cache su disco: subito
        val cached = withContext(Dispatchers.IO) { repo.loadBackdrop(e.id) }
        value = cached?.asImageBitmap()
        if (cached != null) return@produceState
        // 2) online, ma solo se la selezione si ferma
        delay(450)
        val fetched = withContext(Dispatchers.IO) { repo.fetchBackdrop(e, true) }
        value = fetched?.asImageBitmap()
    }
    val source = remember(photo, icon) { BackdropSource(photo, icon) }

    Box(Modifier.fillMaxSize()) {
        Crossfade(targetState = source, animationSpec = tween(450), label = "swBackdrop") { src ->
            BackdropLayer(src)
        }
        // Velo: scurisce in alto (barra), un poco al centro (tile) e molto in basso (comandi)
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x99000000),
                        0.3f to Color(0x33000000),
                        0.62f to Color(0x4D000000),
                        1f to Color(0xEB000000),
                    )
                )
        )
    }
}

@Composable
private fun BackdropLayer(src: BackdropSource) {
    Box(Modifier.fillMaxSize()) {
        val ph = src.photo
        val ic = src.icon
        if (ph != null) {
            Image(
                bitmap = ph,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (ic != null) {
            // Ripiego: l'icona ridotta a pochi pixel e ingrandita (filtro morbido = sfocatura)
            val tiny = remember(ic) {
                try {
                    Bitmap.createScaledBitmap(ic.image.asAndroidBitmap(), 24, 24, true).asImageBitmap()
                } catch (e: Exception) {
                    null
                }
            }
            Box(Modifier.fillMaxSize().background(ic.color))
            if (tiny != null) {
                Image(
                    bitmap = tiny,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Low,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

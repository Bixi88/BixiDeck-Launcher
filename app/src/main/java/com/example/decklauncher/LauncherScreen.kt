package com.example.decklauncher

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val BgTop = Color(0xFF030A3A)
private val BgBottom = Color(0xFF0A2BD6)
private val Soft = Color(0xFF8FA2FF)

@Composable
fun LauncherScreen(state: LauncherState, repo: AppRepository) {
    // Ricarica la lista app (fuori dal main thread) a ogni onResume
    LaunchedEffect(state.refreshTick) {
        val list = withContext(Dispatchers.Default) { repo.loadApps() }
        state.updateApps(list)
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, BgBottom)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Unità di misura: scala con lo schermo, sia in orizzontale sia in verticale
        val screenW = maxWidth
        val u: Dp = minOf(maxHeight, screenW * 0.5f)
        val side = screenW * 0.06f
        val items = state.visible
        val listState = rememberLazyListState()

        LaunchedEffect(state.selected, state.tab, items.size) {
            if (items.isNotEmpty()) listState.animateScrollToItem(state.selected.coerceAtMost(items.size - 1))
        }

        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(u * 0.05f))
            TabBar(state, u)

            Spacer(Modifier.height(u * 0.07f))
            BasicText(
                text = state.current?.label.orEmpty(),
                modifier = Modifier.padding(horizontal = side),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(color = Color.White, fontWeight = FontWeight.Bold, fontSize = sp(u * 0.06f)),
            )

            Spacer(Modifier.height(u * 0.03f))
            Box(Modifier.fillMaxWidth().height(u * 0.62f)) {
                LazyRow(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = side, end = screenW * 0.6f),
                    horizontalArrangement = Arrangement.spacedBy(u * 0.035f),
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
                    BasicText(
                        text = if (state.tab == 0) "Nessun preferito: premi X (o tieni premuto) su un'app" else "Nessuna app",
                        modifier = Modifier.align(Alignment.Center),
                        style = TextStyle(color = Soft, fontSize = sp(u * 0.04f), textAlign = TextAlign.Center),
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            HintBar(u, side)
        }
    }
}

@Composable
private fun TabBar(state: LauncherState, u: Dp) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KeyChip("L1", u)
        state.tabNames.forEachIndexed { i, name ->
            val active = i == state.tab
            Column(
                Modifier
                    .padding(horizontal = u * 0.04f)
                    .pointerInput(i) { detectTapGestures { state.goToTab(i) } },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BasicText(
                    text = name,
                    style = TextStyle(
                        color = if (active) Color.White else Soft,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        fontSize = sp(u * 0.035f),
                        letterSpacing = TextUnit(1.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                    ),
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier
                        .width(u * 0.1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) Color.White else Color.Transparent)
                )
            }
        }
        KeyChip("R1", u)
    }
}

@Composable
private fun KeyChip(label: String, u: Dp) {
    Box(
        Modifier
            .width(u * 0.07f)
            .height(u * 0.05f)
            .border(1.dp, Soft, RoundedCornerShape(50)),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = TextStyle(color = Soft, fontSize = sp(u * 0.028f)))
    }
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
    val big = u * 0.40f
    val small = u * 0.29f
    val size by animateDpAsState(if (selected) big else small, tween(160), label = "size")
    val cardH = size * 1.15f
    val top = (big - size) * 0.6f

    Column(
        Modifier
            .width(size)
            .fillMaxHeight()
            .padding(top = top)
            .pointerInput(app.packageName) {
                detectTapGestures(onTap = { onTap() }, onLongPress = { onLongPress() })
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(cardH)
                .then(if (selected) Modifier.border(3.dp, Color.White, RoundedCornerShape(u * 0.03f)) else Modifier)
        ) {
            CardFace(app, icon, u)
            if (favorite) {
                BasicText(
                    "\u2605",
                    modifier = Modifier.align(Alignment.TopEnd).padding(u * 0.015f),
                    style = TextStyle(color = Color(0xFFFFD84A), fontSize = sp(u * 0.04f)),
                )
            }
        }

        // Riflesso
        Box(
            Modifier
                .fillMaxWidth()
                .height(cardH * 0.3f)
                .padding(top = 4.dp)
                .clipToBounds()
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .height(cardH)
                    .graphicsLayer { scaleY = -1f; alpha = 0.25f }
            ) { CardFace(app, icon, u) }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, BgBottom)))
            )
        }
    }
}

@Composable
private fun CardFace(app: AppEntry, icon: AppIcon?, u: Dp) {
    val base = icon?.color ?: Color(0xFF0C1A66)
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(u * 0.03f))
            .background(Brush.verticalGradient(listOf(base, Color(0xFF050E4A)))),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon.image,
                contentDescription = app.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(u * 0.04f),
            )
        } else {
            BasicText(
                app.label.take(1).uppercase(),
                style = TextStyle(color = Color.White, fontSize = sp(u * 0.12f), fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun HintBar(u: Dp, side: Dp) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = side).padding(bottom = u * 0.03f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            "DECK LAUNCHER",
            style = TextStyle(color = Soft, fontSize = sp(u * 0.03f)),
        )
        Spacer(Modifier.weight(1f))
        Hint("\u2725", "NAVIGA", u)
        Spacer(Modifier.width(u * 0.04f))
        Hint("X", "PREFERITO", u)
        Spacer(Modifier.width(u * 0.04f))
        Hint("Y", "CASUALE", u)
        Spacer(Modifier.width(u * 0.04f))
        Hint("A", "GIOCA", u)
    }
}

@Composable
private fun Hint(glyph: String, label: String, u: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(u * 0.055f).border(1.dp, Soft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(glyph, style = TextStyle(color = Color.White, fontSize = sp(u * 0.03f)))
        }
        Spacer(Modifier.width(u * 0.015f))
        BasicText(label, style = TextStyle(color = Color.White, fontSize = sp(u * 0.028f)))
    }
}

/** Dp -> Sp coerente con la densità (ignora la scala font di sistema per mantenere il layout). */
@Composable
private fun sp(value: Dp): TextUnit = with(LocalDensity.current) { value.toSp() }

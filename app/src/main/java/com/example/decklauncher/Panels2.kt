package com.example.decklauncher

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------- pannello a elenco generico

@Composable
internal fun ListPanel(state: LauncherState, p: DeckPanel, ru: Dp, pw: Dp) {
    val u = ru * 1.85f
    val density = LocalDensity.current
    val rows = state.panelRows(p)
    val scroll = rememberScrollState()
    val positions = remember { mutableStateMapOf<Int, Int>() }

    LaunchedEffect(state.listFocus) {
        positions[state.listFocus]?.let { y ->
            val off = with(density) { (u * 0.22f).toPx() }.toInt()
            scroll.animateScrollTo((y - off).coerceAtLeast(0))
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(start = pw * 0.07f, end = pw * 0.06f, top = u * 0.05f, bottom = u * 0.1f)
        ) {
            if (p == DeckPanel.OPTIONS) {
                state.optionsTarget?.let { e ->
                    Px(e.label, sp(u * 0.028f), TextMain, bold = true)
                    Px(
                        when (e.kind) {
                            EntryKind.APP -> "ANDROID"
                            EntryKind.ROM -> e.platform
                            EntryKind.SHORTCUT -> "SCORCIATOIA"
                        },
                        sp(u * 0.017f),
                        TextDim,
                    )
                    Spacer(Modifier.height(u * 0.03f))
                }
            }
            var fi = 0
            var ri = 0
            while (ri < rows.size) {
                val r = rows[ri]
                ri++
                when (r) {
                    is PRow.Header -> {
                        Spacer(Modifier.height(u * 0.012f))
                        SectionHeader(r.text, u)
                    }
                    is PRow.Note -> Note(r.text, u, pw * 0.8f)
                    is PRow.Info -> InfoRow(r.label, r.value, u)
                    is PRow.Cover -> CoverPreview(state, r.entry, u)
                    is PRow.CardPreview -> {
                        // Le righe che seguono stanno a sinistra, il mockup della schermata a destra
                        val group = rows.subList(ri, minOf(ri + r.span, rows.size))
                        ri += group.size
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                for (g in group) {
                                    val idx = fi++
                                    FocusableRow(idx, state, positions, u) { focused -> RowContent(state, g, focused, u, pw) }
                                }
                            }
                            Spacer(Modifier.width(u * 0.02f))
                            HomeMock(state, r.size, u, pw * 0.4f)
                        }
                    }
                    else -> {
                        val idx = fi++
                        FocusableRow(idx, state, positions, u) { focused -> RowContent(state, r, focused, u, pw) }
                    }
                }
            }
        }
        PanelFooter(state, ru, pw) { if (p != DeckPanel.OPTIONS) NavHints(ru) }
    }
}

@Composable
private fun FocusableRow(
    idx: Int,
    state: LauncherState,
    positions: MutableMap<Int, Int>,
    u: Dp,
    content: @Composable (Boolean) -> Unit,
) {
    val focused = state.listFocus == idx
    Box(
        Modifier
            .onGloballyPositioned { positions[idx] = it.positionInParent().y.toInt() }
            .fillMaxWidth()
            .padding(vertical = u * 0.004f)
            .pointerInput(idx) { detectTapGestures { state.tapRow(idx) } }
    ) { content(focused) }
}

@Composable
private fun RowContent(state: LauncherState, r: PRow, focused: Boolean, u: Dp, pw: Dp) {
    when (r) {
        is PRow.Check -> ListShell(focused, u) { CheckRow(r.checked, r.label, u) }
        is PRow.Choice -> ListShell(focused, u) {
            Radio(r.selected, u)
            Spacer(Modifier.width(u * 0.026f))
            if (r.dot != null) {
                Box(Modifier.size(u * 0.022f).clip(CircleShape).background(r.dot))
                Spacer(Modifier.width(u * 0.014f))
            }
            Px(r.label, sp(u * 0.02f), TextMain)
        }
        is PRow.Slider -> ListShell(focused, u) {
            Column {
                Px(r.label, sp(u * 0.019f), TextDim)
                Spacer(Modifier.height(u * 0.008f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SoundSlider(r.value, u, pw * 0.4f) { r.onChange(it) }
                    Spacer(Modifier.width(u * 0.016f))
                    Px("${(r.value * 100).toInt()}%", sp(u * 0.018f), TextMain)
                }
            }
        }
        is PRow.Edit -> ListShell(focused, u) { EditField(state, r.label, r.value, u, r.onChange) }
        is PRow.Action -> {
            val shape = RoundedCornerShape(u * 0.008f)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (focused) Color(0xFF1F2DA8) else Color(0xFF111B6E))
                    .then(if (focused) Modifier.border(1.5.dp, Cyan, shape) else Modifier)
                    .padding(horizontal = u * 0.014f, vertical = u * 0.013f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(u * 0.026f)) { RowIconGlyph(r.icon) }
                Spacer(Modifier.width(u * 0.016f))
                Px(r.label, sp(u * 0.02f), TextMain, modifier = Modifier.weight(1f))
                if (r.trailing.isNotEmpty()) {
                    Px(r.trailing, sp(u * 0.017f), TextDim)
                    Spacer(Modifier.width(u * 0.01f))
                }
                if (r.chevron != 0) Box(Modifier.size(u * 0.02f)) { ChevronGlyph(up = r.chevron == 2) }
            }
        }
        else -> Unit
    }
}

@Composable
private fun ListShell(focused: Boolean, u: Dp, content: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(u * 0.006f))
            .background(if (focused) Color(0x1AFFFFFF) else Color.Transparent)
            .padding(horizontal = u * 0.012f, vertical = u * 0.008f),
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
}

@Composable
private fun InfoRow(label: String, value: String, u: Dp) {
    Row(Modifier.fillMaxWidth().padding(vertical = u * 0.007f, horizontal = u * 0.012f)) {
        Px(label, sp(u * 0.017f), TextDim, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(u * 0.012f))
        Px(value, sp(u * 0.018f), TextMain, maxLines = 2, align = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CoverPreview(state: LauncherState, entry: AppEntry, u: Dp) {
    val tick = state.coverTick
    val icon by produceState<AppIcon?>(null, entry.id, tick) {
        value = withContext(Dispatchers.Default) { state.repo.loadIcon(entry) }
    }
    Box(Modifier.fillMaxWidth().padding(vertical = u * 0.01f), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width = u * 0.1f, height = u * 0.152f)
                .clip(RoundedCornerShape(u * 0.01f))
                .border(1.5.dp, Color(0xAAFFFFFF), RoundedCornerShape(u * 0.01f))
        ) { CardFace(entry, icon, u) }
    }
}

/** Mini mockup della schermata iniziale, con la stessa geometria delle carte vere. */
@Composable
private fun HomeMock(state: LauncherState, choice: Int, u: Dp, w: Dp) {
    val theme = DeckThemes[state.themeId.coerceIn(0, DeckThemes.lastIndex)]
    val cs = when (choice) {
        0 -> 0.88f
        2 -> 1.12f
        else -> 1f
    }
    val shape = RoundedCornerShape(u * 0.008f)
    Box(
        Modifier
            .size(width = w, height = w * 0.5625f)
            .clip(shape)
            .border(1.5.dp, Color(0x66FFFFFF), shape)
            .clipToBounds()
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = this.size.width
            val sh = this.size.height
            drawRect(Brush.verticalGradient(listOf(theme.top, theme.mid, theme.glow)))
            // barra in alto: tre schede e orologio
            val barY = sh * 0.075f
            val barH = sh * 0.035f
            val dim = Color(0x66FFFFFF)
            val tabsX = listOf(0.07f, 0.17f, 0.27f)
            for ((k, x) in tabsX.withIndex()) {
                drawRoundRect(
                    if (k == 1) theme.accent else dim,
                    Offset(sw * x, barY), Size(sw * 0.08f, barH), CornerRadius(barH / 2),
                )
            }
            drawRoundRect(dim, Offset(sw * 0.87f, barY), Size(sw * 0.07f, barH), CornerRadius(barH / 2))
            // carte (selezionata a sinistra, le altre più piccole)
            val geo = CardGeo(sh, cs)
            for (i in 0..9) {
                val x = geo.x(i, 0f)
                if (x > sw) break
                val s = geo.scale(i, 0f)
                val cw = geo.ws * s
                val ch = geo.hs * s
                val top = geo.top(i, 0f)
                val sel = i == 0
                val radius = CornerRadius(sh * 0.02f)
                drawRoundRect(
                    Brush.verticalGradient(
                        if (sel) listOf(Color(0xFF4A63D8), Color(0xFF1B2A8A))
                        else listOf(Color(0xFF2B3F9E), Color(0xFF0E1650)),
                        startY = top, endY = top + ch,
                    ),
                    Offset(x, top), Size(cw, ch), radius,
                )
                if (sel) drawRoundRect(theme.accent, Offset(x, top), Size(cw, ch), radius, style = Stroke(sh * 0.012f))
            }
        }
    }
}

@Composable
internal fun CoverPickerPanel(state: LauncherState, ru: Dp, pw: Dp) {
    val u = ru * 1.85f
    val items = state.pickItems
    val idx = state.pickIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val item = items.getOrNull(idx)
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = pw * 0.07f, vertical = u * 0.05f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Px("SCEGLI COPERTINA", sp(u * 0.028f), TextMain, bold = true)
            Px(state.pickQuery.uppercase(), sp(u * 0.017f), TextDim)
            Spacer(Modifier.height(u * 0.02f))
            Row(
                Modifier.fillMaxWidth().weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                PickArrow(true, u) { state.pickMove(-1) }
                Spacer(Modifier.width(u * 0.03f))
                val shape = RoundedCornerShape(u * 0.01f)
                Box(
                    Modifier
                        .size(width = u * 0.24f, height = u * 0.365f)
                        .clip(shape)
                        .border(1.5.dp, Color(0xAAFFFFFF), shape)
                        .pointerInput(Unit) { detectTapGestures { state.pickApply() } }
                ) {
                    if (item != null) {
                        val img = remember(item) { item.bitmap.asImageBitmap() }
                        Image(
                            bitmap = img,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(Color(0xFF111B6E)), contentAlignment = Alignment.Center) {
                            Px(
                                state.pickStatus.ifEmpty { "..." }, sp(u * 0.019f), TextDim,
                                align = TextAlign.Center, maxLines = 3, modifier = Modifier.padding(u * 0.012f),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(u * 0.03f))
                PickArrow(false, u) { state.pickMove(1) }
            }
            Spacer(Modifier.height(u * 0.02f))
            if (item != null) {
                val src = when {
                    item.url.contains("steam") -> "STEAM"
                    item.url.contains("libretro") -> "LIBRETRO"
                    else -> ""
                }
                Px(
                    "${idx + 1} / ${items.size}" + (if (state.pickLoading) " +" else "") +
                        (if (src.isNotEmpty()) "   $src" else ""),
                    sp(u * 0.022f), TextMain, bold = true,
                )
            }
        }
        PanelFooter(state, ru, pw) {
            HintKey({ DpadGlyph(ru * 0.055f) }, null, ru)
            HintLabel("SCORRI", ru)
            Spacer(Modifier.width(ru * 0.048f))
            HintKey(null, "A", ru, light = true)
            HintLabel("APPLICA", ru)
        }
    }
}

@Composable
private fun PickArrow(left: Boolean, u: Dp, onTap: () -> Unit) {
    Box(
        Modifier
            .size(u * 0.06f)
            .clip(CircleShape)
            .background(Color(0x33FFFFFF))
            .pointerInput(Unit) { detectTapGestures { onTap() } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(u * 0.026f)) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                if (left) {
                    moveTo(w * 0.7f, h * 0.1f); lineTo(w * 0.3f, h * 0.5f); lineTo(w * 0.7f, h * 0.9f)
                } else {
                    moveTo(w * 0.3f, h * 0.1f); lineTo(w * 0.7f, h * 0.5f); lineTo(w * 0.3f, h * 0.9f)
                }
            }
            drawPath(path, TextMain, style = Stroke(w * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun EditField(state: LauncherState, label: String, value: String, u: Dp, onChange: (String) -> Unit) {
    val fr = remember { FocusRequester() }
    val fm = LocalFocusManager.current
    LaunchedEffect(state.editTick) {
        if (state.editTick > 0 && state.editing) {
            delay(60)
            try { fr.requestFocus() } catch (e: Exception) { }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Px(label, sp(u * 0.017f), TextDim)
        Spacer(Modifier.height(u * 0.006f))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = TextMain, fontFamily = PixelFamily, fontSize = sp(u * 0.026f)),
            cursorBrush = SolidColor(Cyan),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                state.commitTitle()
                fm.clearFocus()
            }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(fr)
                .onFocusChanged { if (!it.isFocused && state.editing) state.commitTitle() },
        )
        Box(Modifier.fillMaxWidth().height(2.dp).background(if (state.editing) Cyan else Color(0xFF33428F)))
    }
}

// ---------------------------------------------------------------- icone

@Composable
private fun ChevronGlyph(up: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (up) {
                moveTo(w * 0.1f, h * 0.7f); lineTo(w * 0.5f, h * 0.3f); lineTo(w * 0.9f, h * 0.7f)
            } else {
                moveTo(w * 0.1f, h * 0.3f); lineTo(w * 0.5f, h * 0.7f); lineTo(w * 0.9f, h * 0.3f)
            }
        }
        drawPath(path, TextMain, style = Stroke(w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun RowIconGlyph(icon: RowIcon) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val c = TextMain
        val sw = w * 0.11f
        val st = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            RowIcon.PLAY -> {
                // controller stilizzato
                drawRoundRect(c, Offset(w * 0.03f, h * 0.22f), Size(w * 0.94f, h * 0.56f), CornerRadius(w * 0.2f), style = st)
                drawLine(c, Offset(w * 0.25f, h * 0.4f), Offset(w * 0.25f, h * 0.6f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.15f, h * 0.5f), Offset(w * 0.35f, h * 0.5f), sw, StrokeCap.Round)
                drawCircle(c, w * 0.06f, Offset(w * 0.68f, h * 0.45f))
                drawCircle(c, w * 0.06f, Offset(w * 0.8f, h * 0.55f))
            }
            RowIcon.PLUS -> {
                drawCircle(c, w * 0.46f, Offset(w * 0.5f, h * 0.5f), style = st)
                drawLine(c, Offset(w * 0.5f, h * 0.28f), Offset(w * 0.5f, h * 0.72f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.28f, h * 0.5f), Offset(w * 0.72f, h * 0.5f), sw, StrokeCap.Round)
            }
            RowIcon.PRESENT -> {
                drawRoundRect(c, Offset(w * 0.05f, h * 0.2f), Size(w * 0.9f, h * 0.6f), CornerRadius(w * 0.08f), style = st)
                drawRect(c, Offset(w * 0.2f, h * 0.35f), Size(w * 0.18f, h * 0.3f))
                drawLine(c, Offset(w * 0.52f, h * 0.38f), Offset(w * 0.8f, h * 0.38f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.52f, h * 0.6f), Offset(w * 0.8f, h * 0.6f), sw, StrokeCap.Round)
            }
            RowIcon.SORT -> {
                drawLine(c, Offset(w * 0.1f, h * 0.25f), Offset(w * 0.9f, h * 0.25f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.1f, h * 0.5f), Offset(w * 0.7f, h * 0.5f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.1f, h * 0.75f), Offset(w * 0.5f, h * 0.75f), sw, StrokeCap.Round)
            }
            RowIcon.STAR -> {
                val path = Path()
                for (i in 0 until 10) {
                    val a = -PI / 2 + i * PI / 5
                    val r = if (i % 2 == 0) 0.48f else 0.2f
                    val x = w * (0.5f + r * cos(a).toFloat())
                    val y = h * (0.52f + r * sin(a).toFloat())
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, c)
            }
            RowIcon.HIDE -> {
                drawCircle(c, w * 0.42f, Offset(w * 0.5f, h * 0.5f), style = st)
                drawLine(c, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.8f, h * 0.2f), sw, StrokeCap.Round)
            }
            RowIcon.TRASH -> {
                drawRoundRect(c, Offset(w * 0.2f, h * 0.25f), Size(w * 0.6f, h * 0.65f), CornerRadius(w * 0.06f), style = st)
                drawLine(c, Offset(w * 0.1f, h * 0.2f), Offset(w * 0.9f, h * 0.2f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.4f, h * 0.4f), Offset(w * 0.6f, h * 0.75f), sw * 0.8f, StrokeCap.Round)
                drawLine(c, Offset(w * 0.6f, h * 0.4f), Offset(w * 0.4f, h * 0.75f), sw * 0.8f, StrokeCap.Round)
            }
            RowIcon.STORE -> {
                drawLine(c, Offset(w * 0.15f, h * 0.8f), Offset(w * 0.8f, h * 0.2f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.4f, h * 0.2f), Offset(w * 0.8f, h * 0.2f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.8f, h * 0.2f), Offset(w * 0.8f, h * 0.6f), sw, StrokeCap.Round)
            }
            RowIcon.INFO -> {
                drawCircle(c, w * 0.44f, Offset(w * 0.5f, h * 0.5f), style = st)
                drawCircle(c, w * 0.06f, Offset(w * 0.5f, h * 0.3f))
                drawLine(c, Offset(w * 0.5f, h * 0.45f), Offset(w * 0.5f, h * 0.72f), sw, StrokeCap.Round)
            }
            RowIcon.PREFS -> {
                for (i in 0..2) {
                    val y = h * (0.2f + 0.3f * i)
                    drawLine(c, Offset(w * 0.1f, y), Offset(w * 0.9f, y), sw, StrokeCap.Round)
                    drawCircle(c, w * 0.1f, Offset(w * (0.3f + 0.2f * i), y))
                }
            }
            RowIcon.FOLDER -> {
                val path = Path().apply {
                    moveTo(w * 0.08f, h * 0.25f); lineTo(w * 0.4f, h * 0.25f); lineTo(w * 0.5f, h * 0.38f)
                    lineTo(w * 0.92f, h * 0.38f); lineTo(w * 0.92f, h * 0.8f); lineTo(w * 0.08f, h * 0.8f); close()
                }
                drawPath(path, c, style = st)
            }
            RowIcon.IMAGE -> {
                drawRoundRect(c, Offset(w * 0.06f, h * 0.15f), Size(w * 0.88f, h * 0.7f), CornerRadius(w * 0.06f), style = st)
                val path = Path().apply {
                    moveTo(w * 0.12f, h * 0.78f); lineTo(w * 0.4f, h * 0.45f); lineTo(w * 0.6f, h * 0.65f)
                    lineTo(w * 0.72f, h * 0.52f); lineTo(w * 0.9f, h * 0.78f)
                }
                drawPath(path, c, style = Stroke(sw * 0.8f, join = StrokeJoin.Round))
            }
            RowIcon.RESET -> {
                drawArc(c, 40f, 280f, false, Offset(w * 0.12f, h * 0.12f), Size(w * 0.76f, h * 0.76f), style = st)
                drawLine(c, Offset(w * 0.78f, h * 0.1f), Offset(w * 0.8f, h * 0.32f), sw, StrokeCap.Round)
                drawLine(c, Offset(w * 0.78f, h * 0.1f), Offset(w * 0.56f, h * 0.16f), sw, StrokeCap.Round)
            }
            RowIcon.EDIT -> {
                drawLine(c, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.75f, h * 0.25f), sw * 1.4f, StrokeCap.Round)
            }
            RowIcon.SEARCH -> {
                drawCircle(color = c, radius = w * 0.28f, center = Offset(w * 0.42f, h * 0.42f), style = st)
                drawLine(c, Offset(w * 0.63f, h * 0.63f), Offset(w * 0.88f, h * 0.88f), sw * 1.2f, StrokeCap.Round)
            }
            RowIcon.NONE -> Unit
        }
    }
}

// ---------------------------------------------------------------- tester touchscreen

@Composable
internal fun TouchPanel(state: LauncherState, ru: Dp, pw: Dp) {
    val points = remember { mutableStateMapOf<Long, Offset>() }
    var maxPoints by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val radius = with(density) { (ru * 0.05f).toPx() }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        for (c in ev.changes) {
                            if (c.pressed) points[c.id.value] = c.position else points.remove(c.id.value)
                        }
                        if (points.size > maxPoints) maxPoints = points.size
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            points.values.forEach { o ->
                drawCircle(Color(0x442E9BFF), radius * 1.8f, o)
                drawCircle(Color(0xFF2E9BFF), radius, o)
                drawCircle(Color(0xAAFFFFFF), radius * 0.35f, Offset(o.x - radius * 0.3f, o.y - radius * 0.3f))
            }
        }
        Column(Modifier.padding(start = ru * 0.04f, top = ru * 0.04f)) {
            if (points.isEmpty()) {
                Px("TOCCA LO SCHERMO CON UNO O PIÙ DITA", sp(ru * 0.03f), Color(0xFF4DA3FF))
            }
            points.entries.sortedBy { it.key }.forEachIndexed { i, e ->
                Px("${i + 1}: X=${e.value.x.toInt()}, Y=${e.value.y.toInt()}", sp(ru * 0.03f), Color(0xFF4DA3FF))
            }
            Spacer(Modifier.height(ru * 0.01f))
            Px("MASSIMO CONTEMPORANEO: $maxPoints", sp(ru * 0.022f), TextDim)
        }
        Px(
            "B O INDIETRO PER USCIRE",
            sp(ru * 0.022f),
            TextSoft,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = ru * 0.04f),
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(ru * 0.03f)
                .size(ru * 0.08f)
                .clip(CircleShape)
                .background(Color(0xFF1B2160))
                .pointerInput(Unit) { detectTapGestures { state.closePanel() } },
            contentAlignment = Alignment.Center,
        ) { Px("X", sp(ru * 0.04f), TextMain, bold = true) }
    }
}

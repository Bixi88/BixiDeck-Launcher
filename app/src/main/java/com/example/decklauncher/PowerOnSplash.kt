package com.example.decklauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.em
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/*
 * Animazione di accensione (luci, polvere, raggio, logo BIXIDECK).
 * Portata dal mockup BixiDeck__accensione.html: stessi tempi e stessa casualità deterministica.
 * Tutto è disegnato in vettoriale nel Canvas di Compose, quindi il raggio di luce è sempre
 * alla risoluzione nativa dello schermo (nel mockup era una bitmap a 1/10 ingrandita).
 */

private const val SPLASH_END = 4.8f

private fun cl(v: Float) = v.coerceIn(0f, 1f)
private fun ph(t: Float, a: Float, b: Float) = cl((t - a) / (b - a))
private fun io(k: Float): Float = if (k < .5f) 4f * k * k * k else { val q = -2f * k + 2f; 1f - q * q * q / 2f }
private fun outc(k: Float): Float { val q = 1f - k; return 1f - q * q * q }
private fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k
private fun rnd(i: Int): Float {
    val x = sin(i * 127.1 + 3.7) * 43758.5453
    return (x - floor(x)).toFloat()
}

private class Rib(
    val tx: Float, val ty: Float, val r: Float, val a: Float, val t0: Float, val dur: Float,
    val ph: Float, val life: Float, val warm: Boolean, val dx: Float, val dy: Float, val ox: Float, val oy: Float,
)

private class Drift(
    val x: Float, val y: Float, val r: Float, val a: Float, val t0: Float,
    val vx: Float, val vy: Float, val ph: Float, val life: Float, val warm: Boolean,
)

private class BlueBokeh(val x: Float, val y: Float, val r: Float, val p: Float)

private fun yc(x: Float) = .37f - .2f * (x - .5f) + sin((x - .5f) * 7f) * .022f
private fun g3(i: Int) = (rnd(i) + rnd(i + 1) + rnd(i + 2) - 1.5f) / .5f

private fun mkR(i: Int, r: Float, a: Float, spread: Float): Rib {
    val u = (if (rnd(i + 3) < .5f) -1f else 1f) * rnd(i + 4).pow(.75f)
    val tx = .5f + u * .66f
    val sg = spread * (.35f + .9f * abs(u))
    return Rib(
        tx = tx, ty = yc(tx) + g3(i + 5) * sg, r = r, a = a,
        t0 = 2.0f + abs(u) * .7f + rnd(i + 8) * .7f,
        dur = 3f + abs(u) * 2.4f + rnd(i + 9) * 1.4f,
        ph = rnd(i + 10) * 10f, life = 7f + rnd(i + 11) * 6f, warm = rnd(i + 12) > .7f,
        dx = (rnd(i + 13) - .5f) * .006f, dy = (rnd(i + 14) - .5f) * .006f,
        ox = .5f + (rnd(i + 15) - .5f) * .01f, oy = .44f + (rnd(i + 16) - .5f) * .01f,
    )
}

private val rib = List(260) { i -> mkR(i * 20, .0014f + rnd(i * 20 + 30).pow(2) * .0034f, .5f + rnd(i * 20 + 31) * .5f, .045f) }
private val ribS = List(46) { i -> mkR(i * 20 + 9000, .006f + rnd(i * 20 + 9030) * .009f, .28f + rnd(i * 20 + 9031) * .4f, .07f) }
private val bigD = List(18) { i ->
    Drift(
        x = .15f + rnd(i * 7 + 500) * .85f, y = .12f + rnd(i * 7 + 501) * .85f,
        r = .02f + rnd(i * 7 + 502) * .04f, a = .14f + rnd(i * 7 + 503) * .26f, t0 = 2.8f + rnd(i * 7 + 504) * 2.6f,
        vx = (rnd(i * 7 + 505) - .5f) * .008f, vy = (rnd(i * 7 + 506) - .5f) * .008f,
        ph = rnd(i * 7 + 507) * 10f, life = 9f + rnd(i * 7 + 508) * 6f, warm = rnd(i * 7 + 509) > .5f,
    )
}
private val spk = List(70) { i ->
    Drift(
        x = rnd(i * 5 + 9500), y = rnd(i * 5 + 9501), r = .0013f + rnd(i * 5 + 9502).pow(2) * .003f,
        a = .4f + rnd(i * 5 + 9503) * .5f, t0 = .3f + rnd(i * 5 + 9508) * 1.4f,
        vx = (rnd(i * 5 + 9504) - .5f) * .012f, vy = (rnd(i * 5 + 9505) - .5f) * .012f,
        ph = rnd(i * 5 + 9506) * 10f, life = 8f + rnd(i * 5 + 9507) * 6f, warm = false,
    )
}
private val blue = List(9) { i -> BlueBokeh(rnd(i), rnd(i + 20), .1f + rnd(i + 40) * .16f, rnd(i + 80)) }

private fun sm(t: Float) = .5f + .5f * sin(t * 6.283f)
private fun lampR(d: Rib, t: Float) = .72f + .28f * sm((t + d.ph) / d.life)
private fun lampD(d: Drift, t: Float) = .72f + .28f * sm((t + d.ph) / d.life)

private fun rpos(d: Rib, t: Float): Pair<Float, Float> {
    val tau = (t - d.t0) / d.dur
    val e = if (tau <= 0f) 0f else if (tau < 1f) ((1f - exp(-3.4f * tau)) / (1f - exp(-3.4f))) else 1f + (tau - 1f) * .02f
    val el = max(0f, t - d.t0)
    return Pair(d.ox + (d.tx - d.ox) * e + d.dx * el, d.oy + (d.ty - d.oy) * e + d.dy * el)
}

private val cWhite = Color(255, 255, 255)
private val cBlue = Color(20, 110, 190)
private val cPeach = Color(235, 150, 125)
private val cWarm = Color(255, 228, 170)

/** Disco sfocato "bokeh": centro morbido, bordo leggermente più luminoso. */
private fun disc(rgb: Color, rim: Float, c: Offset, r: Float) = Brush.radialGradient(
    0f to rgb.copy(alpha = .55f),
    .7f to rgb.copy(alpha = .5f + rim * .4f),
    .9f to rgb.copy(alpha = .18f),
    1f to rgb.copy(alpha = 0f),
    center = c, radius = r,
)

private fun DrawScope.bokeh(rgb: Color, rim: Float, x: Float, y: Float, r: Float, a: Float) {
    if (a <= .002f || r < 1f) return
    val c = Offset(x, y)
    drawCircle(brush = disc(rgb, rim, c, r), radius = r, center = c, alpha = a.coerceAtMost(1f), blendMode = BlendMode.Plus)
}

/** Puntino di polvere: cerchio pieno (nitido a qualsiasi risoluzione). */
private fun DrawScope.dot(rgb: Color, x: Float, y: Float, r: Float, a: Float) {
    if (a <= .002f) return
    drawCircle(color = rgb, radius = r, center = Offset(x, y), alpha = (a * .6f).coerceAtMost(1f), blendMode = BlendMode.Plus)
}

private class BeamCache(
    val paths: List<Path>,   // 3 raggi x LAYERS strati, dal più largo al più stretto
    val brushes: List<Brush>,
)

private const val LAYERS = 6
private val BEAMS = listOf(
    // x alto sx, x alto dx, x basso sx, x basso dx, intensità
    floatArrayOf(-.02f, .07f, .01f, .14f, .5f),
    floatArrayOf(.05f, .12f, .09f, .2f, .55f),
    floatArrayOf(.11f, .17f, .17f, .27f, .32f),
)

private fun mkBeam(w: Float, h: Float): BeamCache {
    val paths = ArrayList<Path>()
    val brushes = ArrayList<Brush>()
    val yb = h * .78f
    BEAMS.forEach { b ->
        val (tl, tr, bl, br, a) = listOf(b[0], b[1], b[2], b[3], b[4])
        // Bordi morbidi: strati sovrapposti sempre più larghi, ciascuno con una frazione dell'intensità
        for (j in 0 until LAYERS) {
            val e = (LAYERS - 1 - j) * .005f * w
            val p = Path().apply {
                moveTo(tl * w - e, 0f); lineTo(tr * w + e, 0f); lineTo(br * w + e, yb); lineTo(bl * w - e, yb); close()
            }
            paths.add(p)
            val k = a / LAYERS
            brushes.add(
                Brush.verticalGradient(
                    0f to Color(255, 235, 225).copy(alpha = k),
                    .55f to Color(255, 235, 225).copy(alpha = k * .3f),
                    1f to Color(255, 235, 225).copy(alpha = 0f),
                    startY = 0f, endY = yb,
                )
            )
        }
    }
    return BeamCache(paths, brushes)
}

private fun DrawScope.drawScene(t: Float, beam: BeamCache, minR: Float) {
    val W = size.width
    val H = size.height

    // Sfondo: nero-blu -> grigio scuro
    val k = io(ph(t, 1f, 3f))
    drawRect(
        Brush.verticalGradient(
            listOf(
                Color(mix(2f, 10f, k) / 255f, mix(4f, 11f, k) / 255f, mix(10f, 17f, k) / 255f),
                Color(mix(3f, 22f, k) / 255f, mix(5f, 21f, k) / 255f, mix(12f, 25f, k) / 255f),
            )
        )
    )
    // Bagliore del "pavimento"
    val fl = io(ph(t, 1.4f, 3.2f))
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(120, 115, 125).copy(alpha = 0f),
            .55f to Color(120, 115, 125).copy(alpha = .2f * fl),
            1f to Color(140, 135, 145).copy(alpha = .34f * fl),
            startY = H * .72f, endY = H,
        ),
        topLeft = Offset(0f, H * .72f), size = Size(W, H * .28f),
    )

    // Bokeh blu iniziali
    val bf = ph(t, 0f, .9f) * (1f - ph(t, 1.4f, 2.6f))
    if (bf > 0f) blue.forEach { b -> bokeh(cBlue, .05f, (b.x + sin(t * .4f + b.p * 6f) * .02f) * W, b.y * H, b.r * H * 1.6f, .5f * bf) }

    // Anello arcobaleno (riflesso dell'obiettivo), molto tenue
    val rb = ph(t, .3f, 1.5f) * (1f - ph(t, 2.8f, 3.8f))
    if (rb > 0f) {
        drawCircle(
            brush = Brush.linearGradient(
                0f to Color(180, 60, 60).copy(alpha = .14f * rb),
                .35f to Color(80, 190, 90).copy(alpha = .12f * rb),
                .7f to Color(60, 110, 220).copy(alpha = .14f * rb),
                1f to Color.Transparent,
                start = Offset(0f, 0f), end = Offset(W * .6f, H),
            ),
            radius = H * .62f, center = Offset(W * (.05f + t * .01f), H * .02f),
            style = Stroke(width = H * .07f), blendMode = BlendMode.Plus,
        )
    }

    // Fascio di luce dall'alto a sinistra: tre raggi, ognuno a strati con bordi morbidi, nitidi a qualsiasi risoluzione
    for (i in 0 until 3) {
        val a = .4f * io(ph(t, 1.5f + i * .35f, 2.9f + i * .35f)) * (.9f + .1f * sin(t * .8f + i * 2f))
        if (a <= .002f) continue
        val dx = sin(t * .25f + i) * .004f * W
        translate(left = dx, top = 0f) {
            for (j in 0 until LAYERS) {
                val idx = i * LAYERS + j
                drawPath(beam.paths[idx], brush = beam.brushes[idx], alpha = a.coerceAtMost(1f), blendMode = BlendMode.Plus)
            }
        }
    }

    // Bokeh pesca (grande, scivola piano)
    val pf = io(ph(t, 1f, 2.4f))
    bokeh(cPeach, .2f, W * (.28f + t * .012f), H * (.62f - t * .008f), H * (.09f + .014f * t), .62f * pf)

    // Puntini iniziali
    spk.forEach { d ->
        dot(cWhite, (d.x + d.vx * t) * W, (d.y + d.vy * t) * H, max(minR, d.r * H * 2.2f),
            d.a * io(ph(t, d.t0, d.t0 + .8f)) * lampD(d, t) * (1f - .45f * ph(t, 3f, 6f)))
    }

    // Fascia: nascono al centro (invisibili) e compaiono mentre partono
    val calm = 1f - .15f * ph(t, 5f, 7f)
    rib.forEach { d ->
        val (x, y) = rpos(d, t)
        dot(if (d.warm) cWarm else cWhite, x * W, y * H, max(minR, d.r * H * 2.2f),
            d.a * io(ph(t, d.t0, d.t0 + .5f)) * lampR(d, t) * calm)
    }
    ribS.forEach { d ->
        val (x, y) = rpos(d, t)
        bokeh(cWhite, .12f, x * W, y * H, d.r * H * 2f, d.a * io(ph(t, d.t0 + .2f, d.t0 + 1.4f)) * lampR(d, t) * calm)
    }
    bigD.forEach { d ->
        bokeh(if (d.warm) cWarm else cWhite, if (d.warm) .1f else .12f, (d.x + d.vx * t) * W, (d.y + d.vy * t) * H, d.r * H * 2f,
            d.a * io(ph(t, d.t0, d.t0 + 1.8f)) * lampD(d, t) * calm)
    }
}

@Composable
internal fun PowerOnSplash(state: LauncherState, screenW: Dp, u: Dp) {
    var t by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val wPx = with(density) { screenW.toPx() }
    val hPx = with(density) { u.toPx() }
    val minR = max(1f, .65f * density.density)
    val fontPx = wPx * .11f
    val logoText = remember {
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("BIXI") }
            withStyle(SpanStyle(fontWeight = FontWeight.Light)) { append("DECK") }
        }
    }

    LaunchedEffect(Unit) {
        var t0 = -1L
        var last = -1L
        while (true) {
            val n = withFrameNanos { it }
            if (t0 < 0) t0 = n
            // schermo spento a metà (nessun frame): il tempo dell'animazione resta fermo
            if (last >= 0 && n - last > 200_000_000L) t0 += (n - last) - 16_000_000L
            last = n
            val now = (n - t0) / 1_000_000_000f
            t = now
            // il launcher sotto compare mentre l'overlay si dissolve
            state.splashReveal = io(ph(now, 3.5f, 4.6f))
            if (now >= SPLASH_END) break
        }
        state.endSplash()
    }

    Box(
        Modifier
            .fillMaxSize()
            // un tocco salta l'animazione e, finché dura, blocca i tocchi sul launcher
            .pointerInput(Unit) { detectTapGestures { state.skipSplash() } }
    ) {
        // Scena (luci, raggio, polvere): si dissolve rivelando il launcher
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - io(ph(t, 3.5f, 4.6f)) }
                .background(Color.Black)
                .drawWithCache {
                    val beam = mkBeam(size.width, size.height)
                    onDrawBehind { drawScene(t, beam, minR) }
                }
        )

        // Logo: appare sfocato al centro, poi scende piccolo in basso a sinistra e si dissolve
        BasicText(
            text = logoText,
            style = TextStyle(
                color = Color.White,
                fontSize = with(density) { fontPx.toSp() },
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 0.06.em,
                shadow = Shadow(Color(160, 220, 255).copy(alpha = .55f), Offset.Zero, fontPx * .27f),
            ),
            softWrap = false,
            maxLines = 1,
            modifier = Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .graphicsLayer {
                    val a = outc(ph(t, 1.6f, 2.7f))
                    val m = io(ph(t, 3.1f, 4.1f))
                    val sc = mix(1f, .26f, m) * mix(1.08f, 1f, a)
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = mix(wPx / 2f - size.width / 2f, wPx * .05f, m)
                    translationY = mix(hPx * .44f - size.height / 2f, hPx * .885f, m)
                    scaleX = sc
                    scaleY = sc
                    alpha = a * (1f - ph(t, 4.1f, 4.7f))
                    val blurPx = (1f - a) * .016f * wPx
                    renderEffect = if (blurPx > .5f) BlurEffect(blurPx, blurPx, TileMode.Decal) else null
                },
        )
    }
}

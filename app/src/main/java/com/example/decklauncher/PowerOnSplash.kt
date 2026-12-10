package com.example.decklauncher

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

/*
 * Animazione di accensione.
 *
 * Lo sfondo NON è disegnato qui: è lo sfondo vero della homescreen (tema scelto), che compare
 * quando un velo nero si dissolve. Per questo a fine animazione coincide per costruzione.
 * Qui sopra vengono disegnati solo il raggio di luce (vettoriale, nitido) e il logo, che è
 * lo stesso testo della firma in basso (stesso font, dimensione, colore e posizione).
 * Le carte e gli elementi dell'interfaccia sono quelli veri: entrano da destra / sfumano
 * guidati da state.splashClock (vedi LauncherState.cardEnter e splashChrome).
 */

internal const val SPLASH_END = 5.7f

internal fun cl(v: Float) = v.coerceIn(0f, 1f)
internal fun ph(t: Float, a: Float, b: Float) = cl((t - a) / (b - a))
internal fun io(k: Float): Float = if (k < .5f) 4f * k * k * k else { val q = -2f * k + 2f; 1f - q * q * q / 2f }
internal fun outc(k: Float): Float { val q = 1f - k; return 1f - q * q * q }
internal fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k

private const val LAYERS = 18
private val BEAMS = listOf(
    // x alto sx, x alto dx, x basso sx, x basso dx, intensità
    floatArrayOf(-.02f, .07f, .01f, .14f, .5f),
    floatArrayOf(.05f, .12f, .09f, .2f, .55f),
    floatArrayOf(.11f, .17f, .17f, .27f, .32f),
)

private class BeamCache(val paths: List<Path>, val brushes: List<Brush>)

/** Tre raggi, ognuno a strati sovrapposti con bordi morbidi: nitidi a qualsiasi risoluzione. */
private fun mkBeam(w: Float, h: Float, tint: Color): BeamCache {
    val paths = ArrayList<Path>()
    val brushes = ArrayList<Brush>()
    val yb = h * .78f
    val base = Color(
        mix(1f, tint.red, .3f), mix(.92f, tint.green, .3f), mix(.88f, tint.blue, .3f),
    )
    BEAMS.forEach { b ->
        for (j in 0 until LAYERS) {
            val e = (LAYERS - 1 - j) * .007f * w
            paths.add(Path().apply {
                moveTo(b[0] * w - e, 0f); lineTo(b[1] * w + e, 0f)
                lineTo(b[3] * w + e, yb); lineTo(b[2] * w - e, yb); close()
            })
            val k = b[4] / LAYERS
            brushes.add(
                Brush.verticalGradient(
                    0f to base.copy(alpha = k),
                    .55f to base.copy(alpha = k * .3f),
                    1f to base.copy(alpha = 0f),
                    startY = 0f, endY = yb,
                )
            )
        }
    }
    return BeamCache(paths, brushes)
}

private fun DrawScope.drawBeam(t: Float, beam: BeamCache) {
    val fade = 1f - ph(t, 2.4f, 3.2f)
    if (fade <= 0f) return
    for (i in 0 until 3) {
        val a = .4f * io(ph(t, .9f + i * .35f, 2.3f + i * .35f)) * (.9f + .1f * sin(t * .8f + i * 2f)) * fade
        if (a <= .002f) continue
        translate(left = sin(t * .25f + i) * .004f * size.width, top = 0f) {
            for (j in 0 until LAYERS) {
                val idx = i * LAYERS + j
                drawPath(beam.paths[idx], brush = beam.brushes[idx], alpha = a.coerceAtMost(1f), blendMode = BlendMode.Plus)
            }
        }
    }
}

@Composable
internal fun PowerOnSplash(state: LauncherState, screenW: Dp, u: Dp, tint: Color) {
    var t by remember { mutableFloatStateOf(0f) }
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val wPx = with(density) { screenW.toPx() }
    val hPx = with(density) { u.toPx() }

    // Stesso testo e stesso stile della firma in basso (Signature): così coincidono pixel per pixel
    val measurer = rememberTextMeasurer()
    val fs = sp(u * 0.036f)
    val layout = remember(fs, u) {
        measurer.measure(
            AnnotatedString("BIXIDECK"),
            TextStyle(
                color = Color.White,
                fontFamily = PixelFamily,
                fontSize = fs,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = fs * 1.35f,
            ),
        )
    }
    val lw = layout.size.width.toFloat()
    val lh = layout.size.height.toFloat()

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
            state.splashClock = now
            if (now >= SPLASH_END) break
        }
        state.endSplash()
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootPos = it.positionInRoot() }
            // un tocco salta l'animazione e, finché dura, blocca i tocchi sul launcher
            .pointerInput(Unit) { detectTapGestures { state.skipSplash() } }
            .drawWithCache {
                val beam = mkBeam(this.size.width, this.size.height, tint)
                onDrawBehind {
                    // Velo nero che si dissolve: sotto compare lo sfondo vero del tema
                    val veil = 1f - io(ph(t, .15f, 1.5f))
                    if (veil > 0f) drawRect(Color.Black, alpha = veil)

                    drawBeam(t, beam)

                    // Logo: appare al centro in bianco, poi scende sulla firma e diventa quella
                    val sig = state.signaturePos - rootPos
                    val a = outc(ph(t, 1.3f, 2.4f))
                    val m = io(ph(t, 3.0f, 3.9f))
                    val sBig = (wPx * .5f / lw) * mix(1.06f, 1f, a)
                    val bigTL = Offset(wPx / 2f - lw * sBig / 2f, hPx * .44f - lh * sBig / 2f)
                    val tl = Offset(mix(bigTL.x, sig.x, m), mix(bigTL.y, sig.y, m))
                    val s = mix(sBig, 1f, m)
                    val col = Color(
                        mix(1f, 0x7C / 255f, m), mix(1f, 0x8A / 255f, m), mix(1f, 0xE0 / 255f, m),
                    )
                    val glow = a * (1f - m)
                    withTransform({
                        translate(tl.x, tl.y)
                        scale(s, s, Offset.Zero)
                    }) {
                        drawText(
                            layout,
                            color = col,
                            alpha = a,
                            shadow = if (glow > .01f) Shadow(tint.copy(alpha = .7f * glow), Offset.Zero, 3f) else null,
                        )
                    }
                }
            }
    )
}

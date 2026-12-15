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
 * Qui sopra vengono disegnati solo il velo nero iniziale e il logo, che è
 * lo stesso testo della firma in basso (stesso font, dimensione, colore e posizione).
 * Le carte e gli elementi dell'interfaccia sono quelli veri: entrano da destra / sfumano
 * guidati da state.splashClock (vedi LauncherState.cardEnter e splashChrome).
 */

internal const val SPLASH_END = 4.8f
/** Istante in cui l'animazione aspetta che il launcher sia pronto (logo centrato, prima della dissolvenza). */
internal const val SPLASH_HOLD = 2.0f
internal const val SPLASH_MAX_WAIT = 6f

internal fun cl(v: Float) = v.coerceIn(0f, 1f)
internal fun ph(t: Float, a: Float, b: Float) = cl((t - a) / (b - a))
internal fun io(k: Float): Float = if (k < .5f) 4f * k * k * k else { val q = -2f * k + 2f; 1f - q * q * q / 2f }
internal fun outc(k: Float): Float { val q = 1f - k; return 1f - q * q * q }
internal fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k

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
        var holdStart = -1L
        while (true) {
            val n = withFrameNanos { it }
            if (t0 < 0) t0 = n
            // schermo spento a metà (nessun frame): il tempo dell'animazione resta fermo
            if (last >= 0 && n - last > 200_000_000L) t0 += (n - last) - 16_000_000L
            last = n
            var now = (n - t0) / 1_000_000_000f
            // Il logo resta al centro finché lista e copertine non sono pronte (massimo 6 s di attesa),
            // così tutte le carte entrano insieme e nessuna compare dopo l'animazione.
            if (now >= SPLASH_HOLD && !state.splashReady) {
                if (holdStart < 0) holdStart = n
                if ((n - holdStart) / 1_000_000_000f < SPLASH_MAX_WAIT) {
                    t0 = n - (SPLASH_HOLD * 1_000_000_000f).toLong()
                    now = SPLASH_HOLD
                }
            }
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
                onDrawBehind {
                    // Nero per 3 secondi, poi si dissolve: sotto compare lo sfondo vero del tema
                    val veil = 1f - io(ph(t, 2.0f, 3.0f))
                    if (veil > 0f) drawRect(Color.Black, alpha = veil)

                    // Logo: appare al centro in bianco, poi scende sulla firma e diventa quella
                    val sig = state.signaturePos - rootPos
                    val a = outc(ph(t, .5f, 1.7f))
                    val m = io(ph(t, 2.2f, 3.1f))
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

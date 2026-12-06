package com.example.decklauncher

import androidx.compose.ui.graphics.Color

/** Palette di un tema: sfondo a gradiente, due aloni radiali e colore d'accento. */
class DeckTheme(
    val id: Int,
    val name: String,
    val top: Color,
    val mid: Color,
    val glow: Color,
    val glowA: Color,
    val glowB: Color,
    val accent: Color,
)

val DeckThemes: List<DeckTheme> = listOf(
    DeckTheme(0, "PREDEFINITO", Color(0xFF06081C), Color(0xFF080D31), Color(0xFF12235F), Color(0xFF3A62F0), Color(0xFF1B3BC0), Color(0xFF2ED9F2)),
    DeckTheme(1, "HORIZON", Color(0xFF1B0B3A), Color(0xFF4A1A6E), Color(0xFFB8452F), Color(0xFFFF8A4C), Color(0xFF8A2BC9), Color(0xFFFFB36B)),
    DeckTheme(2, "SPADES", Color(0xFF0A0626), Color(0xFF1A0F5C), Color(0xFF3A1E9A), Color(0xFF7B3BFF), Color(0xFF2B3B8F), Color(0xFFB28BFF)),
    DeckTheme(3, "REVERIE", Color(0xFF04112B), Color(0xFF0B2A6B), Color(0xFF1F6BE0), Color(0xFF3FA0FF), Color(0xFF1F7BFF), Color(0xFF5CC8FF)),
    DeckTheme(4, "WHITE", Color(0xFF5C6A92), Color(0xFF8793B8), Color(0xFFB7C2E0), Color(0xFFE6ECFF), Color(0xFFA9B8E8), Color(0xFF1F3FD0)),
    DeckTheme(5, "ORION", Color(0xFF000000), Color(0xFF03040A), Color(0xFF0A1030), Color(0xFF1A2A7A), Color(0xFF0A0F3A), Color(0xFF7C8CFF)),
    DeckTheme(6, "TARGET", Color(0xFF0A0A0A), Color(0xFF1A0508), Color(0xFF4A0A12), Color(0xFFFF2D3F), Color(0xFF8A0F1E), Color(0xFFFF4C5E)),
    DeckTheme(7, "AURORA", Color(0xFF031A1F), Color(0xFF063B3A), Color(0xFF1B6B4A), Color(0xFF2EF2A0), Color(0xFFC02BE0), Color(0xFF3DFFB5)),
    DeckTheme(8, "MALEVOLOUS", Color(0xFF0B0314), Color(0xFF1E0733), Color(0xFF4A0E5C), Color(0xFFB02BFF), Color(0xFF5A0F8A), Color(0xFFE070FF)),
    DeckTheme(9, "PORTAL", Color(0xFF031425), Color(0xFF06304D), Color(0xFF0B5A66), Color(0xFFFF9A2E), Color(0xFF2EC8FF), Color(0xFFFF9A2E)),
)

/** Collega ogni riquadro "Tema - ..." della griglia al tema corrispondente. */
fun themeIdForTile(kind: TileKind): Int? = when (kind) {
    TileKind.THEME_HORIZON -> 1
    TileKind.THEME_SPADES -> 2
    TileKind.THEME_REVERIE -> 3
    TileKind.THEME_WHITE -> 4
    TileKind.THEME_ORION -> 5
    TileKind.THEME_TARGET -> 6
    TileKind.THEME_AURORA -> 7
    TileKind.THEME_MALEVOLOUS -> 8
    TileKind.THEME_PORTAL -> 9
    else -> null
}

class LedColor(val name: String, val color: Color?, val rainbow: Boolean = false)

val LedPalette: List<LedColor> = listOf(
    LedColor("COLORE DEL TEMA", null),
    LedColor("CIANO", Color(0xFF22E6FF)),
    LedColor("MAGENTA", Color(0xFFFF3B7A)),
    LedColor("ARANCIO", Color(0xFFFF8A1F)),
    LedColor("VERDE", Color(0xFF3BFF8C)),
    LedColor("VIOLA", Color(0xFFA070FF)),
    LedColor("ARCOBALENO", null, rainbow = true),
)

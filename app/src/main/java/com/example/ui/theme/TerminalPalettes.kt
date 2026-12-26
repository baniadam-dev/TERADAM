package com.example.ui.theme

import androidx.compose.ui.graphics.Color

data class TerminalPalette(
    val id: String,
    val name: String,
    val background: Color,
    val foreground: Color,
    val cursor: Color,
    val selection: Color,
    val ansiColors: List<Color> // 16 standard ANSI colors (0..7 normal, 8..15 bright)
)

object TerminalPalettes {
    val TermiusObsidian = TerminalPalette(
        id = "obsidian",
        name = "Termius Obsidian",
        background = Color(0xFF0A0E14),
        foreground = Color(0xFFE6EDF3),
        cursor = Color(0xFF10B981),
        selection = Color(0xFF264F78),
        ansiColors = listOf(
            Color(0xFF1E2530), // Black
            Color(0xFFF85149), // Red
            Color(0xFF10B981), // Green
            Color(0xFFF59E0B), // Yellow
            Color(0xFF58A6FF), // Blue
            Color(0xFFBC8CFF), // Magenta
            Color(0xFF39C5CF), // Cyan
            Color(0xFFD0D7DE), // White
            Color(0xFF6E7681), // Bright Black
            Color(0xFFFF7B72), // Bright Red
            Color(0xFF3FB950), // Bright Green
            Color(0xFFD29922), // Bright Yellow
            Color(0xFF79C0FF), // Bright Blue
            Color(0xFFD2A8FF), // Bright Magenta
            Color(0xFF56D4DD), // Bright Cyan
            Color(0xFFFFFFFF)  // Bright White
        )
    )

    val Dracula = TerminalPalette(
        id = "dracula",
        name = "Dracula",
        background = Color(0xFF282A36),
        foreground = Color(0xFFF8F8F2),
        cursor = Color(0xFF50FA7B),
        selection = Color(0xFF44475A),
        ansiColors = listOf(
            Color(0xFF21222C),
            Color(0xFFFF5555),
            Color(0xFF50FA7B),
            Color(0xFFF1FA8C),
            Color(0xFFBD93F9),
            Color(0xFFFF79C6),
            Color(0xFF8BE9FD),
            Color(0xFFF8F8F2),
            Color(0xFF6272A4),
            Color(0xFFFF6E6E),
            Color(0xFF69FF94),
            Color(0xFFFFFFA5),
            Color(0xFFD6ACFF),
            Color(0xFFFF92DF),
            Color(0xFFA4FFFF),
            Color(0xFFFFFFFF)
        )
    )

    val SolarizedDark = TerminalPalette(
        id = "solarized_dark",
        name = "Solarized Dark",
        background = Color(0xFF002B36),
        foreground = Color(0xFF839496),
        cursor = Color(0xFF93A1A1),
        selection = Color(0xFF073642),
        ansiColors = listOf(
            Color(0xFF073642),
            Color(0xFFDC322F),
            Color(0xFF859900),
            Color(0xFFB58900),
            Color(0xFF268BD2),
            Color(0xFFD33682),
            Color(0xFF2AA198),
            Color(0xFFEEE8D5),
            Color(0xFF002B36),
            Color(0xFFCB4B16),
            Color(0xFF586E75),
            Color(0xFF657B83),
            Color(0xFF839496),
            Color(0xFF6C71C4),
            Color(0xFF93A1A1),
            Color(0xFFFDF6E3)
        )
    )

    val MonokaiPro = TerminalPalette(
        id = "monokai_pro",
        name = "Monokai Pro",
        background = Color(0xFF2D2A2E),
        foreground = Color(0xFFFCFCFA),
        cursor = Color(0xFFFFD866),
        selection = Color(0xFF403E41),
        ansiColors = listOf(
            Color(0xFF403E41),
            Color(0xFFFF6188),
            Color(0xFFA9DC76),
            Color(0xFFFFD866),
            Color(0xFFFC9867),
            Color(0xFFAB9DF2),
            Color(0xFF78DCE8),
            Color(0xFFFCFCFA),
            Color(0xFF727072),
            Color(0xFFFF6188),
            Color(0xFFA9DC76),
            Color(0xFFFFD866),
            Color(0xFFFC9867),
            Color(0xFFAB9DF2),
            Color(0xFF78DCE8),
            Color(0xFFFFFFFF)
        )
    )

    val TokyoNight = TerminalPalette(
        id = "tokyo_night",
        name = "Tokyo Night",
        background = Color(0xFF1A1B26),
        foreground = Color(0xFFC0CAF5),
        cursor = Color(0xFF7AA2F7),
        selection = Color(0xFF33467C),
        ansiColors = listOf(
            Color(0xFF15161E),
            Color(0xFFF7768E),
            Color(0xFF9ECE6A),
            Color(0xFFE0AF68),
            Color(0xFF7AA2F7),
            Color(0xFFBB9AF7),
            Color(0xFF7DCFFF),
            Color(0xFFA9B1D6),
            Color(0xFF414868),
            Color(0xFFF7768E),
            Color(0xFF9ECE6A),
            Color(0xFFE0AF68),
            Color(0xFF7AA2F7),
            Color(0xFFBB9AF7),
            Color(0xFF7DCFFF),
            Color(0xFFC0CAF5)
        )
    )

    val Nord = TerminalPalette(
        id = "nord",
        name = "Nord",
        background = Color(0xFF2E3440),
        foreground = Color(0xFFD8DEE9),
        cursor = Color(0xFF88C0D0),
        selection = Color(0xFF434C5E),
        ansiColors = listOf(
            Color(0xFF3B4252),
            Color(0xFFBF616A),
            Color(0xFFA3BE8C),
            Color(0xFFEBCB8B),
            Color(0xFF81A1C1),
            Color(0xFFB48EAD),
            Color(0xFF88C0D0),
            Color(0xFFE5E9F0),
            Color(0xFF4C566A),
            Color(0xFFBF616A),
            Color(0xFFA3BE8C),
            Color(0xFFEBCB8B),
            Color(0xFF81A1C1),
            Color(0xFFB48EAD),
            Color(0xFF8FBCBB),
            Color(0xFFECEFF4)
        )
    )

    val all = listOf(TermiusObsidian, TokyoNight, Nord, Dracula, SolarizedDark, MonokaiPro)

    fun byId(id: String): TerminalPalette = all.firstOrNull { it.id == id } ?: TermiusObsidian
}

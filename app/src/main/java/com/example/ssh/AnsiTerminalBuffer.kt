package com.example.ssh

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.example.ui.theme.TerminalPalette
import kotlin.math.max
import kotlin.math.min

data class TermCellStyle(
    val fgColor: Color? = null,
    val bgColor: Color? = null,
    val bold: Boolean = false,
    val dim: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val inverse: Boolean = false
)

data class TermCell(
    val ch: Char = ' ',
    val style: TermCellStyle = TermCellStyle()
)

data class TerminalSnapshot(
    val scrollbackLines: List<AnnotatedString>,
    val screenLines: List<AnnotatedString>,
    val cursorRow: Int,
    val cursorCol: Int,
    val title: String,
    val isAlternateScreen: Boolean
)

class AnsiTerminalBuffer(
    initialCols: Int = 80,
    initialRows: Int = 28,
    private val maxScrollback: Int = 1500,
    private val onBell: () -> Unit = {}
) {
    private var cols = initialCols.coerceIn(20, 240)
    private var rows = initialRows.coerceIn(8, 120)

    private var mainScreen = Array(rows) { Array(cols) { TermCell() } }
    private var altScreen = Array(rows) { Array(cols) { TermCell() } }
    private var scrollback = ArrayDeque<List<TermCell>>()

    private var useAltScreen = false
    private var cursorRow = 0
    private var cursorCol = 0
    private var savedRow = 0
    private var savedCol = 0
    private var scrollTop = 0
    private var scrollBottom = rows - 1
    private var currentStyle = TermCellStyle()
    private var title = ""

    private enum class ParseState {
        NORMAL, ESC, CSI, OSC, OSC_ESC, CHAR_SET
    }

    private var parseState = ParseState.NORMAL
    private val seqBuffer = StringBuilder()

    private val activeScreen: Array<Array<TermCell>>
        get() = if (useAltScreen) altScreen else mainScreen

    @Synchronized
    fun resize(newCols: Int, newRows: Int) {
        val targetCols = newCols.coerceIn(20, 240)
        val targetRows = newRows.coerceIn(8, 120)
        if (targetCols == cols && targetRows == rows) return

        mainScreen = resizeGrid(mainScreen, targetCols, targetRows)
        altScreen = resizeGrid(altScreen, targetCols, targetRows)
        cols = targetCols
        rows = targetRows
        scrollTop = 0
        scrollBottom = rows - 1
        cursorRow = cursorRow.coerceIn(0, rows - 1)
        cursorCol = cursorCol.coerceIn(0, cols - 1)
    }

    private fun resizeGrid(
        oldGrid: Array<Array<TermCell>>,
        targetCols: Int,
        targetRows: Int
    ): Array<Array<TermCell>> {
        val next = Array(targetRows) { Array(targetCols) { TermCell() } }
        val copyRows = min(oldGrid.size, targetRows)
        for (r in 0 until copyRows) {
            val copyCols = min(oldGrid[r].size, targetCols)
            for (c in 0 until copyCols) {
                next[r][c] = oldGrid[r][c]
            }
        }
        return next
    }

    @Synchronized
    fun clearAll() {
        mainScreen = Array(rows) { Array(cols) { TermCell() } }
        altScreen = Array(rows) { Array(cols) { TermCell() } }
        scrollback.clear()
        cursorRow = 0
        cursorCol = 0
        currentStyle = TermCellStyle()
    }

    @Synchronized
    fun feed(text: String, palette: TerminalPalette) {
        for (ch in text) {
            when (parseState) {
                ParseState.NORMAL -> handleNormalChar(ch, palette)
                ParseState.ESC -> handleEscChar(ch)
                ParseState.CHAR_SET -> {
                    parseState = ParseState.NORMAL
                }
                ParseState.CSI -> {
                    if (ch.code in 0x40..0x7E) {
                        executeCsi(seqBuffer.toString(), ch, palette)
                        seqBuffer.clear()
                        parseState = ParseState.NORMAL
                    } else if (ch.code == 0x1B) {
                        seqBuffer.clear()
                        parseState = ParseState.ESC
                    } else {
                        seqBuffer.append(ch)
                    }
                }
                ParseState.OSC -> {
                    when (ch) {
                        '\u0007' -> {
                            handleOsc(seqBuffer.toString())
                            seqBuffer.clear()
                            parseState = ParseState.NORMAL
                        }
                        '\u001B' -> parseState = ParseState.OSC_ESC
                        else -> seqBuffer.append(ch)
                    }
                }
                ParseState.OSC_ESC -> {
                    if (ch == '\\') {
                        handleOsc(seqBuffer.toString())
                    }
                    seqBuffer.clear()
                    parseState = ParseState.NORMAL
                }
            }
        }
    }

    private fun handleNormalChar(ch: Char, palette: TerminalPalette) {
        when (ch) {
            '\u001B' -> {
                parseState = ParseState.ESC
                seqBuffer.clear()
            }
            '\r' -> cursorCol = 0
            '\n' -> lineFeed()
            '\b' -> if (cursorCol > 0) cursorCol--
            '\t' -> {
                val nextTab = ((cursorCol / 8) + 1) * 8
                cursorCol = min(nextTab, cols - 1)
            }
            '\u0007' -> onBell()
            else -> {
                if (ch.code >= 32) {
                    if (cursorCol >= cols) {
                        cursorCol = 0
                        lineFeed()
                    }
                    activeScreen[cursorRow][cursorCol] = TermCell(ch, currentStyle)
                    cursorCol++
                }
            }
        }
    }

    private fun handleEscChar(ch: Char) {
        when (ch) {
            '[' -> {
                seqBuffer.clear()
                parseState = ParseState.CSI
            }
            ']' -> {
                seqBuffer.clear()
                parseState = ParseState.OSC
            }
            '(', ')', '*', '+' -> parseState = ParseState.CHAR_SET
            '7' -> {
                savedRow = cursorRow
                savedCol = cursorCol
                parseState = ParseState.NORMAL
            }
            '8' -> {
                cursorRow = savedRow.coerceIn(0, rows - 1)
                cursorCol = savedCol.coerceIn(0, cols - 1)
                parseState = ParseState.NORMAL
            }
            'M' -> {
                if (cursorRow == scrollTop) {
                    scrollDown(scrollTop, scrollBottom)
                } else if (cursorRow > 0) {
                    cursorRow--
                }
                parseState = ParseState.NORMAL
            }
            'c' -> {
                clearAll()
                parseState = ParseState.NORMAL
            }
            else -> parseState = ParseState.NORMAL
        }
    }

    private fun handleOsc(osc: String) {
        if (osc.startsWith("0;") || osc.startsWith("2;")) {
            title = osc.substring(2)
        }
    }

    private fun lineFeed() {
        if (cursorRow == scrollBottom) {
            scrollUp(scrollTop, scrollBottom)
        } else if (cursorRow < rows - 1) {
            cursorRow++
        }
    }

    private fun scrollUp(top: Int, bottom: Int) {
        val screen = activeScreen
        if (!useAltScreen && top == 0) {
            val evicted = screen[0].toList()
            scrollback.addLast(evicted)
            while (scrollback.size > maxScrollback) {
                scrollback.removeFirst()
            }
        }
        for (r in top until bottom) {
            screen[r] = screen[r + 1]
        }
        screen[bottom] = Array(cols) { TermCell() }
    }

    private fun scrollDown(top: Int, bottom: Int) {
        val screen = activeScreen
        for (r in bottom downTo top + 1) {
            screen[r] = screen[r - 1]
        }
        screen[top] = Array(cols) { TermCell() }
    }

    private fun executeCsi(rawParams: String, cmd: Char, palette: TerminalPalette) {
        val isPrivate = rawParams.startsWith("?")
        val cleanParams = if (isPrivate) rawParams.drop(1) else rawParams
        val params = if (cleanParams.isEmpty()) emptyList() else cleanParams.split(";").map {
            it.toIntOrNull() ?: 0
        }
        fun p(idx: Int, default: Int): Int = params.getOrNull(idx)?.takeIf { it > 0 } ?: default
        fun pZero(idx: Int, default: Int = 0): Int = params.getOrNull(idx) ?: default

        if (isPrivate) {
            when (cmd) {
                'h' -> if (1049 in params || 1047 in params || 47 in params) {
                    savedRow = cursorRow
                    savedCol = cursorCol
                    useAltScreen = true
                    altScreen = Array(rows) { Array(cols) { TermCell() } }
                    cursorRow = 0
                    cursorCol = 0
                }
                'l' -> if (1049 in params || 1047 in params || 47 in params) {
                    useAltScreen = false
                    cursorRow = savedRow.coerceIn(0, rows - 1)
                    cursorCol = savedCol.coerceIn(0, cols - 1)
                }
            }
            return
        }

        val screen = activeScreen
        when (cmd) {
            'A' -> cursorRow = (cursorRow - p(0, 1)).coerceAtLeast(0)
            'B' -> cursorRow = (cursorRow + p(0, 1)).coerceAtMost(rows - 1)
            'C' -> cursorCol = (cursorCol + p(0, 1)).coerceAtMost(cols - 1)
            'D' -> cursorCol = (cursorCol - p(0, 1)).coerceAtLeast(0)
            'E' -> {
                cursorRow = (cursorRow + p(0, 1)).coerceAtMost(rows - 1)
                cursorCol = 0
            }
            'F' -> {
                cursorRow = (cursorRow - p(0, 1)).coerceAtLeast(0)
                cursorCol = 0
            }
            'G' -> cursorCol = (p(0, 1) - 1).coerceIn(0, cols - 1)
            'H', 'f' -> {
                cursorRow = (p(0, 1) - 1).coerceIn(0, rows - 1)
                cursorCol = (p(1, 1) - 1).coerceIn(0, cols - 1)
            }
            'd' -> cursorRow = (p(0, 1) - 1).coerceIn(0, rows - 1)
            'J' -> {
                when (pZero(0, 0)) {
                    0 -> {
                        clearRowRange(cursorRow, cursorCol, cols - 1)
                        for (r in (cursorRow + 1) until rows) {
                            screen[r] = Array(cols) { TermCell() }
                        }
                    }
                    1 -> {
                        for (r in 0 until cursorRow) {
                            screen[r] = Array(cols) { TermCell() }
                        }
                        clearRowRange(cursorRow, 0, cursorCol)
                    }
                    2, 3 -> {
                        if (pZero(0, 0) == 3) scrollback.clear()
                        for (r in 0 until rows) {
                            screen[r] = Array(cols) { TermCell() }
                        }
                    }
                }
            }
            'K' -> {
                when (pZero(0, 0)) {
                    0 -> clearRowRange(cursorRow, cursorCol, cols - 1)
                    1 -> clearRowRange(cursorRow, 0, cursorCol)
                    2 -> screen[cursorRow] = Array(cols) { TermCell() }
                }
            }
            'L' -> {
                val count = p(0, 1)
                repeat(count) { scrollDown(cursorRow, scrollBottom) }
            }
            'M' -> {
                val count = p(0, 1)
                repeat(count) { scrollUp(cursorRow, scrollBottom) }
            }
            'P' -> {
                val count = p(0, 1)
                val row = screen[cursorRow]
                for (c in cursorCol until cols) {
                    row[c] = if (c + count < cols) row[c + count] else TermCell()
                }
            }
            '@' -> {
                val count = p(0, 1)
                val row = screen[cursorRow]
                for (c in cols - 1 downTo cursorCol) {
                    row[c] = if (c - count >= cursorCol) row[c - count] else TermCell()
                }
            }
            'r' -> {
                val top = (p(0, 1) - 1).coerceIn(0, rows - 1)
                val bottom = (p(1, rows) - 1).coerceIn(top, rows - 1)
                scrollTop = top
                scrollBottom = bottom
                cursorRow = 0
                cursorCol = 0
            }
            's' -> {
                savedRow = cursorRow
                savedCol = cursorCol
            }
            'u' -> {
                cursorRow = savedRow.coerceIn(0, rows - 1)
                cursorCol = savedCol.coerceIn(0, cols - 1)
            }
            'm' -> applySgr(params.ifEmpty { listOf(0) }, palette)
        }
    }

    private fun clearRowRange(row: Int, startCol: Int, endCol: Int) {
        val line = activeScreen[row]
        val start = max(0, startCol)
        val end = min(cols - 1, endCol)
        for (c in start..end) {
            line[c] = TermCell()
        }
    }

    private fun applySgr(codes: List<Int>, palette: TerminalPalette) {
        var i = 0
        while (i < codes.size) {
            when (val code = codes[i]) {
                0 -> currentStyle = TermCellStyle()
                1 -> currentStyle = currentStyle.copy(bold = true)
                2 -> currentStyle = currentStyle.copy(dim = true)
                3 -> currentStyle = currentStyle.copy(italic = true)
                4 -> currentStyle = currentStyle.copy(underline = true)
                7 -> currentStyle = currentStyle.copy(inverse = true)
                22 -> currentStyle = currentStyle.copy(bold = false, dim = false)
                23 -> currentStyle = currentStyle.copy(italic = false)
                24 -> currentStyle = currentStyle.copy(underline = false)
                27 -> currentStyle = currentStyle.copy(inverse = false)
                in 30..37 -> currentStyle = currentStyle.copy(fgColor = palette.ansiColors[code - 30])
                39 -> currentStyle = currentStyle.copy(fgColor = null)
                in 40..47 -> currentStyle = currentStyle.copy(bgColor = palette.ansiColors[code - 40])
                49 -> currentStyle = currentStyle.copy(bgColor = null)
                in 90..97 -> currentStyle = currentStyle.copy(fgColor = palette.ansiColors[code - 90 + 8])
                in 100..107 -> currentStyle = currentStyle.copy(bgColor = palette.ansiColors[code - 100 + 8])
                38, 48 -> {
                    val isFg = code == 38
                    val mode = codes.getOrNull(i + 1)
                    if (mode == 5 && i + 2 < codes.size) {
                        val colorIdx = codes[i + 2].coerceIn(0, 255)
                        val color = xterm256Color(colorIdx, palette)
                        currentStyle = if (isFg) currentStyle.copy(fgColor = color) else currentStyle.copy(bgColor = color)
                        i += 2
                    } else if (mode == 2 && i + 4 < codes.size) {
                        val r = codes[i + 2].coerceIn(0, 255)
                        val g = codes[i + 3].coerceIn(0, 255)
                        val b = codes[i + 4].coerceIn(0, 255)
                        val color = Color(r, g, b)
                        currentStyle = if (isFg) currentStyle.copy(fgColor = color) else currentStyle.copy(bgColor = color)
                        i += 4
                    }
                }
            }
            i++
        }
    }

    private fun xterm256Color(index: Int, palette: TerminalPalette): Color {
        if (index < 16) return palette.ansiColors[index]
        if (index < 232) {
            val n = index - 16
            val r = (n / 36) * 51
            val g = ((n % 36) / 6) * 51
            val b = (n % 6) * 51
            return Color(
                red = if (r == 0) 0 else r + 40,
                green = if (g == 0) 0 else g + 40,
                blue = if (b == 0) 0 else b + 40
            )
        }
        val gray = (index - 232) * 10 + 8
        return Color(gray, gray, gray)
    }

    @Synchronized
    fun snapshot(palette: TerminalPalette): TerminalSnapshot {
        val sbAnnotated = scrollback.map { line -> renderLine(line, palette, cursorAtCol = -1) }
        val screenAnnotated = activeScreen.mapIndexed { r, row ->
            renderLine(row.toList(), palette, cursorAtCol = if (r == cursorRow) cursorCol else -1)
        }
        // Trim trailing blank rows on non-alternate screen for cleaner mobile scrolling
        val trimmedScreen = if (useAltScreen) {
            screenAnnotated
        } else {
            var lastNonEmpty = cursorRow
            for (r in screenAnnotated.lastIndex downTo 0) {
                if (screenAnnotated[r].text.isNotEmpty()) {
                    lastNonEmpty = max(lastNonEmpty, r)
                    break
                }
            }
            screenAnnotated.take(lastNonEmpty + 1)
        }
        return TerminalSnapshot(
            scrollbackLines = sbAnnotated,
            screenLines = trimmedScreen,
            cursorRow = cursorRow,
            cursorCol = cursorCol,
            title = title,
            isAlternateScreen = useAltScreen
        )
    }

    private fun renderLine(
        cells: List<TermCell>,
        palette: TerminalPalette,
        cursorAtCol: Int
    ): AnnotatedString {
        var lastIdx = cells.indexOfLast { it.ch != ' ' || it.style.bgColor != null || it.style.inverse }
        if (cursorAtCol >= 0) lastIdx = max(lastIdx, cursorAtCol.coerceAtMost(cells.lastIndex))
        if (lastIdx < 0) return AnnotatedString("")

        return buildAnnotatedString {
            var c = 0
            while (c <= lastIdx) {
                val cell = cells[c]
                val isCursor = c == cursorAtCol
                val span = toSpanStyle(cell.style, palette, isCursor)
                val start = c
                if (isCursor) {
                    append(cell.ch)
                    addStyle(span, start, start + 1)
                    c++
                } else {
                    val sb = StringBuilder()
                    while (c <= lastIdx && c != cursorAtCol && cells[c].style == cell.style) {
                        sb.append(cells[c].ch)
                        c++
                    }
                    val str = sb.toString()
                    append(str)
                    if (span != SpanStyle()) {
                        addStyle(span, start, start + str.length)
                    }
                }
            }
        }
    }

    private fun toSpanStyle(
        style: TermCellStyle,
        palette: TerminalPalette,
        isCursor: Boolean
    ): SpanStyle {
        var fg = style.fgColor
        var bg = style.bgColor
        if (style.inverse) {
            val origFg = fg ?: palette.foreground
            val origBg = bg ?: palette.background
            fg = origBg
            bg = origFg
        }
        if (isCursor) {
            fg = palette.background
            bg = palette.cursor
        }
        if (style.dim && fg != null) {
            fg = fg.copy(alpha = 0.6f)
        } else if (style.dim && !isCursor && !style.inverse) {
            fg = palette.foreground.copy(alpha = 0.6f)
        }
        return SpanStyle(
            color = fg ?: Color.Unspecified,
            background = bg ?: Color.Unspecified,
            fontWeight = if (style.bold) FontWeight.Bold else null,
            fontStyle = if (style.italic) FontStyle.Italic else null,
            textDecoration = if (style.underline) TextDecoration.Underline else null
        )
    }
}

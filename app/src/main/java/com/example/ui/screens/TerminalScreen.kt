package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.local.HostEntity
import com.example.data.local.SnippetEntity
import com.example.ssh.SessionStatus
import com.example.ssh.TerminalSessionUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerminalPalettes
import kotlin.math.floor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    sessions: List<TerminalSessionUiState>,
    activeSessionId: String?,
    hosts: List<HostEntity>,
    snippets: List<SnippetEntity>,
    settings: AppSettings,
    onSelectSession: (String) -> Unit,
    onCloseSession: (String) -> Unit,
    onReconnectSession: (String) -> Unit,
    onClearOutput: (String) -> Unit,
    onSendText: (String, String) -> Unit,
    onSendBytes: (String, ByteArray) -> Unit,
    onResizePty: (Int, Int) -> Unit,
    onConnectHost: (HostEntity) -> Unit,
    onRunSnippet: (SnippetEntity) -> Unit,
    onChangeTheme: (String) -> Unit,
    onChangeFontSize: (Float) -> Unit,
    onNavigateToHosts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSession = sessions.firstOrNull { it.sessionId == activeSessionId } ?: sessions.lastOrNull()
    val palette = remember(activeSession?.themeIdOverride, settings.terminalThemeId) {
        TerminalPalettes.byId(
            activeSession?.themeIdOverride?.ifBlank { settings.terminalThemeId } ?: settings.terminalThemeId
        )
    }

    var ctrlActive by remember { mutableStateOf(false) }
    var altActive by remember { mutableStateOf(false) }
    var showSnippetsSheet by remember { mutableStateOf(false) }
    var showHostPickerSheet by remember { mutableStateOf(false) }
    var showAppearanceMenu by remember { mutableStateOf(false) }

    val context = LocalContext.current
    DisposableEffect(settings.keepScreenOn, activeSession?.status) {
        val window = (context as? Activity)?.window
        val shouldKeep = settings.keepScreenOn && activeSession?.status == SessionStatus.CONNECTED
        if (shouldKeep) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    if (activeSession == null) {
        EmptyTerminalView(
            hosts = hosts,
            onConnectHost = onConnectHost,
            onNavigateToHosts = onNavigateToHosts,
            modifier = modifier
        )
        return
    }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Sentinel-based IME bridge so every keystroke (letters, symbols, backspace, enter) transmits immediately
    val sentinel = " "
    var imeFieldValue by remember(activeSession.sessionId) {
        mutableStateOf(TextFieldValue(sentinel, selection = TextRange(sentinel.length)))
    }

    fun transmitCharWithModifiers(ch: Char) {
        val sessionId = activeSession.sessionId
        when {
            ctrlActive -> {
                ctrlActive = false
                val upper = ch.uppercaseChar()
                if (upper in '@'..'_' || upper in 'A'..'Z') {
                    val code = (upper.code - 64).toByte()
                    onSendBytes(sessionId, byteArrayOf(code))
                } else {
                    onSendText(sessionId, ch.toString())
                }
            }
            altActive -> {
                altActive = false
                onSendBytes(sessionId, byteArrayOf(0x1B, ch.code.toByte()))
            }
            else -> onSendText(sessionId, ch.toString())
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .imePadding()
    ) {
        // 1. Multi-tab Session Bar + Quick Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    sessions.forEach { sess ->
                        val isSelected = sess.sessionId == activeSession.sessionId
                        val statusColor = when (sess.status) {
                            SessionStatus.CONNECTED -> Color(0xFF10B981)
                            SessionStatus.CONNECTING -> Color(0xFFF59E0B)
                            SessionStatus.DISCONNECTED, SessionStatus.ERROR -> Color(0xFFEF4444)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 1.dp else 0.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectSession(sess.sessionId) }
                                .testTag("terminal_tab_${sess.sessionId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Text(
                                    text = sess.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = { onCloseSession(sess.sessionId) },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Tutup tab",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = { showHostPickerSheet = true },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("terminal_new_tab_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tab SSH baru", modifier = Modifier.size(18.dp))
                    }
                }

                // Terminal Quick Actions
                IconButton(
                    onClick = {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    }
                ) {
                    Icon(Icons.Default.Keyboard, contentDescription = "Tampilkan keyboard")
                }

                Box {
                    IconButton(onClick = { showAppearanceMenu = true }) {
                        Icon(Icons.Default.Palette, contentDescription = "Tema & ukuran font")
                    }
                    DropdownMenu(
                        expanded = showAppearanceMenu,
                        onDismissRequest = { showAppearanceMenu = false }
                    ) {
                        Column(
                            modifier = Modifier
                                .width(240.dp)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Ukuran Font: ${settings.terminalFontSizeSp.toInt()} sp",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Slider(
                                value = settings.terminalFontSizeSp,
                                onValueChange = onChangeFontSize,
                                valueRange = 10f..20f
                            )
                            Text("Skema Warna", style = MaterialTheme.typography.labelLarge)
                            TerminalPalettes.all.forEach { pal ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(pal.background)
                                                    .border(1.dp, pal.cursor, CircleShape)
                                            )
                                            Text(pal.name)
                                        }
                                    },
                                    onClick = {
                                        onChangeTheme(pal.id)
                                        showAppearanceMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                IconButton(onClick = { onClearOutput(activeSession.sessionId) }) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Bersihkan layar")
                }

                if (activeSession.status == SessionStatus.DISCONNECTED || activeSession.status == SessionStatus.ERROR) {
                    IconButton(onClick = { onReconnectSession(activeSession.sessionId) }) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Sambungkan ulang",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 2. Invisible Keystroke Bridge for Soft & Hardware Keyboards
        BasicTextField(
            value = imeFieldValue,
            onValueChange = { next ->
                val newText = next.text
                when {
                    newText.isEmpty() -> {
                        onSendBytes(activeSession.sessionId, byteArrayOf(0x7F))
                    }
                    newText.length > sentinel.length -> {
                        val added = newText.removePrefix(sentinel)
                        for (ch in added) {
                            if (ch == '\n') {
                                onSendText(activeSession.sessionId, "\r")
                            } else {
                                transmitCharWithModifiers(ch)
                            }
                        }
                    }
                    newText != sentinel -> {
                        for (ch in newText) {
                            if (ch != ' ') transmitCharWithModifiers(ch)
                        }
                    }
                }
                imeFieldValue = TextFieldValue(sentinel, selection = TextRange(sentinel.length))
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Send
            ),
            cursorBrush = SolidColor(Color.Transparent),
            textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        when (event.key) {
                            Key.Backspace -> {
                                onSendBytes(activeSession.sessionId, byteArrayOf(0x7F))
                                true
                            }
                            Key.Enter -> {
                                onSendText(activeSession.sessionId, "\r")
                                true
                            }
                            Key.Escape -> {
                                onSendBytes(activeSession.sessionId, byteArrayOf(0x1B))
                                true
                            }
                            Key.Tab -> {
                                onSendText(activeSession.sessionId, "\t")
                                true
                            }
                            Key.DirectionUp -> {
                                onSendText(activeSession.sessionId, "\u001B[A")
                                true
                            }
                            Key.DirectionDown -> {
                                onSendText(activeSession.sessionId, "\u001B[B")
                                true
                            }
                            Key.DirectionRight -> {
                                onSendText(activeSession.sessionId, "\u001B[C")
                                true
                            }
                            Key.DirectionLeft -> {
                                onSendText(activeSession.sessionId, "\u001B[D")
                                true
                            }
                            else -> false
                        }
                    } else false
                }
                .testTag("terminal_ime_input")
        )

        // 3. Terminal Viewport (with dynamic PTY cols/rows measurement + SelectionContainer)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(palette.background)
                .clickable {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            val fontSize = settings.terminalFontSizeSp.sp
            val approxCharWidthDp = (settings.terminalFontSizeSp * 0.62f).dp
            val approxLineHeightDp = (settings.terminalFontSizeSp * 1.35f).dp
            val computedCols = floor(maxWidth / approxCharWidthDp).toInt().coerceIn(28, 180)
            val computedRows = floor(maxHeight / approxLineHeightDp).toInt().coerceIn(10, 80)

            LaunchedEffect(computedCols, computedRows, activeSession.sessionId) {
                onResizePty(computedCols, computedRows)
            }

            val allLines = remember(activeSession.snapshot) {
                if (activeSession.snapshot.isAlternateScreen) {
                    activeSession.snapshot.screenLines
                } else {
                    activeSession.snapshot.scrollbackLines + activeSession.snapshot.screenLines
                }
            }

            val listState = rememberLazyListState()
            LaunchedEffect(allLines.size, activeSession.sessionId) {
                if (allLines.isNotEmpty() && !activeSession.snapshot.isAlternateScreen) {
                    listState.scrollToItem(allLines.lastIndex)
                }
            }

            SelectionContainer {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(allLines) { line ->
                        Text(
                            text = line,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = fontSize,
                            lineHeight = (settings.terminalFontSizeSp * 1.35f).sp,
                            color = palette.foreground
                        )
                    }
                }
            }
        }

        // 4. Termius Extra Keys Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExtraKeyButton("ESC") {
                    onSendBytes(activeSession.sessionId, byteArrayOf(0x1B))
                }
                ExtraKeyButton("TAB") {
                    onSendText(activeSession.sessionId, "\t")
                }
                ExtraKeyButton("CTRL", active = ctrlActive) {
                    ctrlActive = !ctrlActive
                }
                ExtraKeyButton("ALT", active = altActive) {
                    altActive = !altActive
                }
                ExtraKeyButton("^C") {
                    onSendBytes(activeSession.sessionId, byteArrayOf(0x03))
                }
                ExtraKeyButton("↑") {
                    onSendText(activeSession.sessionId, "\u001B[A")
                }
                ExtraKeyButton("↓") {
                    onSendText(activeSession.sessionId, "\u001B[B")
                }
                ExtraKeyButton("←") {
                    onSendText(activeSession.sessionId, "\u001B[D")
                }
                ExtraKeyButton("→") {
                    onSendText(activeSession.sessionId, "\u001B[C")
                }
                ExtraKeyButton("HOME") {
                    onSendText(activeSession.sessionId, "\u001B[H")
                }
                ExtraKeyButton("END") {
                    onSendText(activeSession.sessionId, "\u001B[F")
                }
                ExtraKeyButton("/") { transmitCharWithModifiers('/') }
                ExtraKeyButton("-") { transmitCharWithModifiers('-') }
                ExtraKeyButton("|") { transmitCharWithModifiers('|') }
                ExtraKeyButton("~") { transmitCharWithModifiers('~') }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showSnippetsSheet = true }
                        .testTag("terminal_snippets_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "Snippets",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }

    if (showSnippetsSheet) {
        ModalBottomSheet(onDismissRequest = { showSnippetsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Jalankan Snippet", style = MaterialTheme.typography.titleLarge)
                if (snippets.isEmpty()) {
                    Text(
                        "Belum ada snippet tersimpan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(snippets, key = { it.id }) { snip ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onRunSnippet(snip)
                                        showSnippetsSheet = false
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(snip.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        snip.command,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showHostPickerSheet) {
        ModalBottomSheet(onDismissRequest = { showHostPickerSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Buka Tab Terminal Baru", style = MaterialTheme.typography.titleLarge)
                if (hosts.isEmpty()) {
                    Text(
                        "Tambahkan Host di tab Hosts terlebih dahulu.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(hosts, key = { it.id }) { h ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHostPickerSheet = false
                                        onConnectHost(h)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Dns, null, tint = Color(h.accentColor))
                                    Column {
                                        Text(h.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${h.username}@${h.hostname}:${h.port}",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ExtraKeyButton(
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun EmptyTerminalView(
    hosts: List<HostEntity>,
    onConnectHost: (HostEntity) -> Unit,
    onNavigateToHosts: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Terminal,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text("Tidak Ada Sesi Terminal Aktif", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Pilih host di bawah atau buka tab Hosts untuk memulai sesi SSH interaktif.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))
        if (hosts.isNotEmpty()) {
            hosts.take(4).forEach { h ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { onConnectHost(h) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Dns, null, tint = Color(h.accentColor))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(h.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${h.username}@${h.hostname}:${h.port}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "Hubungkan",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else {
            Button(onClick = onNavigateToHosts) {
                Text("Buka Hosts Vault")
            }
        }
    }
}

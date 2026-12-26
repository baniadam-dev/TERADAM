package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.local.KnownHostEntity
import com.example.ui.components.ThemeAppearanceCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerminalPalettes
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun SettingsScreen(
    settings: AppSettings,
    knownHosts: List<KnownHostEntity>,
    onChangeTheme: (String) -> Unit,
    onChangeFontSize: (Float) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetHapticBell: (Boolean) -> Unit,
    onSetShowHiddenSftp: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAppPalette: (String) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetAmoledBlack: (Boolean) -> Unit,
    onDeleteKnownHost: (Long) -> Unit,
    onClearKnownHosts: () -> Unit,
    onExportVaultJson: suspend () -> String,
    onImportVaultJson: (String) -> Unit,
    onNotify: (String) -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = remember(settings.terminalThemeId) { TerminalPalettes.byId(settings.terminalThemeId) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val jsonStr = onExportVaultJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonStr.toByteArray(Charsets.UTF_8))
                    }
                    onNotify("Backup Vault diekspor ke JSON")
                } catch (e: Exception) {
                    onNotify("Gagal ekspor: ${e.localizedMessage}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!raw.isNullOrBlank()) {
                    onImportVaultJson(raw)
                }
            } catch (e: Exception) {
                onNotify("Gagal membaca file backup: ${e.localizedMessage}")
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Setelan & Keamanan", style = MaterialTheme.typography.headlineMedium)
            }

            // App Theme & Color Palette Selector
            item {
                ThemeAppearanceCard(
                    settings = settings,
                    onSelectThemeMode = onSetThemeMode,
                    onSelectPalette = onSetAppPalette,
                    onToggleDynamicColor = onSetDynamicColor,
                    onToggleAmoledBlack = onSetAmoledBlack
                )
            }

            // Live Terminal Appearance Preview
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Tampilan Terminal", style = MaterialTheme.typography.titleMedium)

                        Surface(
                            color = palette.background,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, palette.cursor.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "admin@prod-gateway:~$ systemctl status nginx",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = settings.terminalFontSizeSp.sp,
                                    color = palette.ansiColors[2]
                                )
                                Text(
                                    text = "● nginx.service - A high performance web server",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = settings.terminalFontSizeSp.sp,
                                    color = palette.foreground
                                )
                                Text(
                                    text = "   Active: active (running) • 48ms",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = settings.terminalFontSizeSp.sp,
                                    color = palette.ansiColors[6]
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TerminalPalettes.all.forEach { pal ->
                                FilterChip(
                                    selected = settings.terminalThemeId == pal.id,
                                    onClick = { onChangeTheme(pal.id) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(pal.background)
                                                .border(1.dp, pal.cursor, CircleShape)
                                        )
                                    },
                                    label = { Text(pal.name) }
                                )
                            }
                        }

                        Text(
                            text = "Ukuran Font Default: ${settings.terminalFontSizeSp.toInt()} sp",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = settings.terminalFontSizeSp,
                            onValueChange = onChangeFontSize,
                            valueRange = 10f..20f
                        )
                    }
                }
            }

            // Preferences
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        SettingSwitchRow(
                            title = "Layar Tetap Menyala",
                            subtitle = "Jaga layar tetap aktif saat sesi SSH terhubung",
                            checked = settings.keepScreenOn,
                            onCheckedChange = onSetKeepScreenOn
                        )
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        SettingSwitchRow(
                            title = "Getar Haptic Terminal Bell",
                            subtitle = "Getarkan perangkat saat karakter BEL (\\a) diterima",
                            checked = settings.hapticBell,
                            onCheckedChange = onSetHapticBell
                        )
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        SettingSwitchRow(
                            title = "Tampilkan File Tersembunyi SFTP",
                            subtitle = "Tampilkan file dot (.env, .ssh, .gitignore) di SFTP",
                            checked = settings.showHiddenSftpFiles,
                            onCheckedChange = onSetShowHiddenSftp
                        )
                    }
                }
            }

            // Backup & Restore JSON
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Cadangkan & Pulihkan Vault", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Ekspor konfigurasi Host dan Snippet ke file JSON lokal (password dan private key dikecualikan demi keamanan).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { exportLauncher.launch("teradam-backup.json") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Backup, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ekspor JSON")
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Restore, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Impor JSON")
                            }
                        }
                    }
                }
            }

            // Known Hosts Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Security, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Known Hosts (${knownHosts.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    if (knownHosts.isNotEmpty()) {
                        TextButton(onClick = onClearKnownHosts) {
                            Text("Hapus Semua", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (knownHosts.isEmpty()) {
                item {
                    Text(
                        text = "Belum ada fingerprint host yang dipercaya. Fingerprint akan otomatis tercatat saat Anda memverifikasi koneksi SSH pertama kali.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(knownHosts, key = { it.id }) { kh ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${kh.hostname}:${kh.port} (${kh.algorithm})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    kh.fingerprint,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDeleteKnownHost(kh.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Cabut kepercayaan", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            item {
                val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenAbout() }
                        .testTag("settings_about_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tentang TERADAM",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "© $currentYear BANI ADAM & Asisten AI Gemini",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Buka halaman tentang",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

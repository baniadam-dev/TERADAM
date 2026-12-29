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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.HostEntity
import com.example.data.local.PortForwardEntity
import com.example.data.local.PortForwardType
import com.example.data.local.SnippetEntity
import com.example.data.local.SshKeyEntity
import com.example.ssh.KeyAlgorithm
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun VaultToolsScreen(
    keys: List<SshKeyEntity>,
    snippets: List<SnippetEntity>,
    portForwards: List<PortForwardEntity>,
    hosts: List<HostEntity>,
    activeTunnelIds: Set<Long>,
    tunnelError: String?,
    onGenerateKey: (String, KeyAlgorithm, String, (Result<Unit>) -> Unit) -> Unit,
    onImportKey: (String, String, String, (Result<Unit>) -> Unit) -> Unit,
    onDeleteKey: (Long) -> Unit,
    onSaveSnippet: (Long, String, String, String, Boolean) -> Unit,
    onDeleteSnippet: (Long) -> Unit,
    onRunSnippet: (SnippetEntity) -> Unit,
    onSavePortForward: (Long, String, Long, String, String, Int, String, Int) -> Unit,
    onDeletePortForward: (Long) -> Unit,
    onTogglePortForward: (PortForwardEntity) -> Unit,
    onClearTunnelError: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Keychain, 1 = Snippets, 2 = Port Forward
    var showGenerateKeyDialog by remember { mutableStateOf(false) }
    var showImportKeyDialog by remember { mutableStateOf(false) }
    var editingSnippet by remember { mutableStateOf<SnippetEntity?>(null) }
    var showSnippetDialog by remember { mutableStateOf(false) }
    var showPortForwardDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedSection) {
                        0 -> showGenerateKeyDialog = true
                        1 -> {
                            editingSnippet = null
                            showSnippetDialog = true
                        }
                        2 -> showPortForwardDialog = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("vault_tools_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah item")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 780.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Keychain, Snippets & Tunnels", style = MaterialTheme.typography.headlineMedium)

                val tabs = listOf("Keychain", "Snippets", "Port Forward")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, title ->
                        SegmentedButton(
                            selected = selectedSection == idx,
                            onClick = { selectedSection = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                            modifier = Modifier.testTag("vault_segment_$idx")
                        ) {
                            Text(title, maxLines = 1)
                        }
                    }
                }

                when (selectedSection) {
                    0 -> KeychainTabContent(
                        keys = keys,
                        onOpenGenerate = { showGenerateKeyDialog = true },
                        onOpenImport = { showImportKeyDialog = true },
                        onDeleteKey = onDeleteKey,
                        onNotify = onNotify
                    )
                    1 -> SnippetsTabContent(
                        snippets = snippets,
                        onRunSnippet = onRunSnippet,
                        onEditSnippet = {
                            editingSnippet = it
                            showSnippetDialog = true
                        },
                        onDeleteSnippet = onDeleteSnippet
                    )
                    2 -> PortForwardTabContent(
                        rules = portForwards,
                        hosts = hosts,
                        activeTunnelIds = activeTunnelIds,
                        tunnelError = tunnelError,
                        onToggleRule = onTogglePortForward,
                        onDeleteRule = onDeletePortForward,
                        onClearError = onClearTunnelError
                    )
                }
            }
        }
    }

    if (showGenerateKeyDialog) {
        GenerateKeyDialog(
            onDismiss = { showGenerateKeyDialog = false },
            onGenerate = { name, algo, passphrase ->
                onGenerateKey(name, algo, passphrase) { res ->
                    res.onSuccess { showGenerateKeyDialog = false }
                        .onFailure { onNotify("Gagal membuat kunci: ${it.localizedMessage}") }
                }
            }
        )
    }

    if (showImportKeyDialog) {
        ImportKeyDialog(
            onDismiss = { showImportKeyDialog = false },
            onImport = { name, rawKey, passphrase ->
                onImportKey(name, rawKey, passphrase) { res ->
                    res.onSuccess { showImportKeyDialog = false }
                        .onFailure { onNotify("Gagal impor kunci: ${it.localizedMessage}") }
                }
            }
        )
    }

    if (showSnippetDialog) {
        SnippetEditorDialog(
            initial = editingSnippet,
            onDismiss = { showSnippetDialog = false },
            onSave = { id, title, cmd, cat, autoExec ->
                onSaveSnippet(id, title, cmd, cat, autoExec)
                showSnippetDialog = false
            }
        )
    }

    if (showPortForwardDialog) {
        PortForwardEditorDialog(
            hosts = hosts,
            onDismiss = { showPortForwardDialog = false },
            onSave = { label, hostId, type, bindAddr, localPort, targetHost, targetPort ->
                onSavePortForward(0, label, hostId, type, bindAddr, localPort, targetHost, targetPort)
                showPortForwardDialog = false
            }
        )
    }
}

@Composable
private fun KeychainTabContent(
    keys: List<SshKeyEntity>,
    onOpenGenerate: () -> Unit,
    onOpenImport: () -> Unit,
    onDeleteKey: (Long) -> Unit,
    onNotify: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenGenerate,
                modifier = Modifier
                    .weight(1f)
                    .testTag("generate_key_button")
            ) {
                Icon(Icons.Default.Key, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Buat Kunci")
            }
            OutlinedButton(
                onClick = onOpenImport,
                modifier = Modifier
                    .weight(1f)
                    .testTag("import_key_button")
            ) {
                Icon(Icons.Default.UploadFile, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Impor Kunci")
            }
        }

        if (keys.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Keychain Masih Kosong", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Buat pasangan kunci Ed25519 / RSA langsung di perangkat atau impor private key yang sudah ada. Semua private key dienkripsi via Android Keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(keys, key = { it.id }) { key ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Key, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(key.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = key.algorithm,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(key.publicKey))
                                        onNotify("Public key disalin ke clipboard")
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Salin public key")
                                }
                                IconButton(onClick = { onDeleteKey(key.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus kunci", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Text(
                                text = key.fingerprint,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnippetsTabContent(
    snippets: List<SnippetEntity>,
    onRunSnippet: (SnippetEntity) -> Unit,
    onEditSnippet: (SnippetEntity) -> Unit,
    onDeleteSnippet: (Long) -> Unit
) {
    var selectedCat by remember { mutableStateOf("Semua") }
    val categories = remember(snippets) {
        listOf("Semua") + snippets.map { it.category }.distinct().sorted()
    }
    val visible = remember(snippets, selectedCat) {
        if (selectedCat == "Semua") snippets else snippets.filter { it.category == selectedCat }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(cat) }
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(visible, key = { it.id }) { snip ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Code, null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snip.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${snip.category} • ${if (snip.autoExecute) "Auto-Enter" else "Tempel saja"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onRunSnippet(snip) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Jalankan di Terminal", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onEditSnippet(snip) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit snippet")
                            }
                            IconButton(onClick = { onDeleteSnippet(snip.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus snippet", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = snip.command,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortForwardTabContent(
    rules: List<PortForwardEntity>,
    hosts: List<HostEntity>,
    activeTunnelIds: Set<Long>,
    tunnelError: String?,
    onToggleRule: (PortForwardEntity) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onClearError: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (tunnelError != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClearError() }
            ) {
                Text(
                    text = "$tunnelError (Ketuk untuk tutup)",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (rules.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Belum Ada Aturan Port Forwarding", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Buat SSH Tunnel Lokal (-L) atau Remote (-R) untuk mengakses database, dashboard web internal, atau port terproteksi melalui terowongan terenkripsi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(rules, key = { it.id }) { rule ->
                    val hostLabel = hosts.firstOrNull { it.id == rule.hostId }?.label ?: "Host #${rule.hostId}"
                    val isActive = rule.id in activeTunnelIds
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(14.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.SwapHoriz,
                                contentDescription = null,
                                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${if (rule.forwardType == PortForwardType.LOCAL.name) "-L" else "-R"} ${rule.bindAddress}:${rule.localPort} → ${rule.targetHost}:${rule.targetPort}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Via: $hostLabel • ${if (isActive) "Aktif" else "Mati"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isActive,
                                onCheckedChange = { onToggleRule(rule) }
                            )
                            IconButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus tunnel", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenerateKeyDialog(
    onDismiss: () -> Unit,
    onGenerate: (String, KeyAlgorithm, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var algo by remember { mutableStateOf(KeyAlgorithm.ED25519) }
    var passphrase by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Pasangan Kunci SSH") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Kunci (cth. Prod Deploy Key)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Algoritma", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KeyAlgorithm.entries.forEach { entry ->
                        FilterChip(
                            selected = algo == entry,
                            onClick = {
                                algo = entry
                                if (entry == KeyAlgorithm.ED25519) {
                                    passphrase = ""
                                }
                            },
                            label = { Text(entry.label) }
                        )
                    }
                }
                val isEd25519 = algo == KeyAlgorithm.ED25519
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    enabled = !isEd25519,
                    label = { Text("Passphrase (opsional)") },
                    supportingText = if (isEd25519) {
                        {
                            Text("Ed25519 otomatis terenkripsi Android Keystore di perangkat. Pilih RSA/ECDSA jika butuh passphrase file.")
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(name.trim(), algo, passphrase) },
                enabled = name.isNotBlank()
            ) {
                Text("Generate")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun ImportKeyDialog(
    onDismiss: () -> Unit,
    onImport: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var rawKey by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                rawKey = reader.readText()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Impor Private Key SSH") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Kunci") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { fileLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.UploadFile, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pilih File Kunci (.pem / id_ed25519)")
                }
                OutlinedTextField(
                    value = rawKey,
                    onValueChange = { rawKey = it },
                    label = { Text("Isi Private Key (PEM / OpenSSH)") },
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase (jika terkunci)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(name.trim(), rawKey, passphrase) },
                enabled = name.isNotBlank() && rawKey.isNotBlank()
            ) {
                Text("Impor")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun SnippetEditorDialog(
    initial: SnippetEntity?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var command by remember { mutableStateOf(initial?.command ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "System") }
    var autoExecute by remember { mutableStateOf(initial?.autoExecute ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Snippet" else "Edit Snippet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Snippet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    label = { Text("Perintah / Script") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori (cth. Docker, System, Git)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Eksekusi otomatis (Enter)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = autoExecute, onCheckedChange = { autoExecute = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(initial?.id ?: 0, title, command, category, autoExecute) },
                enabled = title.isNotBlank() && command.isNotBlank()
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun PortForwardEditorDialog(
    hosts: List<HostEntity>,
    onDismiss: () -> Unit,
    onSave: (String, Long, String, String, Int, String, Int) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var selectedHostId by remember { mutableLongStateOf(hosts.firstOrNull()?.id ?: 0L) }
    var forwardType by remember { mutableStateOf(PortForwardType.LOCAL.name) }
    var bindAddress by remember { mutableStateOf("127.0.0.1") }
    var localPort by remember { mutableStateOf("5432") }
    var targetHost by remember { mutableStateOf("127.0.0.1") }
    var targetPort by remember { mutableStateOf("5432") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Aturan Port Forwarding") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hosts.isEmpty()) {
                    Text(
                        "Anda perlu menambahkan minimal 1 Host SSH terlebih dahulu.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Nama Tunnel (cth. Postgres Prod)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Pilih Host SSH", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        hosts.forEach { h ->
                            FilterChip(
                                selected = selectedHostId == h.id,
                                onClick = { selectedHostId = h.id },
                                label = { Text(h.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = forwardType == PortForwardType.LOCAL.name,
                            onClick = { forwardType = PortForwardType.LOCAL.name },
                            label = { Text("Local (-L)") }
                        )
                        FilterChip(
                            selected = forwardType == PortForwardType.REMOTE.name,
                            onClick = { forwardType = PortForwardType.REMOTE.name },
                            label = { Text("Remote (-R)") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bindAddress,
                            onValueChange = { bindAddress = it },
                            label = { Text("Bind IP") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = localPort,
                            onValueChange = { if (it.all(Char::isDigit)) localPort = it },
                            label = { Text("Port Lokal") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetHost,
                            onValueChange = { targetHost = it },
                            label = { Text("Target Host") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = targetPort,
                            onValueChange = { if (it.all(Char::isDigit)) targetPort = it },
                            label = { Text("Target Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        label.ifBlank { "Tunnel $localPort->$targetPort" },
                        selectedHostId,
                        forwardType,
                        bindAddress,
                        localPort.toIntOrNull() ?: 5432,
                        targetHost,
                        targetPort.toIntOrNull() ?: 5432
                    )
                },
                enabled = hosts.isNotEmpty() && selectedHostId > 0 && (localPort.toIntOrNull() ?: 0) > 0 && (targetPort.toIntOrNull() ?: 0) > 0
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

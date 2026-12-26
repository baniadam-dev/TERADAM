package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AuthType
import com.example.data.local.HostEntity
import com.example.data.local.SshKeyEntity
import com.example.ui.theme.HostAccentColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TerminalPalettes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostsScreen(
    hosts: List<HostEntity>,
    keys: List<SshKeyEntity>,
    activeSessionsCount: Int,
    onConnectHost: (HostEntity) -> Unit,
    onOpenSftp: (HostEntity) -> Unit,
    onQuickConnect: (String, String) -> Unit,
    onSaveHost: (
        id: Long,
        label: String,
        hostname: String,
        port: Int,
        username: String,
        groupName: String,
        authType: AuthType,
        plainPassword: String?,
        keyId: Long?,
        startupCommand: String,
        jumpHostNote: String,
        accentColor: Long,
        keepAliveSeconds: Int,
        terminalThemeId: String
    ) -> Unit,
    onCloneHost: (HostEntity) -> Unit,
    onDeleteHost: (Long) -> Unit,
    onGoToTerminal: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("Semua") }
    var quickTarget by remember { mutableStateOf("") }
    var showQuickConnectPassword by remember { mutableStateOf(false) }
    var quickPassword by remember { mutableStateOf("") }

    var editingHost by remember { mutableStateOf<HostEntity?>(null) }
    var showHostSheet by remember { mutableStateOf(false) }
    var hostToDelete by remember { mutableStateOf<HostEntity?>(null) }

    val groups = remember(hosts) {
        val dynamic = hosts.map { it.groupName.ifBlank { "Umum" } }.distinct().sorted()
        listOf("Semua") + dynamic
    }

    val filteredHosts = remember(hosts, searchQuery, selectedGroup) {
        hosts.filter { h ->
            val groupMatch = selectedGroup == "Semua" || h.groupName.equals(selectedGroup, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val queryMatch = q.isEmpty() ||
                h.label.lowercase().contains(q) ||
                h.hostname.lowercase().contains(q) ||
                h.username.lowercase().contains(q) ||
                h.groupName.lowercase().contains(q)
            groupMatch && queryMatch
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingHost = null
                    showHostSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_host_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Host")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Hosts Vault",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${hosts.size} server tersimpan • Terenkripsi lokal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (activeSessionsCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onGoToTerminal() }
                                    .testTag("active_sessions_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Text(
                                        text = "$activeSessionsCount Sesi Aktif",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Connect Bar ala Termius
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(16.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Quick Connect",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = quickTarget,
                                    onValueChange = { quickTarget = it },
                                    placeholder = {
                                        Text(
                                            "user@192.168.1.10:22",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            if (quickTarget.isNotBlank()) {
                                                onQuickConnect(quickTarget, "")
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("quick_connect_input")
                                )
                                Button(
                                    onClick = {
                                        if (quickTarget.isNotBlank()) {
                                            showQuickConnectPassword = true
                                        }
                                    },
                                    enabled = quickTarget.isNotBlank(),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("quick_connect_button")
                                ) {
                                    Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("SSH")
                                }
                            }
                        }
                    }
                }

                // Search & Group Filter
                if (hosts.isNotEmpty()) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari alias, IP, username, atau grup...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Bersihkan pencarian")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_hosts_input")
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            groups.forEach { group ->
                                FilterChip(
                                    selected = selectedGroup == group,
                                    onClick = { selectedGroup = group },
                                    label = { Text(group) },
                                    modifier = Modifier.testTag("group_chip_$group")
                                )
                            }
                        }
                    }
                }

                if (filteredHosts.isEmpty()) {
                    item {
                        EmptyHostsCard(
                            isSearchEmpty = hosts.isNotEmpty(),
                            onAddHost = {
                                editingHost = null
                                showHostSheet = true
                            }
                        )
                    }
                } else {
                    items(filteredHosts, key = { it.id }) { host ->
                        HostCard(
                            host = host,
                            onConnect = { onConnectHost(host) },
                            onOpenSftp = { onOpenSftp(host) },
                            onEdit = {
                                editingHost = host
                                showHostSheet = true
                            },
                            onClone = { onCloneHost(host) },
                            onDelete = { hostToDelete = host }
                        )
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showQuickConnectPassword) {
        AlertDialog(
            onDismissRequest = { showQuickConnectPassword = false },
            title = { Text("Quick Connect SSH") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Target: $quickTarget",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = quickPassword,
                        onValueChange = { quickPassword = it },
                        label = { Text("Password (opsional, bisa diisi nanti)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showQuickConnectPassword = false
                        onQuickConnect(quickTarget, quickPassword)
                        quickPassword = ""
                    }
                ) {
                    Text("Hubungkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickConnectPassword = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showHostSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHostSheet = false },
            sheetState = sheetState
        ) {
            HostEditorSheetContent(
                initialHost = editingHost,
                availableKeys = keys,
                onDismiss = { showHostSheet = false },
                onSave = { id, label, hostname, port, username, groupName, authType, plainPass, keyId, startup, jumpNote, accent, keepAlive, termTheme ->
                    onSaveHost(
                        id, label, hostname, port, username, groupName,
                        authType, plainPass, keyId, startup, jumpNote, accent, keepAlive, termTheme
                    )
                    showHostSheet = false
                }
            )
        }
    }

    hostToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { hostToDelete = null },
            title = { Text("Hapus Host?") },
            text = { Text("Host \"${target.label}\" (${target.hostname}) akan dihapus dari Vault.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteHost(target.id)
                        hostToDelete = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { hostToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun HostCard(
    host: HostEntity,
    onConnect: () -> Unit,
    onOpenSftp: () -> Unit,
    onEdit: () -> Unit,
    onClone: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accent = Color(host.accentColor)

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable { onConnect() }
            .testTag("host_card_${host.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Dns,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = host.label.ifBlank { host.hostname },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = host.groupName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${host.username}@${host.hostname}:${host.port}",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val authLabel = when (host.authType) {
                        AuthType.KEY.name -> "SSH Key"
                        AuthType.INTERACTIVE.name -> "Interaktif"
                        else -> "Password"
                    }
                    Icon(
                        imageVector = if (host.authType == AuthType.KEY.name) Icons.Default.Key else Icons.Default.Password,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = authLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (host.lastConnectedAt != null) {
                        val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
                        Text(
                            text = "• ${fmt.format(Date(host.lastConnectedAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            IconButton(
                onClick = onOpenSftp,
                modifier = Modifier.testTag("host_sftp_btn_${host.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = "Buka SFTP",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }

            IconButton(
                onClick = onConnect,
                modifier = Modifier.testTag("host_connect_btn_${host.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = "Hubungkan SSH",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Opsi host")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit Host") },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplikat") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                        onClick = {
                            menuExpanded = false
                            onClone()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHostsCard(
    isSearchEmpty: Boolean,
    onAddHost: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isSearchEmpty) {
                Image(
                    painter = painterResource(id = R.drawable.img_vault_empty_1794922764407),
                    contentDescription = "Ilustrasi Server Vault",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
            Text(
                text = if (isSearchEmpty) "Host Tidak Ditemukan" else "Belum Ada Host di Vault",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = if (isSearchEmpty) {
                    "Ubah kata kunci pencarian atau pilih grup lain."
                } else {
                    "Simpan server Linux, VPS, container, atau Raspberry Pi Anda lengkap dengan kredensial terenkripsi, SSH Key, dan perintah startup."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isSearchEmpty) {
                Button(
                    onClick = onAddHost,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("empty_add_host_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Tambah Host Pertama")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HostEditorSheetContent(
    initialHost: HostEntity?,
    availableKeys: List<SshKeyEntity>,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        label: String,
        hostname: String,
        port: Int,
        username: String,
        groupName: String,
        authType: AuthType,
        plainPassword: String?,
        keyId: Long?,
        startupCommand: String,
        jumpHostNote: String,
        accentColor: Long,
        keepAliveSeconds: Int,
        terminalThemeId: String
    ) -> Unit
) {
    var label by remember { mutableStateOf(initialHost?.label ?: "") }
    var hostname by remember { mutableStateOf(initialHost?.hostname ?: "") }
    var portText by remember { mutableStateOf((initialHost?.port ?: 22).toString()) }
    var username by remember { mutableStateOf(initialHost?.username ?: "root") }
    var groupName by remember { mutableStateOf(initialHost?.groupName ?: "Production") }
    var authType by remember {
        mutableStateOf(
            AuthType.entries.firstOrNull { it.name == initialHost?.authType } ?: AuthType.PASSWORD
        )
    }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedKeyId by remember { mutableStateOf(initialHost?.keyId ?: availableKeys.firstOrNull()?.id) }
    var startupCommand by remember { mutableStateOf(initialHost?.startupCommand ?: "") }
    var jumpHostNote by remember { mutableStateOf(initialHost?.jumpHostNote ?: "") }
    var accentColor by remember { mutableLongStateOf(initialHost?.accentColor ?: HostAccentColors.first()) }
    var keepAliveText by remember { mutableStateOf((initialHost?.keepAliveSeconds ?: 30).toString()) }
    var terminalThemeId by remember { mutableStateOf(initialHost?.terminalThemeId ?: "") }

    val canSave = hostname.isNotBlank() && username.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (initialHost == null) "Tambah Host SSH Baru" else "Edit Host SSH",
            style = MaterialTheme.typography.headlineMedium
        )

        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Alias / Label (cth. Prod API 1)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("host_label_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = hostname,
                onValueChange = { hostname = it },
                label = { Text("Hostname / IP *") },
                singleLine = true,
                modifier = Modifier
                    .weight(2.2f)
                    .testTag("host_address_input")
            )
            OutlinedTextField(
                value = portText,
                onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) portText = it },
                label = { Text("Port") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("host_port_input")
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username *") },
                singleLine = true,
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("host_username_input")
            )
            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it },
                label = { Text("Grup") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("host_group_input")
            )
        }

        Text("Metode Autentikasi", style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val options = listOf(
                AuthType.PASSWORD to "Password",
                AuthType.KEY to "SSH Key",
                AuthType.INTERACTIVE to "Interaktif"
            )
            options.forEachIndexed { idx, (type, title) ->
                SegmentedButton(
                    selected = authType == type,
                    onClick = { authType = type },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size)
                ) {
                    Text(title, maxLines = 1)
                }
            }
        }

        when (authType) {
            AuthType.PASSWORD -> {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = {
                        Text(
                            if (initialHost != null && initialHost.encryptedPassword.isNotEmpty()) {
                                "Password baru (kosongkan jika tetap)"
                            } else {
                                "Password SSH"
                            }
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Tampilkan password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("host_password_input")
                )
            }
            AuthType.KEY -> {
                if (availableKeys.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada SSH Key di Keychain. Buat atau impor kunci di tab Keychain terlebih dahulu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Pilih Kunci dari Keychain", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableKeys.forEach { key ->
                                FilterChip(
                                    selected = selectedKeyId == key.id,
                                    onClick = { selectedKeyId = key.id },
                                    label = { Text("${key.name} (${key.algorithm})") }
                                )
                            }
                        }
                    }
                }
            }
            AuthType.INTERACTIVE -> {
                Text(
                    text = "Password akan ditanyakan secara interaktif saat sesi dimulai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedTextField(
            value = startupCommand,
            onValueChange = { startupCommand = it },
            label = { Text("Perintah Startup (opsional, cth. tmux attach)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = keepAliveText,
                onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) keepAliveText = it },
                label = { Text("Keep-Alive (dtk)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = jumpHostNote,
                onValueChange = { jumpHostNote = it },
                label = { Text("Catatan / Env") },
                singleLine = true,
                modifier = Modifier.weight(1.5f)
            )
        }

        Text("Warna Lencana Host", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HostAccentColors.forEach { colorHex ->
                val isSelected = accentColor == colorHex
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(colorHex))
                        .then(
                            if (isSelected) {
                                Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { accentColor = colorHex }
                )
            }
        }

        Text("Tema Terminal Khusus Host", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = terminalThemeId.isEmpty(),
                onClick = { terminalThemeId = "" },
                label = { Text("Ikuti Default") }
            )
            TerminalPalettes.all.forEach { pal ->
                FilterChip(
                    selected = terminalThemeId == pal.id,
                    onClick = { terminalThemeId = pal.id },
                    label = { Text(pal.name) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            ) {
                Text("Batal")
            }
            Button(
                onClick = {
                    val effectivePassword = when {
                        authType != AuthType.PASSWORD -> ""
                        initialHost != null && password.isEmpty() -> null // preserve existing encrypted password
                        else -> password
                    }
                    onSave(
                        initialHost?.id ?: 0,
                        label.ifBlank { hostname },
                        hostname,
                        portText.toIntOrNull() ?: 22,
                        username,
                        groupName,
                        authType,
                        effectivePassword,
                        selectedKeyId,
                        startupCommand,
                        jumpHostNote,
                        accentColor,
                        keepAliveText.toIntOrNull() ?: 30,
                        terminalThemeId
                    )
                },
                enabled = canSave,
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_host_button")
            ) {
                Text("Simpan Host")
            }
        }
    }
}

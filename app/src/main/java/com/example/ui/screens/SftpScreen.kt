package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppSettings
import com.example.data.local.HostEntity
import com.example.ssh.SftpBrowserState
import com.example.ssh.SftpFileItem
import com.example.ui.theme.JetBrainsMonoFamily
import java.io.InputStream
import java.io.OutputStream

@Composable
fun SftpScreen(
    sftpState: SftpBrowserState,
    hosts: List<HostEntity>,
    settings: AppSettings,
    onOpenSftpForHost: (HostEntity) -> Unit,
    onRefresh: () -> Unit,
    onNavigatePath: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleHiddenFiles: (Boolean) -> Unit,
    onCreateFolder: (String, (Result<Unit>) -> Unit) -> Unit,
    onCreateFile: (String, (Result<Unit>) -> Unit) -> Unit,
    onRenameItem: (SftpFileItem, String, (Result<Unit>) -> Unit) -> Unit,
    onDeleteItem: (SftpFileItem, (Result<Unit>) -> Unit) -> Unit,
    onReadTextFile: (SftpFileItem, (Result<String>) -> Unit) -> Unit,
    onWriteTextFile: (String, String, (Result<Unit>) -> Unit) -> Unit,
    onDownloadFile: (SftpFileItem, OutputStream) -> Unit,
    onUploadFile: (String, InputStream) -> Unit,
    onNotify: (String) -> Unit,
    onGoToHosts: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingDownloadItem by remember { mutableStateOf<SftpFileItem?>(null) }

    val downloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val target = pendingDownloadItem
        pendingDownloadItem = null
        if (uri != null && target != null) {
            val out = context.contentResolver.openOutputStream(uri)
            if (out != null) {
                onDownloadFile(target, out)
            } else {
                onNotify("Tidak dapat membuka tujuan unduhan")
            }
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = resolveUriFileName(context, uri) ?: "uploaded_file"
            val ins = context.contentResolver.openInputStream(uri)
            if (ins != null) {
                onUploadFile(fileName, ins)
            } else {
                onNotify("Tidak dapat membaca file yang dipilih")
            }
        }
    }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<SftpFileItem?>(null) }
    var editingFilePath by remember { mutableStateOf<String?>(null) }
    var editingFileName by remember { mutableStateOf("") }
    var editingFileContent by remember { mutableStateOf("") }
    var isSavingEditor by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (!sftpState.isConnected && !sftpState.isLoading) {
            SftpHostPicker(
                hosts = hosts,
                errorMessage = sftpState.errorMessage,
                onSelectHost = onOpenSftpForHost,
                onGoToHosts = onGoToHosts
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
            ) {
                // Header Bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SFTP • ${sftpState.hostLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${sftpState.entries.size} item",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onToggleHiddenFiles(!settings.showHiddenSftpFiles) }) {
                                Icon(
                                    imageVector = if (settings.showHiddenSftpFiles) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Tampilkan file tersembunyi"
                                )
                            }
                            IconButton(onClick = { uploadLauncher.launch(arrayOf("*/*")) }) {
                                Icon(Icons.Default.UploadFile, contentDescription = "Unggah file")
                            }
                            IconButton(onClick = { showCreateFolderDialog = true }) {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = "Buat folder baru")
                            }
                            IconButton(onClick = { showCreateFileDialog = true }) {
                                Icon(Icons.Default.NoteAdd, contentDescription = "Buat file baru")
                            }
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Default.Refresh, contentDescription = "Muat ulang")
                            }
                            IconButton(onClick = onDisconnect) {
                                Icon(Icons.Default.Close, contentDescription = "Putuskan SFTP")
                            }
                        }

                        // Breadcrumb & Up Navigation
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = sftpState.currentPath != "/") { onNavigateUp() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Ke direktori induk",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("..", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val segments = remember(sftpState.currentPath) {
                                    buildPathBreadcrumbs(sftpState.currentPath)
                                }
                                segments.forEachIndexed { idx, (label, path) ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (idx == segments.lastIndex) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onNavigatePath(path) }
                                    ) {
                                        Text(
                                            text = label,
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        )
                                    }
                                    if (idx < segments.lastIndex) {
                                        Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                if (sftpState.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                sftpState.errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (sftpState.entries.isEmpty() && !sftpState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Direktori ini kosong",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(sftpState.entries, key = { it.fullPath }) { item ->
                            SftpEntryRow(
                                item = item,
                                onTap = {
                                    if (item.isDirectory) {
                                        onNavigatePath(item.fullPath)
                                    } else {
                                        onReadTextFile(item) { res ->
                                            res.onSuccess { content ->
                                                editingFilePath = item.fullPath
                                                editingFileName = item.name
                                                editingFileContent = content
                                            }.onFailure { err ->
                                                onNotify(err.localizedMessage ?: "Gagal membuka file")
                                            }
                                        }
                                    }
                                },
                                onEditText = {
                                    onReadTextFile(item) { res ->
                                        res.onSuccess { content ->
                                            editingFilePath = item.fullPath
                                            editingFileName = item.name
                                            editingFileContent = content
                                        }.onFailure { err ->
                                            onNotify(err.localizedMessage ?: "Gagal membuka file")
                                        }
                                    }
                                },
                                onDownload = {
                                    pendingDownloadItem = item
                                    downloadLauncher.launch(item.name)
                                },
                                onRename = { renameTarget = item },
                                onDelete = { deleteTarget = item }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        SimpleNameInputDialog(
            title = "Buat Folder Baru",
            label = "Nama Folder",
            initialValue = "",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                showCreateFolderDialog = false
                onCreateFolder(name) { res ->
                    res.onFailure { onNotify("Gagal membuat folder: ${it.localizedMessage}") }
                }
            }
        )
    }

    if (showCreateFileDialog) {
        SimpleNameInputDialog(
            title = "Buat File Kosong Baru",
            label = "Nama File",
            initialValue = "",
            onDismiss = { showCreateFileDialog = false },
            onConfirm = { name ->
                showCreateFileDialog = false
                onCreateFile(name) { res ->
                    res.onFailure { onNotify("Gagal membuat file: ${it.localizedMessage}") }
                }
            }
        )
    }

    renameTarget?.let { target ->
        SimpleNameInputDialog(
            title = "Ubah Nama",
            label = "Nama Baru",
            initialValue = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                onRenameItem(target, newName) { res ->
                    res.onFailure { onNotify("Gagal mengubah nama: ${it.localizedMessage}") }
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus ${if (target.isDirectory) "Folder" else "File"}?") },
            text = { Text("Hapus permanen \"${target.name}\" dari server?") },
            confirmButton = {
                Button(
                    onClick = {
                        val item = target
                        deleteTarget = null
                        onDeleteItem(item) { res ->
                            res.onFailure { onNotify("Gagal menghapus: ${it.localizedMessage}") }
                        }
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { deleteTarget = null }) { Text("Batal") }
            }
        )
    }

    editingFilePath?.let { fullPath ->
        Dialog(
            onDismissRequest = { if (!isSavingEditor) editingFilePath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(editingFileName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                fullPath,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { editingFilePath = null },
                            enabled = !isSavingEditor
                        ) {
                            Text("Tutup")
                        }
                        Button(
                            onClick = {
                                isSavingEditor = true
                                onWriteTextFile(fullPath, editingFileContent) { res ->
                                    isSavingEditor = false
                                    res.onSuccess {
                                        onNotify("File tersimpan ke server")
                                        editingFilePath = null
                                    }.onFailure { err ->
                                        onNotify("Gagal menyimpan: ${err.localizedMessage}")
                                    }
                                }
                            },
                            enabled = !isSavingEditor
                        ) {
                            if (isSavingEditor) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Simpan")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editingFileContent,
                        onValueChange = { editingFileContent = it },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SftpHostPicker(
    hosts: List<HostEntity>,
    errorMessage: String?,
    onSelectHost: (HostEntity) -> Unit,
    onGoToHosts: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("SFTP File Browser", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Pilih host untuk menjelajahi, mengedit teks, mengunggah, dan mengunduh file secara aman via SFTP.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (errorMessage != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
        if (hosts.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Belum Ada Host Tersimpan", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tambahkan server di menu Hosts untuk mulai menggunakan SFTP File Browser.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onGoToHosts) {
                            Text("Ke Menu Hosts")
                        }
                    }
                }
            }
        } else {
            items(hosts, key = { it.id }) { host ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectHost(host) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Dns, null, tint = Color(host.accentColor))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(host.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${host.username}@${host.hostname}:${host.port}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            "Buka SFTP",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SftpEntryRow(
    item: SftpFileItem,
    onTap: () -> Unit,
    onEditText: () -> Unit,
    onDownload: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onTap)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (item.isDirectory) Icons.Default.Folder else Icons.Default.Description,
                contentDescription = null,
                tint = if (item.isDirectory) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (item.permissions.isNotBlank()) append("${item.permissions} • ")
                        if (item.isDirectory) append("Folder") else append(formatByteSize(item.sizeBytes))
                    },
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Aksi file")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (!item.isDirectory) {
                        DropdownMenuItem(
                            text = { Text("Lihat / Edit Teks") },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = {
                                menuOpen = false
                                onEditText()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Unduh ke Perangkat") },
                            leadingIcon = { Icon(Icons.Default.Download, null) },
                            onClick = {
                                menuOpen = false
                                onDownload()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Ubah Nama") },
                        leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                        onClick = {
                            menuOpen = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SimpleNameInputDialog(
    title: String,
    label: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank()
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

private fun buildPathBreadcrumbs(path: String): List<Pair<String, String>> {
    val clean = path.ifBlank { "/" }
    if (clean == "/") return listOf("/" to "/")
    val parts = clean.trim('/').split('/')
    val out = mutableListOf("/" to "/")
    var acc = ""
    for (p in parts) {
        acc += "/$p"
        out.add(p to acc)
    }
    return out
}

private fun formatByteSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    val gb = mb / 1024.0
    return "%.2f GB".format(gb)
}

private fun resolveUriFileName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameIdx >= 0 && cursor.moveToFirst()) {
            return cursor.getString(nameIdx)
        }
    }
    return uri.lastPathSegment
}

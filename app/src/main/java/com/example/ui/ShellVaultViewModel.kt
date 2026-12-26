package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.AppSettings
import com.example.data.local.AuthType
import com.example.data.local.HostEntity
import com.example.data.local.KnownHostEntity
import com.example.data.local.PortForwardEntity
import com.example.data.local.SnippetEntity
import com.example.data.local.SshKeyEntity
import com.example.ssh.KeyAlgorithm
import com.example.ssh.PendingHostKeyPrompt
import com.example.ssh.PendingPasswordPrompt
import com.example.ssh.SftpBrowserState
import com.example.ssh.SftpFileItem
import com.example.ssh.SshKeyGenerator
import com.example.ssh.TerminalSessionUiState
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream

class ShellVaultViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.vaultRepository
    private val settingsStore = container.settingsStore
    private val ssh = container.sshSessionManager

    val hosts: StateFlow<List<HostEntity>> = repo.hosts.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val keys: StateFlow<List<SshKeyEntity>> = repo.keys.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val snippets: StateFlow<List<SnippetEntity>> = repo.snippets.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val portForwards: StateFlow<List<PortForwardEntity>> = repo.portForwards.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val knownHosts: StateFlow<List<KnownHostEntity>> = repo.knownHosts.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val settings: StateFlow<AppSettings> = settingsStore.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppSettings()
    )

    val sessions: StateFlow<List<TerminalSessionUiState>> = ssh.sessions
    val activeSessionId: StateFlow<String?> = ssh.activeSessionId
    val pendingHostKeyPrompt: StateFlow<PendingHostKeyPrompt?> = ssh.pendingHostKeyPrompt
    val pendingPasswordPrompt: StateFlow<PendingPasswordPrompt?> = ssh.pendingPasswordPrompt
    val sftpState: StateFlow<SftpBrowserState> = ssh.sftpState
    val activeTunnelIds: StateFlow<Set<Long>> = ssh.activeTunnelIds
    val tunnelError: StateFlow<String?> = ssh.tunnelError

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    fun notifyUser(message: String) {
        _toastMessages.tryEmit(message)
    }

    // ==================== HOSTS ====================

    fun connectHost(host: HostEntity): String {
        return ssh.connectHost(host)
    }

    fun quickConnect(rawTarget: String, password: String): String? {
        val parsed = parseQuickConnectTarget(rawTarget)
        if (parsed == null) {
            notifyUser("Format Quick Connect tidak valid. Contoh: root@192.168.1.10:22")
            return null
        }
        val (user, hostname, port) = parsed
        val tempHost = HostEntity(
            id = 0,
            label = "$user@$hostname",
            hostname = hostname,
            port = port,
            username = user,
            authType = if (password.isNotEmpty()) AuthType.PASSWORD.name else AuthType.INTERACTIVE.name,
            encryptedPassword = if (password.isNotEmpty()) container.cryptoManager.encrypt(password) else ""
        )
        return ssh.connectHost(tempHost)
    }

    private fun parseQuickConnectTarget(raw: String): Triple<String, String, Int>? {
        val cleaned = raw.trim().removePrefix("ssh ").trim()
        if (cleaned.isBlank()) return null

        var user = "root"
        var hostPart = cleaned
        if ('@' in cleaned) {
            user = cleaned.substringBefore('@').trim().ifBlank { "root" }
            hostPart = cleaned.substringAfter('@').trim()
        }
        var port = 22
        var hostname = hostPart
        if (" -p " in hostPart) {
            hostname = hostPart.substringBefore(" -p ").trim()
            port = hostPart.substringAfter(" -p ").trim().toIntOrNull()?.coerceIn(1, 65535) ?: 22
        } else if (':' in hostPart && hostPart.count { it == ':' } == 1) {
            hostname = hostPart.substringBefore(':').trim()
            port = hostPart.substringAfter(':').trim().toIntOrNull()?.coerceIn(1, 65535) ?: 22
        }
        if (hostname.isBlank()) return null
        return Triple(user, hostname, port)
    }

    fun saveHost(
        id: Long = 0,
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
        terminalThemeId: String = ""
    ) {
        viewModelScope.launch {
            repo.saveHost(
                id = id,
                label = label,
                hostname = hostname,
                port = port,
                username = username,
                groupName = groupName,
                authType = authType,
                plainPassword = plainPassword,
                keyId = keyId,
                startupCommand = startupCommand,
                jumpHostNote = jumpHostNote,
                accentColor = accentColor,
                keepAliveSeconds = keepAliveSeconds,
                terminalThemeId = terminalThemeId
            )
            notifyUser("Host \"$label\" disimpan")
        }
    }

    fun cloneHost(host: HostEntity) {
        viewModelScope.launch {
            repo.cloneHost(host)
            notifyUser("Host diduplikasi")
        }
    }

    fun deleteHost(hostId: Long) {
        viewModelScope.launch {
            repo.deleteHost(hostId)
            notifyUser("Host dihapus")
        }
    }

    // ==================== TERMINAL ====================

    fun selectSession(sessionId: String) = ssh.selectSession(sessionId)
    fun closeSession(sessionId: String) = ssh.closeSession(sessionId)
    fun reconnectSession(sessionId: String) = ssh.reconnectSession(sessionId)
    fun clearTerminalOutput(sessionId: String) = ssh.clearTerminalOutput(sessionId)
    fun sendText(sessionId: String, text: String) = ssh.sendText(sessionId, text)
    fun sendBytes(sessionId: String, bytes: ByteArray) = ssh.sendBytes(sessionId, bytes)
    fun resizeActivePty(cols: Int, rows: Int) = ssh.resizeActivePty(cols, rows)
    fun resolveHostKeyPrompt(trusted: Boolean) = ssh.resolveHostKeyPrompt(trusted)
    fun resolvePasswordPrompt(password: String?) = ssh.resolvePasswordPrompt(password)

    fun runSnippetInActiveSession(snippet: SnippetEntity): Boolean {
        val activeId = activeSessionId.value
        if (activeId == null) {
            notifyUser("Tidak ada sesi terminal aktif")
            return false
        }
        val payload = if (snippet.autoExecute) "${snippet.command}\n" else snippet.command
        ssh.sendText(activeId, payload)
        return true
    }

    // ==================== SFTP ====================

    fun openSftpForHost(host: HostEntity) = ssh.openSftpForHost(host)
    fun refreshSftp() = ssh.refreshSftp()
    fun navigateSftp(path: String) = ssh.navigateSftp(path)
    fun navigateSftpUp() = ssh.navigateSftpUp()
    fun disconnectSftp() = ssh.disconnectSftp()

    fun createSftpFolder(name: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = ssh.createSftpFolder(name.trim())
            onDone(res)
        }
    }

    fun createSftpEmptyFile(name: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = ssh.createSftpEmptyFile(name.trim())
            onDone(res)
        }
    }

    fun renameSftpItem(item: SftpFileItem, newName: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = ssh.renameSftpItem(item, newName.trim())
            onDone(res)
        }
    }

    fun deleteSftpItem(item: SftpFileItem, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = ssh.deleteSftpItem(item)
            onDone(res)
        }
    }

    fun readSftpTextFile(item: SftpFileItem, onLoaded: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val res = ssh.readSftpTextFile(item)
            onLoaded(res)
        }
    }

    fun writeSftpTextFile(fullPath: String, content: String, onSaved: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = ssh.writeSftpTextFile(fullPath, content)
            onSaved(res)
        }
    }

    fun downloadSftpFile(item: SftpFileItem, outputStream: OutputStream) {
        viewModelScope.launch {
            val res = ssh.downloadSftpFile(item, outputStream)
            res.onSuccess { notifyUser("Berhasil mengunduh ${item.name}") }
                .onFailure { notifyUser("Gagal mengunduh: ${it.localizedMessage}") }
        }
    }

    fun uploadSftpFile(fileName: String, inputStream: InputStream) {
        viewModelScope.launch {
            val res = ssh.uploadSftpFile(fileName, inputStream)
            res.onSuccess { notifyUser("Berhasil mengunggah $fileName") }
                .onFailure { notifyUser("Gagal mengunggah: ${it.localizedMessage}") }
        }
    }

    // ==================== KEYCHAIN ====================

    fun generateSshKey(name: String, algorithm: KeyAlgorithm, passphrase: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.Default) {
                SshKeyGenerator.generate(name, algorithm, passphrase)
            }
            res.onSuccess { mat ->
                repo.saveSshKey(
                    name = name,
                    algorithm = mat.algorithm,
                    publicKey = mat.publicKey,
                    plainPrivateKey = mat.privateKey,
                    plainPassphrase = passphrase,
                    fingerprint = mat.fingerprint
                )
                notifyUser("Kunci ${mat.algorithm} \"$name\" berhasil dibuat")
                onDone(Result.success(Unit))
            }.onFailure { err ->
                onDone(Result.failure(err))
            }
        }
    }

    fun importSshKey(name: String, rawPrivateKey: String, passphrase: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.Default) {
                SshKeyGenerator.inspectImportedPrivateKey(rawPrivateKey, passphrase)
            }
            res.onSuccess { mat ->
                repo.saveSshKey(
                    name = name,
                    algorithm = mat.algorithm,
                    publicKey = mat.publicKey,
                    plainPrivateKey = mat.privateKey,
                    plainPassphrase = passphrase,
                    fingerprint = mat.fingerprint
                )
                notifyUser("Kunci \"$name\" berhasil diimpor")
                onDone(Result.success(Unit))
            }.onFailure { err ->
                onDone(Result.failure(err))
            }
        }
    }

    fun deleteKey(keyId: Long) {
        viewModelScope.launch {
            repo.deleteKey(keyId)
            notifyUser("Kunci dihapus dari Keychain")
        }
    }

    // ==================== SNIPPETS ====================

    fun saveSnippet(id: Long = 0, title: String, command: String, category: String, autoExecute: Boolean) {
        viewModelScope.launch {
            repo.saveSnippet(id, title, command, category, autoExecute)
            notifyUser("Snippet \"$title\" disimpan")
        }
    }

    fun deleteSnippet(id: Long) {
        viewModelScope.launch {
            repo.deleteSnippet(id)
            notifyUser("Snippet dihapus")
        }
    }

    // ==================== PORT FORWARDING ====================

    fun savePortForward(
        id: Long = 0,
        label: String,
        hostId: Long,
        forwardType: String,
        bindAddress: String,
        localPort: Int,
        targetHost: String,
        targetPort: Int
    ) {
        viewModelScope.launch {
            repo.savePortForward(id, label, hostId, forwardType, bindAddress, localPort, targetHost, targetPort)
            notifyUser("Aturan Port Forwarding disimpan")
        }
    }

    fun deletePortForward(id: Long) {
        viewModelScope.launch {
            repo.deletePortForward(id)
            notifyUser("Aturan Port Forwarding dihapus")
        }
    }

    fun togglePortForward(rule: PortForwardEntity) {
        viewModelScope.launch {
            val host = repo.getHostById(rule.hostId)
            if (host == null) {
                notifyUser("Host untuk tunnel ini tidak ditemukan")
                return@launch
            }
            ssh.togglePortForward(rule, host)
        }
    }

    fun clearTunnelError() = ssh.clearTunnelError()

    // ==================== KNOWN HOSTS & SETTINGS ====================

    fun deleteKnownHost(id: Long) {
        viewModelScope.launch {
            repo.deleteKnownHost(id)
            notifyUser("Fingerprint host dihapus")
        }
    }

    fun clearKnownHosts() {
        viewModelScope.launch {
            repo.clearKnownHosts()
            notifyUser("Semua Known Hosts dibersihkan")
        }
    }

    fun setTerminalTheme(themeId: String) {
        viewModelScope.launch { settingsStore.setTerminalTheme(themeId) }
    }

    fun setTerminalFontSize(sizeSp: Float) {
        viewModelScope.launch { settingsStore.setTerminalFontSize(sizeSp) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setKeepScreenOn(enabled) }
    }

    fun setHapticBell(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHapticBell(enabled) }
    }

    fun setShowHiddenSftpFiles(show: Boolean) {
        viewModelScope.launch {
            settingsStore.setShowHiddenSftpFiles(show)
            if (sftpState.value.isConnected) ssh.refreshSftp()
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setAppPalette(paletteId: String) {
        viewModelScope.launch { settingsStore.setAppPalette(paletteId) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDynamicColor(enabled) }
    }

    fun setAmoledBlack(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAmoledBlack(enabled) }
    }

    suspend fun exportVaultJson(): String = repo.exportVaultJson()

    fun importVaultJson(rawJson: String) {
        viewModelScope.launch {
            val res = repo.importVaultJson(rawJson)
            res.onSuccess { (h, s) ->
                notifyUser("Impor selesai: $h Host & $s Snippet ditambahkan")
            }.onFailure {
                notifyUser("Gagal impor JSON: ${it.localizedMessage}")
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ShellVaultViewModel(container) as T
        }
    }
}

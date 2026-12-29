package com.example.ssh

import android.util.Base64
import com.example.data.SettingsStore
import com.example.data.VaultRepository
import com.example.data.local.AuthType
import com.example.data.local.HostEntity
import com.example.data.local.PortForwardEntity
import com.example.data.local.PortForwardType
import com.example.ui.theme.TerminalPalettes
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Properties
import java.util.UUID
import java.util.Vector
import java.util.concurrent.ConcurrentHashMap

enum class SessionStatus {
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    ERROR
}

data class PendingHostKeyPrompt(
    val id: String = UUID.randomUUID().toString(),
    val hostname: String,
    val port: Int,
    val algorithm: String,
    val fingerprint: String,
    val hostKeyBase64: String,
    val isKeyChanged: Boolean,
    val decision: CompletableDeferred<Boolean>
)

data class PendingPasswordPrompt(
    val id: String = UUID.randomUUID().toString(),
    val promptText: String,
    val response: CompletableDeferred<String?>
)

data class TerminalSessionUiState(
    val sessionId: String,
    val hostId: Long?,
    val title: String,
    val subtitle: String,
    val status: SessionStatus,
    val errorMessage: String? = null,
    val snapshot: TerminalSnapshot,
    val themeIdOverride: String = "",
    val accentColor: Long = 0xFF10B981L
)

data class SftpFileItem(
    val name: String,
    val fullPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val permissions: String,
    val modifiedEpochSec: Long
)

data class SftpBrowserState(
    val hostLabel: String = "",
    val hostId: Long? = null,
    val currentPath: String = "/",
    val entries: List<SftpFileItem> = emptyList(),
    val isLoading: Boolean = false,
    val isConnected: Boolean = false,
    val errorMessage: String? = null
)

class SshSessionManager(
    private val repository: VaultRepository,
    private val settingsStore: SettingsStore,
    private val onBellFeedback: () -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private class ManagedTerminalSession(
        val sessionId: String,
        val host: HostEntity,
        val buffer: AnsiTerminalBuffer,
        var jschSession: Session? = null,
        var shellChannel: ChannelShell? = null,
        var shellOutput: OutputStream? = null,
        var readerJob: Job? = null,
        var status: SessionStatus = SessionStatus.CONNECTING,
        var errorMessage: String? = null
    )

    private val sessionsMap = linkedMapOf<String, ManagedTerminalSession>()
    private val sessionsLock = Any()

    private val _sessions = MutableStateFlow<List<TerminalSessionUiState>>(emptyList())
    val sessions: StateFlow<List<TerminalSessionUiState>> = _sessions.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val hostKeyPromptQueue = ArrayDeque<PendingHostKeyPrompt>()
    private val passwordPromptQueue = ArrayDeque<PendingPasswordPrompt>()
    private val promptsLock = Any()

    private val _pendingHostKeyPrompt = MutableStateFlow<PendingHostKeyPrompt?>(null)
    val pendingHostKeyPrompt: StateFlow<PendingHostKeyPrompt?> = _pendingHostKeyPrompt.asStateFlow()

    private val _pendingPasswordPrompt = MutableStateFlow<PendingPasswordPrompt?>(null)
    val pendingPasswordPrompt: StateFlow<PendingPasswordPrompt?> = _pendingPasswordPrompt.asStateFlow()

    // SFTP state
    private var sftpSession: Session? = null
    private var sftpChannel: ChannelSftp? = null
    private val _sftpState = MutableStateFlow(SftpBrowserState())
    val sftpState: StateFlow<SftpBrowserState> = _sftpState.asStateFlow()

    // Active Port Forwarding tunnels
    private val tunnelSessions = ConcurrentHashMap<Long, Pair<Session, PortForwardEntity>>()
    private val _activeTunnelIds = MutableStateFlow<Set<Long>>(emptySet())
    val activeTunnelIds: StateFlow<Set<Long>> = _activeTunnelIds.asStateFlow()

    private val _tunnelError = MutableStateFlow<String?>(null)
    val tunnelError: StateFlow<String?> = _tunnelError.asStateFlow()

    private var lastCols = 72
    private var lastRows = 28

    fun selectSession(sessionId: String) {
        _activeSessionId.value = sessionId
    }

    private fun enqueueHostKeyPrompt(prompt: PendingHostKeyPrompt) {
        synchronized(promptsLock) {
            hostKeyPromptQueue.addLast(prompt)
            if (_pendingHostKeyPrompt.value == null) {
                _pendingHostKeyPrompt.value = hostKeyPromptQueue.firstOrNull()
            }
        }
    }

    private fun enqueuePasswordPrompt(prompt: PendingPasswordPrompt) {
        synchronized(promptsLock) {
            passwordPromptQueue.addLast(prompt)
            if (_pendingPasswordPrompt.value == null) {
                _pendingPasswordPrompt.value = passwordPromptQueue.firstOrNull()
            }
        }
    }

    fun resolveHostKeyPrompt(trusted: Boolean) {
        val current = synchronized(promptsLock) {
            val head = hostKeyPromptQueue.removeFirstOrNull()
            _pendingHostKeyPrompt.value = hostKeyPromptQueue.firstOrNull()
            head
        } ?: return
        current.decision.complete(trusted)
    }

    fun resolvePasswordPrompt(password: String?) {
        val current = synchronized(promptsLock) {
            val head = passwordPromptQueue.removeFirstOrNull()
            _pendingPasswordPrompt.value = passwordPromptQueue.firstOrNull()
            head
        } ?: return
        current.response.complete(password)
    }

    fun clearTunnelError() {
        _tunnelError.value = null
    }

    fun connectHost(host: HostEntity): String {
        val sessionId = UUID.randomUUID().toString()
        val buffer = AnsiTerminalBuffer(
            initialCols = lastCols,
            initialRows = lastRows,
            onBell = onBellFeedback
        )
        val managed = ManagedTerminalSession(
            sessionId = sessionId,
            host = host,
            buffer = buffer
        )
        synchronized(sessionsLock) {
            sessionsMap[sessionId] = managed
        }
        _activeSessionId.value = sessionId
        scope.launch {
            val palette = resolvePalette(host.terminalThemeId)
            managed.buffer.feed(
                "\u001B[36mTERADAM\u001B[0m • Menghubungkan ke \u001B[1m${host.username}@${host.hostname}:${host.port}\u001B[0m...\r\n",
                palette
            )
            publishSessions()
            startShellConnection(managed)
        }
        return sessionId
    }

    fun reconnectSession(sessionId: String) {
        val existing = synchronized(sessionsLock) { sessionsMap[sessionId] } ?: return
        scope.launch {
            closeSessionResources(existing)
            existing.status = SessionStatus.CONNECTING
            existing.errorMessage = null
            val palette = resolvePalette(existing.host.terminalThemeId)
            existing.buffer.feed("\r\n\u001B[33mMenyambungkan ulang ke ${existing.host.hostname}...\u001B[0m\r\n", palette)
            publishSessions()
            startShellConnection(existing)
        }
    }

    fun closeSession(sessionId: String) {
        val removed = synchronized(sessionsLock) { sessionsMap.remove(sessionId) }
        if (removed != null) {
            scope.launch {
                closeSessionResources(removed)
                if (_activeSessionId.value == sessionId) {
                    val nextId = synchronized(sessionsLock) { sessionsMap.keys.lastOrNull() }
                    _activeSessionId.value = nextId
                }
                publishSessions()
            }
        }
    }

    fun clearTerminalOutput(sessionId: String) {
        val managed = synchronized(sessionsLock) { sessionsMap[sessionId] } ?: return
        scope.launch {
            managed.buffer.clearAll()
            publishSessions()
        }
    }

    fun sendText(sessionId: String, text: String) {
        val managed = synchronized(sessionsLock) { sessionsMap[sessionId] } ?: return
        val out = managed.shellOutput ?: return
        scope.launch {
            try {
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
            } catch (_: Exception) {
            }
        }
    }

    fun sendBytes(sessionId: String, bytes: ByteArray) {
        val managed = synchronized(sessionsLock) { sessionsMap[sessionId] } ?: return
        val out = managed.shellOutput ?: return
        scope.launch {
            try {
                out.write(bytes)
                out.flush()
            } catch (_: Exception) {
            }
        }
    }

    fun resizeActivePty(cols: Int, rows: Int) {
        val safeCols = cols.coerceIn(24, 200)
        val safeRows = rows.coerceIn(10, 100)
        if (safeCols == lastCols && safeRows == lastRows) return
        lastCols = safeCols
        lastRows = safeRows

        val activeId = _activeSessionId.value ?: return
        val managed = synchronized(sessionsLock) { sessionsMap[activeId] } ?: return
        scope.launch {
            managed.buffer.resize(safeCols, safeRows)
            try {
                val channel = managed.shellChannel
                if (channel != null && channel.isConnected) {
                    channel.setPtySize(safeCols, safeRows, safeCols * 8, safeRows * 16)
                }
            } catch (_: Exception) {
            }
            publishSessions()
        }
    }

    private suspend fun startShellConnection(managed: ManagedTerminalSession) {
        val palette = resolvePalette(managed.host.terminalThemeId)
        try {
            val session = createConfiguredJschSession(managed.host)
            session.connect(15_000)

            val channel = session.openChannel("shell") as ChannelShell
            channel.setPtyType("xterm-256color")
            channel.setPtySize(lastCols, lastRows, lastCols * 8, lastRows * 16)

            val inputStream = channel.inputStream
            val outputStream = channel.outputStream
            channel.connect(10_000)

            managed.jschSession = session
            managed.shellChannel = channel
            managed.shellOutput = outputStream
            managed.status = SessionStatus.CONNECTED
            managed.errorMessage = null

            if (managed.host.id > 0) {
                repository.markHostConnected(managed.host.id)
            }
            publishSessions()

            if (managed.host.startupCommand.isNotBlank()) {
                val cmd = managed.host.startupCommand.trim() + "\n"
                outputStream.write(cmd.toByteArray(Charsets.UTF_8))
                outputStream.flush()
            }

            managed.readerJob = scope.launch {
                readStreamLoop(managed, inputStream)
            }
        } catch (e: Throwable) {
            val msg = e.localizedMessage ?: e.javaClass.simpleName
            managed.status = SessionStatus.ERROR
            managed.errorMessage = msg
            managed.buffer.feed("\r\n\u001B[31mKoneksi gagal: $msg\u001B[0m\r\n", palette)
            publishSessions()
        }
    }

    private suspend fun readStreamLoop(managed: ManagedTerminalSession, inputStream: InputStream) {
        val reader = InputStreamReader(inputStream, Charsets.UTF_8)
        val charBuffer = CharArray(4096)
        try {
            while (true) {
                val read = reader.read(charBuffer)
                if (read < 0) break
                if (read > 0) {
                    val chunk = String(charBuffer, 0, read)
                    val palette = resolvePalette(managed.host.terminalThemeId)
                    managed.buffer.feed(chunk, palette)
                    publishSessions()
                }
            }
            if (managed.status == SessionStatus.CONNECTED) {
                managed.status = SessionStatus.DISCONNECTED
                val palette = resolvePalette(managed.host.terminalThemeId)
                managed.buffer.feed("\r\n\u001B[33mSesi SSH berakhir.\u001B[0m\r\n", palette)
                publishSessions()
            }
        } catch (e: Throwable) {
            if (managed.status == SessionStatus.CONNECTED) {
                managed.status = SessionStatus.DISCONNECTED
                val palette = resolvePalette(managed.host.terminalThemeId)
                managed.buffer.feed("\r\n\u001B[31mTerputus: ${e.localizedMessage ?: "Koneksi ditutup"}\u001B[0m\r\n", palette)
                publishSessions()
            }
        }
    }

    private suspend fun closeSessionResources(managed: ManagedTerminalSession) {
        managed.readerJob?.cancel()
        managed.readerJob = null
        try { managed.shellOutput?.close() } catch (_: Exception) {}
        try { managed.shellChannel?.disconnect() } catch (_: Exception) {}
        try { managed.jschSession?.disconnect() } catch (_: Exception) {}
        managed.shellOutput = null
        managed.shellChannel = null
        managed.jschSession = null
    }

    private suspend fun createConfiguredJschSession(host: HostEntity): Session {
        val jsch = JSch()

        // Configure SSH Key if authType == KEY
        if (host.authType == AuthType.KEY.name && host.keyId != null) {
            val keyEntity = repository.getKeyById(host.keyId)
                ?: throw IllegalStateException("Kunci SSH tidak ditemukan di Keychain.")
            val privKey = repository.decryptPrivateKey(keyEntity)
            val passphrase = repository.decryptKeyPassphrase(keyEntity)
            if (privKey.isBlank()) {
                throw IllegalStateException("Isi private key kosong atau gagal didekripsi.")
            }
            jsch.addIdentity(
                keyEntity.name,
                privKey.toByteArray(Charsets.UTF_8),
                keyEntity.publicKey.toByteArray(Charsets.UTF_8),
                if (passphrase.isNotEmpty()) passphrase.toByteArray(Charsets.UTF_8) else null
            )
        }

        // Custom TOFU HostKeyRepository backed by Room KnownHostDao
        jsch.hostKeyRepository = object : HostKeyRepository {
            override fun check(hostName: String?, key: ByteArray?): Int {
                val h = hostName ?: host.hostname
                val k = key ?: return HostKeyRepository.NOT_INCLUDED
                val base64 = Base64.encodeToString(k, Base64.NO_WRAP)
                val existing = runBlocking { repository.getKnownHost(h, host.port) }
                return when {
                    existing == null -> HostKeyRepository.NOT_INCLUDED
                    existing.hostKeyBase64 == base64 -> HostKeyRepository.OK
                    else -> HostKeyRepository.CHANGED
                }
            }

            override fun add(hostkey: HostKey?, ui: UserInfo?) {
                if (hostkey == null) return
                val base64 = hostkey.key
                val rawBytes = try { Base64.decode(base64, Base64.NO_WRAP) } catch (_: Exception) { null }
                val fp = SshKeyGenerator.computeSha256Fingerprint(rawBytes) ?: hostkey.getFingerPrint(jsch)
                runBlocking {
                    repository.trustKnownHost(
                        hostname = host.hostname,
                        port = host.port,
                        algorithm = hostkey.type,
                        fingerprint = fp,
                        hostKeyBase64 = base64
                    )
                }
            }

            override fun remove(host: String?, type: String?) {}
            override fun remove(host: String?, type: String?, key: ByteArray?) {}
            override fun getKnownHostsRepositoryID(): String = "ShellVaultRoomKnownHosts"
            override fun getHostKey(): Array<HostKey> = emptyArray()
            override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
        }

        val session = jsch.getSession(host.username, host.hostname, host.port)
        if (host.authType == AuthType.PASSWORD.name) {
            val decrypted = repository.decryptHostPassword(host)
            if (decrypted.isNotEmpty()) {
                session.setPassword(decrypted)
            }
        }
        if (host.keepAliveSeconds > 0) {
            session.serverAliveInterval = host.keepAliveSeconds * 1000
            session.serverAliveCountMax = 3
        }

        val config = Properties().apply {
            put("StrictHostKeyChecking", "ask")
            put("PreferredAuthentications", "publickey,keyboard-interactive,password")
        }
        session.setConfig(config)

        session.userInfo = object : UserInfo {
            private var promptResultPassword: String? = null
            override fun getPassphrase(): String? = null
            override fun getPassword(): String? = promptResultPassword

            override fun promptPassword(message: String?): Boolean {
                val deferred = CompletableDeferred<String?>()
                enqueuePasswordPrompt(
                    PendingPasswordPrompt(
                        promptText = message ?: "Masukkan password untuk ${host.username}@${host.hostname}",
                        response = deferred
                    )
                )
                val pwd = runBlocking { deferred.await() }
                promptResultPassword = pwd
                return pwd != null
            }

            override fun promptPassphrase(message: String?): Boolean = false

            override fun promptYesNo(message: String?): Boolean {
                val msg = message.orEmpty()
                val isChanged = msg.contains("CHANGED", ignoreCase = true) ||
                    msg.contains("WARNING", ignoreCase = true)
                val hk = session.hostKey
                val base64 = hk?.key.orEmpty()
                val rawBytes = try {
                    if (base64.isNotEmpty()) Base64.decode(base64, Base64.NO_WRAP) else null
                } catch (_: Exception) {
                    null
                }
                val fp = SshKeyGenerator.computeSha256Fingerprint(rawBytes)
                    ?: hk?.getFingerPrint(jsch)
                    ?: msg
                val algo = hk?.type ?: "SSH"

                val deferred = CompletableDeferred<Boolean>()
                enqueueHostKeyPrompt(
                    PendingHostKeyPrompt(
                        hostname = host.hostname,
                        port = host.port,
                        algorithm = algo,
                        fingerprint = fp,
                        hostKeyBase64 = base64,
                        isKeyChanged = isChanged,
                        decision = deferred
                    )
                )
                val trusted = runBlocking { deferred.await() }
                if (trusted && hk != null) {
                    runBlocking {
                        repository.trustKnownHost(
                            hostname = host.hostname,
                            port = host.port,
                            algorithm = algo,
                            fingerprint = fp,
                            hostKeyBase64 = base64
                        )
                    }
                }
                return trusted
            }

            override fun showMessage(message: String?) {}
        }

        return session
    }

    private suspend fun resolvePalette(themeIdOverride: String) =
        TerminalPalettes.byId(
            themeIdOverride.ifBlank { settingsStore.settings.first().terminalThemeId }
        )

    private suspend fun publishSessions() {
        val defaultThemeId = settingsStore.settings.first().terminalThemeId
        val list = synchronized(sessionsLock) { sessionsMap.values.toList() }.map { s ->
            val palette = TerminalPalettes.byId(s.host.terminalThemeId.ifBlank { defaultThemeId })
            val snap = s.buffer.snapshot(palette)
            TerminalSessionUiState(
                sessionId = s.sessionId,
                hostId = s.host.id.takeIf { it > 0 },
                title = snap.title.ifBlank { s.host.label.ifBlank { s.host.hostname } },
                subtitle = "${s.host.username}@${s.host.hostname}:${s.host.port}",
                status = s.status,
                errorMessage = s.errorMessage,
                snapshot = snap,
                themeIdOverride = s.host.terminalThemeId,
                accentColor = s.host.accentColor
            )
        }
        _sessions.value = list
    }

    // ==================== SFTP FILE BROWSER ====================

    fun openSftpForHost(host: HostEntity) {
        scope.launch {
            _sftpState.update {
                it.copy(
                    hostLabel = host.label.ifBlank { host.hostname },
                    hostId = host.id.takeIf { id -> id > 0 },
                    isLoading = true,
                    errorMessage = null
                )
            }
            try {
                disconnectSftpInternal()
                val session = createConfiguredJschSession(host)
                session.connect(15_000)
                val channel = session.openChannel("sftp") as ChannelSftp
                channel.connect(10_000)
                sftpSession = session
                sftpChannel = channel
                val home = channel.pwd() ?: "/"
                if (host.id > 0) repository.markHostConnected(host.id)
                listSftpPathInternal(home)
            } catch (e: Throwable) {
                _sftpState.update {
                    it.copy(
                        isLoading = false,
                        isConnected = false,
                        errorMessage = e.localizedMessage ?: "Gagal membuka koneksi SFTP"
                    )
                }
            }
        }
    }

    fun refreshSftp() {
        val path = _sftpState.value.currentPath
        scope.launch { listSftpPathInternal(path) }
    }

    fun navigateSftp(path: String) {
        scope.launch { listSftpPathInternal(path) }
    }

    fun navigateSftpUp() {
        val current = _sftpState.value.currentPath
        if (current == "/" || current.isBlank()) return
        val parent = current.trimEnd('/').substringBeforeLast('/', "").ifBlank { "/" }
        navigateSftp(parent)
    }

    private suspend fun listSftpPathInternal(path: String) {
        val ch = sftpChannel
        if (ch == null || !ch.isConnected) {
            _sftpState.update { it.copy(isLoading = false, isConnected = false, errorMessage = "Koneksi SFTP tidak aktif") }
            return
        }
        _sftpState.update { it.copy(isLoading = true, errorMessage = null) }
        try {
            val showHidden = settingsStore.settings.first().showHiddenSftpFiles
            ch.cd(path)
            val resolved = ch.pwd() ?: path
            @Suppress("UNCHECKED_CAST")
            val vector = ch.ls(resolved) as Vector<ChannelSftp.LsEntry>
            val items = vector.mapNotNull { entry ->
                val name = entry.filename
                if (name == "." || name == "..") return@mapNotNull null
                if (!showHidden && name.startsWith(".")) return@mapNotNull null
                val full = if (resolved == "/") "/$name" else "${resolved.trimEnd('/')}/$name"
                SftpFileItem(
                    name = name,
                    fullPath = full,
                    isDirectory = entry.attrs.isDir,
                    sizeBytes = entry.attrs.size,
                    permissions = entry.attrs.permissionsString ?: "",
                    modifiedEpochSec = entry.attrs.mTime.toLong()
                )
            }.sortedWith(compareByDescending<SftpFileItem> { it.isDirectory }.thenBy { it.name.lowercase() })

            _sftpState.update {
                it.copy(
                    currentPath = resolved,
                    entries = items,
                    isLoading = false,
                    isConnected = true,
                    errorMessage = null
                )
            }
        } catch (e: Throwable) {
            _sftpState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = e.localizedMessage ?: "Gagal membaca direktori"
                )
            }
        }
    }

    suspend fun createSftpFolder(folderName: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanName = validateRemoteEntryName(folderName)
            val ch = sftpChannel ?: return@withContext Result.failure(IllegalStateException("SFTP belum terhubung"))
            val base = _sftpState.value.currentPath.trimEnd('/')
            val target = if (base.isEmpty()) "/$cleanName" else "$base/$cleanName"
            ch.mkdir(target)
            listSftpPathInternal(_sftpState.value.currentPath)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun createSftpEmptyFile(fileName: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanName = validateRemoteEntryName(fileName)
            val ch = sftpChannel ?: return@withContext Result.failure(IllegalStateException("SFTP belum terhubung"))
            val base = _sftpState.value.currentPath.trimEnd('/')
            val target = if (base.isEmpty()) "/$cleanName" else "$base/$cleanName"
            ch.put(ByteArray(0).inputStream(), target)
            listSftpPathInternal(_sftpState.value.currentPath)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun renameSftpItem(item: SftpFileItem, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanName = validateRemoteEntryName(newName)
            val ch = sftpChannel ?: return@withContext Result.failure(IllegalStateException("SFTP belum terhubung"))
            val parent = item.fullPath.substringBeforeLast('/', "")
            val newPath = if (parent.isEmpty()) "/$cleanName" else "$parent/$cleanName"
            ch.rename(item.fullPath, newPath)
            listSftpPathInternal(_sftpState.value.currentPath)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun deleteSftpItem(item: SftpFileItem): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ch = sftpChannel ?: return@withContext Result.failure(IllegalStateException("SFTP belum terhubung"))
            if (item.isDirectory) {
                ch.rmdir(item.fullPath)
            } else {
                ch.rm(item.fullPath)
            }
            listSftpPathInternal(_sftpState.value.currentPath)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun readSftpTextFile(item: SftpFileItem): Result<String> = withContext(Dispatchers.IO) {
        try {
            val ch = sftpChannel ?: return@withContext Result.failure(IllegalStateException("SFTP belum terhubung"))
            if (item.sizeBytes > 512 * 1024) {
                return@withContext Result.failure(IllegalArgumentException("File terlalu besar untuk editor teks (> 512 KB). Gunakan Unduh."))
            }
            val out = ByteArrayOutputStream()
            ch.get(item.fullPath, out)
            Result.success(out.toString(Charsets.UTF_8.name()))
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun writeSftpTextFile(fullPath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ch = sftpChannel ?: return@withContext Result.failure(IllegalStateException("SFTP belum terhubung"))
            ch.put(content.toByteArray(Charsets.UTF_8).inputStream(), fullPath, ChannelSftp.OVERWRITE)
            listSftpPathInternal(_sftpState.value.currentPath)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun downloadSftpFile(item: SftpFileItem, outputStream: OutputStream): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ch = sftpChannel ?: return@withContext Result.failure(IllegalStateException("SFTP belum terhubung"))
            outputStream.use { out ->
                ch.get(item.fullPath, out)
            }
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun uploadSftpFile(fileName: String, inputStream: InputStream): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val ch = sftpChannel ?: return@withContext Result.failure(IllegalStateException("SFTP belum terhubung"))
            val base = _sftpState.value.currentPath.trimEnd('/')
            val target = if (base.isEmpty()) "/$fileName" else "$base/$fileName"
            inputStream.use { ins ->
                ch.put(ins, target, ChannelSftp.OVERWRITE)
            }
            listSftpPathInternal(_sftpState.value.currentPath)
            Result.success(Unit)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun disconnectSftp() {
        scope.launch {
            disconnectSftpInternal()
            _sftpState.value = SftpBrowserState()
        }
    }

    private fun disconnectSftpInternal() {
        try { sftpChannel?.disconnect() } catch (_: Exception) {}
        try { sftpSession?.disconnect() } catch (_: Exception) {}
        sftpChannel = null
        sftpSession = null
    }

    // ==================== PORT FORWARDING ====================

    fun togglePortForward(rule: PortForwardEntity, host: HostEntity) {
        scope.launch {
            val removed = tunnelSessions.remove(rule.id)
            if (removed != null) {
                val (sess, existingRule) = removed
                try {
                    if (existingRule.forwardType == PortForwardType.LOCAL.name) {
                        sess.delPortForwardingL(existingRule.bindAddress, existingRule.localPort)
                    } else {
                        sess.delPortForwardingR(existingRule.bindAddress, existingRule.localPort)
                    }
                    sess.disconnect()
                } catch (_: Exception) {
                }
                _activeTunnelIds.value = tunnelSessions.keys.toSet()
            } else {
                try {
                    val sess = createConfiguredJschSession(host)
                    sess.connect(15_000)
                    if (rule.forwardType == PortForwardType.LOCAL.name) {
                        sess.setPortForwardingL(
                            rule.bindAddress,
                            rule.localPort,
                            rule.targetHost,
                            rule.targetPort
                        )
                    } else {
                        sess.setPortForwardingR(
                            rule.bindAddress,
                            rule.localPort,
                            rule.targetHost,
                            rule.targetPort
                        )
                    }
                    tunnelSessions[rule.id] = sess to rule
                    _activeTunnelIds.value = tunnelSessions.keys.toSet()
                } catch (e: Throwable) {
                    _tunnelError.value = e.localizedMessage ?: "Gagal mengaktifkan tunnel ${rule.label}"
                }
            }
        }
    }

    companion object {
        internal fun validateRemoteEntryName(rawName: String): String {
            val clean = rawName.trim()
            require(clean.isNotEmpty()) { "Nama file/folder tidak boleh kosong." }
            require(clean != "." && clean != "..") { "Nama file/folder tidak valid." }
            require('/' !in clean && '\\' !in clean && '\u0000' !in clean) {
                "Nama file/folder tidak boleh mengandung karakter path ('/' atau '\\')."
            }
            return clean
        }
    }
}

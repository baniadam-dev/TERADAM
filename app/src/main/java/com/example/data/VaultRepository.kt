package com.example.data

import com.example.data.local.AppDatabase
import com.example.data.local.AuthType
import com.example.data.local.HostEntity
import com.example.data.local.KnownHostEntity
import com.example.data.local.PortForwardEntity
import com.example.data.local.SnippetEntity
import com.example.data.local.SshKeyEntity
import com.example.security.CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class VaultBackupHost(
    val label: String,
    val hostname: String,
    val port: Int = 22,
    val username: String,
    val groupName: String = "Umum",
    val authType: String = AuthType.PASSWORD.name,
    val startupCommand: String = "",
    val jumpHostNote: String = "",
    val accentColor: Long = 0xFF10B981L,
    val keepAliveSeconds: Int = 30
)

@Serializable
data class VaultBackupSnippet(
    val title: String,
    val command: String,
    val category: String = "System",
    val autoExecute: Boolean = true
)

@Serializable
data class VaultBackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val hosts: List<VaultBackupHost> = emptyList(),
    val snippets: List<VaultBackupSnippet> = emptyList()
)

class VaultRepository(
    private val db: AppDatabase,
    private val crypto: CryptoManager,
    private val settingsStore: SettingsStore
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    val hosts: Flow<List<HostEntity>> = db.hostDao().observeAllHosts()
    val keys: Flow<List<SshKeyEntity>> = db.sshKeyDao().observeAllKeys()
    val snippets: Flow<List<SnippetEntity>> = db.snippetDao().observeAllSnippets()
    val portForwards: Flow<List<PortForwardEntity>> = db.portForwardDao().observeAllPortForwards()
    val knownHosts: Flow<List<KnownHostEntity>> = db.knownHostDao().observeAllKnownHosts()

    suspend fun ensureStarterSnippets() {
        if (settingsStore.isSnippetsSeeded.first()) return
        if (db.snippetDao().countSnippets() == 0) {
            val starters = listOf(
                SnippetEntity(
                    title = "Cek Penggunaan Disk",
                    command = "df -h",
                    category = "System",
                    autoExecute = true
                ),
                SnippetEntity(
                    title = "Monitor Proses & RAM",
                    command = "free -h && uptime",
                    category = "System",
                    autoExecute = true
                ),
                SnippetEntity(
                    title = "Docker Container Aktif",
                    command = "docker ps --format 'table {{.Names}}\\t{{.Status}}\\t{{.Ports}}'",
                    category = "Docker",
                    autoExecute = true
                ),
                SnippetEntity(
                    title = "Cek Port Terbuka",
                    command = "ss -tulnp",
                    category = "Network",
                    autoExecute = true
                ),
                SnippetEntity(
                    title = "Service Systemd Gagal",
                    command = "systemctl --failed",
                    category = "System",
                    autoExecute = true
                ),
                SnippetEntity(
                    title = "Tail Log System",
                    command = "journalctl -n 50 --no-pager",
                    category = "Logs",
                    autoExecute = true
                )
            )
            starters.forEach { db.snippetDao().insertSnippet(it) }
        }
        settingsStore.markSnippetsSeeded()
    }

    suspend fun getHostById(id: Long): HostEntity? = db.hostDao().getHostById(id)

    suspend fun saveHost(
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
    ): Long {
        val existing = if (id > 0) db.hostDao().getHostById(id) else null
        val encryptedPass = when {
            plainPassword == null -> existing?.encryptedPassword ?: ""
            plainPassword.isBlank() -> ""
            else -> crypto.encrypt(plainPassword)
        }
        val entity = HostEntity(
            id = id,
            label = label.trim(),
            hostname = hostname.trim(),
            port = port.coerceIn(1, 65535),
            username = username.trim(),
            groupName = groupName.trim().ifBlank { "Umum" },
            authType = authType.name,
            encryptedPassword = encryptedPass,
            keyId = if (authType == AuthType.KEY) keyId else null,
            startupCommand = startupCommand.trim(),
            jumpHostNote = jumpHostNote.trim(),
            accentColor = accentColor,
            keepAliveSeconds = keepAliveSeconds.coerceIn(0, 300),
            terminalThemeId = terminalThemeId,
            lastConnectedAt = existing?.lastConnectedAt,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        return if (id > 0) {
            db.hostDao().updateHost(entity)
            id
        } else {
            db.hostDao().insertHost(entity)
        }
    }

    suspend fun cloneHost(host: HostEntity): Long {
        val clone = host.copy(
            id = 0,
            label = "${host.label} (Copy)",
            lastConnectedAt = null,
            createdAt = System.currentTimeMillis()
        )
        return db.hostDao().insertHost(clone)
    }

    suspend fun markHostConnected(hostId: Long) {
        if (hostId > 0) {
            db.hostDao().updateLastConnected(hostId, System.currentTimeMillis())
        }
    }

    suspend fun deleteHost(hostId: Long) = db.hostDao().deleteHostById(hostId)

    fun decryptHostPassword(host: HostEntity): String {
        return crypto.decrypt(host.encryptedPassword)
    }

    suspend fun saveSshKey(
        name: String,
        algorithm: String,
        publicKey: String,
        plainPrivateKey: String,
        plainPassphrase: String,
        fingerprint: String
    ): Long {
        val entity = SshKeyEntity(
            name = name.trim(),
            algorithm = algorithm,
            publicKey = publicKey.trim(),
            encryptedPrivateKey = crypto.encrypt(plainPrivateKey.trim()),
            encryptedPassphrase = if (plainPassphrase.isNotEmpty()) crypto.encrypt(plainPassphrase) else "",
            fingerprint = fingerprint
        )
        return db.sshKeyDao().insertKey(entity)
    }

    suspend fun getKeyById(id: Long): SshKeyEntity? = db.sshKeyDao().getKeyById(id)

    fun decryptPrivateKey(key: SshKeyEntity): String = crypto.decrypt(key.encryptedPrivateKey)

    fun decryptKeyPassphrase(key: SshKeyEntity): String = crypto.decrypt(key.encryptedPassphrase)

    suspend fun deleteKey(keyId: Long) = db.sshKeyDao().deleteKeyById(keyId)

    suspend fun saveSnippet(
        id: Long = 0,
        title: String,
        command: String,
        category: String,
        autoExecute: Boolean
    ): Long {
        val entity = SnippetEntity(
            id = id,
            title = title.trim(),
            command = command.trim(),
            category = category.trim().ifBlank { "System" },
            autoExecute = autoExecute
        )
        return if (id > 0) {
            db.snippetDao().updateSnippet(entity)
            id
        } else {
            db.snippetDao().insertSnippet(entity)
        }
    }

    suspend fun deleteSnippet(id: Long) = db.snippetDao().deleteSnippetById(id)

    suspend fun savePortForward(
        id: Long = 0,
        label: String,
        hostId: Long,
        forwardType: String,
        bindAddress: String,
        localPort: Int,
        targetHost: String,
        targetPort: Int
    ): Long {
        val entity = PortForwardEntity(
            id = id,
            label = label.trim(),
            hostId = hostId,
            forwardType = forwardType,
            bindAddress = bindAddress.trim().ifBlank { "127.0.0.1" },
            localPort = localPort.coerceIn(1, 65535),
            targetHost = targetHost.trim().ifBlank { "127.0.0.1" },
            targetPort = targetPort.coerceIn(1, 65535)
        )
        return if (id > 0) {
            db.portForwardDao().updatePortForward(entity)
            id
        } else {
            db.portForwardDao().insertPortForward(entity)
        }
    }

    suspend fun deletePortForward(id: Long) = db.portForwardDao().deletePortForwardById(id)

    suspend fun getKnownHost(hostname: String, port: Int): KnownHostEntity? {
        return db.knownHostDao().getByHostPortKey("$hostname:$port")
    }

    suspend fun trustKnownHost(
        hostname: String,
        port: Int,
        algorithm: String,
        fingerprint: String,
        hostKeyBase64: String
    ) {
        val key = "$hostname:$port"
        val existing = db.knownHostDao().getByHostPortKey(key)
        db.knownHostDao().upsertKnownHost(
            KnownHostEntity(
                id = existing?.id ?: 0,
                hostPortKey = key,
                hostname = hostname,
                port = port,
                algorithm = algorithm,
                fingerprint = fingerprint,
                hostKeyBase64 = hostKeyBase64,
                trustedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteKnownHost(id: Long) = db.knownHostDao().deleteKnownHostById(id)

    suspend fun clearKnownHosts() = db.knownHostDao().clearAllKnownHosts()

    suspend fun exportVaultJson(): String {
        val hosts = db.hostDao().getAllHostsOnce().map {
            VaultBackupHost(
                label = it.label,
                hostname = it.hostname,
                port = it.port,
                username = it.username,
                groupName = it.groupName,
                authType = it.authType,
                startupCommand = it.startupCommand,
                jumpHostNote = it.jumpHostNote,
                accentColor = it.accentColor,
                keepAliveSeconds = it.keepAliveSeconds
            )
        }
        val snippets = db.snippetDao().getAllSnippetsOnce().map {
            VaultBackupSnippet(
                title = it.title,
                command = it.command,
                category = it.category,
                autoExecute = it.autoExecute
            )
        }
        return json.encodeToString(VaultBackupPayload(hosts = hosts, snippets = snippets))
    }

    suspend fun importVaultJson(rawJson: String): Result<Pair<Int, Int>> {
        return try {
            val payload = json.decodeFromString<VaultBackupPayload>(rawJson)
            var importedHosts = 0
            var importedSnippets = 0
            payload.hosts.forEach { h ->
                if (h.hostname.isNotBlank() && h.username.isNotBlank()) {
                    db.hostDao().insertHost(
                        HostEntity(
                            label = h.label.ifBlank { h.hostname },
                            hostname = h.hostname,
                            port = h.port.coerceIn(1, 65535),
                            username = h.username,
                            groupName = h.groupName.ifBlank { "Umum" },
                            authType = h.authType,
                            startupCommand = h.startupCommand,
                            jumpHostNote = h.jumpHostNote,
                            accentColor = h.accentColor,
                            keepAliveSeconds = h.keepAliveSeconds
                        )
                    )
                    importedHosts++
                }
            }
            payload.snippets.forEach { s ->
                if (s.title.isNotBlank() && s.command.isNotBlank()) {
                    db.snippetDao().insertSnippet(
                        SnippetEntity(
                            title = s.title,
                            command = s.command,
                            category = s.category.ifBlank { "System" },
                            autoExecute = s.autoExecute
                        )
                    )
                    importedSnippets++
                }
            }
            Result.success(importedHosts to importedSnippets)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

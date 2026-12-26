package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AuthType {
    PASSWORD,
    KEY,
    INTERACTIVE
}

enum class PortForwardType {
    LOCAL,
    REMOTE
}

@Entity(tableName = "hosts")
data class HostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val hostname: String,
    val port: Int = 22,
    val username: String,
    val groupName: String = "Umum",
    val authType: String = AuthType.PASSWORD.name,
    val encryptedPassword: String = "",
    val keyId: Long? = null,
    val startupCommand: String = "",
    val jumpHostNote: String = "",
    val accentColor: Long = 0xFF10B981L,
    val keepAliveSeconds: Int = 30,
    val terminalThemeId: String = "",
    val lastConnectedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ssh_keys")
data class SshKeyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val algorithm: String,
    val publicKey: String,
    val encryptedPrivateKey: String,
    val encryptedPassphrase: String = "",
    val fingerprint: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "snippets")
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val command: String,
    val category: String = "System",
    val autoExecute: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "port_forwards")
data class PortForwardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val hostId: Long,
    val forwardType: String = PortForwardType.LOCAL.name,
    val bindAddress: String = "127.0.0.1",
    val localPort: Int,
    val targetHost: String = "127.0.0.1",
    val targetPort: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "known_hosts")
data class KnownHostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hostPortKey: String,
    val hostname: String,
    val port: Int,
    val algorithm: String,
    val fingerprint: String,
    val hostKeyBase64: String,
    val trustedAt: Long = System.currentTimeMillis()
)

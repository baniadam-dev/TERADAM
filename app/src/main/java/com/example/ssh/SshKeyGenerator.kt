package com.example.ssh

import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import org.bouncycastle.util.encoders.Base64

enum class KeyAlgorithm(val label: String, val jschType: Int, val keySize: Int) {
    ED25519("Ed25519", KeyPair.ED25519, 256),
    RSA_4096("RSA-4096", KeyPair.RSA, 4096),
    RSA_2048("RSA-2048", KeyPair.RSA, 2048),
    ECDSA_256("ECDSA-256", KeyPair.ECDSA, 256)
}

data class GeneratedKeyMaterial(
    val algorithm: String,
    val publicKey: String,
    val privateKey: String,
    val fingerprint: String
)

object SshKeyGenerator {
    fun generate(
        comment: String,
        algorithm: KeyAlgorithm,
        passphrase: String = ""
    ): Result<GeneratedKeyMaterial> {
        return try {
            val cleanComment = comment.ifBlank { "teradam@android" }
            if (algorithm == KeyAlgorithm.ED25519) {
                if (passphrase.isNotEmpty()) {
                    return Result.failure(
                        IllegalArgumentException(
                            "Passphrase file belum didukung untuk generator Ed25519. Kosongkan passphrase (kunci tetap terenkripsi Android Keystore di perangkat) atau gunakan RSA/ECDSA."
                        )
                    )
                }
                return Result.success(generateEd25519OpenSsh(cleanComment))
            }

            val jsch = JSch()
            val keyPair = KeyPair.genKeyPair(jsch, algorithm.jschType, algorithm.keySize)
            val privOut = ByteArrayOutputStream()
            val pubOut = ByteArrayOutputStream()

            if (passphrase.isNotEmpty()) {
                keyPair.writePrivateKey(privOut, passphrase.toByteArray(Charsets.UTF_8))
            } else {
                keyPair.writePrivateKey(privOut)
            }
            keyPair.writePublicKey(pubOut, cleanComment)

            val publicKeyStr = pubOut.toString(Charsets.UTF_8.name()).trim()
            val privateKeyStr = privOut.toString(Charsets.UTF_8.name()).trim()
            val fingerprint = computeSha256Fingerprint(keyPair.publicKeyBlob)
                ?: keyPair.getFingerPrint()
            keyPair.dispose()

            Result.success(
                GeneratedKeyMaterial(
                    algorithm = algorithm.label,
                    publicKey = publicKeyStr,
                    privateKey = privateKeyStr,
                    fingerprint = fingerprint
                )
            )
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    private fun generateEd25519OpenSsh(comment: String): GeneratedKeyMaterial {
        val random = SecureRandom()
        val gen = Ed25519KeyPairGenerator()
        gen.init(Ed25519KeyGenerationParameters(random))
        val pair = gen.generateKeyPair()
        val privBytes = (pair.private as Ed25519PrivateKeyParameters).encoded // 32 bytes
        val pubBytes = (pair.public as Ed25519PublicKeyParameters).encoded   // 32 bytes

        val algoBytes = "ssh-ed25519".toByteArray(Charsets.US_ASCII)
        val pubBlobOut = ByteArrayOutputStream()
        DataOutputStream(pubBlobOut).use { dos ->
            dos.writeInt(algoBytes.size)
            dos.write(algoBytes)
            dos.writeInt(pubBytes.size)
            dos.write(pubBytes)
        }
        val pubBlob = pubBlobOut.toByteArray()
        val pubBase64 = Base64.toBase64String(pubBlob)
        val publicKeyLine = "ssh-ed25519 $pubBase64 $comment"

        // Build OpenSSH v1 unencrypted private section (stored encrypted at rest via Android Keystore)
        val privSectionOut = ByteArrayOutputStream()
        val checkInt = random.nextInt()
        val commentBytes = comment.toByteArray(Charsets.UTF_8)
        DataOutputStream(privSectionOut).use { dos ->
            dos.writeInt(checkInt)
            dos.writeInt(checkInt)
            dos.writeInt(algoBytes.size)
            dos.write(algoBytes)
            dos.writeInt(pubBytes.size)
            dos.write(pubBytes)
            dos.writeInt(privBytes.size + pubBytes.size)
            dos.write(privBytes)
            dos.write(pubBytes)
            dos.writeInt(commentBytes.size)
            dos.write(commentBytes)
            var pad = 1
            while (dos.size() % 8 != 0) {
                dos.writeByte(pad++)
            }
        }
        val privSection = privSectionOut.toByteArray()

        val noneBytes = "none".toByteArray(Charsets.US_ASCII)
        val fullKeyOut = ByteArrayOutputStream()
        DataOutputStream(fullKeyOut).use { dos ->
            dos.write("openssh-key-v1\u0000".toByteArray(Charsets.US_ASCII))
            dos.writeInt(noneBytes.size)
            dos.write(noneBytes)
            dos.writeInt(noneBytes.size)
            dos.write(noneBytes)
            dos.writeInt(0) // kdfoptions empty
            dos.writeInt(1) // number of keys
            dos.writeInt(pubBlob.size)
            dos.write(pubBlob)
            dos.writeInt(privSection.size)
            dos.write(privSection)
        }

        val b64Body = Base64.toBase64String(fullKeyOut.toByteArray())
            .chunked(70)
            .joinToString("\n")
        val privateKeyPem = "-----BEGIN OPENSSH PRIVATE KEY-----\n$b64Body\n-----END OPENSSH PRIVATE KEY-----"
        val fingerprint = computeSha256Fingerprint(pubBlob) ?: "SHA256:unknown"

        return GeneratedKeyMaterial(
            algorithm = KeyAlgorithm.ED25519.label,
            publicKey = publicKeyLine,
            privateKey = privateKeyPem,
            fingerprint = fingerprint
        )
    }

    fun inspectImportedPrivateKey(
        rawPrivateKey: String,
        passphrase: String = ""
    ): Result<GeneratedKeyMaterial> {
        return try {
            val jsch = JSch()
            val keyPair = KeyPair.load(jsch, rawPrivateKey.trim().toByteArray(Charsets.UTF_8), null)
            if (keyPair.isEncrypted) {
                val ok = keyPair.decrypt(passphrase.toByteArray(Charsets.UTF_8))
                if (!ok) {
                    keyPair.dispose()
                    return Result.failure(IllegalArgumentException("Passphrase salah atau kunci terenkripsi tidak valid."))
                }
            }
            val pubOut = ByteArrayOutputStream()
            keyPair.writePublicKey(pubOut, "imported@teradam")
            val publicKeyStr = pubOut.toString(Charsets.UTF_8.name()).trim()
            val algo = when (keyPair.keyType) {
                KeyPair.ED25519 -> "Ed25519"
                KeyPair.ECDSA -> "ECDSA"
                KeyPair.RSA -> "RSA"
                KeyPair.DSA -> "DSA"
                else -> "SSH Key"
            }
            val fingerprint = computeSha256Fingerprint(keyPair.publicKeyBlob)
                ?: keyPair.getFingerPrint()
            keyPair.dispose()

            Result.success(
                GeneratedKeyMaterial(
                    algorithm = algo,
                    publicKey = publicKeyStr,
                    privateKey = rawPrivateKey.trim(),
                    fingerprint = fingerprint
                )
            )
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun computeSha256Fingerprint(blob: ByteArray?): String? {
        if (blob == null || blob.isEmpty()) return null
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(blob)
            "SHA256:" + Base64.toBase64String(digest).trimEnd('=')
        } catch (_: Exception) {
            null
        }
    }
}

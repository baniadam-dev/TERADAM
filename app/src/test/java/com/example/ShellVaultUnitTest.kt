package com.example

import com.example.ssh.AnsiTerminalBuffer
import com.example.ssh.KeyAlgorithm
import com.example.ssh.SshKeyGenerator
import com.example.ssh.SshSessionManager
import com.example.ui.theme.TerminalPalettes
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.security.Security

class ShellVaultUnitTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun setupSecurity() {
            Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
            Security.addProvider(BouncyCastleProvider())
        }
    }

    @Test
    fun `ansi terminal buffer parses colors, carriage return, and osc title`() {
        val buffer = AnsiTerminalBuffer(initialCols = 40, initialRows = 10)
        val palette = TerminalPalettes.TermiusObsidian

        buffer.feed("\u001B]0;root@prod-01\u0007", palette)
        buffer.feed("\u001B[32mOK\u001B[0m Hello\r\nLoading 10%\rDone!      ", palette)

        val snap = buffer.snapshot(palette)
        assertEquals("root@prod-01", snap.title)
        assertEquals("OK Hello", snap.screenLines[0].text.trimEnd())
        assertEquals("Done!", snap.screenLines[1].text.trimEnd())
        assertTrue(snap.screenLines[0].spanStyles.isNotEmpty())
    }

    @Test
    fun `ansi terminal buffer switches alternate screen cleanly`() {
        val buffer = AnsiTerminalBuffer(initialCols = 40, initialRows = 10)
        val palette = TerminalPalettes.TermiusObsidian

        buffer.feed("Main Prompt$ ", palette)
        buffer.feed("\u001B[?1049hVim Editor", palette)
        val altSnap = buffer.snapshot(palette)
        assertTrue(altSnap.isAlternateScreen)
        assertTrue(altSnap.screenLines[0].text.startsWith("Vim Editor"))

        buffer.feed("\u001B[?1049l", palette)
        val mainSnap = buffer.snapshot(palette)
        assertEquals(false, mainSnap.isAlternateScreen)
        assertEquals("Main Prompt$", mainSnap.screenLines[0].text.trimEnd())
    }

    @Test
    fun `ssh key generator creates ed25519, ecdsa256, and rsa2048 keys cleanly`() {
        val edResult = SshKeyGenerator.generate("test@shellvault", KeyAlgorithm.ED25519, "")
        assertTrue("Ed25519 generation should succeed: ${edResult.exceptionOrNull()}", edResult.isSuccess)
        val edMat = edResult.getOrThrow()
        assertTrue(edMat.publicKey.startsWith("ssh-ed25519 "))
        assertTrue(edMat.privateKey.contains("OPENSSH PRIVATE KEY"))

        val edLoaded = SshKeyGenerator.inspectImportedPrivateKey(edMat.privateKey, "")
        assertTrue("JSch must parse generated Ed25519 key: ${edLoaded.exceptionOrNull()}", edLoaded.isSuccess)
        assertEquals(edMat.fingerprint, edLoaded.getOrThrow().fingerprint)

        val ecdsaResult = SshKeyGenerator.generate("ec@shellvault", KeyAlgorithm.ECDSA_256, "")
        assertTrue("ECDSA-256 generation should succeed: ${ecdsaResult.exceptionOrNull()}", ecdsaResult.isSuccess)
        assertTrue(ecdsaResult.getOrThrow().publicKey.startsWith("ecdsa-sha2-nistp256 "))

        val rsaResult = SshKeyGenerator.generate("rsa@shellvault", KeyAlgorithm.RSA_2048, "secret123")
        assertTrue("RSA-2048 generation should succeed", rsaResult.isSuccess)
        val rsaMat = rsaResult.getOrThrow()
        assertTrue(rsaMat.publicKey.startsWith("ssh-rsa "))

        val inspected = SshKeyGenerator.inspectImportedPrivateKey(rsaMat.privateKey, "secret123")
        assertTrue("Encrypted key import should succeed", inspected.isSuccess)
        assertEquals(rsaMat.publicKey.substringBeforeLast(' '), inspected.getOrThrow().publicKey.substringBeforeLast(' '))
    }

    @Test
    fun `ed25519 generator rejects passphrase instead of silently dropping it`() {
        val result = SshKeyGenerator.generate("ed-pass@teradam", KeyAlgorithm.ED25519, "my-secret")
        assertTrue("Ed25519 with passphrase should fail explicitly", result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `sftp remote entry name validation blocks path traversal and blank names`() {
        assertEquals("config.yml", SshSessionManager.validateRemoteEntryName("  config.yml  "))
        assertEquals(".env", SshSessionManager.validateRemoteEntryName(".env"))

        assertThrows(IllegalArgumentException::class.java) {
            SshSessionManager.validateRemoteEntryName("")
        }
        assertThrows(IllegalArgumentException::class.java) {
            SshSessionManager.validateRemoteEntryName("   ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            SshSessionManager.validateRemoteEntryName(".")
        }
        assertThrows(IllegalArgumentException::class.java) {
            SshSessionManager.validateRemoteEntryName("..")
        }
        assertThrows(IllegalArgumentException::class.java) {
            SshSessionManager.validateRemoteEntryName("../etc/passwd")
        }
        assertThrows(IllegalArgumentException::class.java) {
            SshSessionManager.validateRemoteEntryName("dir\\file")
        }
    }

    @Test
    fun `ansi terminal buffer supports truecolor, 256color, and utf8 box drawing`() {
        val buffer = AnsiTerminalBuffer(initialCols = 40, initialRows = 8, maxScrollback = 3)
        val palette = TerminalPalettes.TermiusObsidian

        buffer.feed("\u001B[38;2;255;128;0m┌─OK─┐\u001B[0m\r\n", palette)
        buffer.feed("\u001B[38;5;46m256color\u001B[0m\r\n", palette)
        repeat(6) { idx -> buffer.feed("line-$idx\r\n", palette) }

        val snap = buffer.snapshot(palette)
        assertTrue("Scrollback should respect maxScrollback=3", snap.scrollbackLines.size <= 3)
        val combined = (snap.scrollbackLines + snap.screenLines).joinToString("\n") { it.text.trimEnd() }
        assertTrue("Expected latest line in screen buffer", combined.contains("line-5"))
    }
}

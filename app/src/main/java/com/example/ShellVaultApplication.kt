package com.example

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.SettingsStore
import com.example.data.VaultRepository
import com.example.data.local.AppDatabase
import com.example.security.CryptoManager
import com.example.ssh.SshSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.Security

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase = AppDatabase.create(appContext)
    val cryptoManager: CryptoManager = CryptoManager()
    val settingsStore: SettingsStore = SettingsStore(appContext)
    val vaultRepository: VaultRepository = VaultRepository(database, cryptoManager, settingsStore)

    private val bellScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val sshSessionManager: SshSessionManager = SshSessionManager(
        repository = vaultRepository,
        settingsStore = settingsStore,
        onBellFeedback = {
            bellScope.launch {
                val bellEnabled = settingsStore.settings.first().hapticBell
                if (bellEnabled) {
                    triggerShortVibration(appContext)
                }
            }
        }
    )

    init {
        bellScope.launch(Dispatchers.IO) {
            vaultRepository.ensureStarterSnippets()
        }
    }

    private fun triggerShortVibration(ctx: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(25)
                }
            }
        } catch (_: Exception) {
        }
    }
}

class ShellVaultApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        registerBouncyCastle()
        container = AppContainer(this)
    }

    private fun registerBouncyCastle() {
        try {
            Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
            Security.addProvider(BouncyCastleProvider())
        } catch (_: Throwable) {
        }
    }
}

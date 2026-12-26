package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.ShellVaultViewModel
import com.example.ui.components.HostKeyTrustDialog
import com.example.ui.components.InteractivePasswordDialog
import com.example.ui.navigation.AppRoute
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.HostsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SftpScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.screens.VaultToolsScreen
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ShellVaultTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as ShellVaultApplication).container
        setContent {
            val vm: ShellVaultViewModel = viewModel(
                factory = ShellVaultViewModel.Factory(appContainer)
            )
            val settings by vm.settings.collectAsStateWithLifecycle()

            ShellVaultTheme(
                themeMode = settings.themeMode,
                paletteId = settings.appPaletteId,
                dynamicColor = settings.dynamicColor,
                amoledBlack = settings.amoledBlack
            ) {
                ShellVaultAppRoot(vm = vm)
            }
        }
    }
}

private data class NavTabItem(
    val route: AppRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun ShellVaultAppRoot(vm: ShellVaultViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val hosts by vm.hosts.collectAsStateWithLifecycle()
    val keys by vm.keys.collectAsStateWithLifecycle()
    val snippets by vm.snippets.collectAsStateWithLifecycle()
    val portForwards by vm.portForwards.collectAsStateWithLifecycle()
    val knownHosts by vm.knownHosts.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val activeSessionId by vm.activeSessionId.collectAsStateWithLifecycle()
    val pendingHostKeyPrompt by vm.pendingHostKeyPrompt.collectAsStateWithLifecycle()
    val pendingPasswordPrompt by vm.pendingPasswordPrompt.collectAsStateWithLifecycle()
    val sftpState by vm.sftpState.collectAsStateWithLifecycle()
    val activeTunnelIds by vm.activeTunnelIds.collectAsStateWithLifecycle()
    val tunnelError by vm.tunnelError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.toastMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navItems = remember {
        listOf(
            NavTabItem(AppRoute.Hosts, "Hosts", Icons.Filled.Dns, Icons.Outlined.Dns, "nav_hosts"),
            NavTabItem(AppRoute.Terminal, "Terminal", Icons.Filled.Terminal, Icons.Outlined.Terminal, "nav_terminal"),
            NavTabItem(AppRoute.Sftp, "SFTP", Icons.Filled.FolderOpen, Icons.Outlined.FolderOpen, "nav_sftp"),
            NavTabItem(AppRoute.Vault, "Keychain", Icons.Filled.Key, Icons.Outlined.Key, "nav_vault"),
            NavTabItem(AppRoute.Settings, "Setelan", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    val isAboutScreen = currentDestination?.hasRoute(AppRoute.About::class) == true

    val currentSectionSubtitle = when {
        currentDestination?.hasRoute(AppRoute.Terminal::class) == true -> "Terminal SSH"
        currentDestination?.hasRoute(AppRoute.Sftp::class) == true -> "SFTP File Browser"
        currentDestination?.hasRoute(AppRoute.Vault::class) == true -> "Keychain & Tunnels"
        currentDestination?.hasRoute(AppRoute.Settings::class) == true -> "Setelan & Keamanan"
        isAboutScreen -> "Tentang Aplikasi"
        else -> "Hosts Vault"
    }

    fun navigateToTab(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TeradamTopHeader(
                    sectionSubtitle = currentSectionSubtitle,
                    activeSessionsCount = sessions.size,
                    showBackButton = isAboutScreen,
                    onBackClick = { navController.popBackStack() },
                    onSessionsClick = { navigateToTab(AppRoute.Terminal) },
                    onAboutClick = {
                        navController.navigate(AppRoute.About) {
                            launchSingleTop = true
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    if (item.route == AppRoute.Terminal && sessions.isNotEmpty()) {
                                        BadgedBox(badge = { Badge { Text("${sessions.size}") } }) {
                                            Icon(
                                                if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    }
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    if (item.route == AppRoute.Terminal && sessions.isNotEmpty()) {
                                        BadgedBox(badge = { Badge { Text("${sessions.size}") } }) {
                                            Icon(
                                                if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    }
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.Hosts
                    ) {
                        composable<AppRoute.Hosts> {
                            HostsScreen(
                                hosts = hosts,
                                keys = keys,
                                activeSessionsCount = sessions.size,
                                onConnectHost = { host ->
                                    vm.connectHost(host)
                                    navigateToTab(AppRoute.Terminal)
                                },
                                onOpenSftp = { host ->
                                    vm.openSftpForHost(host)
                                    navigateToTab(AppRoute.Sftp)
                                },
                                onQuickConnect = { target, pass ->
                                    val sid = vm.quickConnect(target, pass)
                                    if (sid != null) navigateToTab(AppRoute.Terminal)
                                },
                                onSaveHost = vm::saveHost,
                                onCloneHost = vm::cloneHost,
                                onDeleteHost = vm::deleteHost,
                                onGoToTerminal = { navigateToTab(AppRoute.Terminal) }
                            )
                        }

                        composable<AppRoute.Terminal> {
                            TerminalScreen(
                                sessions = sessions,
                                activeSessionId = activeSessionId,
                                hosts = hosts,
                                snippets = snippets,
                                settings = settings,
                                onSelectSession = vm::selectSession,
                                onCloseSession = vm::closeSession,
                                onReconnectSession = vm::reconnectSession,
                                onClearOutput = vm::clearTerminalOutput,
                                onSendText = vm::sendText,
                                onSendBytes = vm::sendBytes,
                                onResizePty = vm::resizeActivePty,
                                onConnectHost = vm::connectHost,
                                onRunSnippet = { snip -> vm.runSnippetInActiveSession(snip) },
                                onChangeTheme = vm::setTerminalTheme,
                                onChangeFontSize = vm::setTerminalFontSize,
                                onNavigateToHosts = { navigateToTab(AppRoute.Hosts) }
                            )
                        }

                        composable<AppRoute.Sftp> {
                            SftpScreen(
                                sftpState = sftpState,
                                hosts = hosts,
                                settings = settings,
                                onOpenSftpForHost = vm::openSftpForHost,
                                onRefresh = vm::refreshSftp,
                                onNavigatePath = vm::navigateSftp,
                                onNavigateUp = vm::navigateSftpUp,
                                onDisconnect = vm::disconnectSftp,
                                onToggleHiddenFiles = vm::setShowHiddenSftpFiles,
                                onCreateFolder = vm::createSftpFolder,
                                onCreateFile = vm::createSftpEmptyFile,
                                onRenameItem = vm::renameSftpItem,
                                onDeleteItem = vm::deleteSftpItem,
                                onReadTextFile = vm::readSftpTextFile,
                                onWriteTextFile = vm::writeSftpTextFile,
                                onDownloadFile = vm::downloadSftpFile,
                                onUploadFile = vm::uploadSftpFile,
                                onNotify = vm::notifyUser,
                                onGoToHosts = { navigateToTab(AppRoute.Hosts) }
                            )
                        }

                        composable<AppRoute.Vault> {
                            VaultToolsScreen(
                                keys = keys,
                                snippets = snippets,
                                portForwards = portForwards,
                                hosts = hosts,
                                activeTunnelIds = activeTunnelIds,
                                tunnelError = tunnelError,
                                onGenerateKey = vm::generateSshKey,
                                onImportKey = vm::importSshKey,
                                onDeleteKey = vm::deleteKey,
                                onSaveSnippet = vm::saveSnippet,
                                onDeleteSnippet = vm::deleteSnippet,
                                onRunSnippet = { snip ->
                                    if (vm.runSnippetInActiveSession(snip)) {
                                        navigateToTab(AppRoute.Terminal)
                                    }
                                },
                                onSavePortForward = vm::savePortForward,
                                onDeletePortForward = vm::deletePortForward,
                                onTogglePortForward = vm::togglePortForward,
                                onClearTunnelError = vm::clearTunnelError,
                                onNotify = vm::notifyUser
                            )
                        }

                        composable<AppRoute.Settings> {
                            SettingsScreen(
                                settings = settings,
                                knownHosts = knownHosts,
                                onChangeTheme = vm::setTerminalTheme,
                                onChangeFontSize = vm::setTerminalFontSize,
                                onSetKeepScreenOn = vm::setKeepScreenOn,
                                onSetHapticBell = vm::setHapticBell,
                                onSetShowHiddenSftp = vm::setShowHiddenSftpFiles,
                                onSetThemeMode = vm::setThemeMode,
                                onSetAppPalette = vm::setAppPalette,
                                onSetDynamicColor = vm::setDynamicColor,
                                onSetAmoledBlack = vm::setAmoledBlack,
                                onDeleteKnownHost = vm::deleteKnownHost,
                                onClearKnownHosts = vm::clearKnownHosts,
                                onExportVaultJson = vm::exportVaultJson,
                                onImportVaultJson = vm::importVaultJson,
                                onNotify = vm::notifyUser,
                                onOpenAbout = {
                                    navController.navigate(AppRoute.About) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable<AppRoute.About> {
                            AboutScreen()
                        }
                    }
                }
            }
        }
    }

    pendingHostKeyPrompt?.let { prompt ->
        HostKeyTrustDialog(
            prompt = prompt,
            onDecision = vm::resolveHostKeyPrompt
        )
    }

    pendingPasswordPrompt?.let { prompt ->
        InteractivePasswordDialog(
            prompt = prompt,
            onSubmit = vm::resolvePasswordPrompt
        )
    }
}

@Composable
private fun TeradamTopHeader(
    sectionSubtitle: String,
    activeSessionsCount: Int,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onSessionsClick: () -> Unit,
    onAboutClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_header_teradam")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.testTag("header_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali"
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier
                                .size(38.dp)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
                                    shape = CircleShape
                                )
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_teradam_logo),
                                contentDescription = "Logo TERADAM",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "TERADAM",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = sectionSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (activeSessionsCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(onClick = onSessionsClick)
                                .testTag("header_active_sessions_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = "$activeSessionsCount Sesi",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else if (!showBackButton) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "SSH Vault",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (!showBackButton) {
                        IconButton(
                            onClick = onAboutClick,
                            modifier = Modifier.testTag("header_about_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Tentang TERADAM",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}


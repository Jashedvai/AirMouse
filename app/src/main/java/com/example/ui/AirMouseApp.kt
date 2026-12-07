package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.ConnectionHeaderStrip
import com.example.ui.screens.AirMouseScreen
import com.example.ui.screens.CastScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.KeyboardScreen
import com.example.ui.screens.MirroringScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PcRemoteScreen
import com.example.ui.screens.PresentationScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortcutsScreen
import com.example.ui.screens.TrackpadScreen
import com.example.ui.screens.TvAppsScreen
import com.example.ui.screens.TvRemoteScreen
import com.example.ui.theme.LocalExtendedColors

object Routes {
    const val OVERVIEW = "overview"
    const val TRACKPAD = "trackpad"
    const val KEYBOARD = "keyboard"
    const val PRESENT = "present"
    const val DEVICES = "devices"
    const val AIR_MOUSE = "airmouse"
    const val TV_REMOTE = "tv"
    const val TV_APPS = "tv_apps"
    const val CAST = "cast"
    const val MIRRORING = "mirroring"
    const val DIAGNOSTICS = "diagnostics"
    const val SHORTCUTS = "shortcuts"
    const val PC_REMOTE = "pcremote"
    const val SETTINGS = "settings"
}

private data class PrimaryNavItem(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

private val PRIMARY_TABS = listOf(
    PrimaryNavItem(Routes.OVERVIEW, R.string.tab_overview, Icons.Rounded.Home),
    PrimaryNavItem(Routes.TRACKPAD, R.string.tab_trackpad, Icons.Rounded.TouchApp),
    PrimaryNavItem(Routes.KEYBOARD, R.string.tab_keyboard, Icons.Rounded.Keyboard),
    PrimaryNavItem(Routes.PRESENT, R.string.tab_present, Icons.Rounded.Slideshow),
    PrimaryNavItem(Routes.DEVICES, R.string.tab_devices, Icons.Rounded.Devices)
)

@Composable
fun AirMouseApp(viewModel: AirMouseViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.OVERVIEW

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val selectedTransport by viewModel.selectedTransport.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val securityEvents by viewModel.securityEvents.collectAsStateWithLifecycle()
    val activeModifiers by viewModel.activeModifiers.collectAsStateWithLifecycle()
    val isMacroRunning by viewModel.isMacroRunning.collectAsStateWithLifecycle()
    val btCapability by viewModel.btCapability.collectAsStateWithLifecycle()
    val bondedHosts by viewModel.bondedBtHosts.collectAsStateWithLifecycle()
    val discoveredWifi by viewModel.discoveredWifiReceivers.collectAsStateWithLifecycle()
    val isWifiScanning by viewModel.isWifiScanning.collectAsStateWithLifecycle()
    val wifiDiscoveryError by viewModel.wifiDiscoveryError.collectAsStateWithLifecycle()
    val wifiNetworkAvailable by viewModel.wifiNetworkAvailable.collectAsStateWithLifecycle()
    val networkHealth by viewModel.networkHealth.collectAsStateWithLifecycle()
    val desktopTelemetry by viewModel.desktopTelemetry.collectAsStateWithLifecycle()
    val tvApps by viewModel.tvApps.collectAsStateWithLifecycle()
    val discoveredTvApps by viewModel.discoveredTvApps.collectAsStateWithLifecycle()
    val castState by viewModel.castState.collectAsStateWithLifecycle()
    val mirrorState by viewModel.mirrorState.collectAsStateWithLifecycle()
    val gyroState by viewModel.gyroState.collectAsStateWithLifecycle()
    val presentationState by viewModel.presentationState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val msg = feedback
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val isPrimaryTab = PRIMARY_TABS.any { it.route == currentRoute }
    val pageTitle = when (currentRoute) {
        Routes.OVERVIEW -> stringResource(R.string.title_overview)
        Routes.TRACKPAD -> stringResource(R.string.title_trackpad)
        Routes.KEYBOARD -> stringResource(R.string.title_keyboard)
        Routes.AIR_MOUSE -> stringResource(R.string.title_air_mouse)
        Routes.PRESENT -> stringResource(R.string.title_presentation)
        Routes.TV_REMOTE -> stringResource(R.string.title_tv_remote)
        Routes.TV_APPS -> stringResource(R.string.title_tv_apps)
        Routes.CAST -> stringResource(R.string.title_cast)
        Routes.MIRRORING -> stringResource(R.string.title_mirroring)
        Routes.DIAGNOSTICS -> stringResource(R.string.title_diagnostics)
        Routes.SHORTCUTS -> stringResource(R.string.title_shortcuts)
        Routes.PC_REMOTE -> stringResource(R.string.title_pc_remote)
        Routes.DEVICES -> stringResource(R.string.title_devices)
        Routes.SETTINGS -> stringResource(R.string.title_settings)
        else -> stringResource(R.string.app_name)
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(Modifier.height(12.dp))
                    PRIMARY_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(tab.route) },
                            icon = {
                                Icon(tab.icon, contentDescription = stringResource(tab.labelRes))
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!isPrimaryTab) {
                                    IconButton(
                                        onClick = { navController.popBackStack() },
                                        modifier = Modifier.testTag("top_back_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Back"
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                }
                                Column {
                                    Text(
                                        text = "AirMouse",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = pageTitle,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                            if (currentRoute != Routes.SETTINGS) {
                                IconButton(
                                    onClick = { navController.navigate(Routes.SETTINGS) },
                                    modifier = Modifier.testTag("open_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = "Settings"
                                    )
                                }
                            }
                        }

                        ConnectionHeaderStrip(
                            status = connectionStatus,
                            diagnostics = diagnostics,
                            onEmergencyStop = { viewModel.emergencyDisconnect() }
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        AirMouseBottomBar(
                            currentRoute = currentRoute,
                            onSelectRoute = ::navigateTopLevel
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.OVERVIEW,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        composable(Routes.OVERVIEW) {
                            OverviewScreen(
                                connectionStatus = connectionStatus,
                                selectedTransport = selectedTransport,
                                diagnostics = diagnostics,
                                pairedDevices = pairedDevices,
                                onSelectTransport = viewModel::selectTransportMode,
                                onNavigateRoute = { route ->
                                    if (PRIMARY_TABS.any { it.route == route }) {
                                        navigateTopLevel(route)
                                    } else {
                                        navController.navigate(route)
                                    }
                                },
                                onConnectDevice = viewModel::connectSavedDevice,
                                onEmergencyDisconnect = viewModel::emergencyDisconnect
                            )
                        }

                        composable(Routes.TRACKPAD) {
                            TrackpadScreen(
                                settings = settings,
                                gyroAvailable = gyroState.isHardwareAvailable,
                                onMovePointer = viewModel::movePointer,
                                onScroll = viewModel::scroll,
                                onClickMouse = viewModel::clickMouse,
                                onDoubleClickLeft = viewModel::doubleClickLeft,
                                onSetMouseButton = viewModel::setMouseButton,
                                onPointerSpeedChange = viewModel::updatePointerSpeed,
                                onScrollSensitivityChange = viewModel::updateScrollSensitivity,
                                onNaturalScrollChange = viewModel::updateNaturalScrolling,
                                onTapToClickChange = viewModel::updateTapToClick,
                                onOpenAirMouse = { navController.navigate(Routes.AIR_MOUSE) }
                            )
                        }

                        composable(Routes.KEYBOARD) {
                            KeyboardScreen(
                                connectionStatus = connectionStatus,
                                activeModifiers = activeModifiers,
                                autoReleaseModifiers = settings.autoReleaseModifiers,
                                onAutoReleaseChange = viewModel::updateAutoReleaseModifiers,
                                onToggleModifier = viewModel::toggleModifier,
                                onTapKey = { usage -> viewModel.tapKey(usage) },
                                onSendConsumer = viewModel::sendConsumer,
                                onSendText = viewModel::sendText,
                                onShowFeedback = viewModel::showFeedback
                            )
                        }

                        composable(Routes.AIR_MOUSE) {
                            AirMouseScreen(
                                settings = settings,
                                gyroState = gyroState,
                                onStartGyro = { viewModel.gyroController.start() },
                                onStopGyro = { viewModel.gyroController.stop() },
                                onCalibrate = { viewModel.gyroController.calibrate() },
                                onRecenter = { viewModel.gyroController.recenter() },
                                onClickMouse = viewModel::clickMouse,
                                onSensitivityChange = viewModel::updateGyroSensitivity,
                                onDeadZoneChange = viewModel::updateGyroDeadZone,
                                onSmoothingChange = viewModel::updateGyroSmoothing,
                                onInvertXChange = viewModel::updateGyroInvertX,
                                onInvertYChange = viewModel::updateGyroInvertY,
                                onHoldModeChange = viewModel::updateGyroHoldToMove,
                                onFallbackTrackpad = { navigateTopLevel(Routes.TRACKPAD) }
                            )
                        }

                        composable(Routes.PRESENT) {
                            PresentationScreen(
                                settings = settings,
                                timerState = presentationState,
                                onTapKey = viewModel::tapKey,
                                onToggleTimer = viewModel::togglePresentationTimer,
                                onResetTimer = viewModel::resetPresentationTimer,
                                onToggleLock = viewModel::togglePresentationLock,
                                onNotesChange = viewModel::updatePresenterNotes,
                                onProfileChange = viewModel::updatePresentationProfile,
                                onKeepAwakeChange = viewModel::updateKeepScreenAwake
                            )
                        }

                        composable(Routes.TV_REMOTE) {
                            TvRemoteScreen(
                                onTapKey = { usage -> viewModel.tapKey(usage) },
                                onSendConsumer = viewModel::sendConsumer,
                                onSendText = viewModel::sendText,
                                onOpenTrackpad = { navigateTopLevel(Routes.TRACKPAD) },
                                onOpenAirMouse = { navController.navigate(Routes.AIR_MOUSE) },
                                onOpenTvApps = { navController.navigate(Routes.TV_APPS) },
                                onOpenCast = { navController.navigate(Routes.CAST) },
                                onOpenMirroring = { navController.navigate(Routes.MIRRORING) }
                            )
                        }

                        composable(Routes.TV_APPS) {
                            TvAppsScreen(
                                connectionStatus = connectionStatus,
                                savedApps = tvApps,
                                discoveredApps = discoveredTvApps,
                                onAddAppShortcut = viewModel::addTvAppShortcut,
                                onToggleFavorite = viewModel::toggleTvAppFavorite,
                                onDeleteShortcut = viewModel::deleteTvAppShortcut,
                                onLaunchApp = viewModel::launchTvApp,
                                onOpenTvRemote = { navController.navigate(Routes.TV_REMOTE) }
                            )
                        }

                        composable(Routes.CAST) {
                            CastScreen(
                                connectionStatus = connectionStatus,
                                castState = castState,
                                onCastPhotos = viewModel::castPhotos,
                                onStepPhoto = viewModel::stepCastPhoto,
                                onToggleSlideshow = viewModel::togglePhotoSlideshow,
                                onCastVideo = viewModel::castVideo,
                                onToggleVideoPlayPause = viewModel::toggleCastMediaPlayPause,
                                onToggleMute = viewModel::toggleCastMute,
                                onSendConsumer = viewModel::sendConsumer,
                                onUpdateBrowserUrl = viewModel::updateBrowserCastUrl,
                                onBrowserAction = viewModel::castBrowserAction,
                                onStopCast = viewModel::stopCasting
                            )
                        }

                        composable(Routes.MIRRORING) {
                            MirroringScreen(
                                mirrorState = mirrorState,
                                networkHealth = networkHealth,
                                discoveredReceivers = discoveredWifi,
                                isScanning = isWifiScanning,
                                onStartDiscovery = viewModel::startWifiDiscovery,
                                onStopDiscovery = viewModel::stopWifiDiscovery,
                                onSelectReceiver = viewModel::selectMirrorReceiver,
                                onSelectQuality = viewModel::setMirrorQuality,
                                onToggleAudio = viewModel::setMirrorAudio,
                                onProjectionApproved = viewModel::onMirrorProjectionApproved,
                                onProjectionDenied = viewModel::onMirrorProjectionDenied,
                                onTogglePause = viewModel::toggleMirrorPause,
                                onStopMirroring = viewModel::stopMirroring
                            )
                        }

                        composable(Routes.DIAGNOSTICS) {
                            DiagnosticsScreen(
                                connectionStatus = connectionStatus,
                                diagnostics = diagnostics,
                                networkHealth = networkHealth,
                                btCapability = btCapability,
                                isWifiScanning = isWifiScanning,
                                discoveredCount = discoveredWifi.size,
                                savedCount = pairedDevices.size,
                                securityEvents = securityEvents,
                                onRunConnectionCheck = viewModel::runConnectionCheck,
                                onBuildReport = viewModel::buildDiagnosticsReport,
                                onShowFeedback = viewModel::showFeedback
                            )
                        }

                        composable(Routes.SHORTCUTS) {
                            ShortcutsScreen(
                                shortcuts = shortcuts,
                                isMacroRunning = isMacroRunning,
                                onRunShortcut = viewModel::triggerShortcut,
                                onCancelMacro = viewModel::cancelMacro,
                                onAddShortcut = viewModel::addCustomShortcut,
                                onDeleteShortcut = viewModel::deleteShortcut,
                                onExportJson = viewModel::exportShortcutsJson,
                                onImportJson = viewModel::importShortcutsJson
                            )
                        }

                        composable(Routes.PC_REMOTE) {
                            PcRemoteScreen(
                                connectionStatus = connectionStatus,
                                telemetry = desktopTelemetry,
                                onPowerAction = viewModel::sendPowerAction,
                                onSyncClipboard = viewModel::syncClipboardToPc,
                                onLaunchApp = viewModel::launchAllowedApp,
                                onPrepareFileTransfer = viewModel::sendFileMetadata,
                                onOpenDevices = { navigateTopLevel(Routes.DEVICES) }
                            )
                        }

                        composable(Routes.DEVICES) {
                            DevicesScreen(
                                btCapability = btCapability,
                                requiredBtPermissions = viewModel.bluetoothController.requiredPermissions(),
                                bondedHosts = bondedHosts,
                                discoveredReceivers = discoveredWifi,
                                isWifiScanning = isWifiScanning,
                                wifiDiscoveryError = wifiDiscoveryError,
                                wifiNetworkAvailable = wifiNetworkAvailable,
                                networkHealth = networkHealth,
                                pairedDevices = pairedDevices,
                                onPermissionsUpdated = viewModel::onPermissionsUpdated,
                                onRegisterHid = viewModel::registerBluetoothHid,
                                onConnectBtHost = viewModel::connectBluetoothHost,
                                onStartWifiDiscovery = viewModel::startWifiDiscovery,
                                onStopWifiDiscovery = viewModel::stopWifiDiscovery,
                                onConnectWifi = viewModel::connectWifiReceiver,
                                onPairQrString = viewModel::pairWithQrString,
                                onConnectSaved = viewModel::connectSavedDevice,
                                onRenameSaved = viewModel::renameSavedDevice,
                                onRemoveSaved = viewModel::removeSavedDevice,
                                onRunConnectionCheck = viewModel::runConnectionCheck,
                                onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                                onShowFeedback = viewModel::showFeedback
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                securityEvents = securityEvents,
                                savedDeviceCount = pairedDevices.size,
                                onThemeChange = viewModel::updateTheme,
                                onLanguageChange = viewModel::updateLanguage,
                                onPointerSpeedChange = viewModel::updatePointerSpeed,
                                onPointerAccelChange = viewModel::updatePointerAcceleration,
                                onScrollSensitivityChange = viewModel::updateScrollSensitivity,
                                onNaturalScrollChange = viewModel::updateNaturalScrolling,
                                onTapToClickChange = viewModel::updateTapToClick,
                                onTwoFingerRightClickChange = viewModel::updateTwoFingerRightClick,
                                onTrackpadHeightChange = viewModel::updateTrackpadHeight,
                                onAutoReleaseModifiersChange = viewModel::updateAutoReleaseModifiers,
                                onGyroSmoothingChange = viewModel::updateGyroSmoothing,
                                onLeftHandedChange = viewModel::updateLeftHanded,
                                onHapticChange = viewModel::updateHaptic,
                                onPresentationMinutesChange = viewModel::updatePresentationMinutes,
                                onBatterySaverChange = viewModel::updateBatterySaver,
                                onLowLatencyChange = viewModel::updateLowLatency,
                                onReducedMotionChange = viewModel::updateReducedMotion,
                                onResetDefaults = viewModel::resetSettingsToDefaults,
                                onClearLogs = viewModel::clearSecurityLogs,
                                onClearAllDevices = viewModel::clearAllSavedDevices,
                                onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AirMouseBottomBar(
    currentRoute: String,
    onSelectRoute: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        color = ext.card,
        border = BorderStroke(1.dp, ext.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PRIMARY_TABS.forEach { tab ->
                val selected = currentRoute == tab.route
                val bg = if (selected) ext.accentSoft else Color.Transparent
                val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("nav_${tab.route}")
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .clickable { onSelectRoute(tab.route) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = stringResource(tab.labelRes),
                        tint = fg,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

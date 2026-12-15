package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppScreen
import com.example.ui.NetworkViewModel
import com.example.ui.screens.AnalyzerScreen
import com.example.ui.screens.DeviceDetailScreen
import com.example.ui.screens.NetworkDetailScreen
import com.example.ui.screens.NetworksScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.NetworkDetectorTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            NetworkDetectorTheme {
                val context = LocalContext.current
                val viewModel: NetworkViewModel = viewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                val requiredPermissions = buildList {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.NEARBY_WIFI_DEVICES)
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.toTypedArray()

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
                    val nearbyGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        results[Manifest.permission.NEARBY_WIFI_DEVICES] == true
                    } else false
                    viewModel.onPermissionsResult(fineGranted || nearbyGranted)
                }

                LaunchedEffect(Unit) {
                    val hasFine = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasNearby = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.NEARBY_WIFI_DEVICES
                        ) == PackageManager.PERMISSION_GRANTED
                    } else false

                    if (hasFine || hasNearby) {
                        viewModel.onPermissionsResult(true)
                    } else {
                        viewModel.onPermissionsResult(false)
                        permissionLauncher.launch(requiredPermissions)
                    }
                }

                val openWifiSettings = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_WIFI)
                    } else {
                        Intent(Settings.ACTION_WIFI_SETTINGS)
                    }
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                        }
                    Unit
                }

                val openWebUrl: (String) -> Unit = { url ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                }

                val shareText: (String, String) -> Unit = { title, body ->
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        putExtra(Intent.EXTRA_TEXT, body)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, title))
                    }
                }

                val showBottomNav = state.currentScreen is AppScreen.Networks ||
                    state.currentScreen is AppScreen.Analyzer ||
                    state.currentScreen is AppScreen.Tools

                Scaffold(
                    containerColor = ObsidianBg,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (showBottomNav) {
                            NavigationBar(
                                containerColor = SlateSurface,
                                tonalElevation = androidx.compose.ui.unit.Dp(0f)
                            ) {
                                NavigationBarItem(
                                    selected = state.currentScreen is AppScreen.Networks,
                                    onClick = { viewModel.selectTopLevelTab(AppScreen.Networks) },
                                    icon = { Icon(Icons.Rounded.Wifi, contentDescription = "Networks") },
                                    label = { Text("Networks") },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CyanPrimary,
                                        selectedTextColor = CyanPrimary,
                                        indicatorColor = CyanContainer,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_networks")
                                )
                                NavigationBarItem(
                                    selected = state.currentScreen is AppScreen.Analyzer,
                                    onClick = { viewModel.selectTopLevelTab(AppScreen.Analyzer) },
                                    icon = { Icon(Icons.Rounded.AutoGraph, contentDescription = "Analyzer") },
                                    label = { Text("Analyzer") },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CyanPrimary,
                                        selectedTextColor = CyanPrimary,
                                        indicatorColor = CyanContainer,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_analyzer")
                                )
                                NavigationBarItem(
                                    selected = state.currentScreen is AppScreen.Tools,
                                    onClick = { viewModel.selectTopLevelTab(AppScreen.Tools) },
                                    icon = { Icon(Icons.Rounded.Build, contentDescription = "Tools") },
                                    label = { Text("Tools") },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CyanPrimary,
                                        selectedTextColor = CyanPrimary,
                                        indicatorColor = CyanContainer,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_tools")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianBg)
                            .padding(innerPadding)
                    ) {
                        AnimatedContent(
                            targetState = state.currentScreen,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "screen_transition"
                        ) { screen ->
                            when (screen) {
                                AppScreen.Networks -> {
                                    NetworksScreen(
                                        state = state,
                                        onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                                        onOpenWifiSettings = openWifiSettings,
                                        onScanNow = {
                                            viewModel.triggerWifiScan()
                                            if (state.activeConnection?.hasActiveLan == true) {
                                                viewModel.startSubnetScan()
                                            }
                                        },
                                        onSelectFilter = viewModel::selectFilter,
                                        onNetworkClick = { net -> viewModel.openNetwork(net.id) }
                                    )
                                }

                                AppScreen.Analyzer -> {
                                    AnalyzerScreen(
                                        state = state,
                                        onSampleSignal = viewModel::sampleSignalStrength,
                                        onRefreshNetworks = viewModel::triggerWifiScan
                                    )
                                }

                                AppScreen.Tools -> {
                                    ToolsScreen(
                                        state = state,
                                        onConsumeRequestedTab = viewModel::consumeRequestedToolsTab,
                                        onToggleAlerts = viewModel::toggleAlertsEnabled,
                                        onClearAlerts = viewModel::clearAlerts,
                                        onSetChatTarget = viewModel::setChatTargetIp,
                                        onSendLanChat = viewModel::sendLanChat,
                                        onRunSpeedTest = viewModel::runSpeedTest,
                                        onUpdateDiagTarget = viewModel::updateDiagTarget,
                                        onRunPing = viewModel::runPing,
                                        onRunTraceroute = viewModel::runTraceroute,
                                        onRunDnsLookup = viewModel::runDnsLookup,
                                        onSendWol = viewModel::sendWakeOnLan,
                                        onShareTextReport = {
                                            shareText("Network Detector Report", viewModel.buildTextReport())
                                        },
                                        onShareCsvReport = {
                                            shareText("Network Detector Devices (CSV)", viewModel.buildCsvReport())
                                        }
                                    )
                                }

                                is AppScreen.NetworkDetail -> {
                                    val network = state.networks.firstOrNull { it.id == screen.networkId }
                                    NetworkDetailScreen(
                                        network = network,
                                        state = state,
                                        onBack = { viewModel.navigateBack() },
                                        onScanDevices = viewModel::startSubnetScan,
                                        onStopScan = viewModel::stopSubnetScan,
                                        onSearchChange = viewModel::updateDeviceSearchQuery,
                                        onDeviceClick = { dev -> viewModel.openDevice(dev.ip) },
                                        onOpenWifiSettings = openWifiSettings
                                    )
                                }

                                is AppScreen.DeviceDetail -> {
                                    val device = state.devices.firstOrNull { it.ip == screen.ip }
                                    DeviceDetailScreen(
                                        device = device,
                                        state = state,
                                        onBack = { viewModel.navigateBack() },
                                        onQuickScan = { viewModel.scanDevicePorts(screen.ip, deepScan = false) },
                                        onDeepScan = { viewModel.scanDevicePorts(screen.ip, deepScan = true) },
                                        onStopPortScan = viewModel::stopPortScan,
                                        onCheckCustomPort = { port -> viewModel.checkCustomPort(screen.ip, port) },
                                        onRenameDevice = { label -> viewModel.renameDevice(screen.ip, label) },
                                        onToggleTrust = { viewModel.toggleTrustDevice(screen.ip) },
                                        onOpenWebUrl = openWebUrl,
                                        onOpenDiagnostics = viewModel::openDiagnosticsForHost
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

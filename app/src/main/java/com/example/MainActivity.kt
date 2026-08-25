package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.StatusState
import com.example.ui.AppNavTab
import com.example.ui.MainViewModel
import com.example.ui.screens.ConfigPreviewScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.MainScreen
import com.example.ui.screens.PassportGuideScreen
import com.example.ui.screens.RoutingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.theme.ColorConnectedGreen
import com.example.ui.theme.ColorConnectingAmber
import com.example.ui.theme.ColorDisconnectedGray
import com.example.ui.theme.ColorErrorRed
import com.example.ui.theme.V2RayPassportTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val currentTabState = mutableStateOf(AppNavTab.SERVERS)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            V2RayPassportTheme {
                MainAppContainer(
                    viewModel = viewModel,
                    currentTab = currentTabState.value,
                    onTabSelected = { currentTabState.value = it }
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Physical QWERTY Keyboard Shortcut Handling for BlackBerry Passport
        if (event?.action == KeyEvent.ACTION_DOWN) {
            when (keyCode) {
                KeyEvent.KEYCODE_C -> {
                    viewModel.toggleConnect()
                    return true
                }
                KeyEvent.KEYCODE_T -> {
                    viewModel.testAllLatency()
                    return true
                }
                KeyEvent.KEYCODE_L -> {
                    currentTabState.value = AppNavTab.LOGS
                    return true
                }
                KeyEvent.KEYCODE_S -> {
                    currentTabState.value = AppNavTab.SETTINGS
                    return true
                }
                KeyEvent.KEYCODE_D -> {
                    currentTabState.value = AppNavTab.DIAGNOSTICS
                    return true
                }
                KeyEvent.KEYCODE_R -> {
                    viewModel.updateAllSubscriptions()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContainer(
    viewModel: MainViewModel,
    currentTab: AppNavTab,
    onTabSelected: (AppNavTab) -> Unit
) {
    val servers by viewModel.servers.collectAsState()
    val subscriptions by viewModel.subscriptions.collectAsState()
    val routingRules by viewModel.routingRules.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val proxyConfig by viewModel.proxyConfig.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val isTestingLatency by viewModel.isTestingLatency.collectAsState()
    val isUpdatingSub by viewModel.isUpdatingSubscription.collectAsState()

    val navItems = listOf(
        NavItem(AppNavTab.SERVERS, "Nodes", Icons.Default.Storage),
        NavItem(AppNavTab.SUBSCRIPTIONS, "Subs", Icons.Default.RssFeed),
        NavItem(AppNavTab.ROUTING, "Routing", Icons.Default.AltRoute),
        NavItem(AppNavTab.LOGS, "Logs", Icons.Default.Terminal),
        NavItem(AppNavTab.GUIDE, "Guide", Icons.Default.HelpOutline),
        NavItem(AppNavTab.DIAGNOSTICS, "Diag", Icons.Default.Assessment),
        NavItem(AppNavTab.CONFIG_PREVIEW, "JSON", Icons.Default.Code),
        NavItem(AppNavTab.SETTINGS, "Settings", Icons.Default.Settings)
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "V2Ray Passport",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        // Status Indicator Dot
                        val dotColor = when (connectionState.status) {
                            StatusState.CONNECTED -> ColorConnectedGreen
                            StatusState.CONNECTING, StatusState.RECONNECTING -> ColorConnectingAmber
                            StatusState.ERROR -> ColorErrorRed
                            StatusState.DISCONNECTED -> ColorDisconnectedGray
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = ":${connectionState.socksPort}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            // Scrollable Tab Row navigation for 1440x1440 square display
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                ScrollableTabRow(
                    selectedTabIndex = navItems.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0),
                    edgePadding = 6.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("navigation_tabs")
                ) {
                    navItems.forEach { item ->
                        Tab(
                            selected = currentTab == item.tab,
                            onClick = { onTabSelected(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppNavTab.SERVERS -> {
                    MainScreen(
                        connectionState = connectionState,
                        servers = servers,
                        isTestingLatency = isTestingLatency,
                        onToggleConnect = { viewModel.toggleConnect() },
                        onSelectServer = { viewModel.selectServer(it) },
                        onSaveServer = { viewModel.saveServer(it) },
                        onDeleteServer = { viewModel.deleteServer(it) },
                        onTestLatency = { viewModel.testLatency(it) },
                        onTestAllLatency = { viewModel.testAllLatency() }
                    )
                }
                AppNavTab.SUBSCRIPTIONS -> {
                    SubscriptionsScreen(
                        subscriptions = subscriptions,
                        isUpdating = isUpdatingSub,
                        onAddSubscription = { name, url, auto -> viewModel.addSubscription(name, url, auto) },
                        onUpdateSubscription = { viewModel.updateSubscription(it) },
                        onUpdateAllSubscriptions = { viewModel.updateAllSubscriptions() },
                        onDeleteSubscription = { viewModel.deleteSubscription(it) }
                    )
                }
                AppNavTab.ROUTING -> {
                    RoutingScreen(
                        proxyConfig = proxyConfig,
                        routingRules = routingRules,
                        onUpdateConfig = { viewModel.updateProxyConfig(it) },
                        onAddRule = { viewModel.addRoutingRule(it) },
                        onUpdateRule = { viewModel.updateRoutingRule(it) },
                        onDeleteRule = { viewModel.deleteRoutingRule(it) }
                    )
                }
                AppNavTab.LOGS -> {
                    LogsScreen(
                        logs = logs,
                        onClearLogs = { viewModel.clearLogs() }
                    )
                }
                AppNavTab.GUIDE -> {
                    PassportGuideScreen(proxyConfig = proxyConfig)
                }
                AppNavTab.DIAGNOSTICS -> {
                    DiagnosticsScreen(proxyConfig = proxyConfig)
                }
                AppNavTab.CONFIG_PREVIEW -> {
                    val active = servers.find { it.id == connectionState.activeServerId || it.isActive } ?: servers.firstOrNull()
                    ConfigPreviewScreen(
                        activeServer = active,
                        proxyConfig = proxyConfig,
                        customRules = routingRules
                    )
                }
                AppNavTab.SETTINGS -> {
                    SettingsScreen(
                        proxyConfig = proxyConfig,
                        onUpdateConfig = { viewModel.updateProxyConfig(it) },
                        onExportBackup = { viewModel.exportBackup() },
                        onImportBackup = { viewModel.importBackup(it) }
                    )
                }
            }
        }
    }
}

data class NavItem(
    val tab: AppNavTab,
    val label: String,
    val icon: ImageVector
)

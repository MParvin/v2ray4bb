package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.PacScriptBuilder
import com.example.model.ProxyConfig
import com.example.ui.theme.ColorConnectedGreen
import com.example.ui.theme.ColorProtocolVmess

@Composable
fun PassportGuideScreen(
    proxyConfig: ProxyConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val pacScript = PacScriptBuilder.generatePac(proxyConfig.socksPort, proxyConfig.httpPort)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Text(
            text = "BlackBerry Passport Proxy Guide",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = "Configure BB10 OS, Native Browser & Android runtime to route via V2Ray",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // 1. BB10 Wi-Fi & System Proxy
            item {
                GuideCard(
                    icon = Icons.Default.Wifi,
                    title = "1. BlackBerry 10 System Proxy (Wi-Fi)",
                    instructions = listOf(
                        "Open BB10 Settings → Network and Connections → Wi-Fi",
                        "Tap and hold your active connected Wi-Fi network → Edit",
                        "Scroll down to 'Use a proxy server' and toggle ON",
                        "Proxy server address: 127.0.0.1",
                        "Proxy port: ${proxyConfig.httpPort} (HTTP) or ${proxyConfig.socksPort} (SOCKS5)",
                        "Tap Save. Native BB10 apps and Browser will route via V2Ray Passport."
                    )
                )
            }

            // 2. BlackBerry Native Browser Proxy / PAC
            item {
                GuideCard(
                    icon = Icons.Default.Language,
                    title = "2. BB10 Native Web Browser PAC",
                    instructions = listOf(
                        "The built-in PAC script routes China/LAN traffic direct and proxies foreign sites.",
                        "PAC String: SOCKS5 127.0.0.1:${proxyConfig.socksPort}; PROXY 127.0.0.1:${proxyConfig.httpPort}; DIRECT",
                        "You can copy the PAC script below to clipboard or save as proxy.pac on device."
                    ),
                    extraContent = {
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(pacScript))
                                Toast.makeText(context, "PAC script copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy PAC Script to Clipboard", fontSize = 11.sp)
                        }
                    }
                )
            }

            // 3. Android Runtime & SOCKS5
            item {
                GuideCard(
                    icon = Icons.Default.Router,
                    title = "3. SOCKS5 / HTTP Inbound Mapping",
                    instructions = listOf(
                        "Local SOCKS5 Inbound: 127.0.0.1:${proxyConfig.socksPort}",
                        "Local HTTP Inbound: 127.0.0.1:${proxyConfig.httpPort}",
                        "Android apps running inside BB10 runtime can connect directly to 127.0.0.1:${proxyConfig.socksPort} or 127.0.0.1:${proxyConfig.httpPort}."
                    )
                )
            }

            // 4. Physical Keyboard Shortcuts (Passport Feature)
            item {
                GuideCard(
                    icon = Icons.Default.Keyboard,
                    title = "4. Physical Keyboard Shortcuts (1440x1440)",
                    instructions = listOf(
                        "[C] : Connect / Disconnect proxy toggle",
                        "[A] : Open Add Proxy Node modal",
                        "[T] : Run Latency Ping test on all servers",
                        "[R] : Update all subscriptions",
                        "[L] : View real-time Core Logs terminal",
                        "[S] : Open Settings & Backup",
                        "[D] : Open Diagnostics & System status",
                        "[Space] : Page down scroll in server list"
                    )
                )
            }
        }
    }
}

@Composable
fun GuideCard(
    icon: ImageVector,
    title: String,
    instructions: List<String>,
    extraContent: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            instructions.forEach { step ->
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "• ",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            extraContent?.invoke()
        }
    }
}


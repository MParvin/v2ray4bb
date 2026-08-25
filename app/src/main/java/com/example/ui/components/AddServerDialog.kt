package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.config.UriParser
import com.example.model.ProxyProtocol
import com.example.model.ServerEntity
import com.example.model.TransportNetwork

@Composable
fun AddServerDialog(
    initialServer: ServerEntity? = null,
    onDismiss: () -> Unit,
    onSave: (ServerEntity) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var selectedProtocol by remember {
        mutableStateOf(initialServer?.protocol ?: ProxyProtocol.VMESS)
    }
    var remarks by remember { mutableStateOf(initialServer?.remarks ?: "") }
    var address by remember { mutableStateOf(initialServer?.address ?: "") }
    var portStr by remember { mutableStateOf((initialServer?.port ?: 443).toString()) }
    var userId by remember { mutableStateOf(initialServer?.userId ?: "") }
    var alterIdStr by remember { mutableStateOf((initialServer?.alterId ?: 0).toString()) }
    var security by remember { mutableStateOf(initialServer?.security ?: "auto") }
    var selectedNetwork by remember {
        mutableStateOf(initialServer?.network ?: TransportNetwork.TCP)
    }
    var path by remember { mutableStateOf(initialServer?.path ?: "") }
    var host by remember { mutableStateOf(initialServer?.host ?: "") }
    var serviceName by remember { mutableStateOf(initialServer?.serviceName ?: "") }
    var tlsEnabled by remember { mutableStateOf(initialServer?.tlsEnabled ?: true) }
    var tlsSni by remember { mutableStateOf(initialServer?.tlsSni ?: "") }
    var tlsAllowInsecure by remember { mutableStateOf(initialServer?.tlsAllowInsecure ?: false) }

    var importUriText by remember { mutableStateOf("") }

    val protocols = listOf(
        ProxyProtocol.VMESS,
        ProxyProtocol.VLESS,
        ProxyProtocol.TROJAN,
        ProxyProtocol.SHADOWSOCKS,
        ProxyProtocol.SOCKS
    )

    val networks = listOf(
        TransportNetwork.TCP,
        TransportNetwork.WS,
        TransportNetwork.GRPC,
        TransportNetwork.H2,
        TransportNetwork.QUIC,
        TransportNetwork.MKCP
    )

    fun applyParsedServer(parsed: ServerEntity) {
        selectedProtocol = parsed.protocol
        remarks = parsed.remarks
        address = parsed.address
        portStr = parsed.port.toString()
        userId = parsed.userId
        alterIdStr = parsed.alterId.toString()
        security = parsed.security
        selectedNetwork = parsed.network
        path = parsed.path
        host = parsed.host
        serviceName = parsed.serviceName
        tlsEnabled = parsed.tlsEnabled
        tlsSni = parsed.tlsSni
        tlsAllowInsecure = parsed.tlsAllowInsecure
        Toast.makeText(context, "Config imported: ${parsed.remarks}", Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialServer == null) "Add Proxy Node" else "Edit Proxy Node",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Quick Paste URI Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = importUriText,
                        onValueChange = { importUriText = it },
                        label = { Text("Paste URI (vmess, vless, etc.)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val uriToParse = if (importUriText.isNotEmpty()) {
                                importUriText
                            } else {
                                clipboardManager.getText()?.text ?: ""
                            }
                            val parsed = UriParser.parse(uriToParse)
                            if (parsed != null) {
                                applyParsedServer(parsed)
                                importUriText = ""
                            } else {
                                Toast.makeText(context, "Invalid or unsupported URI format", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(Icons.Default.Assignment, contentDescription = "Paste")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Protocol Selector Tabs
                ScrollableTabRow(
                    selectedTabIndex = protocols.indexOf(selectedProtocol),
                    edgePadding = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    protocols.forEachIndexed { index, proto ->
                        Tab(
                            selected = selectedProtocol == proto,
                            onClick = { selectedProtocol = proto },
                            text = { Text(proto.name) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Fields: Remarks
                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks / Node Name") },
                    placeholder = { Text("e.g., Tokyo High-Speed 01") },
                    modifier = Modifier.fillMaxWidth().testTag("input_remarks"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Server Address & Port Row
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Server Address / IP") },
                        placeholder = { Text("node.example.com") },
                        modifier = Modifier.weight(0.68f).testTag("input_address"),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(
                        value = portStr,
                        onValueChange = { portStr = it },
                        label = { Text("Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.32f).testTag("input_port"),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // User ID / Password Field based on Protocol
                when (selectedProtocol) {
                    ProxyProtocol.VMESS, ProxyProtocol.VLESS -> {
                        OutlinedTextField(
                            value = userId,
                            onValueChange = { userId = it },
                            label = { Text("User ID (UUID)") },
                            placeholder = { Text("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx") },
                            modifier = Modifier.fillMaxWidth().testTag("input_uuid"),
                            singleLine = true
                        )
                        if (selectedProtocol == ProxyProtocol.VMESS) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = alterIdStr,
                                onValueChange = { alterIdStr = it },
                                label = { Text("AlterId") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                    }
                    ProxyProtocol.TROJAN -> {
                        OutlinedTextField(
                            value = userId,
                            onValueChange = { userId = it },
                            label = { Text("Trojan Password") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    ProxyProtocol.SHADOWSOCKS -> {
                        OutlinedTextField(
                            value = userId,
                            onValueChange = { userId = it },
                            label = { Text("Method & Password (method:pass)") },
                            placeholder = { Text("aes-256-gcm:myPassword") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    ProxyProtocol.SOCKS -> {
                        OutlinedTextField(
                            value = userId,
                            onValueChange = { userId = it },
                            label = { Text("Credentials (user:pass or empty)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Transport Network Selection
                Text(
                    text = "Transport Protocol",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    networks.take(3).forEach { net ->
                        FilterChip(
                            selected = selectedNetwork == net,
                            onClick = { selectedNetwork = net },
                            label = { Text(net.name) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    networks.drop(3).forEach { net ->
                        FilterChip(
                            selected = selectedNetwork == net,
                            onClick = { selectedNetwork = net },
                            label = { Text(net.name) }
                        )
                    }
                }

                // Transport Specific Fields
                if (selectedNetwork == TransportNetwork.WS || selectedNetwork == TransportNetwork.H2) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = path,
                        onValueChange = { path = it },
                        label = { Text("Path") },
                        placeholder = { Text("/v2ray-ws") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Host Header") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                if (selectedNetwork == TransportNetwork.GRPC) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = serviceName,
                        onValueChange = { serviceName = it },
                        label = { Text("gRPC Service Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // TLS Switch & SNI
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Enable TLS / Security",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Switch(
                        checked = tlsEnabled,
                        onCheckedChange = { tlsEnabled = it }
                    )
                }

                if (tlsEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = tlsSni,
                        onValueChange = { tlsSni = it },
                        label = { Text("SNI (Server Name Indication)") },
                        placeholder = { Text("example.com") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Allow Insecure Certs",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(
                            checked = tlsAllowInsecure,
                            onCheckedChange = { tlsAllowInsecure = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (remarks.isBlank() || address.isBlank()) {
                        Toast.makeText(context, "Please fill remarks and address", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val port = portStr.toIntOrNull() ?: 443
                    val alterId = alterIdStr.toIntOrNull() ?: 0

                    val server = ServerEntity(
                        id = initialServer?.id ?: 0L,
                        remarks = remarks.trim(),
                        protocol = selectedProtocol,
                        address = address.trim(),
                        port = port,
                        userId = userId.trim(),
                        alterId = alterId,
                        security = security.trim(),
                        network = selectedNetwork,
                        path = path.trim(),
                        host = host.trim(),
                        serviceName = serviceName.trim(),
                        tlsEnabled = tlsEnabled,
                        tlsSni = tlsSni.trim(),
                        tlsAllowInsecure = tlsAllowInsecure,
                        subscriptionId = initialServer?.subscriptionId,
                        latency = initialServer?.latency ?: -1L,
                        isActive = initialServer?.isActive ?: false,
                        sortOrder = initialServer?.sortOrder ?: 0
                    )
                    onSave(server)
                },
                modifier = Modifier.testTag("save_server_button")
            ) {
                Text("Save Server")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

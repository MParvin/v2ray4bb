package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.config.UriParser
import com.example.model.ConnectionState
import com.example.model.ProxyProtocol
import com.example.model.ServerEntity
import com.example.ui.components.AddServerDialog
import com.example.ui.components.QrCodeDialog
import com.example.ui.components.ServerItemCard
import com.example.ui.components.StatusHeader

enum class ServerSortOption {
    DEFAULT,
    LATENCY,
    NAME,
    PROTOCOL
}

@Composable
fun MainScreen(
    connectionState: ConnectionState,
    servers: List<ServerEntity>,
    isTestingLatency: Boolean,
    onToggleConnect: () -> Unit,
    onSelectServer: (ServerEntity) -> Unit,
    onSaveServer: (ServerEntity) -> Unit,
    onDeleteServer: (ServerEntity) -> Unit,
    onTestLatency: (ServerEntity) -> Unit,
    onTestAllLatency: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedProtocolFilter by remember { mutableStateOf<ProxyProtocol?>(null) }
    var sortOption by remember { mutableStateOf(ServerSortOption.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }

    var editingServer by remember { mutableStateOf<ServerEntity?>(null) }
    var isAddingServer by remember { mutableStateOf(false) }
    var qrShareServer by remember { mutableStateOf<ServerEntity?>(null) }

    // Filter & Sort servers
    val filteredServers = remember(servers, searchQuery, selectedProtocolFilter, sortOption) {
        var list = servers.filter { server ->
            val matchesQuery = searchQuery.isBlank() ||
                    server.remarks.contains(searchQuery, ignoreCase = true) ||
                    server.address.contains(searchQuery, ignoreCase = true)
            val matchesProto = selectedProtocolFilter == null || server.protocol == selectedProtocolFilter
            matchesQuery && matchesProto
        }
        list = when (sortOption) {
            ServerSortOption.LATENCY -> list.sortedBy { if (it.latency <= 0) 99999L else it.latency }
            ServerSortOption.NAME -> list.sortedBy { it.remarks.lowercase() }
            ServerSortOption.PROTOCOL -> list.sortedBy { it.protocol.name }
            ServerSortOption.DEFAULT -> list.sortedBy { it.sortOrder }
        }
        list
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Status & Connection Header Card
        StatusHeader(
            connectionState = connectionState,
            onToggleConnect = onToggleConnect
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Action Toolbar (Add, Test All Latency, Paste URI, Sort)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { isAddingServer = true },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("add_server_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Node", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add (A)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val text = clipboardManager.getText()?.text ?: ""
                        val parsed = UriParser.parse(text)
                        if (parsed != null) {
                            onSaveServer(parsed)
                            Toast.makeText(context, "Node imported: ${parsed.remarks}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Clipboard does not contain valid V2Ray URI", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Assignment, contentDescription = "Paste", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Paste URI", fontSize = 12.sp)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // Ping All Button
                OutlinedButton(
                    onClick = onTestAllLatency,
                    enabled = !isTestingLatency,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("ping_all_button")
                ) {
                    if (isTestingLatency) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Speed, contentDescription = "Ping", modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ping (T)", fontSize = 12.sp)
                }

                // Sort Dropdown
                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = "Sort")
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Default Order") },
                            onClick = { sortOption = ServerSortOption.DEFAULT; showSortMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort by Latency") },
                            onClick = { sortOption = ServerSortOption.LATENCY; showSortMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort by Name") },
                            onClick = { sortOption = ServerSortOption.NAME; showSortMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort by Protocol") },
                            onClick = { sortOption = ServerSortOption.PROTOCOL; showSortMenu = false }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Search & Protocol Filter Chips Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search nodes (${servers.size})...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Protocol Filter Chips Horizontal Scroll
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedProtocolFilter == null,
                    onClick = { selectedProtocolFilter = null },
                    label = { Text("All (${servers.size})", fontSize = 11.sp) }
                )
            }
            items(ProxyProtocol.values()) { proto ->
                val count = servers.count { it.protocol == proto }
                FilterChip(
                    selected = selectedProtocolFilter == proto,
                    onClick = {
                        selectedProtocolFilter = if (selectedProtocolFilter == proto) null else proto
                    },
                    label = { Text("${proto.name} ($count)", fontSize = 11.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Server Nodes List
        if (filteredServers.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (searchQuery.isNotEmpty()) "No matching nodes found" else "No proxy nodes configured",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap [+ Add] or paste a subscription URI to get started.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("server_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filteredServers, key = { it.id }) { server ->
                    val isSelected = server.id == connectionState.activeServerId || server.isActive
                    ServerItemCard(
                        server = server,
                        isSelected = isSelected,
                        onSelect = { onSelectServer(server) },
                        onPing = { onTestLatency(server) },
                        onEdit = { editingServer = server },
                        onShareQr = { qrShareServer = server },
                        onCopyUri = {
                            val uri = UriParser.toUri(server)
                            clipboardManager.setText(AnnotatedString(uri))
                            Toast.makeText(context, "Node URI copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        onDelete = { onDeleteServer(server) }
                    )
                }
            }
        }
    }

    // Dialog: Add Server
    if (isAddingServer) {
        AddServerDialog(
            initialServer = null,
            onDismiss = { isAddingServer = false },
            onSave = { newServer ->
                onSaveServer(newServer)
                isAddingServer = false
            }
        )
    }

    // Dialog: Edit Server
    editingServer?.let { serverToEdit ->
        AddServerDialog(
            initialServer = serverToEdit,
            onDismiss = { editingServer = null },
            onSave = { updated ->
                onSaveServer(updated)
                editingServer = null
            }
        )
    }

    // Dialog: Share QR Code
    qrShareServer?.let { server ->
        QrCodeDialog(
            server = server,
            onDismiss = { qrShareServer = null }
        )
    }
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ProxyConfig
import com.example.model.RoutingPreset
import com.example.model.RoutingRuleEntity
import com.example.model.RuleAction
import com.example.model.RuleType
import com.example.ui.theme.ColorConnectedGreen
import com.example.ui.theme.ColorErrorRed

@Composable
fun RoutingScreen(
    proxyConfig: ProxyConfig,
    routingRules: List<RoutingRuleEntity>,
    onUpdateConfig: (ProxyConfig) -> Unit,
    onAddRule: (RoutingRuleEntity) -> Unit,
    onUpdateRule: (RoutingRuleEntity) -> Unit,
    onDeleteRule: (RoutingRuleEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddRuleDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Text(
            text = "Traffic Routing & Rules",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = "Configure how network traffic and domains are routed through the proxy",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Preset Mode Selection Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Routing Preset",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PresetOption(
                        title = "Bypass LAN & China (Recommended)",
                        description = "Direct LAN & CN domains/IPs, proxy rest",
                        selected = proxyConfig.routingPreset == RoutingPreset.BYPASS_LAN_CN,
                        onSelect = { onUpdateConfig(proxyConfig.copy(routingPreset = RoutingPreset.BYPASS_LAN_CN)) }
                    )
                    PresetOption(
                        title = "Bypass LAN Only",
                        description = "Direct private local IPs, proxy all public traffic",
                        selected = proxyConfig.routingPreset == RoutingPreset.BYPASS_LAN,
                        onSelect = { onUpdateConfig(proxyConfig.copy(routingPreset = RoutingPreset.BYPASS_LAN)) }
                    )
                    PresetOption(
                        title = "Global Proxy",
                        description = "Route all network connections through the proxy",
                        selected = proxyConfig.routingPreset == RoutingPreset.GLOBAL,
                        onSelect = { onUpdateConfig(proxyConfig.copy(routingPreset = RoutingPreset.GLOBAL)) }
                    )
                    PresetOption(
                        title = "Custom Routing Rules",
                        description = "Use custom user-defined domain & IP matcher list below",
                        selected = proxyConfig.routingPreset == RoutingPreset.CUSTOM,
                        onSelect = { onUpdateConfig(proxyConfig.copy(routingPreset = RoutingPreset.CUSTOM)) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Custom Rules Header & List
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Rule List (${routingRules.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Button(
                onClick = { showAddRuleDialog = true },
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Rule", fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(routingRules, key = { it.id }) { rule ->
                RoutingRuleCard(
                    rule = rule,
                    onToggleEnabled = { enabled ->
                        onUpdateRule(rule.copy(enabled = enabled))
                    },
                    onDelete = { onDeleteRule(rule) }
                )
            }
        }
    }

    if (showAddRuleDialog) {
        var ruleType by remember { mutableStateOf(RuleType.DOMAIN) }
        var ruleValue by remember { mutableStateOf("") }
        var ruleAction by remember { mutableStateOf(RuleAction.DIRECT) }

        AlertDialog(
            onDismissRequest = { showAddRuleDialog = false },
            title = { Text("Add Routing Rule") },
            text = {
                Column {
                    Text("Matcher Type", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RuleType.values().forEach { t ->
                            FilterChip(
                                selected = ruleType == t,
                                onClick = { ruleType = t },
                                label = { Text(t.name, fontSize = 10.sp) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = ruleValue,
                        onValueChange = { ruleValue = it },
                        label = { Text("Value / Pattern") },
                        placeholder = {
                            Text(
                                when (ruleType) {
                                    RuleType.DOMAIN -> "domain:google.com or full:example.com"
                                    RuleType.IP -> "192.168.0.0/16 or 8.8.8.8"
                                    RuleType.GEOIP -> "cn, private, us"
                                    RuleType.GEOSITE -> "google, cn, category-ads-all"
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Action Target", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RuleAction.values().forEach { act ->
                            FilterChip(
                                selected = ruleAction == act,
                                onClick = { ruleAction = act },
                                label = { Text(act.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (ruleValue.isNotBlank()) {
                            onAddRule(
                                RoutingRuleEntity(
                                    ruleType = ruleType,
                                    ruleValue = ruleValue.trim(),
                                    action = ruleAction,
                                    enabled = true
                                )
                            )
                            showAddRuleDialog = false
                        }
                    }
                ) {
                    Text("Save Rule")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddRuleDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun PresetOption(
    title: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.AltRoute,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun RoutingRuleCard(
    rule: RoutingRuleEntity,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val actionColor = when (rule.action) {
        RuleAction.PROXY -> MaterialTheme.colorScheme.primary
        RuleAction.DIRECT -> ColorConnectedGreen
        RuleAction.BLOCK -> ColorErrorRed
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = rule.ruleType.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = rule.ruleValue,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = actionColor.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = rule.action.name,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = actionColor
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.size(36.dp)
            )

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Rule",
                    tint = ColorErrorRed,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

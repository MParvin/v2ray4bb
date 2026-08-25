package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.ConnectionState
import com.example.model.LogEntry
import com.example.model.ProxyConfig
import com.example.model.RoutingRuleEntity
import com.example.model.ServerEntity
import com.example.model.SubscriptionEntity
import com.example.repository.V2RayRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

enum class AppNavTab {
    SERVERS,
    SUBSCRIPTIONS,
    ROUTING,
    LOGS,
    GUIDE,
    DIAGNOSTICS,
    CONFIG_PREVIEW,
    SETTINGS
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = V2RayRepository(
        context = application.applicationContext,
        scope = viewModelScope
    )

    val servers: StateFlow<List<ServerEntity>> = repository.allServers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<SubscriptionEntity>> = repository.allSubscriptions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routingRules: StateFlow<List<RoutingRuleEntity>> = repository.allRoutingRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val connectionState: StateFlow<ConnectionState> = repository.connectionState
    val proxyConfig: StateFlow<ProxyConfig> = repository.proxyConfig
    val logs: StateFlow<List<LogEntry>> = repository.logs
    val isTestingLatency: StateFlow<Boolean> = repository.isTestingLatency
    val isUpdatingSubscription: StateFlow<Boolean> = repository.isUpdatingSubscription

    fun toggleConnect() {
        repository.toggleConnect()
    }

    fun selectServer(server: ServerEntity) {
        repository.setActiveServer(server)
    }

    fun saveServer(server: ServerEntity) {
        repository.saveServer(server)
    }

    fun deleteServer(server: ServerEntity) {
        repository.deleteServer(server)
    }

    fun testLatency(server: ServerEntity) {
        repository.testLatency(server)
    }

    fun testAllLatency() {
        repository.testAllLatency()
    }

    fun addSubscription(name: String, url: String, autoUpdate: Boolean) {
        repository.addSubscription(name, url, autoUpdate)
    }

    fun updateSubscription(id: Long) {
        repository.updateSubscription(id)
    }

    fun updateAllSubscriptions() {
        repository.updateAllSubscriptions()
    }

    fun deleteSubscription(sub: SubscriptionEntity) {
        repository.deleteSubscription(sub)
    }

    fun addRoutingRule(rule: RoutingRuleEntity) {
        repository.addRoutingRule(rule)
    }

    fun updateRoutingRule(rule: RoutingRuleEntity) {
        repository.updateRoutingRule(rule)
    }

    fun deleteRoutingRule(rule: RoutingRuleEntity) {
        repository.deleteRoutingRule(rule)
    }

    fun updateProxyConfig(config: ProxyConfig) {
        repository.updateProxyConfig(config)
    }

    fun clearLogs() {
        repository.clearLogs()
    }

    suspend fun exportBackup(): String {
        return repository.exportBackupJson()
    }

    suspend fun importBackup(json: String): Boolean {
        return repository.importBackupJson(json)
    }
}

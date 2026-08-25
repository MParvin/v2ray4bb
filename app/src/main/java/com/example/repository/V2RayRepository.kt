package com.example.repository

import android.content.Context
import com.example.core.V2RayCoreManager
import com.example.database.AppDatabase
import com.example.model.ConnectionState
import com.example.model.LogEntry
import com.example.model.LogLevel
import com.example.model.ProxyConfig
import com.example.model.ProxyProtocol
import com.example.model.RoutingPreset
import com.example.model.RoutingRuleEntity
import com.example.model.RuleAction
import com.example.model.RuleType
import com.example.model.ServerEntity
import com.example.model.StatusState
import com.example.model.SubscriptionEntity
import com.example.model.TransportNetwork
import com.example.network.LatencyTester
import com.example.network.SubscriptionFetcher
import com.example.service.V2RayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

class V2RayRepository(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val database = AppDatabase.getDatabase(context, scope)
    private val serverDao = database.serverDao()
    private val subscriptionDao = database.subscriptionDao()
    private val routingDao = database.routingRuleDao()
    private val subscriptionFetcher = SubscriptionFetcher()

    val allServers: Flow<List<ServerEntity>> = serverDao.getAllServers()
    val allSubscriptions: Flow<List<SubscriptionEntity>> = subscriptionDao.getAllSubscriptions()
    val allRoutingRules: Flow<List<RoutingRuleEntity>> = routingDao.getAllRules()

    private val _connectionState = MutableStateFlow(ConnectionState())
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _proxyConfig = MutableStateFlow(ProxyConfig())
    val proxyConfig: StateFlow<ProxyConfig> = _proxyConfig.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    private val _isTestingLatency = MutableStateFlow(false)
    val isTestingLatency: StateFlow<Boolean> = _isTestingLatency.asStateFlow()

    private val _isUpdatingSubscription = MutableStateFlow(false)
    val isUpdatingSubscription: StateFlow<Boolean> = _isUpdatingSubscription.asStateFlow()

    private val uploadDeltaSec = AtomicLong(0L)
    private val downloadDeltaSec = AtomicLong(0L)
    private var tickerJob: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0

    private val coreManager = V2RayCoreManager(
        context = context,
        scope = scope,
        onLog = { level, msg -> addLog(level, msg) },
        onStatsUpdate = { upDelta, downDelta ->
            uploadDeltaSec.addAndGet(upDelta)
            downloadDeltaSec.addAndGet(downDelta)
            _connectionState.update { current ->
                current.copy(
                    totalUploadBytes = current.totalUploadBytes + upDelta,
                    totalDownloadBytes = current.totalDownloadBytes + downDelta
                )
            }
        },
        onCoreDied = { reason ->
            handleCoreDied(reason)
        }
    )

    init {
        addLog(LogLevel.INFO, "V2Ray Passport initialized for BlackBerry Passport (1440x1440).")
        coreManager.extractCoreIfNeeded()
    }

    fun addLog(level: LogLevel, message: String) {
        val entry = LogEntry(level = level, message = message)
        _logs.update { list ->
            val updated = list + entry
            if (updated.size > 500) updated.takeLast(400) else updated
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun updateProxyConfig(newConfig: ProxyConfig) {
        _proxyConfig.value = newConfig
        addLog(LogLevel.INFO, "Proxy settings updated (SOCKS5: ${newConfig.socksPort}, HTTP: ${newConfig.httpPort})")
    }

    fun toggleConnect() {
        if (_connectionState.value.status == StatusState.CONNECTED || _connectionState.value.status == StatusState.CONNECTING) {
            disconnect()
        } else {
            scope.launch {
                val active = serverDao.getActiveServer() ?: serverDao.getAllServers().firstOrNull()?.firstOrNull()
                if (active != null) {
                    connect(active)
                } else {
                    addLog(LogLevel.WARN, "Cannot connect: No proxy servers configured in database.")
                    _connectionState.update { it.copy(status = StatusState.ERROR, errorMessage = "No server configured") }
                }
            }
        }
    }

    fun connect(server: ServerEntity) {
        scope.launch {
            reconnectJob?.cancel()
            _connectionState.update {
                it.copy(
                    status = StatusState.CONNECTING,
                    activeServerId = server.id,
                    activeServerRemarks = server.remarks,
                    activeProtocol = server.protocol,
                    socksPort = _proxyConfig.value.socksPort,
                    httpPort = _proxyConfig.value.httpPort,
                    uptimeSeconds = 0L,
                    errorMessage = null
                )
            }
            serverDao.setActiveServer(server.id)

            val customRules = routingDao.getEnabledRules()
            val started = coreManager.startCore(server, _proxyConfig.value, customRules)

            if (started) {
                _connectionState.update {
                    it.copy(
                        status = StatusState.CONNECTED,
                        activeServerRemarks = server.remarks,
                        activeProtocol = server.protocol,
                        errorMessage = null
                    )
                }
                reconnectAttempts = 0
                startStatsTicker(server.remarks)
                V2RayService.start(context, server.remarks, "SOCKS5: ${_proxyConfig.value.socksPort} | HTTP: ${_proxyConfig.value.httpPort}")
            } else {
                _connectionState.update {
                    it.copy(
                        status = StatusState.ERROR,
                        errorMessage = "Failed to launch proxy core"
                    )
                }
            }
        }
    }

    fun disconnect() {
        tickerJob?.cancel()
        tickerJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        coreManager.stopCore()
        V2RayService.stop(context)

        _connectionState.update {
            it.copy(
                status = StatusState.DISCONNECTED,
                uploadSpeedBytesPerSec = 0L,
                downloadSpeedBytesPerSec = 0L,
                uptimeSeconds = 0L,
                errorMessage = null
            )
        }
    }

    private fun handleCoreDied(reason: String) {
        tickerJob?.cancel()
        V2RayService.stop(context)

        if (_proxyConfig.value.autoReconnectOnDrop && reconnectAttempts < _proxyConfig.value.maxReconnectRetries) {
            reconnectAttempts++
            _connectionState.update {
                it.copy(
                    status = StatusState.RECONNECTING,
                    errorMessage = "Disconnected ($reason). Reconnecting #$reconnectAttempts..."
                )
            }
            reconnectJob = scope.launch {
                delay(_proxyConfig.value.retryIntervalSeconds * 1000L)
                val active = serverDao.getActiveServer()
                if (active != null) {
                    connect(active)
                }
            }
        } else {
            _connectionState.update {
                it.copy(
                    status = StatusState.ERROR,
                    errorMessage = "Proxy stopped: $reason"
                )
            }
        }
    }

    private fun startStatsTicker(serverRemarks: String) {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Default) {
            var uptime = 0L
            while (isActive && _connectionState.value.status == StatusState.CONNECTED) {
                delay(1000)
                uptime++
                val upSec = uploadDeltaSec.getAndSet(0L)
                val downSec = downloadDeltaSec.getAndSet(0L)

                _connectionState.update {
                    it.copy(
                        uptimeSeconds = uptime,
                        uploadSpeedBytesPerSec = upSec,
                        downloadSpeedBytesPerSec = downSec
                    )
                }
            }
        }
    }

    fun setActiveServer(server: ServerEntity) {
        scope.launch {
            serverDao.setActiveServer(server.id)
            if (_connectionState.value.status == StatusState.CONNECTED) {
                connect(server)
            }
        }
    }

    fun saveServer(server: ServerEntity) {
        scope.launch {
            if (server.id == 0L) {
                serverDao.insertServer(server)
                addLog(LogLevel.INFO, "Added new server: ${server.remarks} (${server.protocol})")
            } else {
                serverDao.updateServer(server.copy(dateModified = System.currentTimeMillis()))
                addLog(LogLevel.INFO, "Updated server: ${server.remarks}")
            }
        }
    }

    fun deleteServer(server: ServerEntity) {
        scope.launch {
            serverDao.deleteServer(server)
            addLog(LogLevel.INFO, "Deleted server: ${server.remarks}")
            if (_connectionState.value.activeServerId == server.id) {
                disconnect()
            }
        }
    }

    fun testLatency(server: ServerEntity) {
        scope.launch {
            addLog(LogLevel.DEBUG, "Testing latency to ${server.remarks} (${server.address}:${server.port})...")
            val latency = LatencyTester.testServerLatency(server)
            serverDao.updateLatency(server.id, latency)
            if (latency > 0) {
                addLog(LogLevel.INFO, "Latency for ${server.remarks}: ${latency}ms")
            } else {
                addLog(LogLevel.WARN, "Latency test for ${server.remarks}: Timeout / Unreachable")
            }
        }
    }

    fun testAllLatency() {
        scope.launch {
            _isTestingLatency.value = true
            addLog(LogLevel.INFO, "Testing latency for all servers...")
            val servers = serverDao.getAllServers().firstOrNull() ?: emptyList()
            LatencyTester.testAllServers(servers) { id, latency ->
                serverDao.updateLatency(id, latency)
            }
            _isTestingLatency.value = false
            addLog(LogLevel.INFO, "Batch latency test completed.")
        }
    }

    fun addSubscription(name: String, url: String, autoUpdate: Boolean = false) {
        scope.launch {
            val sub = SubscriptionEntity(
                remarks = name,
                url = url,
                autoUpdate = autoUpdate,
                dateAdded = System.currentTimeMillis()
            )
            val subId = subscriptionDao.insertSubscription(sub)
            addLog(LogLevel.INFO, "Added subscription: $name ($url)")
            updateSubscription(subId)
        }
    }

    fun updateSubscription(subId: Long) {
        scope.launch {
            _isUpdatingSubscription.value = true
            val sub = subscriptionDao.getSubscriptionById(subId)
            if (sub == null) {
                _isUpdatingSubscription.value = false
                return@launch
            }
            addLog(LogLevel.INFO, "Fetching subscription '${sub.remarks}' from ${sub.url}...")
            val result = subscriptionFetcher.fetchSubscription(sub.url, sub.id, sub.remarks)
            result.onSuccess { servers ->
                serverDao.deleteServersBySubscriptionId(sub.id)
                serverDao.insertServers(servers)
                subscriptionDao.updateStats(sub.id, System.currentTimeMillis(), servers.size)
                addLog(LogLevel.INFO, "Subscription '${sub.remarks}' updated: ${servers.size} servers imported.")
            }.onFailure { err ->
                addLog(LogLevel.ERROR, "Failed to update subscription '${sub.remarks}': ${err.message}")
            }
            _isUpdatingSubscription.value = false
        }
    }

    fun updateAllSubscriptions() {
        scope.launch {
            _isUpdatingSubscription.value = true
            val subs = subscriptionDao.getAllSubscriptions().firstOrNull() ?: emptyList()
            for (sub in subs) {
                val result = subscriptionFetcher.fetchSubscription(sub.url, sub.id, sub.remarks)
                result.onSuccess { servers ->
                    serverDao.deleteServersBySubscriptionId(sub.id)
                    serverDao.insertServers(servers)
                    subscriptionDao.updateStats(sub.id, System.currentTimeMillis(), servers.size)
                    addLog(LogLevel.INFO, "Subscription '${sub.remarks}' updated (${servers.size} nodes).")
                }.onFailure { err ->
                    addLog(LogLevel.ERROR, "Error updating '${sub.remarks}': ${err.message}")
                }
            }
            _isUpdatingSubscription.value = false
        }
    }

    fun deleteSubscription(sub: SubscriptionEntity) {
        scope.launch {
            serverDao.deleteServersBySubscriptionId(sub.id)
            subscriptionDao.deleteSubscription(sub)
            addLog(LogLevel.INFO, "Deleted subscription: ${sub.remarks}")
        }
    }

    fun addRoutingRule(rule: RoutingRuleEntity) {
        scope.launch {
            routingDao.insertRule(rule)
            addLog(LogLevel.INFO, "Added routing rule: ${rule.ruleType} -> ${rule.ruleValue} [${rule.action}]")
        }
    }

    fun updateRoutingRule(rule: RoutingRuleEntity) {
        scope.launch {
            routingDao.updateRule(rule)
        }
    }

    fun deleteRoutingRule(rule: RoutingRuleEntity) {
        scope.launch {
            routingDao.deleteRule(rule)
        }
    }

    suspend fun exportBackupJson(): String {
        val root = JSONObject()
        val servers = serverDao.getAllServers().firstOrNull() ?: emptyList()
        val subs = subscriptionDao.getAllSubscriptions().firstOrNull() ?: emptyList()
        val rules = routingDao.getAllRules().firstOrNull() ?: emptyList()

        val serversArray = JSONArray()
        for (s in servers) {
            val obj = JSONObject().apply {
                put("remarks", s.remarks)
                put("protocol", s.protocol.name)
                put("address", s.address)
                put("port", s.port)
                put("userId", s.userId)
                put("alterId", s.alterId)
                put("security", s.security)
                put("network", s.network.name)
                put("path", s.path)
                put("host", s.host)
                put("serviceName", s.serviceName)
                put("tlsEnabled", s.tlsEnabled)
                put("tlsSni", s.tlsSni)
                put("tlsAllowInsecure", s.tlsAllowInsecure)
                put("rawUri", s.rawUri)
            }
            serversArray.put(obj)
        }
        root.put("servers", serversArray)

        val subsArray = JSONArray()
        for (sub in subs) {
            val obj = JSONObject().apply {
                put("remarks", sub.remarks)
                put("url", sub.url)
                put("autoUpdate", sub.autoUpdate)
            }
            subsArray.put(obj)
        }
        root.put("subscriptions", subsArray)

        val rulesArray = JSONArray()
        for (r in rules) {
            val obj = JSONObject().apply {
                put("ruleType", r.ruleType.name)
                put("ruleValue", r.ruleValue)
                put("action", r.action.name)
                put("enabled", r.enabled)
            }
            rulesArray.put(obj)
        }
        root.put("routingRules", rulesArray)

        val configObj = JSONObject().apply {
            put("socksPort", _proxyConfig.value.socksPort)
            put("httpPort", _proxyConfig.value.httpPort)
            put("enableHttp", _proxyConfig.value.enableHttp)
            put("enableUdp", _proxyConfig.value.enableUdp)
            put("dnsServers", _proxyConfig.value.dnsServers)
            put("routingPreset", _proxyConfig.value.routingPreset.name)
        }
        root.put("proxyConfig", configObj)

        return root.toString(2)
    }

    suspend fun importBackupJson(jsonStr: String): Boolean {
        return try {
            val root = JSONObject(jsonStr)
            if (root.has("servers")) {
                val sArray = root.getJSONArray("servers")
                val importedServers = mutableListOf<ServerEntity>()
                for (i in 0 until sArray.length()) {
                    val obj = sArray.getJSONObject(i)
                    val s = ServerEntity(
                        remarks = obj.optString("remarks", "Imported Node"),
                        protocol = ProxyProtocol.valueOf(obj.optString("protocol", "VMESS")),
                        address = obj.optString("address", ""),
                        port = obj.optInt("port", 443),
                        userId = obj.optString("userId", ""),
                        alterId = obj.optInt("alterId", 0),
                        security = obj.optString("security", "auto"),
                        network = TransportNetwork.valueOf(obj.optString("network", "TCP")),
                        path = obj.optString("path", ""),
                        host = obj.optString("host", ""),
                        serviceName = obj.optString("serviceName", ""),
                        tlsEnabled = obj.optBoolean("tlsEnabled", false),
                        tlsSni = obj.optString("tlsSni", ""),
                        tlsAllowInsecure = obj.optBoolean("tlsAllowInsecure", false),
                        rawUri = obj.optString("rawUri", "")
                    )
                    importedServers.add(s)
                }
                serverDao.insertServers(importedServers)
                addLog(LogLevel.INFO, "Imported ${importedServers.size} servers from backup JSON.")
            }
            true
        } catch (e: Exception) {
            addLog(LogLevel.ERROR, "Backup import failed: ${e.message}")
            false
        }
    }
}

package com.example.model

data class ProxyConfig(
    val socksPort: Int = 10808,
    val httpPort: Int = 10809,
    val enableHttp: Boolean = true,
    val enableUdp: Boolean = true,
    val dnsServers: String = "8.8.8.8, 1.1.1.1, 223.5.5.5",
    val enableMux: Boolean = false,
    val muxConcurrency: Int = 8,
    val logLevel: String = "warning",
    val routingPreset: RoutingPreset = RoutingPreset.BYPASS_LAN_CN,
    val autoConnectOnLaunch: Boolean = false,
    val autoReconnectOnDrop: Boolean = true,
    val maxReconnectRetries: Int = 3,
    val retryIntervalSeconds: Int = 5,
    val allowLanAccess: Boolean = false,
    val customPacScript: String = ""
)

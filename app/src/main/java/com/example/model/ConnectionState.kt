package com.example.model

enum class StatusState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR
}

data class ConnectionState(
    val status: StatusState = StatusState.DISCONNECTED,
    val activeServerId: Long? = null,
    val activeServerRemarks: String = "None Selected",
    val activeProtocol: ProxyProtocol? = null,
    val socksPort: Int = 10808,
    val httpPort: Int = 10809,
    val uptimeSeconds: Long = 0L,
    val uploadSpeedBytesPerSec: Long = 0L,
    val downloadSpeedBytesPerSec: Long = 0L,
    val totalUploadBytes: Long = 0L,
    val totalDownloadBytes: Long = 0L,
    val errorMessage: String? = null
)

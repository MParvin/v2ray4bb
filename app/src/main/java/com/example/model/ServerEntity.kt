package com.example.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ProxyProtocol {
    VMESS,
    VLESS,
    TROJAN,
    SHADOWSOCKS,
    SOCKS
}

enum class TransportNetwork {
    TCP,
    WS,
    GRPC,
    H2,
    QUIC,
    MKCP
}

@Entity(
    tableName = "servers",
    foreignKeys = [
        ForeignKey(
            entity = SubscriptionEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscriptionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["subscriptionId"])]
)
data class ServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remarks: String,
    val protocol: ProxyProtocol,
    val address: String,
    val port: Int,
    val userId: String = "", // UUID for VMess/VLESS, Password for Trojan/Shadowsocks
    val alterId: Int = 0,    // VMess alterId
    val security: String = "auto", // auto, aes-128-gcm, chacha20-poly1305, none, zero
    val network: TransportNetwork = TransportNetwork.TCP,
    val path: String = "",         // ws path / h2 path
    val host: String = "",         // ws host / http header
    val serviceName: String = "",  // gRPC service name
    val tlsEnabled: Boolean = false,
    val tlsSni: String = "",
    val tlsAllowInsecure: Boolean = false,
    val subscriptionId: Long? = null,
    val latency: Long = -1L,        // -1 = untested, >0 = ms
    val isActive: Boolean = false,
    val sortOrder: Int = 0,
    val dateAdded: Long = System.currentTimeMillis(),
    val dateModified: Long = System.currentTimeMillis(),
    val rawUri: String = ""
)

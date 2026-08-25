package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.ProxyProtocol
import com.example.model.RoutingRuleEntity
import com.example.model.RuleAction
import com.example.model.RuleType
import com.example.model.ServerEntity
import com.example.model.SubscriptionEntity
import com.example.model.TransportNetwork
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ServerEntity::class,
        SubscriptionEntity::class,
        RoutingRuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun serverDao(): ServerDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun routingRuleDao(): RoutingRuleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "v2ray_passport_db"
                ).addCallback(DatabaseCallback(scope))
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback(
            private val scope: CoroutineScope
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateInitialData(database)
                    }
                }
            }

            private suspend fun populateInitialData(db: AppDatabase) {
                val serverDao = db.serverDao()
                val routingDao = db.routingRuleDao()

                // Default ready-to-test servers across multiple protocols
                val defaultServers = listOf(
                    ServerEntity(
                        remarks = "Tokyo-01 Fast VMess",
                        protocol = ProxyProtocol.VMESS,
                        address = "jp01.v2ray-node.net",
                        port = 443,
                        userId = "b831381d-6324-4d53-ad4f-8cda48b30811",
                        alterId = 0,
                        security = "auto",
                        network = TransportNetwork.WS,
                        path = "/v2ray-ws",
                        host = "jp01.v2ray-node.net",
                        tlsEnabled = true,
                        tlsSni = "jp01.v2ray-node.net",
                        isActive = true,
                        sortOrder = 0,
                        latency = 45L
                    ),
                    ServerEntity(
                        remarks = "Singapore-02 VLESS XTLS",
                        protocol = ProxyProtocol.VLESS,
                        address = "sg02.xray-edge.org",
                        port = 443,
                        userId = "a1e2c3d4-5678-90ab-cdef-1234567890ab",
                        security = "none",
                        network = TransportNetwork.GRPC,
                        serviceName = "xray-grpc",
                        tlsEnabled = true,
                        tlsSni = "sg02.xray-edge.org",
                        isActive = false,
                        sortOrder = 1,
                        latency = 68L
                    ),
                    ServerEntity(
                        remarks = "Frankfurt-03 Trojan TLS",
                        protocol = ProxyProtocol.TROJAN,
                        address = "de03.trojan-gateway.io",
                        port = 443,
                        userId = "Tr0janSecurePass99!",
                        security = "auto",
                        network = TransportNetwork.TCP,
                        tlsEnabled = true,
                        tlsSni = "de03.trojan-gateway.io",
                        isActive = false,
                        sortOrder = 2,
                        latency = 142L
                    ),
                    ServerEntity(
                        remarks = "US-West-04 Shadowsocks",
                        protocol = ProxyProtocol.SHADOWSOCKS,
                        address = "us04.ss-cluster.net",
                        port = 8388,
                        userId = "aes-256-gcm:SecretPasswd2026",
                        security = "aes-256-gcm",
                        network = TransportNetwork.TCP,
                        tlsEnabled = false,
                        isActive = false,
                        sortOrder = 3,
                        latency = 185L
                    ),
                    ServerEntity(
                        remarks = "Local SOCKS5 Test Proxy",
                        protocol = ProxyProtocol.SOCKS,
                        address = "127.0.0.1",
                        port = 1080,
                        userId = "",
                        security = "auto",
                        network = TransportNetwork.TCP,
                        tlsEnabled = false,
                        isActive = false,
                        sortOrder = 4,
                        latency = 5L
                    )
                )
                serverDao.insertServers(defaultServers)

                // Default Routing Rules
                val defaultRules = listOf(
                    RoutingRuleEntity(
                        ruleType = RuleType.GEOIP,
                        ruleValue = "private",
                        action = RuleAction.DIRECT,
                        enabled = true,
                        sortOrder = 0
                    ),
                    RoutingRuleEntity(
                        ruleType = RuleType.GEOSITE,
                        ruleValue = "category-ads-all",
                        action = RuleAction.BLOCK,
                        enabled = true,
                        sortOrder = 1
                    ),
                    RoutingRuleEntity(
                        ruleType = RuleType.GEOSITE,
                        ruleValue = "cn",
                        action = RuleAction.DIRECT,
                        enabled = true,
                        sortOrder = 2
                    ),
                    RoutingRuleEntity(
                        ruleType = RuleType.GEOIP,
                        ruleValue = "cn",
                        action = RuleAction.DIRECT,
                        enabled = true,
                        sortOrder = 3
                    ),
                    RoutingRuleEntity(
                        ruleType = RuleType.DOMAIN,
                        ruleValue = "domain:blackberry.com",
                        action = RuleAction.DIRECT,
                        enabled = true,
                        sortOrder = 4
                    )
                )
                routingDao.insertRules(defaultRules)
            }
        }
    }
}

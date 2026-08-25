package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class RuleType {
    DOMAIN,
    IP,
    GEOIP,
    GEOSITE
}

enum class RuleAction {
    PROXY,
    DIRECT,
    BLOCK
}

enum class RoutingPreset {
    GLOBAL,
    BYPASS_LAN,
    BYPASS_LAN_CN,
    CUSTOM
}

@Entity(tableName = "routing_rules")
data class RoutingRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleType: RuleType,
    val ruleValue: String,
    val action: RuleAction,
    val enabled: Boolean = true,
    val sortOrder: Int = 0
)

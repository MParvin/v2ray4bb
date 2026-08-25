package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remarks: String,
    val url: String,
    val lastUpdated: Long = 0L,
    val autoUpdate: Boolean = false,
    val dateAdded: Long = System.currentTimeMillis(),
    val serverCount: Int = 0
)

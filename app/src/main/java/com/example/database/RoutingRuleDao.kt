package com.example.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.model.RoutingRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutingRuleDao {
    @Query("SELECT * FROM routing_rules ORDER BY sortOrder ASC, id ASC")
    fun getAllRules(): Flow<List<RoutingRuleEntity>>

    @Query("SELECT * FROM routing_rules WHERE enabled = 1 ORDER BY sortOrder ASC, id ASC")
    suspend fun getEnabledRules(): List<RoutingRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: RoutingRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRules(rules: List<RoutingRuleEntity>): List<Long>

    @Update
    suspend fun updateRule(rule: RoutingRuleEntity)

    @Delete
    suspend fun deleteRule(rule: RoutingRuleEntity)

    @Query("DELETE FROM routing_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    @Query("DELETE FROM routing_rules")
    suspend fun clearAllRules()
}

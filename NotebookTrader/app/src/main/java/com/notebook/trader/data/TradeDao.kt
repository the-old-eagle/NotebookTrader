package com.notebook.trader.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TradeDao {
    @Query("SELECT * FROM trade_items ORDER BY id DESC")
    fun observeAll(): Flow<List<TradeItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TradeItem): Long

    @Update
    suspend fun update(item: TradeItem)

    @Delete
    suspend fun delete(item: TradeItem)

    @Query("DELETE FROM trade_items")
    suspend fun clear()

    @Query("SELECT * FROM trade_items WHERE dealMonth = :month ORDER BY id DESC")
    fun observeByMonth(month: String): Flow<List<TradeItem>>
}

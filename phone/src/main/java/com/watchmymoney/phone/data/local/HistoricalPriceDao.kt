package com.watchmymoney.phone.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface HistoricalPriceDao {
    @Query("SELECT * FROM historical_prices WHERE symbol = :symbol ORDER BY timestampSeconds ASC")
    suspend fun getClosesForSymbol(symbol: String): List<HistoricalPriceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(prices: List<HistoricalPriceEntity>)

    @Query("DELETE FROM historical_prices WHERE symbol = :symbol")
    suspend fun deleteForSymbol(symbol: String)

    @Transaction
    suspend fun replaceClosesForSymbol(symbol: String, prices: List<HistoricalPriceEntity>) {
        deleteForSymbol(symbol)
        insertAll(prices)
    }

    @Query("DELETE FROM historical_prices WHERE updatedAtMillis < :cutoffEpochMillis")
    suspend fun deleteOlderThan(cutoffEpochMillis: Long)
}

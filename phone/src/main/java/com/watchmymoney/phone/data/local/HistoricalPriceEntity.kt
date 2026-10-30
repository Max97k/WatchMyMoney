package com.watchmymoney.phone.data.local

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "historical_prices",
    primaryKeys = ["symbol", "timestampSeconds"],
    indices = [Index(value = ["symbol"])]
)
data class HistoricalPriceEntity(
    val symbol: String,
    val timestampSeconds: Long,
    val closePrice: Double,
    val updatedAtMillis: Long
)

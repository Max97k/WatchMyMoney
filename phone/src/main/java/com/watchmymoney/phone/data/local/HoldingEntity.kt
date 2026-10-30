package com.watchmymoney.phone.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "holdings",
    indices = [Index(value = ["symbol"], unique = true)]
)
data class HoldingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val symbol: String,
    val name: String,
    val shares: Double,
    val costBasis: Double,
    val currency: String,
    val createdAt: Long = System.currentTimeMillis()
)

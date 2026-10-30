package com.watchmymoney.phone.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FinnhubQuoteResponse(
    @SerialName("c") val currentPrice: Double = 0.0,
    @SerialName("d") val change: Double = 0.0,
    @SerialName("dp") val changePercent: Double = 0.0,
    @SerialName("h") val highPrice: Double = 0.0,
    @SerialName("l") val lowPrice: Double = 0.0,
    @SerialName("o") val openPrice: Double = 0.0,
    @SerialName("pc") val previousClosePrice: Double = 0.0,
    @SerialName("t") val timestamp: Long = 0L
)

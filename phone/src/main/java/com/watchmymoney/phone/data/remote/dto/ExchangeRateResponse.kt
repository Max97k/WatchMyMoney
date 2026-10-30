package com.watchmymoney.phone.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ExchangeRateResponse(
    val result: String = "",
    val base_code: String = "USD",
    val conversion_rates: Map<String, Double> = emptyMap()
)

package com.example.livewatchlist.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class CombinedStreamDto(
    val stream: String,
    val data: JsonObject,
)

@Serializable
data class TradeDto(
    @SerialName("s") val symbol: String,
    @SerialName("p") val price: String,
    @SerialName("T") val tradeTime: Long,
)

@Serializable
data class MiniTickerDto(
    @SerialName("s") val symbol: String,
    @SerialName("E") val eventTime: Long,
    @SerialName("c") val close: String,
    @SerialName("o") val open: String,
    @SerialName("h") val high: String,
    @SerialName("l") val low: String,
)

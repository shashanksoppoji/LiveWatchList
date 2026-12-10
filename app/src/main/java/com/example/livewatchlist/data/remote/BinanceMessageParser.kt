package com.example.livewatchlist.data.remote

import com.example.livewatchlist.data.remote.dto.CombinedStreamDto
import com.example.livewatchlist.data.remote.dto.MiniTickerDto
import com.example.livewatchlist.data.remote.dto.TradeDto
import com.example.livewatchlist.domain.model.MarketEvent
import kotlinx.serialization.json.Json
import javax.inject.Inject

class BinanceMessageParser @Inject constructor(
    private val json: Json,
) {
    fun parse(text: String): MarketEvent? = try {
        val envelope = json.decodeFromString(CombinedStreamDto.serializer(), text)
        when {
            envelope.stream.endsWith(BinanceEndpoints.TRADE_STREAM) -> {
                json.decodeFromJsonElement(TradeDto.serializer(), envelope.data).toDomain()
            }
            envelope.stream.endsWith(BinanceEndpoints.MINI_TICKER_STREAM) -> {
                json.decodeFromJsonElement(MiniTickerDto.serializer(), envelope.data).toDomain()
            }
            else -> null
        }
    } catch (_: IllegalArgumentException) {
        null
    }
}

internal fun TradeDto.toDomain() = MarketEvent.Trade(
    symbol = symbol,
    price = price.toDouble(),
    timestamp = tradeTime,
)

internal fun MiniTickerDto.toDomain() = MarketEvent.DailyStats(
    symbol = symbol,
    open = open.toDouble(),
    high = high.toDouble(),
    low = low.toDouble(),
    close = close.toDouble(),
    timestamp = eventTime,
)

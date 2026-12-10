package com.example.livewatchlist.data.remote

import com.example.livewatchlist.domain.model.TradingPair

object BinanceEndpoints {
    // Fallback host helps in regions where stream.binance.com is blocked.
    val HOSTS: List<String> = listOf(
        "wss://stream.binance.com:9443",
        "wss://data-stream.binance.vision",
    )

    const val TRADE_STREAM = "@trade"
    const val MINI_TICKER_STREAM = "@miniTicker"

    fun combinedStreamUrl(host: String, pairs: List<TradingPair>): String {
        val streams = pairs.flatMap { pair ->
            val name = pair.symbol.lowercase()
            listOf(name + TRADE_STREAM, name + MINI_TICKER_STREAM)
        }
        return streams.joinToString(separator = "/", prefix = "$host/stream?streams=")
    }
}

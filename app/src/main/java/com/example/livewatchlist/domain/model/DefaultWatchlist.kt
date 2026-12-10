package com.example.livewatchlist.domain.model

object DefaultWatchlist {
    // Kept within the 5–10 instrument brief while still stressing the UI with busy pairs.
    val pairs: List<TradingPair> = listOf(
        "BTC", "ETH", "BNB", "SOL", "XRP", "ADA", "DOGE", "AVAX",
    ).map { TradingPair(baseAsset = it, quoteAsset = "USDT") }
}

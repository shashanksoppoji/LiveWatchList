package com.example.livewatchlist.domain.usecase

import com.example.livewatchlist.domain.model.ConnectionState
import com.example.livewatchlist.domain.model.MarketEvent
import com.example.livewatchlist.domain.model.PriceDirection
import com.example.livewatchlist.domain.model.Quote
import com.example.livewatchlist.domain.model.TradingPair
import com.example.livewatchlist.domain.model.WatchlistSnapshot

object WatchlistReducer {

    fun initial(pairs: List<TradingPair>): WatchlistSnapshot = WatchlistSnapshot(
        quotes = pairs.map { Quote(pair = it) },
        connection = ConnectionState.Connecting,
    )

    /**
     * Applies one batch of events. Only the last trade per symbol in the batch is kept.
     * Direction is relative to the previously emitted price. Returns [previous] if nothing changed.
     */
    fun reduce(previous: WatchlistSnapshot, events: List<MarketEvent>): WatchlistSnapshot {
        if (events.isEmpty()) return previous

        var connection = previous.connection
        val lastPrice = HashMap<String, Double>()
        val lastStats = HashMap<String, MarketEvent.DailyStats>()
        for (event in events) {
            when (event) {
                is MarketEvent.Trade -> lastPrice[event.symbol] = event.price
                is MarketEvent.DailyStats -> lastStats[event.symbol] = event
                is MarketEvent.Connection -> connection = event.state
            }
        }

        var changed = connection != previous.connection
        val quotes = previous.quotes.map { quote ->
            val updated = applyTo(quote, lastPrice[quote.pair.symbol], lastStats[quote.pair.symbol])
            if (updated != quote) changed = true
            updated
        }
        return if (changed) WatchlistSnapshot(quotes, connection) else previous
    }

    private fun applyTo(
        quote: Quote,
        tradePrice: Double?,
        stats: MarketEvent.DailyStats?,
    ): Quote {
        var result = quote
        if (stats != null) {
            result = result.copy(
                open24h = stats.open,
                high24h = stats.high,
                low24h = stats.low,
            )
        }
        // Seed quiet symbols from the mini ticker close until a real trade arrives.
        val newPrice = tradePrice ?: stats?.close?.takeIf { quote.price == null }
        if (newPrice != null && newPrice != quote.price) {
            result = result.copy(
                price = newPrice,
                direction = PriceDirection.between(quote.price, newPrice),
                changeId = quote.changeId + 1,
            )
        }
        return result
    }
}

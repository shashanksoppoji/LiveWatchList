package com.example.livewatchlist.domain.model

data class TradingPair(
    val baseAsset: String,
    val quoteAsset: String,
) {
    val symbol: String = baseAsset + quoteAsset
}

enum class PriceDirection {
    UP, DOWN, UNCHANGED;

    companion object {
        fun between(previous: Double?, current: Double): PriceDirection = when {
            previous == null -> UNCHANGED
            current > previous -> UP
            current < previous -> DOWN
            else -> UNCHANGED
        }
    }
}

sealed interface ConnectionState {
    data object Connecting : ConnectionState
    data object Live : ConnectionState
    data class Reconnecting(
        val attempt: Int,
        val retryInMillis: Long,
        val reason: String?,
    ) : ConnectionState

    data class Error(
        val message: String,
        val retryInMillis: Long,
    ) : ConnectionState
}

sealed interface MarketEvent {
    data class Trade(
        val symbol: String,
        val price: Double,
        val timestamp: Long,
    ) : MarketEvent

    data class DailyStats(
        val symbol: String,
        val open: Double,
        val high: Double,
        val low: Double,
        val close: Double,
        val timestamp: Long,
    ) : MarketEvent

    data class Connection(val state: ConnectionState) : MarketEvent
}

data class Quote(
    val pair: TradingPair,
    val price: Double? = null,
    val open24h: Double? = null,
    val high24h: Double? = null,
    val low24h: Double? = null,
    val direction: PriceDirection = PriceDirection.UNCHANGED,
    /** Incremented on each price change; drives the row flash. */
    val changeId: Long = 0L,
) {
    val changePercent24h: Double?
        get() {
            val p = price ?: return null
            val o = open24h ?: return null
            return if (o == 0.0) null else (p - o) / o * 100.0
        }
}

data class WatchlistSnapshot(
    val quotes: List<Quote>,
    val connection: ConnectionState,
)

package com.example.livewatchlist.presentation.watchlist

import com.example.livewatchlist.domain.model.ConnectionState
import com.example.livewatchlist.domain.model.PriceDirection
import com.example.livewatchlist.domain.model.Quote
import com.example.livewatchlist.domain.model.WatchlistSnapshot
import kotlinx.collections.immutable.toImmutableList
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Formats snapshots for the UI. Unchanged quotes keep the same [QuoteRowUi] instance so Compose
 * can skip those rows. Single-threaded — used from one sequential flow.
 */
class WatchlistUiMapper {
    private val cache = HashMap<String, Pair<Quote, QuoteRowUi>>()

    fun map(snapshot: WatchlistSnapshot): WatchlistUiState = WatchlistUiState(
        connection = mapConnection(snapshot.connection),
        rows = snapshot.quotes.map(::mapRow).toImmutableList(),
    )

    private fun mapRow(quote: Quote): QuoteRowUi {
        cache[quote.pair.symbol]?.let { (cached, row) ->
            if (cached == quote) return row
        }

        val change = quote.changePercent24h
        val low = quote.low24h
        val high = quote.high24h
        val row = QuoteRowUi(
            symbol = quote.pair.symbol,
            baseAsset = quote.pair.baseAsset,
            quoteAsset = quote.pair.quoteAsset,
            priceText = quote.price?.let(::formatPrice) ?: PLACEHOLDER,
            changeText = change?.let(::formatPercent) ?: PLACEHOLDER,
            trend24h = when {
                change == null || change == 0.0 -> PriceDirection.UNCHANGED
                change > 0 -> PriceDirection.UP
                else -> PriceDirection.DOWN
            },
            rangeText = if (low != null && high != null) {
                "L ${formatPrice(low)}  ·  H ${formatPrice(high)}"
            } else {
                ""
            },
            direction = quote.direction,
            changeId = quote.changeId,
        )
        cache[quote.pair.symbol] = quote to row
        return row
    }

    companion object {
        const val PLACEHOLDER = "—"

        fun mapConnection(state: ConnectionState): ConnectionUi = when (state) {
            ConnectionState.Connecting -> ConnectionUi(ConnectionUi.Status.CONNECTING)
            ConnectionState.Live -> ConnectionUi(ConnectionUi.Status.LIVE)
            is ConnectionState.Reconnecting -> ConnectionUi(
                status = ConnectionUi.Status.RECONNECTING,
                attempt = state.attempt,
                retryInSeconds = seconds(state.retryInMillis),
                reason = state.reason,
            )
            is ConnectionState.Error -> ConnectionUi(
                status = ConnectionUi.Status.ERROR,
                retryInSeconds = seconds(state.retryInMillis),
                reason = state.message,
            )
        }

        fun formatPrice(price: Double): String {
            val decimals = when {
                price >= 100 -> 2
                price >= 1 -> 4
                price >= 0.01 -> 5
                else -> 8
            }
            return String.format(Locale.US, "%,.${decimals}f", price)
        }

        fun formatPercent(percent: Double): String {
            val sign = when {
                percent > 0 -> "+"
                percent < 0 -> "-"
                else -> ""
            }
            return sign + String.format(Locale.US, "%.2f%%", abs(percent))
        }

        private fun seconds(millis: Long): Long = ceil(millis / 1000.0).toLong()
    }
}

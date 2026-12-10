package com.example.livewatchlist.presentation.watchlist

import androidx.compose.runtime.Immutable
import com.example.livewatchlist.domain.model.PriceDirection
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class WatchlistUiState(
    val connection: ConnectionUi,
    val rows: ImmutableList<QuoteRowUi>,
)

@Immutable
data class PairUi(
    val symbol: String,
    val baseAsset: String,
    val quoteAsset: String,
)

@Immutable
data class QuoteRowUi(
    val symbol: String,
    val baseAsset: String,
    val quoteAsset: String,
    val priceText: String,
    val changeText: String,
    val trend24h: PriceDirection,
    val rangeText: String,
    val direction: PriceDirection,
    val changeId: Long,
)

@Immutable
data class ConnectionUi(
    val status: Status,
    val attempt: Int = 0,
    val retryInSeconds: Long = 0,
    val reason: String? = null,
) {
    enum class Status { CONNECTING, LIVE, RECONNECTING, ERROR }

    val hasProblem: Boolean
        get() = status == Status.RECONNECTING || status == Status.ERROR
}

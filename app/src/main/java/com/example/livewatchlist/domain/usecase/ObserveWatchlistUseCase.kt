package com.example.livewatchlist.domain.usecase

import com.example.livewatchlist.domain.model.TradingPair
import com.example.livewatchlist.domain.model.WatchlistSnapshot
import com.example.livewatchlist.domain.repository.MarketDataRepository
import com.example.livewatchlist.domain.util.chunkedByTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.scan
import javax.inject.Inject

class ObserveWatchlistUseCase @Inject constructor(
    private val repository: MarketDataRepository,
) {
    operator fun invoke(
        pairs: List<TradingPair>,
        frameMillis: Long = DEFAULT_FRAME_MILLIS,
    ): Flow<WatchlistSnapshot> =
        repository.marketEvents(pairs)
            .chunkedByTime(frameMillis)
            .scan(WatchlistReducer.initial(pairs), WatchlistReducer::reduce)
            .distinctUntilChanged()

    companion object {
        const val DEFAULT_FRAME_MILLIS = 200L
    }
}

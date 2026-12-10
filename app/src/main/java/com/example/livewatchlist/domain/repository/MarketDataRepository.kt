package com.example.livewatchlist.domain.repository

import com.example.livewatchlist.domain.model.MarketEvent
import com.example.livewatchlist.domain.model.TradingPair
import kotlinx.coroutines.flow.Flow

interface MarketDataRepository {
    fun marketEvents(pairs: List<TradingPair>): Flow<MarketEvent>
}

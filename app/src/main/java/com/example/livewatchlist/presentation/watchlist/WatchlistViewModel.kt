package com.example.livewatchlist.presentation.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.livewatchlist.di.DefaultDispatcher
import com.example.livewatchlist.domain.model.DefaultWatchlist
import com.example.livewatchlist.domain.usecase.ObserveWatchlistUseCase
import com.example.livewatchlist.domain.usecase.WatchlistReducer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class WatchlistViewModel @Inject constructor(
    observeWatchlist: ObserveWatchlistUseCase,
    @DefaultDispatcher dispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val watchlist = DefaultWatchlist.pairs
    private val mapper = WatchlistUiMapper()

    val pairs: ImmutableList<PairUi> = watchlist
        .map { PairUi(it.symbol, it.baseAsset, it.quoteAsset) }
        .toImmutableList()

    val uiState: StateFlow<WatchlistUiState> = observeWatchlist(watchlist)
        .map(mapper::map)
        .distinctUntilChanged()
        .flowOn(dispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = mapper.map(WatchlistReducer.initial(watchlist)),
        )

    val connection: StateFlow<ConnectionUi> = uiState
        .map { it.connection }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), uiState.value.connection)

    private val rowFlows: List<StateFlow<QuoteRowUi>> = List(pairs.size) { index ->
        uiState
            .map { it.rows[index] }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), uiState.value.rows[index])
    }

    fun row(index: Int): StateFlow<QuoteRowUi> = rowFlows[index]
}

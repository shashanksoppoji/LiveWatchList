package com.example.livewatchlist.presentation

import app.cash.turbine.test
import app.cash.turbine.turbineScope
import com.example.livewatchlist.domain.model.ConnectionState
import com.example.livewatchlist.domain.model.DefaultWatchlist
import com.example.livewatchlist.domain.model.MarketEvent
import com.example.livewatchlist.domain.model.PriceDirection
import com.example.livewatchlist.domain.model.TradingPair
import com.example.livewatchlist.domain.repository.MarketDataRepository
import com.example.livewatchlist.domain.usecase.ObserveWatchlistUseCase
import com.example.livewatchlist.presentation.watchlist.ConnectionUi
import com.example.livewatchlist.presentation.watchlist.WatchlistUiMapper
import com.example.livewatchlist.presentation.watchlist.WatchlistViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WatchlistViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeMarketDataRepository()

    private class FakeMarketDataRepository : MarketDataRepository {
        val events = Channel<MarketEvent>(Channel.UNLIMITED)
        override fun marketEvents(pairs: List<TradingPair>): Flow<MarketEvent> = events.receiveAsFlow()
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = WatchlistViewModel(ObserveWatchlistUseCase(repository), dispatcher)

    @Test
    fun initialStateIsConnectingWithPlaceholders() = runTest(dispatcher) {
        val state = viewModel().uiState.value

        assertEquals(ConnectionUi.Status.CONNECTING, state.connection.status)
        assertEquals(DefaultWatchlist.pairs.map { it.symbol }, state.rows.map { it.symbol })
        assertEquals(DefaultWatchlist.pairs.size, state.rows.size)
        assertEquals(WatchlistUiMapper.PLACEHOLDER, state.rows.first().priceText)
    }

    @Test
    fun rowFlowOnlyEmitsForItsOwnSymbol() = runTest(dispatcher) {
        val vm = viewModel()
        turbineScope {
            val btc = vm.row(0).testIn(backgroundScope)
            val eth = vm.row(1).testIn(backgroundScope)
            btc.awaitItem()
            eth.awaitItem()

            repository.events.send(MarketEvent.Trade("BTCUSDT", 100.0, 0))
            assertEquals("100.00", btc.awaitItem().priceText)

            repository.events.send(MarketEvent.Trade("BTCUSDT", 101.0, 1))
            assertEquals(PriceDirection.UP, btc.awaitItem().direction)
            eth.expectNoEvents()

            btc.cancel()
            eth.cancel()
        }
    }

    @Test
    fun formatPriceKeepsSubCentDigits() {
        assertEquals("0.00001234", WatchlistUiMapper.formatPrice(0.00001234))
    }

    @Test
    fun priceTickUpdatesOnlyAffectedRow() = runTest(dispatcher) {
        viewModel().uiState.test {
            val initial = awaitItem()

            repository.events.send(MarketEvent.Connection(ConnectionState.Live))
            repository.events.send(MarketEvent.Trade("BTCUSDT", 100.0, 0))
            val first = awaitItem()
            assertEquals(ConnectionUi.Status.LIVE, first.connection.status)
            assertEquals("100.00", first.rows[0].priceText)
            assertEquals(PriceDirection.UNCHANGED, first.rows[0].direction)
            assertSame(initial.rows[1], first.rows[1])

            repository.events.send(MarketEvent.Trade("BTCUSDT", 101.5, 1))
            val up = awaitItem()
            assertEquals("101.50", up.rows[0].priceText)
            assertEquals(PriceDirection.UP, up.rows[0].direction)
            assertEquals(2L, up.rows[0].changeId)

            repository.events.send(MarketEvent.Trade("BTCUSDT", 99.25, 2))
            val down = awaitItem()
            assertEquals(PriceDirection.DOWN, down.rows[0].direction)
            assertSame(up.rows[2], down.rows[2])

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun tradesInSameFrameCollapseToOneUpdate() = runTest(dispatcher) {
        viewModel().uiState.test {
            awaitItem()
            repeat(50) { i ->
                repository.events.send(MarketEvent.Trade("ETHUSDT", 2_000.0 + i, i.toLong()))
            }

            val frame = awaitItem()
            assertEquals("2,049.00", frame.rows[1].priceText)
            assertEquals(1L, frame.rows[1].changeId)
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun connectionProblemsAreExposed() = runTest(dispatcher) {
        viewModel().uiState.test {
            awaitItem()
            repository.events.send(
                MarketEvent.Connection(ConnectionState.Reconnecting(2, 2_000, "timeout")),
            )
            val state = awaitItem()
            assertEquals(ConnectionUi.Status.RECONNECTING, state.connection.status)
            assertEquals(
                ConnectionUi(
                    status = ConnectionUi.Status.RECONNECTING,
                    attempt = 2,
                    retryInSeconds = 2,
                    reason = "timeout",
                ),
                state.connection,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }
}

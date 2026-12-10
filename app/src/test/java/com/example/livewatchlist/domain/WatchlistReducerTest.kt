package com.example.livewatchlist.domain

import com.example.livewatchlist.domain.model.ConnectionState
import com.example.livewatchlist.domain.model.MarketEvent
import com.example.livewatchlist.domain.model.PriceDirection
import com.example.livewatchlist.domain.model.TradingPair
import com.example.livewatchlist.domain.usecase.WatchlistReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class WatchlistReducerTest {

    private val btc = TradingPair("BTC", "USDT")
    private val eth = TradingPair("ETH", "USDT")
    private val initial = WatchlistReducer.initial(listOf(btc, eth))

    private fun trade(symbol: String, price: Double) = MarketEvent.Trade(symbol, price, 0L)

    @Test
    fun `direction is derived from previous and current price`() {
        assertEquals(PriceDirection.UNCHANGED, PriceDirection.between(null, 10.0))
        assertEquals(PriceDirection.UP, PriceDirection.between(10.0, 10.5))
        assertEquals(PriceDirection.DOWN, PriceDirection.between(10.0, 9.5))
        assertEquals(PriceDirection.UNCHANGED, PriceDirection.between(10.0, 10.0))
    }

    @Test
    fun `first trade sets price without direction, subsequent moves set direction and bump changeId`() {
        val first = WatchlistReducer.reduce(initial, listOf(trade("BTCUSDT", 100.0)))
        assertEquals(100.0, first.quotes[0].price!!, 0.0)
        assertEquals(PriceDirection.UNCHANGED, first.quotes[0].direction)
        assertEquals(1L, first.quotes[0].changeId)

        val up = WatchlistReducer.reduce(first, listOf(trade("BTCUSDT", 101.0)))
        assertEquals(PriceDirection.UP, up.quotes[0].direction)
        assertEquals(2L, up.quotes[0].changeId)

        val down = WatchlistReducer.reduce(up, listOf(trade("BTCUSDT", 99.0)))
        assertEquals(PriceDirection.DOWN, down.quotes[0].direction)
        assertEquals(3L, down.quotes[0].changeId)
    }

    @Test
    fun `batch is conflated to last trade and compared to last emitted price`() {
        val start = WatchlistReducer.reduce(initial, listOf(trade("BTCUSDT", 100.0)))
        // Intermediate spike is skipped; net move within the frame is down.
        val next = WatchlistReducer.reduce(
            start,
            listOf(trade("BTCUSDT", 105.0), trade("BTCUSDT", 98.0)),
        )
        assertEquals(98.0, next.quotes[0].price!!, 0.0)
        assertEquals(PriceDirection.DOWN, next.quotes[0].direction)
        assertEquals(2L, next.quotes[0].changeId)
    }

    @Test
    fun `untouched rows and unchanged prices keep identity`() {
        val first = WatchlistReducer.reduce(initial, listOf(trade("BTCUSDT", 100.0)))
        assertSame(initial.quotes[1], first.quotes[1])

        val samePrice = WatchlistReducer.reduce(first, listOf(trade("BTCUSDT", 100.0)))
        assertSame(first, samePrice)
    }

    @Test
    fun `daily stats seed price for quiet symbols and populate 24h change`() {
        val stats = MarketEvent.DailyStats("ETHUSDT", open = 100.0, high = 120.0, low = 90.0, close = 110.0, timestamp = 0L)
        val next = WatchlistReducer.reduce(initial, listOf(stats))
        val eth = next.quotes[1]
        assertEquals(110.0, eth.price!!, 0.0)
        assertEquals(10.0, eth.changePercent24h!!, 1e-9)
        assertNull(next.quotes[0].price)

        // Once a price exists, the ticker close does not override live trades.
        val later = WatchlistReducer.reduce(next, listOf(stats.copy(close = 50.0)))
        assertEquals(110.0, later.quotes[1].price!!, 0.0)
    }

    @Test
    fun `connection events update connection state`() {
        val next = WatchlistReducer.reduce(initial, listOf(MarketEvent.Connection(ConnectionState.Live)))
        assertEquals(ConnectionState.Live, next.connection)
    }
}

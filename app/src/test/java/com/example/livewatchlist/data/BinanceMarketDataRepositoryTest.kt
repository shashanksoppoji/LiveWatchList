package com.example.livewatchlist.data

import app.cash.turbine.test
import com.example.livewatchlist.data.remote.BinanceMessageParser
import com.example.livewatchlist.data.remote.ExponentialBackoff
import com.example.livewatchlist.data.remote.SocketEvent
import com.example.livewatchlist.data.remote.WebSocketDataSource
import com.example.livewatchlist.data.repository.BinanceMarketDataRepository
import com.example.livewatchlist.domain.model.ConnectionState
import com.example.livewatchlist.domain.model.MarketEvent
import com.example.livewatchlist.domain.model.TradingPair
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BinanceMarketDataRepositoryTest {

    private val pairs = listOf(TradingPair("BTC", "USDT"))
    private val tradeJson =
        """{"stream":"btcusdt@trade","data":{"e":"trade","s":"BTCUSDT","p":"100.5","q":"1","T":42}}"""

    private class FakeDataSource(vararg sessions: Flow<SocketEvent>) : WebSocketDataSource {
        private val queue = ArrayDeque(sessions.toList())
        val urls = mutableListOf<String>()

        override fun connect(url: String): Flow<SocketEvent> {
            urls += url
            return queue.removeFirstOrNull() ?: flow { awaitCancellation() }
        }
    }

    private fun TestScope.repository(source: WebSocketDataSource) = BinanceMarketDataRepository(
        dataSource = source,
        parser = BinanceMessageParser(Json { ignoreUnknownKeys = true }),
        backoff = ExponentialBackoff(initialMillis = 1_000, jitterRatio = 0.0),
        dispatcher = StandardTestDispatcher(testScheduler),
        hosts = listOf("wss://primary", "wss://fallback"),
    )

    @Test
    fun `failure triggers backoff, host fallback and recovery to live`() = runTest {
        val source = FakeDataSource(
            flow { throw IOException("boom") },
            flow {
                emit(SocketEvent.Opened)
                emit(SocketEvent.Message(tradeJson))
                awaitCancellation()
            },
        )

        repository(source).marketEvents(pairs).test {
            assertEquals(MarketEvent.Connection(ConnectionState.Connecting), awaitItem())
            assertEquals(MarketEvent.Connection(ConnectionState.Reconnecting(1, 1_000, "boom")), awaitItem())
            assertEquals(MarketEvent.Connection(ConnectionState.Live), awaitItem())
            assertEquals(MarketEvent.Trade("BTCUSDT", 100.5, 42), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        assertTrue(source.urls[0].startsWith("wss://primary/stream?streams=btcusdt@trade"))
        assertTrue(source.urls[1].startsWith("wss://fallback/stream?streams="))
    }

    @Test
    fun `server close reconnects on the same host`() = runTest {
        val source = FakeDataSource(flow { emit(SocketEvent.Opened) }, emptyFlow())

        repository(source).marketEvents(pairs).test {
            assertEquals(MarketEvent.Connection(ConnectionState.Connecting), awaitItem())
            assertEquals(MarketEvent.Connection(ConnectionState.Live), awaitItem())
            val reconnecting = awaitItem() as MarketEvent.Connection
            assertEquals(ConnectionState.Reconnecting(1, 1_000, "Connection closed by server"), reconnecting.state)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(source.urls.all { it.startsWith("wss://primary") })
    }

    @Test
    fun `repeated failures escalate to error state with growing delays`() = runTest {
        val failing = flow<SocketEvent> { throw IOException("offline") }
        val source = FakeDataSource(failing, failing, failing, failing)

        repository(source).marketEvents(pairs).test {
            awaitItem() // Connecting
            assertEquals(ConnectionState.Reconnecting(1, 1_000, "offline"), (awaitItem() as MarketEvent.Connection).state)
            assertEquals(ConnectionState.Reconnecting(2, 2_000, "offline"), (awaitItem() as MarketEvent.Connection).state)
            assertEquals(ConnectionState.Reconnecting(3, 4_000, "offline"), (awaitItem() as MarketEvent.Connection).state)
            assertEquals(ConnectionState.Error("offline", 8_000), (awaitItem() as MarketEvent.Connection).state)
            cancelAndIgnoreRemainingEvents()
        }
    }
}

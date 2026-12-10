package com.example.livewatchlist.data

import com.example.livewatchlist.data.remote.BinanceEndpoints
import com.example.livewatchlist.data.remote.BinanceMessageParser
import com.example.livewatchlist.data.remote.ExponentialBackoff
import com.example.livewatchlist.domain.model.MarketEvent
import com.example.livewatchlist.domain.model.TradingPair
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class BinanceMessageParserTest {

    private val parser = BinanceMessageParser(Json { ignoreUnknownKeys = true })

    @Test
    fun `parses trade frame`() {
        val text = """
            {"stream":"btcusdt@trade","data":{"e":"trade","E":1733650000001,"s":"BTCUSDT","t":12345,
            "p":"97412.35000000","q":"0.00100000","T":1733650000000,"m":true,"M":true}}
        """.trimIndent()

        assertEquals(MarketEvent.Trade("BTCUSDT", 97412.35, 1733650000000), parser.parse(text))
    }

    @Test
    fun `parses mini ticker frame`() {
        val text = """
            {"stream":"ethusdt@miniTicker","data":{"e":"24hrMiniTicker","E":1733650000000,"s":"ETHUSDT",
            "c":"3612.08","o":"3650.00","h":"3701.44","l":"3580.10","v":"1000","q":"3600000"}}
        """.trimIndent()

        assertEquals(
            MarketEvent.DailyStats("ETHUSDT", open = 3650.0, high = 3701.44, low = 3580.10, close = 3612.08, timestamp = 1733650000000),
            parser.parse(text),
        )
    }

    @Test
    fun `unknown or malformed frames are ignored`() {
        assertNull(parser.parse("""{"stream":"btcusdt@depth","data":{}}"""))
        assertNull(parser.parse("""{"stream":"btcusdt@trade","data":{"s":"BTCUSDT","p":"abc","T":1}}"""))
        assertNull(parser.parse("not json"))
    }

    @Test
    fun `combined stream url contains trade and ticker streams for every pair`() {
        val url = BinanceEndpoints.combinedStreamUrl("wss://host", listOf(TradingPair("BTC", "USDT"), TradingPair("ETH", "USDT")))
        assertEquals("wss://host/stream?streams=btcusdt@trade/btcusdt@miniTicker/ethusdt@trade/ethusdt@miniTicker", url)
    }

    @Test
    fun `backoff grows exponentially and is capped`() {
        val backoff = ExponentialBackoff(initialMillis = 1_000, maxMillis = 10_000, jitterRatio = 0.0)
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 10_000L, 10_000L), (1..6).map(backoff::delayFor))
    }

    @Test
    fun `backoff jitter stays within bounds`() {
        val backoff = ExponentialBackoff(initialMillis = 1_000, jitterRatio = 0.2, random = Random(42))
        repeat(100) {
            val delay = backoff.delayFor(1)
            assert(delay in 800L..1_200L) { "delay $delay out of jitter bounds" }
        }
    }
}

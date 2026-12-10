package com.example.livewatchlist.data.repository

import com.example.livewatchlist.data.remote.BinanceEndpoints
import com.example.livewatchlist.data.remote.BinanceMessageParser
import com.example.livewatchlist.data.remote.ExponentialBackoff
import com.example.livewatchlist.data.remote.SocketEvent
import com.example.livewatchlist.data.remote.WebSocketDataSource
import com.example.livewatchlist.domain.model.ConnectionState
import com.example.livewatchlist.domain.model.MarketEvent
import com.example.livewatchlist.domain.model.TradingPair
import com.example.livewatchlist.domain.repository.MarketDataRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transform

class BinanceMarketDataRepository(
    private val dataSource: WebSocketDataSource,
    private val parser: BinanceMessageParser,
    private val backoff: ExponentialBackoff,
    private val dispatcher: CoroutineDispatcher,
    private val hosts: List<String> = BinanceEndpoints.HOSTS,
) : MarketDataRepository {

    override fun marketEvents(pairs: List<TradingPair>): Flow<MarketEvent> = flow {
        var attempt = 0
        var hostIndex = 0
        emit(MarketEvent.Connection(ConnectionState.Connecting))

        while (true) {
            var failure: Throwable? = null
            val url = BinanceEndpoints.combinedStreamUrl(hosts[hostIndex], pairs)

            emitAll(
                dataSource.connect(url)
                    .transform { event ->
                        when (event) {
                            SocketEvent.Opened -> {
                                attempt = 0
                                emit(MarketEvent.Connection(ConnectionState.Live))
                            }
                            is SocketEvent.Message -> {
                                parser.parse(event.text)?.let { emit(it) }
                            }
                        }
                    }
                    .catch { failure = it },
            )

            attempt++
            if (failure != null) {
                hostIndex = (hostIndex + 1) % hosts.size
            }
            val wait = backoff.delayFor(attempt)
            val reason = failure?.let { it.message ?: it::class.simpleName }
                ?: "Connection closed by server"
            val state = if (attempt > ERROR_AFTER_ATTEMPTS) {
                ConnectionState.Error(message = reason, retryInMillis = wait)
            } else {
                ConnectionState.Reconnecting(
                    attempt = attempt,
                    retryInMillis = wait,
                    reason = reason,
                )
            }
            emit(MarketEvent.Connection(state))
            delay(wait)
        }
    }.flowOn(dispatcher)

    private companion object {
        const val ERROR_AFTER_ATTEMPTS = 3
    }
}

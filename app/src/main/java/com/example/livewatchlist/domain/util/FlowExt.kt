package com.example.livewatchlist.domain.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Emits non-empty batches at most once every [periodMillis]. Flushes leftovers on completion. */
fun <T> Flow<T>.chunkedByTime(periodMillis: Long): Flow<List<T>> {
    require(periodMillis > 0) { "periodMillis must be > 0" }
    val upstream = this
    return channelFlow {
        val lock = Mutex()
        var buffer = ArrayList<T>()

        suspend fun drain(): List<T> = lock.withLock {
            val batch = buffer
            buffer = ArrayList()
            batch
        }

        val ticker = launch {
            while (true) {
                delay(periodMillis)
                val batch = drain()
                if (batch.isNotEmpty()) send(batch)
            }
        }

        try {
            upstream.collect { value ->
                lock.withLock { buffer.add(value) }
            }
        } finally {
            ticker.cancel()
        }

        val rest = drain()
        if (rest.isNotEmpty()) send(rest)
    }
}

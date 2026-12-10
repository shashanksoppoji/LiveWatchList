package com.example.livewatchlist.data.remote

import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

class ExponentialBackoff(
    private val initialMillis: Long = 1_000L,
    private val maxMillis: Long = 30_000L,
    private val factor: Double = 2.0,
    private val jitterRatio: Double = 0.2,
    private val random: Random = Random.Default,
) {
    /** [attempt] is 1-based. */
    fun delayFor(attempt: Int): Long {
        require(attempt >= 1)
        val base = min(maxMillis.toDouble(), initialMillis * factor.pow(attempt - 1))
        val jitter = base * jitterRatio * (random.nextDouble() * 2 - 1)
        return (base + jitter).toLong().coerceIn(0L, maxMillis)
    }
}

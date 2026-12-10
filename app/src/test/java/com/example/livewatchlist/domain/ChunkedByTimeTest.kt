package com.example.livewatchlist.domain

import com.example.livewatchlist.domain.util.chunkedByTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ChunkedByTimeTest {

    @Test
    fun `values are grouped per time window and remainder is flushed`() = runTest {
        val result = flow {
            emit(1)
            emit(2)
            delay(150)
            emit(3)          // still in first 200ms window
            delay(100)
            emit(4)          // t = 250, second window
            delay(500)       // empty windows emit nothing
            emit(5)          // t = 750, flushed on completion
        }.chunkedByTime(200).toList()

        assertEquals(listOf(listOf(1, 2, 3), listOf(4), listOf(5)), result)
    }

    @Test
    fun `high frequency stream is reduced to one emission per window`() = runTest {
        val result = flow {
            repeat(1_000) {
                emit(it)
                delay(1)     // 1000 events/second
            }
        }.chunkedByTime(200).toList()

        assertEquals(5, result.size)
        assertEquals((0 until 1_000).toList(), result.flatten())
    }
}

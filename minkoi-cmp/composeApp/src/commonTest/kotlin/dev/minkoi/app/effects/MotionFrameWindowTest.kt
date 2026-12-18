package dev.minkoi.app.effects

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MotionFrameWindowTest {
    @Test
    fun cancelledWindowDoesNotCountBackgroundTimeOrFramesBetweenWindows() {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        try {
            val window = MotionFrameWindow()
            val first = scope.launch { window.collect() }
            window.onFrame(0L)
            window.onFrame(16_000_000L)
            first.cancel()
            window.onFrame(9_000_000_000L)
            assertEquals(1, window.count)

            val next = scope.launch { window.collect() }
            for (i in 0..135) window.onFrame(10_000_000_000L + i * 10_000_000L)
            assertTrue(next.isCompleted)
            window.onFrame(15_000_000_000L)
            assertEquals(135, window.count)
            assertEquals(1350f, window.total)
        } finally {
            scope.cancel()
        }
    }
}

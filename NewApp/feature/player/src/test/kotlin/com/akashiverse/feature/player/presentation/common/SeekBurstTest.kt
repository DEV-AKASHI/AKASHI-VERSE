package com.akashiverse.feature.player.presentation.common

import org.junit.Assert.assertEquals
import org.junit.Test

class SeekBurstTest {
    @Test
    fun `tres saltos rapidos suman treinta segundos aunque la posicion del player este atrasada`() {
        var burst: SeekBurst? = null
        for (time in listOf(1000L, 1150L, 1300L)) {
            burst = accumulateSeek(burst, 60_000L, 600_000L, 10_000L, time)
        }
        assertEquals(90_000L, burst!!.targetMs)
        assertEquals(30_000L, burst.totalDeltaMs)
    }

    @Test
    fun `retrocesos se suman y al cambiar de lado se reinicia solo el indicador`() {
        val first = accumulateSeek(null, 60_000L, 600_000L, -10_000L, 1000L)
        val second = accumulateSeek(first, 60_000L, 600_000L, -10_000L, 1200L)
        assertEquals(40_000L, second.targetMs)
        assertEquals(-20_000L, second.totalDeltaMs)
        val forward = accumulateSeek(second, 60_000L, 600_000L, 10_000L, 1400L)
        assertEquals(50_000L, forward.targetMs)
        assertEquals(10_000L, forward.totalDeltaMs)
    }

    @Test
    fun `despues de una pausa usa la posicion actual y comienza otro acumulado`() {
        val old = accumulateSeek(null, 60_000L, 600_000L, 10_000L, 1000L)
        val next = accumulateSeek(old, 95_000L, 600_000L, 10_000L, 2500L)
        assertEquals(105_000L, next.targetMs)
        assertEquals(10_000L, next.totalDeltaMs)
    }

    @Test
    fun `respeta inicio y final y el indicador refleja el salto realmente aplicado`() {
        val backward = accumulateSeek(null, 5_000L, 60_000L, -10_000L, 1000L)
        assertEquals(0L, backward.targetMs)
        assertEquals(-5_000L, backward.totalDeltaMs)
        val forward = accumulateSeek(null, 55_000L, 60_000L, 10_000L, 1000L)
        assertEquals(60_000L, forward.targetMs)
        assertEquals(5_000L, forward.totalDeltaMs)
    }

    @Test
    fun `sin duracion declarada no devuelve la reproduccion al segundo cero`() {
        val next = accumulateSeek(null, 60_000L, 0L, 10_000L, 1000L)
        assertEquals(70_000L, next.targetMs)
        assertEquals(10_000L, next.totalDeltaMs)
    }
}

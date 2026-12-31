package dev.ryuya.galaxycharge

import org.junit.Assert.*
import org.junit.Test

class MonitoringTest {
    private val previous = Snapshot(1000, mapOf("status" to "Charging"), true)
    private val basic = Snapshot(2000, mapOf("status" to "Charging"), false)
    private val failure: () -> Snapshot = { throw SecurityException() }

    @Test
    fun emptySysfsUsesBasicReadingsWithoutRevokingCatalogAccess() {
        val empty = Snapshot(1000, mapOf("clock" to "1", "capacity" to "UNAVAILABLE", "status" to ""), true)
        val read = readBattery(previous, { empty }, { basic }) { error("基本情報を使う") }
        assertSame(basic, read.snapshot)
        assertFalse(read.rootFailed)
        assertNull(read.failure)
        val failed = readBattery(previous, { empty }, failure) { it }
        assertSame(previous, failed.snapshot)
        assertFalse(failed.hasNewReading)
        assertEquals(ReadFailure.BASIC, failed.failure)
    }

    @Test
    fun distinguishesRootFallbackFromBasicAndTotalFailures() {
        val fallback = readBattery(previous, failure, { basic }) { it }
        assertEquals(ReadFailure.ROOT, fallback.failure)
        assertTrue(fallback.rootFailed)
        assertTrue(fallback.hasNewReading)
        assertSame(basic, fallback.snapshot)
        val normalFailure = readBattery(previous, null, failure) { it }
        assertEquals(ReadFailure.BASIC, normalFailure.failure)
        assertFalse(normalFailure.rootFailed)
        assertFalse(normalFailure.hasNewReading)
        assertSame(previous, normalFailure.snapshot)
        for (last in listOf(previous, Snapshot(0L, emptyMap(), false))) {
            val both = readBattery(last, failure, failure) { it }
            assertEquals(ReadFailure.BOTH, both.failure)
            assertSame(last, both.snapshot)
            assertFalse(both.hasNewReading)
        }
    }

    @Test
    fun optionalBroadcastFailurePreservesRootReadingsAndConnection() {
        val result = readBattery(basic, { previous }, failure) { throw SecurityException() }
        assertEquals(ReadFailure.POWER_SOURCE, result.failure)
        assertFalse(result.rootFailed)
        assertSame(previous, result.snapshot)
    }

    @Test
    fun cancellationResetsOnlyAnInFlightCatalog() {
        assertEquals(CatalogState.UNREQUESTED, CatalogState.LOADING.cancelled())
        assertEquals(CatalogState.READY, CatalogState.READY.cancelled())
        assertEquals(CatalogState.FAILED, CatalogState.FAILED.cancelled())
    }

    @Test
    fun shortPausesAndFailuresBreakLinesWithoutDuplicatingOldSamples() {
        val history = SampleHistory()
        fun add(time: Long, failure: ReadFailure? = null): HistorySample {
            val reading = basic.copy(time = time)
            return history.record(BatteryRead(reading, failure), ChargeAssessment.from(reading, emptyList()))!!
        }
        assertTrue(add(1000).startsSegment)
        assertFalse(add(3000).startsSegment)
        history.interrupt()
        assertTrue(add(5000).startsSegment)
        assertFalse(add(7000).startsSegment)
        assertNull(history.record(BatteryRead(previous, ReadFailure.BOTH), null))
        assertEquals(4, history.samples.size)
        assertTrue(add(9000).startsSegment)
        assertTrue(add(11000, ReadFailure.ROOT).startsSegment)
        assertTrue(add(13000).startsSegment)
        assertFalse(add(103000).startsSegment)
        assertTrue(add(193001).startsSegment)
        assertTrue(add(1000).startsSegment)
    }

    @Test
    fun keepsOnlyTheLatestThreeHundredAndSixtySamples() {
        val history = SampleHistory()
        repeat(365) { index ->
            history.record(BatteryRead(basic.copy(time = index.toLong())), ChargeAssessment(ChargeReason.BASIC_ONLY))
        }
        assertEquals(360, history.samples.size)
        assertEquals(5L, history.samples.first().snapshot.time)
        assertEquals(364L, history.samples.last().snapshot.time)
    }
}

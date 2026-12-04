package com.forsakenblank.atlas

import com.forsakenblank.atlas.util.ChartGroup
import com.forsakenblank.atlas.util.chartBuckets
import com.forsakenblank.atlas.util.rollingAverage
import com.forsakenblank.atlas.util.shiftBucket
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class Release105Test {

    @Test
    fun aRollingAverageLooksBackOverTheWindow() {
        val from = LocalDate.of(2026, 1, 10)
        val buckets = chartBuckets(from..from.plusDays(3), ChartGroup.DAY)
        // 10 a day from the 8th, nothing before
        val values = rollingAverage(buckets, ChartGroup.DAY, 3) { b -> if (b.start < LocalDate.of(2026, 1, 8)) null else b.start.dayOfMonth.toDouble() }
        assertEquals(listOf(9.0, 10.0, 11.0, 12.0), values)
    }

    @Test
    fun aWindowOfOneIsTheRawNumbers() {
        val from = LocalDate.of(2026, 1, 1)
        val buckets = chartBuckets(from..from.plusDays(2), ChartGroup.DAY)
        assertEquals(listOf(1.0, 2.0, 3.0), rollingAverage(buckets, ChartGroup.DAY, 1) { it.start.dayOfMonth.toDouble() })
    }

    @Test
    fun monthsShiftToWholeMonths() {
        val cut = LocalDate.of(2026, 3, 15)..LocalDate.of(2026, 3, 31)
        assertEquals(LocalDate.of(2026, 1, 1)..LocalDate.of(2026, 1, 31), shiftBucket(cut, ChartGroup.MONTH, 2))
        assertEquals(LocalDate.of(2024, 1, 1)..LocalDate.of(2024, 12, 31), shiftBucket(cut, ChartGroup.YEAR, 2))
    }
}

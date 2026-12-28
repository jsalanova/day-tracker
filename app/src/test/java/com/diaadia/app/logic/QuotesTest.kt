package com.diaadia.app.logic

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class QuotesTest {
    @Test
    fun dailyQuotesRotateWithoutRepeatsAcrossLeapDayAndNewYear() {
        val start = LocalDate.of(2023, 12, 31).toEpochDay()
        val cycle = (start until start + 365).map(::quoteFor)
        assertEquals(365, cycle.map { it.trim().lowercase() }.distinct().size)
        assertEquals(cycle, (start + 365 until start + 730).map(::quoteFor))
    }
}

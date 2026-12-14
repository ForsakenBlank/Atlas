package com.forsakenblank.atlas

import com.forsakenblank.atlas.util.parseBankCsv
import java.time.LocalDate
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class BankCsvTest {

    @Test
    fun readsOneAmountColumn() {
        val csv = """
            Date,Description,Amount,Category
            01/12/2026,"TESCO, LONDON",-12.50,Groceries
            02/12/2026,Salary,"1,500.00",Income
        """.trimIndent()
        val result = parseBankCsv(csv)
        assertNull(result.problem)
        assertEquals(2, result.rows.size)
        assertEquals(LocalDate.of(2026, 12, 1), result.rows[0].day)
        assertEquals(-1250L, result.rows[0].pence)
        assertEquals("TESCO, LONDON", result.rows[0].description)
        assertEquals(150000L, result.rows[1].pence)
        assertEquals("Groceries", result.rows[0].category)
    }

    @Test
    fun readsPaidOutAndPaidInAfterAccountLines() {
        val csv = """
            Account,12345678
            Sort code,12-34-56

            Transaction Date,Transaction Description,Paid out,Paid in,Balance
            2026-11-30,Coffee,3.20,,100.00
            2026-11-29,Refund,,8.00,103.20
            not a date,Junk,1,,0
        """.trimIndent()
        val result = parseBankCsv(csv)
        assertEquals(2, result.rows.size)
        assertEquals(-320L, result.rows[0].pence)
        assertEquals(800L, result.rows[1].pence)
        assertEquals(1, result.skipped)
    }

    @Test
    fun saysWhenItCannotRead() {
        assertEquals("Couldn't find a header row with a date and an amount", parseBankCsv("hello,world\n1,2").problem)
    }
}

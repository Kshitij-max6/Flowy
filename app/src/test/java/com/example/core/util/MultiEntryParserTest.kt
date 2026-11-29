package com.example.core.util

import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiEntryParserTest {

    @Test
    fun splitsTwoEntriesAndSharesTrailingDay() {
        val r = MultiEntryParser.parse("chai 40 and auto 120 yesterday")
        assertEquals(2, r.size)
        assertEquals("Chai", r[0].description); assertEquals(40.0, r[0].amount, 0.0); assertEquals(1, r[0].daysAgo)
        assertEquals("Auto", r[1].description); assertEquals(120.0, r[1].amount, 0.0); assertEquals(1, r[1].daysAgo)
    }

    @Test
    fun trailingDateWordsStaySeparateFromDescriptionsAfterAmountRemoval() {
        val dates = listOf(
            "yesterday" to 1,
            "kal" to 1,
            "day before yesterday" to 2,
            "parso" to 2,
            "today" to 0,
            "aaj" to 0
        )

        dates.forEach { (date, expectedDaysAgo) ->
            val entries = MultiEntryParser.parse("chai 40 and auto 120 $date")
            assertEquals("date: $date", 2, entries.size)
            assertEquals("date: $date", "Chai", entries[0].description)
            assertEquals("date: $date", 40.0, entries[0].amount, 0.0)
            assertEquals("date: $date", expectedDaysAgo, entries[0].daysAgo)
            assertEquals("date: $date", "Auto", entries[1].description)
            assertEquals("date: $date", 120.0, entries[1].amount, 0.0)
            assertEquals("date: $date", expectedDaysAgo, entries[1].daysAgo)
        }
    }

    @Test
    fun currencyAndMultiplierAmountsStaySeparatedFromTrailingDates() {
        val entries = MultiEntryParser.parse("chai 40 rupees and auto 1.2k yesterday")

        assertEquals(2, entries.size)
        assertEquals("Chai", entries[0].description)
        assertEquals(40.0, entries[0].amount, 0.0)
        assertEquals("Auto", entries[1].description)
        assertEquals(1200.0, entries[1].amount, 0.0)
        assertEquals(1, entries[0].daysAgo)
        assertEquals(1, entries[1].daysAgo)
    }

    @Test
    fun singleEntryIsNotMulti() {
        assertTrue(MultiEntryParser.parse("dinner at dhaba 450").isEmpty())
    }

    @Test
    fun wordsWithoutAmountJoinTheNextPiece() {
        val r = MultiEntryParser.parse("bread and milk 60, petrol 500")
        assertEquals(2, r.size)
        assertEquals(60.0, r[0].amount, 0.0)
        assertEquals(500.0, r[1].amount, 0.0)
    }

    @Test
    fun incomeIsDetected() {
        val r = MultiEntryParser.parse("salary 50000 and chai 20")
        assertEquals(TransactionType.INCOME, r[0].type)
        assertEquals(TransactionType.EXPENSE, r[1].type)
    }

    @Test
    fun thousandsSeparatorsAndK() {
        val r = MultiEntryParser.parse("rent 12,000 and wifi 1.2k")
        assertEquals(12000.0, r[0].amount, 0.0)
        assertEquals(1200.0, r[1].amount, 0.0)
    }
}

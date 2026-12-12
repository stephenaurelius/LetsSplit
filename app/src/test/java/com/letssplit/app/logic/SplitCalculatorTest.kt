package com.letssplit.app.logic

import com.letssplit.app.model.Bill
import com.letssplit.app.model.BillItem
import com.letssplit.app.model.Person
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitCalculatorTest {
    private val people = listOf(Person(0, "A"), Person(1, "B"))

    @Test
    fun unitsSplitOneItemByQuantity() {
        val item = BillItem(1, "Hakau", 93000.0, setOf(0, 1), qty = 3, units = mapOf(0 to 1, 1 to 2))
        val r = SplitCalculator.compute(Bill(people = people, items = listOf(item)))
        assertEquals(31000.0, r.shares[0].itemsSubtotal, 0.001)
        assertEquals(62000.0, r.shares[1].itemsSubtotal, 0.001)
        assertEquals("2x Hakau", r.shares[1].lines.single().label)
    }

    @Test
    fun noUnitsStaysEqualSplit() {
        val item = BillItem(1, "Hakau", 90000.0, setOf(0, 1), qty = 3)
        val r = SplitCalculator.compute(Bill(people = people, items = listOf(item)))
        assertEquals(45000.0, r.shares[0].itemsSubtotal, 0.001)
    }
}

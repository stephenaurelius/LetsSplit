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

    @Test
    fun shareTextListsTransferAccounts() {
        val item = BillItem(1, "Tea", 10000.0, setOf(0, 1))
        val bill = Bill(people = people, items = listOf(item))
        val text = ShareFormatter.format(
            bill, SplitCalculator.compute(bill),
            listOf(
                com.letssplit.app.model.BankAccount(holder = "Stephen", bank = "BCA", number = "123456"),
                com.letssplit.app.model.BankAccount(holder = "X", bank = "Hidden", number = "999", includeInShare = false),
            ),
        )
        assertEquals(true, text.contains("Transfer to") && text.contains("BCA") && text.contains("123456") && text.contains("STEPHEN - 123456"))
        assertEquals(false, text.contains("Hidden"))
    }
}

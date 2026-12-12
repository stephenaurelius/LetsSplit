package com.letssplit.app.logic

import com.letssplit.app.model.Bill
import com.letssplit.app.model.Person

data class ShareLine(val label: String, val amount: Double, val splitCount: Int)

data class PersonShare(
    val person: Person,
    val colorIndex: Int,
    val lines: List<ShareLine>,
    val itemsSubtotal: Double,
    val chargesShare: Double,
) {
    val total: Double get() = itemsSubtotal + chargesShare
}

data class SplitResult(
    val shares: List<PersonShare>,
    val itemsTotal: Double,
    val chargesTotal: Double,
) {
    val grandTotal: Double get() = itemsTotal + chargesTotal
}

object SplitCalculator {
    fun compute(bill: Bill): SplitResult {
        val people = bill.people
        if (people.isEmpty()) return SplitResult(emptyList(), 0.0, 0.0)

        val ids = people.map { it.id }.toSet()
        val lines = people.associate { it.id to mutableListOf<ShareLine>() }
        var assignedTotal = 0.0

        for (item in bill.items) {
            val who = item.assignees.filter { it in ids }
            if (who.isEmpty()) continue
            assignedTotal += item.price
            if (item.hasCustomUnits) {
                val totalUnits = who.sumOf { item.weightOf(it) }
                who.forEach { pid ->
                    val w = item.weightOf(pid)
                    lines.getValue(pid).add(ShareLine("${w}x ${item.name}", item.price * w / totalUnits, 1))
                }
            } else {
                val each = item.price / who.size
                who.forEach { pid -> lines.getValue(pid).add(ShareLine(item.label, each, who.size)) }
            }
        }

        val chargesTotal = bill.charges.sumOf { it.amount }
        val shares = people.mapIndexed { index, p ->
            val personLines = lines.getValue(p.id)
            val subtotal = personLines.sumOf { it.amount }
            // Tax/service/discount split in proportion to what each person ordered
            val charge = if (assignedTotal > 0) chargesTotal * subtotal / assignedTotal
            else chargesTotal / people.size
            PersonShare(p, index, personLines, subtotal, charge)
        }
        return SplitResult(shares, assignedTotal, chargesTotal)
    }
}

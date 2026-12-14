package com.letssplit.app.model

import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.round

@Serializable
data class Person(val id: Int, val name: String, val phone: String = "")

@Serializable
data class BillItem(
    val id: Long,
    val name: String,
    /** Line total (unit price x qty). */
    val price: Double,
    val assignees: Set<Int> = emptySet(),
    val qty: Int = 1,
    /** Units each person had (personId -> units). Missing people count as 1, so an empty map is an equal split. */
    val units: Map<Int, Int> = emptyMap(),
) {
    fun weightOf(personId: Int): Int = (units[personId] ?: 1).coerceAtLeast(1)
    val hasCustomUnits: Boolean get() = qty > 1 && units.isNotEmpty()
    val unitPrice: Double get() = if (qty > 1) price / qty else price
    val label: String get() = if (qty > 1) "${qty}x $name" else name
}

/** Tax, service charge or discount (negative). Shared proportionally. */
@Serializable
data class Charge(val id: Long, val name: String, val amount: Double)

@Serializable
data class Bill(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val people: List<Person> = emptyList(),
    val items: List<BillItem> = emptyList(),
    val charges: List<Charge> = emptyList(),
    val receiptTotal: Double? = null,
    val currencyCode: String = AppCurrency.DEFAULT.code,
) {
    val currency: AppCurrency
        get() = AppCurrency.fromCode(currencyCode)

    val usesDecimals: Boolean
        get() = currency.decimals > 0 || (items.map { it.price } + charges.map { it.amount })
            .any { abs(it - round(it)) > 0.001 }

    val displayTitle: String
        get() = title.ifBlank { defaultTitle(createdAt) }
}

const val MAX_PEOPLE = 20

fun defaultPersonName(index: Int): String =
    if (index < 26) "Person ${'A' + index}" else "Person ${index + 1}"

fun defaultTitle(time: Long): String =
    "Bill · " + SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(time))

fun formatDate(time: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(time))

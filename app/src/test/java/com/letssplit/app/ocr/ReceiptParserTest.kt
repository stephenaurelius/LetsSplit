package com.letssplit.app.ocr

import com.letssplit.app.model.AppCurrency
import com.letssplit.app.ocr.ReceiptParser.Line
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptParserTest {

    /** Builds one OCR line per text, stacked vertically. */
    private fun rows(vararg texts: String): List<Line> =
        texts.mapIndexed { i, t -> Line(t, i * 40, i * 40 + 30, 0) }

    private val header = arrayOf(
        "WARUNG SEDAP",
        "Jl. Sudirman No. 12",
        "Somestreet 89428",
        "Jakarta 12190",
        "Telp 021-5551234",
        "12/12/2026 20:58",
        "Table 5",
        "Order #10234",
    )

    @Test
    fun usdDecimalPricesAndTax() {
        val r = ReceiptParser.parse(
            rows(
                "Joe's Diner", "123 Main St", "Springfield 62704",
                "Burger \$12.50", "Fries 1,250.00", "Subtotal 1,262.50",
                "Sales Tax 8% 101.00", "Total 1,363.50",
            ),
            AppCurrency.USD,
        )
        assertEquals(listOf("Burger", "Fries"), r.items.map { it.name })
        assertEquals(12.5, r.items[0].price, 0.001)
        assertEquals(1250.0, r.items[1].price, 0.001)
        assertEquals(101.0, r.charges.sumOf { it.amount }, 0.001)
    }

    @Test
    fun eurCommaDecimals() {
        val r = ReceiptParser.parse(
            rows("Pizza 12,50", "Wein 1.250,00", "Total 1.262,50"),
            AppCurrency.EUR,
        )
        assertEquals(12.5, r.items[0].price, 0.001)
        assertEquals(1250.0, r.items[1].price, 0.001)
    }

    @Test
    fun bareIntegerIsNotPriceForDecimalCurrency() {
        val r = ReceiptParser.parse(
            rows("Burger \$12.50", "Fries \$4.00", "Total \$16.50", "Table 12"),
            AppCurrency.USD,
        )
        assertEquals(listOf("Burger", "Fries"), r.items.map { it.name })
    }

    @Test
    fun idrReceiptWithTrailingCurrencyAndIdRows() {
        val r = ReceiptParser.parse(
            rows(
                "ClubAvolta", "ACGK Soekarno-Hatta International", "Airport", "Djournal Coffee",
                "VAT# 66.518.796.9-019.000", "620400555 Merry", "WS#: 100015",
                "CHK 925493 TBL 39/1", "29 Oct'26", "Eat-In",
                "1 Nasi Goreng Kecombrang 131818", "1 Xtra Egg 9090", "1 Scrambled 0",
                "1 T/A Iced Tea Lychee M 53636", "BCA 231.119 IDR",
                "Subtotal 194.544 IDR", "ACGK Djournal Coffee 15.564 IDR",
                "PB1 10% 21.011 IDR", "Payment 231.119 IDR", "Change Due 0 IDR",
            )
        )
        assertEquals(
            listOf("Nasi Goreng Kecombrang", "Xtra Egg", "T/A Iced Tea Lychee M"),
            r.items.map { it.name.removePrefix("1 ") },
        )
        assertEquals(2, r.charges.size)
        assertEquals(36_575.0, r.charges.sumOf { it.amount }, 0.001)
    }

    @Test
    fun tallOcrBoxDoesNotMergeRows() {
        val lines = rows("Nasi Goreng 35.000", "Es Teh 8.000", "Mie Ayam 20.000", "Subtotal 63.000", "Total 63.000") +
            Line("Eat-In", 0, 400, 0)
        val r = ReceiptParser.parse(lines)
        assertEquals(3, r.items.size)
        assertEquals(63_000.0, r.total!!, 0.001)
    }

    @Test
    fun headerAndAddressAreIgnored() {
        val r = ReceiptParser.parse(
            rows(*header, "Nasi Goreng 35.000", "Es Teh 8.000", "Subtotal 43.000", "Total 43.000")
        )
        assertEquals(listOf("Nasi Goreng", "Es Teh"), r.items.map { it.name })
        assertEquals(43_000.0, r.total!!, 0.001)
    }

    @Test
    fun zipRowIsRejectedEvenWithoutStreetWord() {
        val r = ReceiptParser.parse(
            rows("Somestreet 89428", "Nasi Goreng 35.000", "Es Teh 8.000", "Total 43.000")
        )
        assertEquals(listOf("Nasi Goreng", "Es Teh"), r.items.map { it.name })
    }

    @Test
    fun serviceAndTaxWithPercentAreDetected() {
        val r = ReceiptParser.parse(
            rows(
                *header,
                "Nasi Goreng 100.000",
                "Es Teh 150.000",
                "Subtotal 250.000",
                "Service 5% 12.500",
                "PB1 (10%) 26.250",
                "Total 288.750",
                "Cash 300.000",
                "Change 11.250",
            )
        )
        assertEquals(2, r.items.size)
        assertEquals(listOf("Service 5%", "PB1 (10%)"), r.charges.map { it.name })
        assertEquals(listOf(12_500.0, 26_250.0), r.charges.map { it.amount })
        assertEquals(288_750.0, r.total!!, 0.001)
    }

    @Test
    fun chargeNameAndAmountOnSeparateRows() {
        val lines = listOf(
            Line("Nasi Goreng", 0, 30, 0), Line("100.000", 0, 30, 400),
            Line("Es Teh", 40, 70, 0), Line("150.000", 40, 70, 400),
            Line("Service Charge 5%", 80, 110, 0),
            Line("12.500", 120, 150, 400),
            Line("PB1 (10%)", 160, 190, 0),
            Line("Rp 26.250", 200, 230, 400),
            Line("Total", 240, 270, 0), Line("288.750", 240, 270, 400),
        )
        val r = ReceiptParser.parse(lines)
        assertEquals(2, r.items.size)
        assertEquals(listOf(12_500.0, 26_250.0), r.charges.map { it.amount })
    }

    @Test
    fun taxPrintedAfterTotalIsKept() {
        val r = ReceiptParser.parse(
            rows("Nasi Goreng 100.000", "Es Teh 50.000", "Total 150.000", "PPN 11% 16.500", "Cash 200.000")
        )
        assertEquals(1, r.charges.size)
        assertEquals(16_500.0, r.charges[0].amount, 0.001)
    }

    @Test
    fun taxIncludedInformationLineIsNotACharge() {
        val r = ReceiptParser.parse(
            rows(
                "Nasi Goreng 100.000",
                "Es Teh 10.000",
                "Total 110.000",
                "PPN included 10% 10.000",
                "Tax incl. 11% 10.900",
                "Cash 150.000",
            )
        )
        assertTrue(r.charges.isEmpty())
    }

    @Test
    fun inclusiveBreakdownAfterTotalWithoutKeywordIsDropped() {
        val r = ReceiptParser.parse(
            rows("Nasi Goreng 100.000", "Es Teh 10.000", "Total 110.000", "PPN 10% 10.000")
        )
        assertTrue(r.charges.isEmpty())
    }

    @Test
    fun duplicateTaxSummaryIsCountedOnce() {
        val r = ReceiptParser.parse(
            rows("Nasi Goreng 100.000", "Es Teh 50.000", "PPN 10% 15.000", "Total 165.000", "Tax 10% 15.000")
        )
        assertEquals(1, r.charges.size)
    }

    @Test
    fun discountIsNegativeCharge() {
        val r = ReceiptParser.parse(
            rows("Nasi Goreng 100.000", "Es Teh 50.000", "Diskon -10.000", "Subtotal 140.000", "Total 140.000")
        )
        assertEquals(-10_000.0, r.charges.single().amount, 0.001)
    }

    @Test
    fun itemNamesContainingMetadataWordsSurvive() {
        val r = ReceiptParser.parse(
            rows(
                "Order of Fries 20.000",
                "Time Out Burger 45.000",
                "Table Salt Fries 12.000",
                "Member Special Tea 9.000",
                "No Sugar Latte 28.000",
                "Total 114.000",
            )
        )
        assertEquals(5, r.items.size)
    }

    @Test
    fun paymentLinesAreIgnored() {
        val r = ReceiptParser.parse(
            rows("Nasi Goreng 35.000", "Es Teh 8.000", "Total 43.000", "Cash 50.000", "Kembali 7.000", "QRIS 43.000")
        )
        assertEquals(2, r.items.size)
        assertTrue(r.charges.isEmpty())
        assertEquals(43_000.0, r.total!!, 0.001)
    }

    @Test
    fun singleItemReceipt() {
        val r = ReceiptParser.parse(rows(*header, "Nasi Goreng 35.000", "Total 35.000"))
        assertEquals(1, r.items.size)
        assertFalse(r.items.any { it.name.contains("Somestreet") })
    }

    @Test
    fun emptyInput() {
        val r = ReceiptParser.parse(emptyList())
        assertTrue(r.items.isEmpty())
        assertNull(r.total)
    }

    @Test
    fun quantityRowUnderItemName() {
        val r = ReceiptParser.parse(
            rows(
                "Pacific Place", "Hakau 93.000", "3x @31.000", "Siomay 40.000", "12 items",
                "Subtotal : 133.000", "Service Charge : 7.315", "PBJT : 14.032", "Grand Total : 154.347",
            ),
            AppCurrency.IDR,
        )
        assertEquals(listOf("Hakau", "Siomay"), r.items.map { it.name })
        assertEquals(3, r.items[0].qty)
        assertEquals(93000.0, r.items[0].price, 0.001)
        assertEquals(1, r.items[1].qty)
        assertEquals(2, r.charges.size)
    }

    @Test
    fun printedUnitPriceIsMultiplied() {
        val r = ReceiptParser.parse(
            rows("Nasi Goreng 2 x 15.000", "Teh 8.000", "Subtotal 38.000", "Total 38.000"),
            AppCurrency.IDR,
        )
        assertEquals(2, r.items[0].qty)
        assertEquals(30000.0, r.items[0].price, 0.001)
    }
}

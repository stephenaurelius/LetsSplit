package com.letssplit.app.logic

import com.letssplit.app.model.AppCurrency
import com.letssplit.app.ocr.ReceiptParser
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

object Money {
    fun format(value: Double, decimals: Boolean = false, currency: AppCurrency = AppCurrency.DEFAULT): String {
        val digits = if (decimals) 2 else 0
        val symbols = DecimalFormatSymbols(Locale.ROOT).apply {
            decimalSeparator = currency.decimalSeparator
            groupingSeparator = currency.groupSeparator
        }
        val nf = DecimalFormat(if (decimals) "#,##0.00" else "#,##0", symbols).apply {
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }
        val sign = if (value < -0.004) "-" else ""
        val symbol = currency.symbol
        val gap = if (symbol.all { it.isLetter() }) " " else ""
        return "$sign$symbol$gap${nf.format(abs(value))}"
    }

    /** Parses user input like "25000", "25.000", "12.50", "Rp 1.250,50". */
    fun parse(input: String, currency: AppCurrency = AppCurrency.DEFAULT): Double? {
        val t = input.trim().replace(currency.trailingRegex, "").trim()
            .replace(Regex("(?i)rp|idr|\\s"), "")
        if (t.isEmpty()) return null
        val negative = t.startsWith("-")
        val value = ReceiptParser.parseAmount(t.removePrefix("-"), currency) ?: return null
        return if (negative) -value else value
    }

    /** Number for an edit field, without grouping. */
    fun plain(value: Double): String {
        val v = abs(value)
        return if (abs(v - round(v)) < 0.001) round(v).toLong().toString()
        else BigDecimal(v).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
}

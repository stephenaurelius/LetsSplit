package com.letssplit.app.ocr

import com.google.mlkit.vision.text.Text
import com.letssplit.app.model.AppCurrency
import kotlin.math.abs
import kotlin.math.max

/**
 * Turns OCR text into bill lines.
 *
 * 1. ML Kit returns text pieces with positions. Item names and prices are often
 *    detected as separate pieces, so pieces on the same horizontal row are joined.
 * 2. Each row ending in a price becomes an item, a charge (tax/service/discount),
 *    or is ignored (subtotal, cash, change, etc.).
 *
 * Handles Indonesian (25.000 / 1.250,50) and international (25,000 / 12.50) number formats.
 */
object ReceiptParser {

    data class Line(val text: String, val top: Int, val bottom: Int, val left: Int)
    data class Item(val name: String, val price: Double, val qty: Int = 1)
    data class ChargeLine(val name: String, val amount: Double)
    data class Result(val items: List<Item>, val charges: List<ChargeLine>, val total: Double?)

    private enum class Kind { ITEM, SKIP, SUBTOTAL, TOTAL, TAX, SERVICE, DISCOUNT }

    private val PRICE_AT_END =
        Regex("""(\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*-?\s*$""")
    private val QTY_TIMES_UNIT =
        Regex("""(\d{1,3})\s*[xX@]\s*(?:[Rr][Pp]\.?\s*|\p{Sc})?\s*[\d.,]+$""")
    private val AT_UNIT = Regex("""\s*@\s*(?:[Rr][Pp]\.?\s*|\p{Sc})?\s*[\d.,]+$""")
    private val NUMBER_TOKEN = Regex("""[\d.,]+""")
    private val LEADING_QTY_X = Regex("""^(\d{1,3})\s*[xX×](?!\p{L})\s*(?=\S)""")
    private val LEADING_QTY_BARE = Regex("""^([1-9]\d?)\s+(?=\p{L}{3})""")
    // "Nasi 2 x" before a unit price, e.g. "Nasi 2 x 15.000"
    private val TRAILING_QTY_X = Regex("""(?<!\d)(\d{1,3})\s*[xX×]\s*(?:[Rr][Pp]\.?\s*|\p{Sc})?$""")
    // A row holding only "3x @31.000" under an item name
    private val QTY_ROW = Regex("""^(\d{1,3})\s*[xX×]\s*\S?\s*(?:[Rr][Pp]\.?\s*)?([\d.,]+)$""")
    private val WHITESPACE = Regex("""\s+""")

    private fun words(vararg w: String): List<Regex> =
        w.map { Regex("(^|[^a-z])" + Regex.escape(it) + "($|[^a-z])") }

    private val SUBTOTAL = words("subtotal", "sub total", "sub-total")

    // Payment / summary rows that are never items or charges
    private val SKIP_STRONG = words(
        "cash", "tunai", "change", "kembali", "kembalian", "bayar", "pembayaran", "paid", "payment",
        "card", "debit", "credit", "qris", "gopay", "ovo", "shopeepay", "dpp", "rounding",
        "pembulatan", "total item", "total items", "total qty", "total pax",
        "bca", "bni", "bri", "mandiri", "cimb", "permata", "visa", "mastercard", "jcb", "amex",
        "linkaja", "dana", "e-money", "emoney", "flazz", "brizzi"
    )

    // Receipt metadata. Plain words that cannot be food/drink names.
    private val SKIP_META = words(
        "telp", "tel", "phone", "npwp", "kasir", "cashier", "invoice", "receipt", "struk",
        "customer", "pelanggan", "pax", "points", "poin", "tanggal", "tgl",
        "chk", "tbl", "ws", "trx", "ref", "ws#", "chk#"
    )

    // Ambiguous words (no, order, time, table, member...) only count as metadata in label form
    // such as "Order #12", "Table 5", "Time: 20:58", so items like "Order of Fries" survive.
    private val SKIP_LABELS = listOf(
        Regex("""(^|[^a-z])no\s*[:.#]"""),
        Regex("""(^|[^a-z])order\s*(no|id|number|type|[:#]|\d)"""),
        Regex("""(^|[^a-z])(time|jam|date)\s*[:\d]"""),
        Regex("""(^|[^a-z])(table|meja)\s*(no|number|[:#]|\d)"""),
        Regex("""(^|[^a-z])member\s*(id|no|card|number|[:#]|\d)"""),
        Regex("""(^|[^a-z])(guests?|covers)\s*[:\d]"""),
    )

    private val TAX = words(
        "tax", "pajak", "pbjt", "ppn", "pb1", "pb 1", "vat", "gst", "hst", "pst", "sales tax", "mwst", "iva", "tva"
    )
    private val SERVICE = words("service", "servis", "svc", "layanan", "service charge", "gratuity")
    private val DISCOUNT = words("discount", "diskon", "disc", "promo", "voucher", "potongan")
    private val TOTAL = words("total", "grand total", "jumlah", "amount due", "balance due", "tagihan")
    private val INCLUSIVE =
        words("incl", "include", "included", "including", "inclusive", "termasuk", "inc")

    // Header / address detection
    private val ADDRESS_WORDS = words(
        "jl", "jln", "jalan", "street", "rd", "road", "ave", "avenue", "blvd", "boulevard", "lane",
        "blok", "block", "kec", "kecamatan", "kel", "kelurahan", "kota", "kab", "kabupaten", "rt", "rw",
        "kav", "komplek", "kompleks", "perum", "gedung", "lantai", "zip", "postal", "kodepos", "kode pos",
        "post code", "po box", "fax"
    ) + Regex("""(^|[^a-z])st\.""")
    private val MONTH = Regex(
        """(^|[^a-z])(jan(uari|uary)?|feb(ruari|ruary)?|mar(et|ch)?|apr(il)?|mei|may|jun[ie]?|jul[iy]?|""" +
            """agu(stus)?|aug(ust)?|sep(t|tember)?|okt(ober)?|oct(ober)?|nov(ember)?|des(ember)?|dec(ember)?)($|[^a-z])"""
    )
    private val YEAR = Regex("""^(19|20|21)\d{2}$""")
    private val ZIP_LIKE = Regex("""^\d{5}$""")
    private val LONG_DIGITS = Regex("""^\d{8,}$""")
    private val TABLE_HEADER_WORDS =
        words("qty", "item", "items", "description", "deskripsi", "pesanan", "menu", "harga", "price", "amount")

    private val SUMMARY_KINDS = setOf(Kind.SUBTOTAL, Kind.TOTAL, Kind.TAX, Kind.SERVICE, Kind.DISCOUNT)
    private val INCLUSIVE_RATES = listOf(0.05, 0.07, 0.10, 0.11, 0.12, 0.15)

    private data class PriceMatch(val start: Int, val amount: Double, val token: String)
    private data class Entry(
        val kind: Kind,
        val name: String,
        val amount: Double,
        val header: Boolean,
        val zipLike: Boolean,
        val inclusive: Boolean,
        val qty: Int = 1,
    )
    private class Scan(val entries: List<Entry>, val itemsHint: Int)

    fun linesFrom(text: Text): List<Line> =
        text.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                Line(line.text, box.top, box.bottom, box.left)
            }
        }

    fun parse(lines: List<Line>, currency: AppCurrency = AppCurrency.DEFAULT): Result {
        val scan = readEntries(lines, currency)
        val entries = scan.entries.toMutableList()
        // The items region starts at the first run of item rows (header/address rows never qualify)
        // and ends at the first subtotal / total / tax / service row.
        var lenient = false
        var start = findStart(entries, scan.itemsHint, lenient = false)
        if (start == null) {
            lenient = true
            start = findStart(entries, scan.itemsHint, lenient = true)
        }
        val from = start ?: 0
        val end = (from until entries.size).firstOrNull {
            entries[it].kind in setOf(Kind.SUBTOTAL, Kind.TOTAL, Kind.TAX, Kind.SERVICE)
        } ?: entries.size

        val items = mutableListOf<Item>()
        if (start != null) {
            for (i in start until end) {
                val e = entries[i]
                if (e.kind != Kind.ITEM || e.header) continue
                items += Item(e.name, e.amount, e.qty)
            }
        }
        val itemsSum = items.sumOf { it.price }

        // Some receipts print the service charge under the outlet name (e.g. "ACGK Djournal Coffee 15.564")
        // between the subtotal and the payment rows. Those unlabeled amounts are charges, not items.
        if (start != null && end < entries.size && entries[end].kind == Kind.SUBTOTAL) {
            for (i in end + 1 until entries.size) {
                val e = entries[i]
                if (e.kind == Kind.SKIP || e.kind == Kind.TOTAL) break
                if (e.kind == Kind.ITEM && !e.header && !e.zipLike && e.amount < itemsSum) {
                    entries[i] = e.copy(kind = Kind.SERVICE)
                }
            }
        }

        val firstTotal = (from until entries.size).firstOrNull { entries[it].kind == Kind.TOTAL }
        val firstTotalAmount = firstTotal?.let { entries[it].amount }

        val charges = mutableListOf<ChargeLine>()
        val seen = mutableSetOf<String>()
        var chargesBeforeTotal = 0.0
        val late = mutableListOf<Pair<Entry, ChargeLine>>()
        for (i in from until entries.size) {
            val e = entries[i]
            if (e.kind != Kind.TAX && e.kind != Kind.SERVICE && e.kind != Kind.DISCOUNT) continue
            if (e.header || e.inclusive) continue
            // Same kind + amount twice is a summary repeating itself
            if (!seen.add("${e.kind}:${e.amount}")) continue
            val signed = if (e.kind == Kind.DISCOUNT) -e.amount else e.amount
            val charge = ChargeLine(e.name, signed)
            if (firstTotal != null && i > firstTotal) late += e to charge
            else {
                charges += charge
                chargesBeforeTotal += signed
            }
        }

        // Some receipts print tax/service after the total. Keep them unless they look like
        // an informational "already included" breakdown of that total.
        for ((e, charge) in late) {
            val t = firstTotalAmount
            if (t != null) {
                if (e.amount >= t) continue
                val tol = max(1.0, t * 0.002)
                val totalAlreadyMatches = abs(itemsSum + chargesBeforeTotal - t) <= tol
                if (e.kind != Kind.DISCOUNT && totalAlreadyMatches && looksIncluded(e.amount, t, tol)) continue
            }
            charges += charge
        }

        val totals = entries.filter { it.kind == Kind.TOTAL && !it.header }.map { it.amount }
        val expected = itemsSum + charges.sumOf { it.amount }
        val total = totals.firstOrNull { abs(it - expected) <= max(1.0, it * 0.002) } ?: totals.firstOrNull()
        return Result(items, charges, total)
    }

    /** True when [amount] equals the tax share contained in a tax-inclusive [total]. */
    private fun looksIncluded(amount: Double, total: Double, tol: Double): Boolean =
        INCLUSIVE_RATES.any { abs(amount - total * it / (1 + it)) <= tol }

    private fun readEntries(lines: List<Line>, currency: AppCurrency): Scan {
        val entries = mutableListOf<Entry>()
        var pending: String? = null
        var pendingQty = 1
        var hint = 0

        val rows = groupIntoRows(lines).map { it.replace(WHITESPACE, " ").trim() }.filter { it.isNotEmpty() }
        for (text in rows) {
            val qtyRow = QTY_ROW.find(text)
            if (qtyRow != null) {
                val q = qtyRow.groupValues[1].toIntOrNull()
                val unit = parseAmount(qtyRow.groupValues[2], currency)
                if (q != null && q in 1..999 && unit != null) {
                    val last = entries.lastOrNull()
                    if (pending != null) pendingQty = q
                    else if (last != null && last.kind == Kind.ITEM && !last.header) {
                        // The printed price is normally the line total; if it equals the unit price, scale it
                        val amount = if (q > 1 && abs(last.amount - unit) < 0.5) unit * q else last.amount
                        entries[entries.lastIndex] = last.copy(qty = q, amount = amount)
                    }
                    continue
                }
            }
            val price = extractPrice(text, currency)
            if (price == null) {
                // A name whose price might be on the next row
                pending = if (letters(text) >= 2) text else null
                pendingQty = 1
                // Column header such as "Qty Item Price" marks where the items begin
                if (pending != null && isItemsHeader(text)) hint = entries.size
                continue
            }

            var base = text.substring(0, price.start).replace(currency.trailingRegex, "").trim()
            var rowQty = 1
            if (letters(base) < 2) {
                // Row is only "2x @15.000" or similar: the name came from the row above
                val q = QTY_ROW.find("$base ${price.token}")?.groupValues?.get(1)?.toIntOrNull()
                rowQty = q ?: pendingQty
                base = pending ?: continue
            }
            pending = null
            pendingQty = 1

            val kind = classify(base)
            var qty = rowQty
            var amount = price.amount
            val name = if (kind == Kind.ITEM) {
                val parsed = cleanName(base, currency)
                if (parsed.qty != null) qty = parsed.qty
                if (parsed.priceIsUnit && qty > 1) amount = price.amount * qty
                parsed.name
            } else cleanLabel(base, currency)
            val plain = !price.token.contains('.') && !price.token.contains(',')
            val addressLike = ADDRESS_WORDS.any { it.containsMatchIn(base.lowercase()) } ||
                (plain && LONG_DIGITS.matches(price.token)) ||
                (plain && YEAR.matches(price.token) && MONTH.containsMatchIn(base.lowercase()))
            entries += Entry(
                kind = kind,
                name = name,
                amount = amount,
                qty = qty,
                header = addressLike,
                zipLike = plain && ZIP_LIKE.matches(price.token),
                inclusive = INCLUSIVE.any { it.containsMatchIn(base.lowercase()) },
            )
        }
        return Scan(entries, hint)
    }

    private fun isItemsHeader(text: String): Boolean {
        val n = text.lowercase().trim()
        return TABLE_HEADER_WORDS.count { it.containsMatchIn(n) } >= 2 || n == "items" || n == "pesanan"
    }

    private fun findStart(entries: List<Entry>, hint: Int, lenient: Boolean): Int? {
        fun isItem(e: Entry) = e.kind == Kind.ITEM && !e.header && (lenient || !e.zipLike)
        fun search(from: Int): Int? {
            for (i in from until entries.size) {
                if (!isItem(entries[i])) continue
                val next = (i + 1 until entries.size).map { entries[it] }
                    .firstOrNull { it.kind != Kind.SKIP && (it.kind != Kind.ITEM || isItem(it)) }
                if (next == null || isItem(next) || next.kind in SUMMARY_KINDS) return i
            }
            return null
        }
        return (if (hint > 0) search(hint) else null) ?: search(0)
    }

    /** Joins OCR lines that sit on the same visual row, left to right. */
    private fun groupIntoRows(lines: List<Line>): List<String> {
        if (lines.isEmpty()) return emptyList()
        val sorted = lines.sortedBy { (it.top + it.bottom) / 2 }
        // Tilted or multi-line OCR boxes can be very tall; cap heights at the typical line height
        // so one tall box cannot pull every row below it into a single row.
        val heights = lines.map { max(1, it.bottom - it.top) }.sorted()
        val cap = heights[heights.size / 2] * 1.5
        val rows = mutableListOf<MutableList<Line>>()
        for (line in sorted) {
            val center = (line.top + line.bottom) / 2.0
            val height = minOf(max(1, line.bottom - line.top).toDouble(), cap)
            val row = rows.lastOrNull()
            if (row != null) {
                val rowCenter = row.map { (it.top + it.bottom) / 2.0 }.average()
                val rowHeight = row.map { minOf((it.bottom - it.top).toDouble(), cap) }.average()
                if (abs(center - rowCenter) < max(height, rowHeight) * 0.5) {
                    row.add(line)
                    continue
                }
            }
            rows.add(mutableListOf(line))
        }
        return rows.map { row -> row.sortedBy { it.left }.joinToString(" ") { it.text.trim() } }
    }

    /** Returns the trailing price (start index, amount, raw token) or null. */
    private fun extractPrice(text: String, currency: AppCurrency): PriceMatch? {
        // "194.544 IDR" / "Rp 5.000": a currency marker after the number must not hide the price
        val body = text.replace(currency.trailingRegex, "").trimEnd()
        val match = PRICE_AT_END.find(body) ?: return null
        val start = match.range.first
        if (start > 0) {
            val prev = body[start - 1]
            // Reject dates, times, phone numbers: 12/12/2026, 20:58, 021-555
            if (prev.isDigit() || prev == '/' || prev == ':') return null
            if (prev == '-' && start >= 2 && body[start - 2].isDigit()) return null
        }
        val token = match.groupValues[1]
        val value = parseAmount(token, currency) ?: return null
        val hasSeparator = token.contains('.') || token.contains(',')
        val mentionsCurrency = currency.isMentionedIn(text)
        if (value <= 0 || value > 1_000_000_000) return null
        if (!hasSeparator && !mentionsCurrency) {
            // Currencies with cents always print them, so a bare integer is a qty, table no. or zip
            if (currency.decimals > 0 || value < 100) return null
        }
        return PriceMatch(start, value, token)
    }

    /** Label for tax/service/discount/total rows: no quantity handling, keeps "5%" / "(10%)". */
    private fun cleanLabel(raw: String, currency: AppCurrency): String =
        raw.replace(currency.trailingRegex, "").trim()
            .trimStart('*', '-', '.', '#', ' ')
            .trimEnd(':', '=', '-', '.', ',', ' ')

    private class Cleaned(val name: String, val qty: Int?, val priceIsUnit: Boolean)

    private fun cleanName(raw: String, currency: AppCurrency): Cleaned {
        var s = raw.trim()
        s = s.replace(currency.trailingRegex, "").trim().trimEnd(':', '=', '-', '.', ',', ' ')

        var qty: Int? = null
        var priceIsUnit = false
        val unitQty = TRAILING_QTY_X.find(s)
        val qtyMatch = QTY_TIMES_UNIT.find(s)
        if (unitQty != null) {
            // "Nasi 2 x 15.000": the printed price is for one unit
            qty = unitQty.groupValues[1].toIntOrNull()
            priceIsUnit = true
            s = s.substring(0, unitQty.range.first).trim()
        } else if (qtyMatch != null) {
            qty = qtyMatch.groupValues[1].toIntOrNull()
            s = s.substring(0, qtyMatch.range.first).trim()
        } else {
            s = s.replace(AT_UNIT, "").trim()
            // Columns like "Nasi Goreng 2 15.000" -> qty 2, drop unit price
            val tokens = s.split(' ').toMutableList()
            val trailing = mutableListOf<String>()
            while (tokens.size > 1 && NUMBER_TOKEN.matches(tokens.last())) {
                trailing.add(0, tokens.removeAt(tokens.lastIndex))
            }
            if (trailing.isNotEmpty()) {
                qty = trailing.first().toIntOrNull()?.takeIf { it in 1..99 }
                s = tokens.joinToString(" ")
            }
        }

        s = s.trim().trimStart('*', '-', '.', '#', ' ').trimEnd(':', '-', ' ')
        // Leading quantity: "2x Nasi" or "2 Nasi"
        val lead = LEADING_QTY_X.find(s) ?: LEADING_QTY_BARE.find(s)
        if (lead != null) {
            qty = lead.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 } ?: qty
            s = s.substring(lead.range.last + 1).trim()
        }
        return Cleaned(s, qty?.takeIf { it >= 1 }, priceIsUnit)
    }

    private fun classify(name: String): Kind {
        val n = name.lowercase()
        return when {
            // "VAT# 66.518...", "WS#: 100015": an id label, never a tax or an item
            Regex("""[a-z]#""").containsMatchIn(n) -> Kind.SKIP
            SUBTOTAL.any { it.containsMatchIn(n) } -> Kind.SUBTOTAL
            SKIP_STRONG.any { it.containsMatchIn(n) } -> Kind.SKIP
            // "Total (incl. tax)" is a total, not a tax line
            TOTAL.any { it.containsMatchIn(n) } && INCLUSIVE.any { it.containsMatchIn(n) } -> Kind.TOTAL
            TAX.any { it.containsMatchIn(n) } -> Kind.TAX
            SERVICE.any { it.containsMatchIn(n) } -> Kind.SERVICE
            DISCOUNT.any { it.containsMatchIn(n) } -> Kind.DISCOUNT
            TOTAL.any { it.containsMatchIn(n) } -> Kind.TOTAL
            SKIP_META.any { it.containsMatchIn(n) } || SKIP_LABELS.any { it.containsMatchIn(n) } -> Kind.SKIP
            else -> Kind.ITEM
        }
    }

    private fun letters(s: String) = s.count { it.isLetter() }

    /**
     * "25.000" -> 25000, "25,000" -> 25000, "12.50" -> 12.5,
     * "1.250,50" -> 1250.5, "1,250.50" -> 1250.5
     */
    fun parseAmount(raw: String, currency: AppCurrency = AppCurrency.DEFAULT): Double? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        val normalized = when {
            lastDot >= 0 && lastComma >= 0 ->
                if (lastDot > lastComma) s.replace(",", "")
                else s.replace(".", "").replace(',', '.')
            lastDot >= 0 || lastComma >= 0 -> {
                val sep = if (lastDot >= 0) '.' else ','
                val parts = s.split(sep)
                val groupOfThree = parts.last().length == 3
                val isGrouping = when {
                    parts.size > 2 -> true
                    !groupOfThree -> false
                    // "12.500": for currencies with decimals only the group separator means thousands
                    currency.decimals > 0 -> sep != currency.decimalSeparator
                    else -> true
                }
                if (isGrouping) s.replace(sep.toString(), "") else s.replace(sep, '.')
            }
            else -> s
        }
        return normalized.toDoubleOrNull()
    }
}

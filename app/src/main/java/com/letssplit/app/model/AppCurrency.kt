package com.letssplit.app.model

/**
 * Currency chosen before scanning. It drives how receipt numbers are read
 * (decimal vs thousands separators, whether prices carry decimals) and how amounts are shown.
 */
enum class AppCurrency(
    val code: String,
    val label: String,
    val symbol: String,
    /** Digits after the decimal separator on a typical receipt. */
    val decimals: Int,
    val decimalSeparator: Char,
    val groupSeparator: Char,
    /** Other spellings that may be printed next to prices (matched case-insensitively). */
    aliases: List<String> = emptyList(),
) {
    IDR("IDR", "Indonesian Rupiah", "Rp", 0, ',', '.', listOf("rp")),
    USD("USD", "US Dollar", "$", 2, '.', ','),
    EUR("EUR", "Euro", "€", 2, ',', '.'),
    GBP("GBP", "British Pound", "£", 2, '.', ','),
    SGD("SGD", "Singapore Dollar", "S$", 2, '.', ',', listOf("$")),
    MYR("MYR", "Malaysian Ringgit", "RM", 2, '.', ',', listOf("rm")),
    AUD("AUD", "Australian Dollar", "A$", 2, '.', ',', listOf("$")),
    THB("THB", "Thai Baht", "฿", 2, '.', ',', listOf("baht")),
    PHP("PHP", "Philippine Peso", "₱", 2, '.', ',', listOf("php")),
    INR("INR", "Indian Rupee", "₹", 2, '.', ',', listOf("rs")),
    JPY("JPY", "Japanese Yen", "¥", 0, '.', ',', listOf("円")),
    KRW("KRW", "South Korean Won", "₩", 0, '.', ',', listOf("원")),
    VND("VND", "Vietnamese Dong", "₫", 0, ',', '.', listOf("vnd", "đ"));

    private val wordSpellings: List<String>
    private val otherSpellings: List<String>

    /** A currency marker at the end of text, e.g. "Rp", "IDR.", "$", "RM". */
    val trailingRegex: Regex
    private val mentionRegex: Regex

    init {
        val all = (listOf(symbol, code) + aliases).distinct()
        wordSpellings = all.filter { s -> s.all { it.isLetter() && it.code < 128 } }
        otherSpellings = all - wordSpellings.toSet()
        fun alt(list: List<String>) = list.joinToString("|") { Regex.escape(it) }
        val words = "(?<![a-z])(?:${alt(wordSpellings)})"
        val others = if (otherSpellings.isEmpty()) "" else "|${alt(otherSpellings)}"
        trailingRegex = Regex("(?i)(?:$words\\.?$others)\\s*$")
        mentionRegex = Regex("(?i)(?:$words(?![a-z])$others)")
    }

    /** True when [text] prints this currency's symbol or code. */
    fun isMentionedIn(text: String): Boolean = mentionRegex.containsMatchIn(text)

    val display: String get() = "$code · $symbol"

    companion object {
        val DEFAULT = IDR
        fun fromCode(code: String?): AppCurrency = entries.firstOrNull { it.code == code } ?: DEFAULT
        fun fromCodeOrNull(code: String?): AppCurrency? = entries.firstOrNull { it.code == code }
    }
}

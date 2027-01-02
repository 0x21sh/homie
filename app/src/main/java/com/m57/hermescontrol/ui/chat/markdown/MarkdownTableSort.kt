package com.m57.hermescontrol.ui.chat.markdown

import java.math.BigDecimal
import java.text.CollationKey
import java.text.Collator
import java.text.DateFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Locale

internal data class MarkdownTableSort(
    val column: Int,
    val descending: Boolean = false,
)

internal fun MarkdownTableSort?.nextSort(column: Int): MarkdownTableSort? =
    when {
        this?.column != column -> MarkdownTableSort(column)
        descending -> null
        else -> MarkdownTableSort(column, true)
    }

private data class CellKey(
    val amount: BigDecimal? = null,
    val date: Long? = null,
    val text: CollationKey? = null,
) {
    val group =
        when {
            amount != null -> 0
            date != null -> 1
            text != null -> 2
            else -> 3
        }
}

private val currency = Regex("""(?:\p{Sc}|USD|EUR|GBP|JPY|CHF|CAD|AUD|INR|CNY)""")
private val isoDate = Regex("""\d{4}-\d{2}-\d{2}""")

// #176 Markdown has no type metadata. Parse whole cells only. Currency is face value, without FX.
private class CellParser(
    locale: Locale,
) {
    private val collator = Collator.getInstance(locale)
    private val symbols = DecimalFormatSymbols.getInstance(locale)
    private val group = symbols.groupingSeparator
    private val decimal = symbols.decimalSeparator
    private val number =
        Regex(
            """[+-]?(?:0|[1-9]\d*|[1-9]\d{0,2}(?:\Q$group\E\d{3})+)(?:\Q$decimal\E\d+)?""",
        )
    private val iso = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    private val local = DateFormat.getDateInstance(DateFormat.SHORT, locale).apply { isLenient = false }

    fun key(raw: String): CellKey {
        val value = raw.trim()
        if (value.isEmpty()) return CellKey()
        val digits =
            currency.matchAt(value, 0)?.let { value.substring(it.value.length).trimStart() }
                ?: currency
                    .find(value)
                    ?.takeIf { it.range.last == value.lastIndex }
                    ?.let { value.substring(0, it.range.first).trimEnd() } ?: value
        if (number.matches(digits)) {
            return CellKey(amount = digits.replace(group.toString(), "").replace(decimal, '.').toBigDecimal())
        }
        if (value.first().isDigit() && value.count { !it.isDigit() } >= 2) {
            val format = if (isoDate.matches(value)) iso else local
            val position = java.text.ParsePosition(0)
            val date = format.parse(value, position)
            if (date != null && position.index == value.length) return CellKey(date = date.time)
        }
        return CellKey(text = collator.getCollationKey(value))
    }
}

// Fixed groups in either direction. Stable sorting always starts from the original message.
internal fun MarkdownTableSort.sortedRows(
    rows: List<List<String>>,
    locale: Locale,
): List<List<String>> {
    val parser = CellParser(locale)
    return rows
        .map { it to parser.key(it.getOrNull(column).orEmpty()) }
        .sortedWith { (_, a), (_, b) ->
            if (a.group != b.group) {
                a.group.compareTo(b.group)
            } else {
                val order =
                    when (a.group) {
                        0 -> compareValues(a.amount, b.amount)
                        1 -> compareValues(a.date, b.date)
                        else -> compareValues(a.text, b.text)
                    }
                if (descending) -order else order
            }
        }.map { it.first }
}

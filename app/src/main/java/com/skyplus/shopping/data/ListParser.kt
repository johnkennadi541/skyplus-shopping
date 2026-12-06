package com.skyplus.shopping.data

/**
 * Turns pasted text into shopping items.
 *
 * One item per line. Bullets, numbers and trailing quantities are understood:
 *   "Tomato 2 kg"    -> Tomato, 2, kg
 *   "1. Milk"        -> Milk, 1, pcs
 *   "- Milk powder 500 g" -> Milk powder, 500, g
 * Anything that does not look like a quantity keeps the whole line as the name.
 */
object ListParser {

    data class ParsedItem(
        val name: String,
        val quantity: Double,
        val unit: String,
        val category: String = ShoppingCategory.PANTRY.key
    )

    private val quantityPattern = Regex(
        """^(.+?)[\s\-–:]*(\d+(?:[.,]\d+)?)\s*(kg|kgs|g|gm|l|ltr|ml|pcs|pc|pack|pk|dozen|dz)?$""",
        RegexOption.IGNORE_CASE
    )

    private val numberingPattern = Regex("""^\d+[.)]\s*""")

    fun parse(raw: String): List<ParsedItem> = raw.lines().mapNotNull { line ->
        var text = line.trim()
        if (text.isEmpty() || text.startsWith("#")) return@mapNotNull null

        text = text.trimStart('-', '•', '*', '·', '+').trim()
        text = text.replace(numberingPattern, "").trim()
        if (text.isEmpty()) return@mapNotNull null

        val match = quantityPattern.find(text)
        if (match == null) {
            ParsedItem(name = text, quantity = 1.0, unit = ShoppingUnit.PCS.key)
        } else {
            val name = match.groupValues[1].trim().trimEnd('-', ':', '–', '—').trim()
            val quantity = match.groupValues[2].replace(',', '.').toDoubleOrNull() ?: 1.0
            ParsedItem(
                name = name.ifBlank { text },
                quantity = if (quantity > 0.0) quantity else 1.0,
                unit = mapUnit(match.groupValues[3])
            )
        }
    }

    private fun mapUnit(raw: String): String = when (raw.lowercase()) {
        "kg", "kgs" -> ShoppingUnit.KG.key
        "g", "gm" -> ShoppingUnit.GRAM.key
        "l", "ltr" -> ShoppingUnit.LITRE.key
        "ml" -> ShoppingUnit.ML.key
        "pack", "pk" -> ShoppingUnit.PACK.key
        "dozen", "dz" -> ShoppingUnit.DOZEN.key
        else -> ShoppingUnit.PCS.key
    }
}

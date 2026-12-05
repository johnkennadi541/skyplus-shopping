package com.skyplus.shopping.data

/** Units a list line can use. [key] is what the database stores. */
enum class ShoppingUnit(val key: String) {
    PCS("pcs"),
    KG("kg"),
    GRAM("g"),
    LITRE("l"),
    ML("ml"),
    PACK("pack"),
    DOZEN("dozen");

    companion object {
        fun fromKey(key: String): ShoppingUnit = entries.firstOrNull { it.key == key } ?: PCS
    }
}

/** Supermarket aisles. [key] is what the database stores. */
enum class ShoppingCategory(val key: String) {
    VEGETABLES("vegetables"),
    FRUITS("fruits"),
    DAIRY("dairy"),
    PANTRY("pantry"),
    HOUSEHOLD("household"),
    OTHER("other");

    companion object {
        fun fromKey(key: String): ShoppingCategory = entries.firstOrNull { it.key == key } ?: OTHER
    }
}

/** When the household needs the item. A subtle badge, never a hard rule. */
enum class ShoppingPriority(val key: String) {
    ANYTIME("anytime"),
    TODAY("today"),
    THIS_WEEK("this_week");

    companion object {
        fun fromKey(key: String): ShoppingPriority =
            entries.firstOrNull { it.key == key } ?: ANYTIME
    }
}

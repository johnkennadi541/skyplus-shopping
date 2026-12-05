package com.skyplus.shopping.ui

import com.skyplus.shopping.R
import com.skyplus.shopping.data.ShoppingItem
import java.text.NumberFormat
import java.util.Locale

private val indianCurrency: NumberFormat =
    NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

/** 1250.5 -> "₹1,250.50" */
fun Double.asRupees(): String = "₹" + indianCurrency.format(this)

/** Maps the stored category key to its Tamil label resource. */
fun categoryLabelRes(category: String): Int = when (category) {
    ShoppingItem.CATEGORY_GROCERY -> R.string.category_grocery
    ShoppingItem.CATEGORY_VEGETABLES -> R.string.category_vegetables
    ShoppingItem.CATEGORY_DAIRY -> R.string.category_dairy
    ShoppingItem.CATEGORY_HOUSEHOLD -> R.string.category_household
    ShoppingItem.CATEGORY_OTHER -> R.string.category_other
    else -> R.string.category_general
}

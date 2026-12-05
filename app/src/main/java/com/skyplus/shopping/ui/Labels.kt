package com.skyplus.shopping.ui

import androidx.annotation.StringRes
import com.skyplus.shopping.R
import com.skyplus.shopping.data.ShoppingCategory
import com.skyplus.shopping.data.ShoppingPriority
import com.skyplus.shopping.data.ShoppingUnit
import java.text.NumberFormat
import java.util.Locale

private val indianCurrency: NumberFormat =
    NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

/** 1250.5 -> "₹1,250.50" */
fun Double.asRupees(): String = "₹" + indianCurrency.format(this)

/** 2.0 -> "2", 1.5 -> "1.5" */
fun formatQuantity(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.forLanguageTag("en-IN"), "%.2f", value).trimEnd('0').trimEnd('.')

@StringRes
fun categoryLabelRes(key: String): Int = when (ShoppingCategory.fromKey(key)) {
    ShoppingCategory.VEGETABLES -> R.string.category_vegetables
    ShoppingCategory.FRUITS -> R.string.category_fruits
    ShoppingCategory.DAIRY -> R.string.category_dairy
    ShoppingCategory.PANTRY -> R.string.category_pantry
    ShoppingCategory.HOUSEHOLD -> R.string.category_household
    ShoppingCategory.OTHER -> R.string.category_other
}

@StringRes
fun priorityLabelRes(key: String): Int = when (ShoppingPriority.fromKey(key)) {
    ShoppingPriority.ANYTIME -> R.string.priority_anytime
    ShoppingPriority.TODAY -> R.string.priority_today
    ShoppingPriority.THIS_WEEK -> R.string.priority_this_week
}

@StringRes
fun unitLabelRes(key: String): Int = when (ShoppingUnit.fromKey(key)) {
    ShoppingUnit.PCS -> R.string.unit_pcs
    ShoppingUnit.KG -> R.string.unit_kg
    ShoppingUnit.GRAM -> R.string.unit_g
    ShoppingUnit.LITRE -> R.string.unit_l
    ShoppingUnit.ML -> R.string.unit_ml
    ShoppingUnit.PACK -> R.string.unit_pack
    ShoppingUnit.DOZEN -> R.string.unit_dozen
}

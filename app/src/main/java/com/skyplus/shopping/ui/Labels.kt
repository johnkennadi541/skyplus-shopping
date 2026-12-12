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

/**
 * The label for a category, including one the user invented.
 *
 * A custom category is stored as its own name in the key - "spices", "pet food" - so the fallback
 * here is the key itself rather than "Other". Showing "Other" for a category someone deliberately
 * named would lose the only information that category carries.
 */
@androidx.compose.runtime.Composable
fun categoryLabel(key: String): String {
    // fromKey() falls back to OTHER for anything unknown, so the key is matched directly here -
    // otherwise a custom category would be labelled "Other" and lose the name its owner gave it.
    val known = ShoppingCategory.entries.firstOrNull { it.key == key }
    return if (known == null) {
        key.replaceFirstChar { it.uppercase() }
    } else {
        androidx.compose.ui.res.stringResource(categoryLabelRes(key))
    }
}

/** The icon for a category, with a question mark for anything the user invented. */
@androidx.annotation.DrawableRes
fun categoryIconRes(key: String): Int = when (ShoppingCategory.entries.firstOrNull { it.key == key }) {
    ShoppingCategory.VEGETABLES -> R.drawable.ic_cat_veg
    ShoppingCategory.FRUITS -> R.drawable.ic_cat_fruit
    ShoppingCategory.DAIRY -> R.drawable.ic_cat_dairy
    ShoppingCategory.PANTRY -> R.drawable.ic_cat_pantry
    ShoppingCategory.HOUSEHOLD -> R.drawable.ic_cat_household
    else -> R.drawable.ic_cat_other
}

/**
 * The greeting for the time of day.
 *
 * It lives here rather than in one screen because Home and the list both greet, and two screens
 * disagreeing about whether it is afternoon is exactly the kind of drift this file exists to stop.
 */
@androidx.compose.runtime.Composable
@androidx.annotation.StringRes
fun greetingRes(): Int {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> R.string.greeting_morning
        hour < 18 -> R.string.greeting_afternoon
        else -> R.string.greeting_evening
    }
}

/** The same greeting with no name to put in it, for someone who has not set one yet. */
@androidx.compose.runtime.Composable
@androidx.annotation.StringRes
fun partOfDayRes(): Int {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> R.string.greeting_anonymous_morning
        hour < 18 -> R.string.greeting_anonymous_afternoon
        else -> R.string.greeting_anonymous_evening
    }
}

/**
 * "Today", "Yesterday", or a date. A divider that says 09/12/2026 every time helps nobody.
 *
 * Shared by the chat and the notifications feed: two screens that group by day must group the same
 * way, or the same message sits under different headings depending on which screen you opened.
 *
 * The words are still hardcoded English, as they were in the chat. Turning them into resources is
 * part of the Tamil pass, which needs values-ta as a whole and is its own decision.
 */
fun dayLabel(millis: Long): String {
    val now = java.util.Calendar.getInstance()
    val then = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    val sameYear = now.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR)
    return when {
        sameDay(millis, System.currentTimeMillis()) -> "Today"
        sameDay(millis, System.currentTimeMillis() - 86_400_000L) -> "Yesterday"
        sameYear -> java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault())
            .format(java.util.Date(millis))
        else -> java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
            .format(java.util.Date(millis))
    }
}

/** True when two timestamps fall on the same calendar day. Shared with the chat's day dividers. */
fun sameDay(a: Long, b: Long): Boolean {
    val first = java.util.Calendar.getInstance().apply { timeInMillis = a }
    val second = java.util.Calendar.getInstance().apply { timeInMillis = b }
    return first.get(java.util.Calendar.YEAR) == second.get(java.util.Calendar.YEAR) &&
        first.get(java.util.Calendar.DAY_OF_YEAR) == second.get(java.util.Calendar.DAY_OF_YEAR)
}

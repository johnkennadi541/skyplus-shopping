package com.skyplus.shopping.data

/** Short codes the two members use to link the same household list. */
object HouseholdCodes {

    const val LENGTH = 6

    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generate(): String = (1..LENGTH).map { ALPHABET.random() }.joinToString("")

    fun normalise(input: String): String =
        input.trim().uppercase().filter { it in ALPHABET }.take(LENGTH)

    fun isValid(input: String): Boolean = normalise(input).length == LENGTH
}

package com.skyplus.shopping.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The split, tested where it matters: the arithmetic.
 *
 * These are the cases that go wrong in expense apps, in the order they usually go wrong.
 */
class SplitCalculatorTest {

    private fun expense(
        id: String,
        amount: Long,
        paidBy: String
    ) = Expense(id = id, householdId = "H1", description = "d", amountMinor = amount, paidBy = paidBy)

    private fun share(expenseId: String, member: String, amount: Long) =
        ExpenseShare(expenseId = expenseId, memberKey = member, shareMinor = amount)

    @Test
    fun `equal split never loses a paisa`() {
        val shares = SplitCalculator.splitEqually(10_000L, listOf("a", "b", "c"))
        assertEquals(10_000L, shares.values.sum())
        assertEquals(3, shares.size)
        // the extra paisa lands on exactly one person, not in the bin
        assertEquals(listOf(3334L, 3333L, 3333L), listOf(shares["a"], shares["b"], shares["c"]))
    }

    @Test
    fun `equal split of a single participant is the whole amount`() {
        val shares = SplitCalculator.splitEqually(4_999L, listOf("a"))
        assertEquals(mapOf("a" to 4_999L), shares)
    }

    @Test
    fun `balances always add to zero`() {
        val e1 = expense("e1", 30_000L, "a")
        val e2 = expense("e2", 12_000L, "b")
        val shares = mapOf(
            "e1" to listOf(share("e1", "a", 10_000L), share("e1", "b", 10_000L), share("e1", "c", 10_000L)),
            "e2" to listOf(share("e2", "a", 6_000L), share("e2", "b", 6_000L))
        )
        val balances = SplitCalculator.balances(listOf(e1, e2), shares)
        assertEquals(0L, balances.sumOf { it.netMinor })
    }

    @Test
    fun `the payer who owes nothing is owed the whole amount`() {
        val e = expense("e1", 9_000L, "a")
        val shares = mapOf(
            "e1" to listOf(share("e1", "a", 3_000L), share("e1", "b", 3_000L), share("e1", "c", 3_000L))
        )
        val balances = SplitCalculator.balances(listOf(e), shares)
        assertEquals(6_000L, balances.first { it.memberKey == "a" }.netMinor)
        assertEquals(-3_000L, balances.first { it.memberKey == "b" }.netMinor)
        assertEquals(-3_000L, balances.first { it.memberKey == "c" }.netMinor)
    }

    @Test
    fun `settlements clear every balance`() {
        val balances = listOf(
            SplitCalculator.Balance("a", 6_000L),
            SplitCalculator.Balance("b", -3_000L),
            SplitCalculator.Balance("c", -3_000L)
        )
        val settlements = SplitCalculator.settlements(balances)
        assertEquals(6_000L, settlements.sumOf { it.amountMinor })
        // each debtor pays exactly what they owe
        assertEquals(3_000L, settlements.filter { it.from == "b" }.sumOf { it.amountMinor })
        assertEquals(3_000L, settlements.filter { it.from == "c" }.sumOf { it.amountMinor })
    }

    @Test
    fun `a settled group produces no settlements`() {
        assertTrue(SplitCalculator.settlements(emptyList()).isEmpty())
        assertTrue(
            SplitCalculator.settlements(listOf(SplitCalculator.Balance("a", 0L))).isEmpty()
        )
    }

    @Test
    fun `one debtor paying two creditors stays within the debt`() {
        val balances = listOf(
            SplitCalculator.Balance("a", 5_000L),
            SplitCalculator.Balance("b", 2_500L),
            SplitCalculator.Balance("c", -7_500L)
        )
        val settlements = SplitCalculator.settlements(balances)
        assertEquals(7_500L, settlements.sumOf { it.amountMinor })
        assertTrue(settlements.all { it.from == "c" })
    }
}

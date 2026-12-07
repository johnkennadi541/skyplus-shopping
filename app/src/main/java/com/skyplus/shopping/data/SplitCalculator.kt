package com.skyplus.shopping.data

/**
 * Turns a list of expenses into "who owes whom".
 *
 * Pure Kotlin on purpose: no Room, no Android, no coroutines. Money arithmetic is the part of this
 * feature that must be right, and it is far easier to prove right when it can be tested on its own.
 *
 * Everything is in minor units (paise) as Long. Nothing here ever sees a Double.
 */
object SplitCalculator {

    /** What one person's position looks like: positive means they are owed, negative means they owe. */
    data class Balance(val memberKey: String, val netMinor: Long) {
        val isSettled: Boolean
            get() = netMinor == 0L
    }

    /** One payment that settles part of a debt. */
    data class Settlement(val from: String, val to: String, val amountMinor: Long)

    /**
     * Divides an amount equally, giving the leftover paise to the first people in the list.
     *
     * ₹100 between 3 people is ₹33.33 each and one paisa over. The naive answer loses that paisa;
     * this one puts it on someone's share, so the shares always add back up to the total. A split
     * that does not add up is the single most common bug in expense apps.
     */
    fun splitEqually(amountMinor: Long, participants: List<String>): Map<String, Long> {
        if (participants.isEmpty() || amountMinor == 0L) return emptyMap()
        val count = participants.size
        val base = amountMinor / count
        val remainder = (amountMinor % count).toInt()
        return participants.mapIndexed { index, member ->
            member to base + if (index < remainder) 1L else 0L
        }.toMap()
    }

    /**
     * Net position per member across every expense.
     *
     * The payer is credited the whole amount; each participant is debited their share. Summing that
     * across expenses gives one number per person, and the whole set always adds to zero - which is
     * the check that the arithmetic is sound.
     */
    fun balances(
        expenses: List<Expense>,
        sharesByExpense: Map<String, List<ExpenseShare>>,
    ): List<Balance> {
        val net = mutableMapOf<String, Long>()
        expenses.forEach { expense ->
            net[expense.paidBy] = (net[expense.paidBy] ?: 0L) + expense.amountMinor
            sharesByExpense[expense.id].orEmpty().forEach { share ->
                net[share.memberKey] = (net[share.memberKey] ?: 0L) - share.shareMinor
            }
        }
        return net.entries
            .filter { it.value != 0L }
            .sortedByDescending { it.value }
            .map { Balance(it.key, it.value) }
    }

    /**
     * The fewest payments that clear the balances.
     *
     * Greedy: the largest debtor pays the largest creditor, repeatedly. It is not always the
     * theoretical minimum, but it is within one payment of it for the sizes a household deals with,
     * and it is explainable - which matters more than optimality when someone is being asked to pay.
     */
    fun settlements(balances: List<Balance>): List<Settlement> {
        val debtors = balances.filter { it.netMinor < 0 }.map { it.memberKey to -it.netMinor }.toMutableList()
        val creditors = balances.filter { it.netMinor > 0 }.map { it.memberKey to it.netMinor }.toMutableList()

        val result = mutableListOf<Settlement>()
        var d = 0
        var c = 0
        while (d < debtors.size && c < creditors.size) {
            val (debtor, owes) = debtors[d]
            val (creditor, isOwed) = creditors[c]
            val amount = minOf(owes, isOwed)
            if (amount > 0) result.add(Settlement(from = debtor, to = creditor, amountMinor = amount))

            val remainingDebt = owes - amount
            val remainingCredit = isOwed - amount
            if (remainingDebt == 0L) d++ else debtors[d] = debtor to remainingDebt
            if (remainingCredit == 0L) c++ else creditors[c] = creditor to remainingCredit
        }
        return result
    }
}

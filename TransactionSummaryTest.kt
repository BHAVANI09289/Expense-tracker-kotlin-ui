package com.swynex.expensetracker.domain

import com.swynex.expensetracker.data.TransactionEntity
import com.swynex.expensetracker.data.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionSummaryTest {
    @Test
    fun balanceIsIncomeMinusExpenses() {
        val result = summarize(
            listOf(
                TransactionEntity(amount = 20_000.0, type = TransactionType.INCOME, category = "Salary", date = 1),
                TransactionEntity(amount = 5_000.0, type = TransactionType.EXPENSE, category = "Food", date = 2)
            )
        )

        assertEquals(20_000.0, result.income, 0.0)
        assertEquals(5_000.0, result.expenses, 0.0)
        assertEquals(15_000.0, result.balance, 0.0)
    }
}

package com.diaadia.app.logic

import com.diaadia.app.data.FinanceAccount
import com.diaadia.app.data.FinanceAccountKind
import com.diaadia.app.data.FinanceBudget
import com.diaadia.app.data.FinanceFrequency
import com.diaadia.app.data.FinanceRecurring
import com.diaadia.app.data.FinanceTransaction
import com.diaadia.app.data.FinanceTxType
import com.diaadia.app.data.SavingsGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinanceTest {

    @Test
    fun parseAndFormatMoneyExactCents() {
        assertEquals(1250L, parseMoneyCents("12,50"))
        assertEquals(1250L, parseMoneyCents("12.50"))
        assertEquals(123456L, parseMoneyCents("1.234,56 €"))
        assertEquals(123456L, parseMoneyCents("$1,234.56"))
        assertEquals(10000L, parseMoneyCents("100"))
        assertNull(parseMoneyCents("-50", allowNegative = false))
        assertEquals(-5000L, parseMoneyCents("-50", allowNegative = true))
        assertNull(parseMoneyCents(""))
        assertNull(parseMoneyCents("abc"))

        val eur = financeCurrencyFor("EUR")
        val usd = financeCurrencyFor("USD")
        assertEquals("1.234,56 €", formatMoney(123456L, eur))
        assertEquals("+50 €", formatMoney(5000L, eur, showPlus = true, compactDecimals = true))
        assertEquals("−25,50 €", formatMoney(-2550L, eur))
        assertEquals("•••• €", formatMoney(123456L, eur, hidden = true))
        assertEquals("$1.234,56", formatMoney(123456L, usd))
        assertEquals("$••••", formatMoney(123456L, usd, hidden = true))
    }

    @Test
    fun accountBalancesHandleIncomeExpenseAndTransfers() {
        val month = YearMonth.of(2027, 1)
        val day1 = LocalDate.of(2027, 1, 5).toEpochDay()
        val prevDay = LocalDate.of(2026, 12, 20).toEpochDay()

        val bank = FinanceAccount(id = 1, name = "Banco", kind = FinanceAccountKind.BANK, initialCents = 1000_00L)
        val savings = FinanceAccount(id = 2, name = "Ahorro", kind = FinanceAccountKind.SAVINGS, initialCents = 500_00L)

        val txs = listOf(
            FinanceTransaction(id = 1, day = prevDay, amountCents = 200_00L, type = FinanceTxType.INCOME, category = "Nómina", accountId = 1),
            FinanceTransaction(id = 2, day = day1, amountCents = 2500_00L, type = FinanceTxType.INCOME, category = "Nómina", accountId = 1),
            FinanceTransaction(id = 3, day = day1, amountCents = 400_00L, type = FinanceTxType.EXPENSE, category = "Comida", accountId = 1),
            FinanceTransaction(id = 4, day = day1, amountCents = 300_00L, type = FinanceTxType.TRANSFER, category = "Traspaso", accountId = 1, toAccountId = 2),
        )

        val balances = computeAccountBalances(listOf(bank, savings), txs, month)
        val bankBal = balances.first { it.account.id == 1L }
        val savBal = balances.first { it.account.id == 2L }

        // Bank: 1000 + 200 + 2500 - 400 - 300 = 3000
        assertEquals(3000_00L, bankBal.balanceCents)
        // Bank month flow: +2500 - 400 - 300 = +1800
        assertEquals(1800_00L, bankBal.monthFlowCents)
        // Savings: 500 + 300 = 800
        assertEquals(800_00L, savBal.balanceCents)
        assertEquals(300_00L, savBal.monthFlowCents)
    }

    @Test
    fun overviewCalculatesBudgetsWarningsAndMonthRunRate() {
        val month = YearMonth.of(2027, 1) // 31 days
        val today = LocalDate.of(2027, 1, 15).toEpochDay()
        val bank = FinanceAccount(id = 1, name = "Banco", kind = FinanceAccountKind.BANK, initialCents = 2000_00L)

        val txs = listOf(
            FinanceTransaction(id = 1, day = LocalDate.of(2027, 1, 1).toEpochDay(), amountCents = 2200_00L, type = FinanceTxType.INCOME, category = "Nómina", accountId = 1, recurringId = 10L),
            FinanceTransaction(id = 2, day = LocalDate.of(2027, 1, 2).toEpochDay(), amountCents = 800_00L, type = FinanceTxType.EXPENSE, category = "Vivienda", accountId = 1, recurringId = 11L),
            FinanceTransaction(id = 3, day = LocalDate.of(2027, 1, 10).toEpochDay(), amountCents = 250_00L, type = FinanceTxType.EXPENSE, category = "Comida", accountId = 1),
            FinanceTransaction(id = 4, day = LocalDate.of(2027, 1, 12).toEpochDay(), amountCents = 120_00L, type = FinanceTxType.EXPENSE, category = "Ocio", accountId = 1),
        )
        val budgets = listOf(
            FinanceBudget("Comida", 300_00L), // 250/300 = 83.3% -> nearLimit
            FinanceBudget("Ocio", 100_00L),   // 120/100 = 120%  -> overBudget
        )
        val recurring = listOf(
            FinanceRecurring(id = 10, name = "Nómina", amountCents = 2200_00L, type = FinanceTxType.INCOME, category = "Nómina", accountId = 1, lastAppliedMonth = 202701),
            FinanceRecurring(id = 11, name = "Alquiler", amountCents = 800_00L, type = FinanceTxType.EXPENSE, category = "Vivienda", accountId = 1, lastAppliedMonth = 202701),
            FinanceRecurring(id = 12, name = "Gimnasio", amountCents = 40_00L, type = FinanceTxType.EXPENSE, category = "Deporte", accountId = 1, lastAppliedMonth = 202612),
        )

        val ov = computeFinanceOverview(listOf(bank), txs, budgets, emptyList(), recurring, month, today)

        assertEquals(2200_00L, ov.monthIncomeCents)
        assertEquals(1170_00L, ov.monthExpenseCents)
        assertEquals(1030_00L, ov.monthNetCents)
        assertEquals(47, ov.savingsRatePercent)
        assertEquals(1, ov.pendingRecurring.size)
        assertEquals(12L, ov.pendingRecurring.single().id)

        val comida = ov.categories.first { it.category == "Comida" }
        assertTrue(comida.nearLimit)
        assertFalse(comida.overBudget)

        val ocio = ov.categories.first { it.category == "Ocio" }
        assertTrue(ocio.overBudget)
        assertFalse(ocio.nearLimit)

        // Variable expense = 370€ over 15 days -> remaining 16 days ≈ 394.67€ + 40€ pending gym + 1170€ already spent ≈ 1604.67€
        assertTrue(ov.projectedMonthExpenseCents in 1600_00L..1610_00L)
    }

    @Test
    fun projectionAndWhatIfSimulatorAccelerateGoals() {
        val today = LocalDate.of(2027, 1, 30).toEpochDay()
        val recurring = listOf(
            FinanceRecurring(id = 1, name = "Nómina", amountCents = 2000_00L, type = FinanceTxType.INCOME, category = "Nómina", accountId = 1),
            FinanceRecurring(id = 2, name = "Gastos fijos", amountCents = 1500_00L, type = FinanceTxType.EXPENSE, category = "Vivienda", accountId = 1),
        )
        val goal = SavingsGoal(id = 1, name = "Fondo emergencia", targetCents = 6000_00L, savedCents = 1000_00L)

        // Baseline net = +500€/mes -> remaining 5000€ takes 10 months.
        // With +250€/mes extra -> simulated net = +750€/mes -> 5000/750 = 6.67 -> 7 months (3 months earlier!).
        val proj = computeFinanceProjection(
            netWorthCents = 2000_00L,
            transactions = emptyList(),
            recurring = recurring,
            goals = listOf(goal),
            today = today,
            extraMonthlySaveCents = 250_00L,
        )

        assertEquals(500_00L, proj.baselineMonthlyNetCents)
        assertEquals(750_00L, proj.simulatedMonthlyNetCents)
        assertEquals(2000_00L + 500_00L * 12L, proj.at12Months.baselineCents)
        assertEquals(2000_00L + 750_00L * 12L, proj.at12Months.simulatedCents)
        assertEquals(2000_00L + 500_00L * 36L, proj.at36Months.baselineCents)

        val eta = proj.goalEtas.single()
        assertEquals(10, eta.baselineMonths)
        assertEquals(7, eta.simulatedMonths)
        assertEquals(3, eta.monthsSaved)
    }

    @Test
    fun recurringFrequenciesCalculateMonthlyYearlyEquivalentsAndPendingCorrectly() {
        val jan = YearMonth.of(2027, 1)
        val apr = YearMonth.of(2027, 4)
        val oct = YearMonth.of(2027, 10)
        val todayJan15 = LocalDate.of(2027, 1, 15).toEpochDay()

        val weekly = FinanceRecurring(
            id = 1, name = "Compra semanal", amountCents = 60_00L, type = FinanceTxType.EXPENSE,
            category = "Comida", accountId = 1, frequency = FinanceFrequency.WEEKLY,
            lastAppliedDay = todayJan15 - 7L,
        )
        val yearly = FinanceRecurring(
            id = 2, name = "Prime anual", amountCents = 60_00L, type = FinanceTxType.EXPENSE,
            category = "Suscripciones", accountId = 1, frequency = FinanceFrequency.YEARLY,
            dayOfMonth = 10, monthOfYear = 10,
        )
        val quarterly = FinanceRecurring(
            id = 3, name = "Seguro trimestral", amountCents = 120_00L, type = FinanceTxType.EXPENSE,
            category = "Vivienda", accountId = 1, frequency = FinanceFrequency.QUARTERLY,
            dayOfMonth = 5, monthOfYear = 1,
        )

        // Monthly equivalents: weekly 60*52/12 = 260€, yearly 60/12 = 5€, quarterly 120/3 = 40€
        assertEquals(260_00L, monthlyEquivalentCents(weekly))
        assertEquals(3120_00L, yearlyEquivalentCents(weekly))
        assertEquals(5_00L, monthlyEquivalentCents(yearly))
        assertEquals(60_00L, yearlyEquivalentCents(yearly))
        assertEquals(40_00L, monthlyEquivalentCents(quarterly))
        assertEquals(480_00L, yearlyEquivalentCents(quarterly))

        // Due & pending logic
        assertTrue(isRecurringPending(weekly, jan, todayJan15))
        assertFalse(isRecurringPending(weekly.copy(lastAppliedDay = todayJan15 - 3L), jan, todayJan15))

        assertFalse(isRecurringDueInMonth(yearly, jan))
        assertFalse(isRecurringPending(yearly, jan, todayJan15))
        assertTrue(isRecurringDueInMonth(yearly, oct))
        assertTrue(isRecurringPending(yearly, oct, LocalDate.of(2027, 10, 12).toEpochDay()))

        assertTrue(isRecurringDueInMonth(quarterly, jan))
        assertTrue(isRecurringDueInMonth(quarterly, apr))
        assertFalse(isRecurringDueInMonth(quarterly, YearMonth.of(2027, 2)))

        // Summary sums all prorated expenses: 260 + 5 + 40 = 305€/mes, 3660€/año
        val summary = computeRecurringSummary(listOf(weekly, yearly, quarterly))
        assertEquals(3, summary.activeExpenseCount)
        assertEquals(305_00L, summary.monthlyExpenseEquivCents)
        assertEquals(3660_00L, summary.yearlyExpenseEquivCents)
    }
}

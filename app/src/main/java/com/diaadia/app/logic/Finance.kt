package com.diaadia.app.logic

import com.diaadia.app.data.FinanceAccount
import com.diaadia.app.data.FinanceAccountKind
import com.diaadia.app.data.FinanceBudget
import com.diaadia.app.data.FinanceFrequency
import com.diaadia.app.data.FinanceRecurring
import com.diaadia.app.data.FinanceTransaction
import com.diaadia.app.data.FinanceTxType
import com.diaadia.app.data.SavingsGoal
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class FinanceCurrency(
    val code: String,
    val symbol: String,
    val label: String,
    val symbolAfter: Boolean = true,
)

val FINANCE_CURRENCIES: List<FinanceCurrency> = listOf(
    FinanceCurrency("EUR", "€", "Euro (EUR)", symbolAfter = true),
    FinanceCurrency("USD", "$", "Dólar estadounidense (USD)", symbolAfter = false),
    FinanceCurrency("GBP", "£", "Libra esterlina (GBP)", symbolAfter = false),
    FinanceCurrency("MXN", "$", "Peso mexicano (MXN)", symbolAfter = false),
    FinanceCurrency("COP", "$", "Peso colombiano (COP)", symbolAfter = false),
    FinanceCurrency("ARS", "$", "Peso argentino (ARS)", symbolAfter = false),
    FinanceCurrency("CLP", "$", "Peso chileno (CLP)", symbolAfter = false),
    FinanceCurrency("CHF", "CHF", "Franco suizo (CHF)", symbolAfter = true),
    FinanceCurrency("BRL", "R$", "Real brasileño (BRL)", symbolAfter = false),
)

val FINANCE_CURRENCY_BY_CODE: Map<String, FinanceCurrency> = FINANCE_CURRENCIES.associateBy { it.code }

fun financeCurrencyFor(code: String?): FinanceCurrency =
    FINANCE_CURRENCY_BY_CODE[code?.uppercase(Locale.ROOT)] ?: FINANCE_CURRENCIES.first()

data class FinanceCategorySpec(
    val name: String,
    val emoji: String,
    val color: Long,
    val isIncome: Boolean = false,
)

val DEFAULT_EXPENSE_CATEGORIES: List<FinanceCategorySpec> = listOf(
    FinanceCategorySpec("Vivienda", "🏠", 0xFF5C6BC0),
    FinanceCategorySpec("Comida", "🛒", 0xFF2E7D6B),
    FinanceCategorySpec("Restaurantes", "🍽️", 0xFFE67E22),
    FinanceCategorySpec("Transporte", "🚇", 0xFF3F7CAC),
    FinanceCategorySpec("Suscripciones", "📺", 0xFF8E5BB5),
    FinanceCategorySpec("Ocio", "🎬", 0xFFD96B84),
    FinanceCategorySpec("Salud", "🩺", 0xFF26A69A),
    FinanceCategorySpec("Compras", "🛍️", 0xFFB8860B),
    FinanceCategorySpec("Deporte", "🏃", 0xFF43A047),
    FinanceCategorySpec("Educación", "📚", 0xFF5E7CE2),
    FinanceCategorySpec("Viajes", "✈️", 0xFF00897B),
    FinanceCategorySpec("Otros gastos", "🧾", 0xFF78909C),
)

val DEFAULT_INCOME_CATEGORIES: List<FinanceCategorySpec> = listOf(
    FinanceCategorySpec("Nómina", "💼", 0xFF2E7D6B, isIncome = true),
    FinanceCategorySpec("Freelance", "💻", 0xFF3F7CAC, isIncome = true),
    FinanceCategorySpec("Regalo", "🎁", 0xFFD9822B, isIncome = true),
    FinanceCategorySpec("Intereses", "📈", 0xFF43A047, isIncome = true),
    FinanceCategorySpec("Reembolso", "↩️", 0xFF5C6BC0, isIncome = true),
    FinanceCategorySpec("Otros ingresos", "✨", 0xFF8E5BB5, isIncome = true),
)

private val CATEGORY_SPEC_MAP: Map<String, FinanceCategorySpec> =
    (DEFAULT_EXPENSE_CATEGORIES + DEFAULT_INCOME_CATEGORIES).associateBy { it.name.lowercase(Locale.ROOT) }

fun financeCategorySpec(name: String, isIncome: Boolean = false): FinanceCategorySpec {
    CATEGORY_SPEC_MAP[name.trim().lowercase(Locale.ROOT)]?.let { return it }
    if (name.equals("Traspaso", ignoreCase = true)) {
        return FinanceCategorySpec("Traspaso", "🔄", 0xFF607D8B)
    }
    return FinanceCategorySpec(
        name = name.trim().ifBlank { if (isIncome) "Otros ingresos" else "Otros gastos" },
        emoji = if (isIncome) "💰" else "🏷️",
        color = if (isIncome) 0xFF2E7D6B else 0xFF78909C,
        isIncome = isIncome,
    )
}

fun defaultFinanceAccounts(): List<FinanceAccount> = listOf(
    FinanceAccount(name = "Cuenta principal", emoji = "🏦", color = 0xFF3F7CAC, kind = FinanceAccountKind.BANK, initialCents = 0L, sortOrder = 0),
    FinanceAccount(name = "Efectivo", emoji = "💵", color = 0xFF2E7D6B, kind = FinanceAccountKind.CASH, initialCents = 0L, sortOrder = 1),
    FinanceAccount(name = "Ahorro", emoji = "🐷", color = 0xFFD9822B, kind = FinanceAccountKind.SAVINGS, initialCents = 0L, sortOrder = 2),
)

data class RecurringPreset(
    val name: String,
    val emoji: String,
    val type: FinanceTxType,
    val category: String,
    val frequency: FinanceFrequency,
    val suggestedCents: Long,
)

val RECURRING_PRESETS: List<RecurringPreset> = listOf(
    RecurringPreset("Alquiler / Hipoteca", "🏠", FinanceTxType.EXPENSE, "Vivienda", FinanceFrequency.MONTHLY, 750_00L),
    RecurringPreset("Nómina", "💼", FinanceTxType.INCOME, "Nómina", FinanceFrequency.MONTHLY, 1800_00L),
    RecurringPreset("Streaming TV", "📺", FinanceTxType.EXPENSE, "Suscripciones", FinanceFrequency.MONTHLY, 12_99L),
    RecurringPreset("Música", "🎧", FinanceTxType.EXPENSE, "Suscripciones", FinanceFrequency.MONTHLY, 10_99L),
    RecurringPreset("Gimnasio", "🏋️", FinanceTxType.EXPENSE, "Deporte", FinanceFrequency.MONTHLY, 35_00L),
    RecurringPreset("Internet y móvil", "📶", FinanceTxType.EXPENSE, "Suscripciones", FinanceFrequency.MONTHLY, 45_00L),
    RecurringPreset("Compra semanal", "🛒", FinanceTxType.EXPENSE, "Comida", FinanceFrequency.WEEKLY, 60_00L),
    RecurringPreset("Prime / Suscripción anual", "📦", FinanceTxType.EXPENSE, "Suscripciones", FinanceFrequency.YEARLY, 49_90L),
    RecurringPreset("Seguro anual", "🛡️", FinanceTxType.EXPENSE, "Vivienda", FinanceFrequency.YEARLY, 320_00L),
    RecurringPreset("Cuota trimestral", "🧾", FinanceTxType.EXPENSE, "Otros gastos", FinanceFrequency.QUARTERLY, 90_00L),
)

private val MONTH_NAMES_SHORT = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

fun monthShortNameEs(monthOfYear: Int): String =
    MONTH_NAMES_SHORT[(monthOfYear - 1).coerceIn(0, 11)]

fun monthlyEquivalentCents(item: FinanceRecurring): Long = when (item.frequency) {
    FinanceFrequency.WEEKLY -> (item.amountCents * 52.0 / 12.0).roundToLong()
    FinanceFrequency.BIWEEKLY -> (item.amountCents * 26.0 / 12.0).roundToLong()
    FinanceFrequency.MONTHLY -> item.amountCents
    FinanceFrequency.QUARTERLY -> (item.amountCents / 3.0).roundToLong()
    FinanceFrequency.YEARLY -> (item.amountCents / 12.0).roundToLong()
}

fun yearlyEquivalentCents(item: FinanceRecurring): Long = when (item.frequency) {
    FinanceFrequency.WEEKLY -> item.amountCents * 52L
    FinanceFrequency.BIWEEKLY -> item.amountCents * 26L
    FinanceFrequency.MONTHLY -> item.amountCents * 12L
    FinanceFrequency.QUARTERLY -> item.amountCents * 4L
    FinanceFrequency.YEARLY -> item.amountCents
}

fun isRecurringDueInMonth(item: FinanceRecurring, month: YearMonth): Boolean = when (item.frequency) {
    FinanceFrequency.WEEKLY, FinanceFrequency.BIWEEKLY, FinanceFrequency.MONTHLY -> true
    FinanceFrequency.QUARTERLY -> Math.floorMod(month.monthValue - item.monthOfYear.coerceIn(1, 12), 3) == 0
    FinanceFrequency.YEARLY -> month.monthValue == item.monthOfYear.coerceIn(1, 12)
}

fun isRecurringPending(item: FinanceRecurring, month: YearMonth, today: Long): Boolean {
    if (!item.active) return false
    if (!isRecurringDueInMonth(item, month)) return false
    val ymCode = yearMonthCode(month)
    return when (item.frequency) {
        FinanceFrequency.WEEKLY -> {
            if (yearMonthFromDay(today) == month) {
                item.lastAppliedDay == 0L || (today - item.lastAppliedDay) >= 7L
            } else {
                item.lastAppliedMonth < ymCode
            }
        }
        FinanceFrequency.BIWEEKLY -> {
            if (yearMonthFromDay(today) == month) {
                item.lastAppliedDay == 0L || (today - item.lastAppliedDay) >= 14L
            } else {
                item.lastAppliedMonth < ymCode
            }
        }
        FinanceFrequency.MONTHLY, FinanceFrequency.QUARTERLY, FinanceFrequency.YEARLY -> {
            item.lastAppliedMonth < ymCode
        }
    }
}

fun recurringScheduleSubtitle(item: FinanceRecurring): String = when (item.frequency) {
    FinanceFrequency.WEEKLY -> "Semanal · cada 7 días"
    FinanceFrequency.BIWEEKLY -> "Quincenal · cada 14 días"
    FinanceFrequency.MONTHLY -> "Mensual · día ${item.dayOfMonth}"
    FinanceFrequency.QUARTERLY -> "Trimestral · día ${item.dayOfMonth} (${monthShortNameEs(item.monthOfYear)}…)"
    FinanceFrequency.YEARLY -> "Anual · ${item.dayOfMonth} ${monthShortNameEs(item.monthOfYear)}"
}

data class RecurringSummary(
    val activeExpenseCount: Int,
    val activeIncomeCount: Int,
    val monthlyExpenseEquivCents: Long,
    val yearlyExpenseEquivCents: Long,
    val monthlyIncomeEquivCents: Long,
    val monthlyNetEquivCents: Long,
)

fun computeRecurringSummary(recurring: List<FinanceRecurring>): RecurringSummary {
    val active = recurring.filter { it.active }
    val expenses = active.filter { it.type == FinanceTxType.EXPENSE }
    val incomes = active.filter { it.type == FinanceTxType.INCOME }
    val mExp = expenses.sumOf(::monthlyEquivalentCents)
    val yExp = expenses.sumOf(::yearlyEquivalentCents)
    val mInc = incomes.sumOf(::monthlyEquivalentCents)
    return RecurringSummary(
        activeExpenseCount = expenses.size,
        activeIncomeCount = incomes.size,
        monthlyExpenseEquivCents = mExp,
        yearlyExpenseEquivCents = yExp,
        monthlyIncomeEquivCents = mInc,
        monthlyNetEquivCents = mInc - mExp,
    )
}

fun yearMonthCode(ym: YearMonth): Int = ym.year * 100 + ym.monthValue

fun yearMonthFromDay(epochDay: Long): YearMonth = YearMonth.from(LocalDate.ofEpochDay(epochDay))

fun parseMoneyCents(raw: String, allowNegative: Boolean = false): Long? {
    val cleaned = raw
        .trim()
        .replace(" ", "")
        .replace("€", "")
        .replace("$", "")
        .replace("£", "")
        .replace("R$", "")
        .replace("CHF", "", ignoreCase = true)
    if (cleaned.isEmpty()) return null
    val normalized = if (cleaned.contains(',') && cleaned.contains('.')) {
        if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
            cleaned.replace(".", "").replace(',', '.')
        } else {
            cleaned.replace(",", "")
        }
    } else {
        cleaned.replace(',', '.')
    }
    val bd = normalized.toBigDecimalOrNull() ?: return null
    if (!allowNegative && bd.signum() < 0) return null
    val scaled = bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP)
    val cents = runCatching { scaled.longValueExact() }.getOrNull() ?: return null
    if (abs(cents) > 999_999_999_99L) return null
    return cents
}

fun formatMoney(
    cents: Long,
    currency: FinanceCurrency,
    hidden: Boolean = false,
    showPlus: Boolean = false,
    compactDecimals: Boolean = false,
): String {
    if (hidden) {
        return if (currency.symbolAfter) "•••• ${currency.symbol}" else "${currency.symbol}••••"
    }
    val sign = when {
        cents < 0L -> "−"
        cents > 0L && showPlus -> "+"
        else -> ""
    }
    val absCents = abs(cents)
    val whole = absCents / 100L
    val frac = absCents % 100L
    val symbols = DecimalFormatSymbols(Locale("es", "ES")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    val intStr = DecimalFormat("#,##0", symbols).format(whole)
    val numberStr = if (compactDecimals && frac == 0L) intStr else "$intStr,%02d".format(frac)
    return if (currency.symbolAfter) "$sign$numberStr ${currency.symbol}"
    else "$sign${currency.symbol}$numberStr"
}

fun formatMoneyInput(cents: Long): String {
    if (cents == 0L) return ""
    val sign = if (cents < 0L) "-" else ""
    val absCents = abs(cents)
    val whole = absCents / 100L
    val frac = absCents % 100L
    return if (frac == 0L) "$sign$whole" else "$sign$whole,%02d".format(frac)
}

data class AccountBalance(
    val account: FinanceAccount,
    val balanceCents: Long,
    val monthFlowCents: Long,
)

data class CategoryBreakdown(
    val category: String,
    val emoji: String,
    val color: Long,
    val spentCents: Long,
    val shareOfExpense: Float,
    val limitCents: Long?,
    val budgetRatio: Float?,
    val nearLimit: Boolean,
    val overBudget: Boolean,
    val txCount: Int,
)

data class HabitSavingsBridge(
    val monthlyEstimateCents: Long,
    val totalSavedCents: Long,
    val habitCount: Int,
)

data class FinanceOverview(
    val month: YearMonth,
    val accounts: List<AccountBalance>,
    val netWorthCents: Long,
    val liquidCents: Long,
    val savingsAccountsCents: Long,
    val goalsTotalSavedCents: Long,
    val goalsTotalTargetCents: Long,
    val monthIncomeCents: Long,
    val monthExpenseCents: Long,
    val monthNetCents: Long,
    val savingsRatePercent: Int?,
    val projectedMonthExpenseCents: Long,
    val projectedMonthNetCents: Long,
    val categories: List<CategoryBreakdown>,
    val pendingRecurring: List<FinanceRecurring>,
    val habitSavings: HabitSavingsBridge?,
    val monthTxCount: Int,
)

fun computeAccountBalances(
    accounts: List<FinanceAccount>,
    transactions: List<FinanceTransaction>,
    month: YearMonth,
): List<AccountBalance> {
    val startDay = month.atDay(1).toEpochDay()
    val endDay = month.atEndOfMonth().toEpochDay()
    val totals = HashMap<Long, Long>(accounts.size)
    val monthFlows = HashMap<Long, Long>(accounts.size)
    for (acc in accounts) {
        totals[acc.id] = acc.initialCents
        monthFlows[acc.id] = 0L
    }
    for (tx in transactions) {
        val inMonth = tx.day in startDay..endDay
        when (tx.type) {
            FinanceTxType.INCOME -> {
                totals[tx.accountId] = (totals[tx.accountId] ?: 0L) + tx.amountCents
                if (inMonth) monthFlows[tx.accountId] = (monthFlows[tx.accountId] ?: 0L) + tx.amountCents
            }
            FinanceTxType.EXPENSE -> {
                totals[tx.accountId] = (totals[tx.accountId] ?: 0L) - tx.amountCents
                if (inMonth) monthFlows[tx.accountId] = (monthFlows[tx.accountId] ?: 0L) - tx.amountCents
            }
            FinanceTxType.TRANSFER -> {
                totals[tx.accountId] = (totals[tx.accountId] ?: 0L) - tx.amountCents
                if (inMonth) monthFlows[tx.accountId] = (monthFlows[tx.accountId] ?: 0L) - tx.amountCents
                tx.toAccountId?.let { dest ->
                    totals[dest] = (totals[dest] ?: 0L) + tx.amountCents
                    if (inMonth) monthFlows[dest] = (monthFlows[dest] ?: 0L) + tx.amountCents
                }
            }
        }
    }
    return accounts
        .filter { !it.archived }
        .sortedWith(compareBy<FinanceAccount> { it.sortOrder }.thenBy { it.id })
        .map { acc ->
            AccountBalance(
                account = acc,
                balanceCents = totals[acc.id] ?: acc.initialCents,
                monthFlowCents = monthFlows[acc.id] ?: 0L,
            )
        }
}

fun computeHabitSavingsBridge(habitStats: Collection<HabitStats>, today: Long): HabitSavingsBridge? {
    val withMoney = habitStats.filter { it.progress.habit.cents > 0L && it.progress.habit.reference > 0 }
    if (withMoney.isEmpty()) return null
    var totalSaved = 0L
    var monthlyEst = 0L
    for (st in withMoney) {
        val h = st.progress.habit
        val firstDay = minOf(h.createdAt, st.counts.keys.minOrNull() ?: today)
        val totalSp = st.spending(firstDay..today)
        val totalCents = totalSp?.savings?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()?.coerceAtLeast(0L) ?: 0L
        totalSaved += totalCents

        val recentSp = st.spending((today - 29L)..today)
        val recentSavedCents = recentSp?.savings?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val estMonth = if (recentSp != null && recentSp.days > 0) {
            ((recentSavedCents.toDouble() / recentSp.days.toDouble()) * 30.0).roundToLong()
        } else 0L
        monthlyEst += estMonth
    }
    if (totalSaved <= 0L && monthlyEst <= 0L) return null
    return HabitSavingsBridge(
        monthlyEstimateCents = monthlyEst,
        totalSavedCents = totalSaved,
        habitCount = withMoney.size,
    )
}

fun computeFinanceOverview(
    accounts: List<FinanceAccount>,
    transactions: List<FinanceTransaction>,
    budgets: List<FinanceBudget>,
    goals: List<SavingsGoal>,
    recurring: List<FinanceRecurring>,
    month: YearMonth,
    today: Long,
    habitStats: Collection<HabitStats> = emptyList(),
): FinanceOverview {
    val accountBalances = computeAccountBalances(accounts, transactions, month)
    val netWorth = accountBalances.sumOf { it.balanceCents }
    val savingsAccCents = accountBalances
        .filter { it.account.kind == FinanceAccountKind.SAVINGS }
        .sumOf { it.balanceCents }
    val liquidCents = netWorth - savingsAccCents

    val startDay = month.atDay(1).toEpochDay()
    val endDay = month.atEndOfMonth().toEpochDay()
    val monthTxs = transactions.filter { it.day in startDay..endDay }
    val monthIncome = monthTxs.filter { it.type == FinanceTxType.INCOME }.sumOf { it.amountCents }
    val monthExpense = monthTxs.filter { it.type == FinanceTxType.EXPENSE }.sumOf { it.amountCents }
    val monthNet = monthIncome - monthExpense
    val savingsRate = if (monthIncome > 0L) {
        ((monthNet.toDouble() / monthIncome.toDouble()) * 100.0).roundToInt().coerceIn(-999, 100)
    } else null

    val pendingRecurring = recurring
        .filter { isRecurringPending(it, month, today) }
        .sortedWith(compareBy<FinanceRecurring> { it.frequency.ordinal }.thenBy { it.dayOfMonth })

    val todayDate = LocalDate.ofEpochDay(today)
    val currentYm = YearMonth.from(todayDate)
    val (projExpense, projNet) = if (month == currentYm) {
        val elapsedDays = todayDate.dayOfMonth.coerceAtLeast(1)
        val totalDays = month.lengthOfMonth()
        val remainingDays = (totalDays - elapsedDays).coerceAtLeast(0)
        // Separate variable spending from recurring applied this month so rent on day 1 isn't multiplied by 30!
        val variableExpense = monthTxs
            .filter { it.type == FinanceTxType.EXPENSE && it.recurringId == null }
            .sumOf { it.amountCents }
        val pendingRecExpense = pendingRecurring
            .filter { it.type == FinanceTxType.EXPENSE }
            .sumOf { it.amountCents }
        val pendingRecIncome = pendingRecurring
            .filter { it.type == FinanceTxType.INCOME }
            .sumOf { it.amountCents }
        val dailyVariableRate = variableExpense.toDouble() / elapsedDays.toDouble()
        val projectedRemainingVariable = (dailyVariableRate * remainingDays.toDouble()).roundToLong()
        val totalProjExpense = monthExpense + pendingRecExpense + projectedRemainingVariable
        val totalProjIncome = monthIncome + pendingRecIncome
        totalProjExpense to (totalProjIncome - totalProjExpense)
    } else {
        monthExpense to monthNet
    }

    val budgetMap = budgets.associateBy { it.category.lowercase(Locale.ROOT) }
    val expenseByCat = monthTxs
        .filter { it.type == FinanceTxType.EXPENSE }
        .groupBy { it.category.trim().ifBlank { "Otros gastos" } }

    // Include budgeted categories even if 0 spent so user always sees their active budgets.
    val allExpenseCatNames = LinkedHashSet<String>().apply {
        addAll(expenseByCat.keys)
        budgets.forEach { b ->
            if (none { it.equals(b.category, ignoreCase = true) }) add(b.category)
        }
    }
    val categories = allExpenseCatNames.map { cat ->
        val list = expenseByCat[cat].orEmpty()
        val spent = list.sumOf { it.amountCents }
        val limit = budgetMap[cat.lowercase(Locale.ROOT)]?.monthlyLimitCents?.takeIf { it > 0L }
        val ratio = limit?.let { spent.toFloat() / it.toFloat() }
        val spec = financeCategorySpec(cat, isIncome = false)
        CategoryBreakdown(
            category = cat,
            emoji = spec.emoji,
            color = spec.color,
            spentCents = spent,
            shareOfExpense = if (monthExpense > 0L) spent.toFloat() / monthExpense.toFloat() else 0f,
            limitCents = limit,
            budgetRatio = ratio,
            nearLimit = ratio != null && ratio >= 0.80f && ratio < 1.0f,
            overBudget = ratio != null && ratio >= 1.0f,
            txCount = list.size,
        )
    }.sortedWith(compareByDescending<CategoryBreakdown> { it.spentCents }.thenByDescending { it.limitCents ?: 0L })

    return FinanceOverview(
        month = month,
        accounts = accountBalances,
        netWorthCents = netWorth,
        liquidCents = liquidCents,
        savingsAccountsCents = savingsAccCents,
        goalsTotalSavedCents = goals.sumOf { it.savedCents },
        goalsTotalTargetCents = goals.sumOf { it.targetCents },
        monthIncomeCents = monthIncome,
        monthExpenseCents = monthExpense,
        monthNetCents = monthNet,
        savingsRatePercent = savingsRate,
        projectedMonthExpenseCents = projExpense,
        projectedMonthNetCents = projNet,
        categories = categories,
        pendingRecurring = pendingRecurring,
        habitSavings = computeHabitSavingsBridge(habitStats, today),
        monthTxCount = monthTxs.size,
    )
}

enum class ProjectionHorizon(val months: Int, val label: String) {
    M3(3, "3 meses"),
    M6(6, "6 meses"),
    Y1(12, "1 año"),
    Y3(36, "3 años"),
}

data class ProjectionPoint(
    val monthOffset: Int,
    val month: YearMonth,
    val baselineCents: Long,
    val simulatedCents: Long,
)

data class GoalEtaEstimate(
    val goal: SavingsGoal,
    val remainingCents: Long,
    val baselineMonths: Int?,
    val simulatedMonths: Int?,
    val monthsSaved: Int,
)

data class FinanceProjection(
    val currentNetWorthCents: Long,
    val baselineMonthlyNetCents: Long,
    val simulatedMonthlyNetCents: Long,
    val extraMonthlySaveCents: Long,
    val basisDescription: String,
    val points: List<ProjectionPoint>, // 0..36 inclusive
    val at3Months: ProjectionPoint,
    val at6Months: ProjectionPoint,
    val at12Months: ProjectionPoint,
    val at36Months: ProjectionPoint,
    val goalEtas: List<GoalEtaEstimate>,
)

fun computeFinanceProjection(
    netWorthCents: Long,
    transactions: List<FinanceTransaction>,
    recurring: List<FinanceRecurring>,
    goals: List<SavingsGoal>,
    today: Long,
    extraMonthlySaveCents: Long = 0L,
): FinanceProjection {
    val todayDate = LocalDate.ofEpochDay(today)
    val startYm = YearMonth.from(todayDate)

    // Evaluate last 90 days of actual non-transfer cashflow
    val windowStart = today - 89L
    val recentTxs = transactions.filter { it.day in windowStart..today && it.type != FinanceTxType.TRANSFER }
    val activeRecurring = recurring.filter { it.active }
    val recurringMonthlyNet = activeRecurring.sumOf {
        val mCents = monthlyEquivalentCents(it)
        if (it.type == FinanceTxType.INCOME) mCents else -mCents
    }

    val (baselineMonthlyNet, basis) = if (recentTxs.isEmpty() && activeRecurring.isEmpty()) {
        0L to "Añade ingresos, gastos o fijos/suscripciones para calcular tu ritmo real."
    } else if (recentTxs.isEmpty()) {
        recurringMonthlyNet to "Basado en tus ${activeRecurring.size} fijos y suscripciones activos (prorrateados al mes)."
    } else {
        val earliestDay = recentTxs.minOf { it.day }
        val spanDays = (today - earliestDay + 1L).coerceIn(1L, 90L)
        val hasRecurringTxs = recentTxs.any { it.recurringId != null }
        if (spanDays >= 21L) {
            // Enough real history: use annualized monthly average (per 30.4375 days), adding any active recurring not yet reflected
            val netWindow = recentTxs.sumOf {
                if (it.type == FinanceTxType.INCOME) it.amountCents else -it.amountCents
            }
            val observedMonthly = (netWindow.toDouble() / spanDays.toDouble() * 30.4375).roundToLong()
            val blended = if (!hasRecurringTxs && activeRecurring.isNotEmpty()) {
                observedMonthly + recurringMonthlyNet
            } else {
                observedMonthly
            }
            blended to "Basado en tu ritmo de los últimos ${spanDays.toInt()} días."
        } else {
            // Early history (< 3 weeks): blend recurring fixed net + variable daily pace capped gracefully
            val variableTxs = recentTxs.filter { it.recurringId == null }
            val appliedRecurringTxs = recentTxs.filter { it.recurringId != null }
            val variableNet = variableTxs.sumOf {
                if (it.type == FinanceTxType.INCOME) it.amountCents else -it.amountCents
            }
            val estVariableMonthly = (variableNet.toDouble() / spanDays.toDouble().coerceAtLeast(7.0) * 30.0).roundToLong()
            val fixedMonthly = if (activeRecurring.isNotEmpty()) recurringMonthlyNet else {
                appliedRecurringTxs.sumOf { if (it.type == FinanceTxType.INCOME) it.amountCents else -it.amountCents }
            }
            val total = fixedMonthly + estVariableMonthly
            total to "Estimación inicial (${spanDays.toInt()} d registrados + fijos mensuales)."
        }
    }

    val safeExtra = extraMonthlySaveCents.coerceAtLeast(0L)
    val simulatedMonthlyNet = baselineMonthlyNet + safeExtra

    val points = (0..36).map { m ->
        ProjectionPoint(
            monthOffset = m,
            month = startYm.plusMonths(m.toLong()),
            baselineCents = netWorthCents + baselineMonthlyNet * m.toLong(),
            simulatedCents = netWorthCents + simulatedMonthlyNet * m.toLong(),
        )
    }

    val activeGoals = goals.filter { it.targetCents > 0L }
    val goalEtas = activeGoals.map { goal ->
        val remaining = (goal.targetCents - goal.savedCents).coerceAtLeast(0L)
        val baseMonths = when {
            remaining == 0L -> 0
            baselineMonthlyNet > 0L -> ceil(remaining.toDouble() / baselineMonthlyNet.toDouble()).toInt().coerceAtMost(600)
            else -> null
        }
        val simMonths = when {
            remaining == 0L -> 0
            simulatedMonthlyNet > 0L -> ceil(remaining.toDouble() / simulatedMonthlyNet.toDouble()).toInt().coerceAtMost(600)
            else -> null
        }
        val saved = if (baseMonths != null && simMonths != null) (baseMonths - simMonths).coerceAtLeast(0) else 0
        GoalEtaEstimate(
            goal = goal,
            remainingCents = remaining,
            baselineMonths = baseMonths,
            simulatedMonths = simMonths,
            monthsSaved = saved,
        )
    }

    return FinanceProjection(
        currentNetWorthCents = netWorthCents,
        baselineMonthlyNetCents = baselineMonthlyNet,
        simulatedMonthlyNetCents = simulatedMonthlyNet,
        extraMonthlySaveCents = safeExtra,
        basisDescription = basis,
        points = points,
        at3Months = points[3],
        at6Months = points[6],
        at12Months = points[12],
        at36Months = points[36],
        goalEtas = goalEtas,
    )
}

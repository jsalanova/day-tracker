package com.diaadia.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.data.FinanceAccount
import com.diaadia.app.data.FinanceFrequency
import com.diaadia.app.data.FinanceRecurring
import com.diaadia.app.data.FinanceTransaction
import com.diaadia.app.data.FinanceTxType
import com.diaadia.app.data.SavingsGoal
import com.diaadia.app.logic.AccountBalance
import com.diaadia.app.logic.CategoryBreakdown
import com.diaadia.app.logic.FinanceCurrency
import com.diaadia.app.logic.FinanceOverview
import com.diaadia.app.logic.FinanceProjection
import com.diaadia.app.logic.ProjectionHorizon
import com.diaadia.app.logic.computeFinanceOverview
import com.diaadia.app.logic.computeFinanceProjection
import com.diaadia.app.logic.computeRecurringSummary
import com.diaadia.app.logic.computeStats
import com.diaadia.app.logic.financeCategorySpec
import com.diaadia.app.logic.financeSettings
import com.diaadia.app.logic.formatMoney
import com.diaadia.app.logic.isRecurringDueInMonth
import com.diaadia.app.logic.isRecurringPending
import com.diaadia.app.logic.monthlyEquivalentCents
import com.diaadia.app.logic.observeFinanceSettings
import com.diaadia.app.logic.recurringScheduleSubtitle
import com.diaadia.app.logic.saveFinanceCurrency
import com.diaadia.app.logic.setFinanceHideAmounts
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private enum class FinanceTab(val label: String) {
    OVERVIEW("Resumen"),
    MOVEMENTS("Historial"),
    SAVINGS("Ahorro"),
    PROJECTION("Proyección"),
}

private val MONTH_YEAR_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es"))
private val DAY_GROUP_FMT = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale("es"))
private val ETA_MONTH_FMT = DateTimeFormatter.ofPattern("MMM yyyy", Locale("es"))

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FinanceScreen(
    vm: HabitViewModel,
    today: Long,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val settings by remember(context) { context.observeFinanceSettings() }
        .collectAsState(initial = remember(context) { context.financeSettings() })
    val currency = settings.currency
    val hideAmounts = settings.hideAmounts

    val accounts by vm.financeAccounts.collectAsState()
    val transactions by vm.financeTransactions.collectAsState()
    val budgets by vm.financeBudgets.collectAsState()
    val goals by vm.savingsGoals.collectAsState()
    val recurring by vm.financeRecurring.collectAsState()

    val habits by vm.habits.collectAsState()
    val entries by vm.entries.collectAsState()
    val vacations by vm.vacations.collectAsState()

    LaunchedEffect(Unit) {
        vm.ensureDefaultFinanceAccounts()
    }

    var selectedTab by rememberSaveable { mutableStateOf(FinanceTab.OVERVIEW) }
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    val currentYm = remember(today) { YearMonth.from(LocalDate.ofEpochDay(today)) }
    val selectedMonth = remember(currentYm, monthOffset) { currentYm.plusMonths(monthOffset.toLong()) }

    // Movement filters
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf<FinanceTxType?>(null) }
    var accountFilterId by rememberSaveable { mutableStateOf<Long?>(null) }
    var recurringExpanded by rememberSaveable { mutableStateOf(true) }
    var archivedAccountsExpanded by rememberSaveable { mutableStateOf(false) }

    // Projection & simulator state
    var horizon by rememberSaveable { mutableStateOf(ProjectionHorizon.Y1) }
    var extraMonthlySaveCents by rememberSaveable { mutableLongStateOf(0L) }

    // Dialog states
    var showAddTx by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<FinanceTransaction?>(null) }
    var showAddAccount by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<FinanceAccount?>(null) }
    var budgetDialogCat by remember { mutableStateOf<Pair<String?, Long?>?>(null) }
    var showAddGoal by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var contributingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showAddRecurring by remember { mutableStateOf(false) }
    var editingRecurring by remember { mutableStateOf<FinanceRecurring?>(null) }
    var showCurrencyDialog by remember { mutableStateOf(false) }

    val habitStats = remember(habits, entries, today, vacations) {
        val groups = entries.groupBy { it.habitId }
        habits.filter { it.cents > 0L && it.reference > 0 }.map { h ->
            computeStats(h, groups[h.id].orEmpty(), today, vacations)
        }
    }

    val overview = remember(accounts, transactions, budgets, goals, recurring, selectedMonth, today, habitStats) {
        computeFinanceOverview(
            accounts = accounts,
            transactions = transactions,
            budgets = budgets,
            goals = goals,
            recurring = recurring,
            month = selectedMonth,
            today = today,
            habitStats = habitStats,
        )
    }

    val projection = remember(overview.netWorthCents, transactions, recurring, goals, today, extraMonthlySaveCents) {
        computeFinanceProjection(
            netWorthCents = overview.netWorthCents,
            transactions = transactions,
            recurring = recurring,
            goals = goals,
            today = today,
            extraMonthlySaveCents = extraMonthlySaveCents,
        )
    }

    val recentCategories = remember(transactions) {
        transactions.map { it.category }.distinct()
    }
    val accountById = remember(accounts) { accounts.associateBy { it.id } }
    val host = undoHost(vm)

    // Dialogs
    if (showAddTx || editingTx != null) {
        FinanceTransactionDialog(
            initial = editingTx,
            accounts = accounts,
            recentCategories = recentCategories,
            currency = currency,
            today = today,
            onDismiss = {
                showAddTx = false
                editingTx = null
            },
            onSave = { tx ->
                vm.saveFinanceTransaction(tx)
                showAddTx = false
                editingTx = null
            },
            onDelete = { tx ->
                vm.deleteFinanceTransaction(tx)
                showAddTx = false
                editingTx = null
            },
        )
    }
    if (showAddAccount || editingAccount != null) {
        val linkedCount = editingAccount?.let { acc ->
            transactions.count { it.accountId == acc.id || it.toAccountId == acc.id } +
                recurring.count { it.accountId == acc.id }
        } ?: 0
        FinanceAccountDialog(
            initial = editingAccount,
            currency = currency,
            canDelete = accounts.count { !it.archived } > 1,
            linkedItemsCount = linkedCount,
            onDismiss = {
                showAddAccount = false
                editingAccount = null
            },
            onSave = { acc ->
                vm.saveFinanceAccount(acc)
                showAddAccount = false
                editingAccount = null
            },
            onDelete = { acc ->
                vm.deleteFinanceAccount(acc)
                showAddAccount = false
                editingAccount = null
            },
        )
    }
    budgetDialogCat?.let { (cat, currentLimit) ->
        FinanceBudgetDialog(
            initialCategory = cat,
            currentLimitCents = currentLimit,
            currency = currency,
            onDismiss = { budgetDialogCat = null },
            onSave = { c, limit ->
                vm.saveFinanceBudget(c, limit)
                budgetDialogCat = null
            },
            onDelete = { c, prevLimit ->
                vm.deleteFinanceBudget(c, prevLimit)
                budgetDialogCat = null
            },
        )
    }
    if (showAddGoal || editingGoal != null) {
        SavingsGoalDialog(
            initial = editingGoal,
            accounts = accounts,
            currency = currency,
            today = today,
            onDismiss = {
                showAddGoal = false
                editingGoal = null
            },
            onSave = { goal ->
                vm.saveSavingsGoal(goal)
                showAddGoal = false
                editingGoal = null
            },
            onDelete = { goal ->
                vm.deleteSavingsGoal(goal)
                showAddGoal = false
                editingGoal = null
            },
        )
    }
    contributingGoal?.let { goal ->
        ContributeGoalDialog(
            goal = goal,
            accounts = accounts,
            currency = currency,
            onDismiss = { contributingGoal = null },
            onContribute = { amount, fromAcc ->
                vm.contributeToSavingsGoal(goal.id, amount, fromAcc, today)
                contributingGoal = null
            },
        )
    }
    if (showAddRecurring || editingRecurring != null) {
        FinanceRecurringDialog(
            initial = editingRecurring,
            accounts = accounts,
            currency = currency,
            defaultMonthOfYear = selectedMonth.monthValue,
            onDismiss = {
                showAddRecurring = false
                editingRecurring = null
            },
            onSave = { item ->
                vm.saveFinanceRecurring(item)
                showAddRecurring = false
                editingRecurring = null
            },
            onDelete = { item ->
                vm.deleteFinanceRecurring(item)
                showAddRecurring = false
                editingRecurring = null
            },
        )
    }
    if (showCurrencyDialog) {
        FinanceCurrencyDialog(
            current = currency,
            onDismiss = { showCurrencyDialog = false },
            onSelect = { picked ->
                context.saveFinanceCurrency(picked.code)
                showCurrencyDialog = false
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(host) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = {
                    Text(
                        "Finanzas",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(
                        onClick = { context.setFinanceHideAmounts(!hideAmounts) },
                        modifier = Modifier.semantics {
                            contentDescription = if (hideAmounts) "Mostrar importes" else "Ocultar importes"
                        },
                    ) {
                        FinanceEyeIcon(hidden = hideAmounts)
                    }
                    Surface(
                        onClick = { showCurrencyDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = "Cambiar divisa: ${currency.label}" },
                    ) {
                        Text(
                            "${currency.code} · ${currency.symbol}",
                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (selectedTab != FinanceTab.PROJECTION && !LocalPrivacy.current.locked) {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (selectedTab == FinanceTab.SAVINGS) showAddGoal = true
                        else showAddTx = true
                    },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = {
                        Text(
                            if (selectedTab == FinanceTab.SAVINGS) "Nueva hucha" else "Movimiento",
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                )
            }
        },
    ) { padding ->
        PrivateContent {
            Column(Modifier.padding(padding).fillMaxSize()) {
                SecondaryScrollableTabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    edgePadding = 12.dp,
                    containerColor = Color.Transparent,
                    divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
                ) {
                    FinanceTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            text = {
                                Text(
                                    tab.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                        )
                    }
                }

                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        Modifier.widthIn(max = 680.dp).fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (selectedTab) {
                            FinanceTab.OVERVIEW -> {
                                val showQuickStart = overview.netWorthCents == 0L && transactions.isEmpty() && recurring.isEmpty()
                                item(key = "hero") {
                                    NetWorthHeroCard(
                                        overview = overview,
                                        currency = currency,
                                        hideAmounts = hideAmounts,
                                        showAdjustAction = !showQuickStart,
                                        onAdjustBalances = { selectedTab = FinanceTab.SAVINGS },
                                    )
                                }
                                if (showQuickStart) {
                                    item(key = "first-steps") {
                                        FinanceQuickStartCard(
                                            onSetBalances = { selectedTab = FinanceTab.SAVINGS },
                                            onAddRecurring = { showAddRecurring = true },
                                        )
                                    }
                                }
                                item(key = "month-switcher-overview") {
                                    MonthSwitcherBar(
                                        month = selectedMonth,
                                        canGoForward = monthOffset < 0,
                                        onPrev = { monthOffset -= 1 },
                                        onNext = { if (monthOffset < 0) monthOffset += 1 },
                                    )
                                }
                                item(key = "kpi-row") {
                                    MonthlyKpiRow(overview, currency, hideAmounts)
                                }
                                if (overview.pendingRecurring.isNotEmpty()) {
                                    item(key = "pending-recurring") {
                                        PendingRecurringBanner(
                                            pending = overview.pendingRecurring,
                                            currency = currency,
                                            hideAmounts = hideAmounts,
                                            onApplyAll = { vm.applyAllPendingRecurring(overview.pendingRecurring, selectedMonth) },
                                            onManage = { selectedTab = FinanceTab.MOVEMENTS },
                                        )
                                    }
                                }
                                if (selectedMonth == currentYm && (overview.monthTxCount > 0 || overview.pendingRecurring.isNotEmpty())) {
                                    item(key = "month-runrate") {
                                        MonthRunRateCard(overview, currency, hideAmounts)
                                    }
                                }
                                item(key = "categories-section") {
                                    CategoriesAndBudgetsCard(
                                        categories = overview.categories,
                                        currency = currency,
                                        hideAmounts = hideAmounts,
                                        onAddBudget = { budgetDialogCat = null to null },
                                        onEditBudget = { cat, limit -> budgetDialogCat = cat to limit },
                                    )
                                }
                                overview.habitSavings?.let { bridge ->
                                    item(key = "habit-savings-bridge") {
                                        HabitSavingsBridgeCard(bridge, currency, hideAmounts)
                                    }
                                }
                            }

                            FinanceTab.MOVEMENTS -> {
                                item(key = "month-switcher-mov") {
                                    MonthSwitcherBar(
                                        month = selectedMonth,
                                        canGoForward = monthOffset < 0,
                                        onPrev = { monthOffset -= 1 },
                                        onNext = { if (monthOffset < 0) monthOffset += 1 },
                                    )
                                }
                                item(key = "recurring-section") {
                                    RecurringSectionCard(
                                        recurring = recurring,
                                        month = selectedMonth,
                                        today = today,
                                        currency = currency,
                                        hideAmounts = hideAmounts,
                                        expanded = recurringExpanded,
                                        onToggleExpand = { recurringExpanded = !recurringExpanded },
                                        onAdd = { showAddRecurring = true },
                                        onEdit = { editingRecurring = it },
                                        onApply = { vm.applyFinanceRecurring(it, selectedMonth) },
                                    )
                                }
                                val startDay = selectedMonth.atDay(1).toEpochDay()
                                val endDay = selectedMonth.atEndOfMonth().toEpochDay()
                                val monthAllTxs = transactions.filter { it.day in startDay..endDay }
                                val q = searchQuery.trim()
                                val filteredTxs = monthAllTxs.filter { tx ->
                                    (typeFilter == null || tx.type == typeFilter) &&
                                        (accountFilterId == null || tx.accountId == accountFilterId || tx.toAccountId == accountFilterId) &&
                                        (q.isEmpty() || tx.category.contains(q, true) || tx.note.contains(q, true))
                                }

                                if (monthAllTxs.isNotEmpty()) {
                                    item(key = "tx-filters") {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = searchQuery,
                                                onValueChange = { searchQuery = it },
                                                placeholder = { Text("Buscar por categoría o nota…") },
                                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                                trailingIcon = {
                                                    if (searchQuery.isNotEmpty()) {
                                                        IconButton(onClick = { searchQuery = "" }) {
                                                            Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                                                        }
                                                    }
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            Row(
                                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                FilterChip(
                                                    selected = typeFilter == null,
                                                    onClick = { typeFilter = null },
                                                    label = { Text("Todos") },
                                                )
                                                FinanceTxType.entries.forEach { t ->
                                                    FilterChip(
                                                        selected = typeFilter == t,
                                                        onClick = { typeFilter = if (typeFilter == t) null else t },
                                                        label = { Text(t.label) },
                                                    )
                                                }
                                            }
                                            if (overview.accounts.size > 1) {
                                                Row(
                                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    FilterChip(
                                                        selected = accountFilterId == null,
                                                        onClick = { accountFilterId = null },
                                                        label = { Text("Todas las cuentas") },
                                                    )
                                                    overview.accounts.forEach { ab ->
                                                        FilterChip(
                                                            selected = accountFilterId == ab.account.id,
                                                            onClick = {
                                                                accountFilterId = if (accountFilterId == ab.account.id) null else ab.account.id
                                                            },
                                                            label = { Text("${ab.account.emoji} ${ab.account.name}", maxLines = 1) },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (filteredTxs.isEmpty()) {
                                    val hasFilters = q.isNotEmpty() || typeFilter != null || accountFilterId != null
                                    item(key = "tx-empty") {
                                        EmptyFinanceCard(
                                            title = if (hasFilters) {
                                                "Sin movimientos con estos filtros"
                                            } else {
                                                "Aún no hay movimientos este mes"
                                            },
                                            body = if (hasFilters) {
                                                "Prueba a quitar los filtros activos para volver a ver todos los movimientos del mes."
                                            } else {
                                                "Registra un gasto, ingreso o traspaso con el botón + Movimiento para ver tu balance y proyecciones."
                                            },
                                            actionLabel = if (hasFilters) "Limpiar filtros" else "Registrar movimiento",
                                            onAction = {
                                                if (hasFilters) {
                                                    searchQuery = ""
                                                    typeFilter = null
                                                    accountFilterId = null
                                                } else {
                                                    showAddTx = true
                                                }
                                            },
                                        )
                                    }
                                } else {
                                    val grouped = filteredTxs.groupBy { it.day }.entries.sortedByDescending { it.key }
                                    grouped.forEach { (day, dayTxs) ->
                                        item(key = "day-hdr-$day") {
                                            val label = when (day) {
                                                today -> "Hoy"
                                                today - 1 -> "Ayer"
                                                else -> LocalDate.ofEpochDay(day).format(DAY_GROUP_FMT).replaceFirstChar { it.uppercase() }
                                            }
                                            Text(
                                                label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }
                                        items(dayTxs, key = { "tx-${it.id}" }) { tx ->
                                            TransactionRowCard(
                                                tx = tx,
                                                accountById = accountById,
                                                currency = currency,
                                                hideAmounts = hideAmounts,
                                                onClick = { editingTx = tx },
                                            )
                                        }
                                    }
                                }
                            }

                            FinanceTab.SAVINGS -> {
                                item(key = "accounts-header") {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text("Mis cuentas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "Total: ${formatMoney(overview.netWorthCents, currency, hidden = hideAmounts)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        FilledTonalButton(onClick = { showAddAccount = true }) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Cuenta")
                                        }
                                    }
                                }
                                items(overview.accounts, key = { "acc-${it.account.id}" }) { accBal ->
                                    AccountBalanceCard(
                                        item = accBal,
                                        currency = currency,
                                        hideAmounts = hideAmounts,
                                        onClick = { editingAccount = accBal.account },
                                    )
                                }
                                val archivedAccounts = accounts.filter { it.archived }
                                if (archivedAccounts.isNotEmpty()) {
                                    item(key = "archived-accounts-section") {
                                        ArchivedAccountsCard(
                                            accounts = archivedAccounts,
                                            expanded = archivedAccountsExpanded,
                                            onToggle = { archivedAccountsExpanded = !archivedAccountsExpanded },
                                            onRestore = { vm.restoreFinanceAccount(it) },
                                        )
                                    }
                                }
                                item(key = "goals-header") {
                                    Row(
                                        Modifier.fillMaxWidth().padding(top = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text("Huchas y metas de ahorro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            if (goals.isNotEmpty()) {
                                                Text(
                                                    "${formatMoney(overview.goalsTotalSavedCents, currency, hidden = hideAmounts)} de ${formatMoney(overview.goalsTotalTargetCents, currency, hidden = hideAmounts)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (goals.isEmpty()) {
                                    item(key = "goals-empty") {
                                        EmptyFinanceCard(
                                            title = "Crea tu primera hucha",
                                            body = "Pon nombre a tus objetivos (fondo de emergencia, viaje, coche…) y descubre cuándo los alcanzarás a tu ritmo actual.",
                                            actionLabel = "Crear hucha",
                                            onAction = { showAddGoal = true },
                                        )
                                    }
                                } else {
                                    val etaByGoalId = projection.goalEtas.associateBy { it.goal.id }
                                    items(goals, key = { "goal-${it.id}" }) { goal ->
                                        SavingsGoalCard(
                                            goal = goal,
                                            etaMonths = etaByGoalId[goal.id]?.baselineMonths,
                                            currentMonth = currentYm,
                                            currency = currency,
                                            hideAmounts = hideAmounts,
                                            onContribute = { contributingGoal = goal },
                                            onEdit = { editingGoal = goal },
                                        )
                                    }
                                }
                            }

                            FinanceTab.PROJECTION -> {
                                item(key = "horizon-picker") {
                                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                        ProjectionHorizon.entries.forEachIndexed { idx, h ->
                                            SegmentedButton(
                                                selected = horizon == h,
                                                onClick = { horizon = h },
                                                shape = SegmentedButtonDefaults.itemShape(idx, ProjectionHorizon.entries.size),
                                            ) {
                                                Text(h.label, maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                }
                                item(key = "projection-chart-card") {
                                    ProjectionChartCard(
                                        projection = projection,
                                        horizon = horizon,
                                        currency = currency,
                                        hideAmounts = hideAmounts,
                                    )
                                }
                                item(key = "what-if-simulator") {
                                    WhatIfSimulatorCard(
                                        overview = overview,
                                        recurring = recurring,
                                        projection = projection,
                                        horizon = horizon,
                                        extraMonthlySaveCents = extraMonthlySaveCents,
                                        currency = currency,
                                        hideAmounts = hideAmounts,
                                        onChangeExtra = { extraMonthlySaveCents = it },
                                    )
                                }
                                if (projection.goalEtas.isNotEmpty()) {
                                    item(key = "goal-etas-card") {
                                        GoalEtaImpactCard(
                                            projection = projection,
                                            currentMonth = currentYm,
                                            currency = currency,
                                            hideAmounts = hideAmounts,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetWorthHeroCard(
    overview: FinanceOverview,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
    showAdjustAction: Boolean = true,
    onAdjustBalances: () -> Unit,
) {
    val palette = LocalAppearance.current.palette
    val colors = MaterialTheme.colorScheme
    val isDark = palette.isDark(isSystemInDarkTheme())
    val heroBg = if (isDark) lerp(colors.surfaceContainerHigh, colors.primary, 0.16f) else palette.primary
    val onHero = if (isDark) colors.onSurface else palette.onPrimary
    val border = if (isDark) BorderStroke(1.dp, colors.primary.copy(alpha = 0.35f)) else null

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = heroBg,
        contentColor = onHero,
        border = border,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onAdjustBalances),
    ) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                val base = Offset(size.width, size.height)
                for (angle in listOf(-20f, 22f, 64f)) {
                    rotate(angle, base) {
                        drawOval(
                            onHero.copy(alpha = 0.06f),
                            base - Offset(104.dp.toPx(), 24.dp.toPx()),
                            Size(108.dp.toPx(), 48.dp.toPx()),
                        )
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Patrimonio total",
                        style = MaterialTheme.typography.labelLarge,
                        color = onHero.copy(alpha = 0.85f),
                    )
                    if (showAdjustAction) {
                        Surface(
                            onClick = onAdjustBalances,
                            shape = CircleShape,
                            color = onHero.copy(alpha = 0.16f),
                            contentColor = onHero,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(
                                "Ajustar saldos",
                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Text(
                    formatMoney(overview.netWorthCents, currency, hidden = hideAmounts),
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    letterSpacing = (-0.6).sp,
                    fontWeight = FontWeight.Bold,
                    color = onHero,
                    maxLines = 1,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Disponible",
                            style = MaterialTheme.typography.labelSmall,
                            color = onHero.copy(alpha = 0.76f),
                        )
                        Text(
                            formatMoney(overview.liquidCents, currency, hidden = hideAmounts),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = onHero,
                            maxLines = 1,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "En ahorro",
                            style = MaterialTheme.typography.labelSmall,
                            color = onHero.copy(alpha = 0.76f),
                        )
                        Text(
                            formatMoney(overview.savingsAccountsCents, currency, hidden = hideAmounts),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = onHero,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FinanceQuickStartCard(
    onSetBalances: () -> Unit,
    onAddRecurring: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Empieza en 2 pasos",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSecondaryContainer,
            )
            Text(
                "Indica cuánto dinero tienes hoy en tus cuentas y añade tus fijos (nómina, alquiler, suscripciones) para activar las proyecciones.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSecondaryContainer.copy(alpha = 0.88f),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilledTonalButton(onClick = onSetBalances) {
                    Text("Poner saldos")
                }
                OutlinedButton(onClick = onAddRecurring) {
                    Text("+ Fijo / suscripción")
                }
            }
        }
    }
}

@Composable
private fun ArchivedAccountsCard(
    accounts: List<FinanceAccount>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onRestore: (FinanceAccount) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.50f)),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Cuentas archivadas (${accounts.size}) ${if (expanded) "▾" else "▸"}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                )
            }
            if (expanded) {
                accounts.forEach { acc ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(acc.emoji, fontSize = 18.sp)
                            Text(
                                acc.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(onClick = { onRestore(acc) }) {
                            Text("Restaurar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthSwitcherBar(
    month: YearMonth,
    canGoForward: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val label = remember(month) { month.format(MONTH_YEAR_FMT).replaceFirstChar { it.uppercase() } }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onPrev) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes anterior")
            }
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = onNext, enabled = canGoForward) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mes siguiente")
            }
        }
    }
}

@Composable
private fun MonthlyKpiRow(
    overview: FinanceOverview,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val netColor = when {
        overview.monthNetCents > 0L -> colors.primary
        overview.monthNetCents < 0L -> colors.error
        else -> colors.onSurface
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KpiTile(
            title = "Ingresos",
            value = formatMoney(overview.monthIncomeCents, currency, hidden = hideAmounts, compactDecimals = true),
            subtitle = null,
            valueColor = colors.primary,
            modifier = Modifier.weight(1f),
        )
        KpiTile(
            title = "Gastos",
            value = formatMoney(overview.monthExpenseCents, currency, hidden = hideAmounts, compactDecimals = true),
            subtitle = if (overview.monthTxCount > 0) "${overview.monthTxCount} mov." else null,
            valueColor = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        KpiTile(
            title = "Ahorro",
            value = formatMoney(overview.monthNetCents, currency, hidden = hideAmounts, showPlus = true, compactDecimals = true),
            subtitle = overview.savingsRatePercent?.let { if (hideAmounts) "Tasa oculta" else "$it% tasa" },
            valueColor = netColor,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun KpiTile(
    title: String,
    value: String,
    subtitle: String?,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(
            Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PendingRecurringBanner(
    pending: List<FinanceRecurring>,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
    onApplyAll: () -> Unit,
    onManage: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val totalNet = pending.sumOf { if (it.type == FinanceTxType.INCOME) it.amountCents else -it.amountCents }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (pending.size == 1) "1 fijo / suscripción pendiente"
                else "${pending.size} fijos y suscripciones pendientes",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSecondaryContainer,
            )
            Text(
                pending.joinToString(" · ") { it.name } + " (${formatMoney(totalNet, currency, hidden = hideAmounts, showPlus = true)})",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSecondaryContainer.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onApplyAll) {
                    Text("Aplicar todos")
                }
                TextButton(onClick = onManage) {
                    Text("Revisar")
                }
            }
        }
    }
}

@Composable
private fun MonthRunRateCard(
    overview: FinanceOverview,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val positive = overview.projectedMonthNetCents >= 0L
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Estimación de cierre de mes",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
            )
            Text(
                "Si sigues a este ritmo cerrarás el mes con ${formatMoney(overview.projectedMonthExpenseCents, currency, hidden = hideAmounts)} en gastos y un balance de ${formatMoney(overview.projectedMonthNetCents, currency, hidden = hideAmounts, showPlus = true)}.",
                style = MaterialTheme.typography.bodySmall,
                color = if (positive) colors.onSurfaceVariant else colors.error,
            )
        }
    }
}

@Composable
private fun CategoriesAndBudgetsCard(
    categories: List<CategoryBreakdown>,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
    onAddBudget: () -> Unit,
    onEditBudget: (String, Long?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Gastos por categoría",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Toca una categoría para fijar presupuesto",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onAddBudget) {
                    Text("+ Presupuesto")
                }
            }

            if (categories.isEmpty()) {
                Text(
                    "Todavía no hay gastos registrados en este mes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            } else {
                val isDark = LocalAppearance.current.palette.isDark(isSystemInDarkTheme())
                val warningColor = if (isDark) Color(0xFFF3B35C) else Color(0xFF9A5B00)
                categories.forEach { cat ->
                    val progress = (cat.budgetRatio ?: cat.shareOfExpense).coerceIn(0f, 1f)
                    val animProgress by animateFloatAsState(progress, tween(350), label = "CatBar")
                    val barColor = when {
                        cat.overBudget -> colors.error
                        cat.nearLimit -> warningColor
                        else -> Color(cat.color)
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onEditBudget(cat.category, cat.limitCents) }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(cat.emoji, fontSize = 18.sp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    cat.category,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val statusText = when {
                                    cat.overBudget -> "Superado · límite ${formatMoney(cat.limitCents ?: 0L, currency, hidden = hideAmounts, compactDecimals = true)}"
                                    cat.nearLimit -> "Cerca del límite (${((cat.budgetRatio ?: 0f) * 100).roundToInt()}%)"
                                    cat.limitCents != null -> "Presupuesto: ${formatMoney(cat.limitCents, currency, hidden = hideAmounts, compactDecimals = true)}"
                                    else -> "${(cat.shareOfExpense * 100).roundToInt()}% del gasto mensual"
                                }
                                Text(
                                    statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (cat.overBudget) colors.error else if (cat.nearLimit) warningColor else colors.onSurfaceVariant,
                                )
                            }
                            Text(
                                formatMoney(cat.spentCents, currency, hidden = hideAmounts),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (cat.overBudget) colors.error else colors.onSurface,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animProgress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = barColor,
                            trackColor = colors.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitSavingsBridgeCard(
    bridge: com.diaadia.app.logic.HabitSavingsBridge,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "🌱 Ahorro generado por tus hábitos",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onPrimaryContainer,
            )
            Text(
                "Tus ${bridge.habitCount} ${if (bridge.habitCount == 1) "hábito de reducción ha" else "hábitos de reducción han"} evitado unos ${formatMoney(bridge.totalSavedCents, currency, hidden = hideAmounts)} acumulados (~${formatMoney(bridge.monthlyEstimateCents, currency, hidden = hideAmounts, compactDecimals = true)}/mes).",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onPrimaryContainer.copy(alpha = 0.88f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecurringSectionCard(
    recurring: List<FinanceRecurring>,
    month: YearMonth,
    today: Long,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (FinanceRecurring) -> Unit,
    onApply: (FinanceRecurring) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val summary = remember(recurring) { computeRecurringSummary(recurring) }
    var freqFilter by rememberSaveable { mutableStateOf<FinanceFrequency?>(null) }
    val filtered = remember(recurring, freqFilter) {
        if (freqFilter == null) recurring else recurring.filter { it.frequency == freqFilter }
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Fijos y suscripciones (${recurring.size}) ${if (expanded) "▾" else "▸"}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (summary.activeExpenseCount > 0) {
                            "Gastos fijos: ${formatMoney(summary.monthlyExpenseEquivCents, currency, hidden = hideAmounts, compactDecimals = true)}/mes · ${formatMoney(summary.yearlyExpenseEquivCents, currency, hidden = hideAmounts, compactDecimals = true)}/año"
                        } else {
                            "Semanales, mensuales, trimestrales o anuales"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (summary.activeExpenseCount > 0) colors.primary else colors.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onAdd) { Text("+ Fijo") }
            }
            if (expanded) {
                if (recurring.isEmpty()) {
                    Text(
                        "Controla suscripciones (streaming, gimnasio, Prime anual…), alquiler o nómina con su periodicidad real y ve su impacto mensual y anual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                } else {
                    val usedFreqs = remember(recurring) { recurring.map { it.frequency }.distinct().sortedBy { it.ordinal } }
                    if (usedFreqs.size > 1) {
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = freqFilter == null,
                                onClick = { freqFilter = null },
                                label = { Text("Todas", maxLines = 1) },
                            )
                            usedFreqs.forEach { f ->
                                FilterChip(
                                    selected = freqFilter == f,
                                    onClick = { freqFilter = if (freqFilter == f) null else f },
                                    label = { Text(f.label, maxLines = 1) },
                                )
                            }
                        }
                    }
                    filtered.forEach { item ->
                        val dueThisMonth = isRecurringDueInMonth(item, month)
                        val pending = isRecurringPending(item, month, today)
                        val spec = financeCategorySpec(item.category, isIncome = item.type == FinanceTxType.INCOME)
                        val signed = if (item.type == FinanceTxType.INCOME) item.amountCents else -item.amountCents
                        val monthEquiv = monthlyEquivalentCents(item)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().clickable { onEdit(item) },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(spec.emoji, fontSize = 18.sp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        recurringScheduleSubtitle(item) + if (!item.active) " · Pausado" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.frequency != FinanceFrequency.MONTHLY) {
                                        Text(
                                            "≈ ${formatMoney(monthEquiv, currency, hidden = hideAmounts)}/mes",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.primary,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "${formatMoney(signed, currency, hidden = hideAmounts, showPlus = true, compactDecimals = true)}/${item.frequency.shortLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.type == FinanceTxType.INCOME) colors.primary else colors.onSurface,
                                    )
                                    when {
                                        !item.active -> Text(
                                            "Pausado",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                        !dueThisMonth -> Text(
                                            "Otro mes",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                        pending -> Surface(
                                            onClick = { onApply(item) },
                                            shape = CircleShape,
                                            color = colors.primaryContainer,
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Text(
                                                "Aplicar",
                                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.onPrimaryContainer,
                                            )
                                        }
                                        else -> Text(
                                            "✓ Al día",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.primary,
                                        )
                                    }
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Editar ${item.name}",
                                    tint = colors.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionRowCard(
    tx: FinanceTransaction,
    accountById: Map<Long, FinanceAccount>,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val spec = financeCategorySpec(tx.category, isIncome = tx.type == FinanceTxType.INCOME)
    val accName = accountById[tx.accountId]?.name ?: "Cuenta"
    val destName = tx.toAccountId?.let { accountById[it]?.name }
    val subtitle = buildString {
        if (tx.type == FinanceTxType.TRANSFER && destName != null) {
            append("$accName → $destName")
        } else {
            append(accName)
        }
        if (tx.note.isNotBlank()) {
            append(" · ")
            append(tx.note)
        }
    }
    val signedAmount = when (tx.type) {
        FinanceTxType.INCOME -> tx.amountCents
        FinanceTxType.EXPENSE -> -tx.amountCents
        FinanceTxType.TRANSFER -> tx.amountCents
    }
    val amountText = when (tx.type) {
        FinanceTxType.TRANSFER -> formatMoney(tx.amountCents, currency, hidden = hideAmounts)
        else -> formatMoney(signedAmount, currency, hidden = hideAmounts, showPlus = true)
    }
    val amountColor = when (tx.type) {
        FinanceTxType.INCOME -> colors.primary
        FinanceTxType.EXPENSE -> colors.onSurface
        FinanceTxType.TRANSFER -> colors.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.50f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color(spec.color).copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(spec.emoji, fontSize = 18.sp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    tx.category,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                amountText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = amountColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AccountBalanceCard(
    item: AccountBalance,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color(item.account.color).copy(alpha = 0.18f),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(item.account.emoji, fontSize = 20.sp)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.account.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    item.account.kind.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatMoney(item.balanceCents, currency, hidden = hideAmounts),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (item.balanceCents < 0L) colors.error else colors.onSurface,
                )
                if (item.monthFlowCents != 0L) {
                    Text(
                        "${formatMoney(item.monthFlowCents, currency, hidden = hideAmounts, showPlus = true, compactDecimals = true)} este mes",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.monthFlowCents > 0L) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Editar ${item.account.name}",
                tint = colors.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoal,
    etaMonths: Int?,
    currentMonth: YearMonth,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
    onContribute: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val ratio = (goal.savedCents.toFloat() / goal.targetCents.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val animRatio by animateFloatAsState(ratio, tween(400), label = "GoalBar")
    val pct = (ratio * 100f).roundToInt()
    val completed = goal.savedCents >= goal.targetCents

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(goal.emoji, fontSize = 24.sp)
                Column(Modifier.weight(1f)) {
                    Text(
                        goal.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${formatMoney(goal.savedCents, currency, hidden = hideAmounts)} / ${formatMoney(goal.targetCents, currency, hidden = hideAmounts)} ($pct%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (!completed) {
                    FilledTonalButton(
                        onClick = onContribute,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("+ Aportar", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Surface(shape = CircleShape, color = colors.primaryContainer) {
                        Text(
                            "✓ Meta",
                            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimaryContainer,
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { animRatio },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = colors.primary,
                trackColor = colors.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )
            val etaText = when {
                completed -> "¡Objetivo completado!"
                etaMonths == null -> "A tu ritmo actual no hay ahorro mensual neto positivo todavía."
                etaMonths <= 1 -> "Al ritmo actual lo completarás el próximo mes."
                else -> {
                    val etaDate = currentMonth.plusMonths(etaMonths.toLong()).format(ETA_MONTH_FMT).replaceFirstChar { it.uppercase() }
                    "Al ritmo actual: ~$etaMonths meses ($etaDate)"
                }
            }
            Text(etaText, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProjectionChartCard(
    projection: FinanceProjection,
    horizon: ProjectionHorizon,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val visiblePoints = remember(projection, horizon) {
        projection.points.take(horizon.months + 1)
    }
    val endPoint = visiblePoints.last()
    val hasSim = projection.extraMonthlySaveCents > 0L

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Proyección a ${horizon.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    projection.basisDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            val hasAnyData = projection.currentNetWorthCents != 0L ||
                projection.baselineMonthlyNetCents != 0L ||
                hasSim

            if (!hasAnyData) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Tu curva aparecerá aquí en cuanto añadas un saldo inicial, un fijo o pruebes el simulador «¿Y si…?» de abajo.",
                        Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            } else {
                FinanceProjectionChart(
                    points = visiblePoints,
                    currency = currency,
                    hideAmounts = hideAmounts,
                    showSimulated = hasSim,
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiTile(
                    title = "Ritmo/mes",
                    value = formatMoney(projection.baselineMonthlyNetCents, currency, hidden = hideAmounts, showPlus = true, compactDecimals = true),
                    subtitle = null,
                    valueColor = if (projection.baselineMonthlyNetCents >= 0L) colors.primary else colors.error,
                    modifier = Modifier.weight(1f),
                )
                KpiTile(
                    title = "En ${horizon.label}",
                    value = formatMoney(endPoint.baselineCents, currency, hidden = hideAmounts, compactDecimals = true),
                    subtitle = if (hasSim) "Sin cambios" else null,
                    valueColor = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (hasSim) {
                    KpiTile(
                        title = "Simulado",
                        value = formatMoney(endPoint.simulatedCents, currency, hidden = hideAmounts, compactDecimals = true),
                        subtitle = "+${formatMoney(endPoint.simulatedCents - endPoint.baselineCents, currency, hidden = hideAmounts, compactDecimals = true)}",
                        valueColor = colors.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhatIfSimulatorCard(
    overview: FinanceOverview,
    recurring: List<FinanceRecurring>,
    projection: FinanceProjection,
    horizon: ProjectionHorizon,
    extraMonthlySaveCents: Long,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
    onChangeExtra: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val maxSliderUnits = 1000f
    val currentUnits = (extraMonthlySaveCents / 100L).toFloat().coerceIn(0f, maxSliderUnits)
    val deltaInHorizon = extraMonthlySaveCents * horizon.months.toLong()

    val quickScenarios = remember(overview.categories, recurring, currency) {
        val list = mutableListOf<Pair<String, Long>>()
        val subMonthly = recurring
            .filter { it.active && it.type == FinanceTxType.EXPENSE && it.category.equals("Suscripciones", ignoreCase = true) }
            .sumOf(::monthlyEquivalentCents)
        if (subMonthly >= 5_00L) {
            val cut = (((subMonthly * 0.50) / 100.0).roundToLong() * 100L).coerceAtLeast(5_00L)
            list.add("−50% Suscripciones" to cut)
        }
        val topCats = overview.categories.filter { it.spentCents >= 20_00L }.take(3)
        topCats.forEach { cat ->
            val cutCents = (((cat.spentCents * 0.20) / 500.0).roundToLong() * 500L).coerceAtLeast(5_00L)
            list.add("−20% ${cat.category}" to cutCents)
        }
        if (list.isEmpty()) {
            listOf(
                "+${formatMoney(50_00L, currency, compactDecimals = true)}/mes" to 50_00L,
                "+${formatMoney(100_00L, currency, compactDecimals = true)}/mes" to 100_00L,
                "+${formatMoney(200_00L, currency, compactDecimals = true)}/mes" to 200_00L,
            )
        } else {
            list.distinctBy { it.first }.take(3)
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Simulador «¿Y si…?»",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Prueba a ahorrar un poco más cada mes y mira el impacto",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (extraMonthlySaveCents > 0L) {
                    TextButton(onClick = { onChangeExtra(0L) }) { Text("Reiniciar") }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                quickScenarios.forEach { (label, cents) ->
                    FilterChip(
                        selected = extraMonthlySaveCents == cents,
                        onClick = { onChangeExtra(if (extraMonthlySaveCents == cents) 0L else cents) },
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Ahorro extra mensual", style = MaterialTheme.typography.labelLarge)
                Text(
                    "+${formatMoney(extraMonthlySaveCents, currency, hidden = hideAmounts, compactDecimals = true)}/mes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.tertiary,
                )
            }

            Slider(
                value = currentUnits,
                onValueChange = { raw ->
                    val snapped = ((raw / 10f).roundToInt() * 10).coerceIn(0, 1000)
                    onChangeExtra(snapped.toLong() * 100L)
                },
                valueRange = 0f..maxSliderUnits,
            )

            if (extraMonthlySaveCents > 0L) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.tertiaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "En ${horizon.label} acumularías ${formatMoney(deltaInHorizon, currency, hidden = hideAmounts, showPlus = true)} adicionales respecto a tu tendencia actual.",
                        Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalEtaImpactCard(
    projection: FinanceProjection,
    currentMonth: YearMonth,
    currency: FinanceCurrency,
    hideAmounts: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Cuándo alcanzarías tus huchas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            projection.goalEtas.forEach { eta ->
                val activeMonths = if (projection.extraMonthlySaveCents > 0L) eta.simulatedMonths else eta.baselineMonths
                val dateStr = activeMonths?.takeIf { it > 0 }?.let {
                    currentMonth.plusMonths(it.toLong()).format(ETA_MONTH_FMT).replaceFirstChar { c -> c.uppercase() }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(eta.goal.emoji, fontSize = 20.sp)
                    Column(Modifier.weight(1f)) {
                        Text(eta.goal.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (eta.remainingCents == 0L) "Completada"
                            else "Faltan ${formatMoney(eta.remainingCents, currency, hidden = hideAmounts, compactDecimals = true)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            when {
                                eta.remainingCents == 0L -> "✓ Lista"
                                activeMonths == null -> "Sin ritmo +"
                                activeMonths <= 1 -> "~1 mes"
                                else -> "$activeMonths meses · $dateStr"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (eta.monthsSaved > 0) colors.tertiary else colors.onSurface,
                        )
                        if (eta.monthsSaved > 0) {
                            Text(
                                "${eta.monthsSaved} ${if (eta.monthsSaved == 1) "mes antes" else "meses antes"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.tertiary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFinanceCard(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            OutlinedButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

package com.diaadia.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.FinanceAccount
import com.diaadia.app.data.FinanceAccountKind
import com.diaadia.app.data.FinanceFrequency
import com.diaadia.app.data.FinanceRecurring
import com.diaadia.app.data.FinanceTransaction
import com.diaadia.app.data.FinanceTxType
import com.diaadia.app.data.SavingsGoal
import com.diaadia.app.logic.DEFAULT_EXPENSE_CATEGORIES
import com.diaadia.app.logic.DEFAULT_INCOME_CATEGORIES
import com.diaadia.app.logic.FINANCE_CURRENCIES
import com.diaadia.app.logic.FinanceCurrency
import com.diaadia.app.logic.RECURRING_PRESETS
import com.diaadia.app.logic.formatMoney
import com.diaadia.app.logic.formatMoneyInput
import com.diaadia.app.logic.monthShortNameEs
import com.diaadia.app.logic.monthlyEquivalentCents
import com.diaadia.app.logic.parseMoneyCents
import com.diaadia.app.logic.yearlyEquivalentCents
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val FINANCE_DATE_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("es"))

@Composable
private fun DestructiveConfirmSection(
    buttonLabel: String,
    confirmPrompt: String,
    confirmActionLabel: String,
    onConfirm: () -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    if (!confirming) {
        TextButton(onClick = { confirming = true }) {
            Text(buttonLabel, color = colors.error)
        }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.errorContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    confirmPrompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onErrorContainer,
                    fontWeight = FontWeight.Medium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.error,
                            contentColor = colors.onError,
                        ),
                    ) {
                        Text(confirmActionLabel)
                    }
                    TextButton(onClick = { confirming = false }) {
                        Text("Cancelar")
                    }
                }
            }
        }
    }
}

private fun positiveAmountError(text: String, touched: Boolean): String? {
    if (!touched && text.isBlank()) return null
    if (text.isBlank()) return "Introduce un importe mayor que 0"
    val parsed = parseMoneyCents(text)
    return when {
        parsed == null -> "Formato no válido (usa números, ej. 12,50)"
        parsed <= 0L -> "El importe debe ser mayor que 0"
        else -> null
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FinanceTransactionDialog(
    initial: FinanceTransaction?,
    accounts: List<FinanceAccount>,
    recentCategories: List<String>,
    currency: FinanceCurrency,
    today: Long,
    onDismiss: () -> Unit,
    onSave: (FinanceTransaction) -> Unit,
    onDelete: ((FinanceTransaction) -> Unit)? = null,
) {
    val context = LocalContext.current
    val activeAccounts = remember(accounts) { accounts.filter { !it.archived } }
    var type by remember { mutableStateOf(initial?.type ?: FinanceTxType.EXPENSE) }
    var amountText by remember { mutableStateOf(initial?.amountCents?.let(::formatMoneyInput).orEmpty()) }
    var amountTouched by remember { mutableStateOf(false) }
    var category by remember {
        mutableStateOf(
            initial?.category?.takeIf { it.isNotBlank() }
                ?: if (type == FinanceTxType.INCOME) DEFAULT_INCOME_CATEGORIES.first().name
                else DEFAULT_EXPENSE_CATEGORIES.first().name
        )
    }
    var showAllCategories by remember { mutableStateOf(false) }
    var customCatMode by remember { mutableStateOf(false) }
    var customCatText by remember { mutableStateOf("") }
    var customCatTouched by remember { mutableStateOf(false) }
    var accountId by remember {
        mutableStateOf(initial?.accountId?.takeIf { id -> activeAccounts.any { it.id == id } } ?: activeAccounts.firstOrNull()?.id ?: 0L)
    }
    var toAccountId by remember {
        mutableStateOf(
            initial?.toAccountId?.takeIf { id -> id != accountId && activeAccounts.any { it.id == id } }
                ?: activeAccounts.firstOrNull { it.id != accountId }?.id
        )
    }
    var day by remember { mutableStateOf(initial?.day ?: today) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }

    val parsedCents = parseMoneyCents(amountText)
    val amountError = positiveAmountError(amountText, amountTouched)
    val customCatError = if (customCatMode && customCatText.isBlank() && (customCatTouched || amountTouched)) {
        "Escribe el nombre de la categoría"
    } else null
    val resolvedCategory = if (type == FinanceTxType.TRANSFER) "Traspaso"
    else if (customCatMode) customCatText.trim()
    else category
    val validTransfer = type != FinanceTxType.TRANSFER || (toAccountId != null && toAccountId != accountId)
    val transferError = if (type == FinanceTxType.TRANSFER && !validTransfer) "Elige una cuenta de destino distinta" else null
    val canSave = parsedCents != null && parsedCents > 0L && accountId > 0L && validTransfer && resolvedCategory.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Nuevo movimiento" else "Editar movimiento")
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    FinanceTxType.entries.forEachIndexed { idx, option ->
                        val enabled = option != FinanceTxType.TRANSFER || activeAccounts.size >= 2
                        SegmentedButton(
                            selected = type == option,
                            enabled = enabled,
                            onClick = {
                                type = option
                                customCatMode = false
                                showAllCategories = false
                                when (option) {
                                    FinanceTxType.EXPENSE -> if (DEFAULT_EXPENSE_CATEGORIES.none { it.name.equals(category, true) }) {
                                        category = DEFAULT_EXPENSE_CATEGORIES.first().name
                                    }
                                    FinanceTxType.INCOME -> if (DEFAULT_INCOME_CATEGORIES.none { it.name.equals(category, true) }) {
                                        category = DEFAULT_INCOME_CATEGORIES.first().name
                                    }
                                    FinanceTxType.TRANSFER -> {
                                        if (toAccountId == null || toAccountId == accountId) {
                                            toAccountId = activeAccounts.firstOrNull { it.id != accountId }?.id
                                        }
                                    }
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, FinanceTxType.entries.size),
                        ) {
                            Text(option.label, maxLines = 1, softWrap = false)
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        amountTouched = true
                    },
                    label = { Text("Importe (${currency.symbol})") },
                    placeholder = { Text("0,00") },
                    isError = amountError != null,
                    supportingText = amountError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (type != FinanceTxType.TRANSFER) {
                    val baseCats = if (type == FinanceTxType.INCOME) DEFAULT_INCOME_CATEGORIES else DEFAULT_EXPENSE_CATEGORIES
                    val extraCats = remember(recentCategories, baseCats) {
                        recentCategories.filter { c ->
                            !c.equals("Traspaso", ignoreCase = true) &&
                                baseCats.none { it.name.equals(c, ignoreCase = true) }
                        }
                    }
                    // Progressive disclosure: show 6 most relevant categories first (selected + recent + defaults), expand rest on demand
                    val prioritizedBase = remember(baseCats, recentCategories, category) {
                        val recentLower = recentCategories.map { it.lowercase(Locale.ROOT) }
                        baseCats.sortedBy { spec ->
                            when {
                                spec.name.equals(category, ignoreCase = true) -> -2
                                recentLower.indexOf(spec.name.lowercase(Locale.ROOT)) >= 0 -> recentLower.indexOf(spec.name.lowercase(Locale.ROOT))
                                else -> 100 + baseCats.indexOf(spec)
                            }
                        }
                    }
                    val visibleBase = if (showAllCategories || prioritizedBase.size <= 6) prioritizedBase else prioritizedBase.take(6)

                    Text("Categoría", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        visibleBase.forEach { spec ->
                            FilterChip(
                                selected = !customCatMode && category.equals(spec.name, ignoreCase = true),
                                onClick = {
                                    customCatMode = false
                                    category = spec.name
                                },
                                label = { Text("${spec.emoji} ${spec.name}", maxLines = 1) },
                            )
                        }
                        if (showAllCategories) {
                            extraCats.forEach { cat ->
                                FilterChip(
                                    selected = !customCatMode && category.equals(cat, ignoreCase = true),
                                    onClick = {
                                        customCatMode = false
                                        category = cat
                                    },
                                    label = { Text("🏷️ $cat", maxLines = 1) },
                                )
                            }
                        }
                        if (prioritizedBase.size > 6 || extraCats.isNotEmpty()) {
                            FilterChip(
                                selected = showAllCategories,
                                onClick = { showAllCategories = !showAllCategories },
                                label = { Text(if (showAllCategories) "Menos ▴" else "Más ▾", maxLines = 1) },
                            )
                        }
                        FilterChip(
                            selected = customCatMode,
                            onClick = { customCatMode = !customCatMode },
                            label = { Text("+ Otra", maxLines = 1) },
                        )
                    }
                    if (customCatMode) {
                        OutlinedTextField(
                            value = customCatText,
                            onValueChange = {
                                customCatText = it.take(36)
                                customCatTouched = true
                            },
                            label = { Text("Nombre de la categoría") },
                            placeholder = { Text("Ej. Mascotas, Gimnasio…") },
                            isError = customCatError != null,
                            supportingText = customCatError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Text(
                    if (type == FinanceTxType.TRANSFER) "Desde cuenta" else "Cuenta",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    activeAccounts.forEach { acc ->
                        FilterChip(
                            selected = accountId == acc.id,
                            onClick = {
                                accountId = acc.id
                                if (type == FinanceTxType.TRANSFER && toAccountId == acc.id) {
                                    toAccountId = activeAccounts.firstOrNull { it.id != acc.id }?.id
                                }
                            },
                            label = { Text("${acc.emoji} ${acc.name}", maxLines = 1) },
                        )
                    }
                }

                if (type == FinanceTxType.TRANSFER) {
                    Text("Hacia cuenta", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        activeAccounts.filter { it.id != accountId }.forEach { acc ->
                            FilterChip(
                                selected = toAccountId == acc.id,
                                onClick = { toAccountId = acc.id },
                                label = { Text("${acc.emoji} ${acc.name}", maxLines = 1) },
                            )
                        }
                    }
                    if (transferError != null) {
                        Text(transferError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Fecha", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = {
                        dateDialog(context, LocalDate.ofEpochDay(day)) { picked ->
                            day = picked.toEpochDay()
                        }.show()
                    }) {
                        Text(LocalDate.ofEpochDay(day).format(FINANCE_DATE_FMT))
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(160) },
                    label = { Text("Nota (opcional)") },
                    placeholder = { Text("Ej. Compra semanal, cena con amigos…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (initial != null && onDelete != null) {
                    DestructiveConfirmSection(
                        buttonLabel = "Eliminar movimiento",
                        confirmPrompt = "¿Eliminar este movimiento? Podrás deshacerlo justo después desde el aviso inferior.",
                        confirmActionLabel = "Sí, eliminar",
                        onConfirm = { onDelete(initial) },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    amountTouched = true
                    if (!canSave) return@Button
                    val cents = parsedCents ?: return@Button
                    onSave(
                        FinanceTransaction(
                            id = initial?.id ?: 0L,
                            day = day,
                            amountCents = cents,
                            type = type,
                            category = resolvedCategory,
                            accountId = accountId,
                            toAccountId = if (type == FinanceTxType.TRANSFER) toAccountId else null,
                            note = note.trim(),
                            recurringId = initial?.recurringId,
                        )
                    )
                },
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FinanceAccountDialog(
    initial: FinanceAccount?,
    currency: FinanceCurrency,
    canDelete: Boolean,
    linkedItemsCount: Int = 0,
    onDismiss: () -> Unit,
    onSave: (FinanceAccount) -> Unit,
    onDelete: ((FinanceAccount) -> Unit)? = null,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var nameTouched by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf(initial?.kind ?: FinanceAccountKind.BANK) }
    var emoji by remember { mutableStateOf(initial?.emoji ?: kind.emoji) }
    var isDebt by remember { mutableStateOf((initial?.initialCents ?: 0L) < 0L) }
    var initialText by remember {
        mutableStateOf(
            initial?.initialCents?.takeIf { it != 0L }?.let { formatMoneyInput(abs(it)) }.orEmpty()
        )
    }
    var amountTouched by remember { mutableStateOf(false) }

    val parsedAbs = if (initialText.isBlank()) 0L else parseMoneyCents(initialText)
    val signedInitial = parsedAbs?.let { if (isDebt && it > 0L) -it else it }
    val nameError = if (nameTouched && name.isBlank()) "Escribe un nombre para la cuenta" else null
    val amountError = if (amountTouched && initialText.isNotBlank() && parsedAbs == null) {
        "Formato no válido (usa números, ej. 1.250,00)"
    } else null
    val canSave = name.isNotBlank() && signedInitial != null
    val emojiOptions = listOf("🏦", "💵", "🐷", "💳", "💼", "🪙", "📈", "🏠")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nueva cuenta" else "Editar cuenta") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(40)
                        nameTouched = true
                    },
                    label = { Text("Nombre de la cuenta") },
                    placeholder = { Text("Ej. Cuenta nómina, Revolut, Efectivo…") },
                    isError = nameError != null,
                    supportingText = nameError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Tipo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FinanceAccountKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = {
                                kind = k
                                if (initial == null) emoji = k.emoji
                            },
                            label = { Text("${k.emoji} ${k.label}", maxLines = 1) },
                        )
                    }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !isDebt,
                        onClick = { isDebt = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("Saldo positivo (+)") }
                    SegmentedButton(
                        selected = isDebt,
                        onClick = { isDebt = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Deuda (−)") }
                }
                OutlinedTextField(
                    value = initialText,
                    onValueChange = {
                        initialText = it
                        amountTouched = true
                    },
                    label = { Text(if (isDebt) "Deuda inicial (${currency.symbol})" else "Saldo inicial (${currency.symbol})") },
                    placeholder = { Text("0,00") },
                    isError = amountError != null,
                    supportingText = {
                        Text(
                            amountError ?: "El saldo actual se calcula sumando tus movimientos a este saldo inicial."
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Icono", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    emojiOptions.forEach { e ->
                        FilterChip(
                            selected = emoji == e,
                            onClick = { emoji = e },
                            label = { Text(e) },
                        )
                    }
                }
                if (initial != null && canDelete && onDelete != null) {
                    val hasHistory = linkedItemsCount > 0
                    DestructiveConfirmSection(
                        buttonLabel = if (hasHistory) "Archivar cuenta" else "Eliminar cuenta",
                        confirmPrompt = if (hasHistory) {
                            "Esta cuenta tiene $linkedItemsCount ${if (linkedItemsCount == 1) "registro vinculado" else "registros vinculados"}. Se archivará para conservar tu historial sin dejar datos huérfanos."
                        } else {
                            "¿Eliminar esta cuenta? Podrás deshacerlo justo después."
                        },
                        confirmActionLabel = if (hasHistory) "Archivar" else "Sí, eliminar",
                        onConfirm = { onDelete(initial) },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    nameTouched = true
                    amountTouched = true
                    if (!canSave) return@Button
                    val initCents = signedInitial ?: 0L
                    val color = when (kind) {
                        FinanceAccountKind.BANK -> 0xFF3F7CAC
                        FinanceAccountKind.CASH -> 0xFF2E7D6B
                        FinanceAccountKind.SAVINGS -> 0xFFD9822B
                        FinanceAccountKind.CARD -> 0xFF8E5BB5
                    }
                    onSave(
                        FinanceAccount(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            emoji = emoji,
                            color = initial?.color ?: color,
                            kind = kind,
                            initialCents = initCents,
                            archived = false,
                            sortOrder = initial?.sortOrder ?: 0,
                        )
                    )
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FinanceBudgetDialog(
    initialCategory: String?,
    currentLimitCents: Long?,
    currency: FinanceCurrency,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
    onDelete: ((String, Long?) -> Unit)? = null,
) {
    var category by remember { mutableStateOf(initialCategory ?: DEFAULT_EXPENSE_CATEGORIES.first().name) }
    var limitText by remember { mutableStateOf(currentLimitCents?.let(::formatMoneyInput).orEmpty()) }
    var limitTouched by remember { mutableStateOf(false) }
    val parsedLimit = parseMoneyCents(limitText)
    val limitError = positiveAmountError(limitText, limitTouched)
    val canSave = category.isNotBlank() && parsedLimit != null && parsedLimit > 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (currentLimitCents == null) "Presupuesto mensual" else "Editar presupuesto") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (initialCategory == null) {
                    Text("Categoría", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DEFAULT_EXPENSE_CATEGORIES.forEach { spec ->
                            FilterChip(
                                selected = category.equals(spec.name, ignoreCase = true),
                                onClick = { category = spec.name },
                                label = { Text("${spec.emoji} ${spec.name}", maxLines = 1) },
                            )
                        }
                    }
                } else {
                    Text(
                        "Categoría: $initialCategory",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                OutlinedTextField(
                    value = limitText,
                    onValueChange = {
                        limitText = it
                        limitTouched = true
                    },
                    label = { Text("Límite mensual (${currency.symbol})") },
                    placeholder = { Text("Ej. 300") },
                    isError = limitError != null,
                    supportingText = {
                        Text(limitError ?: "Verás un aviso suave al llegar al 80 % y si superas el límite.")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (currentLimitCents != null && onDelete != null) {
                    DestructiveConfirmSection(
                        buttonLabel = "Quitar presupuesto",
                        confirmPrompt = "¿Quitar el presupuesto mensual de $category?",
                        confirmActionLabel = "Quitar",
                        onConfirm = { onDelete(category, currentLimitCents) },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    limitTouched = true
                    if (!canSave) return@Button
                    parsedLimit?.let { onSave(category, it) }
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SavingsGoalDialog(
    initial: SavingsGoal?,
    accounts: List<FinanceAccount>,
    currency: FinanceCurrency,
    today: Long,
    onDismiss: () -> Unit,
    onSave: (SavingsGoal) -> Unit,
    onDelete: ((SavingsGoal) -> Unit)? = null,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var nameTouched by remember { mutableStateOf(false) }
    var emoji by remember { mutableStateOf(initial?.emoji ?: "🎯") }
    var targetText by remember { mutableStateOf(initial?.targetCents?.let(::formatMoneyInput).orEmpty()) }
    var targetTouched by remember { mutableStateOf(false) }
    var savedText by remember { mutableStateOf(initial?.savedCents?.takeIf { it > 0L }?.let(::formatMoneyInput).orEmpty()) }
    var savedTouched by remember { mutableStateOf(false) }
    var deadlineDay by remember { mutableStateOf(initial?.deadlineDay) }
    var linkedAccountId by remember { mutableStateOf(initial?.accountId) }

    val parsedTarget = parseMoneyCents(targetText)
    val parsedSaved = if (savedText.isBlank()) 0L else parseMoneyCents(savedText)
    val nameError = if (nameTouched && name.isBlank()) "Pon un nombre a tu hucha" else null
    val targetError = positiveAmountError(targetText, targetTouched)
    val savedError = if (savedTouched && savedText.isNotBlank() && parsedSaved == null) "Formato no válido" else null
    val canSave = name.isNotBlank() && parsedTarget != null && parsedTarget > 0L && parsedSaved != null && parsedSaved >= 0L
    val emojiOptions = listOf("🎯", "✈️", "🛡️", "🏠", "💻", "🚗", "🎓", "💍", "🌿")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nueva hucha / meta" else "Editar hucha") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(40)
                        nameTouched = true
                    },
                    label = { Text("Nombre de la meta") },
                    placeholder = { Text("Ej. Fondo de emergencia, Viaje a Japón…") },
                    isError = nameError != null,
                    supportingText = nameError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    emojiOptions.forEach { e ->
                        FilterChip(selected = emoji == e, onClick = { emoji = e }, label = { Text(e) })
                    }
                }
                OutlinedTextField(
                    value = targetText,
                    onValueChange = {
                        targetText = it
                        targetTouched = true
                    },
                    label = { Text("Objetivo (${currency.symbol})") },
                    placeholder = { Text("Ej. 3000") },
                    isError = targetError != null,
                    supportingText = targetError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = {
                        savedText = it
                        savedTouched = true
                    },
                    label = { Text("Ahorrado ya (${currency.symbol})") },
                    placeholder = { Text("0,00") },
                    isError = savedError != null,
                    supportingText = savedError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Fecha objetivo (opcional)", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (deadlineDay != null) {
                            TextButton(onClick = { deadlineDay = null }) { Text("Quitar") }
                        }
                        OutlinedButton(onClick = {
                            val base = LocalDate.ofEpochDay(deadlineDay ?: (today + 180L))
                            dateDialog(context, base) { deadlineDay = it.toEpochDay() }.show()
                        }) {
                            Text(deadlineDay?.let { LocalDate.ofEpochDay(it).format(FINANCE_DATE_FMT) } ?: "Elegir")
                        }
                    }
                }
                val activeAccs = accounts.filter { !it.archived }
                if (activeAccs.isNotEmpty()) {
                    Text("Cuenta destino al aportar (opcional)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = linkedAccountId == null,
                            onClick = { linkedAccountId = null },
                            label = { Text("Sin vincular") },
                        )
                        activeAccs.forEach { acc ->
                            FilterChip(
                                selected = linkedAccountId == acc.id,
                                onClick = { linkedAccountId = acc.id },
                                label = { Text("${acc.emoji} ${acc.name}", maxLines = 1) },
                            )
                        }
                    }
                }
                if (initial != null && onDelete != null) {
                    DestructiveConfirmSection(
                        buttonLabel = "Eliminar hucha",
                        confirmPrompt = "¿Eliminar la hucha «${initial.name}»? Podrás deshacerlo justo después.",
                        confirmActionLabel = "Sí, eliminar",
                        onConfirm = { onDelete(initial) },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    nameTouched = true
                    targetTouched = true
                    savedTouched = true
                    if (!canSave) return@Button
                    onSave(
                        SavingsGoal(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            emoji = emoji,
                            color = initial?.color ?: 0xFF2E7D6B,
                            targetCents = parsedTarget ?: return@Button,
                            savedCents = parsedSaved ?: 0L,
                            deadlineDay = deadlineDay,
                            accountId = linkedAccountId,
                        )
                    )
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ContributeGoalDialog(
    goal: SavingsGoal,
    accounts: List<FinanceAccount>,
    currency: FinanceCurrency,
    onDismiss: () -> Unit,
    onContribute: (amountCents: Long, fromAccountId: Long?) -> Unit,
) {
    val activeAccs = remember(accounts) { accounts.filter { !it.archived } }
    var amountText by remember { mutableStateOf("") }
    var amountTouched by remember { mutableStateOf(false) }
    var debitFromAccount by remember { mutableStateOf(false) }
    var selectedAccountId by remember { mutableStateOf(activeAccs.firstOrNull { it.id != goal.accountId }?.id ?: activeAccs.firstOrNull()?.id) }
    val parsed = parseMoneyCents(amountText)
    val amountError = positiveAmountError(amountText, amountTouched)
    val canConfirm = parsed != null && parsed > 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aportar a ${goal.emoji} ${goal.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val remaining = (goal.targetCents - goal.savedCents).coerceAtLeast(0L)
                Text(
                    "Te faltan ${formatMoney(remaining, currency)} para completar esta meta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(20_00L, 50_00L, 100_00L, 250_00L).forEach { preset ->
                        FilterChip(
                            selected = parsed == preset,
                            onClick = {
                                amountText = formatMoneyInput(preset)
                                amountTouched = true
                            },
                            label = { Text("+${formatMoney(preset, currency, compactDecimals = true)}") },
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        amountTouched = true
                    },
                    label = { Text("Cantidad (${currency.symbol})") },
                    placeholder = { Text("0,00") },
                    isError = amountError != null,
                    supportingText = amountError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (activeAccs.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Registrar también en cuenta",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = debitFromAccount, onCheckedChange = { debitFromAccount = it })
                    }
                    if (debitFromAccount) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            activeAccs.forEach { acc ->
                                FilterChip(
                                    selected = selectedAccountId == acc.id,
                                    onClick = { selectedAccountId = acc.id },
                                    label = { Text("${acc.emoji} ${acc.name}", maxLines = 1) },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    amountTouched = true
                    if (!canConfirm) return@Button
                    val cents = parsed ?: return@Button
                    onContribute(cents, if (debitFromAccount) selectedAccountId else null)
                },
            ) { Text("Aportar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FinanceRecurringDialog(
    initial: FinanceRecurring?,
    accounts: List<FinanceAccount>,
    currency: FinanceCurrency,
    defaultMonthOfYear: Int = LocalDate.now().monthValue,
    onDismiss: () -> Unit,
    onSave: (FinanceRecurring) -> Unit,
    onDelete: ((FinanceRecurring) -> Unit)? = null,
) {
    val activeAccounts = remember(accounts) { accounts.filter { !it.archived } }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var nameTouched by remember { mutableStateOf(false) }
    var type by remember {
        mutableStateOf(
            if (initial?.type == FinanceTxType.INCOME) FinanceTxType.INCOME else FinanceTxType.EXPENSE
        )
    }
    var frequency by remember { mutableStateOf(initial?.frequency ?: FinanceFrequency.MONTHLY) }
    var amountText by remember { mutableStateOf(initial?.amountCents?.let(::formatMoneyInput).orEmpty()) }
    var amountTouched by remember { mutableStateOf(false) }
    var category by remember {
        mutableStateOf(
            initial?.category?.takeIf { it.isNotBlank() }
                ?: if (type == FinanceTxType.INCOME) "Nómina" else "Suscripciones"
        )
    }
    var accountId by remember {
        mutableStateOf(initial?.accountId?.takeIf { id -> activeAccounts.any { it.id == id } } ?: activeAccounts.firstOrNull()?.id ?: 0L)
    }
    var dayOfMonth by remember { mutableIntStateOf(initial?.dayOfMonth ?: 1) }
    var monthOfYear by remember { mutableIntStateOf(initial?.monthOfYear ?: defaultMonthOfYear.coerceIn(1, 12)) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    val parsedCents = parseMoneyCents(amountText)
    val nameError = if (nameTouched && name.isBlank()) "Escribe un concepto" else null
    val amountError = positiveAmountError(amountText, amountTouched)
    val canSave = name.isNotBlank() && parsedCents != null && parsedCents > 0L && accountId > 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo fijo o suscripción" else "Editar fijo / suscripción") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (initial == null) {
                    Text("Plantillas rápidas", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RECURRING_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = name.equals(preset.name, ignoreCase = true),
                                onClick = {
                                    name = preset.name
                                    type = preset.type
                                    category = preset.category
                                    frequency = preset.frequency
                                    amountText = formatMoneyInput(preset.suggestedCents)
                                    nameTouched = true
                                    amountTouched = true
                                },
                                label = { Text("${preset.emoji} ${preset.name}", maxLines = 1) },
                            )
                        }
                    }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(FinanceTxType.EXPENSE, FinanceTxType.INCOME).forEachIndexed { idx, option ->
                        SegmentedButton(
                            selected = type == option,
                            onClick = {
                                type = option
                                category = if (option == FinanceTxType.INCOME) "Nómina" else "Suscripciones"
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, 2),
                        ) { Text(option.label) }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(40)
                        nameTouched = true
                    },
                    label = { Text("Concepto") },
                    placeholder = { Text(if (type == FinanceTxType.INCOME) "Ej. Nómina, Alquiler cobrado" else "Ej. Netflix, Gimnasio, Seguro coche") },
                    isError = nameError != null,
                    supportingText = nameError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Frecuencia", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FinanceFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.label, maxLines = 1) },
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        amountTouched = true
                    },
                    label = { Text("Importe (${currency.symbol} / ${frequency.shortLabel})") },
                    placeholder = { Text("0,00") },
                    isError = amountError != null,
                    supportingText = if (amountError != null) {
                        { Text(amountError) }
                    } else parsedCents?.takeIf { it > 0L }?.let { cents ->
                        {
                            val preview = FinanceRecurring(
                                name = "tmp",
                                amountCents = cents,
                                type = type,
                                category = category,
                                accountId = accountId,
                                frequency = frequency,
                            )
                            val perMonth = formatMoney(monthlyEquivalentCents(preview), currency)
                            val perYear = formatMoney(yearlyEquivalentCents(preview), currency, compactDecimals = true)
                            Text("Equivale a $perMonth/mes · $perYear/año")
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                val cats = if (type == FinanceTxType.INCOME) DEFAULT_INCOME_CATEGORIES else DEFAULT_EXPENSE_CATEGORIES
                Text("Categoría", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    cats.forEach { spec ->
                        FilterChip(
                            selected = category.equals(spec.name, ignoreCase = true),
                            onClick = { category = spec.name },
                            label = { Text("${spec.emoji} ${spec.name}", maxLines = 1) },
                        )
                    }
                }
                Text("Cuenta", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    activeAccounts.forEach { acc ->
                        FilterChip(
                            selected = accountId == acc.id,
                            onClick = { accountId = acc.id },
                            label = { Text("${acc.emoji} ${acc.name}", maxLines = 1) },
                        )
                    }
                }
                if (frequency == FinanceFrequency.YEARLY || frequency == FinanceFrequency.QUARTERLY) {
                    Text(
                        if (frequency == FinanceFrequency.YEARLY) "Mes de cobro: ${monthShortNameEs(monthOfYear).replaceFirstChar { it.uppercase() }}"
                        else "Mes de inicio del trimestre: ${monthShortNameEs(monthOfYear).replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1..12).forEach { m ->
                            FilterChip(
                                selected = monthOfYear == m,
                                onClick = { monthOfYear = m },
                                label = { Text(monthShortNameEs(m).replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                }
                if (frequency != FinanceFrequency.WEEKLY && frequency != FinanceFrequency.BIWEEKLY) {
                    Text("Día habitual del mes: $dayOfMonth", style = MaterialTheme.typography.labelLarge)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(1, 5, 10, 15, 20, 25, 28).forEach { d ->
                            FilterChip(selected = dayOfMonth == d, onClick = { dayOfMonth = d }, label = { Text("Día $d") })
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Activo (incluir en proyecciones)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (initial != null && onDelete != null) {
                    DestructiveConfirmSection(
                        buttonLabel = "Eliminar fijo / suscripción",
                        confirmPrompt = "¿Eliminar «${initial.name}»? Podrás deshacerlo justo después.",
                        confirmActionLabel = "Sí, eliminar",
                        onConfirm = { onDelete(initial) },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    nameTouched = true
                    amountTouched = true
                    if (!canSave) return@Button
                    val cents = parsedCents ?: return@Button
                    onSave(
                        FinanceRecurring(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            amountCents = cents,
                            type = type,
                            category = category,
                            accountId = accountId,
                            dayOfMonth = dayOfMonth,
                            active = active,
                            lastAppliedMonth = initial?.lastAppliedMonth ?: 0,
                            frequency = frequency,
                            monthOfYear = monthOfYear,
                            lastAppliedDay = initial?.lastAppliedDay ?: 0L,
                        )
                    )
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
internal fun FinanceCurrencyDialog(
    current: FinanceCurrency,
    onDismiss: () -> Unit,
    onSelect: (FinanceCurrency) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Divisa de Finanzas") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Los importes se muestran con el símbolo seleccionado y se incluyen en tus copias cifradas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                FINANCE_CURRENCIES.forEach { option ->
                    val selected = option.code == current.code
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) colors.primaryContainer else colors.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.55f),
                        ),
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(option) },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                option.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                            )
                            Text(
                                option.symbol,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) colors.onPrimaryContainer else colors.primary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

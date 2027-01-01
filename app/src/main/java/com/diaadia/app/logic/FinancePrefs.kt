package com.diaadia.app.logic

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private const val FINANCE_PREFS = "finance_prefs"
private const val KEY_CURRENCY = "currency_code"
private const val KEY_HIDE_AMOUNTS = "hide_amounts"

data class FinanceSettings(
    val currency: FinanceCurrency = FINANCE_CURRENCIES.first(),
    val hideAmounts: Boolean = false,
)

fun Context.financeSettings(): FinanceSettings {
    val prefs = applicationContext.getSharedPreferences(FINANCE_PREFS, Context.MODE_PRIVATE)
    return FinanceSettings(
        currency = financeCurrencyFor(prefs.getString(KEY_CURRENCY, "EUR")),
        hideAmounts = prefs.getBoolean(KEY_HIDE_AMOUNTS, false),
    )
}

fun Context.saveFinanceCurrency(code: String, commit: Boolean = false): Boolean {
    val safeCode = financeCurrencyFor(code).code
    val editor = applicationContext.getSharedPreferences(FINANCE_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_CURRENCY, safeCode)
    return if (commit) editor.commit() else {
        editor.apply()
        true
    }
}

fun Context.setFinanceHideAmounts(hidden: Boolean) {
    applicationContext.getSharedPreferences(FINANCE_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_HIDE_AMOUNTS, hidden)
        .apply()
}

fun Context.observeFinanceSettings(): Flow<FinanceSettings> = callbackFlow {
    val app = applicationContext
    val prefs = app.getSharedPreferences(FINANCE_PREFS, Context.MODE_PRIVATE)
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        trySend(app.financeSettings())
    }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    trySend(app.financeSettings())
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}

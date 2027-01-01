package com.diaadia.app.ui

import android.app.Application
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.diaadia.app.data.EntryChange
import com.diaadia.app.data.FinanceAccount
import com.diaadia.app.data.FinanceRecurring
import com.diaadia.app.data.FinanceTransaction
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.HabitRepository
import com.diaadia.app.data.JournalEntry
import com.diaadia.app.data.Mood
import com.diaadia.app.data.PauseSession
import com.diaadia.app.data.SavingsGoal
import com.diaadia.app.widget.GardenWidget
import com.diaadia.app.data.Template
import com.diaadia.app.logic.computeStats
import com.diaadia.app.logic.Reminder
import com.diaadia.app.widget.HabitWidget
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class HabitViewModel(app: Application) : AndroidViewModel(app) {
    internal val repo = HabitRepository.get(app)
    private fun <T> kotlinx.coroutines.flow.Flow<List<T>>.state() =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val habits = repo.observeHabits().state()
    val archivedHabits = repo.observeArchivedHabits().state()
    val entries = repo.observeEntries().state()
    val templates = repo.observeTemplates().state()
    val journal = repo.observeJournal().state()
    val vacations = repo.observeVacations().state()
    val pauses = repo.observePauses().state()
    val capsules = repo.observeCapsules().state()
    val financeAccounts = repo.observeFinanceAccounts().state()
    val financeTransactions = repo.observeFinanceTransactions().state()
    val financeBudgets = repo.observeFinanceBudgets().state()
    val savingsGoals = repo.observeSavingsGoals().state()
    val financeRecurring = repo.observeFinanceRecurring().state()
    fun saveCapsule(capsule: com.diaadia.app.data.TimeCapsule) = viewModelScope.launch {
        repo.saveCapsule(capsule)
        notices.emit(Notice("Cápsula guardada para tu yo futuro"))
    }
    fun openCapsule(id: Long) = viewModelScope.launch { repo.openCapsule(id, today()) }
    fun deleteCapsule(id: Long) = viewModelScope.launch { repo.deleteCapsule(id) }
    fun savePause(before: Mood?, after: Mood?) = viewModelScope.launch {
        repo.savePause(PauseSession(day = today(), beforeMood = before, afterMood = after))
    }
    fun vacationUntil(end: Long?) = viewModelScope.launch {
        repo.vacationUntil(end)
        refreshWidget()
    }
    fun weeklyMoods(endExclusive: Long) = repo.observeMoods(endExclusive - 14, endExclusive - 1)
    fun monthMoods(start: Long, end: Long) = repo.observeMoods(start, end)
    fun moods(today: Long) = repo.observeMoods(LocalDate.ofEpochDay(today).withDayOfMonth(1).minusMonths(11).toEpochDay(), today)
    data class Notice(
        val text: String,
        val change: EntryChange? = null,
        val celebrate: Boolean = false,
        val onUndo: (suspend () -> Unit)? = null,
    )
    val notices = MutableSharedFlow<Notice>(extraBufferCapacity = 1)

    fun today(): Long = LocalDate.now().toEpochDay()

    fun change(habit: Habit, delta: Int, day: Long = today()) = viewModelScope.launch {
        val edit = repo.change(habit.id, day, delta) ?: return@launch
        val stats = computeStats(habit, repo.entriesFor(habit.id), day, repo.vacations())
        val streak = stats.currentStreak
        val reached = when (habit.goalType) {
            GoalType.WEEKLY -> edit.before == null && stats.progress.value == habit.target
            GoalType.MONTHLY -> edit.before == null && stats.progress.value == habit.target
            GoalType.MINIMUM -> edit.after != null && (edit.before == null || edit.before < stats.progress.target) && edit.after >= stats.progress.target
            GoalType.MAXIMUM -> false
        }
        val message = if (reached && stats.progress.met && stats.lastMilestone == streak) {
            val label = when (habit.goalType) {
                GoalType.WEEKLY -> "$streak semanas seguidas"
                GoalType.MONTHLY -> "$streak meses seguidos"
                else -> "$streak días seguidos"
            }
            if (streak == 1) "¡Objetivo cumplido: ${habit.name}! 🎉" else "¡$label con ${habit.name}! 🎉"
        } else "${habit.name} · ${edit.after?.let { habit.formatQuantity(it) } ?: "Sin registro"}"
        notices.emit(Notice(message, edit, reached && stats.progress.met))
        refreshWidget()
    }

    fun skipDay(habit: Habit, day: Long = today(), skipped: Boolean = true, note: String = "") = viewModelScope.launch {
        val edit = repo.skipDay(habit.id, day, skipped = skipped, note = note)
        notices.emit(Notice(if (skipped) "${habit.name} saltado · Racha intacta" else "Salto deshecho en ${habit.name}", edit))
        refreshWidget()
    }

    fun compensateDay(
        habit: Habit,
        day: Long = today(),
        activity: String,
        note: String = "",
        alsoLogInJournal: Boolean = true,
    ) = viewModelScope.launch {
        val edit = repo.compensateDay(habit.id, day, activity = activity, note = note, alsoLogInJournal = alsoLogInJournal)
        val clean = activity.trim()
        val msg = if (clean.isNotEmpty()) {
            "🔄 ${habit.name} compensado con $clean"
        } else {
            "Compensación quitada en ${habit.name}"
        }
        notices.emit(Notice(msg, edit))
        refreshWidget()
    }

    fun freezeDay(habit: Habit, day: Long = today()) = viewModelScope.launch {
        val edit = repo.freezeDay(habit.id, day)
        notices.emit(Notice("🛡️ Escudo aplicado en ${habit.name}", edit))
        refreshWidget()
    }

    fun toggleSubtask(habit: Habit, day: Long, index: Int) = viewModelScope.launch {
        val edit = repo.toggleSubtask(habit.id, day, index) ?: return@launch
        val stats = computeStats(habit, repo.entriesFor(habit.id), day, repo.vacations())
        val allDone = habit.subtasks.isNotEmpty() && edit.afterSubtasks.size >= habit.subtasks.size
        if (allDone && stats.progress.met) {
            notices.emit(Notice("¡Todas las subtareas de ${habit.name} completadas! 🎉", edit, celebrate = true))
        }
        refreshWidget()
    }

    fun pauseHabit(habit: Habit, untilDay: Long?) = viewModelScope.launch {
        repo.pauseHabit(habit.id, untilDay)
        Reminder.schedule(getApplication(), repo.habits(), changed = true)
        notices.emit(Notice(if (untilDay == null) "${habit.name} reanudado" else "${habit.name} en pausa · Racha protegida"))
        refreshWidget()
    }

    fun logTimerMinutes(habit: Habit, minutes: Int, day: Long = today()) = viewModelScope.launch {
        val add = if (habit.unit.equals("min", ignoreCase = true) || habit.unit.equals("minutos", ignoreCase = true) || habit.timerMinutes > 0) {
            minutes.coerceAtLeast(1)
        } else {
            habit.effectiveStep
        }
        val edit = repo.change(habit.id, day, add) ?: return@launch
        notices.emit(Notice("⏱ +$add registrados en ${habit.name}", edit, celebrate = true))
        refreshWidget()
    }

    fun saveMany(newHabits: List<Habit>) = viewModelScope.launch {
        newHabits.forEach { repo.save(it) }
        Reminder.schedule(getApplication(), repo.habits(), changed = true)
        notices.emit(Notice("Se han añadido ${newHabits.size} hábitos a tu rutina"))
        refreshWidget()
    }

    fun addTimedEvent(habit: Habit, day: Long = today(), minuteOfDay: Int, amount: Int? = null) = viewModelScope.launch {
        val edit = repo.addTimedEvent(habit.id, day, minuteOfDay, amount) ?: return@launch
        val timeStr = com.diaadia.app.logic.formatMinuteOfDay(minuteOfDay)
        notices.emit(Notice("${habit.name} · apuntado a las $timeStr", edit))
        refreshWidget()
    }

    fun updateTimedEvent(habit: Habit, day: Long, index: Int, newMinute: Int) = viewModelScope.launch {
        val edit = repo.updateTimedEvent(habit.id, day, index, newMinute) ?: return@launch
        val timeStr = com.diaadia.app.logic.formatMinuteOfDay(newMinute)
        notices.emit(Notice("${habit.name} · hora cambiada a $timeStr", edit))
        refreshWidget()
    }

    fun removeTimedEvent(habit: Habit, day: Long, index: Int) = viewModelScope.launch {
        val edit = repo.removeTimedEvent(habit.id, day, index) ?: return@launch
        notices.emit(Notice("${habit.name} · hora eliminada", edit))
        refreshWidget()
    }

    fun logCardioSession(habit: Habit, day: Long = today(), distanceScaled: Int, durationSeconds: Int, note: String = "") = viewModelScope.launch {
        val edit = repo.logCardioSession(habit.id, day, distanceScaled, durationSeconds, note) ?: return@launch
        val pace = com.diaadia.app.logic.computePaceSeconds(distanceScaled, habit.safeScale, durationSeconds)
            ?.let { " · ${com.diaadia.app.logic.formatCardioPaceOrSpeed(it, habit.unit, habit.name)}" }.orEmpty()
        notices.emit(Notice("🏃 ${habit.formatQuantity(distanceScaled)}$pace", edit, celebrate = true))
        refreshWidget()
    }

    fun logWorkoutSession(
        habit: Habit,
        day: Long = today(),
        workoutName: String,
        logs: List<com.diaadia.app.data.ExerciseLog>,
        durationSeconds: Int = 0,
        note: String = "",
    ) = viewModelScope.launch {
        val edit = repo.logWorkoutSession(habit.id, day, workoutName, logs, durationSeconds, note) ?: return@launch
        val done = logs.count { it.done }
        val durPart = if (durationSeconds >= 60) " · ${com.diaadia.app.logic.formatSessionDuration(durationSeconds)}" else ""
        notices.emit(Notice("🏋️ $workoutName guardado ($done ejercicios$durPart)", edit, celebrate = done > 0))
        refreshWidget()
    }

    fun startNewProject(habit: Habit, name: String, targetScaled: Int) = viewModelScope.launch {
        val updated = habit.copy(
            projectName = name.trim(),
            projectTarget = targetScaled.coerceAtLeast(0),
            projectStart = if (targetScaled > 0) today() else 0L,
        )
        repo.save(updated)
        notices.emit(Notice(if (targetScaled > 0) "Nuevo objetivo: ${updated.projectName}" else "Objetivo de proyecto desactivado"))
        refreshWidget()
    }

    fun replace(edit: EntryChange, undo: Boolean = false) = viewModelScope.launch {
        if (!repo.replace(edit)) {
            notices.emit(Notice("El registro ha cambiado. Revisa el día antes de editarlo."))
            return@launch
        }
        if (!undo) notices.emit(Notice(if (edit.after == null) "Registro eliminado" else "Registro guardado", edit))
        refreshWidget()
    }

    fun save(habit: Habit) = viewModelScope.launch {
        repo.save(habit)
        Reminder.schedule(getApplication(), repo.habits(), changed = true)
        refreshWidget()
    }
    fun reorderHabits(orderedIds: List<Long>) = viewModelScope.launch {
        repo.reorderHabits(orderedIds)
        refreshWidget()
    }
    fun setArchived(habit: Habit, archived: Boolean) = viewModelScope.launch {
        repo.setArchived(habit.id, archived)
        Reminder.schedule(getApplication(), repo.habits(), changed = true)
        refreshWidget()
        notices.emit(Notice(
            if (archived) "${habit.name} archivado · Su historial se conserva"
            else "${habit.name} restaurado"
        ))
    }
    fun delete(id: Long) = viewModelScope.launch {
        repo.delete(id)
        Reminder.schedule(getApplication(), repo.habits(), changed = true)
        refreshWidget()
    }
    fun saveTemplate(t: Template) = viewModelScope.launch { repo.saveTemplate(t) }
    fun deleteTemplate(id: Long) = viewModelScope.launch { repo.deleteTemplate(id) }

    fun saveJournal(entry: JournalEntry) = viewModelScope.launch {
        repo.saveJournal(entry)
        notices.emit(Notice("Entrada guardada"))
    }

    fun updateJournalQuick(
        day: Long,
        addPeople: List<String> = emptyList(),
        removePerson: String? = null,
        addActivities: List<String> = emptyList(),
        removeActivity: String? = null,
    ) = viewModelScope.launch {
        repo.updateJournalQuick(day, addPeople, removePerson, addActivities, removeActivity)
    }

    fun deleteJournal(day: Long) = viewModelScope.launch {
        repo.deleteJournal(day)
        notices.emit(Notice("Entrada eliminada"))
    }

    // ── Finance actions ─────────────────────────────────────────────────────
    fun ensureDefaultFinanceAccounts() = viewModelScope.launch {
        repo.seedDefaultFinanceAccountsIfEmpty()
    }

    fun saveFinanceAccount(account: FinanceAccount) = viewModelScope.launch {
        repo.saveFinanceAccount(account)
        notices.emit(Notice(if (account.id == 0L) "Cuenta creada" else "Cuenta actualizada"))
    }

    fun deleteFinanceAccount(account: FinanceAccount) = viewModelScope.launch {
        val archived = repo.deleteOrArchiveFinanceAccount(account)
        val msg = if (archived) "Cuenta archivada (historial conservado)" else "Cuenta eliminada"
        notices.emit(Notice(msg, onUndo = { repo.restoreFinanceAccount(account) }))
    }

    fun restoreFinanceAccount(account: FinanceAccount) = viewModelScope.launch {
        repo.restoreFinanceAccount(account)
        notices.emit(Notice("Cuenta «${account.name}» restaurada"))
    }

    fun saveFinanceTransaction(tx: FinanceTransaction) = viewModelScope.launch {
        repo.saveFinanceTransaction(tx)
        notices.emit(Notice(if (tx.id == 0L) "Movimiento registrado" else "Movimiento actualizado"))
    }

    fun deleteFinanceTransaction(tx: FinanceTransaction) = viewModelScope.launch {
        repo.deleteFinanceTransaction(tx.id)
        notices.emit(Notice("Movimiento eliminado", onUndo = { repo.saveFinanceTransaction(tx) }))
    }

    fun saveFinanceBudget(category: String, monthlyLimitCents: Long) = viewModelScope.launch {
        repo.saveFinanceBudget(category, monthlyLimitCents)
        notices.emit(Notice("Presupuesto guardado para $category"))
    }

    fun deleteFinanceBudget(category: String, previousLimitCents: Long?) = viewModelScope.launch {
        repo.deleteFinanceBudget(category)
        notices.emit(
            Notice(
                "Presupuesto eliminado",
                onUndo = previousLimitCents?.takeIf { it > 0L }?.let { prev -> { repo.saveFinanceBudget(category, prev) } },
            )
        )
    }

    fun saveSavingsGoal(goal: SavingsGoal) = viewModelScope.launch {
        repo.saveSavingsGoal(goal)
        notices.emit(Notice(if (goal.id == 0L) "Hucha creada" else "Hucha actualizada"))
    }

    fun contributeToSavingsGoal(goalId: Long, amountCents: Long, fromAccountId: Long?, day: Long = today()) = viewModelScope.launch {
        repo.contributeToSavingsGoal(goalId, amountCents, fromAccountId, day)
        notices.emit(Notice("Aportación añadida a tu hucha"))
    }

    fun deleteSavingsGoal(goal: SavingsGoal) = viewModelScope.launch {
        repo.deleteSavingsGoal(goal.id)
        notices.emit(Notice("Hucha eliminada", onUndo = { repo.saveSavingsGoal(goal) }))
    }

    fun saveFinanceRecurring(recurring: FinanceRecurring) = viewModelScope.launch {
        repo.saveFinanceRecurring(recurring)
        notices.emit(Notice(if (recurring.id == 0L) "Fijo / suscripción guardado" else "Fijo / suscripción actualizado"))
    }

    fun applyFinanceRecurring(item: FinanceRecurring, month: java.time.YearMonth) = viewModelScope.launch {
        val applied = repo.applyFinanceRecurring(item, month, today())
        if (applied) notices.emit(Notice("${item.name} aplicado"))
    }

    fun applyAllPendingRecurring(items: List<FinanceRecurring>, month: java.time.YearMonth) = viewModelScope.launch {
        val d = today()
        var applied = 0
        items.forEach { if (repo.applyFinanceRecurring(it, month, d)) applied++ }
        if (applied > 0) {
            notices.emit(Notice(if (applied == 1) "1 fijo aplicado" else "$applied fijos aplicados"))
        }
    }

    fun deleteFinanceRecurring(item: FinanceRecurring) = viewModelScope.launch {
        repo.deleteFinanceRecurring(item.id)
        notices.emit(Notice("Fijo / suscripción eliminado", onUndo = { repo.saveFinanceRecurring(item) }))
    }

    private suspend fun refreshWidget() {
        Reminder.refresh(getApplication())
        HabitWidget().updateAll(getApplication())
        GardenWidget().updateAll(getApplication())
    }
}

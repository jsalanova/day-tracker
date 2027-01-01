package com.diaadia.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import com.diaadia.app.logic.resolvedRpgAttribute
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diaadia.app.data.EntryChange
import com.diaadia.app.data.Habit
import com.diaadia.app.data.JournalEntry
import com.diaadia.app.data.TimeOfDay
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.paused
import com.diaadia.app.logic.Reminder
import com.diaadia.app.logic.availableStreakShields
import com.diaadia.app.logic.bestDailyStreak
import com.diaadia.app.logic.challengeStatus
import com.diaadia.app.logic.comparePeriods
import com.diaadia.app.logic.computeStats
import com.diaadia.app.logic.dayMet
import com.diaadia.app.logic.HabitFilter
import com.diaadia.app.logic.canonicalGroup
import com.diaadia.app.logic.groupNames
import com.diaadia.app.logic.inGroup
import com.diaadia.app.logic.knownTags
import com.diaadia.app.logic.observeRpgProfile
import com.diaadia.app.logic.personalizedHabitMessage
import com.diaadia.app.logic.rpgProfile
import com.diaadia.app.logic.singleEmoji
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface Screen {
    data object Home : Screen
    data object Stats : Screen
    data object Journal : Screen
    data object Garden : Screen
    data object Moment : Screen
    data object Badges : Screen
    data object Capsules : Screen
    data object Archived : Screen
    data class Detail(val id: Long) : Screen
    data class Edit(val id: Long?) : Screen
    data object Settings : Screen
    data object WidgetStudio : Screen
    data object Character : Screen
    data object Finance : Screen
}

private val FinanceRouteSaver = androidx.compose.runtime.saveable.Saver<Screen, String>(
    save = { s ->
        when (s) {
            Screen.Finance -> "finance"
            else -> "home"
        }
    },
    restore = { raw ->
        if (raw == "finance") Screen.Finance else Screen.Home
    },
)

private val FinanceOriginSaver = androidx.compose.runtime.saveable.Saver<Screen, String>(
    save = { s ->
        when (s) {
            Screen.Stats -> "stats"
            else -> "home"
        }
    },
    restore = { raw ->
        if (raw == "stats") Screen.Stats else Screen.Home
    },
)

@Composable
fun HabitApp(
    vm: HabitViewModel,
    openHabitId: Long? = null,
    onHabitOpened: () -> Unit = {},
    openEveningCheckIn: Boolean = false,
    onEveningOpened: () -> Unit = {},
    openRoute: String? = null,
    onRouteOpened: () -> Unit = {},
) {
    val privacy = LocalPrivacy.current
    if (privacy.locked && privacy.lockAll) {
        Scaffold { padding ->
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.widthIn(max = 420.dp).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("🔒", style = MaterialTheme.typography.displayMedium)
                    Text("Día a Día", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    PrivateContent {}
                }
            }
        }
        return
    }
    val filters = remember { HomeFilters() }
    var screen by rememberSaveable(stateSaver = FinanceRouteSaver) { mutableStateOf<Screen>(Screen.Home) }
    var origin by rememberSaveable(stateSaver = FinanceOriginSaver) { mutableStateOf<Screen>(Screen.Home) }
    var triggerEvening by remember { mutableStateOf(false) }
    AutoUpdateChecker()
    LaunchedEffect(openHabitId) {
        if (openHabitId != null) {
            origin = Screen.Home
            screen = Screen.Detail(openHabitId)
            onHabitOpened()
        }
    }
    LaunchedEffect(openEveningCheckIn) {
        if (openEveningCheckIn) {
            screen = Screen.Home
            triggerEvening = true
            onEveningOpened()
        }
    }
    LaunchedEffect(openRoute) {
        if (openRoute != null) {
            screen = when (openRoute) {
                "moment" -> Screen.Moment
                "journal" -> Screen.Journal
                "garden" -> Screen.Garden
                "new_habit" -> Screen.Edit(null)
                "widgets" -> Screen.WidgetStudio
                "character" -> Screen.Character
                "finance" -> Screen.Finance
                else -> Screen.Home
            }
            onRouteOpened()
        }
    }
    androidx.activity.compose.BackHandler(screen != Screen.Home) {
        screen = when (val s = screen) {
            is Screen.Edit -> if (s.id != null) Screen.Detail(s.id) else Screen.Home
            is Screen.Detail -> origin
            Screen.Character, Screen.Finance -> origin
            Screen.Archived, Screen.WidgetStudio -> Screen.Settings
            else -> Screen.Home
        }
    }
    val reduceMotion = rememberReduceMotion()
    fun isTopTab(s: Screen): Boolean =
        s == Screen.Home || s == Screen.Journal || s == Screen.Stats || s == Screen.Garden || s == Screen.Settings

    // Keep all 5 bottom-bar destinations in one shared slot so tab switches are 0ms instant,
    // never flicker the NavigationBar, never double-compose HomeScreen, and immediately release Garden 3D WebView.
    val routeKey: Any = if (isTopTab(screen)) "top_tabs" else screen

    AnimatedContent(
        targetState = routeKey,
        transitionSpec = {
            val returningToTabs = targetState == "top_tabs"
            sharedAxisXTransform(forward = !returningToTabs, reduceMotion = reduceMotion)
        },
        label = "AppScreenTransition",
    ) { key ->
        val s = if (key == "top_tabs") screen else key as Screen
        when (s) {
            Screen.Home, Screen.Stats, Screen.Garden -> HomeScreen(
                vm = vm,
                screen = s,
                filters = filters,
                onOpen = { origin = s; screen = Screen.Detail(it) },
                onAdd = { screen = Screen.Edit(null) },
                navigate = {
                    if (it == Screen.Character || it == Screen.Finance) origin = s
                    screen = it
                },
                openEveningInitially = triggerEvening,
                onEveningConsumed = { triggerEvening = false },
            )
            is Screen.Detail -> DetailScreen(vm, s.id, onBack = { screen = origin }, onEdit = { screen = Screen.Edit(s.id) })
            is Screen.Edit -> EditScreen(vm, s.id, onDone = { filters.reset(); screen = Screen.Home }, onBack = {
                screen = if (s.id != null) Screen.Detail(s.id) else Screen.Home
            })
            Screen.Journal -> if (LocalPrivacy.current.locked) {
                Scaffold(bottomBar = { MainNavigation(s) { screen = it } }) { padding ->
                    Box(Modifier.padding(padding)) { PrivateContent {} }
                }
            } else JournalScreen(vm, currentDay(vm).value, undoHost(vm)) { screen = it }
            Screen.Moment -> MomentScreen(vm) { screen = Screen.Home }
            Screen.Badges -> BadgesScreen(vm, currentDay(vm).value) { screen = Screen.Home }
            Screen.Capsules -> if (LocalPrivacy.current.locked) {
                Scaffold { padding -> Box(Modifier.padding(padding)) { PrivateContent {} } }
            } else TimeCapsuleScreen(vm, currentDay(vm).value) { screen = Screen.Home }
            Screen.Archived -> ArchivedHabitsScreen(
                vm,
                currentDay(vm).value,
                onOpen = { origin = Screen.Archived; screen = Screen.Detail(it) },
                onBack = { screen = Screen.Settings },
            )
            Screen.Settings -> SettingsScreen(vm, navigate = { screen = it })
            Screen.WidgetStudio -> com.diaadia.app.widget.WidgetStudioScreen(vm, onBack = { screen = Screen.Settings })
            Screen.Character -> CharacterSheetScreen(
                vm = vm,
                today = currentDay(vm).value,
                onBack = { screen = origin },
                onCreateHabit = { screen = Screen.Edit(null) },
                onOpenHabit = { origin = Screen.Character; screen = Screen.Detail(it) },
            )
            Screen.Finance -> FinanceScreen(
                vm = vm,
                today = currentDay(vm).value,
                onBack = { screen = origin },
            )
        }
    }
}

@Composable
private fun currentDay(vm: HabitViewModel) = produceState(vm.today()) {
    while (true) {
        val now = ZonedDateTime.now()
        value = now.toLocalDate().toEpochDay()
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        delay(Duration.between(now, midnight).toMillis().coerceIn(1L, 60_000L))
    }
}

@Composable
internal fun undoHost(vm: HabitViewModel): SnackbarHostState {
    val host = remember { SnackbarHostState() }
    val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(vm) {
        vm.notices.collectLatest { notice ->
            val edit = notice.change
            val undoAction = notice.onUndo
            if (edit != null) view.performHapticFeedback(if (notice.celebrate)
                android.view.HapticFeedbackConstants.LONG_PRESS else android.view.HapticFeedbackConstants.CLOCK_TICK)
            val result = host.showSnackbar(notice.text, if (edit != null || undoAction != null) "Deshacer" else null,
                duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) {
                if (edit != null) vm.replace(edit.reversed(), undo = true)
                else undoAction?.invoke()
            }
        }
    }
    return host
}

@Composable
private fun HomeScreen(
    vm: HabitViewModel,
    screen: Screen,
    filters: HomeFilters,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    navigate: (Screen) -> Unit,
    openEveningInitially: Boolean = false,
    onEveningConsumed: () -> Unit = {},
) {
    val habits by vm.habits.collectAsState()
    val archivedHabits by vm.archivedHabits.collectAsState()
    val entries by vm.entries.collectAsState()
    val journal by vm.journal.collectAsState(initial = emptyList())
    val today by currentDay(vm)
    val vacations by vm.vacations.collectAsState()
    var selectedDay by remember(today) { mutableStateOf(today) }
    val todayStats = remember(habits, entries, today, vacations) {
        val groups = entries.groupBy { it.habitId }
        habits.associate { it.id to computeStats(it, groups[it.id].orEmpty(), today, vacations) }
    }
    val selectedStats = remember(habits, entries, selectedDay, today, vacations, todayStats) {
        if (selectedDay == today) todayStats
        else {
            val groups = entries.groupBy { it.habitId }
            habits.associate { it.id to computeStats(it, groups[it.id].orEmpty(), selectedDay, vacations) }
        }
    }
    val archivedStats = remember(archivedHabits, entries, today, vacations) {
        val groups = entries.groupBy { it.habitId }
        archivedHabits.map { computeStats(it, groups[it.id].orEmpty(), today, vacations) }
    }
    val allTodayStats = remember(todayStats, archivedStats) { todayStats.values + archivedStats }
    val shieldsAvailable = remember(allTodayStats) { allTodayStats.availableStreakShields() }
    val heroContext = LocalContext.current
    val heroProfile by remember { heroContext.observeRpgProfile() }.collectAsState(remember { heroContext.rpgProfile() })
    val heroPauses by vm.pauses.collectAsState(initial = emptyList())
    val heroCapsules by vm.capsules.collectAsState()
    val heroSheet = remember(todayStats, archivedStats, journal, heroPauses, heroCapsules, today) {
        val badges = com.diaadia.app.logic.computeBadges(allTodayStats, journal.size, heroPauses.size)
        com.diaadia.app.logic.buildCharacterSheet(
            activeStats = todayStats.values,
            archivedStats = archivedStats,
            journal = journal,
            pauses = heroPauses,
            capsules = heroCapsules,
            unlockedBadgesCount = badges.count { it.unlocked },
            today = today,
        )
    }
    val host = undoHost(vm)
    var longPeriod by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(StatsTab.HABITS) }
    var reordering by remember { mutableStateOf(false) }
    var quickEntryHabitId by remember { mutableStateOf<Long?>(null) }
    var timerHabitId by remember { mutableStateOf<Long?>(null) }
    var cardioHabitId by remember { mutableStateOf<Long?>(null) }
    var liveCardioHabitId by remember { mutableStateOf<Long?>(null) }
    var workoutHabitId by remember { mutableStateOf<Long?>(null) }
    var liveWorkoutHabitId by remember { mutableStateOf<Long?>(null) }
    var logTimeHabitId by remember { mutableStateOf<Long?>(null) }
    var showEveningCheckIn by remember { mutableStateOf(false) }
    var showHomeTemplates by remember { mutableStateOf(false) }
    LaunchedEffect(openEveningInitially) {
        if (openEveningInitially) {
            showEveningCheckIn = true
            onEveningConsumed()
        }
    }
    var collapsedTimes by remember { mutableStateOf<Set<TimeOfDay>>(emptySet()) }
    val comparison = remember(today) { ComparisonSelection(today) }
    val privacyLocked = LocalPrivacy.current.locked

    if (reordering && habits.size > 1) {
        ReorderHabitsDialog(
            habits = habits,
            onDismiss = { reordering = false },
            onSave = { ordered ->
                vm.reorderHabits(ordered)
                reordering = false
            },
        )
    }
    quickEntryHabitId?.let { hid ->
        val item = selectedStats[hid]
        if (item != null) {
            val recentActivities = remember(journal, entries) {
                com.diaadia.app.data.normalizeTags(
                    journal.flatMap { it.activities } + entries.mapNotNull { it.compensatedWith.takeIf { c -> c.isNotBlank() } }
                )
            }
            QuickEntryDialog(
                stats = item,
                day = selectedDay,
                shieldsAvailable = shieldsAvailable,
                recentActivities = recentActivities,
                onDismiss = { quickEntryHabitId = null },
                onSave = { edit ->
                    vm.replace(edit)
                    quickEntryHabitId = null
                },
                onSkip = { skip, note ->
                    vm.skipDay(item.progress.habit, selectedDay, skipped = skip, note = note)
                    quickEntryHabitId = null
                },
                onFreeze = {
                    vm.freezeDay(item.progress.habit, selectedDay)
                    quickEntryHabitId = null
                },
                onCompensate = { activity, note, alsoJournal ->
                    vm.compensateDay(item.progress.habit, selectedDay, activity = activity, note = note, alsoLogInJournal = alsoJournal)
                    quickEntryHabitId = null
                },
            )
        }
    }
    timerHabitId?.let { hid ->
        val habit = habits.firstOrNull { it.id == hid }
        if (habit != null) {
            HabitTimerDialog(
                habit = habit,
                onDismiss = { timerHabitId = null },
                onFinishMinutes = { mins ->
                    vm.logTimerMinutes(habit, mins, selectedDay)
                    timerHabitId = null
                },
            )
        }
    }
    cardioHabitId?.let { hid ->
        val item = selectedStats[hid]
        if (item != null) {
            CardioLogDialog(
                stats = item,
                day = selectedDay,
                onDismiss = { cardioHabitId = null },
                onSave = { dist, durSec, note ->
                    vm.logCardioSession(item.progress.habit, selectedDay, dist, durSec, note)
                    cardioHabitId = null
                },
            )
        }
    }
    liveCardioHabitId?.let { hid ->
        val item = selectedStats[hid]
        if (item != null) {
            LiveCardioSessionDialog(
                stats = item,
                onDismiss = { liveCardioHabitId = null },
                onSave = { dist, durSec, note ->
                    vm.logCardioSession(item.progress.habit, selectedDay, dist, durSec, note)
                    liveCardioHabitId = null
                },
            )
        }
    }
    workoutHabitId?.let { hid ->
        val item = selectedStats[hid]
        if (item != null) {
            WorkoutSessionDialog(
                stats = item,
                day = selectedDay,
                onDismiss = { workoutHabitId = null },
                onSave = { wName, logs, note ->
                    vm.logWorkoutSession(item.progress.habit, selectedDay, wName, logs, 0, note)
                    workoutHabitId = null
                },
            )
        }
    }
    liveWorkoutHabitId?.let { hid ->
        val item = selectedStats[hid]
        if (item != null) {
            LiveStrengthWorkoutDialog(
                stats = item,
                onDismiss = { liveWorkoutHabitId = null },
                onSave = { wName, logs, durSec, note ->
                    vm.logWorkoutSession(item.progress.habit, selectedDay, wName, logs, durSec, note)
                    liveWorkoutHabitId = null
                },
            )
        }
    }
    logTimeHabitId?.let { hid ->
        val habit = habits.firstOrNull { it.id == hid }
        if (habit != null) {
            val now = LocalTime.now()
            LogTimeDialog(
                title = "Apuntar hora · ${habit.name}",
                initialMinute = now.hour * 60 + now.minute,
                allowQuickOffsets = selectedDay == today,
                onDismiss = { logTimeHabitId = null },
                onConfirm = { minute ->
                    vm.addTimedEvent(habit, selectedDay, minute)
                    logTimeHabitId = null
                },
            )
        }
    }
    if (showHomeTemplates) {
        val lowestAttr = remember(heroSheet) { heroSheet.attributes.values.minByOrNull { it.xp }?.attribute }
        val existingNames = remember(habits) { habits.map { it.name }.toSet() }
        TemplateGalleryDialog(
            existingHabitNames = existingNames,
            lowestRpgAttribute = lowestAttr,
            onDismiss = { showHomeTemplates = false },
            onCustomize = { tpl ->
                vm.save(tpl.toHabit(today))
                showHomeTemplates = false
            },
            onQuickCreate = { tpl ->
                vm.save(tpl.toHabit(today))
                showHomeTemplates = false
            },
            onQuickCreateMany = { list ->
                vm.saveMany(list.map { it.toHabit(today) })
                showHomeTemplates = false
            },
        )
    }
    if (showEveningCheckIn) {
        val pendingToday = remember(todayStats, vacations, today) {
            if (vacations.paused(today)) emptyList()
            else habits.mapNotNull { h ->
                val st = todayStats[h.id] ?: return@mapNotNull null
                if (!h.isPausedOn(today) && st.progress.needsReminder) st else null
            }
        }
        val existingJournal = remember(journal, today) { journal.firstOrNull { it.day == today } }
        EveningCheckInDialog(
            pending = pendingToday,
            today = today,
            currentMood = if (privacyLocked) null else existingJournal?.mood,
            onComplete = { h ->
                val delta = if (h.goalType == GoalType.MAXIMUM) 0 else h.effectiveStep
                vm.change(h, delta, today)
            },
            onSkip = { h -> vm.skipDay(h, today, skipped = true) },
            onMood = { mood ->
                if (!privacyLocked) {
                    val base = existingJournal ?: JournalEntry(day = today, mood = mood, note = "")
                    vm.saveJournal(base.copy(mood = mood))
                }
            },
            onDismiss = { showEveningCheckIn = false },
        )
    }

    Scaffold(snackbarHost = { SnackbarHost(host) }, bottomBar = { MainNavigation(screen, navigate) }) { padding ->
        if (screen == Screen.Garden) {
            val pauses by vm.pauses.collectAsState(initial = emptyList())
            val capsules by vm.capsules.collectAsState()
            val gardenBadges = remember(allTodayStats, journal.size, pauses.size, privacyLocked) {
                com.diaadia.app.logic.computeBadges(
                    allTodayStats,
                    if (privacyLocked) 0 else journal.size,
                    pauses.size,
                )
            }
            val todayMood = remember(journal, today, privacyLocked) {
                if (privacyLocked) null else journal.firstOrNull { it.day == today }?.mood
            }
            val bestStreak = remember(allTodayStats) { allTodayStats.bestDailyStreak() }
            val totalCompletions = remember(allTodayStats) { allTodayStats.sumOf { it.successes } }
            val readyCapsules = remember(capsules, today, bestStreak, totalCompletions, privacyLocked) {
                if (privacyLocked) 0 else capsules.count {
                    com.diaadia.app.logic.capsuleStatus(it, today, bestStreak, totalCompletions) == com.diaadia.app.logic.CapsuleStatus.READY
                }
            }
            val totalCapsules = if (privacyLocked) 0 else capsules.count { it.openedAt == null }
            val sanitizedHeroAvatarConfig = remember(heroProfile.avatarConfig, heroSheet) {
                com.diaadia.app.logic.AvatarProgressionEvaluator.sanitize(heroProfile.avatarConfig, heroSheet)
            }
            Garden(
                stats = todayStats.values,
                modifier = Modifier.padding(padding),
                open = onOpen,
                add = onAdd,
                archivedStats = archivedStats,
                badges = gardenBadges,
                onBadges = { navigate(Screen.Badges) },
                onWater = { habit, delta -> vm.change(habit, delta) },
                today = today,
                todayMood = todayMood,
                moodLocked = privacyLocked,
                vacationPaused = vacations.paused(today),
                sealedCapsules = totalCapsules,
                readyCapsules = readyCapsules,
                onOpenJournal = { navigate(Screen.Journal) },
                onOpenCapsules = { navigate(Screen.Capsules) },
                onOpenMoment = { navigate(Screen.Moment) },
                heroName = heroProfile.name,
                heroAvatar = heroProfile.avatar,
                heroAvatarConfig = sanitizedHeroAvatarConfig,
                heroLevel = heroSheet.level,
                heroClass = heroSheet.rpgClass.title,
                pauseCount = pauses.size,
                onOpenHero = { navigate(Screen.Character) },
            )
            return@Scaffold
        }
        val overview = screen == Screen.Stats
        val activeStats = if (overview) todayStats else selectedStats
        val activeDay = if (overview) today else selectedDay
        val homeContext = LocalContext.current.applicationContext
        val homePrefs = remember(homeContext) { homeContext.getSharedPreferences("home_prefs", android.content.Context.MODE_PRIVATE) }
        var homeCompact by remember { mutableStateOf(homePrefs.getBoolean("compact_cards", false)) }
        var statsPeriod by rememberSaveable { mutableStateOf(StatsPeriod.DAYS_7) }
        val statsScope = androidx.compose.runtime.rememberCoroutineScope()
        val statsActivityContext = LocalContext.current
        var homeWeekOffset by rememberSaveable { mutableStateOf(0) }
        var focusDismissedDay by rememberSaveable { mutableStateOf(-1L) }
        var completedCollapsed by rememberSaveable { mutableStateOf(false) }
        val todayJournalEntry = remember(journal, today) { journal.firstOrNull { it.day == today } }
        val showQuickMood = !overview && !privacyLocked && activeDay == today && habits.isNotEmpty() && todayJournalEntry?.mood == null
        val giftCollectedToday by remember(homeContext, today) {
            homeContext.observeDailyGiftCollected(today)
        }.collectAsState(remember(homeContext, today) { homeContext.dailyGiftCollected(today) })
        var rpgToastText by remember { mutableStateOf<String?>(null) }
        var rpgToastSeq by remember { mutableStateOf(0) }
        LaunchedEffect(rpgToastSeq) {
            if (rpgToastSeq > 0) {
                kotlinx.coroutines.delay(2100)
                rpgToastText = null
            }
        }
        fun logHabitWithFeedback(habit: Habit, delta: Int, day: Long) {
            vm.change(habit, delta, day)
            if (delta > 0 || (delta == 0 && habit.goalType == GoalType.MAXIMUM)) {
                val attr = habit.resolvedRpgAttribute()
                rpgToastText = "✨ ${attr.emoji} +XP ${attr.label} · 🌱 Jardín regado"
                rpgToastSeq++
            }
        }

        val groups = habits.groupNames()
        val group = filters.group?.takeIf { name -> habits.any { it.groupName == name } }
        val paused = vacations.paused(activeDay)
        val filter = if (paused) HabitFilter.ALL else filters.status
        val searchQuery = filters.query.trim()
        val visible = if (overview) habits else habits.inGroup(group).filter { h ->
            val st = activeStats[h.id] ?: return@filter false
            filter.matches(st.progress) && (
                searchQuery.isEmpty() ||
                    h.name.contains(searchQuery, ignoreCase = true) ||
                    h.groupName.contains(searchQuery, ignoreCase = true) ||
                    h.cue.contains(searchQuery, ignoreCase = true)
                )
        }
        val stripEndDay = today - homeWeekOffset * 7L
        val stripStates = remember(habits, todayStats, vacations, stripEndDay) {
            if (habits.isEmpty()) emptyMap()
            else ((stripEndDay - 6)..stripEndDay).associateWith { d ->
                if (vacations.paused(d)) DayStripState.PAUSED
                else {
                    val activeOnDay = habits.filter { !it.isPausedOn(d) && it.isScheduledOn(d) && d >= it.createdAt }
                    if (activeOnDay.isEmpty()) DayStripState.NONE
                    else {
                        val done = activeOnDay.count { h ->
                            val st = todayStats[h.id] ?: return@count false
                            d in st.skippedDays || d in st.frozenDays || d in st.compensatedDays || h.dayMet(d, st.counts[d])
                        }
                        when {
                            done >= activeOnDay.size -> DayStripState.DONE
                            done > 0 -> DayStripState.PARTIAL
                            else -> DayStripState.NONE
                        }
                    }
                }
            }
        }
        val focusNextStats = remember(habits, todayStats, activeDay, today, paused, focusDismissedDay) {
            if (overview || activeDay != today || paused || focusDismissedDay == today) null
            else {
                val pending = habits.mapNotNull { h ->
                    val st = todayStats[h.id] ?: return@mapNotNull null
                    if (!h.isPausedOn(today) && h.isScheduledOn(today) && !st.progress.doneToday && !st.progress.skipped && !st.progress.frozen) st
                    else null
                }
                if (pending.size < 4) null
                else {
                    val slot = when (java.time.LocalTime.now().hour) {
                        in 6..11 -> TimeOfDay.MORNING
                        in 12..18 -> TimeOfDay.AFTERNOON
                        else -> TimeOfDay.EVENING
                    }
                    pending.firstOrNull { it.progress.habit.timeOfDay == slot } ?: pending.first()
                }
            }
        }
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        LaunchedEffect(screen, tab) { listState.scrollToItem(0) }
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 680.dp).fillMaxSize(),
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (overview) 14.dp else 8.dp),
        ) {
            if (overview) {
                item {
                    OverviewHeader(
                        vm = vm,
                        today = today,
                        stats = todayStats.values,
                        tab = tab,
                        selectTab = { tab = it },
                        period = statsPeriod,
                        selectPeriod = { statsPeriod = it },
                        heroAvatar = heroProfile.avatar,
                        heroLevel = heroSheet.level,
                        onOpenHero = { navigate(Screen.Character) },
                        onOpenFinance = { navigate(Screen.Finance) },
                        onExportPdf = {
                            statsScope.launch {
                                val currentMonth = java.time.YearMonth.from(LocalDate.ofEpochDay(today))
                                val moodMap = if (privacyLocked) emptyMap() else journal.mapNotNull { j -> j.mood?.let { j.day to it } }.toMap()
                                val report = com.diaadia.app.logic.buildMonthlyReport(currentMonth, today, todayStats.values, moodMap, vacations)
                                val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    runCatching { com.diaadia.app.logic.PdfReportExporter.createShareableUri(statsActivityContext, report) }.getOrNull()
                                }
                                if (uri != null) {
                                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { statsActivityContext.startActivity(android.content.Intent.createChooser(intent, "Compartir informe PDF")) }
                                }
                            }
                        },
                    )
                }
                if (tab == StatsTab.CALENDAR) {
                    item {
                        GlobalCalendar(vm, today, todayStats.values, vacations, onOpen) { navigate(Screen.Journal) }
                    }
                    return@LazyColumn
                }
                if (tab == StatsTab.COMPARE) {
                    item { ComparisonControls(comparison) }
                    if (habits.isEmpty()) {
                        item { Text("Crea un hábito para comparar tu progreso.") }
                    } else {
                        val hasAnyComparable = habits.any { habit ->
                            val st = todayStats[habit.id] ?: return@any false
                            val ranges = comparison.periods(habit.goalType == GoalType.WEEKLY)
                            if (ranges.previous.last >= ranges.recent.first) return@any false
                            val cmp = st.comparePeriods(ranges)
                            cmp.points != null || cmp.recent.wins > 0 || cmp.previous.wins > 0
                        }
                        if (!hasAnyComparable) {
                            item(key = "compare-empty") {
                                Card(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(22.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                ) {
                                    Column(
                                        Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            "Todavía no hay suficientes días cerrados",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            "Cuando completes varios días de tus hábitos verás aquí cómo evoluciona cada uno frente al periodo anterior.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(habits, key = { it.id }) { habit ->
                                todayStats[habit.id]?.let { ComparisonCard(it, comparison) }
                            }
                        }
                    }
                    return@LazyColumn
                }
                if (tab == StatsTab.MOOD) {
                    item {
                        PrivateContent {
                            MoodCard(
                                vm = vm,
                                today = today,
                                periodDays = statsPeriod.days,
                                stats = todayStats.values,
                                onQuickMood = { picked ->
                                    vm.saveJournal(
                                        com.diaadia.app.data.JournalEntry(
                                            day = today,
                                            mood = picked,
                                            note = todayJournalEntry?.note.orEmpty(),
                                            people = todayJournalEntry?.people.orEmpty(),
                                            activities = todayJournalEntry?.activities.orEmpty(),
                                        ),
                                    )
                                },
                                open = { navigate(Screen.Journal) },
                            )
                        }
                    }
                    item(key = "life-log-stats") {
                        PrivateContent {
                            LifeLogStatsCard(
                                journalEntries = journal,
                                habitStats = todayStats.values,
                                today = today,
                                periodDays = statsPeriod.days,
                                onOpenJournal = { navigate(Screen.Journal) },
                            )
                        }
                    }
                    return@LazyColumn
                }
                if (habits.isNotEmpty()) {
                    item(key = "exec-stats-summary") {
                        ExecutiveStatsCard(todayStats.values, today, statsPeriod)
                    }
                    item(key = "consistency-heatmap") {
                        ConsistencyHeatmapCard(todayStats.values, today)
                    }
                }
            } else {
                item {
                    TodayHeader(
                        today = today,
                        onAdd = onAdd,
                        heroAvatar = heroProfile.avatar,
                        heroLevel = heroSheet.level,
                        heroXpProgress = heroSheet.levelProgress,
                        onOpenHero = { navigate(Screen.Character) },
                        onBrowseTemplates = { showHomeTemplates = true },
                    )
                }
                if (habits.isNotEmpty()) {
                    item {
                        HomeDayStrip(
                            today = today,
                            selectedDay = selectedDay,
                            dayStates = stripStates,
                            weekOffset = homeWeekOffset,
                            onWeekOffsetChange = { homeWeekOffset = it },
                            onSelect = { selectedDay = it },
                        )
                    }
                }
                item {
                    if (vacations.paused(activeDay)) VacationSettings(vm, today)
                    else DailySummary(
                        today = activeDay,
                        stats = activeStats.values.filter { !it.progress.habit.isPausedOn(activeDay) && it.progress.habit.isScheduledOn(activeDay) },
                        bestActiveStreak = allTodayStats.maxOfOrNull { it.currentStreak } ?: 0,
                        gardenGiftReady = !giftCollectedToday && habits.isNotEmpty(),
                        onOpenGarden = { navigate(Screen.Garden) },
                    )
                }
                item {
                    val capsules by vm.capsules.collectAsState()
                    val bestStreak = allTodayStats.bestDailyStreak()
                    val totalCompletions = allTodayStats.sumOf { it.successes }
                    val readyCount = if (privacyLocked) 0 else capsules.count {
                        com.diaadia.app.logic.capsuleStatus(it, today, bestStreak, totalCompletions) == com.diaadia.app.logic.CapsuleStatus.READY
                    }
                    val pendingTodayCount = if (vacations.paused(today)) 0 else habits.count { h ->
                        !h.isPausedOn(today) && todayStats[h.id]?.progress?.needsReminder == true
                    }
                    HomeActions(
                        readyCapsules = readyCount,
                        pendingCount = pendingTodayCount,
                        onBadges = { navigate(Screen.Badges) },
                        onCapsules = { navigate(Screen.Capsules) },
                        onMoment = { navigate(Screen.Moment) },
                        onFinance = { navigate(Screen.Finance) },
                        onEveningCheckIn = if (habits.isNotEmpty()) ({ showEveningCheckIn = true }) else null,
                    )
                }
                if (showQuickMood) {
                    item(key = "quick-mood-checkin") {
                        QuickMoodCheckInStrip { picked ->
                            vm.saveJournal(
                                com.diaadia.app.data.JournalEntry(
                                    day = today,
                                    mood = picked,
                                    note = todayJournalEntry?.note.orEmpty(),
                                    people = todayJournalEntry?.people.orEmpty(),
                                    activities = todayJournalEntry?.activities.orEmpty(),
                                ),
                            )
                            val emoji = when (picked) {
                                com.diaadia.app.data.Mood.GREAT -> "😄"
                                com.diaadia.app.data.Mood.GOOD -> "🙂"
                                com.diaadia.app.data.Mood.NEUTRAL -> "😐"
                                com.diaadia.app.data.Mood.LOW -> "🙁"
                                com.diaadia.app.data.Mood.VERY_LOW -> "😢"
                            }
                            rpgToastText = "$emoji Ánimo guardado · Tu jardín refleja el clima"
                            rpgToastSeq++
                        }
                    }
                }
                if (focusNextStats != null) {
                    item(key = "focus-next-${focusNextStats.progress.habit.id}") {
                        val fHabit = focusNextStats.progress.habit
                        val fp = focusNextStats.progress
                        FocusNextHabitBanner(
                            stats = focusNextStats,
                            onAction = {
                                val delta = if (fp.canConfirm) 0 else fHabit.effectiveStep
                                logHabitWithFeedback(fHabit, delta, today)
                            },
                            onOpen = { onOpen(fHabit.id) },
                            onDismiss = { focusDismissedDay = today },
                        )
                    }
                }
                if (habits.isNotEmpty()) item {
                    FilterBar(
                        filters = filters,
                        group = group,
                        groups = groups,
                        ungrouped = habits.any { it.groupName.isEmpty() },
                        paused = paused,
                        exceeded = activeStats.values.any { it.progress.exceeded },
                        showSearch = habits.size >= 5,
                        compactMode = homeCompact,
                        onToggleCompact = {
                            val next = !homeCompact
                            homeCompact = next
                            homePrefs.edit().putBoolean("compact_cards", next).apply()
                        },
                        onReorder = if (habits.size > 1) ({ reordering = true }) else null,
                    )
                }
            }
            if (habits.isEmpty()) {
                item {
                    if (overview) Text("Crea un hábito en Inicio para ver tu progreso.")
                    else OnboardingPacksCard(
                        today = today,
                        onAddPack = { vm.saveMany(it) },
                        onCreateCustom = onAdd,
                        onBrowseTemplates = { showHomeTemplates = true },
                    )
                }
            }
            if (!overview && habits.isNotEmpty() && visible.isEmpty()) item {
                Text("No hay hábitos con estos filtros.")
                TextButton({ filters.reset() }) { Text("Mostrar todos") }
            }
            val grouped = !overview && groups.isNotEmpty() && group == null
            val useTimeOfDay = !overview && !grouped && visible.any { it.timeOfDay != TimeOfDay.ANY }
            if (useTimeOfDay) {
                listOf(TimeOfDay.MORNING, TimeOfDay.AFTERNOON, TimeOfDay.EVENING, TimeOfDay.ANY).forEach { slot ->
                    val section = visible.filter { it.timeOfDay == slot }
                    if (section.isNotEmpty()) {
                        val isCollapsed = slot in collapsedTimes
                        val doneCount = section.count { activeStats[it.id]?.progress?.doneToday == true }
                        item(key = "tod:${slot.name}") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        collapsedTimes = if (isCollapsed) collapsedTimes - slot else collapsedTimes + slot
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${slot.emoji} ${slot.label}",
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "$doneCount/${section.size} ${if (isCollapsed) "▸" else "▾"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (!isCollapsed) {
                            items(section, key = { it.id }) { habit ->
                                val data = activeStats[habit.id] ?: return@items
                                GoalCard(
                                    stats = data,
                                    today = activeDay,
                                    open = { onOpen(habit.id) },
                                    change = { logHabitWithFeedback(habit, it, activeDay) },
                                    compact = homeCompact,
                                    onQuickEntry = { quickEntryHabitId = habit.id },
                                    onTimer = { timerHabitId = habit.id },
                                    onToggleSubtask = { idx -> vm.toggleSubtask(habit, activeDay, idx) },
                                    onCardioLog = { cardioHabitId = habit.id },
                                    onLiveCardio = { liveCardioHabitId = habit.id },
                                    onWorkoutLog = { workoutHabitId = habit.id },
                                    onLiveWorkout = { liveWorkoutHabitId = habit.id },
                                    onLogTime = { logTimeHabitId = habit.id },
                                )
                            }
                        }
                    }
                }
            } else if (!overview && !grouped && filter == HabitFilter.ALL) {
                val pendingList = visible.filter { activeStats[it.id]?.progress?.doneToday != true }
                val completedList = visible.filter { activeStats[it.id]?.progress?.doneToday == true }
                val splitCompleted = pendingList.isNotEmpty() && completedList.isNotEmpty()
                val primaryList = if (splitCompleted) pendingList else visible
                items(primaryList, key = { it.id }) { habit ->
                    val data = activeStats[habit.id] ?: return@items
                    GoalCard(
                        stats = data,
                        today = activeDay,
                        open = { onOpen(habit.id) },
                        change = { logHabitWithFeedback(habit, it, activeDay) },
                        compact = homeCompact,
                        onQuickEntry = { quickEntryHabitId = habit.id },
                        onTimer = { timerHabitId = habit.id },
                        onToggleSubtask = { idx -> vm.toggleSubtask(habit, activeDay, idx) },
                        onCardioLog = { cardioHabitId = habit.id },
                        onLiveCardio = { liveCardioHabitId = habit.id },
                        onWorkoutLog = { workoutHabitId = habit.id },
                        onLiveWorkout = { liveWorkoutHabitId = habit.id },
                        onLogTime = { logTimeHabitId = habit.id },
                    )
                }
                if (splitCompleted) {
                    item(key = "completed-today-header") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { completedCollapsed = !completedCollapsed }
                                .padding(top = 4.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "✓ Completados hoy (${completedList.size})",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (completedCollapsed) "Mostrar ▸" else "Ocultar ▾",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!completedCollapsed) {
                        items(completedList, key = { it.id }) { habit ->
                            val data = activeStats[habit.id] ?: return@items
                            GoalCard(
                                stats = data,
                                today = activeDay,
                                open = { onOpen(habit.id) },
                                change = { logHabitWithFeedback(habit, it, activeDay) },
                                compact = homeCompact,
                                onQuickEntry = { quickEntryHabitId = habit.id },
                                onTimer = { timerHabitId = habit.id },
                                onToggleSubtask = { idx -> vm.toggleSubtask(habit, activeDay, idx) },
                                onCardioLog = { cardioHabitId = habit.id },
                                onLiveCardio = { liveCardioHabitId = habit.id },
                                onWorkoutLog = { workoutHabitId = habit.id },
                                onLiveWorkout = { liveWorkoutHabitId = habit.id },
                                onLogTime = { logTimeHabitId = habit.id },
                            )
                        }
                    }
                }
            } else {
                val sections = if (grouped) visible.groupBy { it.groupName } else mapOf("" to visible)
                sections.forEach { (name, section) ->
                    if (grouped) item(key = "group:$name") {
                        Text(
                            name.ifEmpty { "Sin grupo" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    items(section, key = { it.id }) { habit ->
                        val data = activeStats[habit.id] ?: return@items
                        if (overview) OverviewCard(data, today, statsPeriod) { onOpen(habit.id) }
                        else GoalCard(
                            stats = data,
                            today = activeDay,
                            open = { onOpen(habit.id) },
                            change = { logHabitWithFeedback(habit, it, activeDay) },
                            compact = homeCompact,
                            onQuickEntry = { quickEntryHabitId = habit.id },
                            onTimer = { timerHabitId = habit.id },
                            onToggleSubtask = { idx -> vm.toggleSubtask(habit, activeDay, idx) },
                            onCardioLog = { cardioHabitId = habit.id },
                            onLiveCardio = { liveCardioHabitId = habit.id },
                            onWorkoutLog = { workoutHabitId = habit.id },
                            onLiveWorkout = { liveWorkoutHabitId = habit.id },
                            onLogTime = { logTimeHabitId = habit.id },
                        )
                    }
                }
            }
        }
        // Floating RPG XP + Garden Micro-Toast when completing habits on Inicio!
        if (!overview) {
            rpgToastText?.let { msg ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp, start = 16.dp, end = 16.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shadowElevation = 4.dp,
                ) {
                    Text(
                        msg,
                        Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
        }
        if (!overview) Celebration(vm)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailScreen(vm: HabitViewModel, id: Long, onBack: () -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    val habits by vm.habits.collectAsState()
    val archivedHabits by vm.archivedHabits.collectAsState()
    val entries by vm.entries.collectAsState()
    val habit = habits.firstOrNull { it.id == id } ?: archivedHabits.firstOrNull { it.id == id }
    if (habit == null) { LaunchedEffect(Unit) { onBack() }; return }
    val today by currentDay(vm)
    val vacations by vm.vacations.collectAsState()
    val stats = remember(habit, entries, today, vacations) { computeStats(habit, entries, today, vacations) }
    val shieldsAvailable = remember(habits, archivedHabits, entries, today, vacations) {
        val groups = entries.groupBy { it.habitId }
        val all = (habits + archivedHabits).map { computeStats(it, groups[it.id].orEmpty(), today, vacations) }
        all.availableStreakShields()
    }
    val suggestions = remember(entries) { entries.knownTags() }
    var editingToday by remember(habit.id) { mutableStateOf(false) }
    var showTimer by remember(habit.id) { mutableStateOf(false) }
    var showCardioLog by remember(habit.id) { mutableStateOf(false) }
    var showLiveCardio by remember(habit.id) { mutableStateOf(false) }
    var showWorkoutLog by remember(habit.id) { mutableStateOf(false) }
    var showLiveWorkout by remember(habit.id) { mutableStateOf(false) }
    val color = Color(habit.color)
    val units = when (habit.goalType) {
        GoalType.WEEKLY -> "semanas"
        GoalType.MONTHLY -> "meses"
        else -> "días"
    }
    val unitSingular = when (habit.goalType) {
        GoalType.WEEKLY -> "semana"
        GoalType.MONTHLY -> "mes"
        else -> "día"
    }
    val todayActive = !habit.archived && !vacations.paused(today) && !habit.isPausedOn(today) && habit.isScheduledOn(today)
    val todayTags = stats.tags[today].orEmpty()
    val challenge = stats.challengeStatus(today)
    val noteDateFormat = remember { DateTimeFormatter.ofPattern("d MMM", Locale("es")) }

    if (editingToday && todayActive) {
        val count = stats.counts[today]
        val edit = EntryChange(
            habit = habit,
            day = today,
            before = count,
            after = count,
            beforeTags = todayTags,
            afterTags = todayTags,
            beforeSkipped = today in stats.skippedDays,
            afterSkipped = today in stats.skippedDays,
            beforeFrozen = today in stats.frozenDays,
            afterFrozen = today in stats.frozenDays,
            beforeNote = stats.notes[today].orEmpty(),
            afterNote = stats.notes[today].orEmpty(),
            beforeSubtasks = stats.subtasksDone[today].orEmpty(),
            afterSubtasks = stats.subtasksDone[today].orEmpty(),
            beforeTimes = stats.eventTimes[today].orEmpty(),
            afterTimes = stats.eventTimes[today].orEmpty(),
            beforeDurationSeconds = stats.durations[today] ?: 0,
            afterDurationSeconds = stats.durations[today] ?: 0,
            beforeWorkoutName = stats.workoutNames[today].orEmpty(),
            afterWorkoutName = stats.workoutNames[today].orEmpty(),
            beforeWorkoutLogs = stats.workoutLogs[today].orEmpty(),
            afterWorkoutLogs = stats.workoutLogs[today].orEmpty(),
            beforeCompensatedWith = stats.compensatedDays[today].orEmpty(),
            afterCompensatedWith = stats.compensatedDays[today].orEmpty(),
        )
        DayEditor(edit, suggestions, shieldsAvailable = shieldsAvailable, dismiss = { editingToday = false }) { updated ->
            vm.replace(updated)
            editingToday = false
        }
    }
    if (showTimer) {
        HabitTimerDialog(
            habit = habit,
            onDismiss = { showTimer = false },
            onFinishMinutes = { mins ->
                vm.logTimerMinutes(habit, mins, today)
                showTimer = false
            },
        )
    }
    if (showCardioLog) {
        CardioLogDialog(
            stats = stats,
            day = today,
            onDismiss = { showCardioLog = false },
            onSave = { dist, durSec, note ->
                vm.logCardioSession(habit, today, dist, durSec, note)
                showCardioLog = false
            },
        )
    }
    if (showLiveCardio) {
        LiveCardioSessionDialog(
            stats = stats,
            onDismiss = { showLiveCardio = false },
            onSave = { dist, durSec, note ->
                vm.logCardioSession(habit, today, dist, durSec, note)
                showLiveCardio = false
            },
        )
    }
    if (showWorkoutLog) {
        WorkoutSessionDialog(
            stats = stats,
            day = today,
            onDismiss = { showWorkoutLog = false },
            onSave = { wName, logs, note ->
                vm.logWorkoutSession(habit, today, wName, logs, 0, note)
                showWorkoutLog = false
            },
        )
    }
    if (showLiveWorkout) {
        LiveStrengthWorkoutDialog(
            stats = stats,
            onDismiss = { showLiveWorkout = false },
            onSave = { wName, logs, durSec, note ->
                vm.logWorkoutSession(habit, today, wName, logs, durSec, note)
                showLiveWorkout = false
            },
        )
    }

    val host = undoHost(vm)
    Scaffold(snackbarHost = { SnackbarHost(host) }, topBar = {
        TopAppBar(
            title = { Text("${habit.emoji} ${habit.name}") },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
            actions = { if (!habit.archived) IconButton(onEdit) { Icon(Icons.Default.Edit, "Editar") } },
        )
    }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 680.dp).fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (habit.archived) {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "Hábito archivado · Su historial está intacto.",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button({ vm.setArchived(habit, false) }) { Text("Restaurar") }
                    }
                }
            }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(habit.description(today), style = MaterialTheme.typography.titleMedium)
                    if (habit.cue.isNotBlank()) {
                        Text("↳ ${habit.cue}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    if (!habit.archived) Text(
                        when {
                            vacations.paused(today) -> "De vacaciones"
                            habit.isPausedOn(today) -> "Hábito en pausa"
                            else -> stats.progress.status(LocalAppearance.current.hearts)
                        },
                        fontWeight = FontWeight.Bold,
                        color = if (stats.progress.exceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    val assessedUnit = if (stats.assessed == 1) unitSingular else units
                    val rate = stats.percent?.let { "$it % · ${stats.successes} de ${stats.assessed} $assessedUnit" }
                    Text(rate ?: "Aún sin periodos evaluados", style = MaterialTheme.typography.titleLarge)
                    if (!habit.archived) personalizedHabitMessage(stats)?.let { message ->
                        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    val goalExplain = when (habit.goalType) {
                        GoalType.MAXIMUM -> "Solo cuentan los días con registro o cero confirmado."
                        GoalType.WEEKLY -> "De lunes a domingo. Cada día suma una vez. Las semanas incompletas solo cuentan si alcanzas la meta."
                        GoalType.MONTHLY -> "Del día 1 a fin de mes. Cada día suma una vez para tu meta mensual."
                        GoalType.MINIMUM -> if (stats.progress.met) null else "Hoy solo cuenta cuando alcanzas la meta."
                    }
                    if (goalExplain != null) {
                        Text(goalExplain, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "🛡️ $shieldsAvailable escudos de racha disponibles · Ganas 1 cada 7 metas cumplidas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                    if (todayActive) {
                        if (todayTags.isNotEmpty()) {
                            Text("Contexto de hoy: ${todayTags.joinToString(" · ")}", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton({ editingToday = true }) {
                                Text(if (todayTags.isEmpty()) "Añadir contexto a hoy" else "Editar contexto de hoy")
                            }
                            TextButton({ showTimer = true }) {
                                Text("⏱ Temporizador")
                            }
                        }
                    }
                }
            }
            if (habit.projectTarget > 0) {
                ProjectProgressCard(
                    stats = stats,
                    today = today,
                    onChangeProject = { pName, pTarget -> vm.startNewProject(habit, pName, pTarget) },
                )
            }
            if (habit.trackingMode == TrackingMode.CARDIO) {
                CardioStatsCard(
                    stats = stats,
                    today = today,
                    onLogSession = { showCardioLog = true },
                    onLiveSession = { showLiveCardio = true },
                )
            }
            if (habit.trackingMode == TrackingMode.STRENGTH) {
                StrengthStatsCard(
                    stats = stats,
                    onLogWorkout = { showWorkoutLog = true },
                    onLiveWorkout = { showLiveWorkout = true },
                )
            }
            if (habit.tracksEventTimes || stats.eventTimes.isNotEmpty()) {
                TimingAnalysisCard(
                    stats = stats,
                    today = today,
                    onAddTimed = { minute -> vm.addTimedEvent(habit, today, minute) },
                    onUpdateTimed = { idx, nextMinute -> vm.updateTimedEvent(habit, today, idx, nextMinute) },
                    onRemoveTimed = { idx -> vm.removeTimedEvent(habit, today, idx) },
                )
            }
            if (challenge != null) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (challenge.won) "🏆 Reto de ${challenge.targetDays} días completado"
                            else "🎯 Reto personal: ${challenge.completedDays} de ${challenge.targetDays} días cumplidos",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        LinearProgressIndicator(
                            progress = { challenge.completedDays.toFloat() / challenge.targetDays.coerceAtLeast(1) },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = color,
                            drawStopIndicator = {},
                        )
                        Text(
                            if (challenge.won) "¡Enhorabuena! Has completado tu reto."
                            else if (challenge.finished) "Reto finalizado · ${challenge.completedDays}/${challenge.targetDays} días."
                            else "Quedan ${challenge.remainingDays} días de plazo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
            if (!habit.archived) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Pausa individual", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val untilText = habit.pausedUntil.takeIf { it > 0L }?.let { LocalDate.ofEpochDay(it).format(noteDateFormat) }
                            Text(
                                if (habit.isPausedOn(today) && untilText != null) "En pausa hasta $untilText · Tu racha está a salvo."
                                else "Pausa solo este hábito sin afectar a los demás.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (habit.isPausedOn(today)) {
                            Button({ vm.pauseHabit(habit, null) }) { Text("Reanudar") }
                        } else {
                            OutlinedButton({
                                dateDialog(context, LocalDate.ofEpochDay(today)) { vm.pauseHabit(habit, it.toEpochDay()) }.apply {
                                    setTitle("Pausar hasta")
                                    datePicker.minDate = System.currentTimeMillis()
                                }.show()
                            }) { Text("Pausar") }
                        }
                    }
                }
            }
            MonthCalendar(stats, today, suggestions, shieldsAvailable = shieldsAvailable) { vm.replace(it) }
            val recentNotes = remember(stats.notes) { stats.notes.entries.sortedByDescending { it.key }.take(5) }
            if (recentNotes.isNotEmpty()) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("📝 Notas recientes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        recentNotes.forEach { (day, text) ->
                            Text(
                                "${LocalDate.ofEpochDay(day).format(noteDateFormat)}: $text",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            HabitInsights(stats)
            if (habit.goalType == GoalType.MAXIMUM) ReductionDetails(stats)
            Text("Rachas en $units", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatTile("${stats.currentStreak}", "racha actual")
                StatTile("${stats.bestStreak}", "mejor racha")
                StatTile("${stats.successes}", if (habit.goalType == GoalType.WEEKLY) "cumplidas" else "cumplidos")
            }
            if (!habit.archived) stats.nextMilestone?.let { next ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Próximo hito: $next ${if (next == 1) unitSingular else units}", fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(
                            progress = { stats.currentStreak.toFloat() / next },
                            color = color,
                            drawStopIndicator = {},
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        )
                        Text("${stats.currentStreak} de $next")
                    }
                }
            }
            stats.lastMilestone?.let { Text("🏅 Hito alcanzado: $it ${if (it == 1) unitSingular else units}") }

            Text("Últimos 7 días", style = MaterialTheme.typography.titleMedium)
            BarChart(stats, today, 7, color)
            Text("Últimos 30 días", style = MaterialTheme.typography.titleMedium)
            BarChart(stats, today, 30, color, showLabels = false)
            Text("Últimas 15 semanas", style = MaterialTheme.typography.titleMedium)
            Heatmap(stats, today, color)
            Text("Total acumulado: ${habit.formatQuantity(stats.counts.values.sumOf { it.toLong() })}", style = MaterialTheme.typography.bodyMedium)
        }
        }
    }
}

@Composable
private fun ReorderHabitsDialog(
    habits: List<Habit>,
    onDismiss: () -> Unit,
    onSave: (List<Long>) -> Unit,
) {
    var order by remember(habits) { mutableStateOf(habits) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ordenar hábitos") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Ajusta el orden en que aparecen tus hábitos en Inicio y en el widget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                order.forEachIndexed { index, habit ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${habit.emoji} ${habit.name}",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            IconButton(
                                onClick = {
                                    if (index > 0) {
                                        val next = order.toMutableList()
                                        val moved = next.removeAt(index)
                                        next.add(index - 1, moved)
                                        order = next
                                    }
                                },
                                enabled = index > 0,
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, "Subir ${habit.name}")
                            }
                            IconButton(
                                onClick = {
                                    if (index < order.lastIndex) {
                                        val next = order.toMutableList()
                                        val moved = next.removeAt(index)
                                        next.add(index + 1, moved)
                                        order = next
                                    }
                                },
                                enabled = index < order.lastIndex,
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, "Bajar ${habit.name}")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button({ onSave(order.map { it.id }) }) { Text("Guardar orden") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(vm: HabitViewModel, navigate: (Screen) -> Unit) {
    val context = LocalContext.current
    val habits by vm.habits.collectAsState()
    val archivedHabits by vm.archivedHabits.collectAsState()
    val habitReminders = habits.count { it.allReminderTimes().isNotEmpty() }
    var config by remember { mutableStateOf(Reminder.config(context)) }
    var eveningMinutes by remember { mutableIntStateOf(Reminder.eveningMinutes(context)) }
    var pickingEvening by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LocalTime?>(null) }
    var allowed by remember { mutableStateOf(Reminder.allowed(context)) }
    var denied by remember { mutableStateOf(false) }
    val lifecycle = (context as androidx.activity.ComponentActivity).lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) allowed = Reminder.allowed(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        denied = !granted
        allowed = Reminder.allowed(context)
        config = config.copy(enabled = granted)
        Reminder.save(context, config)
        if (!granted) android.widget.Toast.makeText(context, "Notificaciones no autorizadas", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun update(c: Reminder.Config) { config = c; Reminder.save(context, c) }

    if (pickingEvening) {
        val current = if (eveningMinutes in 0..1439) eveningMinutes else 22 * 60
        val state = rememberTimePickerState(current / 60, current % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickingEvening = false },
            confirmButton = {
                TextButton({
                    val mins = state.hour * 60 + state.minute
                    eveningMinutes = mins
                    Reminder.saveEvening(context, mins)
                    pickingEvening = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton({ pickingEvening = false }) { Text("Cancelar") } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TimePicker(state)
                }
            },
        )
    }

    if (picking) {
        val initial = editing ?: listOf(9, 14, 18, 21).map { LocalTime.of(it, 0) }
            .firstOrNull { it !in config.times } ?: LocalTime.NOON
        val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
        val time = LocalTime.of(state.hour, state.minute)
        val duplicate = time != editing && time in config.times
        AlertDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton({
                update(config.copy(times = (config.times.filterNot { it == editing } + time).sorted()))
                picking = false
            }, enabled = !duplicate) { Text("Guardar") } },
            dismissButton = { TextButton({ picking = false }) { Text("Cancelar") } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TimePicker(state)
                    if (duplicate) Text("Ya hay un aviso a esa hora.", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    Scaffold(bottomBar = { MainNavigation(Screen.Settings, navigate) }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 680.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Ajustes", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Personaliza la apariencia, tus avisos y la seguridad de tus datos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 1. Apariencia y widgets
            SettingsSectionTitle("Apariencia y widgets", Icons.Rounded.Edit)
            AppearanceSettings()
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Diseñador de widgets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Crea un widget moldeable todo en uno con bloques combinables y colores.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton({ navigate(Screen.WidgetStudio) }) { Text("Abrir") }
                }
            }

            // 2. Recordatorios y avisos
            SettingsSectionTitle("Recordatorios y rutina", Icons.Rounded.Notifications)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Recordatorios diarios", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Switch(config.enabled, {
                            if (it && !allowed && android.os.Build.VERSION.SDK_INT >= 33) {
                                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            } else update(config.copy(enabled = it))
                        })
                    }
                    Text(
                        "Solo te avisaremos si queda algo pendiente. Sin nombres de hábitos ni avisos en vacaciones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!allowed && (config.enabled || denied || habitReminders > 0)) {
                        Text("Android tiene bloqueadas las notificaciones.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        TextButton({
                            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName))
                        }) { Text("Abrir ajustes de Android") }
                    }
                    config.times.forEach { time ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(time.toString(), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                            TextButton({ editing = time; picking = true }) { Text("Editar") }
                            if (config.times.size > 1) TextButton({
                                update(config.copy(times = config.times - time))
                            }) { Text("Quitar") }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton({ editing = null; picking = true }) { Text("+ Añadir hora") }
                        if (allowed) TextButton({
                            val sent = Reminder.test(context)
                            allowed = Reminder.allowed(context)
                            android.widget.Toast.makeText(context, if (sent) "Prueba enviada" else "Revisa el permiso de notificaciones",
                                android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text("Probar aviso") }
                    }
                    if (config.enabled && allowed) Text(
                        "Activo · Android puede retrasar el aviso para ahorrar batería.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (habitReminders > 0) {
                        Text(
                            if (habitReminders == 1) "Además tienes 1 hábito con horario propio."
                            else "Además tienes $habitReminders hábitos con horario propio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🌙 Cierre del día", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Switch(eveningMinutes in 0..1439, { on ->
                            if (!on) {
                                eveningMinutes = -1
                                Reminder.saveEvening(context, -1)
                            } else if (!allowed && android.os.Build.VERSION.SDK_INT >= 33) {
                                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                eveningMinutes = 22 * 60
                                Reminder.saveEvening(context, 22 * 60)
                            }
                        })
                    }
                    Text(
                        "Aviso nocturno opcional que abre el repaso guiado de 20 segundos y tu estado de ánimo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (eveningMinutes in 0..1439) {
                        val time = LocalTime.of(eveningMinutes / 60, eveningMinutes % 60)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(time.toString(), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                            OutlinedButton({ pickingEvening = true }) { Text("Cambiar hora") }
                        }
                    }
                }
            }

            // 3. Privacidad, vacaciones y archivo
            SettingsSectionTitle("Privacidad y pausas", Icons.Rounded.Lock)
            PrivacySettings()
            VacationSettings(vm, currentDay(vm).value)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Hábitos archivados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            when (archivedHabits.size) {
                                0 -> "Ningún hábito archivado"
                                1 -> "1 hábito guardado con su historial"
                                else -> "${archivedHabits.size} hábitos guardados con su historial"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton({ navigate(Screen.Archived) }) { Text("Ver") }
                }
            }

            // 4. Datos y copias de seguridad
            SettingsSectionTitle("Copia de seguridad y exportación", Icons.Rounded.CheckCircle)
            BackupSettings(vm)

            // 5. Ayuda y actualizaciones
            SettingsSectionTitle("Ayuda y app", Icons.Rounded.Info)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { showGuide = !showGuide },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("💡 Guía rápida · Trucos de Día a Día", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Icon(
                            if (showGuide) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (showGuide) "Contraer guía" else "Expandir guía",
                        )
                    }
                    if (showGuide) {
                        HorizontalDivider()
                        listOf(
                            "📅 Tira de 7 días: toca cualquier día arriba en Inicio para registrar ayer o esta semana sin salir.",
                            "✏️ Entrada exacta y saltos: toca el número del contador (o ⋮) para escribir una cantidad exacta, añadir una mini-nota, saltar el día o usar un escudo.",
                            "🛡️ Escudos de racha: ganas 1 escudo cada 7 metas cumplidas (hasta 5) para proteger tu racha un día difícil.",
                            "🕒 Ritmo y horas: en hábitos de reducir, pulsa 🕒 en Inicio o «+ Hora» en Detalle para apuntar horas pasadas y medir cuánto aguantas.",
                            "🏋️ Modos Lectura, Cardio y Fuerza: al crear o editar un hábito puedes activar decimales, metas de libro, ritmo min/km o rutinas A/B/C.",
                            "🌿 Jardín vivo: toca el estanque para atraer los koi y riega tus plantas directamente desde el jardín.",
                        ).forEach { tip ->
                            Text(tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            UpdateSettingsCard()
            Spacer(Modifier.height(12.dp))
        }
        }
    }
}

@Composable
private fun SettingsSectionTitle(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        Modifier.padding(top = 6.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
    }
}

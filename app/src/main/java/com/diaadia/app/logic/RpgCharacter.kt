package com.diaadia.app.logic

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.JournalEntry
import com.diaadia.app.data.PauseSession
import com.diaadia.app.data.RpgAttribute
import com.diaadia.app.data.TimeCapsule
import com.diaadia.app.data.TrackingMode
import com.diaadia.app.data.paused
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

private const val TAG_RPG_PROFILE = "RpgProfile"

data class RpgProfile(
    val name: String = "Aventurero",
    val avatar: String = "🧙",
    val alignment: String = "Constante Bueno",
    val avatarConfig: AvatarConfig = AvatarConfig(),
    val seenUnlockIds: Set<String> = emptySet(),
) {
    fun withAvatarConfig(nextConfig: AvatarConfig): RpgProfile =
        copy(avatarConfig = AvatarCatalog.normalize(nextConfig))

    fun withSeenUnlockIds(ids: Set<String>): RpgProfile =
        copy(seenUnlockIds = ids.filterTo(linkedSetOf()) { it in AvatarCatalog.equipmentById })

    fun withIdentity(name: String, avatar: String, alignment: String): RpgProfile =
        copy(
            name = name.trim().ifBlank { "Aventurero" }.take(28),
            avatar = avatar.ifBlank { "🧙" },
            alignment = alignment.ifBlank { "Constante Bueno" },
        )
}

data class RpgProfileDecodeResult(
    val profile: RpgProfile,
    val discardedKeys: List<String>,
)

fun decodeRpgProfile(getString: (String) -> String?): RpgProfileDecodeResult {
    val avatarResult = AvatarCatalog.decodePreferences(getString)
    val seenUnlocks = AvatarCatalog.decodeSeenUnlocks(getString(AvatarCatalog.PREF_SEEN_UNLOCKS))
    val profile = RpgProfile(
        avatarConfig = avatarResult.config,
        seenUnlockIds = seenUnlocks,
    ).withIdentity(
        name = getString("name").orEmpty(),
        avatar = getString("avatar").orEmpty(),
        alignment = getString("alignment").orEmpty(),
    )
    return RpgProfileDecodeResult(profile = profile, discardedKeys = avatarResult.discardedKeys)
}

fun encodeRpgProfile(profile: RpgProfile): Map<String, String?> {
    val clean = profile.withIdentity(profile.name, profile.avatar, profile.alignment)
    val encoded = linkedMapOf<String, String?>(
        "name" to clean.name,
        "avatar" to clean.avatar,
        "alignment" to clean.alignment,
    )
    encoded.putAll(AvatarCatalog.encodePreferences(clean.avatarConfig))
    encoded[AvatarCatalog.PREF_SEEN_UNLOCKS] = AvatarCatalog.encodeSeenUnlocks(clean.seenUnlockIds)
    return encoded
}

val RPG_AVATARS = listOf("🧙", "⚔️", "🏹", "🛡️", "🧝", "🐉", "🦊", "🦉", "👑", "🌿", "🔥", "✨")

val RPG_ALIGNMENTS = listOf(
    "Constante Bueno",
    "Disciplinado Legal",
    "Libre Caótico",
    "Equilibrado Neutral",
    "Sabio Sereno",
    "Audaz Imparable",
)

private fun Context.rpgPrefs() = getSharedPreferences("rpg_profile", Context.MODE_PRIVATE)

fun Context.rpgProfile(): RpgProfile {
    val p = rpgPrefs()
    val typeCorruptKeys = mutableListOf<String>()
    val decoded = decodeRpgProfile { key ->
        try {
            p.getString(key, null)
        } catch (_: ClassCastException) {
            typeCorruptKeys.add(key)
            null
        }
    }
    val allDiscarded = decoded.discardedKeys + typeCorruptKeys
    if (allDiscarded.isNotEmpty()) {
        Log.w(TAG_RPG_PROFILE, "Discarded invalid avatar preference keys: ${allDiscarded.joinToString(",")}")
    }
    return decoded.profile
}

fun Context.saveRpgProfile(profile: RpgProfile, commit: Boolean = false): Boolean {
    val editor = rpgPrefs().edit()
    for ((key, value) in encodeRpgProfile(profile)) {
        if (value == null) {
            editor.remove(key)
        } else {
            editor.putString(key, value)
        }
    }
    return if (commit) {
        editor.commit()
    } else {
        editor.apply()
        true
    }
}

fun Context.observeRpgProfile() = callbackFlow {
    val prefs = rpgPrefs()
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(rpgProfile()) }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    trySend(rpgProfile())
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}.distinctUntilChanged()

fun Habit.resolvedRpgAttribute(): RpgAttribute {
    if (rpgAttribute != RpgAttribute.AUTO) return rpgAttribute
    if (trackingMode == TrackingMode.STRENGTH) return RpgAttribute.STR
    if (trackingMode == TrackingMode.CARDIO) return RpgAttribute.DEX
    if (trackingMode == TrackingMode.READING) return RpgAttribute.INT
    if (goalType == GoalType.MAXIMUM) return RpgAttribute.CON

    val text = "${name.lowercase()} ${groupName.lowercase()} $emoji"
    return when {
        listOf("fuerza", "gimnasio", "gym", "pesas", "flexion", "músculo", "musculo", "calistenia", "entrena", "🏋", "💪", "⚔").any { it in text } -> RpgAttribute.STR
        listOf("correr", "caminar", "bici", "nadar", "estirar", "mover", "pasos", "deporte", "yoga", "baile", "cardio", "🏃", "🚴", "🏊", "🤸", "👟", "🏹").any { it in text } -> RpgAttribute.DEX
        listOf("leer", "libro", "estudiar", "estudio", "idioma", "inglés", "ingles", "código", "codigo", "program", "curso", "escribir", "aprender", "📖", "📚", "💻", "🧠", "🎓").any { it in text } -> RpgAttribute.INT
        listOf("medit", "respir", "diario", "calma", "gratitud", "mindful", "pausa", "terapia", "reflex", "mente", "🧘", "🕯", "🔮").any { it in text } -> RpgAttribute.WIS
        listOf("social", "familia", "amigos", "llamar", "orden", "limpiar", "cama", "cocinar", "hogar", "ahorr", "finanza", "dinero", "creativ", "música", "musica", "👑", "🗣", "🏡", "🧹", "💰").any { it in text } -> RpgAttribute.CHA
        else -> RpgAttribute.CON
    }
}

data class HabitXpContribution(
    val habit: Habit,
    val attribute: RpgAttribute,
    val xp: Int,
    val completions: Int,
    val challengeCompleted: Boolean,
)

data class AttributeSheet(
    val attribute: RpgAttribute,
    val xp: Int,
    val score: Int,
    val modifier: Int,
    val currentScoreXp: Int,
    val nextScoreXp: Int,
    val habitCount: Int,
    val contributions: List<HabitXpContribution>,
) {
    val modifierText: String get() = if (modifier >= 0) "+$modifier" else "$modifier"
    val progressToNext: Float
        get() {
            val span = (nextScoreXp - currentScoreXp).coerceAtLeast(1)
            return ((xp - currentScoreXp).toFloat() / span).coerceIn(0f, 1f)
        }
}

data class RpgClassInfo(
    val title: String,
    val emoji: String,
    val subtitle: String,
)

data class RpgQuest(
    val id: String,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val attribute: RpgAttribute,
    val xpReward: Int,
    val current: Int,
    val target: Int,
    val completed: Boolean,
    val isChallenge: Boolean = false,
) {
    val progress: Float get() = if (target <= 0) 0f else (current.toFloat() / target).coerceIn(0f, 1f)
}

data class CharacterSheet(
    val level: Int,
    val totalXp: Int,
    val levelStartXp: Int,
    val nextLevelXp: Int,
    val proficiencyBonus: Int,
    val rpgClass: RpgClassInfo,
    val attributes: Map<RpgAttribute, AttributeSheet>,
    val quests: List<RpgQuest>,
    val habitXp: Int,
    val challengeXp: Int,
    val journalAndPauseXp: Int,
    val badgeXp: Int,
) {
    val levelProgress: Float
        get() {
            val span = (nextLevelXp - levelStartXp).coerceAtLeast(1)
            return ((totalXp - levelStartXp).toFloat() / span).coerceIn(0f, 1f)
        }
    val xpToNextLevel: Int get() = (nextLevelXp - totalXp).coerceAtLeast(0)
    val orderedAttributes: List<AttributeSheet> get() = RpgAttribute.PLAYABLE.mapNotNull { attributes[it] }
}

const val DAILY_FULL_XP_CAP = 6
const val XP_DAILY_HABIT = 10
const val XP_DAILY_OVER_CAP = 3
const val XP_WEEKLY_HABIT = 35
const val XP_MONTHLY_HABIT = 120
const val XP_ZERO_BONUS = 5
const val XP_JOURNAL = 8
const val XP_PAUSE = 10
const val XP_CAPSULE = 30
const val XP_BADGE = 25

fun xpForLevel(level: Int): Int {
    val n = (level - 1).coerceAtLeast(0)
    return if (n == 0) 0 else 150 * n + 75 * n * (n - 1)
}

fun levelForXp(totalXp: Int): Int {
    val safe = totalXp.coerceAtLeast(0)
    var lvl = 1
    while (xpForLevel(lvl + 1) <= safe && lvl < 99) lvl++
    return lvl
}

fun xpForAbilityScore(score: Int): Int {
    val d = (score - 10).coerceAtLeast(0)
    return 45 * d * (d + 1)
}

fun abilityScoreForXp(xp: Int): Int {
    val safe = xp.coerceAtLeast(0)
    var score = 10
    while (xpForAbilityScore(score + 1) <= safe && score < 24) score++
    return score
}

fun abilityModifier(score: Int): Int = Math.floorDiv(score - 10, 2)

fun proficiencyBonusForLevel(level: Int): Int = 2 + ((level - 1).coerceAtLeast(0) / 4)

fun deriveRpgClass(attrXp: Map<RpgAttribute, Int>, totalXp: Int): RpgClassInfo {
    if (totalXp < 80) {
        return RpgClassInfo("Aventurero Novato", "🧭", "Tu viaje acaba de comenzar: cumple hábitos para forjar tu clase")
    }
    val ranked = RpgAttribute.PLAYABLE.sortedByDescending { attrXp[it] ?: 0 }
    val first = ranked[0]
    val second = ranked[1]
    val topXp = attrXp[first] ?: 0
    val lowXp = attrXp[ranked.last()] ?: 0
    if (topXp > 0 && lowXp * 2 >= topXp) {
        return RpgClassInfo("Héroe Versátil", "🌟", "Dominio equilibrado de cuerpo, mente y espíritu")
    }
    return when (first) {
        RpgAttribute.STR -> when (second) {
            RpgAttribute.CON -> RpgClassInfo("Bárbaro Indomable", "🪓", "Fuerza bruta y resistencia incansable")
            RpgAttribute.WIS -> RpgClassInfo("Paladín de Voluntad", "⚔️", "Potencia física guiada por claridad interior")
            RpgAttribute.CHA -> RpgClassInfo("Caballero Radiante", "🛡️", "Disciplina firme con presencia inspiradora")
            else -> RpgClassInfo("Guerrero Forjado", "⚔️", "Tu constancia entrena músculo y determinación")
        }
        RpgAttribute.DEX -> when (second) {
            RpgAttribute.WIS -> RpgClassInfo("Monje del Viento", "🥋", "Movimiento ágil y mente serena")
            RpgAttribute.INT -> RpgClassInfo("Artífice Ágil", "⚙️", "Energía en movimiento e ingenio afilado")
            else -> RpgClassInfo("Explorador Veloz", "🏹", "Ritmo constante, agilidad y resistencia en ruta")
        }
        RpgAttribute.CON -> when (second) {
            RpgAttribute.WIS -> RpgClassInfo("Druida Guardián", "🌿", "Cuerpo sano, autocontrol y paz interior")
            RpgAttribute.STR -> RpgClassInfo("Titán de Hierro", "🛡️", "Resistencia inquebrantable ante cualquier reto")
            else -> RpgClassInfo("Centinela Firme", "🛡️", "Maestro del autocontrol, la salud y la constancia")
        }
        RpgAttribute.INT -> when (second) {
            RpgAttribute.WIS -> RpgClassInfo("Archimago Sabio", "🧙", "Conocimiento profundo unido a calma consciente")
            RpgAttribute.CHA -> RpgClassInfo("Estratega Arcano", "📜", "Intelecto brillante y orden magistral")
            else -> RpgClassInfo("Mago Erudito", "📖", "Cada página y estudio expande tu grimorio")
        }
        RpgAttribute.WIS -> when (second) {
            RpgAttribute.CON -> RpgClassInfo("Sabio del Templo", "🔮", "Claridad mental y cuidado diario del cuerpo")
            RpgAttribute.DEX -> RpgClassInfo("Monje Zen", "🧘", "Equilibrio entre respiración, calma y movimiento")
            else -> RpgClassInfo("Clérigo de la Calma", "🔮", "Cultivas la mente, el diario y la presencia")
        }
        RpgAttribute.CHA -> when (second) {
            RpgAttribute.INT -> RpgClassInfo("Bardo Estratega", "🎭", "Carisma, creatividad y organización brillante")
            RpgAttribute.STR -> RpgClassInfo("Paladín Líder", "👑", "Liderazgo cercano respaldado por acción")
            else -> RpgClassInfo("Bardo Inspirador", "👑", "Orden, vínculos y energía que transforma tu entorno")
        }
        RpgAttribute.AUTO -> RpgClassInfo("Aventurero", "🧭", "Forjando tu camino día a día")
    }
}

fun buildCharacterSheet(
    activeStats: Collection<HabitStats>,
    archivedStats: Collection<HabitStats> = emptyList(),
    journal: List<JournalEntry> = emptyList(),
    pauses: List<PauseSession> = emptyList(),
    capsules: List<TimeCapsule> = emptyList(),
    unlockedBadgesCount: Int = 0,
    today: Long,
): CharacterSheet {
    val allStats = (activeStats + archivedStats).sortedBy { it.progress.habit.id }
    val xpByAttr = RpgAttribute.PLAYABLE.associateWith { 0 }.toMutableMap()
    val contribByAttr = RpgAttribute.PLAYABLE.associateWith { mutableListOf<HabitXpContribution>() }
    val dailyCompletionsUsed = HashMap<Long, Int>()

    var habitXpTotal = 0
    var challengeXpTotal = 0

    for (st in allStats) {
        val habit = st.progress.habit
        val attr = habit.resolvedRpgAttribute()
        val completionXp = when (habit.goalType) {
            GoalType.WEEKLY -> st.successes * XP_WEEKLY_HABIT
            GoalType.MONTHLY -> st.successes * XP_MONTHLY_HABIT
            GoalType.MINIMUM, GoalType.MAXIMUM -> {
                val metDays = st.counts.entries
                    .filter { (d, c) -> d >= habit.createdAt && !st.vacations.paused(d) && habit.dayMet(d, c) }
                    .map { it.key }
                if (metDays.isNotEmpty()) {
                    var sum = 0
                    for (d in metDays) {
                        val used = dailyCompletionsUsed[d] ?: 0
                        dailyCompletionsUsed[d] = used + 1
                        sum += if (used < DAILY_FULL_XP_CAP) XP_DAILY_HABIT else XP_DAILY_OVER_CAP
                    }
                    sum
                } else {
                    st.successes * XP_DAILY_HABIT
                }
            }
        }
        val streakXp = when (habit.goalType) {
            GoalType.WEEKLY -> st.bestStreak.coerceAtMost(12) * 8
            GoalType.MONTHLY -> st.bestStreak.coerceAtMost(6) * 16
            GoalType.MINIMUM, GoalType.MAXIMUM -> st.bestStreak.coerceAtMost(30) * 3
        }
        val zeroBonus = if (habit.goalType == GoalType.MAXIMUM) st.reduction().zeros * XP_ZERO_BONUS else 0
        val challenge = st.challengeStatus(today)
        val chalXp = when {
            challenge == null -> 0
            challenge.won -> challenge.targetDays * 5
            !challenge.finished -> challenge.completedDays * 2
            else -> 0
        }
        val totalForHabit = completionXp + streakXp + zeroBonus + chalXp
        habitXpTotal += completionXp + streakXp + zeroBonus
        challengeXpTotal += chalXp
        xpByAttr[attr] = (xpByAttr[attr] ?: 0) + totalForHabit
        contribByAttr[attr]?.add(
            HabitXpContribution(
                habit = habit,
                attribute = attr,
                xp = totalForHabit,
                completions = st.successes,
                challengeCompleted = challenge?.won == true,
            ),
        )
    }

    val openedCapsules = capsules.count { it.openedAt != null }
    val wisBonus = journal.size * XP_JOURNAL + pauses.size * XP_PAUSE + openedCapsules * XP_CAPSULE
    xpByAttr[RpgAttribute.WIS] = (xpByAttr[RpgAttribute.WIS] ?: 0) + wisBonus

    val badgeXp = unlockedBadgesCount * XP_BADGE
    val totalXp = xpByAttr.values.sum() + badgeXp
    val level = levelForXp(totalXp)

    val activeCountByAttr = activeStats.groupingBy { it.progress.habit.resolvedRpgAttribute() }.eachCount()

    val attributes = RpgAttribute.PLAYABLE.associateWith { attr ->
        val axp = xpByAttr[attr] ?: 0
        val score = abilityScoreForXp(axp)
        AttributeSheet(
            attribute = attr,
            xp = axp,
            score = score,
            modifier = abilityModifier(score),
            currentScoreXp = xpForAbilityScore(score),
            nextScoreXp = xpForAbilityScore(score + 1),
            habitCount = activeCountByAttr[attr] ?: 0,
            contributions = contribByAttr[attr].orEmpty().sortedByDescending { it.xp },
        )
    }

    // Build active quests: habit challenges + daily guild quests
    val quests = buildList {
        for (st in activeStats) {
            val habit = st.progress.habit
            val challenge = st.challengeStatus(today) ?: continue
            val attr = habit.resolvedRpgAttribute()
            val reward = challenge.targetDays * 5
            add(
                RpgQuest(
                    id = "challenge_${habit.id}",
                    title = "Reto: ${habit.name} (${challenge.targetDays}d)",
                    subtitle = if (challenge.won) "¡Misión completada! +$reward XP en ${attr.label}"
                    else "${challenge.completedDays} de ${challenge.targetDays} días · Quedan ${challenge.remainingDays}d",
                    emoji = habit.emoji,
                    attribute = attr,
                    xpReward = reward,
                    current = challenge.completedDays,
                    target = challenge.targetDays,
                    completed = challenge.won,
                    isChallenge = true,
                ),
            )
        }

        val scheduledToday = activeStats.filter {
            val h = it.progress.habit
            h.isScheduledOn(today) && !h.isPausedOn(today)
        }
        val doneToday = scheduledToday.count { it.progress.doneToday }
        if (scheduledToday.isNotEmpty()) {
            val dailyPotential = minOf(scheduledToday.size, DAILY_FULL_XP_CAP) * XP_DAILY_HABIT +
                (scheduledToday.size - DAILY_FULL_XP_CAP).coerceAtLeast(0) * XP_DAILY_OVER_CAP
            add(
                RpgQuest(
                    id = "daily_all",
                    title = "Jornada impecable",
                    subtitle = if (doneToday >= scheduledToday.size) "¡Todos los hábitos de hoy cumplidos!"
                    else "Completa tus hábitos programados hoy ($doneToday/${scheduledToday.size})",
                    emoji = "⚔️",
                    attribute = RpgAttribute.CON,
                    xpReward = dailyPotential,
                    current = doneToday,
                    target = scheduledToday.size,
                    completed = doneToday >= scheduledToday.size,
                ),
            )
        }
        val wroteToday = journal.any { it.day == today }
        add(
            RpgQuest(
                id = "daily_journal",
                title = "Crónica del aventurero",
                subtitle = if (wroteToday) "Diario registrado hoy (+$XP_JOURNAL XP en Sabiduría)" else "Registra tu ánimo o nota en el Diario hoy",
                emoji = "📜",
                attribute = RpgAttribute.WIS,
                xpReward = XP_JOURNAL,
                current = if (wroteToday) 1 else 0,
                target = 1,
                completed = wroteToday,
            ),
        )
        val pausedToday = pauses.any { it.day == today }
        add(
            RpgQuest(
                id = "daily_pause",
                title = "Respiro del sabio",
                subtitle = if (pausedToday) "Pausa consciente completada hoy (+$XP_PAUSE XP)" else "Usa «Necesito un momento» para entrenar tu calma",
                emoji = "🔮",
                attribute = RpgAttribute.WIS,
                xpReward = XP_PAUSE,
                current = if (pausedToday) 1 else 0,
                target = 1,
                completed = pausedToday,
            ),
        )
    }

    return CharacterSheet(
        level = level,
        totalXp = totalXp,
        levelStartXp = xpForLevel(level),
        nextLevelXp = xpForLevel(level + 1),
        proficiencyBonus = proficiencyBonusForLevel(level),
        rpgClass = deriveRpgClass(xpByAttr, totalXp),
        attributes = attributes,
        quests = quests,
        habitXp = habitXpTotal,
        challengeXp = challengeXpTotal,
        journalAndPauseXp = wisBonus,
        badgeXp = badgeXp,
    )
}

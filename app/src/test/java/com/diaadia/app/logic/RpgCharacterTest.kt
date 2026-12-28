package com.diaadia.app.logic

import com.diaadia.app.data.Entry
import com.diaadia.app.data.GoalType
import com.diaadia.app.data.Habit
import com.diaadia.app.data.JournalEntry
import com.diaadia.app.data.Mood
import com.diaadia.app.data.PauseSession
import com.diaadia.app.data.RpgAttribute
import com.diaadia.app.data.TrackingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RpgCharacterTest {

    private fun simulateDailyHabits(
        habitCount: Int,
        days: Int,
        hitEveryN: Pair<Int, Int>, // e.g. 4 to 5 = 80% consistency
        journalEveryDays: Int = 0,
        pauseEveryDays: Int = 0,
        badges: Int = 0,
        attributes: List<RpgAttribute> = listOf(RpgAttribute.STR, RpgAttribute.DEX, RpgAttribute.CON, RpgAttribute.INT, RpgAttribute.WIS, RpgAttribute.CHA),
    ): CharacterSheet {
        val start = 10_000L
        val today = start + days - 1
        val habits = (1..habitCount).map { i ->
            Habit(
                id = i.toLong(),
                name = "Hábito $i",
                emoji = "✅",
                color = 0,
                target = 1,
                createdAt = start,
                rpgAttribute = attributes[(i - 1) % attributes.size],
            )
        }
        val stats = habits.map { h ->
            val entries = (0 until days).mapNotNull { offset ->
                if (offset % hitEveryN.second < hitEveryN.first) Entry(h.id, start + offset, 1) else null
            }
            computeStats(h, entries, today)
        }
        val journal = if (journalEveryDays > 0) {
            (0 until days step journalEveryDays).map { offset -> JournalEntry(start + offset, Mood.GOOD, "Nota") }
        } else emptyList()
        val pauses = if (pauseEveryDays > 0) {
            (0 until days step pauseEveryDays).mapIndexed { idx, offset -> PauseSession(idx.toLong() + 1, start + offset, Mood.LOW, Mood.GOOD) }
        } else emptyList()
        val computedBadges = if (badges >= 0) badges else computeBadges(stats, journal.size, pauses.size).count { it.unlocked }
        return buildCharacterSheet(
            activeStats = stats,
            journal = journal,
            pauses = pauses,
            unlockedBadgesCount = computedBadges,
            today = today,
        )
    }

    @Test fun autoInferenceMapsHabitsToCorrectDndAttributes() {
        val today = 200L
        assertEquals(RpgAttribute.STR, Habit(name = "Entrenar", emoji = "🏋️", color = 0, createdAt = today, trackingMode = TrackingMode.STRENGTH).resolvedRpgAttribute())
        assertEquals(RpgAttribute.DEX, Habit(name = "Correr", emoji = "🏃", color = 0, createdAt = today, trackingMode = TrackingMode.CARDIO).resolvedRpgAttribute())
        assertEquals(RpgAttribute.INT, Habit(name = "Leer novela", emoji = "📖", color = 0, createdAt = today, trackingMode = TrackingMode.READING).resolvedRpgAttribute())
        assertEquals(RpgAttribute.CON, Habit(name = "Cerveza", emoji = "🍺", color = 0, goalType = GoalType.MAXIMUM, createdAt = today).resolvedRpgAttribute())
        assertEquals(RpgAttribute.WIS, Habit(name = "Meditar 10m", emoji = "🧘", color = 0, createdAt = today).resolvedRpgAttribute())
        assertEquals(RpgAttribute.CHA, Habit(name = "Ordenar hogar", emoji = "🏡", color = 0, createdAt = today).resolvedRpgAttribute())
        // Explicit override always wins
        assertEquals(RpgAttribute.CHA, Habit(name = "Correr", emoji = "🏃", color = 0, createdAt = today, trackingMode = TrackingMode.CARDIO, rpgAttribute = RpgAttribute.CHA).resolvedRpgAttribute())
    }

    @Test fun abilityScoresModifiersAndLevelScaleMonotonically() {
        assertEquals(10, abilityScoreForXp(0))
        assertEquals(0, abilityModifier(10))
        assertEquals(11, abilityScoreForXp(90))
        assertEquals(12, abilityScoreForXp(270))
        assertEquals(1, abilityModifier(12))
        assertEquals(14, abilityScoreForXp(900))
        assertEquals(2, abilityModifier(14))
        assertEquals(20, abilityScoreForXp(4950))
        assertEquals(5, abilityModifier(20))

        assertEquals(0, xpForLevel(1))
        assertEquals(150, xpForLevel(2))
        assertEquals(450, xpForLevel(3))
        assertEquals(900, xpForLevel(4))
        assertEquals(28_500, xpForLevel(20))
        assertEquals(1, levelForXp(0))
        assertEquals(2, levelForXp(150))
        assertEquals(2, proficiencyBonusForLevel(1))
        assertEquals(3, proficiencyBonusForLevel(5))
        assertEquals(6, proficiencyBonusForLevel(17))
    }

    @Test fun standardUserProgressionFollowsSlowDndPacingFromDay1To2Years() {
        // 4 daily habits at 80% consistency + journal every 2 days + pause every 4 days
        val day1 = simulateDailyHabits(4, days = 1, hitEveryN = 4 to 5, journalEveryDays = 2, pauseEveryDays = 4, badges = -1)
        val week1 = simulateDailyHabits(4, days = 7, hitEveryN = 4 to 5, journalEveryDays = 2, pauseEveryDays = 4, badges = -1)
        val month1 = simulateDailyHabits(4, days = 30, hitEveryN = 4 to 5, journalEveryDays = 2, pauseEveryDays = 4, badges = -1)
        val month3 = simulateDailyHabits(4, days = 90, hitEveryN = 4 to 5, journalEveryDays = 2, pauseEveryDays = 4, badges = -1)
        val month6 = simulateDailyHabits(4, days = 180, hitEveryN = 4 to 5, journalEveryDays = 2, pauseEveryDays = 4, badges = -1)
        val year1 = simulateDailyHabits(4, days = 365, hitEveryN = 4 to 5, journalEveryDays = 2, pauseEveryDays = 4, badges = -1)
        val year2 = simulateDailyHabits(4, days = 730, hitEveryN = 4 to 5, journalEveryDays = 2, pauseEveryDays = 4, badges = -1)

        // Day 1: still Level 1, hasn't exploded
        assertEquals("Day 1 should stay Level 1 (was ${day1.level}, ${day1.totalXp} XP)", 1, day1.level)
        // 1 week: Level 2 (never jumping to Lvl 4+)
        assertTrue("Week 1 should be Lvl 2..3 (was ${week1.level}, ${week1.totalXp} XP)", week1.level in 2..3)
        assertTrue("Week 1 top attribute must not exceed 11 (was ${week1.orderedAttributes.maxOf { it.score }})",
            week1.orderedAttributes.maxOf { it.score } <= 11)
        // 1 month: Level 3..5, top attribute 11..13
        assertTrue("Month 1 should be Lvl 3..5 (was ${month1.level}, ${month1.totalXp} XP)", month1.level in 3..5)
        assertTrue("Month 1 top attribute should be 11..13", month1.orderedAttributes.maxOf { it.score } in 11..13)
        // 3 months: Level 6..8
        assertTrue("Month 3 should be Lvl 6..8 (was ${month3.level}, ${month3.totalXp} XP)", month3.level in 6..8)
        // 6 months: Level 9..11
        assertTrue("Month 6 should be Lvl 9..11 (was ${month6.level}, ${month6.totalXp} XP)", month6.level in 9..11)
        // 1 year: Level 13..16, top attribute 16..19
        assertTrue("Year 1 should be Lvl 13..16 (was ${year1.level}, ${year1.totalXp} XP)", year1.level in 13..16)
        assertTrue("Year 1 top attribute should be 16..19 (was ${year1.orderedAttributes.maxOf { it.score }})",
            year1.orderedAttributes.maxOf { it.score } in 16..19)
        // 2 years: reaches veteran / legendary tier Lvl 18..22
        assertTrue("Year 2 should be Lvl 18..22 (was ${year2.level}, ${year2.totalXp} XP)", year2.level in 18..22)
    }

    @Test fun casualAndHardcoreUsersStayWithinFairProgressionBounds() {
        // Casual: 2 habits, 60% consistency
        val casualWeek = simulateDailyHabits(2, days = 7, hitEveryN = 3 to 5, badges = -1)
        val casualMonth = simulateDailyHabits(2, days = 30, hitEveryN = 3 to 5, badges = -1)
        assertTrue("Casual week 1 should be Lvl 1..2 (was ${casualWeek.level})", casualWeek.level in 1..2)
        assertTrue("Casual month 1 should be Lvl 2..4 (was ${casualMonth.level})", casualMonth.level in 2..4)

        // Hardcore: 6 habits, 100% consistency, journal + pause daily
        val hardcoreWeek = simulateDailyHabits(6, days = 7, hitEveryN = 1 to 1, journalEveryDays = 1, pauseEveryDays = 1, badges = -1)
        val hardcoreMonth = simulateDailyHabits(6, days = 30, hitEveryN = 1 to 1, journalEveryDays = 1, pauseEveryDays = 1, badges = -1)
        assertTrue("Even hardcore week 1 must stay <= Lvl 4 (was ${hardcoreWeek.level}, ${hardcoreWeek.totalXp} XP)",
            hardcoreWeek.level <= 4)
        assertTrue("Hardcore month 1 must stay <= Lvl 7 (was ${hardcoreMonth.level}, ${hardcoreMonth.totalXp} XP)",
            hardcoreMonth.level <= 7)
    }

    @Test fun antiSpamCapPreventsExploiting20TrivialHabitsInFirstWeek() {
        val spamDay1 = simulateDailyHabits(20, days = 1, hitEveryN = 1 to 1, badges = 0)
        // 6 full * 10 + 14 over-cap * 3 + 20 * 3 streak = 60 + 42 + 60 = 162 XP -> Level 2 max, not Level 5!
        assertTrue("20 habits on Day 1 must stay <= Lvl 2 (was ${spamDay1.level}, ${spamDay1.totalXp} XP)", spamDay1.level <= 2)

        val spamWeek1 = simulateDailyHabits(20, days = 7, hitEveryN = 1 to 1, badges = 0)
        // Without cap: 20 * 7 * 10 = 1400 + streaks = 1820 XP (Lvl 5+). With cap: 7 * (60+42) + 420 = 1134 XP (Lvl 4 max)
        val normalSix = simulateDailyHabits(6, days = 7, hitEveryN = 1 to 1, badges = 0)
        assertTrue("Spamming 3.3x habits should yield far less than 3.3x XP",
            spamWeek1.totalXp < normalSix.totalXp * 2.2)
    }

    @Test fun weeklyStrengthAndDailyConstitutionStayBalancedOver90Days() {
        val start = 10_000L
        val days = 90
        val today = start + days - 1
        val gym = Habit(
            id = 1, name = "Fuerza", emoji = "🏋️", color = 0, target = 3,
            goalType = GoalType.WEEKLY, createdAt = start, trackingMode = TrackingMode.STRENGTH,
        )
        val water = Habit(
            id = 2, name = "Agua", emoji = "💧", color = 0, target = 8,
            goalType = GoalType.MINIMUM, createdAt = start, rpgAttribute = RpgAttribute.CON,
        )
        // Gym 3 days/week (Mon, Wed, Fri) for 90 days; Water 80% of days for 90 days
        val gymEntries = (0 until days).mapNotNull { offset ->
            val dow = java.time.LocalDate.ofEpochDay(start + offset).dayOfWeek.value
            if (dow in listOf(1, 3, 5)) Entry(1, start + offset, 1) else null
        }
        val waterEntries = (0 until days).mapNotNull { offset ->
            if (offset % 5 != 0) Entry(2, start + offset, 8) else null
        }
        val sheet = buildCharacterSheet(
            activeStats = listOf(computeStats(gym, gymEntries, today), computeStats(water, waterEntries, today)),
            today = today,
        )
        val strScore = sheet.attributes.getValue(RpgAttribute.STR).score
        val conScore = sheet.attributes.getValue(RpgAttribute.CON).score
        assertTrue("Weekly STR ($strScore) and Daily CON ($conScore) should stay within 2 ability points",
            abs(strScore - conScore) <= 2)
    }

    @Test fun reductionAndMindfulnessProfileDerivesGuardianClassAndFairXp() {
        val start = 10_000L
        val days = 30
        val today = start + days - 1
        val alcohol = Habit(id = 1, name = "Alcohol", emoji = "🍺", color = 0, target = 2, goalType = GoalType.MAXIMUM, createdAt = start)
        val entries = (0 until days).map { offset ->
            // 20 zero days, 10 at limit 1
            Entry(1, start + offset, if (offset % 3 == 0) 1 else 0)
        }
        val journal = (0 until days step 2).map { JournalEntry(start + it, Mood.GOOD, "Bien") }
        val pauses = (0 until days step 3).mapIndexed { idx, o -> PauseSession(idx.toLong() + 1, start + o, Mood.LOW, Mood.GOOD) }

        val sheet = buildCharacterSheet(
            activeStats = listOf(computeStats(alcohol, entries, today)),
            journal = journal,
            pauses = pauses,
            today = today,
        )
        assertTrue(sheet.attributes.getValue(RpgAttribute.CON).score >= 12)
        assertTrue(sheet.attributes.getValue(RpgAttribute.WIS).score >= 11)
        assertEquals("Druida Guardián", sheet.rpgClass.title)
    }

    @Test fun challengeRewardsScaleWithLengthAndExcludeFailedChallenges() {
        val today = 200L
        val shortWon = Habit(1, "Reto 7d", "⚔️", 0, target = 1, createdAt = today - 6, challengeDays = 7, challengeStart = today - 6, rpgAttribute = RpgAttribute.STR)
        val longWon = Habit(2, "Reto 30d", "⚔️", 0, target = 1, createdAt = today - 29, challengeDays = 30, challengeStart = today - 29, rpgAttribute = RpgAttribute.STR)
        val failed = Habit(3, "Reto fallido", "⚔️", 0, target = 1, createdAt = today - 10, challengeDays = 7, challengeStart = today - 10, rpgAttribute = RpgAttribute.STR)

        val shortSheet = buildCharacterSheet(listOf(computeStats(shortWon, (0..6).map { Entry(1, today - it, 1) }, today)), today = today)
        val longSheet = buildCharacterSheet(listOf(computeStats(longWon, (0..29).map { Entry(2, today - it, 1) }, today)), today = today)
        val failedSheet = buildCharacterSheet(listOf(computeStats(failed, listOf(Entry(3, today - 10, 1)), today)), today = today)

        assertEquals(35, shortSheet.challengeXp)
        assertEquals(150, longSheet.challengeXp)
        assertEquals(0, failedSheet.challengeXp)
        assertTrue(longSheet.challengeXp > shortSheet.challengeXp)
    }

    @Test fun xpAccountingAndProgressBoundsAlwaysHold() {
        val today = 200L
        val strengthHabit = Habit(
            id = 1, name = "Fuerza", emoji = "🏋️", color = 0, target = 1,
            createdAt = today - 6, trackingMode = TrackingMode.STRENGTH,
            challengeDays = 7, challengeStart = today - 6,
        )
        val entries = (0..6).map { offset -> Entry(1, today - offset, 1) }
        val stats = listOf(computeStats(strengthHabit, entries, today))
        val journal = listOf(JournalEntry(today, Mood.GOOD, "Gran día"), JournalEntry(today - 1, Mood.GREAT, "Genial"))
        val pauses = listOf(PauseSession(1, today, Mood.LOW, Mood.GOOD))

        val sheet = buildCharacterSheet(
            activeStats = stats,
            journal = journal,
            pauses = pauses,
            unlockedBadgesCount = 2,
            today = today,
        )

        // Exact math:
        // STR = 7*10 (70) + 7*3 (21) + 7*5 challenge (35) = 126 XP -> Score 11 (+0)
        // WIS = 2*8 (16) + 1*10 (10) = 26 XP -> Score 10 (+0)
        // Badges = 2*25 = 50 XP
        // Total = 126 + 26 + 50 = 202 XP -> Level 2
        assertEquals(126, sheet.attributes.getValue(RpgAttribute.STR).xp)
        assertEquals(11, sheet.attributes.getValue(RpgAttribute.STR).score)
        assertEquals(26, sheet.attributes.getValue(RpgAttribute.WIS).xp)
        assertEquals(50, sheet.badgeXp)
        assertEquals(202, sheet.totalXp)
        assertEquals(2, sheet.level)

        // Exact accounting invariants
        assertEquals(sheet.totalXp, sheet.habitXp + sheet.challengeXp + sheet.journalAndPauseXp + sheet.badgeXp)
        assertEquals(sheet.totalXp, sheet.orderedAttributes.sumOf { it.xp } + sheet.badgeXp)

        // Bounds check (0 XP and huge XP)
        val empty = buildCharacterSheet(emptyList(), today = today)
        assertTrue(empty.levelProgress in 0f..1f)
        empty.orderedAttributes.forEach { assertTrue(it.progressToNext in 0f..1f) }
        assertEquals(24, abilityScoreForXp(1_000_000))
        assertEquals(99, levelForXp(10_000_000))
    }
}

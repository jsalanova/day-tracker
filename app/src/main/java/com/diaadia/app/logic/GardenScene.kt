package com.diaadia.app.logic

enum class GardenBloom(
    val emoji: String,
    val title: String,
    val unlockHint: String,
) {
    SAKURA_TREE("🌸", "Cerezo en flor", "Cumple tu primer objetivo"),
    LOTUS_BLOOMS("🪷", "Lotos en el estanque", "Acumula 10 objetivos cumplidos"),
    GOLDEN_KOI("🐟", "Koi dorado", "Consigue una racha de 3 metas seguidas"),
    GLOWING_LANTERN("🏮", "Linterna Tōrō encendida", "Registra contexto, diario o una pausa"),
    FLOATING_LANTERN("✨", "Farolillo en el agua", "Completa una pausa o 14 días de diario"),
    RED_BRIDGE("🌉", "Puente japonés", "Desbloquea un logro de Desafíos"),
    GARDEN_BUTTERFLIES("🦋", "Mariposas del jardín", "Lleva una planta a la etapa 5 o superior"),
}

data class JapaneseGardenState(
    val blooms: Set<GardenBloom>,
    val koiCount: Int,
    val lotusCount: Int,
    val sakuraRichness: Float, // 0.25f (buds) .. 1f (full bloom + falling petals)
    val unlockedBadges: Int,
    val totalBadges: Int,
)

fun buildJapaneseGardenState(badges: List<Badge>, totalGardenPoints: Int): JapaneseGardenState {
    val byId = badges.associateBy { it.id }
    fun unlocked(id: String) = byId[id]?.unlocked == true

    val blooms = buildSet {
        if (unlocked("first_goal") || totalGardenPoints >= 1) add(GardenBloom.SAKURA_TREE)
        if (unlocked("ten_goals") || totalGardenPoints >= 10) add(GardenBloom.LOTUS_BLOOMS)
        if (unlocked("streak_3") || unlocked("streak_7") || unlocked("streak_21") || unlocked("streak_30")) {
            add(GardenBloom.GOLDEN_KOI)
        }
        if (unlocked("journal_3") || unlocked("context_5") || unlocked("pause_1")) {
            add(GardenBloom.GLOWING_LANTERN)
        }
        if (unlocked("pause_1") || unlocked("journal_14")) {
            add(GardenBloom.FLOATING_LANTERN)
        }
        if (unlocked("variety_3") || unlocked("active_20") || unlocked("comeback")) {
            add(GardenBloom.RED_BRIDGE)
        }
        if (unlocked("first_sprout") || unlocked("living_garden") || unlocked("first_flower")) {
            add(GardenBloom.GARDEN_BUTTERFLIES)
        }
    }

    val koiCount = when {
        unlocked("streak_21") -> 4
        GardenBloom.GOLDEN_KOI in blooms -> 3
        else -> 2
    }
    val lotusCount = when {
        unlocked("hundred_goals") -> 5
        unlocked("fifty_goals") -> 4
        GardenBloom.LOTUS_BLOOMS in blooms -> 3
        GardenBloom.SAKURA_TREE in blooms -> 2
        else -> 1
    }
    val sakuraRichness = when {
        unlocked("fifty_goals") -> 1f
        unlocked("ten_goals") -> 0.8f
        GardenBloom.SAKURA_TREE in blooms -> 0.55f
        else -> 0.25f
    }

    return JapaneseGardenState(
        blooms = blooms,
        koiCount = koiCount,
        lotusCount = lotusCount,
        sakuraRichness = sakuraRichness,
        unlockedBadges = badges.count { it.unlocked },
        totalBadges = badges.size,
    )
}

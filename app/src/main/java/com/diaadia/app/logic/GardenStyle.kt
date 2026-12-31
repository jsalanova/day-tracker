package com.diaadia.app.logic

import com.diaadia.app.data.RpgAttribute

enum class PlantSpecies(val label: String, val requiredPoints: Int) {
    CLASSIC("Margarita", 0),
    TULIP("Tulipán", 5),
    SUNFLOWER("Girasol", 15),
    CACTUS("Cactus floral", 30),
    SAKURA("Cerezo", 50),
}

enum class HabitPlantSpecies(val label: String, val emoji: String) {
    AUTO("Auto (D&D)", "🎲"),
    CLASSIC("Arbusto clásico", "🌿"),
    BONSAI("Bonsái", "🌲"),
    BAMBOO("Bambú", "🎋"),
    CAMELLIA("Camelia", "🌺"),
    SAKURA("Cerezo mini", "🌸"),
    LAVENDER("Lavanda zen", "💜"),
    SUNFLOWER("Girasol", "🌻");

    fun resolve(attr: RpgAttribute): HabitPlantSpecies {
        if (this != AUTO) return this
        return when (attr) {
            RpgAttribute.STR -> BONSAI
            RpgAttribute.DEX -> BAMBOO
            RpgAttribute.CON -> CAMELLIA
            RpgAttribute.INT -> SAKURA
            RpgAttribute.WIS -> LAVENDER
            RpgAttribute.CHA -> SUNFLOWER
            RpgAttribute.AUTO -> CLASSIC
        }
    }
}

enum class PotStyle(val label: String, val requiredPoints: Int) {
    ACCENT("Color del hábito", 0),
    TERRACOTTA("Terracota", 0),
    CERAMIC("Cerámica", 10),
    BAMBOO("Bambú", 25),
    GOLDEN("Dorada", 50),
}

enum class GardenDecor(val label: String, val requiredPoints: Int) {
    NONE("Sencilla", 0),
    PEBBLES("Piedritas", 5),
    FIREFLIES("Luciérnagas", 20),
    SPARKLES("Estrellitas", 35),
    RAINBOW("Arcoíris", 60),
}

enum class GardenBackdrop(val label: String, val requiredPoints: Int) {
    AUTO("Día soleado", 0),
    REAL_TIME("Hora real (auto)", 0),
    DAWN("Amanecer", 10),
    MEADOW("Pradera", 20),
    SUNSET("Atardecer", 35),
    NIGHT("Noche estrellada", 55);

    fun resolveForHour(hourOfDay: Int): GardenBackdrop {
        if (this != REAL_TIME) return this
        return when (hourOfDay) {
            in 6..8 -> DAWN
            in 9..17 -> AUTO
            in 18..20 -> SUNSET
            else -> NIGHT
        }
    }
}

enum class GardenSeason(val label: String, val requiredPoints: Int) {
    SPRING("Primavera · Sakura", 0),
    REAL_TIME("Estación real (auto)", 0),
    SUMMER("Verano vivo", 10),
    AUTUMN("Otoño · Momiji", 25),
    WINTER("Invierno · Nieve", 45);

    fun resolveForMonth(month1To12: Int): GardenSeason {
        if (this != REAL_TIME) return this
        return when (month1To12) {
            3, 4, 5 -> SPRING
            6, 7, 8 -> SUMMER
            9, 10, 11 -> AUTUMN
            else -> WINTER
        }
    }
}

enum class GardenCompanion(val label: String, val requiredPoints: Int) {
    NONE("Solo peces koi", 0),
    DUCKLINGS("Patitos", 15),
    CAT("Gato zen", 25),
    KITSUNE("Zorro Kitsune", 30),
    TURTLE("Tortuga", 35),
    CRANE("Grulla japonesa", 42),
    SPIRITS("Espíritus Kodama", 50),
}

enum class GardenStructure(val label: String, val requiredPoints: Int) {
    NONE("Naturaleza libre", 0),
    BAMBOO_FOUNTAIN("Fuente Shishi-odoshi", 12),
    TORII_GATE("Puerta Torii", 28),
    TEA_HOUSE("Casa de té", 45),
}

data class GardenStyle(
    val species: PlantSpecies = PlantSpecies.CLASSIC,
    val pot: PotStyle = PotStyle.ACCENT,
    val decor: GardenDecor = GardenDecor.NONE,
    val backdrop: GardenBackdrop = GardenBackdrop.AUTO,
    val season: GardenSeason = GardenSeason.SPRING,
    val companion: GardenCompanion = GardenCompanion.NONE,
    val structure: GardenStructure = GardenStructure.NONE,
    val syncMoodWeather: Boolean = true,
    val secondaryCompanion: GardenCompanion = GardenCompanion.NONE,
    val hiddenBlooms: Set<GardenBloom> = emptySet(),
    val showHeroInGarden: Boolean = true,
) {
    fun visibleBlooms(unlocked: Set<GardenBloom>): Set<GardenBloom> = unlocked - hiddenBlooms

    fun activeCompanions(unlockedBlooms: Set<GardenBloom>): Set<GardenCompanion> {
        val visible = visibleBlooms(unlockedBlooms)
        val out = linkedSetOf<GardenCompanion>()
        if (companion != GardenCompanion.NONE) out += companion
        if (secondaryCompanion != GardenCompanion.NONE && secondaryCompanion != companion) out += secondaryCompanion
        if (GardenCompanion.KITSUNE !in out && companion == GardenCompanion.NONE && GardenBloom.KITSUNE_SPIRIT in visible) {
            out += GardenCompanion.KITSUNE
        }
        return out
    }
}

fun Collection<HabitStats>.gardenTotalPoints(): Int =
    sumOf { it.plant().let { p -> p.points + p.lost } }

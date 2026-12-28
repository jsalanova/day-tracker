package com.diaadia.app.logic

enum class PlantSpecies(val label: String, val requiredPoints: Int) {
    CLASSIC("Margarita", 0),
    TULIP("Tulipán", 5),
    SUNFLOWER("Girasol", 15),
    CACTUS("Cactus floral", 30),
    SAKURA("Cerezo", 50),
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
    DAWN("Amanecer", 10),
    MEADOW("Pradera", 20),
    SUNSET("Atardecer", 35),
    NIGHT("Noche estrellada", 55),
}

enum class GardenSeason(val label: String, val requiredPoints: Int) {
    SPRING("Primavera · Sakura", 0),
    SUMMER("Verano vivo", 10),
    AUTUMN("Otoño · Momiji", 25),
    WINTER("Invierno · Nieve", 45),
}

enum class GardenCompanion(val label: String, val requiredPoints: Int) {
    NONE("Solo peces koi", 0),
    DUCKLINGS("Patitos", 15),
    CAT("Gato zen", 25),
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
)

fun Collection<HabitStats>.gardenTotalPoints(): Int =
    sumOf { it.plant().let { p -> p.points + p.lost } }

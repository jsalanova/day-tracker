package com.diaadia.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diaadia.app.R
import com.diaadia.app.data.Mood
import com.diaadia.app.logic.CreatureBehavior
import com.diaadia.app.logic.DailyGardenEvent
import com.diaadia.app.logic.FROG_PAD_0
import com.diaadia.app.logic.FROG_PAD_1
import com.diaadia.app.logic.GardenBackdrop
import com.diaadia.app.logic.GardenBloom
import com.diaadia.app.logic.GardenCareAction
import com.diaadia.app.logic.GardenCompanion
import com.diaadia.app.logic.GardenDecor
import com.diaadia.app.logic.GardenSeason
import com.diaadia.app.logic.GardenSoundEngine
import com.diaadia.app.logic.GardenStructure
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.HabitPlantSpecies
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.JapaneseGardenState
import com.diaadia.app.logic.LiveButterflyAgent
import com.diaadia.app.logic.LiveDragonflyState
import com.diaadia.app.logic.LiveFrogState
import com.diaadia.app.logic.LiveKoiAgent
import com.diaadia.app.logic.LiveSparrowState
import com.diaadia.app.logic.LivingKitsuneState
import com.diaadia.app.logic.Plant
import com.diaadia.app.logic.PlantSpecies
import com.diaadia.app.logic.PlantStage
import com.diaadia.app.logic.PotStyle
import com.diaadia.app.logic.SparrowMode
import com.diaadia.app.logic.createInitialButterflies
import com.diaadia.app.logic.createInitialKoiAgents
import com.diaadia.app.logic.dailyGardenEventForDay
import com.diaadia.app.logic.directKitsuneTo
import com.diaadia.app.logic.flutterSparrowToNextPerch
import com.diaadia.app.logic.gardenWindGust
import com.diaadia.app.logic.lunarPhaseForDay
import com.diaadia.app.logic.plant
import com.diaadia.app.logic.resolvedRpgAttribute
import com.diaadia.app.logic.stepButterflies
import com.diaadia.app.logic.stepDragonflyAgent
import com.diaadia.app.logic.stepFrogAgent
import com.diaadia.app.logic.stepKitsuneAgent
import com.diaadia.app.logic.stepKoiAgents
import com.diaadia.app.logic.stepSparrowAgent
import com.diaadia.app.logic.triggerFrogLeap
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private data class PlantSlot(
    val stats: HabitStats,
    val plant: Plant,
    val xFrac: Float,
    val yFrac: Float,
    val sizeFrac: Float,
)

private data class TapRipple(val xFrac: Float, val yFrac: Float, val createdAt: Long)

private class LiveGardenSim {
    var lastTimeSec: Float = -1f
    var kitsune: LivingKitsuneState = LivingKitsuneState()
    var frog: LiveFrogState = LiveFrogState()
    var koi: List<LiveKoiAgent> = createInitialKoiAgents(4)
    var butterflies: List<LiveButterflyAgent> = createInitialButterflies()
    var dragonfly: LiveDragonflyState = LiveDragonflyState()
    var sparrow: LiveSparrowState = LiveSparrowState()
}

@DrawableRes
internal fun plantStageDrawable(stage: PlantStage): Int = when (stage) {
    PlantStage.SEED, PlantStage.SPROUT -> R.drawable.garden_plant_1
    PlantStage.LEAVES, PlantStage.STEM -> R.drawable.garden_plant_2
    PlantStage.BUD, PlantStage.OPENING -> R.drawable.garden_plant_3
    PlantStage.FLOWER, PlantStage.TWINS -> R.drawable.garden_plant_4
    PlantStage.BOUQUET, PlantStage.MEADOW, PlantStage.BUTTERFLY -> R.drawable.garden_plant_5
    PlantStage.SWARM, PlantStage.GOLDEN, PlantStage.STARRY -> R.drawable.garden_plant_6
}

private fun plantStageScale(stage: PlantStage): Float = when (stage) {
    PlantStage.SEED -> 0.48f
    PlantStage.SPROUT -> 0.58f
    PlantStage.LEAVES -> 0.86f
    PlantStage.STEM -> 0.94f
    PlantStage.BUD -> 0.92f
    PlantStage.OPENING -> 0.98f
    PlantStage.FLOWER -> 0.98f
    PlantStage.TWINS -> 1.04f
    PlantStage.BOUQUET -> 1.02f
    PlantStage.MEADOW -> 1.08f
    PlantStage.BUTTERFLY -> 1.12f
    PlantStage.SWARM -> 1.12f
    PlantStage.GOLDEN -> 1.16f
    PlantStage.STARRY -> 1.20f
}

@DrawableRes
private fun gardenBackgroundRes(
    style: GardenStyle,
    nightMode: Boolean,
    effectiveBackdrop: GardenBackdrop = style.backdrop,
    effectiveSeason: GardenSeason = style.season.resolveForMonth(LocalDate.now().monthValue),
): Int = when {
    // Keep seasonal snow & autumn maples intact even at night/sunset (dynamic atmospheric overlay handles time of day!)
    effectiveSeason == GardenSeason.AUTUMN -> R.drawable.garden_bg_autumn
    effectiveSeason == GardenSeason.WINTER -> R.drawable.garden_bg_winter
    nightMode -> R.drawable.garden_bg_night
    effectiveBackdrop == GardenBackdrop.SUNSET -> R.drawable.garden_bg_sunset
    effectiveBackdrop == GardenBackdrop.DAWN -> R.drawable.garden_bg_dawn
    else -> R.drawable.garden_bg_day
}

private fun speciesPlantColorFilter(species: PlantSpecies, nightMode: Boolean, sunset: Boolean): ColorFilter? {
    val base = when (species) {
        PlantSpecies.CLASSIC -> floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        PlantSpecies.SUNFLOWER -> floatArrayOf(
            1.14f, 0.08f, 0f, 0f, 10f,
            0.06f, 1.08f, 0f, 0f, 6f,
            0f, 0f, 0.72f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        PlantSpecies.TULIP -> floatArrayOf(
            1.16f, 0f, 0f, 0f, 10f,
            0f, 0.92f, 0f, 0f, 0f,
            0f, 0f, 0.96f, 0f, 4f,
            0f, 0f, 0f, 1f, 0f,
        )
        PlantSpecies.CACTUS -> floatArrayOf(
            0.84f, 0f, 0f, 0f, 0f,
            0.05f, 1.10f, 0f, 0f, 6f,
            0f, 0.04f, 0.92f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        PlantSpecies.SAKURA -> floatArrayOf(
            1.08f, 0f, 0.06f, 0f, 8f,
            0f, 0.98f, 0.02f, 0f, 2f,
            0.04f, 0f, 1.08f, 0f, 8f,
            0f, 0f, 0f, 1f, 0f,
        )
    }
    if (nightMode) {
        base[0] *= 0.65f; base[6] *= 0.75f; base[12] *= 0.96f; base[14] += 16f
    } else if (sunset) {
        base[0] *= 1.08f; base[6] *= 0.95f; base[12] *= 0.82f; base[4] += 6f
    } else if (species == PlantSpecies.CLASSIC) {
        return null
    }
    return ColorFilter.colorMatrix(ColorMatrix(base))
}

private fun computeForegroundPlantSlots(items: List<Pair<HabitStats, Plant>>): List<PlantSlot> {
    if (items.isEmpty()) return emptyList()
    val presets: List<Triple<Float, Float, Float>> = when (items.size) {
        1 -> listOf(Triple(0.50f, 0.91f, 0.23f))
        2 -> listOf(Triple(0.24f, 0.88f, 0.22f), Triple(0.76f, 0.90f, 0.22f))
        3 -> listOf(Triple(0.19f, 0.88f, 0.21f), Triple(0.51f, 0.92f, 0.22f), Triple(0.83f, 0.91f, 0.21f))
        4 -> listOf(
            Triple(0.16f, 0.85f, 0.19f), Triple(0.39f, 0.92f, 0.21f),
            Triple(0.64f, 0.92f, 0.21f), Triple(0.85f, 0.87f, 0.19f),
        )
        5 -> listOf(
            Triple(0.14f, 0.84f, 0.18f), Triple(0.32f, 0.92f, 0.20f),
            Triple(0.52f, 0.86f, 0.19f), Triple(0.70f, 0.92f, 0.20f),
            Triple(0.86f, 0.85f, 0.18f),
        )
        6 -> listOf(
            Triple(0.13f, 0.83f, 0.18f), Triple(0.28f, 0.92f, 0.19f),
            Triple(0.45f, 0.85f, 0.18f), Triple(0.60f, 0.92f, 0.19f),
            Triple(0.75f, 0.85f, 0.18f), Triple(0.88f, 0.91f, 0.19f),
        )
        else -> {
            items.indices.map { i ->
                val x = 0.08f + (i.toFloat() / maxOf(1, items.size - 1)) * 0.84f
                val y = if (i % 2 == 0) 0.85f else 0.92f
                Triple(x, y, 0.19f)
            }
        }
    }
    return items.mapIndexed { idx, (st, pl) ->
        val (x, y, sf) = presets[idx]
        PlantSlot(st, pl, x, y, sf)
    }
}

@Composable
internal fun RealisticPlantPreview(
    stage: PlantStage,
    style: GardenStyle,
    modifier: Modifier = Modifier.size(78.dp),
    habitSpecies: HabitPlantSpecies = HabitPlantSpecies.CLASSIC,
    habitColor: Color = Color(0xFF2E7D6B),
) {
    val effectiveBackdrop = style.backdrop.resolveForHour(LocalTime.now().hour)
    val night = effectiveBackdrop == GardenBackdrop.NIGHT
    val sunset = effectiveBackdrop == GardenBackdrop.SUNSET
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val rawTint = when {
        night -> Color(0xFF1D294A)
        sunset -> Color(0xFFF3CFAF)
        style.season == GardenSeason.AUTUMN -> Color(0xFFF4E1C1)
        style.season == GardenSeason.WINTER -> Color(0xFFDFEBF4)
        effectiveBackdrop == GardenBackdrop.DAWN -> Color(0xFFF9DFD3)
        else -> Color(0xFFDFEFE5)
    }
    val bgTint = if (darkSurface && !night) {
        androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surfaceContainerHigh, rawTint, 0.22f)
    } else rawTint
    val filter = remember(style.species, night, sunset) { speciesPlantColorFilter(style.species, night, sunset) }
    Box(
        modifier.clip(RoundedCornerShape(18.dp)).background(bgTint),
        contentAlignment = Alignment.Center,
    ) {
        val resId = habitSpeciesDrawable(habitSpecies, stage)
        val useSpeciesFilter = habitSpecies == HabitPlantSpecies.CLASSIC || habitSpecies == HabitPlantSpecies.AUTO
        Image(
            painter = painterResource(resId),
            contentDescription = stage.label,
            contentScale = ContentScale.Fit,
            colorFilter = if (useSpeciesFilter) filter else null,
            modifier = Modifier.fillMaxSize().padding(6.dp),
        )
    }
}

@Composable
internal fun GhibliMiniPreview(
    style: GardenStyle,
    modifier: Modifier = Modifier.fillMaxWidth().height(152.dp),
) {
    val effectiveBackdrop = style.backdrop.resolveForHour(LocalTime.now().hour)
    val nightMode = effectiveBackdrop == GardenBackdrop.NIGHT
    val bgRes = gardenBackgroundRes(style, nightMode, effectiveBackdrop)
    fun companionDrawable(c: GardenCompanion): Int? = when (c) {
        GardenCompanion.CAT -> if (nightMode) R.drawable.garden_comp_cat else R.drawable.garden_comp_cat_awake
        GardenCompanion.KITSUNE -> if (nightMode) R.drawable.garden_comp_kitsune else R.drawable.garden_kitsune_sit
        GardenCompanion.TURTLE -> R.drawable.garden_comp_turtle
        GardenCompanion.CRANE -> R.drawable.garden_comp_crane
        GardenCompanion.SPIRITS -> R.drawable.garden_comp_kodama
        GardenCompanion.DUCKLINGS -> R.drawable.garden_comp_duck
        GardenCompanion.NONE -> null
    }
    val companionRes = companionDrawable(style.companion)
    val secondaryRes = if (style.secondaryCompanion != style.companion) companionDrawable(style.secondaryCompanion) else null
    val structureRes = when (style.structure) {
        GardenStructure.BAMBOO_FOUNTAIN -> R.drawable.garden_struct_fountain
        GardenStructure.TORII_GATE -> R.drawable.garden_struct_torii
        GardenStructure.TEA_HOUSE -> R.drawable.garden_struct_teahouse
        GardenStructure.NONE -> null
    }
    Box(modifier.clip(RoundedCornerShape(18.dp))) {
        Image(
            painter = painterResource(bgRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (structureRes != null) {
            Image(
                painter = painterResource(structureRes),
                contentDescription = style.structure.label,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 26.dp, bottom = 14.dp).size(56.dp),
            )
        }
        Image(
            painter = painterResource(R.drawable.garden_plant_5),
            contentDescription = null,
            colorFilter = speciesPlantColorFilter(style.species, nightMode, style.backdrop == GardenBackdrop.SUNSET),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(66.dp),
        )
        if (secondaryRes != null) {
            Image(
                painter = painterResource(secondaryRes),
                contentDescription = style.secondaryCompanion.label,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 10.dp).size(42.dp),
            )
        }
        if (companionRes != null) {
            Image(
                painter = painterResource(companionRes),
                contentDescription = style.companion.label,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 8.dp).size(48.dp),
            )
        }
        Surface(
            Modifier.align(Alignment.TopStart).padding(8.dp),
            shape = CircleShape,
            color = Color(0xAA1B2420),
        ) {
            Text(
                "${style.season.label} · ${style.backdrop.label}",
                Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
internal fun JapaneseGardenScene(
    stats: List<HabitStats>,
    gardenState: JapaneseGardenState,
    style: GardenStyle,
    selectedHabitId: Long?,
    onSelectHabit: (Long) -> Unit,
    todayMood: Mood? = null,
    vacationPaused: Boolean = false,
    allDoneToday: Boolean = false,
    wateringHabitId: Long? = null,
    wateringSeq: Int = 0,
    sealedCapsules: Int = 0,
    readyCapsules: Int = 0,
    onOpenCapsules: (() -> Unit)? = null,
    habitSpecies: Map<Long, HabitPlantSpecies> = emptyMap(),
    onQuickWater: ((Long) -> Unit)? = null,
    heroAvatar: String = "🧙",
    heroLevel: Int = 1,
    onOpenHero: (() -> Unit)? = null,
    onOpenZenMode: (() -> Unit)? = null,
    onSharePostcard: (() -> Unit)? = null,
    audioEnabled: Boolean = false,
    onToggleAudio: (() -> Unit)? = null,
    onCareInteraction: (() -> Unit)? = null,
    companionDisplayName: String = "Kitsune",
    careActionTrigger: Pair<GardenCareAction, Int>? = null,
    dailyEvent: DailyGardenEvent = dailyGardenEventForDay(LocalDate.now().toEpochDay()),
    dailyGiftAvailable: Boolean = false,
    onCollectDailyGift: (() -> Unit)? = null,
    fullscreenMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val todayDate = remember { LocalDate.now() }
    val lunarPhase = remember(todayDate) { lunarPhaseForDay(todayDate.toEpochDay()) }
    val effectiveSeason = style.season.resolveForMonth(todayDate.monthValue)
    val plants = remember(stats) { stats.map { it to it.plant() } }
    val slots = remember(plants) { computeForegroundPlantSlots(plants) }
    val effectiveBackdrop = style.backdrop.resolveForHour(LocalTime.now().hour)
    val nightMode = effectiveBackdrop == GardenBackdrop.NIGHT ||
        (effectiveBackdrop == GardenBackdrop.AUTO && plants.any { it.second.stage == PlantStage.STARRY })
    val sunsetMode = effectiveBackdrop == GardenBackdrop.SUNSET
    val dawnMode = effectiveBackdrop == GardenBackdrop.DAWN
    val zenRain = style.syncMoodWeather && (todayMood == Mood.LOW || todayMood == Mood.VERY_LOW)
    val radiantMood = style.syncMoodWeather && todayMood == Mood.GREAT

    val bgBitmap = ImageBitmap.imageResource(gardenBackgroundRes(style, nightMode, effectiveBackdrop, effectiveSeason))
    val koiBitmaps = listOf(
        ImageBitmap.imageResource(R.drawable.garden_koi_kohaku),
        ImageBitmap.imageResource(R.drawable.garden_koi_orange),
        ImageBitmap.imageResource(R.drawable.garden_koi_gold),
        ImageBitmap.imageResource(R.drawable.garden_koi_sanke),
    )
    val lotusPink = ImageBitmap.imageResource(R.drawable.garden_lotus_pink)
    val lotusGold = ImageBitmap.imageResource(R.drawable.garden_lotus_gold)
    val floatingLantern = ImageBitmap.imageResource(R.drawable.garden_floating_lantern)
    val butterflyBitmap = ImageBitmap.imageResource(R.drawable.garden_butterfly)
    val butterflyFlapBitmap = ImageBitmap.imageResource(R.drawable.garden_butterfly_flap)
    val dragonflyBitmap = ImageBitmap.imageResource(R.drawable.garden_dragonfly)
    val catBitmap = ImageBitmap.imageResource(R.drawable.garden_comp_cat)
    val catAwakeBitmap = ImageBitmap.imageResource(R.drawable.garden_comp_cat_awake)
    val turtleBitmap = ImageBitmap.imageResource(R.drawable.garden_comp_turtle)
    val craneBitmap = ImageBitmap.imageResource(R.drawable.garden_comp_crane)
    val kodamaBitmap = ImageBitmap.imageResource(R.drawable.garden_comp_kodama)
    val duckBitmap = ImageBitmap.imageResource(R.drawable.garden_comp_duck)
    val ducklingBitmap = ImageBitmap.imageResource(R.drawable.garden_comp_duckling)
    val fountainBitmap = ImageBitmap.imageResource(R.drawable.garden_struct_fountain)
    val toriiBitmap = ImageBitmap.imageResource(R.drawable.garden_struct_torii)
    val teahouseBitmap = ImageBitmap.imageResource(R.drawable.garden_struct_teahouse)
    val capsuleBoxBitmap = ImageBitmap.imageResource(R.drawable.garden_capsule_box)
    val kitsuneSprites = KitsuneSprites(
        walk = listOf(
            ImageBitmap.imageResource(R.drawable.garden_kitsune_walk_1),
            ImageBitmap.imageResource(R.drawable.garden_kitsune_walk_2),
            ImageBitmap.imageResource(R.drawable.garden_kitsune_walk_3),
            ImageBitmap.imageResource(R.drawable.garden_kitsune_walk_4),
        ),
        sit = ImageBitmap.imageResource(R.drawable.garden_kitsune_sit),
        sleep = ImageBitmap.imageResource(R.drawable.garden_comp_kitsune),
        jump = ImageBitmap.imageResource(R.drawable.garden_kitsune_jump),
    )
    val frogBitmap = ImageBitmap.imageResource(R.drawable.garden_prop_frog)
    val frogJumpBitmap = ImageBitmap.imageResource(R.drawable.garden_prop_frog_jump)
    val lilyPadBitmap = ImageBitmap.imageResource(R.drawable.garden_prop_lilypad)
    val furinBitmap = ImageBitmap.imageResource(R.drawable.garden_prop_furin)
    val cairnBitmap = ImageBitmap.imageResource(R.drawable.garden_prop_cairn)
    val sparrowSitBitmap = ImageBitmap.imageResource(R.drawable.garden_sparrow_sit)
    val sparrowFlyBitmap = ImageBitmap.imageResource(R.drawable.garden_sparrow_fly)
    val plantBitmaps = mapOf(
        R.drawable.garden_plant_1 to ImageBitmap.imageResource(R.drawable.garden_plant_1),
        R.drawable.garden_plant_2 to ImageBitmap.imageResource(R.drawable.garden_plant_2),
        R.drawable.garden_plant_3 to ImageBitmap.imageResource(R.drawable.garden_plant_3),
        R.drawable.garden_plant_4 to ImageBitmap.imageResource(R.drawable.garden_plant_4),
        R.drawable.garden_plant_5 to ImageBitmap.imageResource(R.drawable.garden_plant_5),
        R.drawable.garden_plant_6 to ImageBitmap.imageResource(R.drawable.garden_plant_6),
        R.drawable.garden_species_bonsai to ImageBitmap.imageResource(R.drawable.garden_species_bonsai),
        R.drawable.garden_species_bamboo to ImageBitmap.imageResource(R.drawable.garden_species_bamboo),
        R.drawable.garden_species_camellia to ImageBitmap.imageResource(R.drawable.garden_species_camellia),
        R.drawable.garden_species_sakura to ImageBitmap.imageResource(R.drawable.garden_species_sakura),
        R.drawable.garden_species_lavender to ImageBitmap.imageResource(R.drawable.garden_species_lavender),
        R.drawable.garden_species_sunflower to ImageBitmap.imageResource(R.drawable.garden_species_sunflower),
    )

    val surfaceFilter = remember(nightMode, sunsetMode) {
        when {
            nightMode -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.64f, 0f, 0f, 0f, 0f,
                        0f, 0.74f, 0f, 0f, 4f,
                        0f, 0f, 0.96f, 0f, 18f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
            sunsetMode -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        1.08f, 0f, 0f, 0f, 8f,
                        0f, 0.95f, 0f, 0f, 2f,
                        0f, 0f, 0.82f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
            else -> null
        }
    }

    val underwaterKoiFilter = remember(nightMode, sunsetMode, style.season) {
        when {
            nightMode -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.45f, 0.05f, 0.05f, 0f, 6f,
                        0.04f, 0.62f, 0.10f, 0f, 22f,
                        0.02f, 0.12f, 0.84f, 0f, 42f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
            sunsetMode -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.82f, 0.06f, 0.02f, 0f, 18f,
                        0.05f, 0.80f, 0.08f, 0f, 26f,
                        0.02f, 0.12f, 0.74f, 0f, 26f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
            else -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.72f, 0.08f, 0.04f, 0f, 12f,
                        0.04f, 0.86f, 0.10f, 0f, 34f,
                        0.02f, 0.14f, 0.86f, 0f, 38f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
    }

    val plantFilter = remember(style.species, nightMode, sunsetMode) {
        speciesPlantColorFilter(style.species, nightMode, sunsetMode)
    }

    val transition = rememberInfiniteTransition(label = "GhibliGarden")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(22_000, easing = LinearEasing), RepeatMode.Restart),
        label = "GardenLoop",
    )
    val sway by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3_800, easing = LinearEasing), RepeatMode.Reverse),
        label = "Breeze",
    )
    val animTimeSec by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3600f,
        animationSpec = infiniteRepeatable(tween(3_600_000, easing = LinearEasing), RepeatMode.Restart),
        label = "LivingClock",
    )

    // Interactive pond tap ripple + curious koi attraction
    var tapRipple by remember { mutableStateOf<TapRipple?>(null) }
    var rippleProgress by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(tapRipple) {
        if (tapRipple != null) {
            rippleProgress = 0f
            val steps = 40
            repeat(steps) {
                delay(28)
                rippleProgress = (it + 1).toFloat() / steps
            }
            tapRipple = null
        }
    }

    // Live watering droplet shower + golden sparkle burst over a watered plant!
    var waterAnimProgress by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(wateringHabitId, wateringSeq) {
        if (wateringHabitId != null && wateringSeq > 0) {
            waterAnimProgress = 0f
            val steps = 34
            repeat(steps) {
                delay(26)
                waterAnimProgress = (it + 1).toFloat() / steps
            }
            waterAnimProgress = 1f
        }
    }

    // Interactive animations: petal burst, koi feeding, frog hop, furin chime, lantern toggle, companion pet!
    var petalBurstSeq by remember { mutableStateOf(0) }
    var petalBurstProgress by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(petalBurstSeq) {
        if (petalBurstSeq > 0) {
            petalBurstProgress = 0f
            repeat(38) { delay(28); petalBurstProgress = (it + 1) / 38f }
            petalBurstProgress = 1f
        }
    }

    var feedTarget by remember { mutableStateOf<TapRipple?>(null) }
    var feedProgress by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(feedTarget) {
        if (feedTarget != null) {
            feedProgress = 0f
            repeat(60) { delay(35); feedProgress = (it + 1) / 60f }
            feedProgress = 1f
            feedTarget = null
        }
    }

    var furinSeq by remember { mutableStateOf(0) }
    var furinProgress by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(furinSeq) {
        if (furinSeq > 0) {
            furinProgress = 0f
            repeat(36) { delay(28); furinProgress = (it + 1) / 36f }
            furinProgress = 1f
        }
    }

    var companionReactSeq by remember { mutableStateOf(0) }
    var companionReactPos by remember { mutableStateOf(0.14f to 0.72f) }
    var companionReactProgress by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(companionReactSeq) {
        if (companionReactSeq > 0) {
            companionReactProgress = 0f
            repeat(32) { delay(28); companionReactProgress = (it + 1) / 32f }
            companionReactProgress = 1f
        }
    }

    var lanternManualLit by remember { mutableStateOf<Boolean?>(null) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    var toastSeq by remember { mutableStateOf(0) }
    LaunchedEffect(toastSeq) {
        if (toastSeq > 0) {
            delay(2600)
            toastMsg = null
        }
    }
    fun showGardenToast(msg: String) {
        toastMsg = msg
        toastSeq++
    }

    val visibleBlooms = remember(gardenState.blooms, style.hiddenBlooms) { style.visibleBlooms(gardenState.blooms) }
    val activeCompanions = remember(style.companion, style.secondaryCompanion, visibleBlooms) {
        style.activeCompanions(gardenState.blooms)
    }
    val showKitsune = GardenCompanion.KITSUNE in activeCompanions
    val showFrog = GardenBloom.POND_FROG in visibleBlooms
    val showFurin = GardenBloom.FURIN_CHIME in visibleBlooms
    val showCairn = GardenBloom.ZEN_CAIRN in visibleBlooms
    val maxStreak = remember(stats) { stats.maxOfOrNull { it.currentStreak } ?: 0 }

    // Zero-recomposition 60fps simulation holder updated directly inside Canvas draw phase!
    val sim = remember { LiveGardenSim() }

    // Programmatic Tamagotchi care button triggers (Feed Koi, Pet Companion, Breeze/Chime, Collect Daily Gift!)
    LaunchedEffect(careActionTrigger) {
        val action = careActionTrigger?.first ?: return@LaunchedEffect
        when (action) {
            GardenCareAction.FEED_KOI -> {
                val fx = 0.50f
                val fy = 0.62f
                feedTarget = TapRipple(fx, fy, System.currentTimeMillis())
                tapRipple = TapRipple(fx, fy, System.currentTimeMillis())
                GardenSoundEngine.playWaterSplash(scope)
                if (showKitsune) sim.kitsune = directKitsuneTo(sim.kitsune, fx, 0.785f)
                showGardenToast("🐟 ¡Los koi acuden a comer!")
            }
            GardenCareAction.PET_COMPANION -> {
                val pos = when {
                    showKitsune -> sim.kitsune.xFrac to (sim.kitsune.yFrac - 0.04f)
                    GardenCompanion.CAT in activeCompanions -> 0.21f to 0.72f
                    GardenCompanion.TURTLE in activeCompanions -> 0.79f to 0.71f
                    GardenCompanion.CRANE in activeCompanions -> 0.78f to 0.68f
                    GardenCompanion.SPIRITS in activeCompanions -> 0.68f to 0.49f
                    else -> 0.50f to 0.63f
                }
                companionReactPos = pos
                companionReactSeq++
                GardenSoundEngine.playPetChime(scope)
                if (showKitsune) {
                    sim.kitsune = sim.kitsune.copy(behavior = CreatureBehavior.HAPPY, happyTimerSec = 2.0f)
                }
                showGardenToast(companionPetMessage(companionDisplayName, maxStreak, allDoneToday))
            }
            GardenCareAction.BREEZE_CHIME -> {
                petalBurstSeq++
                if (showFurin) furinSeq++
                if (sim.sparrow.mode == SparrowMode.PERCHED) sim.sparrow = flutterSparrowToNextPerch(sim.sparrow)
                if (showKitsune && sim.kitsune.behavior == CreatureBehavior.IDLE) {
                    sim.kitsune = sim.kitsune.copy(behavior = CreatureBehavior.HAPPY, happyTimerSec = 1.15f)
                }
                GardenSoundEngine.playFurinChime(scope)
                showGardenToast("🍃 Brisa serena recorre tu santuario")
            }
            GardenCareAction.COLLECT_GIFT -> {
                companionReactPos = 0.24f to 0.73f
                companionReactSeq++
                GardenSoundEngine.playWateringSparkle(scope)
                if (showKitsune) sim.kitsune = directKitsuneTo(sim.kitsune, 0.26f, 0.78f)
                showGardenToast("${dailyEvent.emoji} ¡${dailyEvent.title} recogido! +12 vínculo")
            }
        }
    }

    // When a plant is watered, the Kitsune trots joyfully over to celebrate beside it!
    LaunchedEffect(wateringHabitId, wateringSeq) {
        if (wateringHabitId != null && wateringSeq > 0) {
            GardenSoundEngine.playWateringSparkle(scope)
            val wateredSlot = slots.firstOrNull { it.stats.progress.habit.id == wateringHabitId }
            if (wateredSlot != null && showKitsune) {
                sim.kitsune = directKitsuneTo(sim.kitsune, wateredSlot.xFrac, wateredSlot.yFrac)
            }
        }
    }

    val showCapsuleChest = sealedCapsules > 0 || readyCapsules > 0
    val scrollState = rememberScrollState()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (fullscreenMode) 0.dp else 28.dp),
        tonalElevation = if (fullscreenMode) 0.dp else 2.dp,
        shadowElevation = if (fullscreenMode) 0.dp else 3.dp,
    ) {
        BoxWithConstraints(
            if (fullscreenMode) Modifier.fillMaxSize()
            else Modifier.fillMaxWidth().aspectRatio(1f).heightIn(max = 440.dp),
        ) {
            val viewportWidth = maxWidth
            val sceneHeight = maxHeight
            val canvasWidth = if (!fullscreenMode && slots.size > 6) maxOf(viewportWidth, (slots.size * 70).dp) else viewportWidth
            val density = LocalDensity.current

            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (canvasWidth > viewportWidth) Modifier.horizontalScroll(scrollState) else Modifier),
            ) {
                Box(Modifier.width(canvasWidth).height(sceneHeight)) {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(slots, showCapsuleChest, showKitsune, showFrog, showFurin, activeCompanions, effectiveSeason, dailyGiftAvailable, companionDisplayName) {
                                detectTapGestures(
                                    onDoubleTap = { offset ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val xf = (offset.x / w).coerceIn(0.18f, 0.82f)
                                        val yf = (offset.y / h).coerceIn(0.52f, 0.72f)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        feedTarget = TapRipple(xf, yf, System.currentTimeMillis())
                                        tapRipple = TapRipple(xf, yf, System.currentTimeMillis())
                                        GardenSoundEngine.playWaterSplash(scope)
                                        onCareInteraction?.invoke()
                                        if (showKitsune) sim.kitsune = directKitsuneTo(sim.kitsune, xf, 0.785f)
                                        showGardenToast("🐟 ¡Los koi acuden a comer!")
                                    },
                                    onTap = { offset ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val xf = offset.x / w
                                        val yf = offset.y / h

                                        // 0. Daily Sanctuary Gift tap (glowing golden dewdrop on the left pond shore!)
                                        if (dailyGiftAvailable && onCollectDailyGift != null &&
                                            hypot(offset.x - 0.24f * w, offset.y - 0.73f * h) < 34.dp.toPx()
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onCollectDailyGift()
                                            companionReactPos = 0.24f to 0.73f
                                            companionReactSeq++
                                            GardenSoundEngine.playWateringSparkle(scope)
                                            if (showKitsune) sim.kitsune = directKitsuneTo(sim.kitsune, 0.26f, 0.78f)
                                            showGardenToast("${dailyEvent.emoji} ¡${dailyEvent.title} recogido! +12 vínculo")
                                            return@detectTapGestures
                                        }
                                        // 1. Time Capsule chest tap
                                        if (showCapsuleChest && onOpenCapsules != null &&
                                            hypot(offset.x - 0.65f * w, offset.y - 0.77f * h) < 34.dp.toPx()
                                        ) {
                                            onOpenCapsules()
                                            return@detectTapGestures
                                        }
                                        // 2. Pet living Kitsune (tracks its real walking position!) or any active companion
                                        val compPos: Pair<Float, Float>? = when {
                                            showKitsune -> sim.kitsune.xFrac to (sim.kitsune.yFrac - 0.04f)
                                            GardenCompanion.CAT in activeCompanions -> 0.21f to 0.72f
                                            GardenCompanion.TURTLE in activeCompanions -> 0.79f to 0.71f
                                            GardenCompanion.CRANE in activeCompanions -> 0.78f to 0.66f
                                            GardenCompanion.SPIRITS in activeCompanions -> 0.68f to 0.49f
                                            else -> null
                                        }
                                        if (compPos != null && hypot(offset.x - compPos.first * w, offset.y - compPos.second * h) < 44.dp.toPx()) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            companionReactPos = compPos
                                            companionReactSeq++
                                            GardenSoundEngine.playPetChime(scope)
                                            onCareInteraction?.invoke()
                                            if (showKitsune) {
                                                sim.kitsune = sim.kitsune.copy(behavior = CreatureBehavior.HAPPY, happyTimerSec = 2.0f)
                                            }
                                            showGardenToast(companionPetMessage(companionDisplayName, maxStreak, allDoneToday))
                                            return@detectTapGestures
                                        }
                                        // 3. Planted habits tap
                                        val hit = slots.minByOrNull { slot ->
                                            hypot(offset.x - slot.xFrac * w, offset.y - (slot.yFrac - 0.08f) * h)
                                        }
                                        if (hit != null && hypot(offset.x - hit.xFrac * w, offset.y - (hit.yFrac - 0.08f) * h) < 50.dp.toPx()) {
                                            onSelectHabit(hit.stats.progress.habit.id)
                                            return@detectTapGestures
                                        }
                                        // 4. Fūrin wind chime tap
                                        if (showFurin && hypot(offset.x - 0.255f * w, offset.y - 0.23f * h) < 36.dp.toPx()) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            furinSeq++
                                            GardenSoundEngine.playFurinChime(scope)
                                            onCareInteraction?.invoke()
                                            showGardenToast("🎐 Tin-lin~ brisa serena en el jardín")
                                            return@detectTapGestures
                                        }
                                        // 5. Sakura tree canopy tap -> petal / leaf / snow burst + Kitsune celebrates!
                                        if (xf < 0.46f && yf < 0.34f) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            petalBurstSeq++
                                            if (showKitsune && sim.kitsune.behavior == CreatureBehavior.IDLE) {
                                                sim.kitsune = sim.kitsune.copy(behavior = CreatureBehavior.HAPPY, happyTimerSec = 1.05f)
                                            }
                                            val burstMsg = when (effectiveSeason) {
                                                GardenSeason.AUTUMN -> "🍁 Hojas de arce bailan al viento"
                                                GardenSeason.WINTER -> "❄️ Copos suaves caen del árbol"
                                                else -> "🌸 Lluvia de pétalos de sakura"
                                            }
                                            showGardenToast(burstMsg)
                                            return@detectTapGestures
                                        }
                                        // 5b. Perched Suzume Sparrow tap -> chirps & flutters to another perch!
                                        if (sim.sparrow.mode == SparrowMode.PERCHED &&
                                            hypot(offset.x - sim.sparrow.x * w, offset.y - (sim.sparrow.y - 0.03f) * h) < 38.dp.toPx()
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            sim.sparrow = flutterSparrowToNextPerch(sim.sparrow)
                                            GardenSoundEngine.playPetChime(scope)
                                            onCareInteraction?.invoke()
                                            showGardenToast("🐦 ¡Pío! El gorrión revolotea por el jardín")
                                            return@detectTapGestures
                                        }
                                        // 6. Stone lantern Tōrō toggle
                                        if (hypot(offset.x - 0.785f * w, offset.y - 0.44f * h) < 36.dp.toPx()) {
                                            val currentlyLit = lanternManualLit ?: (GardenBloom.GLOWING_LANTERN in gardenState.blooms || nightMode)
                                            lanternManualLit = !currentlyLit
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showGardenToast(if (!currentlyLit) "🏮 Linterna Tōrō encendida" else "🏮 Linterna apagada")
                                            return@detectTapGestures
                                        }
                                        // 7. Pond Frog tap -> 3-phase crouch + parabolic leap + pad dip + Kitsune watches!
                                        val activeFrogPad = if (sim.frog.activePadIndex == 0) FROG_PAD_0 else FROG_PAD_1
                                        if (showFrog && hypot(offset.x - activeFrogPad.first * w, offset.y - activeFrogPad.second * h) < 40.dp.toPx()) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            sim.frog = triggerFrogLeap(sim.frog)
                                            if (showKitsune && sim.kitsune.behavior == CreatureBehavior.IDLE) {
                                                sim.kitsune = sim.kitsune.copy(facingRight = activeFrogPad.first >= sim.kitsune.xFrac)
                                            }
                                            GardenSoundEngine.playWaterSplash(scope)
                                            onCareInteraction?.invoke()
                                            showGardenToast("🐸 ¡Croac! La rana salta de nenúfar")
                                            return@detectTapGestures
                                        }
                                        // 8. Pond tap -> ripple + curious koi swim over + Kitsune glances toward splash!
                                        if (yf in 0.48f..0.75f && xf in 0.10f..0.90f) {
                                            tapRipple = TapRipple(xf, yf, System.currentTimeMillis())
                                            if (showKitsune && sim.kitsune.behavior == CreatureBehavior.IDLE) {
                                                sim.kitsune = sim.kitsune.copy(facingRight = xf >= sim.kitsune.xFrac)
                                            }
                                            GardenSoundEngine.playWaterSplash(scope)
                                        } else if (showKitsune && yf in 0.70f..0.86f && xf in 0.10f..0.90f) {
                                            // Tap grassy shore -> call Kitsune right over like a real Tamagotchi!
                                            sim.kitsune = directKitsuneTo(sim.kitsune, xf, yf + 0.03f)
                                            showGardenToast("🦊 Kitsune trota hacia ahí")
                                        }
                                    },
                                )
                            },
                    ) {
                        val w = size.width
                        val h = size.height
                        val simTimeSec = animTimeSec
                        val dt = if (sim.lastTimeSec < 0f) 0f else (simTimeSec - sim.lastTimeSec).coerceIn(0f, 0.1f)
                        sim.lastTimeSec = simTimeSec
                        val activeKoiTarget = feedTarget ?: tapRipple
                        val activeKoiProgress = if (feedTarget != null) feedProgress else rippleProgress
                        if (dt > 0f) {
                            val rng = (simTimeSec * 30f).toInt() * 31 + 17
                            sim.kitsune = stepKitsuneAgent(sim.kitsune, dt, nightMode, rng)
                            if (showFrog) {
                                sim.frog = stepFrogAgent(sim.frog, dt, rng + 7)
                            }
                            val koiAttract = if (activeKoiTarget != null && activeKoiProgress < 0.92f) {
                                activeKoiTarget.xFrac to activeKoiTarget.yFrac
                            } else null
                            val effectiveKoiCount = (gardenState.koiCount + if (dailyEvent == DailyGardenEvent.LUCKY_KOI) 1 else 0).coerceAtMost(6)
                            sim.koi = stepKoiAgents(sim.koi, effectiveKoiCount, dt, koiAttract, rng + 19)
                            val flowerSpots = slots.map { it.xFrac to it.yFrac }
                            sim.butterflies = stepButterflies(sim.butterflies, dt, flowerSpots, rng + 41)
                            sim.dragonfly = stepDragonflyAgent(sim.dragonfly, dt, rng + 67)
                            sim.sparrow = stepSparrowAgent(sim.sparrow, dt, nightMode, rng + 89)
                        }
                        val windGust = gardenWindGust(simTimeSec)

                        // 1. Hand-painted Studio Ghibli Seasonal Background (center-cropped so fullscreen never stretches!)
                        val bgW = bgBitmap.width.toFloat()
                        val bgH = bgBitmap.height.toFloat()
                        val dstAspect = w / h.coerceAtLeast(1f)
                        val srcAspect = bgW / bgH.coerceAtLeast(1f)
                        val (srcOffset, srcSize) = if (dstAspect < srcAspect) {
                            val cropW = (bgH * dstAspect).roundToInt().coerceIn(1, bgBitmap.width)
                            IntOffset((bgBitmap.width - cropW) / 2, 0) to IntSize(cropW, bgBitmap.height)
                        } else {
                            val cropH = (bgW / dstAspect).roundToInt().coerceIn(1, bgBitmap.height)
                            IntOffset(0, (bgBitmap.height - cropH) / 2) to IntSize(bgBitmap.width, cropH)
                        }
                        drawImage(
                            image = bgBitmap,
                            srcOffset = srcOffset,
                            srcSize = srcSize,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                        )

                        // 1b. Dynamic 16-Atmosphere Time-of-Day Lighting, Real Moon Phase, Drifting Clouds & Sky Birds!
                        drawSeasonalTimeOfDayAtmosphere(effectiveSeason, effectiveBackdrop, lunarPhase, simTimeSec)
                        drawDriftingClouds(simTimeSec, nightMode, sunsetMode)
                        drawDistantSkyBirds(simTimeSec, nightMode)

                        // 2. Sky overlays: Rainbow (or Harmony / Daily Rainbow Mist!), Summer/Great-mood sunbeams, or Night Stars + Moon
                        if (style.decor == GardenDecor.RAINBOW || (allDoneToday && !nightMode) || (dailyEvent == DailyGardenEvent.RAINBOW_MIST && !nightMode)) {
                            drawRainbowArc(nightMode, subtle = style.decor != GardenDecor.RAINBOW)
                        }
                        if ((effectiveSeason == GardenSeason.SUMMER || radiantMood || allDoneToday) && !nightMode && !zenRain) {
                            drawSummerSunbeams(phase)
                        }
                        if (nightMode) {
                            drawNightStarsAndMoon(phase)
                        }

                        // 3. Background Zen Structures (Torii Gate or Japanese Tea House in the far meadow)
                        when (style.structure) {
                            GardenStructure.TORII_GATE -> drawToriiGate(toriiBitmap, surfaceFilter)
                            GardenStructure.TEA_HOUSE -> drawTeaHouse(teahouseBitmap, nightMode || sunsetMode, phase, surfaceFilter)
                            else -> {}
                        }

                        // 4. Stone Lantern (Tōrō) warm candle glow & pond reflection when lit
                        val lanternLit = lanternManualLit ?: (GardenBloom.GLOWING_LANTERN in visibleBlooms || nightMode)
                        if (lanternLit) {
                            drawStoneLanternGlow(phase)
                        }
                        if (dawnMode && !nightMode && effectiveSeason != GardenSeason.AUTUMN && effectiveSeason != GardenSeason.WINTER) {
                            drawMorningMist(phase)
                        }

                        // 5. Far-shore companion: Kodama Forest Spirits + Fūrin wind chime + Visiting Suzume Sparrow on bridge/lantern!
                        if (GardenCompanion.SPIRITS in activeCompanions) {
                            drawKodamaSpirits(kodamaBitmap, simTimeSec, nightMode)
                        }
                        if (showFurin) {
                            drawFurinSprite(furinBitmap, windGust, furinProgress, surfaceFilter)
                        }
                        drawSparrowVisitor(sparrowSitBitmap, sparrowFlyBitmap, sim.sparrow, simTimeSec, surfaceFilter)

                        // 6. SUBMERGED Articulated 3-Slice S-Curve Koi Fish + smooth food/tap convergence!
                        drawSubmergedKoiInPond(
                            koiBitmaps = koiBitmaps,
                            koiAgents = sim.koi,
                            simTimeSec = simTimeSec,
                            nightMode = nightMode,
                            sunsetMode = sunsetMode,
                            underwaterFilter = underwaterKoiFilter,
                        )

                        // 7. Living Water Surface: Bridge Reflection, Currents, Caustics, Shimmer, Bubbles, Floating Petals/Leaves & Pellets
                        drawWaterRipples(phase, tapRipple, rippleProgress, zenRain)
                        drawPondShimmerAndBubbles(simTimeSec, nightMode, sunsetMode)
                        if (effectiveSeason == GardenSeason.AUTUMN) {
                            drawFloatingAutumnLeaves(simTimeSec)
                        } else if (effectiveSeason != GardenSeason.WINTER && GardenBloom.SAKURA_TREE in visibleBlooms) {
                            drawFloatingPondPetals(simTimeSec)
                        }
                        feedTarget?.let { ft -> drawKoiFoodPellets(ft.xFrac, ft.yFrac, feedProgress) }

                        // 8. Surface Floating Elements: Lotuses, 3-Phase Parabolic Frog on Twin Lily Pads, Lanterns, & Ducklings
                        val visibleLotusCount = if (GardenBloom.LOTUS_BLOOMS in visibleBlooms) gardenState.lotusCount else 0
                        drawLotusSprites(lotusPink, lotusGold, visibleLotusCount, phase, surfaceFilter)
                        if (showFrog) {
                            drawAnimatedPondFrog(
                                sitBitmap = frogBitmap,
                                jumpBitmap = frogJumpBitmap,
                                lilyPadBitmap = lilyPadBitmap,
                                state = sim.frog,
                                simTimeSec = simTimeSec,
                                colorFilter = surfaceFilter,
                            )
                        }
                        if (GardenBloom.FLOATING_LANTERN in visibleBlooms || dailyEvent == DailyGardenEvent.LANTERN_FESTIVAL) {
                            drawFloatingLanternSprite(floatingLantern, phase)
                        }
                        if (GardenCompanion.DUCKLINGS in activeCompanions) {
                            drawSwimmingDucklings(duckBitmap, ducklingBitmap, simTimeSec, surfaceFilter)
                        }

                        // 9–11. TRUE Y-SORTED DEPTH LAYER: Shoreline Structures, ALL Active Companions, Daily Gift, Chest & Plants
                        val depthItems = mutableListOf<Pair<Float, () -> Unit>>()
                        if (style.structure == GardenStructure.BAMBOO_FOUNTAIN) {
                            depthItems += 0.680f to { drawShishiOdoshiFountain(fountainBitmap, simTimeSec, surfaceFilter) }
                        }
                        if (showCairn) {
                            depthItems += 0.685f to { drawZenCairnSprite(cairnBitmap, gardenState.cairnStones, surfaceFilter) }
                        }
                        if (dailyGiftAvailable) {
                            depthItems += 0.730f to { drawDailyGardenGift(0.24f, 0.73f, dailyEvent, simTimeSec) }
                        }
                        if (showKitsune) {
                            depthItems += sim.kitsune.yFrac to {
                                drawLivingKitsuneSprite(kitsuneSprites, sim.kitsune, simTimeSec, nightMode, surfaceFilter)
                            }
                        }
                        if (GardenCompanion.CAT in activeCompanions) {
                            depthItems += 0.735f to {
                                val catAwake = !nightMode && (allDoneToday || companionReactProgress < 1f || ((simTimeSec.toInt() / 10) % 2 == 0))
                                drawZenCat(
                                    cat = if (catAwake) catAwakeBitmap else catBitmap,
                                    isAwake = catAwake,
                                    simTimeSec = simTimeSec,
                                    colorFilter = surfaceFilter,
                                )
                                if (!catAwake) drawSleepZzz(w * 0.23f, h * 0.675f, simTimeSec, nightMode)
                            }
                        }
                        if (GardenCompanion.TURTLE in activeCompanions) {
                            depthItems += 0.725f to { drawPondTurtle(turtleBitmap, simTimeSec, surfaceFilter) }
                        }
                        if (GardenCompanion.CRANE in activeCompanions) {
                            depthItems += 0.725f to { drawJapaneseCrane(craneBitmap, simTimeSec, surfaceFilter) }
                        }
                        if (showCapsuleChest) {
                            depthItems += 0.785f to { drawTimeCapsuleChest(capsuleBoxBitmap, readyCapsules > 0, phase, surfaceFilter) }
                        }
                        slots.forEach { slot ->
                            depthItems += slot.yFrac to {
                                val habit = slot.stats.progress.habit
                                val chosenSpecies = (habitSpecies[habit.id] ?: HabitPlantSpecies.AUTO)
                                    .resolve(habit.resolvedRpgAttribute())
                                val bmpRes = habitSpeciesDrawable(chosenSpecies, slot.plant.stage)
                                val bmp = plantBitmaps.getValue(bmpRes)
                                val effectiveFilter = if (chosenSpecies == HabitPlantSpecies.CLASSIC) plantFilter else surfaceFilter
                                val localWind = gardenWindGust(simTimeSec - slot.xFrac * 0.85f)
                                val waterBounce = if (habit.id == wateringHabitId && waterAnimProgress < 1f) {
                                    sin(waterAnimProgress * 3f * PI.toFloat()) * (1f - waterAnimProgress) * 0.09f
                                } else 0f
                                drawGhibliPlantedHabit(
                                    slot = slot,
                                    bitmap = bmp,
                                    potStyle = style.pot,
                                    accentColor = Color(habit.color),
                                    selected = habit.id == selectedHabitId,
                                    doneToday = slot.stats.progress.doneToday,
                                    sway = localWind,
                                    waterBounce = waterBounce,
                                    simTimeSec = simTimeSec,
                                    phase = phase,
                                    colorFilter = effectiveFilter,
                                )
                                if (habit.id == wateringHabitId && waterAnimProgress < 1f) {
                                    drawWateringShower(slot, waterAnimProgress)
                                }
                            }
                        }
                        depthItems.sortedBy { it.first }.forEach { it.second.invoke() }
                        if (companionReactProgress < 1f) {
                            drawCompanionReaction(companionReactPos.first, companionReactPos.second - 0.06f, companionReactProgress)
                        }

                        // 11b. Swaying Foreground Watercolor Grass Blades + Komorebi Dappled Sunbeams!
                        drawForegroundSwayingGrass(simTimeSec, effectiveSeason, nightMode, sunsetMode)
                        drawKomorebiSunbeams(simTimeSec, windGust, nightMode, sunsetMode, zenRain)

                        // 12. Seasonal Particles + Interactive Sakura Burst + Winter Parallax Snow/Frost + Zen Rain / Vacation Mist
                        if (petalBurstProgress < 1f) {
                            drawSakuraPetalBurst(effectiveSeason, petalBurstProgress, windGust)
                        }
                        if (zenRain) {
                            drawZenRain(phase)
                        } else {
                            drawSeasonalParticles(
                                season = effectiveSeason,
                                richness = gardenState.sakuraRichness,
                                bloomed = GardenBloom.SAKURA_TREE in visibleBlooms,
                                phase = phase,
                            )
                            if (effectiveSeason == GardenSeason.WINTER) {
                                drawWinterFrostAndParallaxSnow(simTimeSec, windGust)
                            }
                        }
                        if (vacationPaused) {
                            drawVacationMist(phase)
                        }

                        // 13. Living Atmosphere: Lively Butterflies, Rare Blue Morpho Visitor, Hover-Dart Dragonfly, Fireflies, Sparkles
                        if (GardenBloom.GARDEN_BUTTERFLIES in visibleBlooms && effectiveSeason != GardenSeason.WINTER && !zenRain) {
                            drawRealisticButterflies(butterflyBitmap, butterflyFlapBitmap, sim.butterflies, surfaceFilter)
                        }
                        if (dailyEvent == DailyGardenEvent.BLUE_MORPHO && effectiveSeason != GardenSeason.WINTER && !zenRain) {
                            drawRareBlueMorphoButterfly(butterflyBitmap, butterflyFlapBitmap, simTimeSec)
                        }
                        if ((effectiveSeason == GardenSeason.SUMMER || GardenBloom.LOTUS_BLOOMS in visibleBlooms) &&
                            effectiveSeason != GardenSeason.WINTER && !zenRain
                        ) {
                            drawDragonfly(dragonflyBitmap, sim.dragonfly, simTimeSec, surfaceFilter)
                        }
                        if (style.decor == GardenDecor.FIREFLIES || allDoneToday || (nightMode && (lunarPhase.isFullMoon || gardenState.unlockedBadges >= 3))) {
                            drawFireflies(phase)
                        }
                        if (style.decor == GardenDecor.SPARKLES || radiantMood) {
                            drawSparkles(phase, nightMode)
                        }

                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.88f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.16f),
                            ),
                            size = Size(w, h),
                        )
                    }

                    // Crisp floating frosted pills under each planted habit (hidden in Fullscreen Zen Mode!)
                    val wPx = with(density) { canvasWidth.toPx() }
                    val hPx = with(density) { sceneHeight.toPx() }
                    if (!fullscreenMode) slots.forEach { slot ->
                        val habit = slot.stats.progress.habit
                        val selected = habit.id == selectedHabitId
                        val doneToday = slot.stats.progress.doneToday
                        val needsWater = !vacationPaused && !doneToday && slot.stats.progress.habit.weekdays.includes(slot.stats.progress.day)
                        val pillX = (slot.xFrac * wPx).roundToInt()
                        val pillY = ((slot.yFrac + 0.030f).coerceAtMost(0.955f) * hPx).roundToInt()
                        Box(
                            Modifier
                                .offset { IntOffset(pillX - 34.dp.roundToPx(), pillY - 11.dp.roundToPx()) }
                                .width(68.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val badgeBg = when {
                                selected -> MaterialTheme.colorScheme.primary
                                doneToday -> Color(0xD9235B48)
                                else -> Color(0xCC1E2623)
                            }
                            val badgeInk = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(badgeBg)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) Color.White else if (doneToday) Color(0xFFA7E3B8) else Color.White.copy(alpha = 0.35f),
                                        shape = CircleShape,
                                    )
                                    .clickable { onSelectHabit(habit.id) }
                                    .semantics {
                                        contentDescription = "${habit.name}, Nivel ${slot.plant.stage.ordinal + 1}, ${slot.plant.stage.label}"
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val statusDot = when {
                                    doneToday -> " ✓"
                                    needsWater -> " 💧"
                                    else -> ""
                                }
                                Text(
                                    "${habit.emoji} N${slot.plant.stage.ordinal + 1}$statusDot",
                                    color = badgeInk,
                                    fontSize = 9.5.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    // Floating capsule badge when a capsule is ready to open
                    if (readyCapsules > 0 && onOpenCapsules != null) {
                        Box(
                            Modifier
                                .offset {
                                    IntOffset(
                                        (0.65f * wPx).roundToInt() - 36.dp.roundToPx(),
                                        (0.715f * hPx).roundToInt() - 12.dp.roundToPx(),
                                    )
                                }
                                .clip(CircleShape)
                                .background(Color(0xE6D9822B))
                                .border(1.dp, Color.White, CircleShape)
                                .clickable { onOpenCapsules() }
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                "💌 Abrir",
                                color = Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }

                    // Floating quick-water bubble right above the selected habit when it needs watering today
                    if (!fullscreenMode && onQuickWater != null) {
                        val selSlot = slots.firstOrNull { it.stats.progress.habit.id == selectedHabitId }
                        if (selSlot != null && !vacationPaused && !selSlot.stats.progress.doneToday &&
                            selSlot.stats.progress.habit.weekdays.includes(selSlot.stats.progress.day)
                        ) {
                            val bx = (selSlot.xFrac * wPx).roundToInt()
                            val by = ((selSlot.yFrac - 0.19f).coerceAtLeast(0.14f) * hPx).roundToInt()
                            Box(
                                Modifier
                                    .offset { IntOffset(bx - 42.dp.roundToPx(), by - 14.dp.roundToPx()) }
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(1.5.dp, Color.White, CircleShape)
                                    .clickable { onQuickWater(selSlot.stats.progress.habit.id) }
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    "💧 Regar",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Top-left D&D Hero sanctuary pill + Top-right Postcard & Fullscreen Zen controls
                    if (!fullscreenMode) {
                        if (onOpenHero != null) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                                    .clickable(onClick = onOpenHero),
                                shape = CircleShape,
                                color = Color(0xB8141E1C),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            ) {
                                Text(
                                    "$heroAvatar Nvl $heroLevel",
                                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                        androidx.compose.foundation.layout.Row(
                            Modifier.align(Alignment.TopEnd).padding(10.dp),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
                        ) {
                            if (onToggleAudio != null) {
                                Surface(
                                    modifier = Modifier
                                        .clickable(onClick = onToggleAudio)
                                        .semantics { contentDescription = if (audioEnabled) "Silenciar sonido zen" else "Activar sonido zen" },
                                    shape = CircleShape,
                                    color = Color(0xB8141C1B),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                ) {
                                    Text(if (audioEnabled) "🔊" else "🔇", Modifier.padding(horizontal = 8.dp, vertical = 5.dp), fontSize = 12.sp)
                                }
                            }
                            if (onSharePostcard != null) {
                                Surface(
                                    modifier = Modifier
                                        .clickable(onClick = onSharePostcard)
                                        .semantics { contentDescription = "Compartir postal del jardín" },
                                    shape = CircleShape,
                                    color = Color(0xB8141E1C),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                ) {
                                    Text("📷", Modifier.padding(horizontal = 9.dp, vertical = 5.dp), fontSize = 12.sp)
                                }
                            }
                            if (onOpenZenMode != null) {
                                Surface(
                                    modifier = Modifier
                                        .clickable(onClick = onOpenZenMode)
                                        .semantics { contentDescription = "Modo Zen pantalla completa" },
                                    shape = CircleShape,
                                    color = Color(0xB8141E1C),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                ) {
                                    Text(
                                        "⛶ Zen",
                                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    // Interactive Ghibli Toast Message (petting companion, shaking sakura, feeding koi, etc.)
                    toastMsg?.let { message ->
                        Surface(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = if (fullscreenMode) 64.dp else 46.dp, start = 16.dp, end = 16.dp),
                            shape = CircleShape,
                            color = Color(0xD916201D),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        ) {
                            Text(
                                message,
                                Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }

                    if (slots.isEmpty()) {
                        Box(
                            Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xCC1B2420))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                "Crea un hábito para plantar tu primera flor junto al estanque",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawToriiGate(torii: ImageBitmap, colorFilter: ColorFilter?) {
    val w = size.width
    val h = size.height
    val cx = w * 0.565f
    val baseY = h * 0.495f
    val drawW = (w * 0.155f).roundToInt().coerceAtLeast(36)
    val drawH = (drawW * torii.height.toFloat() / torii.width.toFloat()).roundToInt().coerceAtLeast(32)
    drawOval(
        Color(0xFF152014).copy(alpha = 0.22f),
        Offset(cx - drawW * 0.42f, baseY - drawH * 0.08f),
        Size(drawW * 0.84f, drawH * 0.16f),
    )
    drawImage(
        image = torii,
        dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (baseY - drawH).roundToInt()),
        dstSize = IntSize(drawW, drawH),
        colorFilter = colorFilter,
    )
}

private fun DrawScope.drawTeaHouse(teahouse: ImageBitmap, warmWindow: Boolean, phase: Float, colorFilter: ColorFilter?) {
    val w = size.width
    val h = size.height
    val cx = w * 0.59f
    val baseY = h * 0.495f
    val drawW = (w * 0.21f).roundToInt().coerceAtLeast(48)
    val drawH = (drawW * teahouse.height.toFloat() / teahouse.width.toFloat()).roundToInt().coerceAtLeast(42)

    drawOval(
        Color(0xFF152014).copy(alpha = 0.25f),
        Offset(cx - drawW * 0.44f, baseY - drawH * 0.10f),
        Size(drawW * 0.88f, drawH * 0.20f),
    )
    drawImage(
        image = teahouse,
        dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (baseY - drawH).roundToInt()),
        dstSize = IntSize(drawW, drawH),
        colorFilter = colorFilter,
    )
    // Cozy glowing warm shoji paper window light at sunset/night!
    if (warmWindow) {
        val pulse = 0.88f + 0.12f * sin(phase * 10.0 * PI).toFloat()
        val winCenter = Offset(cx + drawW * 0.12f, baseY - drawH * 0.36f)
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFFFE599).copy(alpha = 0.62f * pulse),
                0.5f to Color(0xFFFFB74D).copy(alpha = 0.22f * pulse),
                1f to Color.Transparent,
                center = winCenter,
                radius = drawW * 0.36f,
            ),
            radius = drawW * 0.36f,
            center = winCenter,
        )
    }
}

private fun DrawScope.drawShishiOdoshiFountain(fountain: ImageBitmap, simTimeSec: Float, colorFilter: ColorFilter?) {
    val w = size.width
    val h = size.height
    val cx = w * 0.86f
    val baseY = h * 0.68f
    val drawW = (w * 0.135f).roundToInt().coerceAtLeast(34)
    val drawH = (drawW * fountain.height.toFloat() / fountain.width.toFloat()).roundToInt().coerceAtLeast(34)

    // Authentic 6.2s shishi-odoshi cycle: slowly fills (0..0.72) -> tips forward & pours (0.72..0.85) -> clacks back!
    val cycle = (simTimeSec % 6.2f) / 6.2f
    val rockDeg = when {
        cycle < 0.72f -> -2.5f * (cycle / 0.72f)
        cycle < 0.84f -> {
            val t = (cycle - 0.72f) / 0.12f
            -2.5f - sin(t * PI.toFloat()) * 11.5f
        }
        else -> {
            val t = (cycle - 0.84f) / 0.16f
            sin(t * 2f * PI.toFloat()) * (1f - t) * 2.8f
        }
    }

    drawOval(
        Color(0xFF152014).copy(alpha = 0.26f),
        Offset(cx - drawW * 0.44f, baseY - drawH * 0.12f),
        Size(drawW * 0.88f, drawH * 0.22f),
    )
    rotate(rockDeg, pivot = Offset(cx, baseY - drawH * 0.35f)) {
        drawImage(
            image = fountain,
            dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (baseY - drawH).roundToInt()),
            dstSize = IntSize(drawW, drawH),
            colorFilter = colorFilter,
        )
    }
    // Animated glistening splash droplets & big pour burst when tipping!
    val splashX = cx - drawW * 0.34f
    val splashY = baseY - drawH * 0.28f
    val pouring = cycle in 0.72f..0.92f
    val t = (simTimeSec * (if (pouring) 2.6f else 1.2f)) % 1f
    val splashScale = if (pouring) 1.55f else 1f
    drawOval(
        Color.White.copy(alpha = (1f - t) * (if (pouring) 0.82f else 0.55f)),
        Offset(splashX - (3f + t * 9f * splashScale).dp.toPx(), splashY - (1.5f + t * 3.8f * splashScale).dp.toPx()),
        Size((6f + t * 18f * splashScale).dp.toPx(), (3f + t * 7.6f * splashScale).dp.toPx()),
        style = Stroke((if (pouring) 1.5f else 1.0f).dp.toPx()),
    )
    drawCircle(
        Color(0xFFE0F7FA).copy(alpha = 0.85f),
        (if (pouring) 2.2f else 1.4f).dp.toPx(),
        Offset(splashX - t * 4.dp.toPx(), splashY - sin(t * PI).toFloat() * (if (pouring) 8f else 4.5f).dp.toPx()),
    )
}

private fun DrawScope.drawJapaneseCrane(crane: ImageBitmap, simTimeSec: Float, colorFilter: ColorFilter?) {
    val w = size.width
    val h = size.height
    val cx = w * 0.78f
    val baseY = h * 0.725f
    val drawW = (w * 0.115f).roundToInt().coerceAtLeast(30)
    val drawH = (drawW * crane.height.toFloat() / crane.width.toFloat()).roundToInt().coerceAtLeast(42)

    // Dignified slow pond-peering dip every ~7.5s + calm breathing
    val cycle = (simTimeSec % 7.5f) / 7.5f
    val peerDip = if (cycle in 0.68f..0.94f) {
        val p = (cycle - 0.68f) / 0.26f
        -sin(p * PI.toFloat()) * 8.5f
    } else 0f
    val breathe = 1f + sin(simTimeSec * 1.9f) * 0.014f

    drawOval(
        Color(0xFF152014).copy(alpha = 0.26f),
        Offset(cx - drawW * 0.36f, baseY - drawH * 0.06f),
        Size(drawW * 0.72f, drawH * 0.12f),
    )
    scale(scaleX = 1f, scaleY = breathe, pivot = Offset(cx, baseY)) {
        rotate(peerDip + sin(simTimeSec * 0.8f) * 1.0f, pivot = Offset(cx, baseY)) {
            drawImage(
                image = crane,
                dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (baseY - drawH).roundToInt()),
                dstSize = IntSize(drawW, drawH),
                colorFilter = colorFilter,
            )
        }
    }
}

private fun DrawScope.drawDragonfly(
    dragonfly: ImageBitmap,
    state: LiveDragonflyState,
    simTimeSec: Float,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val hovering = state.dartProgress >= 1f
    // Subtle hovering micro-bob in midair vs crisp forward dart!
    val hoverBobX = if (hovering) sin(simTimeSec * 4.2f) * 2.2.dp.toPx() else 0f
    val hoverBobY = if (hovering) cos(simTimeSec * 5.8f) * 2.8.dp.toPx() else 0f
    val x = w * state.x + hoverBobX
    val y = h * state.y + hoverBobY
    val wingBuzz = 0.72f + 0.28f * sin(simTimeSec * 62f)
    val drawW = (w * 0.058f).roundToInt().coerceAtLeast(16)
    val drawH = (drawW * dragonfly.height.toFloat() / dragonfly.width.toFloat()).roundToInt().coerceAtLeast(12)

    translate(x, y) {
        rotate(state.headingDeg, Offset.Zero) {
            scale(scaleX = wingBuzz, scaleY = 1f, pivot = Offset.Zero) {
                drawImage(
                    image = dragonfly,
                    dstOffset = IntOffset(-drawW / 2, -drawH / 2),
                    dstSize = IntSize(drawW, drawH),
                    colorFilter = colorFilter,
                )
            }
        }
    }
}

private fun DrawScope.drawTimeCapsuleChest(
    box: ImageBitmap,
    ready: Boolean,
    phase: Float,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.65f
    val baseY = h * 0.785f
    val drawW = (w * 0.086f).roundToInt().coerceAtLeast(24)
    val drawH = (drawW * box.height.toFloat() / box.width.toFloat()).roundToInt().coerceAtLeast(22)

    if (ready) {
        val pulse = 0.75f + 0.25f * sin(phase * 10.0 * PI).toFloat()
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFFFE082).copy(alpha = 0.68f * pulse),
                0.55f to Color(0xFFFFB74D).copy(alpha = 0.24f * pulse),
                1f to Color.Transparent,
                center = Offset(cx, baseY - drawH * 0.45f),
                radius = drawW * 0.90f,
            ),
            radius = drawW * 0.90f,
            center = Offset(cx, baseY - drawH * 0.45f),
        )
    }
    drawOval(
        Color(0xFF152014).copy(alpha = 0.30f),
        Offset(cx - drawW * 0.46f, baseY - drawH * 0.12f),
        Size(drawW * 0.92f, drawH * 0.22f),
    )
    drawImage(
        image = box,
        dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (baseY - drawH).roundToInt()),
        dstSize = IntSize(drawW, drawH),
        colorFilter = if (ready) null else colorFilter,
    )
}

private fun DrawScope.drawWateringShower(slot: PlantSlot, progress: Float) {
    val w = size.width
    val h = size.height
    val cx = slot.xFrac * w
    val baseY = slot.yFrac * h
    val topY = baseY - h * slot.sizeFrac * 1.15f
    val fade = sin(progress * PI).toFloat().coerceIn(0f, 1f)

    // Glistening blue water droplets gently raining onto the plant
    for (i in 0 until 9) {
        val offset = ((progress * 1.4f + i * 0.13f) % 1f)
        val dx = ((i % 5) - 2) * 8.dp.toPx() + sin(i * 2.1).toFloat() * 4.dp.toPx()
        val dy = topY + offset * (baseY - topY)
        drawOval(
            Color(0xFF7FD8FF).copy(alpha = fade * (1f - offset * 0.5f) * 0.9f),
            Offset(cx + dx - 2.dp.toPx(), dy - 4.dp.toPx()),
            Size(4.dp.toPx(), 8.dp.toPx()),
        )
    }

    // Golden sparkle burst rising from the refreshed plant
    for (i in 0 until 6) {
        val angle = i * (PI / 3.0) + progress * 1.2
        val radius = progress * 34.dp.toPx()
        val sx = cx + cos(angle).toFloat() * radius
        val sy = baseY - h * slot.sizeFrac * 0.55f + sin(angle).toFloat() * radius * 0.65f - progress * 10.dp.toPx()
        drawCircle(Color(0xFFFFF1A8).copy(alpha = fade * 0.95f), 2.5.dp.toPx(), Offset(sx, sy))
    }
}

private fun DrawScope.drawZenRain(phase: Float) {
    val w = size.width
    val h = size.height
    val rainTint = Color(0xFFD8EFFA).copy(alpha = 0.42f)
    for (i in 0 until 26) {
        val t = (phase * 7.5f + i * 0.091f) % 1f
        val startX = w * ((i * 0.043f + 0.05f - t * 0.08f + 1f) % 1f)
        val startY = h * t
        drawLine(
            color = rainTint,
            start = Offset(startX, startY),
            end = Offset(startX - 4.dp.toPx(), startY + 14.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawVacationMist(phase: Float) {
    val w = size.width
    val h = size.height
    val drift = sin(phase * 2.0 * PI).toFloat() * 14.dp.toPx()
    drawRect(
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.35f to Color.White.copy(alpha = 0.16f),
            0.60f to Color.White.copy(alpha = 0.22f),
            0.85f to Color.Transparent,
        ),
        topLeft = Offset(drift, 0f),
        size = Size(w, h),
    )
}

private fun DrawScope.drawSummerSunbeams(phase: Float) {
    val w = size.width
    val h = size.height
    val pulse = 0.75f + 0.25f * sin(phase * 4.0 * PI).toFloat()
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFF6C2).copy(alpha = 0.24f * pulse),
            0.55f to Color(0xFFFFF0A8).copy(alpha = 0.08f * pulse),
            1f to Color.Transparent,
            center = Offset(w * 0.74f, h * 0.14f),
            radius = w * 0.42f,
        ),
        radius = w * 0.42f,
        center = Offset(w * 0.74f, h * 0.14f),
    )
}

private fun DrawScope.drawRainbowArc(nightMode: Boolean, subtle: Boolean = false) {
    val w = size.width
    val h = size.height
    val alphaFactor = if (subtle) 0.55f else 1f
    val tints = listOf(Color(0xFFF29C9C), Color(0xFFF7C988), Color(0xFFA0D9A5), Color(0xFF98C5ED), Color(0xFFC3A6E8))
    tints.forEachIndexed { idx, tint ->
        val inset = idx * 5.dp.toPx()
        drawArc(
            color = tint.copy(alpha = (if (nightMode) 0.22f else 0.36f) * alphaFactor),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.14f + inset, h * 0.04f + inset),
            size = Size(w * 0.72f - inset * 2f, h * 0.42f - inset * 1.2f),
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawNightStarsAndMoon(phase: Float) {
    val w = size.width
    val h = size.height
    val stars = listOf(
        0.38f to 0.06f, 0.48f to 0.11f, 0.57f to 0.05f, 0.66f to 0.09f,
        0.79f to 0.06f, 0.44f to 0.17f, 0.61f to 0.15f, 0.52f to 0.08f,
    )
    stars.forEachIndexed { idx, (sx, sy) ->
        val twinkle = 0.35f + 0.65f * ((sin(phase * 2.0 * PI + idx * 1.4).toFloat() + 1f) / 2f)
        drawCircle(Color(0xFFFFF8DC).copy(alpha = twinkle), (1.2f + idx % 2 * 0.7f).dp.toPx(), Offset(w * sx, h * sy))
    }
    val moon = Offset(w * 0.68f, h * 0.13f)
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFF4C2).copy(alpha = 0.36f),
            0.5f to Color(0xFFFFF4C2).copy(alpha = 0.10f),
            1f to Color.Transparent,
            center = moon,
            radius = 30.dp.toPx(),
        ),
        radius = 30.dp.toPx(),
        center = moon,
    )
    drawCircle(Color(0xFFFFF6D6), 11.dp.toPx(), moon)
    drawCircle(Color(0xFF1F3872), 9.5.dp.toPx(), moon + Offset(4.5.dp.toPx(), -2.5.dp.toPx()))
}

private fun DrawScope.drawStoneLanternGlow(phase: Float) {
    val w = size.width
    val h = size.height
    val firebox = Offset(w * 0.799f, h * 0.490f)
    val reflection = Offset(w * 0.799f, h * 0.595f)
    val flicker = 0.88f + 0.12f * sin(phase * 14.0 * PI).toFloat()

    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFF2B2).copy(alpha = 0.92f * flicker),
            0.28f to Color(0xFFFFC145).copy(alpha = 0.58f * flicker),
            0.65f to Color(0xFFFF9F1C).copy(alpha = 0.20f * flicker),
            1f to Color.Transparent,
            center = firebox,
            radius = 26.dp.toPx(),
        ),
        radius = 26.dp.toPx(),
        center = firebox,
    )
    drawOval(
        Brush.radialGradient(
            0f to Color(0xFFFFD166).copy(alpha = 0.36f * flicker),
            1f to Color.Transparent,
            center = reflection,
            radius = 18.dp.toPx(),
        ),
        topLeft = Offset(reflection.x - 15.dp.toPx(), reflection.y - 9.dp.toPx()),
        size = Size(30.dp.toPx(), 18.dp.toPx()),
    )
}

private fun DrawScope.drawSubmergedKoiInPond(
    koiBitmaps: List<ImageBitmap>,
    koiAgents: List<LiveKoiAgent>,
    simTimeSec: Float,
    nightMode: Boolean,
    sunsetMode: Boolean,
    underwaterFilter: ColorFilter,
) {
    val w = size.width
    val h = size.height

    val waterGlaze = when {
        nightMode -> Color(0xFF28557A)
        sunsetMode -> Color(0xFFD6A984)
        else -> Color(0xFF72C5C4)
    }

    koiAgents.forEachIndexed { i, koi ->
        val bmp = koiBitmaps[i % koiBitmaps.size]
        val kx = koi.x * w
        val ky = koi.y * h
        val headingDeg = (koi.headingRad * 180.0 / PI).toFloat()

        val koiW = (w * (0.092f - i * 0.005f)).roundToInt().coerceAtLeast(24)
        val koiH = (koiW * bmp.height.toFloat() / bmp.width.toFloat()).roundToInt().coerceAtLeast(13)
        // Articulated 3-slice S-curve koi! Head points along heading, mid-body & flowing tail curve into turns & kicks!
        val kickWave = sin(koi.swimPhase) * (if (koi.isKicking) 15.5f else 6.5f)
        val turnCurve = (-koi.turnBend * 10.5f).coerceIn(-22f, 22f)
        val headYaw = sin(koi.swimPhase - 0.9f) * (if (koi.isKicking) 3.2f else 1.4f)
        val midBend = (kickWave * 0.45f + turnCurve * 0.55f).coerceIn(-24f, 24f)
        val tailBend = (kickWave * 1.15f + turnCurve * 1.15f).coerceIn(-36f, 36f)

        val srcW = bmp.width
        val srcH = bmp.height
        val sTailW = (srcW * 0.36f).roundToInt().coerceAtLeast(1)
        val sMidX = (srcW * 0.28f).roundToInt()
        val sMidW = (srcW * 0.36f).roundToInt().coerceAtLeast(1)
        val sHeadX = (srcW * 0.56f).roundToInt()
        val sHeadW = (srcW - sHeadX).coerceAtLeast(1)

        val dTailW = (koiW * 0.36f).roundToInt().coerceAtLeast(4)
        val dMidX = (-koiW / 2f + koiW * 0.28f).roundToInt()
        val dMidW = (koiW * 0.36f).roundToInt().coerceAtLeast(4)
        val dHeadX = (-koiW / 2f + koiW * 0.56f).roundToInt()
        val dHeadW = (koiW / 2 - dHeadX).coerceAtLeast(4)

        translate(kx + 2.dp.toPx(), ky + 4.dp.toPx()) {
            rotate(headingDeg + midBend * 0.35f, Offset.Zero) {
                drawOval(
                    Color(0xFF0A242D).copy(alpha = 0.20f),
                    Offset(-koiW * 0.42f, -koiH * 0.26f),
                    Size(koiW * 0.84f, koiH * 0.52f),
                )
            }
        }
        translate(kx, ky) {
            rotate(headingDeg + headYaw, Offset.Zero) {
                // 1. Tail fin slice (articulated around waist joint with natural S-curve lag!)
                rotate(tailBend, pivot = Offset(-koiW * 0.16f, 0f)) {
                    drawImage(
                        image = bmp,
                        srcOffset = IntOffset(0, 0),
                        srcSize = IntSize(sTailW, srcH),
                        dstOffset = IntOffset(-koiW / 2, -koiH / 2),
                        dstSize = IntSize(dTailW, koiH),
                        alpha = 0.66f,
                        colorFilter = underwaterFilter,
                    )
                }
                // 2. Mid-body slice (articulated around neck joint!)
                rotate(midBend, pivot = Offset(koiW * 0.08f, 0f)) {
                    drawImage(
                        image = bmp,
                        srcOffset = IntOffset(sMidX, 0),
                        srcSize = IntSize(sMidW, srcH),
                        dstOffset = IntOffset(dMidX, -koiH / 2),
                        dstSize = IntSize(dMidW, koiH),
                        alpha = 0.68f,
                        colorFilter = underwaterFilter,
                    )
                }
                // 3. Head slice (steers cleanly along swimming vector!)
                drawImage(
                    image = bmp,
                    srcOffset = IntOffset(sHeadX, 0),
                    srcSize = IntSize(sHeadW, srcH),
                    dstOffset = IntOffset(dHeadX, -koiH / 2),
                    dstSize = IntSize(dHeadW, koiH),
                    alpha = 0.68f,
                    colorFilter = underwaterFilter,
                )
            }
        }
        drawOval(
            Brush.radialGradient(
                0f to waterGlaze.copy(alpha = 0.28f),
                0.7f to waterGlaze.copy(alpha = 0.13f),
                1f to Color.Transparent,
                center = Offset(kx, ky),
                radius = koiW * 0.62f,
            ),
            topLeft = Offset(kx - koiW * 0.62f, ky - koiH * 0.55f),
            size = Size(koiW * 1.24f, koiH * 1.10f),
        )
        val glintAlpha = 0.16f + 0.16f * ((sin(simTimeSec * 2.8f + i * 1.7f) + 1f) / 2f)
        drawLine(
            color = Color.White.copy(alpha = glintAlpha),
            start = Offset(kx - koiW * 0.36f, ky - koiH * 0.12f),
            end = Offset(kx + koiW * 0.30f, ky - koiH * 0.12f),
            strokeWidth = 1.1.dp.toPx(),
            cap = StrokeCap.Round,
        )
        // Two staggered water wake rings trailing naturally behind each koi's tail!
        val tailRad = koi.headingRad + PI
        for (ring in 0..1) {
            val wt = ((simTimeSec * 0.85f + i * 0.29f + ring * 0.5f) % 1f)
            val distBack = koiW * (0.46f + wt * 0.42f)
            val wakeX = kx + cos(tailRad).toFloat() * distBack
            val wakeY = ky + sin(tailRad).toFloat() * distBack * 0.48f
            val wakeR = (3.5f + wt * 7.5f).dp.toPx()
            val wakeAlpha = (1f - wt) * (if (koi.isKicking) 0.28f else 0.16f)
            drawOval(
                Color.White.copy(alpha = wakeAlpha),
                Offset(wakeX - wakeR, wakeY - wakeR * 0.42f),
                Size(wakeR * 2f, wakeR * 0.84f),
                style = Stroke(1.dp.toPx()),
            )
        }
    }
}

private fun DrawScope.drawWaterRipples(
    phase: Float,
    tapRipple: TapRipple?,
    rippleProgress: Float,
    zenRain: Boolean,
) {
    val w = size.width
    val h = size.height
    val baseRipples = if (zenRain) {
        listOf(
            0.0f to Offset(w * 0.36f, h * 0.61f),
            0.25f to Offset(w * 0.54f, h * 0.64f),
            0.50f to Offset(w * 0.64f, h * 0.60f),
            0.75f to Offset(w * 0.45f, h * 0.67f),
        )
    } else {
        listOf(0.0f to Offset(w * 0.40f, h * 0.62f), 0.50f to Offset(w * 0.59f, h * 0.65f))
    }
    baseRipples.forEach { (off, pos) ->
        val speed = if (zenRain) 5f else 3f
        val t = (phase * speed + off) % 1f
        val r = 4.dp.toPx() + t * (if (zenRain) 16.dp.toPx() else 22.dp.toPx())
        drawOval(
            Color.White.copy(alpha = (1f - t) * (if (zenRain) 0.36f else 0.24f)),
            Offset(pos.x - r, pos.y - r * 0.40f),
            Size(r * 2f, r * 0.80f),
            style = Stroke(1.1.dp.toPx()),
        )
    }
    if (tapRipple != null && rippleProgress < 1f) {
        val pos = Offset(tapRipple.xFrac * w, tapRipple.yFrac * h)
        val r1 = 4.dp.toPx() + rippleProgress * 38.dp.toPx()
        val r2 = 2.dp.toPx() + (rippleProgress * 0.65f) * 34.dp.toPx()
        drawOval(
            Color.White.copy(alpha = (1f - rippleProgress) * 0.72f),
            Offset(pos.x - r1, pos.y - r1 * 0.42f),
            Size(r1 * 2f, r1 * 0.84f),
            style = Stroke(1.8.dp.toPx()),
        )
        drawOval(
            Color.White.copy(alpha = (1f - rippleProgress) * 0.38f),
            Offset(pos.x - r2, pos.y - r2 * 0.42f),
            Size(r2 * 2f, r2 * 0.84f),
            style = Stroke(1.1.dp.toPx()),
        )
    }
}

private fun DrawScope.drawLotusSprites(
    pink: ImageBitmap,
    gold: ImageBitmap,
    lotusCount: Int,
    phase: Float,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val spots = listOf(
        Triple(0.30f, 0.675f, 0.085f),
        Triple(0.68f, 0.650f, 0.088f),
        Triple(0.58f, 0.695f, 0.086f),
        Triple(0.24f, 0.600f, 0.076f),
        Triple(0.45f, 0.690f, 0.082f),
    )
    spots.take(lotusCount.coerceAtMost(spots.size)).forEachIndexed { idx, (lx, ly, scaleW) ->
        val golden = idx == 2 || idx == 4
        val bmp = if (golden) gold else pink
        val bob = sin(phase * 6.0 * PI + idx * 1.5).toFloat() * 1.4.dp.toPx()
        val drawW = (w * scaleW).roundToInt().coerceAtLeast(20)
        val drawH = (drawW * bmp.height.toFloat() / bmp.width.toFloat()).roundToInt().coerceAtLeast(14)
        val cx = w * lx
        val cy = h * ly + bob

        drawOval(
            Color(0xFF0A242B).copy(alpha = 0.24f),
            Offset(cx - drawW * 0.44f, cy - drawH * 0.18f + 3.dp.toPx()),
            Size(drawW * 0.88f, drawH * 0.62f),
        )
        drawImage(
            image = bmp,
            dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (cy - drawH / 2f).roundToInt()),
            dstSize = IntSize(drawW, drawH),
            colorFilter = colorFilter,
        )
    }
}

private fun DrawScope.drawFloatingLanternSprite(lantern: ImageBitmap, phase: Float) {
    val w = size.width
    val h = size.height
    val bob = sin(phase * 4.0 * PI).toFloat() * 1.6.dp.toPx()
    val drift = cos(phase * 2.0 * PI).toFloat() * 5.dp.toPx()
    val cx = w * 0.47f + drift
    val cy = h * 0.62f + bob
    val drawW = (w * 0.084f).roundToInt().coerceAtLeast(22)
    val drawH = (drawW * lantern.height.toFloat() / lantern.width.toFloat()).roundToInt().coerceAtLeast(22)
    val flicker = 0.86f + 0.14f * sin(phase * 12.0 * PI).toFloat()

    drawOval(
        Brush.radialGradient(
            0f to Color(0xFFFFD166).copy(alpha = 0.48f * flicker),
            0.6f to Color(0xFFFFA93A).copy(alpha = 0.18f * flicker),
            1f to Color.Transparent,
            center = Offset(cx, cy + drawH * 0.42f),
            radius = drawW * 0.90f,
        ),
        topLeft = Offset(cx - drawW * 0.90f, cy + drawH * 0.05f),
        size = Size(drawW * 1.8f, drawH * 0.72f),
    )
    drawImage(
        image = lantern,
        dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (cy - drawH / 2f).roundToInt()),
        dstSize = IntSize(drawW, drawH),
    )
}

private fun DrawScope.drawSwimmingDucklings(
    duck: ImageBitmap,
    duckling: ImageBitmap,
    simTimeSec: Float,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val baseAngle = simTimeSec * 0.32
    val cx = w * 0.48f
    val cy = h * 0.605f
    val rx = w * 0.19f
    val ry = h * 0.032f

    listOf(Triple(duck, 0.0, 0.088f), Triple(duckling, -0.32, 0.048f), Triple(duckling, -0.56, 0.044f)).forEachIndexed { idx, (bmp, lag, sizeW) ->
        // Subtle elastic catch-up lag on the ducklings so they bob playfully behind mother duck!
        val catchUp = if (idx > 0) sin(simTimeSec * 2.4 + idx) * 0.045 else 0.0
        val a = baseAngle + lag + catchUp
        val x = cx + cos(a).toFloat() * rx
        val y = cy + sin(a).toFloat() * ry + sin(simTimeSec * 4.8 + idx * 1.4).toFloat() * 1.3.dp.toPx()
        val movingRight = -sin(a) > 0
        val paddleRock = sin(simTimeSec * 4.8 + idx * 1.4).toFloat() * 3.2f
        val drawW = (w * sizeW).roundToInt().coerceAtLeast(16)
        val drawH = (drawW * bmp.height.toFloat() / bmp.width.toFloat()).roundToInt().coerceAtLeast(14)

        val rPulse = ((simTimeSec * 0.9f + idx * 0.33f) % 1f)
        drawOval(
            Color.White.copy(alpha = (1f - rPulse) * 0.44f),
            Offset(x - drawW * (0.48f + rPulse * 0.35f), y + drawH * 0.16f),
            Size(drawW * (0.96f + rPulse * 0.70f), drawH * (0.24f + rPulse * 0.14f)),
            style = Stroke(1.1.dp.toPx()),
        )
        translate(x, y) {
            scale(scaleX = if (movingRight) -1f else 1f, scaleY = 1f, pivot = Offset.Zero) {
                rotate(paddleRock, Offset.Zero) {
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset(-drawW / 2, -drawH / 2),
                        dstSize = IntSize(drawW, drawH),
                        colorFilter = colorFilter,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawZenCat(cat: ImageBitmap, isAwake: Boolean, simTimeSec: Float, colorFilter: ColorFilter?) {
    val w = size.width
    val h = size.height
    val cx = w * 0.21f
    val cy = h * (if (isAwake) 0.708f else 0.725f)
    val drawW = (w * (if (isAwake) 0.102f else 0.115f)).roundToInt().coerceAtLeast(28)
    val drawH = (drawW * cat.height.toFloat() / cat.width.toFloat()).roundToInt().coerceAtLeast(20)
    val breathe = 1f + sin(simTimeSec * (if (isAwake) 2.2f else 1.7f)) * (if (isAwake) 0.015f else 0.026f)
    val curiousTilt = if (isAwake) sin(simTimeSec * 0.85f) * 1.8f else 0f

    drawOval(
        Color(0xFF152014).copy(alpha = 0.28f),
        Offset(cx - drawW * 0.44f, cy + drawH * (if (isAwake) 0.34f else 0.16f)),
        Size(drawW * 0.88f, drawH * 0.24f),
    )
    translate(cx, cy) {
        scale(scaleX = 1f, scaleY = breathe, pivot = Offset(0f, drawH * 0.38f)) {
            rotate(curiousTilt, pivot = Offset(0f, drawH * 0.35f)) {
                drawImage(
                    image = cat,
                    dstOffset = IntOffset(-drawW / 2, -drawH / 2),
                    dstSize = IntSize(drawW, drawH),
                    colorFilter = colorFilter,
                )
            }
        }
    }
}

private fun DrawScope.drawPondTurtle(turtle: ImageBitmap, simTimeSec: Float, colorFilter: ColorFilter?) {
    val w = size.width
    val h = size.height
    val cx = w * 0.79f
    val cy = h * 0.715f
    val drawW = (w * 0.105f).roundToInt().coerceAtLeast(28)
    val drawH = (drawW * turtle.height.toFloat() / turtle.width.toFloat()).roundToInt().coerceAtLeast(18)
    val sunStretch = 1f + sin(simTimeSec * 1.1f) * 0.022f

    val wt = (simTimeSec * 0.35f) % 1f
    drawOval(
        Color.White.copy(alpha = (1f - wt) * 0.24f),
        Offset(cx - drawW * (0.48f + wt * 0.32f), cy + drawH * 0.18f),
        Size(drawW * (0.96f + wt * 0.64f), drawH * 0.34f),
        style = Stroke(1.dp.toPx()),
    )
    drawOval(
        Color(0xFF152014).copy(alpha = 0.28f),
        Offset(cx - drawW * 0.44f, cy + drawH * 0.18f),
        Size(drawW * 0.88f, drawH * 0.28f),
    )
    translate(cx, cy + sin(simTimeSec * 1.6f) * 0.6.dp.toPx()) {
        scale(scaleX = sunStretch, scaleY = 1f, pivot = Offset.Zero) {
            drawImage(
                image = turtle,
                dstOffset = IntOffset(-drawW / 2, -drawH / 2),
                dstSize = IntSize(drawW, drawH),
                colorFilter = colorFilter,
            )
        }
    }
}

private fun DrawScope.drawKodamaSpirits(kodama: ImageBitmap, simTimeSec: Float, nightMode: Boolean) {
    val w = size.width
    val h = size.height
    listOf(Triple(0.675f, 0.495f, 0.056f), Triple(0.875f, 0.555f, 0.048f)).forEachIndexed { idx, (kx, ky, sizeW) ->
        val cx = w * kx
        val cy = h * ky
        val drawW = (w * sizeW).roundToInt().coerceAtLeast(16)
        val drawH = (drawW * kodama.height.toFloat() / kodama.width.toFloat()).roundToInt().coerceAtLeast(24)
        // Iconic Princess Mononoke Kodama head-rattle burst every ~6.5s, then serene stillness!
        val cycle = ((simTimeSec + idx * 3.1f) % 6.5f) / 6.5f
        val tilt = if (cycle in 0.78f..0.88f) {
            val r = (cycle - 0.78f) / 0.10f
            sin(r * 6f * PI.toFloat()) * (1f - r * 0.3f) * 16f
        } else {
            sin(simTimeSec * 0.9f + idx * 2.1f) * 2.2f
        }
        val glow = if (nightMode) 0.50f else 0.26f

        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFEFFFF4).copy(alpha = glow),
                1f to Color.Transparent,
                center = Offset(cx, cy),
                radius = drawH * 0.72f,
            ),
            radius = drawH * 0.72f,
            center = Offset(cx, cy),
        )
        translate(cx, cy) {
            rotate(tilt, Offset(0f, drawH * 0.35f)) {
                drawImage(
                    image = kodama,
                    dstOffset = IntOffset(-drawW / 2, -drawH / 2),
                    dstSize = IntSize(drawW, drawH),
                    alpha = 0.94f,
                )
            }
        }
    }
}

private fun DrawScope.drawGhibliPlantedHabit(
    slot: PlantSlot,
    bitmap: ImageBitmap,
    potStyle: PotStyle,
    accentColor: Color,
    selected: Boolean,
    doneToday: Boolean,
    sway: Float,
    waterBounce: Float = 0f,
    simTimeSec: Float = 0f,
    phase: Float,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val cx = slot.xFrac * w
    val baseY = slot.yFrac * h
    val stage = slot.plant.stage
    val targetH = h * slot.sizeFrac * plantStageScale(stage)
    val aspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
    val drawH = targetH.roundToInt().coerceAtLeast(28)
    val drawW = (targetH * aspect).roundToInt().coerceAtLeast(28)

    // Master-tier visual auras (Level 13 GOLDEN warm radiance / Level 14 STARRY celestial halo!)
    if (stage >= PlantStage.GOLDEN) {
        val auraPulse = 0.76f + 0.24f * sin(simTimeSec * 2.2f + slot.xFrac * 5f)
        val auraColor = if (stage == PlantStage.STARRY) Color(0xFFD8C2FF) else Color(0xFFFFE57F)
        drawCircle(
            Brush.radialGradient(
                0f to auraColor.copy(alpha = 0.34f * auraPulse),
                0.6f to auraColor.copy(alpha = 0.12f * auraPulse),
                1f to Color.Transparent,
                center = Offset(cx, baseY - drawH * 0.50f),
                radius = drawW * 0.78f,
            ),
            radius = drawW * 0.78f,
            center = Offset(cx, baseY - drawH * 0.50f),
        )
    }

    drawOval(
        Brush.radialGradient(
            0f to Color(0xFF152014).copy(alpha = 0.38f),
            0.7f to Color(0xFF152014).copy(alpha = 0.14f),
            1f to Color.Transparent,
            center = Offset(cx, baseY - drawH * 0.06f),
            radius = drawW * 0.52f,
        ),
        topLeft = Offset(cx - drawW * 0.52f, baseY - drawH * 0.16f),
        size = Size(drawW * 1.04f, drawH * 0.22f),
    )

    if (potStyle != PotStyle.ACCENT) {
        val rimColor = when (potStyle) {
            PotStyle.TERRACOTTA -> Color(0xFFC96F4B)
            PotStyle.CERAMIC -> Color(0xFFF2ECE6)
            PotStyle.BAMBOO -> Color(0xFFBA9258)
            PotStyle.GOLDEN -> Color(0xFFE2AE3E)
            PotStyle.ACCENT -> Color.Transparent
        }
        drawOval(
            rimColor.copy(alpha = 0.85f),
            Offset(cx - drawW * 0.38f, baseY - drawH * 0.13f),
            Size(drawW * 0.76f, drawH * 0.18f),
            style = Stroke(width = 3.2.dp.toPx()),
        )
    }

    if (selected) {
        drawOval(
            Color(0xFFFFF4C2).copy(alpha = 0.72f),
            Offset(cx - drawW * 0.45f, baseY - drawH * 0.15f),
            Size(drawW * 0.90f, drawH * 0.22f),
            style = Stroke(2.2.dp.toPx()),
        )
    }

    val swayDeg = sway * (if (stage >= PlantStage.LEAVES) 1.85f else 0.85f)
    scale(scaleX = 1f - waterBounce * 0.6f, scaleY = 1f + waterBounce, pivot = Offset(cx, baseY)) {
        rotate(swayDeg, pivot = Offset(cx, baseY)) {
            drawImage(
                image = bitmap,
                dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (baseY - drawH).roundToInt()),
                dstSize = IntSize(drawW, drawH),
                colorFilter = colorFilter,
            )
        }
    }

    // Visual evolution for EVERY species: Levels 6+ sprout companion wildflowers around the base in the habit's accent color!
    if (stage >= PlantStage.OPENING) {
        val budCount = if (stage >= PlantStage.MEADOW) 5 else 3
        for (b in 0 until budCount) {
            val spread = (b - (budCount - 1) / 2f) * (drawW * 0.19f)
            val bx = cx + spread
            val by = baseY - (if (b % 2 == 0) 4f else 8f).dp.toPx()
            val swayOff = sway * 1.4.dp.toPx()
            drawCircle(accentColor.copy(alpha = 0.90f), 2.8.dp.toPx(), Offset(bx + swayOff, by))
            drawCircle(Color(0xFFFFF8DC).copy(alpha = 0.95f), 1.1.dp.toPx(), Offset(bx + swayOff, by))
        }
    }

    // Levels 10+ (MEADOW / BUTTERFLY / SWARM+): dedicated tiny fluttering petal-butterfly orbiting THIS plant!
    if (stage >= PlantStage.MEADOW) {
        val orbitA = simTimeSec * 1.55f + slot.xFrac * 8f
        val mx = cx + cos(orbitA) * drawW * 0.44f
        val my = baseY - drawH * 0.68f + sin(orbitA * 2f) * 7.dp.toPx()
        val wingFlap = 0.45f + 0.55f * kotlin.math.abs(sin(simTimeSec * 14f + slot.xFrac * 5f))
        val wingColor = if (stage >= PlantStage.GOLDEN) Color(0xFFFFE082) else accentColor.copy(alpha = 0.92f)
        drawOval(wingColor, Offset(mx - 4.dp.toPx() * wingFlap, my - 2.5.dp.toPx()), Size(4.dp.toPx() * wingFlap, 4.dp.toPx()))
        drawOval(wingColor, Offset(mx, my - 2.5.dp.toPx()), Size(4.dp.toPx() * wingFlap, 4.dp.toPx()))
    }

    // Subtle sunlit shimmer on plants watered today or top-tier GOLDEN / STARRY orbiting stars!
    if (doneToday || stage >= PlantStage.GOLDEN) {
        val count = when (stage) {
            PlantStage.STARRY -> 5
            PlantStage.GOLDEN -> 4
            else -> 2
        }
        val sparkColor = if (stage == PlantStage.STARRY) Color(0xFFE8DCFF) else Color(0xFFFFE57F)
        for (i in 0 until count) {
            val angle = phase * 2.0 * PI + i * (2.0 * PI / count)
            val sx = cx + cos(angle).toFloat() * drawW * 0.36f
            val sy = baseY - drawH * (0.48f + 0.22f * sin(angle * 1.5).toFloat())
            val alpha = 0.35f + 0.55f * ((sin(phase * 8.0 * PI + i).toFloat() + 1f) / 2f)
            drawCircle(sparkColor.copy(alpha = alpha * 0.48f), 4.dp.toPx(), Offset(sx, sy))
            if (stage == PlantStage.STARRY) {
                val arm = 3.2.dp.toPx() * alpha
                drawLine(Color.White.copy(alpha = alpha), Offset(sx - arm, sy), Offset(sx + arm, sy), 1.dp.toPx())
                drawLine(Color.White.copy(alpha = alpha), Offset(sx, sy - arm), Offset(sx, sy + arm), 1.dp.toPx())
            } else {
                drawCircle(Color(0xFFFFFBE0).copy(alpha = alpha), 1.6.dp.toPx(), Offset(sx, sy))
            }
        }
    }
}

private fun DrawScope.drawSeasonalParticles(
    season: GardenSeason,
    richness: Float,
    bloomed: Boolean,
    phase: Float,
) {
    val w = size.width
    val h = size.height
    when (season) {
        GardenSeason.SPRING, GardenSeason.REAL_TIME -> {
            val count = if (bloomed) (7 + (richness * 7).roundToInt()) else 3
            val pink = Color(0xFFFFD6E5)
            for (i in 0 until count) {
                val t = (phase * 1.4f + i * 0.145f) % 1f
                val px = w * ((0.04f + i * 0.09f + t * 0.72f) % 1.04f)
                val py = h * (0.04f + t * 0.82f) + sin(t * 7.0 * PI + i).toFloat() * 9.dp.toPx()
                val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f) * 0.85f
                rotate(t * 290f + i * 42f, Offset(px, py)) {
                    drawOval(pink.copy(alpha = alpha), Offset(px - 3.2.dp.toPx(), py - 1.8.dp.toPx()), Size(6.4.dp.toPx(), 3.6.dp.toPx()))
                }
            }
        }
        GardenSeason.AUTUMN -> {
            val leafColors = listOf(Color(0xFFD94A2B), Color(0xFFE87A24), Color(0xFFF0B434))
            for (i in 0 until 12) {
                val t = (phase * 1.3f + i * 0.11f) % 1f
                val px = w * ((0.03f + i * 0.085f + t * 0.65f) % 1.04f)
                val py = h * (0.02f + t * 0.88f) + sin(t * 6.0 * PI + i).toFloat() * 10.dp.toPx()
                val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f) * 0.90f
                val tint = leafColors[i % leafColors.size].copy(alpha = alpha)
                rotate(t * 320f + i * 35f, Offset(px, py)) {
                    drawOval(tint, Offset(px - 4.dp.toPx(), py - 2.2.dp.toPx()), Size(8.dp.toPx(), 4.4.dp.toPx()))
                }
            }
        }
        GardenSeason.WINTER -> {
            for (i in 0 until 22) {
                val t = (phase * 1.6f + i * 0.073f) % 1f
                val px = w * ((0.02f + i * 0.048f + sin(t * 4.0 * PI + i).toFloat() * 0.04f) % 1f)
                val py = h * (t * 0.96f)
                val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f) * 0.82f
                val r = (1.6f + (i % 3) * 0.8f).dp.toPx()
                drawCircle(Color.White.copy(alpha = alpha), r, Offset(px, py))
            }
        }
        GardenSeason.SUMMER -> {
            for (i in 0 until 8) {
                val t = (phase * 1.1f + i * 0.15f) % 1f
                val px = w * ((0.10f + i * 0.11f + cos(t * 2.0 * PI + i).toFloat() * 0.06f) % 1f)
                val py = h * (0.20f + ((t + i * 0.13f) % 0.65f))
                val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f) * 0.55f
                drawCircle(Color(0xFFFFF6C2).copy(alpha = alpha), 2.dp.toPx(), Offset(px, py))
            }
        }
    }
}

private fun DrawScope.drawRealisticButterflies(
    butterflyOpen: ImageBitmap,
    butterflyFlap: ImageBitmap,
    agents: List<LiveButterflyAgent>,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height

    agents.forEach { b ->
        val wingWave = sin(b.wingPhase)
        val useFlap = wingWave > 0.05f
        val bmp = if (useFlap) butterflyFlap else butterflyOpen
        val drawW = (w * (if (useFlap) 0.058f else 0.064f)).roundToInt().coerceAtLeast(16)
        val drawH = (drawW * bmp.height.toFloat() / bmp.width.toFloat()).roundToInt().coerceAtLeast(12)
        val liftBob = if (useFlap) -2.4.dp.toPx() else 1.2.dp.toPx()
        val x = w * b.x
        val y = h * b.y + liftBob
        val flipX = if (b.facingRight) 1f else -1f
        val squashX = 0.84f + 0.16f * kotlin.math.abs(wingWave)
        val pitchDeg = (b.vy * 180f).coerceIn(-18f, 18f)

        translate(x, y) {
            scale(scaleX = flipX * squashX, scaleY = 1f, pivot = Offset.Zero) {
                rotate(pitchDeg, Offset.Zero) {
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset(-drawW / 2, -drawH / 2),
                        dstSize = IntSize(drawW, drawH),
                        colorFilter = colorFilter,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawFireflies(phase: Float) {
    val w = size.width
    val h = size.height
    val seeds = listOf(0.18f to 0.54f, 0.36f to 0.48f, 0.62f to 0.52f, 0.78f to 0.64f, 0.28f to 0.75f, 0.56f to 0.68f)
    seeds.forEachIndexed { i, (sx, sy) ->
        val angle = phase * 2.0 * PI + i * 1.2
        val x = w * sx + cos(angle).toFloat() * 14.dp.toPx()
        val y = h * sy + sin(angle * 1.5).toFloat() * 9.dp.toPx()
        val glow = 0.25f + 0.75f * ((sin(phase * 8.0 * PI + i * 1.7).toFloat() + 1f) / 2f)
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFFFF8C4).copy(alpha = glow),
                0.4f to Color(0xFFFFE066).copy(alpha = 0.42f * glow),
                1f to Color.Transparent,
                center = Offset(x, y),
                radius = 9.dp.toPx(),
            ),
            radius = 9.dp.toPx(),
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawSparkles(phase: Float, nightMode: Boolean) {
    val w = size.width
    val h = size.height
    val starColor = if (nightMode) Color.White else Color(0xFFFFE066)
    listOf(0.22f to 0.28f, 0.48f to 0.24f, 0.72f to 0.30f, 0.16f to 0.70f, 0.84f to 0.72f).forEachIndexed { idx, (sx, sy) ->
        val pulse = 0.35f + 0.65f * ((sin(phase * 6.0 * PI + idx * 1.4).toFloat() + 1f) / 2f)
        val at = Offset(w * sx, h * sy)
        val arm = 4.5.dp.toPx() * pulse
        repeat(4) { r ->
            rotate(45f * r, at) {
                drawLine(starColor.copy(alpha = pulse), at - Offset(0f, arm), at + Offset(0f, arm), 1.3.dp.toPx())
            }
        }
    }
}

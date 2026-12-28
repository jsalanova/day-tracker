package com.diaadia.app.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.diaadia.app.R
import com.diaadia.app.data.Mood
import com.diaadia.app.logic.CreatureBehavior
import com.diaadia.app.logic.GardenBackdrop
import com.diaadia.app.logic.GardenSeason
import com.diaadia.app.logic.GardenSoundEngine
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.HabitPlantSpecies
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.JapaneseGardenState
import com.diaadia.app.logic.LivingKitsuneState
import com.diaadia.app.logic.LunarPhaseInfo
import com.diaadia.app.logic.PlantStage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ── Per-habit plant species, custom garden order, audio & Tamagotchi care ─────

private fun Context.habitSpeciesPrefs() = getSharedPreferences("garden_habit_species", Context.MODE_PRIVATE)

internal fun Context.allHabitPlantSpecies(): Map<Long, HabitPlantSpecies> {
    val sp = habitSpeciesPrefs()
    return sp.all.mapNotNull { (k, v) ->
        val id = k.removePrefix("h_").toLongOrNull() ?: return@mapNotNull null
        val species = HabitPlantSpecies.entries.firstOrNull { it.name == v } ?: return@mapNotNull null
        id to species
    }.toMap()
}

internal fun Context.saveHabitPlantSpecies(habitId: Long, species: HabitPlantSpecies) {
    habitSpeciesPrefs().edit().putString("h_$habitId", species.name).apply()
}

internal fun Context.observeHabitPlantSpecies() = callbackFlow {
    val prefs = habitSpeciesPrefs()
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(allHabitPlantSpecies()) }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    trySend(allHabitPlantSpecies())
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}.distinctUntilChanged()

private fun Context.gardenExtraPrefs() = getSharedPreferences("garden_tamagotchi", Context.MODE_PRIVATE)

internal fun Context.gardenPlantOrder(): List<Long> =
    gardenExtraPrefs().getString("plant_order", "").orEmpty()
        .split(",")
        .mapNotNull { it.toLongOrNull() }

internal fun Context.saveGardenPlantOrder(ids: List<Long>) {
    gardenExtraPrefs().edit().putString("plant_order", ids.joinToString(",")).apply()
}

internal fun Context.observeGardenPlantOrder() = callbackFlow {
    val prefs = gardenExtraPrefs()
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(gardenPlantOrder()) }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    trySend(gardenPlantOrder())
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}.distinctUntilChanged()

internal fun Context.gardenCareCountToday(today: Long): Int {
    val sp = gardenExtraPrefs()
    return if (sp.getLong("care_day", -1L) == today) sp.getInt("care_count", 0) else 0
}

internal fun Context.incrementGardenCareToday(today: Long): Int {
    val sp = gardenExtraPrefs()
    val next = if (sp.getLong("care_day", -1L) == today) sp.getInt("care_count", 0) + 1 else 1
    sp.edit().putLong("care_day", today).putInt("care_count", next).apply()
    return next
}

internal fun Context.gardenAudioEnabled(): Boolean = gardenExtraPrefs().getBoolean("audio_enabled", false)

internal fun Context.saveGardenAudioEnabled(enabled: Boolean) {
    gardenExtraPrefs().edit().putBoolean("audio_enabled", enabled).apply()
}

@DrawableRes
internal fun habitSpeciesDrawable(species: HabitPlantSpecies, stage: PlantStage): Int {
    if (stage == PlantStage.SEED || stage == PlantStage.SPROUT) return R.drawable.garden_plant_1
    return when (species) {
        HabitPlantSpecies.BONSAI -> R.drawable.garden_species_bonsai
        HabitPlantSpecies.BAMBOO -> R.drawable.garden_species_bamboo
        HabitPlantSpecies.CAMELLIA -> R.drawable.garden_species_camellia
        HabitPlantSpecies.SAKURA -> R.drawable.garden_species_sakura
        HabitPlantSpecies.LAVENDER -> R.drawable.garden_species_lavender
        HabitPlantSpecies.SUNFLOWER -> R.drawable.garden_species_sunflower
        HabitPlantSpecies.CLASSIC, HabitPlantSpecies.AUTO -> plantStageDrawable(stage)
    }
}

internal fun companionPetMessage(companionName: String, streak: Int, allDone: Boolean): String = when {
    allDone -> "$companionName salta feliz: ¡todo regado hoy! 💖"
    streak >= 7 -> "$companionName celebra tu racha de $streak días ✨"
    else -> listOf(
        "$companionName te envía calma para hoy 🍃",
        "$companionName disfruta del estanque contigo ✨",
        "Paso a paso florece todo el jardín 🌸",
    )[(System.currentTimeMillis() / 1000L % 3).toInt().coerceIn(0, 2)]
}

// ── Living Tamagotchi Kitsune (walks, flips direction, trots, naps with Zzz) ─

internal fun DrawScope.drawLivingKitsuneSprite(
    bitmap: ImageBitmap,
    state: LivingKitsuneState,
    simTimeSec: Float,
    nightMode: Boolean,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val cx = state.xFrac * w
    val groundY = state.yFrac * h

    val strideBounce = when (state.behavior) {
        CreatureBehavior.WALKING -> abs(sin(state.walkPhase)) * h * 0.018f
        CreatureBehavior.HAPPY -> abs(sin(state.walkPhase)) * h * 0.042f
        else -> 0f
    }
    val tiltAngle = when (state.behavior) {
        CreatureBehavior.WALKING -> sin(state.walkPhase) * 4.2f
        CreatureBehavior.HAPPY -> sin(state.walkPhase * 1.2f) * 6.5f
        else -> sin(simTimeSec * 1.6f) * 0.9f
    }
    val breatheScaleY = if (state.behavior == CreatureBehavior.NAPPING) {
        1f + sin(simTimeSec * 1.8f) * 0.032f
    } else 1f
    val drawW = (w * 0.142f).roundToInt().coerceAtLeast(38)
    val drawH = (drawW * bitmap.height.toFloat() / bitmap.width.toFloat()).roundToInt().coerceAtLeast(34)

    // Soft dust/grass puff behind paws while trotting
    if (state.behavior == CreatureBehavior.WALKING) {
        val dirSign = if (state.facingRight) -1f else 1f
        val puffPhase = (state.walkPhase % PI.toFloat()) / PI.toFloat()
        val px = cx + dirSign * (drawW * 0.34f + puffPhase * 14f)
        val py = groundY - puffPhase * 8f
        drawCircle(
            Color(0xFFFFF8E8).copy(alpha = (1f - puffPhase) * 0.38f),
            radius = (2.5f + puffPhase * 3.5f).dp.toPx(),
            center = Offset(px, py),
        )
    }

    // Ground shadow
    val shadowScale = (1f - strideBounce / (h * 0.08f)).coerceIn(0.65f, 1f)
    drawOval(
        Color(0xFF152014).copy(alpha = 0.28f * shadowScale),
        Offset(cx - drawW * 0.44f * shadowScale, groundY - drawH * 0.11f),
        Size(drawW * 0.88f * shadowScale, drawH * 0.22f * shadowScale),
    )

    if (nightMode || state.behavior == CreatureBehavior.HAPPY) {
        val glowAlpha = if (state.behavior == CreatureBehavior.HAPPY) 0.34f else 0.24f
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFFFE9A8).copy(alpha = glowAlpha), Color.Transparent),
                Offset(cx, groundY - drawH * 0.48f - strideBounce),
                drawW * 0.85f,
            ),
            radius = drawW * 0.85f,
            center = Offset(cx, groundY - drawH * 0.48f - strideBounce),
        )
    }

    val pivot = Offset(cx, groundY - strideBounce)
    // Original sprite faces right-ish; flip X when walking/facing left!
    val flipX = if (state.facingRight) 1f else -1f
    scale(scaleX = flipX, scaleY = breatheScaleY, pivot = pivot) {
        rotate(tiltAngle, pivot = pivot) {
            drawImage(
                image = bitmap,
                dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (groundY - drawH - strideBounce).roundToInt()),
                dstSize = IntSize(drawW, drawH),
                colorFilter = colorFilter,
            )
        }
    }

    // Floating Zzz sleep indicator when napping!
    if (state.behavior == CreatureBehavior.NAPPING) {
        drawSleepZzz(cx + drawW * 0.18f, groundY - drawH * 0.88f, simTimeSec, nightMode)
    }
}

internal fun DrawScope.drawSleepZzz(startX: Float, startY: Float, simTimeSec: Float, nightMode: Boolean) {
    val color = if (nightMode) Color(0xFFD8E6FF) else Color(0xFF4A5D52)
    for (i in 0 until 3) {
        val t = ((simTimeSec * 0.45f + i * 0.33f) % 1f)
        val x = startX + t * 18.dp.toPx() + sin(t * 5f + i) * 3.dp.toPx()
        val y = startY - t * 26.dp.toPx()
        val alpha = (sin(t * PI.toFloat()) * 0.85f).coerceIn(0f, 1f)
        val sz = (3.5f + t * 3.5f).dp.toPx()
        // Crisp tiny "Z" stroke
        val zPath = Path().apply {
            moveTo(x - sz, y - sz)
            lineTo(x + sz, y - sz)
            lineTo(x - sz, y + sz)
            lineTo(x + sz, y + sz)
        }
        drawPath(zPath, color.copy(alpha = alpha), style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
    }
}

// ── Autonomous Hopping Frog, Swaying Fūrin & Zen Cairn ────────────────────────

internal fun DrawScope.drawPondFrogSprite(
    bitmap: ImageBitmap,
    xFrac: Float,
    yFrac: Float,
    simTimeSec: Float,
    hopProgress: Float,
    facingRight: Boolean,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val cx = w * xFrac
    val padY = h * yFrac
    val bob = sin(simTimeSec * 2.2f) * 1.8f
    val drawW = (w * 0.115f).roundToInt().coerceAtLeast(30)
    val drawH = (drawW * bitmap.height.toFloat() / bitmap.width.toFloat()).roundToInt().coerceAtLeast(22)

    if (hopProgress < 1f) {
        val ringR = drawW * (0.45f + hopProgress * 0.90f)
        drawOval(
            Color.White.copy(alpha = (1f - hopProgress) * 0.65f),
            Offset(cx - ringR, padY - ringR * 0.36f),
            Size(ringR * 2f, ringR * 0.72f),
            style = Stroke(width = 1.6.dp.toPx()),
        )
    }

    val hopY = if (hopProgress < 1f) sin(hopProgress * PI.toFloat()) * h * 0.056f else 0f
    drawOval(
        Color(0xFF0F261F).copy(alpha = 0.24f),
        Offset(cx - drawW * 0.46f, padY - drawH * 0.18f + bob),
        Size(drawW * 0.92f, drawH * 0.32f),
    )
    scale(scaleX = if (facingRight) -1f else 1f, scaleY = 1f, pivot = Offset(cx, padY)) {
        drawImage(
            image = bitmap,
            dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (padY - drawH * 0.78f + bob - hopY).roundToInt()),
            dstSize = IntSize(drawW, drawH),
            colorFilter = colorFilter,
        )
    }
}

internal fun DrawScope.drawFurinSprite(
    bitmap: ImageBitmap,
    windGust: Float,
    chimeProgress: Float,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val anchor = Offset(w * 0.255f, h * 0.155f)
    val extraSwing = if (chimeProgress < 1f) sin(chimeProgress * 6f * PI.toFloat()) * (1f - chimeProgress) * 18f else 0f
    val angle = windGust * 6.5f + extraSwing
    val drawH = (h * 0.155f).roundToInt().coerceAtLeast(42)
    val drawW = (drawH * bitmap.width.toFloat() / bitmap.height.toFloat()).roundToInt().coerceAtLeast(18)

    rotate(angle, pivot = anchor) {
        drawImage(
            image = bitmap,
            dstOffset = IntOffset((anchor.x - drawW / 2f).roundToInt(), anchor.y.roundToInt()),
            dstSize = IntSize(drawW, drawH),
            colorFilter = colorFilter,
        )
    }

    if (chimeProgress < 1f) {
        val alpha = (1f - chimeProgress) * 0.9f
        for (i in 0..3) {
            val dx = (i - 1.5f) * drawW * 0.65f
            val dy = -chimeProgress * drawH * (0.45f + i * 0.08f)
            drawCircle(Color(0xFFFFF4B8).copy(alpha = alpha), 3.dp.toPx(), Offset(anchor.x + dx, anchor.y + drawH * 0.4f + dy))
        }
    }
}

internal fun DrawScope.drawZenCairnSprite(
    bitmap: ImageBitmap,
    stones: Int,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.91f
    val baseY = h * 0.685f
    val scaleBonus = 0.85f + ((stones - 2).coerceIn(0, 3) * 0.08f)
    val drawW = (w * 0.092f * scaleBonus).roundToInt().coerceAtLeast(26)
    val drawH = (drawW * bitmap.height.toFloat() / bitmap.width.toFloat()).roundToInt().coerceAtLeast(26)

    drawOval(
        Color(0xFF152014).copy(alpha = 0.25f),
        Offset(cx - drawW * 0.45f, baseY - drawH * 0.10f),
        Size(drawW * 0.90f, drawH * 0.20f),
    )
    drawImage(
        image = bitmap,
        dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (baseY - drawH).roundToInt()),
        dstSize = IntSize(drawW, drawH),
        colorFilter = colorFilter,
    )
}

// ── 16-Atmosphere Dynamic Lighting, Clouds, Sky Birds, Water Shimmer & Leaves ─

internal fun DrawScope.drawSeasonalTimeOfDayAtmosphere(
    effectiveSeason: GardenSeason,
    effectiveBackdrop: GardenBackdrop,
    lunarPhase: LunarPhaseInfo,
    simTimeSec: Float,
) {
    val w = size.width
    val h = size.height
    val isSeasonalBg = effectiveSeason == GardenSeason.AUTUMN || effectiveSeason == GardenSeason.WINTER
    when (effectiveBackdrop) {
        GardenBackdrop.NIGHT -> {
            // Apply moonlit indigo grading over Autumn/Winter backgrounds so Winter Night & Autumn Night keep snow/maples!
            if (isSeasonalBg) {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color(0x9E0D1736),
                        0.45f to Color(0x78132248),
                        1f to Color(0x660B152C),
                    ),
                    size = Size(w, h),
                )
            }
            // Real Lunar Phase Moon glow + pond reflection!
            val moonX = w * 0.72f
            val moonY = h * 0.16f
            val moonR = w * (if (lunarPhase.isFullMoon) 0.055f else 0.042f)
            val glowR = moonR * (if (lunarPhase.isFullMoon) 3.4f else 2.2f)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFFFF8DC).copy(alpha = 0.22f + lunarPhase.illumination * 0.22f), Color.Transparent),
                    Offset(moonX, moonY),
                    glowR,
                ),
                radius = glowR,
                center = Offset(moonX, moonY),
            )
            // Shimmering moon reflection on the pond surface
            val shimmer = 0.14f + 0.08f * sin(simTimeSec * 2.5f)
            for (band in 0 until 5) {
                val by = h * (0.56f + band * 0.025f)
                val bw = w * (0.09f - band * 0.011f)
                val bx = w * 0.58f + sin(simTimeSec * 2.1f + band * 1.1f) * 6f
                drawOval(
                    Color(0xFFFFF6D6).copy(alpha = shimmer * (0.5f + lunarPhase.illumination * 0.5f)),
                    Offset(bx - bw / 2f, by),
                    Size(bw, 3.dp.toPx()),
                )
            }
        }
        GardenBackdrop.SUNSET -> {
            if (isSeasonalBg) {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color(0x66D96B38),
                        0.42f to Color(0x45F29E52),
                        1f to Color(0x284D2230),
                    ),
                    size = Size(w, h),
                )
            }
        }
        GardenBackdrop.DAWN -> {
            if (isSeasonalBg) {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color(0x45F7B7A3),
                        0.45f to Color(0x30FCE2C2),
                        1f to Color.Transparent,
                    ),
                    size = Size(w, h),
                )
            }
            drawMorningMist(simTimeSec * 0.05f)
        }
        else -> Unit
    }
}

internal fun DrawScope.drawDriftingClouds(simTimeSec: Float, nightMode: Boolean, sunsetMode: Boolean) {
    val w = size.width
    val h = size.height
    val cloudColor = when {
        nightMode -> Color(0xFF9EB4D8).copy(alpha = 0.11f)
        sunsetMode -> Color(0xFFFFD4B2).copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.24f)
    }
    for (i in 0 until 3) {
        val speed = 0.012f + i * 0.004f
        val x = (((simTimeSec * speed + i * 0.36f) % 1.35f) - 0.18f) * w
        val y = h * (0.10f + i * 0.075f)
        val cw = w * (0.24f - i * 0.03f)
        val ch = cw * 0.32f
        drawOval(cloudColor, Offset(x, y), Size(cw, ch))
        drawOval(cloudColor, Offset(x + cw * 0.22f, y - ch * 0.30f), Size(cw * 0.62f, ch * 0.95f))
    }
}

internal fun DrawScope.drawDistantSkyBirds(simTimeSec: Float, nightMode: Boolean) {
    if (nightMode) return
    val w = size.width
    val h = size.height
    // A small flock of 3 birds glides smoothly across the far sky every ~28 seconds
    val cycle = (simTimeSec % 28f) / 28f
    if (cycle > 0.55f) return
    val t = cycle / 0.55f
    val leadX = w * (-0.08f + t * 1.18f)
    val leadY = h * (0.22f - sin(t * PI.toFloat()) * 0.06f)
    val birdColor = Color(0xFF3E4E56).copy(alpha = (sin(t * PI.toFloat()) * 0.62f).coerceIn(0f, 0.62f))
    val offsets = listOf(Offset(0f, 0f), Offset(-18f, 10f), Offset(-32f, -6f))
    offsets.forEachIndexed { idx, off ->
        val bx = leadX + off.x
        val by = leadY + off.y + sin(simTimeSec * 3f + idx) * 2f
        val flap = sin(simTimeSec * 7.5f + idx * 1.2f) * 4.5f
        val wing = 6.5.dp.toPx()
        val p = Path().apply {
            moveTo(bx - wing, by - flap)
            quadraticTo(bx - wing * 0.4f, by - 3.dp.toPx(), bx, by)
            quadraticTo(bx + wing * 0.4f, by - 3.dp.toPx(), bx + wing, by - flap)
        }
        drawPath(p, birdColor, style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round))
    }
}

internal fun DrawScope.drawPondShimmerAndBubbles(simTimeSec: Float, nightMode: Boolean, sunsetMode: Boolean) {
    val w = size.width
    val h = size.height
    val glintColor = when {
        nightMode -> Color(0xFFD6E8FF)
        sunsetMode -> Color(0xFFFFD8A8)
        else -> Color.White
    }
    // Gentle sparkling water glints across the pond
    for (i in 0 until 7) {
        val sparkle = ((sin(simTimeSec * (1.8f + i * 0.35f) + i * 1.9f) + 1f) * 0.5f)
        val alpha = sparkle * sparkle * 0.34f
        val gx = w * (0.24f + ((i * 19) % 52) / 100f)
        val gy = h * (0.54f + ((i * 13) % 16) / 100f)
        val gw = (10f + sparkle * 10f).dp.toPx()
        drawOval(glintColor.copy(alpha = alpha), Offset(gx - gw / 2f, gy), Size(gw, 1.8.dp.toPx()))
    }
    // Occasional tiny koi air bubbles popping up
    for (b in 0 until 3) {
        val bt = ((simTimeSec * 0.32f + b * 0.37f) % 1f)
        val bx = w * (0.38f + b * 0.14f) + sin(bt * 6f + b) * 4f
        val by = h * (0.65f - bt * 0.06f)
        val bAlpha = sin(bt * PI.toFloat()) * 0.48f
        drawCircle(Color.White.copy(alpha = bAlpha), (1.8f + bt * 1.4f).dp.toPx(), Offset(bx, by), style = Stroke(width = 0.9.dp.toPx()))
    }
}

internal fun DrawScope.drawFloatingAutumnLeaves(simTimeSec: Float) {
    val w = size.width
    val h = size.height
    val colors = listOf(Color(0xFFD94F30), Color(0xFFE88A2E), Color(0xFFC43B2B))
    for (i in 0 until 4) {
        val t = ((simTimeSec * 0.025f + i * 0.27f) % 1f)
        val lx = w * (0.24f + t * 0.48f)
        val ly = h * (0.56f + (i % 3) * 0.045f) + sin(simTimeSec * 1.4f + i) * 3f
        rotate(sin(simTimeSec * 0.9f + i) * 28f + i * 40f, pivot = Offset(lx, ly)) {
            drawOval(colors[i % colors.size].copy(alpha = 0.85f), Offset(lx - 5.dp.toPx(), ly - 2.8.dp.toPx()), Size(10.dp.toPx(), 5.6.dp.toPx()))
        }
    }
}

internal fun DrawScope.drawWinterFrostAndParallaxSnow(simTimeSec: Float, windGust: Float) {
    val w = size.width
    val h = size.height
    // Subtle translucent frost glint along pond edges
    drawOval(
        Color(0xFFE6F6FF).copy(alpha = 0.14f),
        Offset(w * 0.14f, h * 0.50f),
        Size(w * 0.72f, h * 0.24f),
        style = Stroke(width = 6.dp.toPx()),
    )
    // Foreground larger soft bokeh snow flakes moving with wind gust
    for (i in 0 until 14) {
        val speed = 0.09f + (i % 4) * 0.025f
        val y = (((simTimeSec * speed + i * 0.17f) % 1.15f) - 0.08f) * h
        val x = (((i * 0.13f + simTimeSec * (0.015f + windGust * 0.018f)) % 1.12f + 1.12f) % 1.12f - 0.06f) * w
        val r = (2.2f + (i % 3) * 1.2f).dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.72f), r, Offset(x, y))
    }
}

internal fun DrawScope.drawSakuraPetalBurst(season: GardenSeason, progress: Float, windGust: Float) {
    if (progress >= 1f) return
    val w = size.width
    val h = size.height
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val palette = when (season) {
        GardenSeason.AUTUMN -> listOf(Color(0xFFE06338), Color(0xFFF2A43A), Color(0xFFC43D32))
        GardenSeason.WINTER -> listOf(Color.White, Color(0xFFE6F4FF))
        else -> listOf(Color(0xFFFFB7CE), Color(0xFFFFD6E5), Color(0xFFFF96B7))
    }
    for (i in 0 until 24) {
        val seed = i * 1.37f
        val startX = w * (0.06f + ((i * 37) % 42) / 100f)
        val startY = h * (0.05f + ((i * 23) % 24) / 100f)
        val x = startX + progress * w * (0.18f + windGust * 0.09f + (i % 5) * 0.04f) + sin(progress * 8f + seed) * 14f
        val y = startY + progress * h * (0.48f + (i % 4) * 0.07f)
        val c = palette[i % palette.size].copy(alpha = alpha * 0.92f)
        rotate(progress * 260f + i * 28f, pivot = Offset(x, y)) {
            drawOval(c, Offset(x - 5.dp.toPx(), y - 3.dp.toPx()), Size(10.dp.toPx(), 6.dp.toPx()))
        }
    }
}

internal fun DrawScope.drawKoiFoodPellets(xFrac: Float, yFrac: Float, progress: Float) {
    if (progress >= 1f) return
    val w = size.width
    val h = size.height
    val cx = xFrac * w
    val cy = yFrac * h
    val alpha = (1f - progress * 0.85f).coerceIn(0f, 1f)
    val offsets = listOf(Offset(-14f, -6f), Offset(10f, -8f), Offset(-4f, 8f), Offset(16f, 6f), Offset(-12f, 10f))
    offsets.forEachIndexed { idx, off ->
        val px = cx + off.x * (0.6f + progress * 0.5f)
        val py = cy + off.y * (0.6f + progress * 0.5f)
        drawCircle(Color(0xFFD99A4E).copy(alpha = alpha), 3.dp.toPx(), Offset(px, py))
        val ring = (4f + progress * 22f + idx * 3f)
        drawOval(
            Color.White.copy(alpha = alpha * 0.45f),
            Offset(px - ring, py - ring * 0.42f),
            Size(ring * 2f, ring * 0.84f),
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

internal fun DrawScope.drawCompanionReaction(xFrac: Float, yFrac: Float, progress: Float) {
    if (progress >= 1f) return
    val cx = xFrac * size.width
    val cy = yFrac * size.height
    val alpha = (1f - progress).coerceIn(0f, 1f)
    for (i in 0..3) {
        val dx = (i - 1.5f) * 14.dp.toPx() + sin(progress * 6f + i) * 5.dp.toPx()
        val dy = -progress * 44.dp.toPx() - i * 6.dp.toPx()
        drawCircle(
            (if (i % 2 == 0) Color(0xFFFF7AA2) else Color(0xFFFFE082)).copy(alpha = alpha),
            radius = (4.5f - progress * 1.5f).dp.toPx(),
            center = Offset(cx + dx, cy + dy),
        )
    }
}

internal fun DrawScope.drawMorningMist(phase: Float) {
    val w = size.width
    val h = size.height
    val shift = sin(phase * 2f * PI.toFloat()) * w * 0.06f
    drawOval(
        Brush.radialGradient(listOf(Color(0xFFFFF5E8).copy(alpha = 0.24f), Color.Transparent), Offset(w * 0.35f + shift, h * 0.56f), w * 0.45f),
        Offset(-w * 0.1f + shift, h * 0.44f),
        Size(w * 0.9f, h * 0.24f),
    )
    drawOval(
        Brush.radialGradient(listOf(Color(0xFFFFF5E8).copy(alpha = 0.20f), Color.Transparent), Offset(w * 0.72f - shift, h * 0.62f), w * 0.42f),
        Offset(w * 0.28f - shift, h * 0.52f),
        Size(w * 0.85f, h * 0.20f),
    )
}

// ── Fullscreen Immersive Zen Mode Dialog (with Audio toggle!) ─────────────────

@Composable
internal fun ZenGardenFullscreenDialog(
    stats: List<HabitStats>,
    gardenState: JapaneseGardenState,
    style: GardenStyle,
    habitSpecies: Map<Long, HabitPlantSpecies>,
    todayMood: Mood?,
    vacationPaused: Boolean,
    allDoneToday: Boolean,
    heroAvatar: String,
    heroLevel: Int,
    audioEnabled: Boolean,
    onToggleAudio: () -> Unit,
    onDismiss: () -> Unit,
) {
    var timerSeconds by remember { mutableIntStateOf(0) }
    var totalSeconds by remember { mutableIntStateOf(0) }
    var breathPhaseText by remember { mutableStateOf("Toca el estanque, el cerezo o elige un minuto de calma") }
    var breathScaleTarget by remember { mutableFloatStateOf(0.65f) }
    val breathScale by animateFloatAsState(breathScaleTarget, tween(1400), label = "ZenBreath")

    LaunchedEffect(timerSeconds) {
        if (timerSeconds > 0) {
            val cycle = (totalSeconds - timerSeconds) % 14
            when {
                cycle < 4 -> {
                    breathPhaseText = "Inhala suave…"
                    breathScaleTarget = 1f
                }
                cycle < 8 -> {
                    breathPhaseText = "Mantén la calma…"
                    breathScaleTarget = 1f
                }
                else -> {
                    breathPhaseText = "Exhala despacio…"
                    breathScaleTarget = 0.60f
                }
            }
            delay(1000)
            timerSeconds -= 1
            if (timerSeconds == 0) {
                breathPhaseText = "✨ Pausa zen completada"
                breathScaleTarget = 0.78f
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0E1418))
                .safeDrawingPadding(),
        ) {
            JapaneseGardenScene(
                stats = stats,
                gardenState = gardenState,
                style = style,
                habitSpecies = habitSpecies,
                selectedHabitId = null,
                onSelectHabit = {},
                todayMood = todayMood,
                vacationPaused = vacationPaused,
                allDoneToday = allDoneToday,
                heroAvatar = heroAvatar,
                heroLevel = heroLevel,
                audioEnabled = audioEnabled,
                onToggleAudio = onToggleAudio,
                fullscreenMode = true,
                modifier = Modifier.fillMaxSize(),
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(shape = CircleShape, color = Color(0xB8141C1B)) {
                    Text(
                        "🌿 Modo Zen · ${style.season.label}",
                        Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier.size(40.dp).clickable(onClick = onToggleAudio),
                        shape = CircleShape,
                        color = Color(0xB8141C1B),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(if (audioEnabled) "🔊" else "🔇", fontSize = 16.sp)
                        }
                    }
                    Surface(
                        modifier = Modifier.size(40.dp).clickable(onClick = onDismiss),
                        shape = CircleShape,
                        color = Color(0xB8141C1B),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, contentDescription = "Salir de Modo Zen", tint = Color.White)
                        }
                    }
                }
            }

            Surface(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xCC121B1A),
            ) {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier
                                .size((28 * breathScale).dp)
                                .clip(CircleShape)
                                .background(Color(0xFF81C784).copy(alpha = 0.75f))
                                .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                        )
                        Text(
                            if (timerSeconds > 0) {
                                val m = timerSeconds / 60
                                val s = timerSeconds % 60
                                "$breathPhaseText  (%d:%02d)".format(m, s)
                            } else breathPhaseText,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 3, 5).forEach { mins ->
                            val active = timerSeconds > 0 && totalSeconds == mins * 60
                            Surface(
                                modifier = Modifier.clickable {
                                    totalSeconds = mins * 60
                                    timerSeconds = mins * 60
                                },
                                shape = CircleShape,
                                color = if (active) Color(0xFF4CAF78) else Color.White.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    "$mins min",
                                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (timerSeconds > 0) {
                            Surface(
                                modifier = Modifier.clickable { timerSeconds = 0; breathPhaseText = "Pausa detenida" },
                                shape = CircleShape,
                                color = Color(0xFFD96B6B).copy(alpha = 0.8f),
                            ) {
                                Text("Parar", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

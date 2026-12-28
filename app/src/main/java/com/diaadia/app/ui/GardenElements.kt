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
import androidx.compose.ui.graphics.drawscope.translate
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
import com.diaadia.app.logic.DailyGardenEvent
import com.diaadia.app.logic.FROG_PAD_0
import com.diaadia.app.logic.FROG_PAD_1
import com.diaadia.app.logic.FrogPhase
import com.diaadia.app.logic.GardenBackdrop
import com.diaadia.app.logic.GardenSeason
import com.diaadia.app.logic.GardenSoundEngine
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.HabitPlantSpecies
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.JapaneseGardenState
import com.diaadia.app.logic.LiveFrogState
import com.diaadia.app.logic.LiveSparrowState
import com.diaadia.app.logic.LivingKitsuneState
import com.diaadia.app.logic.LunarPhaseInfo
import com.diaadia.app.logic.PlantStage
import com.diaadia.app.logic.SparrowMode
import com.diaadia.app.logic.gardenWindGust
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

internal fun Context.companionCustomName(): String =
    gardenExtraPrefs().getString("companion_custom_name", "")?.trim().orEmpty()

internal fun Context.saveCompanionCustomName(name: String) {
    gardenExtraPrefs().edit().putString("companion_custom_name", name.trim().take(20)).apply()
}

internal fun Context.observeCompanionCustomName() = callbackFlow {
    val prefs = gardenExtraPrefs()
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(companionCustomName()) }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    trySend(companionCustomName())
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}.distinctUntilChanged()

internal fun Context.companionBondXp(): Int = gardenExtraPrefs().getInt("bond_xp", 0)

internal fun Context.addCompanionBondXp(delta: Int, today: Long, limitDailyCare: Boolean = false): Int {
    val sp = gardenExtraPrefs()
    val current = sp.getInt("bond_xp", 0)
    if (limitDailyCare) {
        val rewardedCount = if (sp.getLong("bond_care_day", -1L) == today) sp.getInt("bond_care_count", 0) else 0
        if (rewardedCount >= 3) return current
        val next = current + delta
        sp.edit()
            .putLong("bond_care_day", today)
            .putInt("bond_care_count", rewardedCount + 1)
            .putInt("bond_xp", next)
            .apply()
        return next
    }
    val next = current + delta
    sp.edit().putInt("bond_xp", next).apply()
    return next
}

internal fun Context.observeCompanionBondXp() = callbackFlow {
    val prefs = gardenExtraPrefs()
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(companionBondXp()) }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    trySend(companionBondXp())
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}.distinctUntilChanged()

internal fun Context.dailyGiftCollected(today: Long): Boolean =
    gardenExtraPrefs().getLong("daily_gift_day", -1L) == today

internal fun Context.collectDailyGift(today: Long): Boolean {
    if (dailyGiftCollected(today)) return false
    gardenExtraPrefs().edit().putLong("daily_gift_day", today).apply()
    addCompanionBondXp(12, today, limitDailyCare = false)
    return true
}

internal fun Context.observeDailyGiftCollected(today: Long) = callbackFlow {
    val prefs = gardenExtraPrefs()
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(dailyGiftCollected(today)) }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    trySend(dailyGiftCollected(today))
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}.distinctUntilChanged()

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

// ── Living Tamagotchi Kitsune (genuine 2D frame-by-frame Ghibli animation) ───

internal data class KitsuneSprites(
    val walk: List<ImageBitmap>,
    val sit: ImageBitmap,
    val sleep: ImageBitmap,
    val jump: ImageBitmap,
)

internal fun DrawScope.drawLivingKitsuneSprite(
    sprites: KitsuneSprites,
    state: LivingKitsuneState,
    simTimeSec: Float,
    nightMode: Boolean,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val cx = state.xFrac * w
    val groundY = state.yFrac * h

    val happySin = sin(state.walkPhase * 0.55f)
    val happyArc = abs(happySin)
    val exactWalkFrame = (state.walkPhase * 0.62f).coerceAtLeast(0f)
    val walkFrameIdx = exactWalkFrame.toInt() % sprites.walk.size
    val walkPrevIdx = (walkFrameIdx + sprites.walk.size - 1) % sprites.walk.size
    val walkBlendFrac = exactWalkFrame - exactWalkFrame.toInt()
    val activeBitmap: ImageBitmap = when (state.behavior) {
        CreatureBehavior.WALKING -> sprites.walk[walkFrameIdx]
        CreatureBehavior.IDLE -> sprites.sit
        CreatureBehavior.NAPPING -> sprites.sleep
        CreatureBehavior.HAPPY -> if (happyArc < 0.16f) sprites.sit else sprites.jump
    }

    val strideWave = sin(state.walkPhase * 0.62f * PI.toFloat())
    val strideBounce = when (state.behavior) {
        // Subtle natural footfall lift scaled by current speed (zero floating when slowing down!)
        CreatureBehavior.WALKING -> abs(strideWave) * h * 0.0055f * state.speedFrac
        CreatureBehavior.HAPPY -> happyArc * h * 0.048f
        else -> 0f
    }
    val tiltAngle = when (state.behavior) {
        CreatureBehavior.WALKING -> state.speedFrac * 1.4f + strideWave * 0.9f * state.speedFrac
        CreatureBehavior.HAPPY -> happySin * 4.0f
        // Curious gentle head/body sway while sitting awake watching the koi
        CreatureBehavior.IDLE -> sin(simTimeSec * 0.95f) * 1.2f
        else -> 0f
    }
    // Elastic squash-and-stretch for sit-down settle, walking stride, happy takeoff & calm breathing!
    val settleSquash = if (state.settleTimerSec > 0f) {
        val st = 1f - (state.settleTimerSec / 0.30f).coerceIn(0f, 1f)
        sin(st * PI.toFloat()) * 0.085f
    } else 0f
    val (motionScaleX, motionScaleY) = when (state.behavior) {
        CreatureBehavior.WALKING -> (1f + strideWave * 0.024f * state.speedFrac) to (1f - strideWave * 0.020f * state.speedFrac)
        CreatureBehavior.HAPPY -> if (happyArc < 0.16f) 1.07f to 0.91f else (0.97f to (1.03f + happyArc * 0.03f))
        CreatureBehavior.NAPPING -> 1f to (1f + sin(simTimeSec * 1.8f) * 0.032f)
        CreatureBehavior.IDLE -> (1f + settleSquash * 0.8f) to (1f - settleSquash + sin(simTimeSec * 2.1f) * 0.016f)
    }

    val widthFrac = if (state.behavior == CreatureBehavior.NAPPING) 0.156f else 0.195f
    val drawW = (w * widthFrac).roundToInt().coerceAtLeast(42)
    val drawH = (drawW * activeBitmap.height.toFloat() / activeBitmap.width.toFloat()).roundToInt().coerceAtLeast(36)

    // Soft dust/grass puff behind hind paws while trotting briskly
    if (state.behavior == CreatureBehavior.WALKING && state.speedFrac > 0.35f) {
        val dirSign = if (state.facingRight) -1f else 1f
        val puffPhase = (state.walkPhase % PI.toFloat()) / PI.toFloat()
        val px = cx + dirSign * (drawW * 0.28f + puffPhase * 15f)
        val py = groundY - puffPhase * 7f
        drawCircle(
            Color(0xFFFFF8E8).copy(alpha = (1f - puffPhase) * 0.34f * state.speedFrac),
            radius = (2.0f + puffPhase * 3.0f).dp.toPx(),
            center = Offset(px, py),
        )
    }

    // Soft feathered radial-gradient contact shadow beneath paws
    val shadowScale = (1f - strideBounce / (h * 0.10f)).coerceIn(0.58f, 1f)
    val shadowW = drawW * (if (state.behavior == CreatureBehavior.IDLE) 0.64f else 0.78f) * shadowScale
    val shadowH = drawH * 0.18f * shadowScale
    drawOval(
        Brush.radialGradient(
            0f to Color(0xFF152014).copy(alpha = 0.34f * shadowScale),
            0.65f to Color(0xFF152014).copy(alpha = 0.14f * shadowScale),
            1f to Color.Transparent,
            center = Offset(cx, groundY - shadowH * 0.15f),
            radius = shadowW * 0.55f,
        ),
        topLeft = Offset(cx - shadowW / 2f, groundY - shadowH * 0.68f),
        size = Size(shadowW, shadowH),
    )

    if (nightMode || state.behavior == CreatureBehavior.HAPPY) {
        val glowAlpha = if (state.behavior == CreatureBehavior.HAPPY) 0.36f else 0.22f
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFFFE9A8).copy(alpha = glowAlpha), Color.Transparent),
                Offset(cx, groundY - drawH * 0.45f - strideBounce),
                drawW * 0.78f,
            ),
            radius = drawW * 0.78f,
            center = Offset(cx, groundY - drawH * 0.45f - strideBounce),
        )
    }

    val pivot = Offset(cx, groundY - strideBounce)
    // Smooth turn interpolation (never collapses to 0 width, avoids robotic 1-frame snap!)
    val smoothFlip = if (abs(state.visualFlipX) < 0.18f) {
        if (state.facingRight) 0.18f else -0.18f
    } else state.visualFlipX
    scale(scaleX = smoothFlip * motionScaleX, scaleY = motionScaleY, pivot = pivot) {
        rotate(tiltAngle, pivot = pivot) {
            val dstOff = IntOffset((cx - drawW / 2f).roundToInt(), (groundY - drawH - strideBounce).roundToInt())
            val dstSz = IntSize(drawW, drawH)
            // Subtle hand-drawn motion micro-crossfade during frame transitions for silky 12+ fps feel!
            if (state.behavior == CreatureBehavior.WALKING && walkBlendFrac < 0.26f) {
                val ghostAlpha = (1f - walkBlendFrac / 0.26f) * 0.38f
                drawImage(
                    image = sprites.walk[walkPrevIdx],
                    dstOffset = dstOff,
                    dstSize = dstSz,
                    alpha = ghostAlpha,
                    colorFilter = colorFilter,
                )
            }
            drawImage(
                image = activeBitmap,
                dstOffset = dstOff,
                dstSize = dstSz,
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

// ── Autonomous Parabolic-Leap Frog, Swaying Fūrin & Zen Cairn ─────────────────

internal fun DrawScope.drawAnimatedPondFrog(
    sitBitmap: ImageBitmap,
    jumpBitmap: ImageBitmap,
    lilyPadBitmap: ImageBitmap,
    state: LiveFrogState,
    simTimeSec: Float,
    colorFilter: ColorFilter?,
) {
    val w = size.width
    val h = size.height
    val padW = (w * 0.112f).roundToInt().coerceAtLeast(30)
    val padH = (padW * lilyPadBitmap.height.toFloat() / lilyPadBitmap.width.toFloat()).roundToInt().coerceAtLeast(13)
    val isAirborne = state.phase == FrogPhase.AIRBORNE

    fun drawPad(px: Float, py: Float, phaseOffset: Float, dip: Float) {
        val cx = w * px
        val dipPx = sin(dip.coerceIn(0f, 1f) * PI.toFloat()) * 4.5.dp.toPx()
        val bob = sin(simTimeSec * 2.1f + phaseOffset) * 1.6f + dipPx
        val cy = h * py + bob
        if (dip > 0.05f) {
            val rt = 1f - dip.coerceIn(0f, 1f)
            val ringR = padW * (0.45f + rt * 0.85f)
            drawOval(
                Color.White.copy(alpha = dip * 0.65f),
                Offset(cx - ringR, h * py - ringR * 0.36f),
                Size(ringR * 2f, ringR * 0.72f),
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }
        drawOval(
            Color(0xFF0F261F).copy(alpha = 0.22f),
            Offset(cx - padW * 0.46f, cy - padH * 0.18f),
            Size(padW * 0.92f, padH * 0.56f),
        )
        drawImage(
            image = lilyPadBitmap,
            dstOffset = IntOffset((cx - padW / 2f).roundToInt(), (cy - padH * 0.52f).roundToInt()),
            dstSize = IntSize(padW, padH),
            colorFilter = colorFilter,
        )
    }

    // Draw empty lily pads (sitBitmap already has its own lily pad seamlessly painted underneath!)
    if (isAirborne || state.activePadIndex != 0) drawPad(FROG_PAD_0.first, FROG_PAD_0.second, 0f, state.pad0Dip)
    if (isAirborne || state.activePadIndex != 1) drawPad(FROG_PAD_1.first, FROG_PAD_1.second, 2.2f, state.pad1Dip)

    if (!isAirborne) {
        val pad = if (state.activePadIndex == 0) FROG_PAD_0 else FROG_PAD_1
        val padDip = if (state.activePadIndex == 0) state.pad0Dip else state.pad1Dip
        val cx = w * pad.first
        val dipPx = sin(padDip.coerceIn(0f, 1f) * PI.toFloat()) * 4.5.dp.toPx()
        val bob = sin(simTimeSec * 2.2f + state.activePadIndex * 2.2f) * 1.6f + dipPx
        val padY = h * pad.second + bob
        val drawW = (w * 0.116f).roundToInt().coerceAtLeast(30)
        val drawH = (drawW * sitBitmap.height.toFloat() / sitBitmap.width.toFloat()).roundToInt().coerceAtLeast(22)

        // Concentric splash ripple when landing!
        if (padDip > 0.05f) {
            val rt = 1f - padDip.coerceIn(0f, 1f)
            val r1 = drawW * (0.45f + rt * 0.92f)
            val r2 = drawW * (0.30f + rt * 0.55f)
            drawOval(
                Color.White.copy(alpha = padDip * 0.72f),
                Offset(cx - r1, h * pad.second - r1 * 0.36f),
                Size(r1 * 2f, r1 * 0.72f),
                style = Stroke(width = 1.7.dp.toPx()),
            )
            drawOval(
                Color.White.copy(alpha = padDip * 0.42f),
                Offset(cx - r2, h * pad.second - r2 * 0.36f),
                Size(r2 * 2f, r2 * 0.72f),
                style = Stroke(width = 1.1.dp.toPx()),
            )
        }

        // Expressive crouch anticipation & elastic landing squash-and-stretch!
        val (sqX, sqY) = when (state.phase) {
            FrogPhase.CROUCHING -> {
                val c = sin(state.phaseProgress.coerceIn(0f, 1f) * PI.toFloat())
                (1f + c * 0.18f) to (1f - c * 0.24f)
            }
            FrogPhase.LANDING -> {
                val p = state.phaseProgress.coerceIn(0f, 1f)
                val bounce = sin(p * PI.toFloat()) * (1f - p * 0.4f)
                val rebound = sin(p * 2f * PI.toFloat()) * 0.06f
                (1f + bounce * 0.17f - rebound) to (1f - bounce * 0.22f + rebound)
            }
            else -> 1f to (1f + sin(simTimeSec * 3.1f) * 0.026f)
        }

        drawOval(
            Color(0xFF0F261F).copy(alpha = 0.24f),
            Offset(cx - drawW * 0.46f, padY - drawH * 0.18f),
            Size(drawW * 0.92f, drawH * 0.32f),
        )
        // Sitting frog faces LEFT; flip X when facing right
        val flipX = if (state.facingRight) -1f else 1f
        scale(scaleX = flipX * sqX, scaleY = sqY, pivot = Offset(cx, padY)) {
            drawImage(
                image = sitBitmap,
                dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (padY - drawH * 0.78f).roundToInt()),
                dstSize = IntSize(drawW, drawH),
                colorFilter = colorFilter,
            )
        }
        return
    }

    // Phase 2: Mid-air parabolic leap between lily pads!
    val t = state.phaseProgress.coerceIn(0f, 1f)
    val curX = (state.fromX + (state.toX - state.fromX) * t) * w
    val waterY = (state.fromY + (state.toY - state.fromY) * t) * h
    val arcLift = sin(t * PI.toFloat()) * h * 0.112f
    val curY = waterY - arcLift

    val jumpW = (w * 0.108f).roundToInt().coerceAtLeast(28)
    val jumpH = (jumpW * jumpBitmap.height.toFloat() / jumpBitmap.width.toFloat()).roundToInt().coerceAtLeast(20)
    val shadowScale = (1f - sin(t * PI.toFloat()) * 0.48f).coerceIn(0.40f, 1f)
    drawOval(
        Color(0xFF0F261F).copy(alpha = 0.22f * shadowScale),
        Offset(curX - jumpW * 0.36f * shadowScale, waterY - jumpH * 0.10f),
        Size(jumpW * 0.72f * shadowScale, jumpH * 0.24f * shadowScale),
    )

    // Leaping frog sprite faces RIGHT; stretch slightly on launch/dive and pitch along arc tangent!
    val jumpingRight = state.toX >= state.fromX
    val flipX = if (jumpingRight) 1f else -1f
    val stretch = 1f + (1f - sin(t * PI.toFloat())) * 0.08f
    val pitchDeg = (0.5f - t) * -36f
    val pivot = Offset(curX, curY - jumpH * 0.45f)
    scale(scaleX = flipX * stretch, scaleY = 1f / stretch.coerceAtLeast(0.95f), pivot = pivot) {
        rotate(pitchDeg, pivot = pivot) {
            drawImage(
                image = jumpBitmap,
                dstOffset = IntOffset((curX - jumpW / 2f).roundToInt(), (curY - jumpH * 0.85f).roundToInt()),
                dstSize = IntSize(jumpW, jumpH),
                colorFilter = colorFilter,
            )
        }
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
    val baseColor = when {
        nightMode -> Color(0xFF9EB4D8)
        sunsetMode -> Color(0xFFFFD8B8)
        else -> Color(0xFFFFFBF4)
    }
    val peakAlpha = if (nightMode) 0.09f else 0.15f
    // Ultra-soft feathered radial-gradient sky wisps (zero hard oval edges over the hand-painted sky!)
    for (i in 0 until 3) {
        val speed = 0.009f + i * 0.003f
        val cx = (((simTimeSec * speed + i * 0.36f) % 1.40f) - 0.20f) * w
        val cy = h * (0.11f + i * 0.068f)
        val radius = w * (0.18f - i * 0.02f)
        drawOval(
            Brush.radialGradient(
                0f to baseColor.copy(alpha = peakAlpha),
                0.55f to baseColor.copy(alpha = peakAlpha * 0.38f),
                1f to Color.Transparent,
                center = Offset(cx, cy),
                radius = radius,
            ),
            topLeft = Offset(cx - radius, cy - radius * 0.34f),
            size = Size(radius * 2f, radius * 0.68f),
        )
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
    // 1. Animated bridge crimson water reflection gently undulating below the red arch!
    val bridgeReflectColor = when {
        nightMode -> Color(0xFF6B3942)
        sunsetMode -> Color(0xFFC95E45)
        else -> Color(0xFFB8453B)
    }
    for (row in 0 until 5) {
        val ry = h * (0.505f + row * 0.0115f)
        val waveShift = sin(simTimeSec * 2.2f + row * 1.15f) * 5.dp.toPx()
        val rw = w * (0.20f - row * 0.020f)
        val rx = w * 0.345f - rw / 2f + waveShift
        drawOval(
            bridgeReflectColor.copy(alpha = (0.16f - row * 0.022f).coerceAtLeast(0.04f)),
            Offset(rx, ry),
            Size(rw, 2.6.dp.toPx()),
        )
    }

    // 2. Soft flowing water current ribbons gliding out from under the bridge arch into the pond
    for (c in 0 until 4) {
        val ct = ((simTimeSec * 0.22f + c * 0.25f) % 1f)
        val cx = w * (0.31f + c * 0.05f + ct * 0.16f)
        val cy = h * (0.515f + ct * 0.085f) + sin(ct * 6f + c) * 2.dp.toPx()
        val alpha = sin(ct * PI.toFloat()) * (if (nightMode) 0.16f else 0.26f)
        val segLen = (14f + ct * 12f).dp.toPx()
        drawLine(
            color = glintColor.copy(alpha = alpha),
            start = Offset(cx - segLen * 0.5f, cy),
            end = Offset(cx + segLen * 0.5f, cy + 1.5.dp.toPx()),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    // 3. Soft sunlit water caustic ribbons drifting diagonally across the pond
    val causticColor = when {
        nightMode -> Color(0xFF9AC8FF)
        sunsetMode -> Color(0xFFFFCF8A)
        else -> Color(0xFFD6FFF6)
    }
    for (k in 0 until 5) {
        val kt = ((simTimeSec * 0.08f + k * 0.21f) % 1f)
        val kx = w * (0.24f + kt * 0.52f)
        val ky = h * (0.56f + (k % 3) * 0.042f) + sin(simTimeSec * 1.4f + k) * 2.5.dp.toPx()
        val alpha = sin(kt * PI.toFloat()) * (if (nightMode) 0.11f else 0.18f)
        val kw = w * (0.09f + (k % 2) * 0.04f)
        drawOval(
            Brush.radialGradient(
                0f to causticColor.copy(alpha = alpha),
                1f to Color.Transparent,
                center = Offset(kx, ky),
                radius = kw * 0.6f,
            ),
            topLeft = Offset(kx - kw / 2f, ky - 3.dp.toPx()),
            size = Size(kw, 6.dp.toPx()),
        )
    }

    // 4. Gentle sparkling water glints across the pond
    for (i in 0 until 7) {
        val sparkle = ((sin(simTimeSec * (1.8f + i * 0.35f) + i * 1.9f) + 1f) * 0.5f)
        val alpha = sparkle * sparkle * 0.34f
        val gx = w * (0.24f + ((i * 19) % 52) / 100f)
        val gy = h * (0.54f + ((i * 13) % 16) / 100f)
        val gw = (10f + sparkle * 10f).dp.toPx()
        drawOval(glintColor.copy(alpha = alpha), Offset(gx - gw / 2f, gy), Size(gw, 1.8.dp.toPx()))
    }
    // 5. Occasional tiny koi air bubbles popping up
    for (b in 0 until 3) {
        val bt = ((simTimeSec * 0.32f + b * 0.37f) % 1f)
        val bx = w * (0.38f + b * 0.14f) + sin(bt * 6f + b) * 4f
        val by = h * (0.65f - bt * 0.06f)
        val bAlpha = sin(bt * PI.toFloat()) * 0.48f
        drawCircle(Color.White.copy(alpha = bAlpha), (1.8f + bt * 1.4f).dp.toPx(), Offset(bx, by), style = Stroke(width = 0.9.dp.toPx()))
    }
}

internal fun DrawScope.drawFloatingPondPetals(simTimeSec: Float) {
    val w = size.width
    val h = size.height
    for (i in 0 until 4) {
        val t = ((simTimeSec * 0.022f + i * 0.26f) % 1f)
        val px = w * (0.26f + t * 0.48f)
        val py = h * (0.555f + (i % 3) * 0.042f) + sin(simTimeSec * 1.3f + i * 1.7f) * 2.5.dp.toPx()
        val alpha = sin(t * PI.toFloat()) * 0.84f
        // Subtle tiny water ring around the floating sakura petal
        drawOval(
            Color.White.copy(alpha = alpha * 0.28f),
            Offset(px - 6.dp.toPx(), py - 2.6.dp.toPx()),
            Size(12.dp.toPx(), 5.2.dp.toPx()),
            style = Stroke(0.7.dp.toPx()),
        )
        rotate(sin(simTimeSec * 0.8f + i) * 22f + i * 35f, pivot = Offset(px, py)) {
            drawOval(Color(0xFFFFCFE0).copy(alpha = alpha), Offset(px - 3.6.dp.toPx(), py - 2.0.dp.toPx()), Size(7.2.dp.toPx(), 4.0.dp.toPx()))
        }
    }
}

internal fun DrawScope.drawKomorebiSunbeams(
    simTimeSec: Float,
    windGust: Float,
    nightMode: Boolean,
    sunsetMode: Boolean,
    zenRain: Boolean,
) {
    if (nightMode || zenRain) return
    val w = size.width
    val h = size.height
    val tint = if (sunsetMode) Color(0xFFFFD194) else Color(0xFFFFF8D4)
    val drift = windGust * 8.dp.toPx()
    for (i in 0 until 3) {
        val breathe = 0.55f + 0.45f * sin(simTimeSec * (0.45f + i * 0.14f) + i * 1.9f)
        val alpha = (if (sunsetMode) 0.11f else 0.095f) * breathe
        val topX = w * (0.14f + i * 0.15f) + drift * 0.4f
        val botX = topX + w * 0.24f + drift
        val halfTop = w * (0.042f + i * 0.008f)
        val halfBot = w * (0.095f + i * 0.015f)
        val rayPath = Path().apply {
            moveTo(topX - halfTop, 0f)
            lineTo(topX + halfTop, 0f)
            lineTo(botX + halfBot, h * 0.82f)
            lineTo(botX - halfBot, h * 0.82f)
            close()
        }
        drawPath(
            path = rayPath,
            brush = Brush.verticalGradient(
                0f to tint.copy(alpha = alpha * 0.8f),
                0.55f to tint.copy(alpha = alpha),
                1f to Color.Transparent,
                startY = 0f,
                endY = h * 0.82f,
            ),
        )
    }
}

internal fun DrawScope.drawForegroundSwayingGrass(
    simTimeSec: Float,
    season: GardenSeason,
    nightMode: Boolean,
    sunsetMode: Boolean,
) {
    val w = size.width
    val h = size.height
    val baseGreen = when {
        nightMode -> Color(0xFF28473C)
        season == GardenSeason.AUTUMN -> Color(0xFF8C7B3B)
        season == GardenSeason.WINTER -> Color(0xFF6B857D)
        sunsetMode -> Color(0xFF6A8744)
        else -> Color(0xFF5D8F47)
    }
    val tipTint = when {
        nightMode -> Color(0xFF477265)
        season == GardenSeason.AUTUMN -> Color(0xFFC49245)
        season == GardenSeason.WINTER -> Color(0xFFDCEBF2)
        sunsetMode -> Color(0xFFA6AC56)
        else -> Color(0xFF8EC25E)
    }
    val blossomColor = when (season) {
        GardenSeason.AUTUMN -> Color(0xFFE88F3E)
        GardenSeason.WINTER -> Color(0xFFF2FAFF)
        else -> Color(0xFFFFE9A6)
    }

    // Natural watercolor grass tufts nestled along the bottom lawn & side banks waving in a traveling wind wave!
    val tufts = listOf(
        Triple(0.05f, 0.985f, 1.05f), Triple(0.11f, 0.992f, 0.90f),
        Triple(0.31f, 0.995f, 0.85f), Triple(0.42f, 0.990f, 0.78f),
        Triple(0.67f, 0.994f, 0.88f), Triple(0.92f, 0.985f, 1.08f),
        Triple(0.96f, 0.960f, 0.95f), Triple(0.04f, 0.835f, 0.82f),
        Triple(0.95f, 0.815f, 0.86f),
    )
    tufts.forEachIndexed { idx, (tx, ty, sc) ->
        val bx = w * tx
        val by = h * ty
        val localWind = gardenWindGust(simTimeSec - tx * 0.85f)
        val bend = localWind * 6.5.dp.toPx() * sc
        for (blade in -2..2) {
            val bladeH = (16f + (abs(blade) % 2) * 5f + (idx % 3) * 3f).dp.toPx() * sc
            val spread = blade * 4.5.dp.toPx() * sc
            val tipX = bx + spread + bend + sin(simTimeSec * 2.2f + idx + blade) * 1.4.dp.toPx()
            val tipY = by - bladeH
            val p = Path().apply {
                moveTo(bx + blade * 1.6.dp.toPx(), by)
                quadraticTo(bx + spread * 0.45f + bend * 0.35f, by - bladeH * 0.55f, tipX, tipY)
            }
            drawPath(
                path = p,
                brush = Brush.verticalGradient(
                    0f to tipTint.copy(alpha = 0.88f),
                    1f to baseGreen.copy(alpha = 0.92f),
                    startY = tipY,
                    endY = by,
                ),
                style = Stroke(width = (2.1f - abs(blade) * 0.25f).dp.toPx(), cap = StrokeCap.Round),
            )
            // Occasional tiny sunlit clover blossom on center blade
            if (blade == 0 && idx % 3 == 0) {
                drawCircle(blossomColor.copy(alpha = 0.85f), 2.1.dp.toPx(), Offset(tipX, tipY))
            }
        }
    }
}

internal fun DrawScope.drawSparrowVisitor(
    sitBitmap: ImageBitmap,
    flyBitmap: ImageBitmap,
    state: LiveSparrowState,
    simTimeSec: Float,
    colorFilter: ColorFilter?,
) {
    if (state.mode == SparrowMode.AWAY) return
    val w = size.width
    val h = size.height
    val cx = w * state.x
    val baseY = h * state.y
    val flipX = if (state.facingRight) 1f else -1f

    if (state.mode == SparrowMode.PERCHED) {
        // Adorable tiny idle hop every ~2.2 seconds + subtle curious head-bob on the red bridge rail!
        val hopCycle = (state.hopPhase % 2.4f)
        val hopLift = if (hopCycle < 0.24f) sin((hopCycle / 0.24f) * PI.toFloat()) * 4.5.dp.toPx() else 0f
        val headTilt = sin(simTimeSec * 2.3f) * 3.5f
        val drawW = (w * 0.068f).roundToInt().coerceAtLeast(20)
        val drawH = (drawW * sitBitmap.height.toFloat() / sitBitmap.width.toFloat()).roundToInt().coerceAtLeast(18)

        drawOval(
            Color(0xFF152014).copy(alpha = 0.22f),
            Offset(cx - drawW * 0.34f, baseY - 2.dp.toPx()),
            Size(drawW * 0.68f, 4.dp.toPx()),
        )
        val pivot = Offset(cx, baseY - hopLift)
        scale(scaleX = flipX, scaleY = 1f, pivot = pivot) {
            rotate(headTilt, pivot = pivot) {
                drawImage(
                    image = sitBitmap,
                    dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (baseY - drawH - hopLift).roundToInt()),
                    dstSize = IntSize(drawW, drawH),
                    colorFilter = colorFilter,
                )
            }
        }
    } else {
        // Authentic sparrow flap-flap-glide flight!
        val wingWave = sin(state.wingPhase)
        val wingsUp = wingWave > -0.15f
        val bmp = if (wingsUp) flyBitmap else sitBitmap
        val drawW = (w * (if (wingsUp) 0.082f else 0.066f)).roundToInt().coerceAtLeast(20)
        val drawH = (drawW * bmp.height.toFloat() / bmp.width.toFloat()).roundToInt().coerceAtLeast(18)
        val pitchDeg = ((state.targetY - state.startY) * 65f).coerceIn(-18f, 18f)
        val flapBob = if (wingsUp) -2.dp.toPx() else 1.5.dp.toPx()
        val pivot = Offset(cx, baseY + flapBob)
        scale(scaleX = flipX, scaleY = 1f, pivot = pivot) {
            rotate(pitchDeg, pivot = pivot) {
                drawImage(
                    image = bmp,
                    dstOffset = IntOffset((cx - drawW / 2f).roundToInt(), (baseY - drawH * 0.65f + flapBob).roundToInt()),
                    dstSize = IntSize(drawW, drawH),
                    colorFilter = colorFilter,
                )
            }
        }
    }
}

// ── Daily Garden Sanctuary Treasure (Glowing Golden Dewdrop / Rare Visitor) ───

internal fun DrawScope.drawDailyGardenGift(
    xFrac: Float,
    yFrac: Float,
    event: DailyGardenEvent,
    simTimeSec: Float,
) {
    val w = size.width
    val h = size.height
    val cx = w * xFrac
    val bob = sin(simTimeSec * 2.6f) * 3.5.dp.toPx()
    val cy = h * yFrac + bob
    val pulse = 0.72f + 0.28f * sin(simTimeSec * 4.2f)
    val glowTint = when (event) {
        DailyGardenEvent.BLUE_MORPHO -> Color(0xFF7AD8FF)
        DailyGardenEvent.LANTERN_FESTIVAL -> Color(0xFFFFB74D)
        DailyGardenEvent.RAINBOW_MIST -> Color(0xFFF6B7E8)
        else -> Color(0xFFFFE57F)
    }

    // Soft pulsing aura ring inviting a tap!
    drawCircle(
        Brush.radialGradient(
            0f to glowTint.copy(alpha = 0.65f * pulse),
            0.55f to glowTint.copy(alpha = 0.24f * pulse),
            1f to Color.Transparent,
            center = Offset(cx, cy),
            radius = 22.dp.toPx(),
        ),
        radius = 22.dp.toPx(),
        center = Offset(cx, cy),
    )
    // Shimmering dewdrop core
    val drop = Path().apply {
        moveTo(cx, cy - 8.5.dp.toPx())
        quadraticTo(cx + 7.5.dp.toPx(), cy + 2.dp.toPx(), cx, cy + 7.dp.toPx())
        quadraticTo(cx - 7.5.dp.toPx(), cy + 2.dp.toPx(), cx, cy - 8.5.dp.toPx())
        close()
    }
    drawPath(
        drop,
        Brush.verticalGradient(
            listOf(Color.White, glowTint),
            startY = cy - 8.dp.toPx(),
            endY = cy + 7.dp.toPx(),
        ),
    )
    // Tiny orbiting sparkle star
    val angle = simTimeSec * 2.8f
    val sx = cx + cos(angle) * 12.dp.toPx()
    val sy = cy + sin(angle) * 9.dp.toPx()
    drawCircle(Color.White.copy(alpha = 0.92f), 2.1.dp.toPx(), Offset(sx, sy))
}

internal fun DrawScope.drawRareBlueMorphoButterfly(
    butterflyOpen: ImageBitmap,
    butterflyFlap: ImageBitmap,
    simTimeSec: Float,
) {
    val w = size.width
    val h = size.height
    val t = simTimeSec * 0.42f
    val x = w * (0.50f + sin(t) * 0.28f)
    val y = h * (0.44f + sin(t * 2.1f) * 0.10f)
    val wingWave = sin(simTimeSec * 18.5f)
    val useFlap = wingWave > 0.05f
    val bmp = if (useFlap) butterflyFlap else butterflyOpen
    val drawW = (w * (if (useFlap) 0.066f else 0.072f)).roundToInt().coerceAtLeast(18)
    val drawH = (drawW * bmp.height.toFloat() / bmp.width.toFloat()).roundToInt().coerceAtLeast(14)
    val facingRight = cos(t) >= 0f
    // Luminous sapphire-blue ColorMatrix transform for the rare Blue Morpho visitor!
    val blueFilter = ColorFilter.colorMatrix(
        androidx.compose.ui.graphics.ColorMatrix(
            floatArrayOf(
                0.22f, 0.05f, 0.18f, 0f, 12f,
                0.35f, 0.72f, 0.35f, 0f, 38f,
                0.95f, 0.45f, 1.35f, 0f, 70f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFF80D8FF).copy(alpha = 0.32f), Color.Transparent),
            Offset(x, y),
            drawW * 0.85f,
        ),
        radius = drawW * 0.85f,
        center = Offset(x, y),
    )
    translate(x, y + (if (useFlap) -2.dp.toPx() else 1.dp.toPx())) {
        scale(scaleX = if (facingRight) 1f else -1f, scaleY = 1f, pivot = Offset.Zero) {
            drawImage(
                image = bmp,
                dstOffset = IntOffset(-drawW / 2, -drawH / 2),
                dstSize = IntSize(drawW, drawH),
                colorFilter = blueFilter,
            )
        }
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

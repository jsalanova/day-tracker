package com.diaadia.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.diaadia.app.MainActivity
import com.diaadia.app.data.HabitRepository
import com.diaadia.app.logic.GardenBackdrop
import com.diaadia.app.logic.GardenDecor
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.Plant
import com.diaadia.app.logic.PlantSpecies
import com.diaadia.app.logic.PlantStage
import com.diaadia.app.logic.PotStyle
import com.diaadia.app.logic.computeStats
import com.diaadia.app.logic.plant
import com.diaadia.app.ui.appearance
import com.diaadia.app.ui.gardenStyle
import com.diaadia.app.ui.label
import com.diaadia.app.ui.observeAppearance
import com.diaadia.app.ui.observeGardenStyle
import java.time.LocalDate
import kotlinx.coroutines.flow.first

private val gardenHabitKey = longPreferencesKey("gardenHabit")

class GardenWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GardenWidget()
}

class GardenWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = HabitRepository.get(context)
        val initialHabits = repo.habits()
        val initialEntries = repo.observeEntries().first()
        val initialVacations = repo.vacations()
        provideContent {
            val habits by remember { repo.observeHabits() }.collectAsState(initialHabits)
            val entries by remember { repo.observeEntries() }.collectAsState(initialEntries)
            val vacations by remember { repo.observeVacations() }.collectAsState(initialVacations)
            val appearance by remember { context.observeAppearance() }.collectAsState(remember { context.appearance() })
            val gardenStyle by remember { context.observeGardenStyle() }.collectAsState(remember { context.gardenStyle() })
            val colors = WidgetColors(null, WidgetStyle.SOFT, appearance.palette)
            val selected = currentState<Preferences>()[gardenHabitKey]
            val habit = habits.firstOrNull { it.id == selected } ?: habits.firstOrNull()
            val today = LocalDate.now().toEpochDay()
            Row(GlanceModifier.fillMaxSize().cornerRadius(22.dp).background(colors.background)) {
                Column(
                    GlanceModifier.defaultWeight().fillMaxHeight().clickable(actionStartActivity<MainActivity>()).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (habit == null) {
                        Text("🌱 Crear hábito", style = TextStyle(color = ColorProvider(colors.ink)))
                    } else {
                        val plant = remember(habit, entries, today, vacations) {
                            computeStats(habit, entries, today, vacations).plant()
                        }
                        PlantCard(habit.name, Color(habit.color), plant, gardenStyle, colors, habits.size > 1)
                    }
                }
                if (habits.size > 1) {
                    Box(
                        GlanceModifier.width(48.dp).fillMaxHeight().background(colors.accent)
                            .semantics { contentDescription = "Mostrar la siguiente planta" }
                            .clickable(actionRunCallback<GardenNextPlant>()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("›", style = TextStyle(color = ColorProvider(colors.background), fontSize = 26.sp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlantCard(
    name: String,
    habitAccent: Color,
    plant: Plant,
    style: GardenStyle,
    colors: WidgetColors,
    switchable: Boolean,
) {
    val size = LocalSize.current
    val narrow = size.width < (if (switchable) 244.dp else 196.dp)
    val compact = size.height < 96.dp
    val tall = size.height >= 174.dp
    val showSideArt = !tall && !compact && !narrow
    val ink = ColorProvider(colors.ink)
    val accent = ColorProvider(colors.accent)
    val level = "Nivel ${plant.stage.ordinal + 1}"
    val next = plant.next
    val points = if (next == null) "${plant.points} pts · Máx." else "${plant.points}/${next.threshold} pts"
    val artwork = if (tall || showSideArt) {
        remember(plant.stage, habitAccent, style, colors.background) {
            renderPlantBitmap(plant.stage, habitAccent, style, colors.background)
        }
    } else null

    if (showSideArt && artwork != null) {
        Row(
            GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                ImageProvider(artwork),
                contentDescription = "${plant.stage.label} (${style.species.label})",
                modifier = GlanceModifier.size(64.dp),
            )
            Spacer(GlanceModifier.width(8.dp))
            Column(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, maxLines = 1, style = TextStyle(color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                Text("$level · ${plant.stage.label}", maxLines = 1, style = TextStyle(color = accent, fontSize = 13.sp))
                LinearProgressIndicator(
                    progress = plant.progress,
                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp),
                    color = accent,
                    backgroundColor = ColorProvider(colors.accent.copy(alpha = .2f)),
                )
                Text(points, maxLines = 1, style = TextStyle(color = ink, fontSize = 12.sp))
            }
        }
        return
    }

    if (tall && artwork != null) {
        Image(
            ImageProvider(artwork),
            contentDescription = "${plant.stage.label} (${style.species.label})",
            modifier = GlanceModifier.size(if (narrow) 64.dp else 82.dp).padding(bottom = 4.dp),
        )
    }
    Text(name, maxLines = 1, style = TextStyle(color = ink, fontSize = if (compact) 12.sp else 15.sp,
        fontWeight = FontWeight.Bold))
    val stage = if (tall) "" else "${plant.stage.symbol(style.species)} "
    val label = if (narrow && !tall) "" else " · ${plant.stage.label}"
    Text("$stage$level$label", maxLines = if (tall) 2 else 1,
        style = TextStyle(color = accent, fontSize = if (compact || narrow) 12.sp else 14.sp))
    LinearProgressIndicator(
        progress = plant.progress,
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = if (compact) 1.dp else 4.dp),
        color = accent,
        backgroundColor = ColorProvider(colors.accent.copy(alpha = .2f)),
    )
    if (!compact) {
        Text(points, maxLines = 1, style = TextStyle(color = ink, fontSize = 13.sp))
    }
    if (tall && !narrow) {
        Text(next?.let { "Siguiente: ${it.label}" } ?: "En plena floración",
            maxLines = 1, style = TextStyle(color = ink, fontSize = 12.sp))
    }
}

private fun PlantStage.symbol(species: PlantSpecies): String = when {
    this == PlantStage.SEED -> "🌰"
    this == PlantStage.SPROUT -> "🌱"
    this == PlantStage.LEAVES -> if (species == PlantSpecies.CACTUS) "🌵" else "🍃"
    this == PlantStage.STEM -> if (species == PlantSpecies.CACTUS) "🌵" else "🌿"
    this == PlantStage.BUD -> if (species == PlantSpecies.CACTUS) "🌵" else "🌷"
    this == PlantStage.OPENING -> when (species) {
        PlantSpecies.SUNFLOWER -> "🌻"
        PlantSpecies.TULIP -> "🌷"
        PlantSpecies.CACTUS -> "🌵"
        else -> "🌸"
    }
    this == PlantStage.FLOWER -> when (species) {
        PlantSpecies.SUNFLOWER -> "🌻"
        PlantSpecies.TULIP -> "🌷"
        PlantSpecies.SAKURA -> "🌸"
        PlantSpecies.CACTUS -> "🌵🌸"
        PlantSpecies.CLASSIC -> "🌺"
    }
    this == PlantStage.TWINS -> "🌷🌷"
    this == PlantStage.BOUQUET -> "💐"
    this == PlantStage.MEADOW -> "🌼🌿"
    this == PlantStage.BUTTERFLY -> "🌼🦋"
    this == PlantStage.SWARM -> "🦋🦋"
    this == PlantStage.GOLDEN -> "🌻✨"
    else -> "🌺🌟"
}

private fun renderPlantBitmap(stage: PlantStage, accent: Color, style: GardenStyle, surface: Color): Bitmap {
    val size = 210
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(size / 140f, size / 140f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val backdrop = lerp(surface, accent, 0.22f)
    val (skyTop, skyBottom) = when {
        (stage == PlantStage.STARRY && style.backdrop == GardenBackdrop.AUTO) || style.backdrop == GardenBackdrop.NIGHT ->
            Color(0xFF2B2956) to Color(0xFF47427A)
        style.backdrop == GardenBackdrop.DAWN -> Color(0xFFFFD6C2) to Color(0xFFFFF0E4)
        style.backdrop == GardenBackdrop.MEADOW -> Color(0xFFCDE9F8) to Color(0xFFDFF3DA)
        style.backdrop == GardenBackdrop.SUNSET -> Color(0xFFE7B8D6) to Color(0xFFFFDCB6)
        else -> backdrop to surface
    }
    paint.shader = LinearGradient(0f, 0f, 0f, 142f, skyTop.toArgb(), skyBottom.toArgb(), Shader.TileMode.CLAMP)
    canvas.drawCircle(70f, 70f, 68f, paint)
    paint.shader = null
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 1f
    paint.color = skyTop.toArgb()
    canvas.drawCircle(70f, 70f, 67f, paint)
    paint.style = Paint.Style.FILL

    if (style.backdrop == GardenBackdrop.NIGHT) {
        paint.color = 0xFFFFF3B0.toInt()
        canvas.drawCircle(102f, 28f, 9f, paint)
        paint.color = skyTop.toArgb()
        canvas.drawCircle(106f, 25f, 8f, paint)
    }
    if (style.decor == GardenDecor.RAINBOW) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 3.6f
        listOf(Color(0xFFF39C9C), Color(0xFFF8CB8A), Color(0xFF9CD6A5), Color(0xFF98C3EC)).forEachIndexed { idx, tint ->
            val inset = 14f + idx * 4.5f
            paint.color = tint.copy(alpha = 0.55f).toArgb()
            canvas.drawArc(RectF(inset, inset + 12f, 140f - inset, inset + 12f + 100f - inset * 1.4f), 195f, 150f, false, paint)
        }
        paint.style = Paint.Style.FILL
    }
    paint.color = accent.copy(alpha = 0.18f).toArgb()
    canvas.drawOval(RectF(30f, 119f, 110f, 129f), paint)

    val potColor = when {
        stage >= PlantStage.GOLDEN && style.pot == PotStyle.ACCENT -> Color(0xFFCF8D2B)
        style.pot == PotStyle.TERRACOTTA -> Color(0xFFC46A46)
        style.pot == PotStyle.CERAMIC -> Color(0xFFF0EAE3)
        style.pot == PotStyle.BAMBOO -> Color(0xFFB58C52)
        style.pot == PotStyle.GOLDEN -> Color(0xFFD59B32)
        else -> accent
    }
    drawPot(canvas, paint, potColor, style.pot)

    if (style.decor == GardenDecor.PEBBLES) {
        paint.color = 0xFFB5A99F.toInt(); canvas.drawOval(RectF(31f, 118f, 45f, 126f), paint)
        paint.color = 0xFF9E948C.toInt(); canvas.drawOval(RectF(93f, 117f, 109f, 126f), paint)
        paint.color = 0xFFC9BFB6.toInt(); canvas.drawOval(RectF(42f, 121f, 52f, 127f), paint)
    }
    if (stage == PlantStage.STARRY || style.backdrop == GardenBackdrop.NIGHT || style.decor == GardenDecor.SPARKLES) {
        val starColor = if (style.decor == GardenDecor.SPARKLES && style.backdrop != GardenBackdrop.NIGHT && stage != PlantStage.STARRY)
            0xFFF4C553.toInt() else 0xFFFFFFFF.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.4f
        paint.color = starColor
        for ((sx, sy) in listOf(36f to 21f, 99f to 16f, 124f to 72f, 15f to 71f)) {
            repeat(4) { i ->
                canvas.save()
                canvas.rotate(45f * i, sx, sy)
                canvas.drawLine(sx, sy - 4.5f, sx, sy + 4.5f, paint)
                canvas.restore()
            }
        }
        paint.style = Paint.Style.FILL
    }
    if (style.decor == GardenDecor.FIREFLIES) {
        for ((fx, fy) in listOf(26f to 46f, 114f to 42f, 30f to 78f, 112f to 74f, 70f to 15f)) {
            paint.color = Color(0xFFFFE57F).copy(alpha = 0.35f).toArgb()
            canvas.drawCircle(fx, fy, 6f, paint)
            paint.color = 0xFFFFF8C4.toInt()
            canvas.drawCircle(fx, fy, 2.4f, paint)
        }
    }

    if (stage == PlantStage.SEED) {
        canvas.save()
        canvas.rotate(-30f, 70f, 81f)
        paint.color = 0xFF91583A.toInt(); canvas.drawOval(RectF(61f, 75f, 79f, 87f), paint)
        paint.color = 0xFFE6AF76.toInt(); canvas.drawOval(RectF(64f, 77f, 74f, 80f), paint)
        canvas.restore()
    } else if (style.species == PlantSpecies.CACTUS) {
        val height = when (stage) {
            PlantStage.SPROUT -> 22f
            PlantStage.LEAVES -> 34f
            PlantStage.STEM -> 44f
            else -> 50f
        }
        paint.color = 0xFF4B9467.toInt()
        canvas.drawRoundRect(RectF(56f, 88f - height, 84f, 90f), 14f, 14f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.strokeCap = Paint.Cap.ROUND
        paint.color = 0xFF7BC092.toInt()
        canvas.drawLine(65f, 92f - height, 65f, 86f, paint)
        canvas.drawLine(75f, 92f - height, 75f, 86f, paint)
        paint.style = Paint.Style.FILL; paint.color = 0xFF4B9467.toInt()
        if (stage >= PlantStage.LEAVES) {
            canvas.drawRoundRect(RectF(42f, 60f, 58f, 71f), 6f, 6f, paint)
            canvas.drawRoundRect(RectF(42f, 48f, 53f, 68f), 6f, 6f, paint)
        }
        if (stage >= PlantStage.STEM) {
            canvas.drawRoundRect(RectF(82f, 56f, 98f, 67f), 6f, 6f, paint)
            canvas.drawRoundRect(RectF(87f, 44f, 98f, 64f), 6f, 6f, paint)
        }
        val crownY = 88f - height
        if (stage == PlantStage.BUD) {
            paint.color = accent.toArgb(); canvas.drawOval(RectF(62f, crownY - 12f, 78f, crownY + 4f), paint)
        }
        if (stage == PlantStage.OPENING) drawBlossom(canvas, paint, 70f, crownY - 4f, 11f, accent, PlantSpecies.SAKURA)
        if (stage >= PlantStage.TWINS) drawBlossom(canvas, paint, 47f, 47f, 10f, accent, PlantSpecies.SAKURA)
        if (stage >= PlantStage.BOUQUET) drawBlossom(canvas, paint, 92f, 43f, 10f, accent, PlantSpecies.SAKURA)
        if (stage >= PlantStage.BUTTERFLY) drawButterfly(canvas, paint, 105f, 28f, Color(0xFFF4A44E))
        if (stage >= PlantStage.SWARM) drawButterfly(canvas, paint, 35f, 28f, Color(0xFFB581D9))
        if (stage >= PlantStage.FLOWER) drawBlossom(canvas, paint, 70f, crownY - 5f, 16f, accent, PlantSpecies.SAKURA)
    } else {
        val top = when (stage) {
            PlantStage.SPROUT -> 69f
            PlantStage.LEAVES -> 54f
            PlantStage.STEM -> 39f
            else -> 34f
        }
        val green = 0xFF398460.toInt()
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f; paint.strokeCap = Paint.Cap.ROUND
        paint.color = green
        canvas.drawLine(70f, 87f, 70f, top, paint)
        paint.style = Paint.Style.FILL
        val leaves = if (stage == PlantStage.SPROUT) 2 else if (stage == PlantStage.LEAVES) 4 else 6
        for (i in 0 until leaves) {
            val baseY = 82f - i * 8f
            canvas.save()
            canvas.rotate(if (i % 2 == 0) -60f else 60f, 70f, baseY)
            canvas.translate(70f, baseY)
            val leaf = Path().apply {
                moveTo(0f, 0f)
                cubicTo(-13f, -5f, -7f, -19f, 0f, -25f)
                cubicTo(9f, -15f, 10f, -6f, 0f, 0f)
            }
            paint.color = if (i % 2 == 0) green else 0xFF72AF60.toInt()
            canvas.drawPath(leaf, paint)
            canvas.restore()
        }
        if (stage == PlantStage.BUD) {
            paint.color = accent.toArgb(); canvas.drawOval(RectF(60f, 20f, 80f, 44f), paint)
        }
        if (stage == PlantStage.OPENING) drawBlossom(canvas, paint, 70f, 34f, 12f, accent, style.species)
        if (stage >= PlantStage.TWINS) {
            for (x in listOf(36f, 104f)) {
                if (stage == PlantStage.TWINS && x > 70f) continue
                paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f; paint.color = green
                canvas.drawLine(70f, 87f, x, 51f, paint)
                paint.style = Paint.Style.FILL
                drawBlossom(canvas, paint, x, 51f, 14f, accent, style.species)
            }
        }
        if (stage >= PlantStage.MEADOW) {
            for (x in listOf(29f, 111f)) {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = green
                canvas.drawLine(70f, 87f, x, 76f, paint)
                paint.style = Paint.Style.FILL
                drawBlossom(canvas, paint, x, 76f, 10f, Color(0xFFE57893), style.species)
            }
        }
        if (stage >= PlantStage.BUTTERFLY) drawButterfly(canvas, paint, 105f, 30f, Color(0xFFF4A44E))
        if (stage >= PlantStage.SWARM) drawButterfly(canvas, paint, 36f, 30f, Color(0xFFB581D9))
        if (stage >= PlantStage.FLOWER) drawBlossom(canvas, paint, 70f, 34f, 21f, accent, style.species)
    }
    return bitmap
}

private fun drawPot(canvas: Canvas, paint: Paint, color: Color, style: PotStyle) {
    val light = lerp(color, Color.White, 0.55f)
    val potPath = Path().apply {
        moveTo(43f, 92f); lineTo(97f, 92f); lineTo(91f, 117f)
        quadTo(90f, 123f, 84f, 123f); lineTo(56f, 123f)
        quadTo(50f, 123f, 49f, 117f); close()
    }
    paint.shader = LinearGradient(42f, 0f, 95f, 0f, intArrayOf(color.toArgb(), light.toArgb(), color.toArgb()), null, Shader.TileMode.CLAMP)
    canvas.drawPath(potPath, paint)
    paint.shader = null
    paint.color = color.toArgb()
    canvas.drawRoundRect(RectF(39f, 87f, 101f, 97f), 4f, 4f, paint)
    paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.5f; paint.strokeCap = Paint.Cap.ROUND
    paint.color = light.toArgb()
    canvas.drawLine(44f, 90f, 78f, 90f, paint)
    when (style) {
        PotStyle.TERRACOTTA -> {
            paint.strokeWidth = 3f; paint.color = Color(0xFFF5E6D3).copy(alpha = 0.85f).toArgb()
            canvas.drawLine(47f, 106f, 93f, 106f, paint)
        }
        PotStyle.CERAMIC -> {
            paint.style = Paint.Style.FILL; paint.color = 0xFFD68FA5.toInt()
            for (x in listOf(56f, 70f, 84f)) canvas.drawCircle(x, 108f, 2.8f, paint)
        }
        PotStyle.BAMBOO -> {
            paint.strokeWidth = 1.5f; paint.color = Color(0xFF7D5A2E).copy(alpha = 0.6f).toArgb()
            canvas.drawLine(46f, 103f, 94f, 103f, paint)
            canvas.drawLine(48f, 113f, 92f, 113f, paint)
        }
        else -> {
            paint.style = Paint.Style.FILL; paint.color = Color.White.copy(alpha = 0.88f).toArgb()
            val heart = Path().apply {
                moveTo(70f, 116f)
                cubicTo(54f, 105f, 66f, 100f, 70f, 106f)
                cubicTo(74f, 100f, 86f, 105f, 70f, 116f)
            }
            canvas.drawPath(heart, paint)
        }
    }
    paint.style = Paint.Style.FILL
}

private fun drawButterfly(canvas: Canvas, paint: Paint, x: Float, y: Float, color: Color) {
    canvas.save()
    canvas.rotate(-20f, x, y)
    for (side in listOf(-1f, 1f)) {
        paint.color = color.toArgb(); canvas.drawCircle(x + side * 5f, y - 3f, 5f, paint)
        paint.color = lerp(color, Color.White, 0.4f).toArgb(); canvas.drawCircle(x + side * 4f, y + 4f, 3.5f, paint)
    }
    paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.strokeCap = Paint.Cap.ROUND
    paint.color = 0xFF5D4058.toInt()
    canvas.drawLine(x, y - 5f, x, y + 6f, paint)
    paint.style = Paint.Style.FILL
    canvas.restore()
}

private fun drawBlossom(canvas: Canvas, paint: Paint, x: Float, y: Float, r: Float, color: Color, species: PlantSpecies) {
    when (species) {
        PlantSpecies.TULIP -> {
            paint.color = lerp(color, Color.Black, 0.08f).toArgb()
            canvas.drawOval(RectF(x - r * 0.78f, y - r * 0.85f, x + r * 0.07f, y + r * 0.60f), paint)
            canvas.drawOval(RectF(x - r * 0.07f, y - r * 0.85f, x + r * 0.78f, y + r * 0.60f), paint)
            paint.color = lerp(color, Color.White, 0.22f).toArgb()
            canvas.drawOval(RectF(x - r * 0.46f, y - r * 0.98f, x + r * 0.46f, y + r * 0.57f), paint)
        }
        PlantSpecies.SUNFLOWER -> {
            repeat(12) { i ->
                canvas.save(); canvas.rotate(i * 30f, x, y)
                paint.color = if (i % 2 == 0) 0xFFF6C33B.toInt() else 0xFFFBD966.toInt()
                canvas.drawOval(RectF(x - r * 0.2f, y - r * 1.05f, x + r * 0.2f, y - r * 0.25f), paint)
                canvas.restore()
            }
            paint.color = 0xFF6B3E26.toInt(); canvas.drawCircle(x, y, r * 0.48f, paint)
            paint.color = 0xFF8C5636.toInt(); canvas.drawCircle(x, y - r * 0.05f, r * 0.32f, paint)
        }
        PlantSpecies.SAKURA -> {
            paint.color = lerp(color, Color(0xFFFFB7CE), 0.55f).toArgb()
            repeat(5) { i ->
                canvas.save(); canvas.rotate(i * 72f, x, y)
                canvas.drawOval(RectF(x - r * 0.34f, y - r * 0.96f, x + r * 0.34f, y - r * 0.11f), paint)
                canvas.restore()
            }
            paint.color = 0xFFF6E299.toInt(); canvas.drawCircle(x, y, r * 0.26f, paint)
        }
        PlantSpecies.CLASSIC, PlantSpecies.CACTUS -> {
            repeat(8) { i ->
                canvas.save(); canvas.rotate(i * 45f, x, y)
                paint.color = lerp(color, Color.White, if (i % 2 == 0) 0.12f else 0.34f).toArgb()
                canvas.drawOval(RectF(x - r * 0.26f, y - r, x + r * 0.26f, y - r * 0.17f), paint)
                canvas.restore()
            }
            paint.color = 0xFFE79731.toInt(); canvas.drawCircle(x, y, r * 0.39f, paint)
            paint.color = 0xFFFFDD80.toInt(); canvas.drawCircle(x, y, r * 0.32f, paint)
            paint.color = 0xFFFFFFFF.toInt(); canvas.drawCircle(x - r * 0.1f, y - r * 0.1f, r * 0.09f, paint)
        }
    }
}

class GardenNextPlant : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habits = HabitRepository.get(context).habits()
        if (habits.isEmpty()) return
        updateAppWidgetState(context, glanceId) { prefs ->
            val current = habits.indexOfFirst { it.id == prefs[gardenHabitKey] }.coerceAtLeast(0)
            prefs[gardenHabitKey] = habits[(current + 1) % habits.size].id
        }
        GardenWidget().update(context, glanceId)
    }
}

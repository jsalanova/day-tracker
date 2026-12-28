package com.diaadia.app.logic

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.diaadia.app.R
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object GardenPostcardExporter {
    fun createPostcardUri(
        context: Context,
        style: GardenStyle,
        gardenState: JapaneseGardenState,
        stats: List<HabitStats>,
        wateredToday: Int,
        activeToday: Int,
        heroName: String,
        heroAvatar: String,
        heroLevel: Int,
        heroClass: String,
        today: Long,
    ): Uri {
        val width = 1080
        val sceneSize = 980
        val pad = 50
        val height = 1320
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Warm archival paper frame
        val effectiveBackdrop = style.backdrop.resolveForHour(LocalTime.now().hour)
        val nightMode = effectiveBackdrop == GardenBackdrop.NIGHT
        val frameBg = if (nightMode) Color.parseColor("#181C2B") else Color.parseColor("#FAF6F0")
        val inkColor = if (nightMode) Color.parseColor("#ECEFF4") else Color.parseColor("#2A2622")
        val mutedColor = if (nightMode) Color.parseColor("#A5B0C6") else Color.parseColor("#6B645C")
        val accentColor = if (nightMode) Color.parseColor("#CBA6F7") else Color.parseColor("#2E7D6B")

        canvas.drawColor(frameBg)

        // Draw rounded Ghibli background scene
        val bgRes = when {
            nightMode -> R.drawable.garden_bg_night
            effectiveBackdrop == GardenBackdrop.SUNSET -> R.drawable.garden_bg_sunset
            effectiveBackdrop == GardenBackdrop.DAWN -> R.drawable.garden_bg_dawn
            style.season == GardenSeason.AUTUMN -> R.drawable.garden_bg_autumn
            style.season == GardenSeason.WINTER -> R.drawable.garden_bg_winter
            else -> R.drawable.garden_bg_day
        }

        val sceneRect = RectF(pad.toFloat(), pad.toFloat(), (pad + sceneSize).toFloat(), (pad + sceneSize).toFloat())
        val saveCount = canvas.save()
        val clipPath = android.graphics.Path().apply { addRoundRect(sceneRect, 44f, 44f, android.graphics.Path.Direction.CW) }
        canvas.clipPath(clipPath)

        fun drawRes(resId: Int, dst: RectF) {
            val bmp = BitmapFactory.decodeResource(context.resources, resId) ?: return
            canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            bmp.recycle()
        }

        drawRes(bgRes, sceneRect)

        // Optional Zen structure
        val structRes = when (style.structure) {
            GardenStructure.TORII_GATE -> R.drawable.garden_struct_torii
            GardenStructure.TEA_HOUSE -> R.drawable.garden_struct_teahouse
            GardenStructure.BAMBOO_FOUNTAIN -> R.drawable.garden_struct_fountain
            GardenStructure.NONE -> null
        }
        if (structRes != null) {
            val sRect = when (style.structure) {
                GardenStructure.BAMBOO_FOUNTAIN -> RectF(pad + sceneSize * 0.72f, pad + sceneSize * 0.56f, pad + sceneSize * 0.92f, pad + sceneSize * 0.76f)
                else -> RectF(pad + sceneSize * 0.55f, pad + sceneSize * 0.24f, pad + sceneSize * 0.80f, pad + sceneSize * 0.48f)
            }
            drawRes(structRes, sRect)
        }

        // Koi + Lotuses on the pond
        drawRes(R.drawable.garden_lotus_pink, RectF(pad + sceneSize * 0.24f, pad + sceneSize * 0.58f, pad + sceneSize * 0.36f, pad + sceneSize * 0.70f))
        if (gardenState.lotusCount >= 2) {
            drawRes(R.drawable.garden_lotus_gold, RectF(pad + sceneSize * 0.50f, pad + sceneSize * 0.61f, pad + sceneSize * 0.61f, pad + sceneSize * 0.72f))
        }
        drawRes(R.drawable.garden_koi_kohaku, RectF(pad + sceneSize * 0.36f, pad + sceneSize * 0.54f, pad + sceneSize * 0.52f, pad + sceneSize * 0.65f))
        if (gardenState.koiCount >= 3) {
            drawRes(R.drawable.garden_koi_gold, RectF(pad + sceneSize * 0.56f, pad + sceneSize * 0.55f, pad + sceneSize * 0.70f, pad + sceneSize * 0.65f))
        }

        // Foreground habit plants (up to 5)
        val shown = stats.take(5)
        shown.forEachIndexed { idx, st ->
            val p = st.plant()
            val plantRes = when (p.stage) {
                PlantStage.SEED, PlantStage.SPROUT -> R.drawable.garden_plant_1
                PlantStage.LEAVES, PlantStage.STEM -> R.drawable.garden_plant_2
                PlantStage.BUD, PlantStage.OPENING -> R.drawable.garden_plant_3
                PlantStage.FLOWER, PlantStage.TWINS -> R.drawable.garden_plant_4
                PlantStage.BOUQUET, PlantStage.MEADOW, PlantStage.BUTTERFLY -> R.drawable.garden_plant_5
                else -> R.drawable.garden_plant_6
            }
            val cx = pad + sceneSize * (if (shown.size == 1) 0.5f else 0.17f + idx * (0.66f / (shown.size - 1)))
            val cy = pad + sceneSize * (if (idx % 2 == 0) 0.84f else 0.87f)
            val half = sceneSize * 0.11f
            drawRes(plantRes, RectF(cx - half, cy - half * 1.35f, cx + half, cy + half * 0.55f))
        }

        // Companion
        val compRes = when (style.companion) {
            GardenCompanion.CAT -> if (nightMode) R.drawable.garden_comp_cat else R.drawable.garden_comp_cat_awake
            GardenCompanion.KITSUNE -> if (nightMode) R.drawable.garden_comp_kitsune else R.drawable.garden_kitsune_sit
            GardenCompanion.DUCKLINGS -> R.drawable.garden_comp_duck
            GardenCompanion.TURTLE -> R.drawable.garden_comp_turtle
            GardenCompanion.CRANE -> R.drawable.garden_comp_crane
            GardenCompanion.SPIRITS -> R.drawable.garden_comp_kodama
            else -> if (GardenBloom.KITSUNE_SPIRIT in gardenState.blooms) {
                if (nightMode) R.drawable.garden_comp_kitsune else R.drawable.garden_kitsune_sit
            } else null
        }
        if (compRes != null) {
            drawRes(compRes, RectF(pad + sceneSize * 0.08f, pad + sceneSize * 0.64f, pad + sceneSize * 0.24f, pad + sceneSize * 0.80f))
        }

        // Top-left season pill inside scene
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B018201E") }
        val pillRect = RectF(pad + 26f, pad + 26f, pad + 420f, pad + 88f)
        canvas.drawRoundRect(pillRect, 31f, 31f, pillPaint)
        val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("${style.season.label}", pad + 52f, pad + 67f, pillText)

        canvas.restoreToCount(saveCount)

        // Postcard footer text
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 30f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val y0 = pad + sceneSize + 78f
        canvas.drawText("Mi jardín · Día a Día", pad.toFloat(), y0, titlePaint)
        val dateStr = LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", Locale("es")))
        val dateW = subPaint.measureText(dateStr)
        canvas.drawText(dateStr, width - pad - dateW, y0, subPaint)

        val statusLine = when {
            activeToday > 0 && wateredToday == activeToday -> "✨ Jardín en armonía · $wateredToday/$activeToday regadas hoy"
            activeToday > 0 -> "🌿 $wateredToday de $activeToday plantas regadas hoy"
            else -> "🌿 Cultivando hábitos paso a paso"
        }
        canvas.drawText(statusLine, pad.toFloat(), y0 + 54f, accentPaint)

        val heroLine = "$heroAvatar $heroName · Nvl $heroLevel ($heroClass) · ${gardenState.blooms.size}/${GardenBloom.entries.size} elementos"
        canvas.drawText(heroLine, pad.toFloat(), y0 + 106f, subPaint)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "postal-jardin-${System.currentTimeMillis()}.png")
        file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 95, out) }
        bitmap.recycle()
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun sharePostcard(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Mi jardín en Día a Día 🌿")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir postal del jardín").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

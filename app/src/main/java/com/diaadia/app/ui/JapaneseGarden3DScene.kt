package com.diaadia.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.diaadia.app.data.Mood
import com.diaadia.app.logic.AvatarConfig
import com.diaadia.app.logic.AvatarPayloadSerializer
import com.diaadia.app.logic.DailyGardenEvent
import com.diaadia.app.logic.GardenBackdrop
import com.diaadia.app.logic.GardenBloom
import com.diaadia.app.logic.GardenCareAction
import com.diaadia.app.logic.GardenCompanion
import com.diaadia.app.logic.GardenSoundEngine
import com.diaadia.app.logic.GardenStyle
import com.diaadia.app.logic.HabitPlantSpecies
import com.diaadia.app.logic.HabitStats
import com.diaadia.app.logic.JapaneseGardenState
import com.diaadia.app.logic.PlantStage
import com.diaadia.app.logic.dailyGardenEventForDay
import com.diaadia.app.logic.plant
import com.diaadia.app.logic.resolvedRpgAttribute
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

private const val GARDEN_3D_HOST = "garden.local"
private const val GARDEN_3D_ENTRY_URL = "https://$GARDEN_3D_HOST/index.html"
private const val TAG_GARDEN_3D = "Garden3D"

internal fun Context.garden3DModeEnabled(): Boolean =
    getSharedPreferences("garden_tamagotchi", Context.MODE_PRIVATE).getBoolean("garden_3d_mode", false)

internal fun Context.saveGarden3DModeEnabled(enabled: Boolean) {
    getSharedPreferences("garden_tamagotchi", Context.MODE_PRIVATE)
        .edit()
        .putBoolean("garden_3d_mode", enabled)
        .apply()
}

/**
 * Custom WebView that prevents parent LazyColumn from stealing vertical drag gestures
 * while orbiting the 3D Japanese garden camera.
 */
private class OrbitFriendlyWebView(context: Context) : WebView(context) {
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onTouchEvent(event)
    }
}

private class Garden3DBridge(
    private val onReady: () -> Unit,
    private val onSelectHabit: (Long) -> Unit,
    private val onCareInteraction: () -> Unit,
    private val onCollectDailyGift: () -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onSceneReady() {
        mainHandler.post { onReady() }
    }

    @JavascriptInterface
    fun onSelectHabit(idStr: String) {
        val id = idStr.toLongOrNull() ?: return
        mainHandler.post { onSelectHabit(id) }
    }

    @JavascriptInterface
    fun onCareInteraction() {
        mainHandler.post { onCareInteraction() }
    }

    @JavascriptInterface
    fun onCollectDailyGift() {
        mainHandler.post { onCollectDailyGift() }
    }
}

private fun mimeTypeAndEncodingFor(path: String): Pair<String, String?> = when {
    path.endsWith(".html", ignoreCase = true) -> "text/html" to "utf-8"
    path.endsWith(".js", ignoreCase = true) || path.endsWith(".mjs", ignoreCase = true) -> "application/javascript" to "utf-8"
    path.endsWith(".css", ignoreCase = true) -> "text/css" to "utf-8"
    path.endsWith(".json", ignoreCase = true) -> "application/json" to "utf-8"
    path.endsWith(".glb", ignoreCase = true) -> "model/gltf-binary" to null
    path.endsWith(".gltf", ignoreCase = true) -> "model/gltf+json" to "utf-8"
    path.endsWith(".png", ignoreCase = true) -> "image/png" to null
    path.endsWith(".webp", ignoreCase = true) -> "image/webp" to null
    else -> "application/octet-stream" to null
}

internal fun buildGarden3DStateJson(
    stats: List<HabitStats>,
    gardenState: JapaneseGardenState,
    style: GardenStyle,
    habitSpecies: Map<Long, HabitPlantSpecies>,
    selectedHabitId: Long?,
    todayMood: Mood?,
    allDoneToday: Boolean,
    companionDisplayName: String,
    dailyEvent: DailyGardenEvent,
    dailyGiftAvailable: Boolean,
    heroName: String = "Aventurero",
    heroAvatarConfig: AvatarConfig = AvatarConfig(),
    heroLevel: Int = 1,
): String {
    val todayDate = LocalDate.now()
    val effectiveSeason = style.season.resolveForMonth(todayDate.monthValue)
    val effectiveBackdrop = style.backdrop.resolveForHour(LocalTime.now().hour)
    val plants = stats.map { it to it.plant() }
    val nightMode = effectiveBackdrop == GardenBackdrop.NIGHT ||
        (effectiveBackdrop == GardenBackdrop.AUTO && plants.any { it.second.stage == PlantStage.STARRY })
    val zenRain = style.syncMoodWeather && (todayMood == Mood.LOW || todayMood == Mood.VERY_LOW)
    val visibleBlooms = style.visibleBlooms(gardenState.blooms)
    val activeCompanions = style.activeCompanions(gardenState.blooms)

    val habitsJson = JSONArray()
    plants.forEach { (st, pl) ->
        val habit = st.progress.habit
        val species = (habitSpecies[habit.id] ?: HabitPlantSpecies.AUTO).resolve(habit.resolvedRpgAttribute())
        habitsJson.put(
            JSONObject().apply {
                put("id", habit.id)
                put("name", habit.name)
                put("emoji", habit.emoji)
                put("stageIndex", pl.stage.ordinal)
                put("color", (habit.color and 0x00FFFFFFL).toInt())
                put("species", species.name)
                put("doneToday", st.progress.doneToday)
            },
        )
    }

    return JSONObject().apply {
        put("season", effectiveSeason.name)
        put("backdrop", if (nightMode) "NIGHT" else effectiveBackdrop.name)
        put("structure", style.structure.name)
        put("companionName", companionDisplayName)
        put("showHero", style.showHeroInGarden)
        put("heroName", heroName.ifBlank { "Aventurero" })
        put("heroAvatar", AvatarPayloadSerializer.toViewerJsonObject(heroAvatarConfig, heroLevel))
        // Always welcome the 3D skeletal Fox when Kitsune is active OR no other companion overrides it
        put("showKitsune", GardenCompanion.KITSUNE in activeCompanions || activeCompanions.isEmpty())
        put("showDucklings", GardenCompanion.DUCKLINGS in activeCompanions)
        put("showCat", GardenCompanion.CAT in activeCompanions)
        put("showFrog", GardenBloom.POND_FROG in visibleBlooms || stats.isNotEmpty())
        put("showCairn", GardenBloom.ZEN_CAIRN in visibleBlooms)
        put("showButterflies", GardenBloom.GARDEN_BUTTERFLIES in visibleBlooms || stats.isNotEmpty())
        put("showFloatingLantern", GardenBloom.FLOATING_LANTERN in visibleBlooms)
        put("allDoneToday", allDoneToday)
        put("zenRain", zenRain)
        put("koiCount", gardenState.koiCount.coerceIn(2, 6))
        put("lotusCount", gardenState.lotusCount.coerceIn(1, 3))
        put("selectedHabitId", selectedHabitId ?: -1L)
        put("dailyGiftAvailable", dailyGiftAvailable)
        put("dailyEvent", dailyEvent.name)
        put("habits", habitsJson)
    }.toString()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun JapaneseGarden3DScene(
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
    habitSpecies: Map<Long, HabitPlantSpecies> = emptyMap(),
    onQuickWater: ((Long) -> Unit)? = null,
    heroName: String = "Aventurero",
    heroAvatar: String = "🧙",
    heroAvatarConfig: AvatarConfig = AvatarConfig(),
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
    val scope = rememberCoroutineScope()
    val currentOnSelectHabit by rememberUpdatedState(onSelectHabit)
    val currentOnCare by rememberUpdatedState(onCareInteraction)
    val currentOnCollectGift by rememberUpdatedState(onCollectDailyGift)

    var sceneReady by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val stateJson = remember(
        stats,
        gardenState,
        style,
        habitSpecies,
        selectedHabitId,
        todayMood,
        allDoneToday,
        companionDisplayName,
        dailyEvent,
        dailyGiftAvailable,
        heroName,
        heroAvatarConfig,
        heroLevel,
    ) {
        buildGarden3DStateJson(
            stats = stats,
            gardenState = gardenState,
            style = style,
            habitSpecies = habitSpecies,
            selectedHabitId = selectedHabitId,
            todayMood = todayMood,
            allDoneToday = allDoneToday,
            companionDisplayName = companionDisplayName,
            dailyEvent = dailyEvent,
            dailyGiftAvailable = dailyGiftAvailable,
            heroName = heroName,
            heroAvatarConfig = heroAvatarConfig,
            heroLevel = heroLevel,
        )
    }

    LaunchedEffect(sceneReady, stateJson) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (sceneReady) {
            wv.evaluateJavascript("window.updateGardenState(${JSONObject.quote(stateJson)})", null)
        }
    }

    LaunchedEffect(careActionTrigger, sceneReady) {
        val action = careActionTrigger?.first ?: return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        if (!sceneReady) return@LaunchedEffect
        when (action) {
            GardenCareAction.FEED_KOI -> GardenSoundEngine.playWaterSplash(scope)
            GardenCareAction.PET_COMPANION -> GardenSoundEngine.playPetChime(scope)
            GardenCareAction.BREEZE_CHIME -> GardenSoundEngine.playFurinChime(scope)
            GardenCareAction.COLLECT_GIFT -> GardenSoundEngine.playWateringSparkle(scope)
        }
        wv.evaluateJavascript("window.triggerGardenAction(${JSONObject.quote(action.name)}, null)", null)
    }

    LaunchedEffect(wateringHabitId, wateringSeq, sceneReady) {
        val hid = wateringHabitId ?: return@LaunchedEffect
        if (wateringSeq <= 0 || !sceneReady) return@LaunchedEffect
        GardenSoundEngine.playWateringSparkle(scope)
        webViewRef?.evaluateJavascript("window.triggerGardenAction('WATER_PLANT', $hid)", null)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                runCatching { evaluateJavascript("window.disposeGardenScene && window.disposeGardenScene()", null) }
                stopLoading()
                removeJavascriptInterface("AndroidGarden")
                destroy()
            }
            webViewRef = null
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (fullscreenMode) 0.dp else 28.dp),
        tonalElevation = if (fullscreenMode) 0.dp else 2.dp,
        shadowElevation = if (fullscreenMode) 0.dp else 3.dp,
    ) {
        Box(
            if (fullscreenMode) Modifier.fillMaxSize()
            else Modifier.fillMaxWidth().aspectRatio(1f).heightIn(max = 440.dp),
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = "Jardín japonés interactivo en 3D" },
                factory = { ctx ->
                    OrbitFriendlyWebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(android.graphics.Color.parseColor("#182B2B"))
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        overScrollMode = View.OVER_SCROLL_NEVER

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            cacheMode = WebSettings.LOAD_NO_CACHE
                            mediaPlaybackRequiresUserGesture = false
                        }

                        addJavascriptInterface(
                            Garden3DBridge(
                                onReady = { sceneReady = true },
                                onSelectHabit = { id -> currentOnSelectHabit(id) },
                                onCareInteraction = { currentOnCare?.invoke() },
                                onCollectDailyGift = { currentOnCollectGift?.invoke() },
                            ),
                            "AndroidGarden",
                        )

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(cm: ConsoleMessage): Boolean {
                                val msg = "${cm.message()} (${cm.sourceId()}:${cm.lineNumber()})"
                                if (cm.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                    Log.e(TAG_GARDEN_3D, msg)
                                } else {
                                    Log.i(TAG_GARDEN_3D, msg)
                                }
                                return true
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView,
                                request: WebResourceRequest,
                            ): WebResourceResponse? {
                                val uri = request.url ?: return null
                                if (uri.host != GARDEN_3D_HOST) return null
                                val rawPath = uri.encodedPath.orEmpty().trimStart('/').ifEmpty { "index.html" }
                                if (rawPath.contains("..") || rawPath.contains('\\') || rawPath.contains('%') || rawPath.contains('\u0000')) {
                                    return WebResourceResponse("text/plain", "utf-8", 403, "Forbidden", emptyMap(), null)
                                }
                                val safePath = rawPath
                                return try {
                                    val stream = ctx.assets.open("garden3d/$safePath")
                                    val (mime, encoding) = mimeTypeAndEncodingFor(safePath)
                                    WebResourceResponse(
                                        mime,
                                        encoding,
                                        200,
                                        "OK",
                                        mapOf(
                                            "Access-Control-Allow-Origin" to "*",
                                            "Cache-Control" to "no-cache",
                                        ),
                                        stream,
                                    )
                                } catch (e: Exception) {
                                    Log.w(TAG_GARDEN_3D, "Asset not found: garden3d/$safePath", e)
                                    WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), null)
                                }
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                super.onPageFinished(view, url)
                                // Fallback if JS onSceneReady fired before bridge was ready
                                view.postDelayed({ sceneReady = true }, 180)
                            }
                        }

                        webViewRef = this
                        loadUrl(GARDEN_3D_ENTRY_URL)
                    }
                },
            )

            // Smooth initial WebGL warmup curtain
            AnimatedVisibility(
                visible = !sceneReady,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF1A2D2C)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = Color(0xFFA7E3B8),
                            strokeWidth = 2.5.dp,
                        )
                        Text(
                            "Despertando jardín 3D…",
                            color = Color.White.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            // Floating HUD matching 2D card polish
            if (!fullscreenMode) {
                if (onOpenHero != null) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clickable(onClick = onOpenHero),
                        shape = CircleShape,
                        color = Color(0xB8141E1C),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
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

                Row(
                    Modifier.align(Alignment.TopEnd).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        modifier = Modifier
                            .clickable {
                                webViewRef?.evaluateJavascript("window.triggerGardenAction('RESET_CAMERA', null)", null)
                            }
                            .semantics { contentDescription = "Centrar cámara 3D" },
                        shape = CircleShape,
                        color = Color(0xB8141C1B),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    ) {
                        Text("↻", Modifier.padding(horizontal = 8.dp, vertical = 5.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (onToggleAudio != null) {
                        Surface(
                            modifier = Modifier
                                .clickable(onClick = onToggleAudio)
                                .semantics { contentDescription = if (audioEnabled) "Silenciar sonido zen" else "Activar sonido zen" },
                            shape = CircleShape,
                            color = Color(0xB8141C1B),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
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
                            color = Color(0xB8141C1B),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        ) {
                            Text("📸", Modifier.padding(horizontal = 8.dp, vertical = 5.dp), fontSize = 12.sp)
                        }
                    }
                    if (onOpenZenMode != null) {
                        Surface(
                            modifier = Modifier
                                .clickable(onClick = onOpenZenMode)
                                .semantics { contentDescription = "Modo Zen pantalla completa" },
                            shape = CircleShape,
                            color = Color(0xB8141C1B),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        ) {
                            Text("⛶", Modifier.padding(horizontal = 8.dp, vertical = 5.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Quick-water pill for currently selected habit if pending today
                if (onQuickWater != null && !vacationPaused) {
                    val sel = stats.firstOrNull { it.progress.habit.id == selectedHabitId }
                    if (sel != null && !sel.progress.doneToday && sel.progress.habit.weekdays.includes(sel.progress.day)) {
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(1.5.dp, Color.White, CircleShape)
                                .clickable { onQuickWater(sel.progress.habit.id) }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Text(
                                "💧 Regar ${sel.progress.habit.emoji}",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

package com.diaadia.app.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import com.diaadia.app.widget.HabitWidget
import com.diaadia.app.widget.GardenWidget
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

enum class ThemeMode(val label: String, val shortLabel: String) {
    SYSTEM("Según el sistema", "Sistema"),
    LIGHT("Claros", "Claros"),
    DARK("Oscuros", "Oscuros"),
}

enum class Palette(
    val key: String, val label: String, val primary: Color, val soft: Color, val paper: Color, val ink: Color,
    val mode: ThemeMode = ThemeMode.SYSTEM, val secondary: Color = primary, val tertiary: Color = ink,
) {
    // Según el sistema (adaptativos)
    Rose("rose", "Rosa empolvado", Color(0xFF994565), Color(0xFFFFDAE6), Color(0xFFFFF6F8), Color(0xFF422334)),
    Forest("forest", "Bosque", Color(0xFF235B48), Color(0xFFDDEDE3), Color(0xFFF8F7F2), Color(0xFF202D27)),
    Lavender("lavender", "Lavanda", Color(0xFF685095), Color(0xFFEADFFF), Color(0xFFFAF7FF), Color(0xFF332749)),
    Ocean("ocean", "Océano", Color(0xFF245F82), Color(0xFFD3EDFF), Color(0xFFF4FAFF), Color(0xFF173344)),
    Terracotta("terracotta", "Terracota", Color(0xFFA6492B), Color(0xFFF8E3DA), Color(0xFFFFF9F6), Color(0xFF3E241C)),
    Matcha("matcha", "Matcha", Color(0xFF3A6944), Color(0xFFE1EFE2), Color(0xFFF7FAF6), Color(0xFF213325)),

    // Claros
    Sakura("sakura", "Sakura", Color(0xFFB33B64), Color(0xFFFCE6EE), Color(0xFFFFF8FA), Color(0xFF4A2334),
        ThemeMode.LIGHT, Color(0xFF567A5C), Color(0xFFC27942)),
    WarmPaper("warm-paper", "Papel cálido", Color(0xFF7A5C3E), Color(0xFFEFE7DC), Color(0xFFFAF6F0), Color(0xFF2F2720),
        ThemeMode.LIGHT, Color(0xFF4F725D), Color(0xFFB87333)),
    NordLight("nord-light", "Cielo nórdico", Color(0xFF3B6EA5), Color(0xFFE3ECF6), Color(0xFFF6F9FC), Color(0xFF243447),
        ThemeMode.LIGHT, Color(0xFF4F8A8B), Color(0xFFC87D4B)),
    Apricot("apricot", "Albaricoque", Color(0xFFA84C14), Color(0xFFFDEBD9), Color(0xFFFFF9F3), Color(0xFF472B19),
        ThemeMode.LIGHT, Color(0xFF4E7A64), Color(0xFFA83E56)),
    PineDawn("rose-pine-dawn", "Rosé Pine Dawn", Color(0xFF286983), Color(0xFFF2E9E1), Color(0xFFFAF4ED), Color(0xFF575279),
        ThemeMode.LIGHT, Color(0xFF907AA9), Color(0xFFEA9D34)),
    Latte("catppuccin-latte", "Catppuccin Latte", Color(0xFF7041B9), Color(0xFFE6E9EF), Color(0xFFEFF1F5), Color(0xFF4C4F69),
        ThemeMode.LIGHT, Color(0xFF1759AB), Color(0xFFAD2858)),
    Solarized("solarized-light", "Solarized Light", Color(0xFF17698E), Color(0xFFEEE8D5), Color(0xFFFDF6E3), Color(0xFF073642),
        ThemeMode.LIGHT, Color(0xFF10736F), Color(0xFF934710)),
    SageLight("sage-light", "Salvia", Color(0xFF3E6B52), Color(0xFFE3EFE6), Color(0xFFF7FBF8), Color(0xFF1F3328),
        ThemeMode.LIGHT, Color(0xFF5D7A8C), Color(0xFFB37444)),

    // Oscuros
    OledMidnight("oled-midnight", "Medianoche OLED", Color(0xFF8AB4F8), Color(0xFF141923), Color(0xFF000000), Color(0xFFF1F5F9),
        ThemeMode.DARK, Color(0xFFA5D6A7), Color(0xFFF6C177)),
    OneDark("one-dark", "One Dark", Color(0xFF61AFEF), Color(0xFF2C313C), Color(0xFF21252B), Color(0xFFABB2BF),
        ThemeMode.DARK, Color(0xFF98C379), Color(0xFFE5C07B)),
    Kanagawa("kanagawa", "Kanagawa", Color(0xFF7E9CD8), Color(0xFF2A2A37), Color(0xFF1F1F28), Color(0xFFDCD7BA),
        ThemeMode.DARK, Color(0xFF98BB6C), Color(0xFFE6C384)),
    Pine("rose-pine", "Rosé Pine", Color(0xFFEBC6BA), Color(0xFF26233A), Color(0xFF191724), Color(0xFFE0DEF4),
        ThemeMode.DARK, Color(0xFFC4A7E7), Color(0xFFF6C177)),
    Darcula("darcula", "Darcula", Color(0xFFFFAD62), Color(0xFF3C3F41), Color(0xFF2B2B2B), Color(0xFFD9DFE5),
        ThemeMode.DARK, Color(0xFF8CB9FF), Color(0xFFA5C989)),
    Dracula("dracula", "Dracula", Color(0xFFBD93F9), Color(0xFF383A4D), Color(0xFF282A36), Color(0xFFF8F8F2),
        ThemeMode.DARK, Color(0xFFFF79C6), Color(0xFF50FA7B)),
    Nord("nord", "Nord", Color(0xFF88C0D0), Color(0xFF3B4252), Color(0xFF2E3440), Color(0xFFECEFF4),
        ThemeMode.DARK, Color(0xFFA3BE8C), Color(0xFFEBCB8B)),
    TokyoNight("tokyo-night", "Tokyo Night", Color(0xFF7AA2F7), Color(0xFF292E42), Color(0xFF1A1B26), Color(0xFFC0CAF5),
        ThemeMode.DARK, Color(0xFFBB9AF7), Color(0xFF7DCFFF)),
    Mocha("catppuccin-mocha", "Catppuccin Mocha", Color(0xFFCBA6F7), Color(0xFF313244), Color(0xFF1E1E2E), Color(0xFFCDD6F4),
        ThemeMode.DARK, Color(0xFFF5C2E7), Color(0xFF94E2D5)),
    Gruvbox("gruvbox", "Gruvbox", Color(0xFFFABD2F), Color(0xFF3C3836), Color(0xFF282828), Color(0xFFEBDBB2),
        ThemeMode.DARK, Color(0xFFB8BB26), Color(0xFF83A598)),
    Everforest("everforest", "Everforest", Color(0xFFA7C080), Color(0xFF374247), Color(0xFF2D353B), Color(0xFFD3C6AA),
        ThemeMode.DARK, Color(0xFF83C092), Color(0xFFE6B98A)),
    Monokai("monokai", "Monokai", Color(0xFFA6E22E), Color(0xFF383830), Color(0xFF272822), Color(0xFFF8F8F2),
        ThemeMode.DARK, Color(0xFFF986BF), Color(0xFF66D9EF));

    val onPrimary get() = if (mode == ThemeMode.DARK) paper else Color.White

    fun isDark(systemDark: Boolean) = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    fun colors(dark: Boolean): ColorScheme {
        if (this == Pine || this == PineDawn) return pineColors()
        if (mode != ThemeMode.SYSTEM) return fixedColors()
        val surface = if (dark) lerp(ink, Color.Black, .52f) else paper
        val container = if (dark) lerp(ink, primary, .3f) else soft
        val text = if (dark) paper else ink
        val action = if (dark) lerp(soft, primary, .18f) else primary
        return (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = action, onPrimary = if (dark) ink else Color.White,
            secondary = action, onSecondary = if (dark) ink else Color.White,
            primaryContainer = container, onPrimaryContainer = text,
            secondaryContainer = container, onSecondaryContainer = text,
            background = surface, onBackground = text, surface = surface, onSurface = text,
            surfaceContainerLowest = if (dark) lerp(surface, Color.Black, .20f) else paper,
            surfaceContainerLow = if (dark) lerp(surface, text, .05f) else lerp(Color.White, paper, .25f),
            surfaceContainer = if (dark) lerp(surface, ink, .48f) else Color.White,
            surfaceContainerHigh = if (dark) lerp(surface, text, .13f) else Color.White,
            surfaceContainerHighest = if (dark) lerp(surface, text, .19f) else soft,
            surfaceVariant = lerp(surface, container, .60f),
            onSurfaceVariant = lerp(text, surface, .32f),
            outline = lerp(text, surface, .45f),
            outlineVariant = lerp(surface, text, if (dark) .20f else .14f),
            surfaceTint = action, inverseSurface = text, inverseOnSurface = surface,
            inversePrimary = if (dark) primary else soft,
        )
    }

    private fun fixedColors(): ColorScheme {
        val dark = mode == ThemeMode.DARK
        val card = if (dark) lerp(paper, soft, .74f) else lerp(Color.White, paper, .24f)
        val modal = if (dark) lerp(soft, ink, .10f) else Color.White
        val highest = if (dark) lerp(soft, ink, .16f) else soft
        val highlight = lerp(paper, secondary, if (dark) .18f else .14f)
        return (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = primary, onPrimary = onPrimary, secondary = secondary, onSecondary = onPrimary,
            tertiary = tertiary, onTertiary = onPrimary,
            primaryContainer = lerp(paper, primary, if (dark) .20f else .14f), onPrimaryContainer = ink,
            secondaryContainer = highlight, onSecondaryContainer = ink,
            tertiaryContainer = lerp(paper, tertiary, .16f), onTertiaryContainer = ink,
            background = paper, onBackground = ink, surface = paper, onSurface = ink,
            surfaceContainerLowest = paper,
            surfaceContainerLow = card,
            surfaceContainer = card,
            surfaceContainerHigh = modal,
            surfaceContainerHighest = highest,
            surfaceVariant = soft,
            onSurfaceVariant = lerp(ink, paper, if (dark) .32f else .36f),
            outline = lerp(ink, paper, .38f),
            outlineVariant = if (dark) lerp(soft, ink, .20f) else lerp(paper, ink, .16f),
            surfaceTint = primary, inverseSurface = ink, inverseOnSurface = paper, inversePrimary = paper,
        )
    }

    private fun pineColors(): ColorScheme {
        val dark = this == Pine
        val card = if (dark) Color(0xFF211E31) else Color(0xFFFFFCF7)
        val modal = if (dark) Color(0xFF2C2842) else Color(0xFFFFFFFF)
        val muted = if (dark) Color(0xFF9F9BB8) else Color(0xFF797593)
        val highlight = if (dark) Color(0xFF3E3A54) else Color(0xFFE6DFDA)
        val rose = if (dark) primary else Color(0xFFB4637A)
        return (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = primary, onPrimary = onPrimary,
            secondary = secondary, onSecondary = onPrimary,
            tertiary = tertiary, onTertiary = Color(0xFF191724),
            primaryContainer = soft, onPrimaryContainer = ink,
            secondaryContainer = highlight, onSecondaryContainer = ink,
            background = paper, onBackground = ink, surface = paper, onSurface = ink,
            surfaceContainerLowest = paper,
            surfaceContainerLow = card,
            surfaceContainer = card,
            surfaceContainerHigh = modal,
            surfaceContainerHighest = highlight,
            surfaceVariant = soft,
            onSurfaceVariant = muted,
            outline = muted,
            outlineVariant = highlight,
            surfaceTint = rose,
            inverseSurface = ink, inverseOnSurface = paper, inversePrimary = if (dark) paper else soft,
            error = if (dark) Color(0xFFEB6F92) else Color(0xFFB4637A),
        )
    }
}

data class Appearance(val palette: Palette = Palette.Rose, val hearts: Boolean = false)
val LocalAppearance = staticCompositionLocalOf { Appearance() }

private fun Context.preferences() = getSharedPreferences("appearance", Context.MODE_PRIVATE)

fun Context.appearance(): Appearance {
    val prefs = preferences()
    val palette = Palette.entries.firstOrNull { it.key == prefs.getString("palette", null) } ?: Palette.Rose
    return Appearance(palette, prefs.getBoolean("hearts", false))
}

fun Context.observeAppearance() = callbackFlow {
    val prefs = preferences()
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(appearance()) }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    trySend(appearance())
    awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
}.distinctUntilChanged()

@Composable
fun ComponentActivity.DiaADiaTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val appearance by remember { context.observeAppearance() }.collectAsState(remember { context.appearance() })
    val dark = appearance.palette.isDark(isSystemInDarkTheme())
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(LocalAppearance provides appearance) {
        MaterialTheme(colorScheme = appearance.palette.colors(dark)) {
            Surface(content = content)
        }
    }
}

@Composable
fun AppearanceSettings() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val current = LocalAppearance.current
    var modeFilter by remember { mutableStateOf<ThemeMode?>(null) }

    fun save(next: Appearance) {
        context.preferences().edit().putString("palette", next.palette.key).putBoolean("hearts", next.hearts).apply()
        scope.launch {
            HabitWidget().updateAll(context)
            GardenWidget().updateAll(context)
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Tema visual", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${current.palette.label} · ${current.palette.mode.shortLabel} (${Palette.entries.size} temas)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(current.palette.primary, current.palette.secondary, current.palette.tertiary).distinct().forEach { c ->
                        Box(Modifier.size(14.dp).background(c, CircleShape))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val options: List<Pair<ThemeMode?, String>> = listOf(
                    null to "Todos",
                    ThemeMode.SYSTEM to "Sistema",
                    ThemeMode.LIGHT to "Claros",
                    ThemeMode.DARK to "Oscuros",
                )
                options.forEach { (mode, label) ->
                    val active = modeFilter == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .selectable(active, role = Role.Tab) { modeFilter = mode },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (active) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Box(Modifier.padding(vertical = 7.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Compact horizontal swatch carousel (keeps all 26 palettes reachable in 1 swipe without 1.5 screens of vertical scroll!)
            val visiblePalettes = remember(modeFilter) {
                if (modeFilter == null) Palette.entries else Palette.entries.filter { it.mode == modeFilter }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                visiblePalettes.forEach { palette ->
                    PalettePreview(
                        palette = palette,
                        selected = current.palette == palette,
                        modifier = Modifier.width(138.dp).height(64.dp),
                    ) {
                        save(current.copy(palette = palette))
                    }
                }
            }
            Text(
                "Desliza horizontalmente para ver los ${visiblePalettes.size} temas →",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(current.hearts, role = Role.Switch) { save(current.copy(hearts = it)) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Corazones ❤️ 💔", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "En lugar de checks. Sin datos o con el día pendiente, la marca queda neutra.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(current.hearts, null)
            }
        }
    }
}

@Composable
private fun PalettePreview(palette: Palette, selected: Boolean, modifier: Modifier, select: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxHeight()
            .background(palette.soft, shape)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.primary else palette.ink.copy(alpha = 0.12f),
                shape = shape,
            )
            .selectable(selected, role = Role.RadioButton, onClick = select)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(palette.primary, palette.secondary, palette.tertiary).distinct().forEach {
                    Box(Modifier.size(11.dp).background(it, CircleShape))
                }
            }
            Text(
                palette.label,
                color = palette.ink,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Box(
                Modifier.size(20.dp).background(palette.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = palette.onPrimary, modifier = Modifier.size(13.dp))
            }
        }
    }
}

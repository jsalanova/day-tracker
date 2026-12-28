package com.diaadia.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import com.diaadia.app.data.HabitRepository
import com.diaadia.app.logic.computeStats
import com.diaadia.app.ui.DiaADiaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class WidgetSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(RESULT_CANCELED)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)
        if (info?.provider?.className != HabitWidgetReceiver::class.java.name) {
            finish()
            return
        }
        lifecycleScope.launch {
            val id = GlanceAppWidgetManager(this@WidgetSettingsActivity).getGlanceIdBy(widgetId)
            val prefs = getAppWidgetState(this@WidgetSettingsActivity, PreferencesGlanceStateDefinition, id)
            val isBrandNew = prefs[modularKey] == null && prefs[metricKey] == null && prefs[themeKey] == null
            val initialConfig = if (isBrandNew) {
                PendingWidgetConfigStore.consumeIfFresh(this@WidgetSettingsActivity)
                    ?: WidgetConfig.preset(WidgetPreset.ALL_IN_ONE)
            } else {
                WidgetConfig.fromPreferences(prefs)
            }
            val repo = HabitRepository.get(this@WidgetSettingsActivity)
            val initialHabits = repo.habits()
            val initialEntries = repo.observeEntries().first()
            val initialVacations = repo.vacations()

            setContent {
                DiaADiaTheme {
                    val habits by remember { repo.observeHabits() }.collectAsState(initialHabits)
                    val entries by remember { repo.observeEntries() }.collectAsState(initialEntries)
                    val vacations by remember { repo.observeVacations() }.collectAsState(initialVacations)
                    val today = remember { LocalDate.now().toEpochDay() }
                    val stats = remember(habits, entries, vacations, today) {
                        val grouped = entries.groupBy { it.habitId }
                        habits.map { h -> computeStats(h, grouped[h.id].orEmpty(), today, vacations) }
                    }
                    var config by remember { mutableStateOf(initialConfig) }

                    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                        Text(
                            "Personaliza el widget",
                            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        WidgetDesignerContent(
                            config = config,
                            onConfigChange = { config = it },
                            habits = habits,
                            stats = stats,
                            today = today,
                            primaryButtonLabel = "Guardar widget",
                            onSave = { finalConfig ->
                                lifecycleScope.launch {
                                    updateAppWidgetState(this@WidgetSettingsActivity, id) { finalConfig.writeTo(it) }
                                    HabitWidget().update(this@WidgetSettingsActivity, id)
                                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                                    finish()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

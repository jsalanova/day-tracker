package com.diaadia.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.diaadia.app.logic.Reminder
import com.diaadia.app.ui.DiaADiaTheme
import com.diaadia.app.ui.HabitApp
import com.diaadia.app.ui.HabitViewModel
import com.diaadia.app.ui.PrivacyProvider

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_ROUTE = "open_route"
    }

    private val vm: HabitViewModel by viewModels()
    private var deepLinkHabitId by mutableStateOf<Long?>(null)
    private var deepLinkEvening by mutableStateOf(false)
    private var deepLinkRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractDeepLinks(intent)
        enableEdgeToEdge()
        setContent {
            DiaADiaTheme {
                PrivacyProvider {
                    HabitApp(
                        vm = vm,
                        openHabitId = deepLinkHabitId,
                        onHabitOpened = { deepLinkHabitId = null },
                        openEveningCheckIn = deepLinkEvening,
                        onEveningOpened = { deepLinkEvening = false },
                        openRoute = deepLinkRoute,
                        onRouteOpened = { deepLinkRoute = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLinks(intent)
    }

    private fun extractDeepLinks(intent: Intent?) {
        val id = intent?.getLongExtra(Reminder.EXTRA_HABIT_ID, -1L) ?: -1L
        if (id > 0L) deepLinkHabitId = id
        if (intent?.getBooleanExtra(Reminder.EXTRA_OPEN_EVENING, false) == true) {
            deepLinkEvening = true
        }
        val route = intent?.getStringExtra(EXTRA_OPEN_ROUTE)
        if (!route.isNullOrBlank()) {
            if (route == "evening") deepLinkEvening = true
            else deepLinkRoute = route
        }
    }
}

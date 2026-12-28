package com.diaadia.app

import android.app.Application
import com.diaadia.app.logic.Reminder

class DiaADiaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Reminder.createChannel(this)
        Reminder.scheduleAsync(this)
    }
}

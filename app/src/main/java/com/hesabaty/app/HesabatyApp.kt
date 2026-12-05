package com.hesabaty.app

import android.app.Application
import com.hesabaty.app.notify.Notifier
import com.hesabaty.app.notify.ReminderWorker

class HesabatyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannels(this)
        ReminderWorker.schedule(this)
    }
}

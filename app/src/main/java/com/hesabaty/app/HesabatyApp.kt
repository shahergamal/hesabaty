package com.hesabaty.app

import android.app.Application
import com.hesabaty.app.notify.Notifier
import com.hesabaty.app.notify.ReminderWorker
import java.io.File

class HesabatyApp : Application() {
    override fun onCreate() {
        // أي قفلة للتطبيق بتتسجل في ملف وبتظهر أول ما تفتحه تاني
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                File(filesDir, CRASH_FILE).writeText(android.util.Log.getStackTraceString(e).take(6000))
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(t, e)
        }
        super.onCreate()
        try {
            Notifier.createChannels(this)
            ReminderWorker.schedule(this)
        } catch (e: Throwable) {
            File(filesDir, CRASH_FILE).writeText(android.util.Log.getStackTraceString(e).take(6000))
        }
    }

    companion object {
        const val CRASH_FILE = "last_crash.txt"
    }
}

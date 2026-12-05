package com.hesabaty.app

import android.app.Application
import android.content.Context
import com.hesabaty.app.notify.Notifier
import com.hesabaty.app.notify.ReminderWorker
import java.io.File

class HesabatyApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        // بيتسجل قبل أي حاجة تانية، عشان أي قفلة تتحفظ في ملف وتظهر أول ما يتفتح تاني
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            saveCrash(base, e)
            previous?.uncaughtException(t, e)
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            Notifier.createChannels(this)
            ReminderWorker.schedule(this)
        } catch (e: Throwable) {
            saveCrash(this, e)
        }
    }

    companion object {
        const val CRASH_FILE = "last_crash.txt"

        fun saveCrash(ctx: Context, e: Throwable) {
            try {
                File(ctx.filesDir, CRASH_FILE).writeText(
                    "Android ${android.os.Build.VERSION.RELEASE} / ${android.os.Build.MODEL}\n" +
                        android.util.Log.getStackTraceString(e).take(8000)
                )
            } catch (_: Throwable) {
            }
        }
    }
}

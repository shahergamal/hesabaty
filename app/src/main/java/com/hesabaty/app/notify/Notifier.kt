package com.hesabaty.app.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hesabaty.app.R
import com.hesabaty.app.data.AlertItem
import com.hesabaty.app.data.AppDb
import com.hesabaty.app.ui.MainActivity

object Notifier {
    const val CH_TXN = "txns"
    const val CH_REM = "reminders"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_TXN, "الحركات الجديدة", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_REM, "الالتزامات والميزانية", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    /** بيسجل التنبيه جوه التطبيق وكمان يطلعه إشعار على الموبايل */
    suspend fun alert(ctx: Context, title: String, body: String, kind: String, channel: String) {
        AppDb.get(ctx).dao().insertAlert(
            AlertItem(time = System.currentTimeMillis(), title = title, body = body, kind = kind)
        )
        push(ctx, title, body, channel)
    }

    @SuppressLint("MissingPermission")
    fun push(ctx: Context, title: String, body: String, channel: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            ctx, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setColor(0xFF0F6E56.toInt())
            .build()
        NotificationManagerCompat.from(ctx).notify((System.nanoTime() % Int.MAX_VALUE).toInt(), n)
    }
}

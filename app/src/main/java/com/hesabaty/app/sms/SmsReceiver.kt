package com.hesabaty.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.hesabaty.app.logic.Engine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** بيستقبل أي رسالة توصل، ولو من بنك بيسجلها فورًا */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (parts.isEmpty()) return
        // الرسالة الطويلة بتوصل على أجزاء، نجمعها حسب المرسل
        val messages = parts.groupBy { it.originatingAddress ?: "" }
            .map { (sender, list) -> sender to list.joinToString("") { it.messageBody ?: "" } }
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                for ((sender, body) in messages) {
                    Engine.ingestSms(app, sender, body, System.currentTimeMillis(), live = true)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

object SmsImporter {
    /** بيقرأ رسائل البنوك القديمة من الموبايل (افتراضيًا آخر 90 يوم) */
    suspend fun importRecent(ctx: Context, days: Int = 90, live: Boolean = false, onProgress: (Int, Int) -> Unit = { _, _ -> }): Int {
        val since = System.currentTimeMillis() - days * 24L * 3600_000L
        val cursor = ctx.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} >= ?",
            arrayOf(since.toString()),
            "${Telephony.Sms.DATE} ASC"
        ) ?: return 0
        var added = 0
        cursor.use { c ->
            val total = c.count
            var i = 0
            val ai = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bi = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val di = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (c.moveToNext()) {
                val sender = c.getString(ai) ?: ""
                val body = c.getString(bi) ?: ""
                val date = c.getLong(di)
                if (Engine.ingestSms(ctx, sender, body, date, live = live)) added++
                i++
                if (i % 20 == 0) onProgress(i, total)
            }
            onProgress(total, total)
        }
        return added
    }
}

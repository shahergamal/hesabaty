package com.hesabaty.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hesabaty.app.data.AppDb
import com.hesabaty.app.logic.Prefs
import com.hesabaty.app.logic.daysUntil
import com.hesabaty.app.logic.money
import com.hesabaty.app.logic.moneyShort
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.IsoFields
import java.util.concurrent.TimeUnit

/** بيشتغل كل 3 ساعات: تذكير الالتزامات + ملخص الأسبوع */
class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val hour = LocalTime.now().hour
        if (hour < 8 || hour >= 23) return Result.success() // ما نزعجكش بالليل
        val dao = AppDb.get(ctx).dao()
        val balances = com.hesabaty.app.logic.Balances
            .compute(dao.accountsNow(), dao.allTxns(), dao.balancesNow())
            .associate { it.name to it.balance }
        val today = LocalDate.now()

        for (o in dao.activeObligations()) {
            val d = daysUntil(o.nextDue)
            val remind = o.remindDays.split(",").mapNotNull { it.trim().toLongOrNull() }
            val balanceNote = o.bank?.let { b ->
                val bal = balances[b]
                when {
                    bal == null -> ""
                    bal < o.amount -> " ⚠️ رصيدك في $b ${money(bal)} مش كفاية."
                    else -> " رصيدك في $b يكفي."
                }
            } ?: ""
            if (d in remind && Prefs.once(ctx, "rem_${o.id}_${o.nextDue}_$d")) {
                val title = if (d == 0L) "${o.name} مستحق النهارده" else "${o.name} بعد $d ${if (d == 1L) "يوم" else "أيام"}"
                val amountText = if (o.variable) "حوالي ${moneyShort(o.amount)}" else moneyShort(o.amount)
                Notifier.alert(ctx, title, "$amountText ر.س${o.bank?.let { " من $it" } ?: ""}.$balanceNote", "reminder", Notifier.CH_REM)
            } else if (d < 0 && Prefs.once(ctx, "late_${o.id}_${o.nextDue}_$today")) {
                Notifier.alert(
                    ctx, "${o.name} متأخر ${-d} يوم",
                    "لو دفعته افتح الالتزامات واضغط «دفعته».", "late", Notifier.CH_REM
                )
            }
        }

        // ملخص الأسبوع يوم الجمعة
        if (today.dayOfWeek == DayOfWeek.FRIDAY && hour >= 10) {
            val week = "${today.get(IsoFields.WEEK_BASED_YEAR)}_${today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"
            if (Prefs.once(ctx, "weekly_$week")) {
                val now = System.currentTimeMillis()
                val dayMs = 24 * 3600_000L
                suspend fun spent(from: Long, to: Long) = dao.txnsBetween(from, to)
                    .filter { !it.isIncome && !it.internal }.sumOf { it.amount }
                val thisWeek = spent(now - 7 * dayMs, now)
                val lastWeek = spent(now - 14 * dayMs, now - 7 * dayMs)
                if (thisWeek > 0) {
                    val cmp = when {
                        lastWeek <= 0 -> ""
                        thisWeek < lastWeek -> "، أقل من الأسبوع اللي قبله بـ ${((1 - thisWeek / lastWeek) * 100).toInt()}%"
                        else -> "، أكتر من الأسبوع اللي قبله بـ ${((thisWeek / lastWeek - 1) * 100).toInt()}%"
                    }
                    Notifier.alert(ctx, "ملخص الأسبوع", "صرفت ${money(thisWeek)} ر.س$cmp.", "weekly", Notifier.CH_REM)
                }
            }
        }
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(3, TimeUnit.HOURS).build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork("reminders", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

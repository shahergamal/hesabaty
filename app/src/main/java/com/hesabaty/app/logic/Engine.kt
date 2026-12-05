package com.hesabaty.app.logic

import android.content.Context
import com.hesabaty.app.data.AppDb
import com.hesabaty.app.data.Obligation
import com.hesabaty.app.data.ObligationPayment
import com.hesabaty.app.data.Txn
import com.hesabaty.app.notify.Notifier
import com.hesabaty.app.sms.SmsParser
import kotlin.math.abs

/** قلب التطبيق: بياخد رسالة البنك ويحوّلها لحركة متسجلة ومتصنفة */
object Engine {

    fun dedupeKey(sender: String, body: String): String =
        sender.lowercase().trim() + "|" + body.trim().hashCode() + "|" + body.length

    suspend fun ingestSms(ctx: Context, sender: String, body: String, time: Long, live: Boolean): Boolean {
        val dao = AppDb.get(ctx).dao()
        val p = SmsParser.parse(sender, body, Prefs.customSenders(ctx)) ?: return false
        val rules = dao.rules().associate { it.merchantKey to it.category }
        val internalHint = p.internalHint
        val cat = if (internalHint) TRANSFER else Categorizer.categorize(p.merchant, p.isIncome, rules)

        val t = Txn(
            dedupe = dedupeKey(sender, body),
            bank = p.bank,
            amount = p.amount,
            isIncome = p.isIncome,
            merchant = p.merchant,
            category = cat,
            balance = p.balance,
            time = time,
            raw = body,
            internal = internalHint,
            card = p.card
        )
        val id = dao.insertTxn(t)
        if (id == -1L) return false // اتسجلت قبل كده
        var saved = t.copy(id = id)

        // تحويل بين حساباتك: خروج من بنك ودخول لبنك تاني بنفس المبلغ في خلال نص ساعة
        if (!saved.internal) {
            val twin = dao.txnsBetween(time - 30 * 60_000L, time + 30 * 60_000L).firstOrNull {
                it.id != id && !it.internal && it.isIncome != saved.isIncome &&
                        it.bank != saved.bank && abs(it.amount - saved.amount) < 0.01
            }
            if (twin != null) {
                dao.updateTxn(twin.copy(internal = true, category = TRANSFER))
                saved = saved.copy(internal = true, category = TRANSFER)
                dao.updateTxn(saved)
            }
        }

        if (live) afterNewTxn(ctx, saved)
        return true
    }

    /** اللي بيحصل بعد أي حركة جديدة: مطابقة الالتزامات، الميزانية، والإشعار */
    suspend fun afterNewTxn(ctx: Context, t: Txn) {
        var matchedName: String? = null
        if (!t.isIncome && !t.internal) {
            matchedName = matchObligation(ctx, t)
            checkBudget(ctx, t)
        }
        if (Prefs.notifyEach(ctx) && matchedName == null) {
            val sign = if (t.isIncome) "+" else "-"
            val catText = when {
                t.internal -> "تحويل بين حساباتك"
                t.category == null -> "محتاجة تصنيف، افتح التطبيق واختار"
                else -> t.category
            }
            Notifier.alert(
                ctx,
                title = "$sign${money(t.amount)} · ${t.merchant}",
                body = "${t.bank} · $catText",
                kind = if (t.category == null && !t.internal) "uncat" else "txn",
                channel = Notifier.CH_TXN
            )
        }
    }

    private suspend fun matchObligation(ctx: Context, t: Txn): String? {
        val dao = AppDb.get(ctx).dao()
        val day = 24 * 3600_000L
        val candidates = dao.activeObligations().filter { o ->
            o.autoMatch &&
                    t.time >= o.nextDue - 10 * day && t.time <= o.nextDue + 5 * day &&
                    (o.bank == null || o.bank == t.bank) &&
                    (if (o.variable) abs(t.amount - o.amount) <= o.amount * 0.4
                    else abs(t.amount - o.amount) <= maxOf(1.0, o.amount * 0.05))
        }
        val o = candidates.minByOrNull { abs(it.amount - t.amount) } ?: return null
        markPaid(ctx, o, t.amount, auto = true, time = t.time)
        Notifier.alert(
            ctx,
            title = "${o.name} اتدفع ✓",
            body = "لقينا رسالة ${t.bank} بخصم ${money(t.amount)} ر.س وعلّمنا الالتزام مدفوع.",
            kind = "paid",
            channel = Notifier.CH_REM
        )
        return o.name
    }

    private suspend fun checkBudget(ctx: Context, t: Txn) {
        val cat = t.category ?: return
        val dao = AppDb.get(ctx).dao()
        val b = dao.budget(cat) ?: return
        if (b.limitAmount <= 0) return
        val range = Cycle.range(Prefs.cycleDay(ctx))
        if (t.time !in range.first..range.second) return
        val spent = dao.txnsBetween(range.first, range.second)
            .filter { !it.isIncome && !it.internal && it.category == cat }.sumOf { it.amount }
        val before = spent - t.amount
        if (spent > b.limitAmount && before <= b.limitAmount) {
            Notifier.alert(
                ctx, "تعدّيت ميزانية $cat",
                "صرفت ${money(spent)} من ${moneyShort(b.limitAmount)} ر.س، يعني زيادة ${money(spent - b.limitAmount)}.",
                "budget", Notifier.CH_REM
            )
        } else if (spent >= b.limitAmount * 0.8 && before < b.limitAmount * 0.8) {
            Notifier.alert(
                ctx, "قربت تخلص ميزانية $cat",
                "صرفت ${money(spent)} من ${moneyShort(b.limitAmount)} ر.س (${(spent / b.limitAmount * 100).toInt()}%).",
                "budget", Notifier.CH_REM
            )
        }
    }

    suspend fun markPaid(ctx: Context, o: Obligation, amount: Double, auto: Boolean, time: Long) {
        val dao = AppDb.get(ctx).dao()
        dao.insertPayment(
            ObligationPayment(
                obligationId = o.id, name = o.name, amount = amount,
                dueDate = o.nextDue, paidAt = time, auto = auto
            )
        )
        val remaining = o.remainingInstallments?.let { it - 1 }
        val done = o.frequency == "ONCE" || (remaining != null && remaining <= 0)
        dao.upsertObligation(
            o.copy(
                nextDue = if (done) o.nextDue else advance(o.nextDue, o.frequency),
                remainingInstallments = remaining,
                active = !done,
                lastPaidAt = time
            )
        )
    }

    fun advance(due: Long, freq: String): Long {
        val d = toDate(due)
        val next = when (freq) {
            "QUARTERLY" -> d.plusMonths(3)
            "SEMESTER" -> d.plusMonths(6)
            "YEARLY" -> d.plusYears(1)
            "ONCE" -> d
            else -> d.plusMonths(1)
        }
        return startOfDay(next)
    }

    val FREQUENCIES = listOf(
        "MONTHLY" to "شهري",
        "QUARTERLY" to "كل 3 شهور",
        "SEMESTER" to "كل 6 شهور",
        "YEARLY" to "سنوي",
        "ONCE" to "مرة واحدة"
    )

    fun freqLabel(f: String) = FREQUENCIES.firstOrNull { it.first == f }?.second ?: "شهري"
}

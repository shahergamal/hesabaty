package com.hesabaty.app.logic

import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

const val INCOME = "دخل"
const val TRANSFER = "تحويلات"
const val UNCATEGORIZED = "غير مصنّفة"

/** تصنيفات المصروفات بالترتيب اللي بتظهر بيه */
val EXPENSE_CATEGORIES = listOf(
    "سكن", "سوبرماركت", "مطاعم", "مواصلات", "تسوق", "فواتير",
    "اشتراكات", "صحة", "تعليم", "ترفيه", "سحب نقدي", "أخرى"
)
val ALL_CATEGORIES = EXPENSE_CATEGORIES + listOf(INCOME, TRANSFER)

val CATEGORY_COLORS: Map<String, Long> = mapOf(
    "سكن" to 0xFF0F6E56, "سوبرماركت" to 0xFFE0A43A, "مطاعم" to 0xFFD9622B,
    "مواصلات" to 0xFF3B4A8C, "تسوق" to 0xFFA8467F, "فواتير" to 0xFF5E8C7E,
    "اشتراكات" to 0xFF7A5CC2, "صحة" to 0xFFC2414B, "تعليم" to 0xFF2F86B4,
    "ترفيه" to 0xFFB07D1A, "سحب نقدي" to 0xFF6B6B6B, "أخرى" to 0xFF8FA39A,
    INCOME to 0xFF0F6E56, TRANSFER to 0xFF5B6762, UNCATEGORIZED to 0xFFB4471B
)

fun money(v: Double): String = String.format(Locale.US, "%,.2f", v)
fun moneyShort(v: Double): String =
    if (v == Math.floor(v)) String.format(Locale.US, "%,.0f", v) else money(v)

fun toDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

fun startOfDay(d: LocalDate): Long =
    d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun daysUntil(millis: Long): Long = ChronoUnit.DAYS.between(LocalDate.now(), toDate(millis))

val AR_MONTHS = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
)

fun dayLabel(millis: Long): String {
    val d = toDate(millis)
    val today = LocalDate.now()
    return when (d) {
        today -> "النهارده"
        today.minusDays(1) -> "إمبارح"
        else -> "${d.dayOfMonth} ${AR_MONTHS[d.monthValue - 1]}"
    }
}

fun timeLabel(millis: Long): String {
    val t = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime()
    val h = if (t.hour % 12 == 0) 12 else t.hour % 12
    val ap = if (t.hour < 12) "ص" else "م"
    return String.format(Locale.US, "%d:%02d %s", h, t.minute, ap)
}

/** دورة الشهر بتبدأ من يوم نزول الراتب (من راتب لراتب) */
object Cycle {
    fun range(startDay: Int, offset: Int = 0, now: LocalDate = LocalDate.now()): Pair<Long, Long> {
        val day = startDay.coerceIn(1, 28)
        var start = if (now.dayOfMonth >= day) now.withDayOfMonth(day)
        else now.minusMonths(1).withDayOfMonth(day)
        start = start.plusMonths(offset.toLong())
        val end = start.plusMonths(1)
        return startOfDay(start) to startOfDay(end) - 1
    }

    fun label(startMillis: Long, startDay: Int): String {
        val s = toDate(startMillis)
        return if (startDay == 1) "${AR_MONTHS[s.monthValue - 1]} ${s.year}"
        else {
            val e = s.plusMonths(1).minusDays(1)
            "${s.dayOfMonth} ${AR_MONTHS[s.monthValue - 1]} – ${e.dayOfMonth} ${AR_MONTHS[e.monthValue - 1]}"
        }
    }

    fun totalDays(range: Pair<Long, Long>): Long =
        ChronoUnit.DAYS.between(toDate(range.first), toDate(range.second)) + 1

    fun daysLeft(range: Pair<Long, Long>): Long =
        (ChronoUnit.DAYS.between(LocalDate.now(), toDate(range.second)) + 1).coerceAtLeast(1)
}

object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("hesabaty", Context.MODE_PRIVATE)

    fun setupDone(ctx: Context) = sp(ctx).getBoolean("setup_done", false)
    fun setSetupDone(ctx: Context) = sp(ctx).edit().putBoolean("setup_done", true).apply()

    fun cycleDay(ctx: Context) = sp(ctx).getInt("cycle_day", 1)
    fun setCycleDay(ctx: Context, d: Int) = sp(ctx).edit().putInt("cycle_day", d.coerceIn(1, 28)).apply()

    fun notifyEach(ctx: Context) = sp(ctx).getBoolean("notify_each", true)
    fun setNotifyEach(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("notify_each", v).apply()

    /** مرسلين إضافيين: كل سطر بالشكل  اسم_المرسل=اسم_البنك */
    fun customSendersText(ctx: Context) = sp(ctx).getString("custom_senders", "") ?: ""
    fun setCustomSendersText(ctx: Context, v: String) = sp(ctx).edit().putString("custom_senders", v).apply()
    fun customSenders(ctx: Context): Map<String, String> =
        customSendersText(ctx).lines().mapNotNull { line ->
            val parts = line.split("=")
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank())
                parts[0].trim().lowercase() to parts[1].trim()
            else null
        }.toMap()

    fun once(ctx: Context, key: String): Boolean {
        val s = sp(ctx)
        if (s.getBoolean("k_$key", false)) return false
        s.edit().putBoolean("k_$key", true).apply()
        return true
    }
}

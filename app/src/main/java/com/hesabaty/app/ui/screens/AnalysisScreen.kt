package com.hesabaty.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hesabaty.app.data.Txn
import com.hesabaty.app.logic.AR_MONTHS
import com.hesabaty.app.logic.Categorizer
import com.hesabaty.app.logic.Cycle
import com.hesabaty.app.logic.UNCATEGORIZED
import com.hesabaty.app.logic.money
import com.hesabaty.app.logic.moneyShort
import com.hesabaty.app.logic.toDate
import com.hesabaty.app.ui.AppViewModel
import com.hesabaty.app.ui.C
import com.hesabaty.app.ui.EmptyNote
import com.hesabaty.app.ui.Panel
import com.hesabaty.app.ui.catColor
import java.time.LocalDate

private fun List<Txn>.expensesIn(r: Pair<Long, Long>) =
    filter { it.time in r.first..r.second && !it.isIncome && !it.internal }

private fun List<Txn>.incomeIn(r: Pair<Long, Long>) =
    filter { it.time in r.first..r.second && it.isIncome && !it.internal }.sumOf { it.amount }

@Composable
fun AnalysisScreen(vm: AppViewModel) {
    val txns by vm.txns.collectAsState()
    var offset by remember { mutableIntStateOf(0) }
    val range = vm.cycleRange(offset)
    val prevRange = vm.cycleRange(offset - 1)

    val exp = txns.expensesIn(range)
    val total = exp.sumOf { it.amount }
    val byCat = exp.groupBy { it.category ?: UNCATEGORIZED }
        .mapValues { (_, v) -> v.sumOf { it.amount } }
        .toList().sortedByDescending { it.second }
    val prevByCat = txns.expensesIn(prevRange).groupBy { it.category ?: UNCATEGORIZED }
        .mapValues { (_, v) -> v.sumOf { it.amount } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("تحليل المصروفات", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { offset-- }) { Text("‹ اللي قبله") }
            Text(
                Cycle.label(range.first, vm.cycleDay), fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f), fontSize = 14.sp
            )
            TextButton(onClick = { offset++ }, enabled = offset < 0) { Text("اللي بعده ›") }
        }

        Panel {
            if (byCat.isEmpty()) EmptyNote("مفيش مصروفات في الفترة دي.")
            else Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(140.dp)) {
                        var start = -90f
                        val stroke = 26.dp.toPx()
                        byCat.forEach { (cat, v) ->
                            val sweep = (v / total * 360).toFloat()
                            drawArc(
                                color = catColor(cat), startAngle = start, sweepAngle = sweep, useCenter = false,
                                topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                                style = Stroke(width = stroke)
                            )
                            start += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("المصروف", fontSize = 11.sp, color = C.Muted)
                        Text(moneyShort(total), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    byCat.take(7).forEach { (cat, v) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(catColor(cat)))
                            Spacer(Modifier.width(6.dp))
                            Text(cat, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("${(v / total * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (byCat.isNotEmpty()) Panel {
            Text("التفاصيل ومقارنة بالدورة اللي قبلها", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            byCat.forEach { (cat, v) ->
                val prev = prevByCat[cat] ?: 0.0
                val change = if (prev > 0) ((v - prev) / prev * 100).toInt() else null
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(cat, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (change != null) {
                        Text(
                            "‎" + (if (change >= 0) "+" else "") + "$change%  ",
                            fontSize = 12.sp, color = if (change > 0) C.Red else C.Green
                        )
                    }
                    Text(money(v), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // الدخل مقابل المصروف لآخر 6 دورات
        val cycles = (5 downTo 0).map { i -> vm.cycleRange(offset - i) }
        val data = cycles.map { r -> Triple(r, txns.incomeIn(r), txns.expensesIn(r).sumOf { it.amount }) }
        val maxV = data.maxOf { maxOf(it.second, it.third) }.coerceAtLeast(1.0)
        Panel {
            Text("الدخل مقابل المصروف", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Legend(C.Mint, "دخل"); Legend(Color(0xFFD9622B), "مصروف")
            }
            Row(Modifier.fillMaxWidth().height(130.dp), verticalAlignment = Alignment.Bottom) {
                data.forEach { (r, inc, out) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Bar((inc / maxV).toFloat(), C.Mint)
                            Bar((out / maxV).toFloat(), Color(0xFFD9622B))
                        }
                        Text(AR_MONTHS[toDate(r.first).monthValue - 1].take(4), fontSize = 10.sp, color = C.Muted)
                    }
                }
            }
        }

        // ملاحظات ذكية
        val insights = buildInsights(txns, range, prevRange, byCat, prevByCat, offset == 0)
        if (insights.isNotEmpty()) {
            Text("ملاحظات ذكية", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            insights.forEach { (text, tone) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = when (tone) { 1 -> C.RedBg; 2 -> C.GreenBg; else -> Color.White },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(text, fontSize = 13.sp, lineHeight = 21.sp, modifier = Modifier.padding(14.dp)) }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Legend(c: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(c))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.sp, color = C.Muted)
    }
}

@Composable
private fun Bar(f: Float, c: Color) {
    Box(
        Modifier.width(10.dp).height((100 * f.coerceIn(0.02f, 1f)).dp)
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(c)
    )
}

/** نص + نوعه (1 تحذير، 2 إيجابي، 0 عادي) */
private fun buildInsights(
    txns: List<Txn>, range: Pair<Long, Long>, prevRange: Pair<Long, Long>,
    byCat: List<Pair<String, Double>>, prevByCat: Map<String, Double>, current: Boolean
): List<Pair<String, Int>> {
    val out = mutableListOf<Pair<String, Int>>()

    // أكبر زيادة في تصنيف
    byCat.mapNotNull { (cat, v) ->
        val p = prevByCat[cat] ?: return@mapNotNull null
        if (p > 0 && v - p > 100 && (v - p) / p > 0.15) Triple(cat, v, p) else null
    }.maxByOrNull { it.second - it.third }?.let { (cat, v, p) ->
        out += "صرفك على $cat زاد ${((v - p) / p * 100).toInt()}% عن الدورة اللي فاتت (${moneyShort(v - p)} ر.س زيادة)." to 1
    }

    // مدفوعات بتتكرر كل شهر (اشتراكات وغيره)
    val dayMs = 24 * 3600_000L
    val recurring = txns.filter { !it.isIncome && !it.internal && it.time > range.second - 120 * dayMs && it.time <= range.second }
        .groupBy { Categorizer.merchantKey(it.merchant) }
        .filter { (key, list) ->
            key.isNotEmpty() && list.map { toDate(it.time).monthValue }.distinct().size >= 3 &&
                    list.maxOf { it.amount } - list.minOf { it.amount } <= list.minOf { it.amount } * 0.1
        }
    if (recurring.isNotEmpty()) {
        val monthly = recurring.values.sumOf { l -> l.maxBy { it.time }.amount }
        val names = recurring.values.joinToString("، ") { it.first().merchant }.take(80)
        out += "عندك ${recurring.size} مدفوعات بتتكرر كل شهر بحوالي ${moneyShort(monthly)} ر.س: $names. راجع لو فيه حاجة مش محتاجها." to 0
    }

    // توقع آخر الدورة
    if (current) {
        val today = LocalDate.now()
        val totalDays = Cycle.totalDays(range).toDouble()
        val elapsed = (java.time.temporal.ChronoUnit.DAYS.between(toDate(range.first), today) + 1).toDouble().coerceAtLeast(1.0)
        val spent = byCat.sumOf { it.second }
        val income = txns.incomeIn(range)
        if (elapsed >= 5 && spent > 0) {
            val projected = spent / elapsed * totalDays
            if (income > 0) {
                val diff = income - projected
                out += if (diff >= 0) "لو كمّلت بنفس المعدل، هتقفل الدورة بفائض حوالي ${moneyShort(diff)} ر.س." to 2
                else "لو كمّلت بنفس المعدل، مصروفك هيعدّي دخلك بحوالي ${moneyShort(-diff)} ر.س." to 1
            } else {
                out += "متوقع مصروف الدورة يوصل حوالي ${moneyShort(projected)} ر.س." to 0
            }
        }
    }

    // أكتر جهة صرفت عندها
    txns.expensesIn(range).groupBy { it.merchant }.mapValues { (_, l) -> l.sumOf { it.amount } to l.size }
        .maxByOrNull { it.value.first }?.let { (m, v) ->
            out += "أكتر مكان صرفت فيه: $m بـ ${moneyShort(v.first)} ر.س على ${v.second} مرة." to 0
        }
    return out
}

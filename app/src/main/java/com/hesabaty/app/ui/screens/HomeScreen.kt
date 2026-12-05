package com.hesabaty.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hesabaty.app.logic.daysUntil
import com.hesabaty.app.logic.money
import com.hesabaty.app.logic.moneyShort
import com.hesabaty.app.logic.timeLabel
import com.hesabaty.app.logic.dayLabel
import com.hesabaty.app.ui.AppViewModel
import com.hesabaty.app.ui.C
import com.hesabaty.app.ui.EmptyNote
import com.hesabaty.app.ui.Panel
import com.hesabaty.app.ui.SectionHeader
import com.hesabaty.app.ui.StatBox
import com.hesabaty.app.ui.TxnRow
import java.time.LocalTime

@Composable
fun HomeScreen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val txns by vm.txns.collectAsState()
    val balances by vm.accountBalances.collectAsState()
    val obligations by vm.obligations.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val alerts by vm.alerts.collectAsState()

    val range = vm.cycleRange()
    val inCycle = txns.filter { it.time in range.first..range.second && !it.internal }
    val spent = inCycle.filter { !it.isIncome }.sumOf { it.amount }
    val income = inCycle.filter { it.isIncome }.sumOf { it.amount }
    val budgetTotal = budgets.sumOf { it.limitAmount }
    val uncategorized = txns.count { it.category == null && !it.internal && !it.isIncome }
    val dayAgo = System.currentTimeMillis() - 24 * 3600_000L
    val newAlerts = alerts.count { it.time > dayAgo }
    val greeting = if (LocalTime.now().hour < 12) "صباح الخير" else "مساء الخير"

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(greeting, fontSize = 13.sp, color = C.Muted)
                Text("ملخص حساباتك", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { onNavigate("settings") }) { Icon(Icons.Filled.Settings, "الإعدادات", tint = C.Ink) }
            Box {
                IconButton(onClick = { onNavigate("alerts") }) { Icon(Icons.Filled.Notifications, "التنبيهات", tint = C.Ink) }
                if (newAlerts > 0) {
                    Box(
                        Modifier.align(Alignment.TopStart).padding(8.dp).size(10.dp)
                            .clip(RoundedCornerShape(5.dp)).background(C.Red)
                    )
                }
            }
        }

        // كارت الرصيد
        Surface(
            shape = RoundedCornerShape(20.dp), color = C.Dark,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { onNavigate("accounts") }
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row {
                    Text("إجمالي الرصيد في البنوك والخزن", color = C.Mint, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text("تعديل الأرصدة ›", color = Color.White, fontSize = 12.sp)
                }
                if (balances.isEmpty()) {
                    Text("اضغط هنا وحط الرصيد الافتتاحي لكل بنك أو خزنة", color = Color.White, fontSize = 15.sp)
                } else {
                    Text(
                        "${money(balances.sumOf { it.balance })} ر.س",
                        color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold
                    )
                    balances.sortedByDescending { it.balance }.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { b ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp), color = Color.White.copy(alpha = 0.1f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(b.name, color = C.Mint, fontSize = 11.sp, maxLines = 1)
                                        Text(moneyShort(b.balance), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    val latest = balances.maxOf { it.updatedAt }
                    Text("آخر تحديث · ${dayLabel(latest)} ${timeLabel(latest)}", color = C.Mint, fontSize = 11.sp)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatBox("مصروف الدورة", moneyShort(spent), C.Red, Modifier.weight(1f))
            StatBox("دخل الدورة", moneyShort(income), C.Green, Modifier.weight(1f))
            StatBox(
                "باقي الميزانية",
                if (budgetTotal > 0) moneyShort(budgetTotal - spent) else "—",
                if (budgetTotal > 0 && spent > budgetTotal) C.Red else C.Ink,
                Modifier.weight(1f)
            )
        }

        if (uncategorized > 0) {
            Surface(
                shape = RoundedCornerShape(14.dp), color = C.RedBg,
                modifier = Modifier.fillMaxWidth().clickable { onNavigate("txns") }
            ) {
                Text(
                    "عندك $uncategorized حركة محتاجة تصنيف. اختار مرة واحدة وهنفتكر التاجر بعد كده.",
                    color = Color(0xFF5A2410), fontSize = 13.sp, modifier = Modifier.padding(14.dp)
                )
            }
        }

        Panel {
            SectionHeader("التزامات قادمة", "عرض الكل") { onNavigate("obligations") }
            if (obligations.isEmpty()) EmptyNote("ضيف إيجارك وأقساطك وفواتيرك من صفحة الالتزامات عشان ننبهك قبلها.")
            obligations.take(3).forEach { o ->
                val d = daysUntil(o.nextDue)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (d <= 3) C.RedBg else C.GreenBg,
                        modifier = Modifier.size(width = 56.dp, height = 40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                when {
                                    d < 0 -> "متأخر"
                                    d == 0L -> "النهارده"
                                    else -> "$d يوم"
                                },
                                color = if (d <= 3) C.Red else C.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(o.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(dayLabel(o.nextDue) + (o.bank?.let { " · $it" } ?: ""), fontSize = 12.sp, color = C.Muted)
                    }
                    Text(moneyShort(o.amount), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Panel {
            SectionHeader("آخر الحركات", "كل الحركات") { onNavigate("txns") }
            if (txns.isEmpty()) EmptyNote("لسه مفيش حركات. أول ما توصل رسالة من بنكك هتظهر هنا.")
            txns.take(5).forEach { t -> TxnRow(t) { onNavigate("txns") } }
        }
    }
}

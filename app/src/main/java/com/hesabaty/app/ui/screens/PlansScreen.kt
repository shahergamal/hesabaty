package com.hesabaty.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hesabaty.app.data.Goal
import com.hesabaty.app.logic.Cycle
import com.hesabaty.app.logic.EXPENSE_CATEGORIES
import com.hesabaty.app.logic.money
import com.hesabaty.app.logic.moneyShort
import com.hesabaty.app.ui.AppViewModel
import com.hesabaty.app.ui.C
import com.hesabaty.app.ui.EmptyNote
import com.hesabaty.app.ui.Panel
import com.hesabaty.app.ui.ProgressLine
import com.hesabaty.app.ui.SectionHeader
import kotlin.math.roundToInt

@Composable
fun PlansScreen(vm: AppViewModel) {
    val txns by vm.txns.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val goals by vm.goals.collectAsState()
    var editCat by remember { mutableStateOf<String?>(null) }
    var editGoal by remember { mutableStateOf<Goal?>(null) }
    var newGoal by remember { mutableStateOf(false) }

    val range = vm.cycleRange()
    val limits = budgets.associate { it.category to it.limitAmount }
    val spentBy = txns.filter { it.time in range.first..range.second && !it.isIncome && !it.internal }
        .groupBy { it.category }.mapValues { (_, l) -> l.sumOf { it.amount } }
    val totalLimit = limits.values.sum()
    val budgetedSpent = limits.keys.sumOf { spentBy[it] ?: 0.0 }
    val daysLeft = Cycle.daysLeft(range)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("خطة الدورة", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("${Cycle.label(range.first, vm.cycleDay)} · تقدر تغيّر يوم بداية الدورة (يوم الراتب) من الإعدادات", fontSize = 12.sp, color = C.Muted)

        Surface(shape = RoundedCornerShape(18.dp), color = C.Dark, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (totalLimit <= 0) {
                    Text("لسه ما حطيتش ميزانية", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("اضغط على أي تصنيف تحت وحدد أقصى مبلغ تصرفه عليه في الدورة.", color = C.Mint, fontSize = 13.sp)
                } else {
                    val pct = (budgetedSpent / totalLimit).toFloat()
                    Row {
                        Text("صرفت من ميزانيتك", color = C.Mint, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("${moneyShort(totalLimit)} ر.س", color = C.Mint, fontSize = 13.sp)
                    }
                    Text("${money(budgetedSpent)} ر.س · ${(pct * 100).roundToInt()}%", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    ProgressLine(pct, if (pct >= 0.9f) Color(0xFFF0A06A) else Color(0xFF7FD1B0), track = Color.White.copy(alpha = 0.15f))
                    val left = totalLimit - budgetedSpent
                    Text(
                        if (left > 0) "باقي $daysLeft يوم · تقدر تصرف ${moneyShort(left / daysLeft)} ر.س في اليوم"
                        else "تعدّيت الميزانية بـ ${moneyShort(-left)} ر.س",
                        color = C.Mint, fontSize = 12.sp
                    )
                }
            }
        }

        Panel {
            Text("اضغط على أي بند عشان تعدّل حدّه", fontSize = 12.sp, color = C.Muted)
            EXPENSE_CATEGORIES.forEach { cat ->
                val lim = limits[cat] ?: 0.0
                val s = spentBy[cat] ?: 0.0
                val over = lim > 0 && s > lim
                val frac = if (lim > 0) (s / lim).toFloat() else 0f
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { editCat = cat }.padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row {
                        Text(cat, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            if (lim > 0) "${moneyShort(s)} / ${moneyShort(lim)}" else "${moneyShort(s)} · بدون حد",
                            fontSize = 13.sp, color = if (over) C.Red else C.Muted, fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (lim > 0) ProgressLine(frac, when { over -> Color(0xFFC2410C); frac >= 0.85f -> C.Amber; else -> C.Green })
                    if (over) Text("تعدّيت الحد بـ ${moneyShort(s - lim)} ر.س", fontSize = 11.sp, color = C.Red, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Panel {
            SectionHeader("أهداف الادخار", "+ هدف جديد") { newGoal = true }
            if (goals.isEmpty()) EmptyNote("حط هدف زي صندوق طوارئ أو سفرية وتابع وصلت فين.")
            goals.forEach { g ->
                val f = if (g.target > 0) (g.saved / g.target).toFloat() else 0f
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { editGoal = g }.padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row {
                        Text(g.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${moneyShort(g.saved)} من ${moneyShort(g.target)}", fontSize = 13.sp, color = C.Muted)
                    }
                    ProgressLine(f, C.Green)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }

    editCat?.let { cat ->
        BudgetDialog(cat, limits[cat] ?: 0.0, spentBy[cat] ?: 0.0, onSave = { vm.setBudget(cat, it); editCat = null }) { editCat = null }
    }
    if (newGoal) GoalDialog(null, onSave = { vm.saveGoal(it); newGoal = false }, onDelete = {}) { newGoal = false }
    editGoal?.let { g ->
        GoalDialog(g, onSave = { vm.saveGoal(it); editGoal = null }, onDelete = { vm.deleteGoal(g); editGoal = null }) { editGoal = null }
    }
}

@Composable
private fun BudgetDialog(cat: String, current: Double, spent: Double, onSave: (Double) -> Unit, onClose: () -> Unit) {
    var value by remember { mutableStateOf(current.toFloat()) }
    var text by remember { mutableStateOf(if (current > 0) moneyShort(current).replace(",", "") else "") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("ميزانية $cat", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("صرفت ${money(spent)} ر.س في الدورة دي", fontSize = 13.sp, color = C.Muted)
                Slider(
                    value = value.coerceIn(0f, 10000f), onValueChange = {
                        value = (it / 50).roundToInt() * 50f
                        text = value.roundToInt().toString()
                    },
                    valueRange = 0f..10000f,
                    colors = SliderDefaults.colors(thumbColor = C.Green, activeTrackColor = C.Green)
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { t -> text = t; t.toFloatOrNull()?.let { value = it } },
                    label = { Text("الحد الشهري (ر.س)، 0 يعني بدون حد") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text.toDoubleOrNull() ?: value.toDouble()) }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

@Composable
private fun GoalDialog(goal: Goal?, onSave: (Goal) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf(goal?.name ?: "") }
    var target by remember { mutableStateOf(goal?.target?.let { moneyShort(it).replace(",", "") } ?: "") }
    var add by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (goal == null) "هدف جديد" else goal.name, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("اسم الهدف") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    target, { target = it }, label = { Text("المبلغ المطلوب") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                )
                if (goal != null) {
                    Text("اتحوش لحد دلوقتي ${money(goal.saved)} ر.س", fontSize = 13.sp, color = C.Muted)
                    OutlinedTextField(
                        add, { add = it }, label = { Text("ضيف مبلغ حوشته (أو - للسحب)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text), modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = onDelete) { Text("مسح الهدف", color = C.Red) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && (target.toDoubleOrNull() ?: 0.0) > 0,
                onClick = {
                    val t = target.toDoubleOrNull() ?: 0.0
                    val extra = add.replace(",", "").toDoubleOrNull() ?: 0.0
                    onSave(
                        (goal ?: Goal(name = name, target = t)).copy(
                            name = name, target = t, saved = ((goal?.saved ?: 0.0) + extra).coerceAtLeast(0.0)
                        )
                    )
                }
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

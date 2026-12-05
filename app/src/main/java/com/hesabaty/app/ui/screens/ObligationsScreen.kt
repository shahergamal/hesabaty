package com.hesabaty.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.hesabaty.app.data.Obligation
import com.hesabaty.app.logic.AR_MONTHS
import com.hesabaty.app.logic.Engine
import com.hesabaty.app.logic.daysUntil
import com.hesabaty.app.logic.dayLabel
import com.hesabaty.app.logic.money
import com.hesabaty.app.logic.moneyShort
import com.hesabaty.app.logic.startOfDay
import com.hesabaty.app.logic.toDate
import com.hesabaty.app.sms.Banks
import com.hesabaty.app.ui.AppViewModel
import com.hesabaty.app.ui.C
import com.hesabaty.app.ui.ChoiceChip
import com.hesabaty.app.ui.EmptyNote
import com.hesabaty.app.ui.Panel
import com.hesabaty.app.ui.ProgressLine
import com.hesabaty.app.ui.StatBox
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun ObligationsScreen(vm: AppViewModel, onEdit: (Long) -> Unit) {
    val obligations by vm.obligations.collectAsState()
    val payments by vm.payments.collectAsState()
    val balances by vm.accountBalances.collectAsState()
    var confirmPay by remember { mutableStateOf<Obligation?>(null) }

    val range = vm.cycleRange()
    val dueThisCycle = obligations.filter { it.nextDue <= range.second }
    val remaining = dueThisCycle.sumOf { it.amount }
    val paid = payments.filter { it.paidAt in range.first..range.second }.sumOf { it.amount }
    val totalBalance = balances.sumOf { it.balance }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("الالتزامات", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Button(
                onClick = { onEdit(0L) }, shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = C.Green)
            ) { Text("+ التزام جديد", fontWeight = FontWeight.Bold) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatBox("باقي للدورة", moneyShort(remaining), C.Red, Modifier.weight(1f))
            StatBox("اتدفع", moneyShort(paid), C.Green, Modifier.weight(1f))
            StatBox("عددها", obligations.size.toString(), C.Ink, Modifier.weight(1f))
        }

        if (balances.isNotEmpty() && remaining > 0) {
            val ok = totalBalance >= remaining
            Surface(shape = RoundedCornerShape(14.dp), color = if (ok) C.GreenBg else C.RedBg, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (ok) "رصيدك الحالي يغطي التزامات الدورة الباقية، وهيفضل معاك ${moneyShort(totalBalance - remaining)} ر.س بعدها."
                    else "رصيدك الحالي أقل من التزامات الدورة الباقية بـ ${moneyShort(remaining - totalBalance)} ر.س.",
                    fontSize = 13.sp, lineHeight = 21.sp, modifier = Modifier.padding(14.dp),
                    color = if (ok) Color(0xFF0A3D2F) else Color(0xFF5A2410)
                )
            }
        }

        Panel {
            if (obligations.isEmpty()) EmptyNote("ضيف إيجارك وأقساطك وفواتيرك واشتراكاتك، وهننبهك قبل كل واحد.")
            obligations.forEach { o ->
                val d = daysUntil(o.nextDue)
                val date = toDate(o.nextDue)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onEdit(o.id) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${date.dayOfMonth}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (d <= 3) C.Red else C.Ink)
                        Text(AR_MONTHS[date.monthValue - 1], fontSize = 11.sp, color = C.Muted)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(o.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            Engine.freqLabel(o.frequency) + (o.bank?.let { " · $it" } ?: "") +
                                    (o.remainingInstallments?.let { " · باقي $it قسط" } ?: ""),
                            fontSize = 12.sp, color = C.Muted
                        )
                        Text(
                            when {
                                d < 0 -> "متأخر ${-d} يوم"
                                d == 0L -> "مستحق النهارده"
                                else -> "بعد $d يوم"
                            },
                            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (d <= 3) C.Red else C.Green
                        )
                        val total = o.totalInstallments
                        val rem = o.remainingInstallments
                        if (total != null && rem != null && total > 0) {
                            ProgressLine(((total - rem).toFloat() / total), Color(0xFF3B4A8C))
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text((if (o.variable) "~" else "") + moneyShort(o.amount), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { confirmPay = o }) { Text("دفعته", fontSize = 12.sp) }
                    }
                }
            }
        }

        if (payments.isNotEmpty()) Panel {
            Text("اتدفع مؤخرًا", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            payments.take(10).forEach { p ->
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontSize = 14.sp)
                        Text(
                            dayLabel(p.paidAt) + if (p.auto) " · اتعرف تلقائيًا من رسالة البنك" else " · يدوي",
                            fontSize = 11.sp, color = if (p.auto) C.Green else C.Muted
                        )
                    }
                    Text(money(p.amount), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }

    confirmPay?.let { o ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmPay = null },
            title = { Text("تسجيل دفع ${o.name}؟") },
            text = { Text("هنسجل ${moneyShort(o.amount)} ر.س كمدفوع، والموعد الجاي هيبقى ${if (o.frequency == "ONCE") "مفيش (مرة واحدة)" else dayLabel(Engine.advance(o.nextDue, o.frequency))}.") },
            confirmButton = { TextButton(onClick = { vm.markPaid(o); confirmPay = null }) { Text("أيوه دفعته") } },
            dismissButton = { TextButton(onClick = { confirmPay = null }) { Text("إلغاء") } }
        )
    }
}

private val TYPES = listOf("إيجار", "قسط", "فاتورة", "اشتراك", "بطاقة ائتمانية", "رسوم دراسية", "أخرى")
private val REMINDERS = listOf(0 to "يوم الاستحقاق", 1 to "قبلها بيوم", 3 to "قبلها بـ 3 أيام", 7 to "قبلها بأسبوع", 14 to "قبلها بأسبوعين")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ObligationEditScreen(vm: AppViewModel, id: Long, onBack: () -> Unit) {
    val txns by vm.txns.collectAsState()
    var loaded by remember { mutableStateOf(id == 0L) }
    var existing by remember { mutableStateOf<Obligation?>(null) }
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("إيجار") }
    var amount by remember { mutableStateOf("") }
    var variable by remember { mutableStateOf(false) }
    var freq by remember { mutableStateOf("MONTHLY") }
    var due by remember { mutableStateOf(startOfDay(LocalDate.now().plusDays(7))) }
    var bank by remember { mutableStateOf<String?>(null) }
    var installments by remember { mutableStateOf("") }
    var remind by remember { mutableStateOf(setOf(0, 1, 3)) }
    var autoMatch by remember { mutableStateOf(true) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id != 0L) {
            vm.loadObligation(id)?.let { o ->
                existing = o; name = o.name; type = o.type; amount = moneyShort(o.amount).replace(",", "")
                variable = o.variable; freq = o.frequency; due = o.nextDue; bank = o.bank
                installments = o.remainingInstallments?.toString() ?: ""
                remind = o.remindDays.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
                autoMatch = o.autoMatch
            }
            loaded = true
        }
    }

    val bankOptions = (txns.map { it.bank } + Banks.NAMES.take(3)).distinct()
    val amountValue = amount.replace(",", "").toDoubleOrNull()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") }
            Text(if (id == 0L) "التزام جديد" else "تعديل الالتزام", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        if (!loaded) return@Column
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("اسم الالتزام (مثلًا: إيجار الشقة)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("النوع", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TYPES.forEach { t -> ChoiceChip(t, type == t) { type = t; if (t == "قسط") freq = "MONTHLY" } }
            }

            OutlinedTextField(
                amount, { amount = it }, label = { Text("المبلغ (ر.س)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(variable, { variable = it })
                Text("المبلغ بيتغير كل مرة (زي الفواتير)", fontSize = 13.sp)
            }

            Text("التكرار", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Engine.FREQUENCIES.forEach { (k, label) -> ChoiceChip(label, freq == k) { freq = k } }
            }

            Text("الموعد الجاي", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                val d = toDate(due)
                Text("${d.dayOfMonth} ${AR_MONTHS[d.monthValue - 1]} ${d.year}")
            }

            Text("يندفع من", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ChoiceChip("أي بنك", bank == null) { bank = null }
                bankOptions.forEach { b -> ChoiceChip(b, bank == b) { bank = b } }
            }

            if (type == "قسط" || installments.isNotEmpty()) {
                OutlinedTextField(
                    installments, { installments = it }, label = { Text("عدد الأقساط الباقية (اختياري)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
                )
            }

            Text("نبّهني", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                REMINDERS.forEach { (d, label) ->
                    ChoiceChip(label, d in remind) { remind = if (d in remind) remind - d else remind + d }
                }
            }

            Panel(padding = 12) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(autoMatch, { autoMatch = it })
                    Column {
                        Text("علّمه مدفوع تلقائيًا", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "لما توصل رسالة بنك بمبلغ قريب من ده حوالين الموعد، نعتبره اتدفع ونوقف التنبيهات.",
                            fontSize = 12.sp, color = C.Muted, lineHeight = 18.sp
                        )
                    }
                }
            }

            Button(
                enabled = name.isNotBlank() && amountValue != null && amountValue > 0,
                onClick = {
                    val rem = installments.toIntOrNull()
                    val base = existing ?: Obligation(name = name, type = type, amount = amountValue ?: 0.0, nextDue = due)
                    vm.saveObligation(
                        base.copy(
                            name = name.trim(), type = type, amount = amountValue ?: 0.0, variable = variable,
                            frequency = freq, nextDue = due, bank = bank,
                            remindDays = remind.sorted().joinToString(","), autoMatch = autoMatch,
                            remainingInstallments = rem,
                            totalInstallments = if (rem == null) null else maxOf(existing?.totalInstallments ?: rem, rem)
                        )
                    )
                    onBack()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = C.Green)
            ) { Text("حفظ الالتزام", fontSize = 16.sp, fontWeight = FontWeight.Bold) }

            existing?.let { o ->
                TextButton(onClick = {
                    if (confirmDelete) { vm.deleteObligation(o); onBack() } else confirmDelete = true
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (confirmDelete) "اضغط تاني للتأكيد" else "مسح الالتزام", color = C.Red)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pickDate) {
        // DatePicker بيشتغل بتوقيت UTC
        val initial = toDate(due).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        due = startOfDay(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    pickDate = false
                }) { Text("تمام") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("إلغاء") } }
        ) { DatePicker(state = state) }
    }
}

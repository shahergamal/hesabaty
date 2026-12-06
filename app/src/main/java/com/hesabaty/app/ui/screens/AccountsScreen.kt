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
import androidx.compose.material3.AlertDialog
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
import com.hesabaty.app.data.Account
import com.hesabaty.app.logic.AR_MONTHS
import com.hesabaty.app.logic.AccountBalance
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private data class EditTarget(val account: Account?, val suggestedName: String?, val suggestedType: String)

@Composable
fun AccountsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val list by vm.accountBalances.collectAsState()
    val accounts by vm.accounts.collectAsState()
    var edit by remember { mutableStateOf<EditTarget?>(null) }
    var transfer by remember { mutableStateOf(false) }
    val total = list.sumOf { it.balance }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع") }
            Text("الحسابات والخزن", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = RoundedCornerShape(18.dp), color = C.Dark, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("إجمالي كل الحسابات والخزن", color = C.Mint, fontSize = 13.sp)
                    Text("${money(total)} ر.س", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                "حط الرصيد الافتتاحي لكل بنك أو خزنة، والتطبيق هيضيف ويخصم عليه كل الحركات اللي بعد التاريخ ده. " +
                        "ولو رسالة البنك فيها الرصيد، التطبيق بيعتمد عليها لأنها أدق.",
                fontSize = 12.sp, color = C.Muted, lineHeight = 19.sp
            )

            Panel {
                if (list.isEmpty()) EmptyNote("لسه مفيش حسابات. ضيف بنكك أو خزنتك.")
                list.forEach { b -> AccountRow(b) {
                    edit = EditTarget(accounts.firstOrNull { it.name == b.name }, b.name, b.type)
                } }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { edit = EditTarget(null, null, "bank") }, modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = C.Green)
                ) { Text("+ بنك") }
                Button(
                    onClick = { edit = EditTarget(null, "الخزنة", "cash") }, modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = C.Green)
                ) { Text("+ خزنة كاش") }
            }
            OutlinedButton(onClick = { transfer = true }, modifier = Modifier.fillMaxWidth(), enabled = list.size >= 2) {
                Text("تحويل بين حساباتي (مثلًا سحب من البنك للخزنة)")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    edit?.let { e ->
        AccountDialog(
            vm = vm, target = e,
            detectedBanks = (list.filter { it.type == "bank" }.map { it.name } + Banks.NAMES.take(4)).distinct(),
            onClose = { edit = null }
        )
    }
    if (transfer) TransferDialog(vm, list.map { it.name }) { transfer = false }
}

@Composable
private fun AccountRow(b: AccountBalance, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(b.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                (if (b.type == "cash") "خزنة كاش" else "بنك") + " · " + when {
                    b.fromSms -> "الرصيد من رسالة البنك"
                    b.hasAccount -> "محسوب من الرصيد الافتتاحي"
                    else -> ""
                },
                fontSize = 12.sp, color = C.Muted
            )
            if (!b.hasAccount) Text("اضغط وحط رصيد افتتاحي", fontSize = 11.sp, color = C.Red)
        }
        Text(money(b.balance), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (b.balance < 0) C.Red else C.Ink)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AccountDialog(vm: AppViewModel, target: EditTarget, detectedBanks: List<String>, onClose: () -> Unit) {
    val a = target.account
    var type by remember { mutableStateOf(a?.type ?: target.suggestedType) }
    var name by remember { mutableStateOf(a?.name ?: target.suggestedName ?: "") }
    var opening by remember { mutableStateOf(a?.opening?.let { moneyShort(it).replace(",", "") } ?: "") }
    var date by remember { mutableStateOf(a?.openingDate ?: startOfDay(LocalDate.now())) }
    var useSms by remember { mutableStateOf(a?.useSms ?: true) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val value = opening.replace(",", "").toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (a == null) "حساب جديد" else "تعديل ${a.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("بنك", type == "bank") { type = "bank" }
                    ChoiceChip("خزنة كاش", type == "cash") { type = "cash" }
                }
                if (type == "bank") {
                    Text("البنك", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        detectedBanks.forEach { b -> ChoiceChip(b, name == b) { name = b } }
                    }
                }
                OutlinedTextField(
                    name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (type == "bank") "اسم البنك زي ما بيظهر في الرسائل" else "اسم الخزنة (مثلًا: خزنة البيت)") }
                )
                OutlinedTextField(
                    opening, { opening = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("الرصيد الافتتاحي (ر.س)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text("الرصيد ده كان في يوم", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                    val d = toDate(date)
                    Text("${d.dayOfMonth} ${AR_MONTHS[d.monthValue - 1]} ${d.year}")
                }
                Text("أي حركة من اليوم ده ورايح هتتضاف أو تتخصم من الرصيد.", fontSize = 11.sp, color = C.Muted)
                if (type == "bank") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(useSms, { useSms = it })
                        Text("لما رسالة البنك يبقى فيها رصيد، اعتمد عليه", fontSize = 13.sp)
                    }
                }
                if (a != null) {
                    TextButton(onClick = {
                        if (confirmDelete) { vm.deleteAccount(a); onClose() } else confirmDelete = true
                    }) { Text(if (confirmDelete) "اضغط تاني للتأكيد" else "مسح الحساب (الحركات مش هتتمسح)", color = C.Red) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && value != null, onClick = {
                // لو اختار النهارده (أو بعده): الرصيد ده من اللحظة دي، وأي حركة بعد كده بتتحسب
                // لو اختار يوم فات: الرصيد ده في آخر اليوم ده
                val today = startOfDay(LocalDate.now())
                val effective = when {
                    a != null && date == a.openingDate -> date
                    date >= today -> System.currentTimeMillis()
                    else -> startOfDay(toDate(date).plusDays(1)) - 1
                }
                vm.saveAccount(
                    Account(name = name.trim(), type = type, opening = value ?: 0.0, openingDate = effective, useSms = useSms),
                    oldName = a?.name
                )
                onClose()
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )

    if (pickDate) {
        val initial = toDate(date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = startOfDay(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    pickDate = false
                }) { Text("تمام") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("إلغاء") } }
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferDialog(vm: AppViewModel, names: List<String>, onClose: () -> Unit) {
    var from by remember { mutableStateOf(names.firstOrNull() ?: "") }
    var to by remember { mutableStateOf(names.getOrNull(1) ?: "") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val value = amount.replace(",", "").toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تحويل بين حساباتي", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("من", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    names.forEach { n -> ChoiceChip(n, from == n) { from = n } }
                }
                Text("إلى", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    names.forEach { n -> ChoiceChip(n, to == n) { to = n } }
                }
                OutlinedTextField(
                    amount, { amount = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("المبلغ") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(note, { note = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("ملاحظة (اختياري)") })
                Text("التحويل مش بيتحسب مصروف ولا دخل، بيغيّر الأرصدة بس.", fontSize = 11.sp, color = C.Muted)
            }
        },
        confirmButton = {
            TextButton(enabled = value != null && value > 0 && from.isNotBlank() && to.isNotBlank() && from != to, onClick = {
                vm.addTransfer(from, to, value ?: 0.0, note)
                onClose()
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

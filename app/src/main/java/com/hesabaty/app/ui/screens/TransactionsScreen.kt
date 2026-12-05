package com.hesabaty.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hesabaty.app.data.Txn
import com.hesabaty.app.logic.ALL_CATEGORIES
import com.hesabaty.app.logic.EXPENSE_CATEGORIES
import com.hesabaty.app.logic.INCOME
import com.hesabaty.app.logic.dayLabel
import com.hesabaty.app.logic.money
import com.hesabaty.app.logic.timeLabel
import com.hesabaty.app.logic.toDate
import com.hesabaty.app.ui.AppViewModel
import com.hesabaty.app.ui.C
import com.hesabaty.app.ui.ChoiceChip
import com.hesabaty.app.ui.EmptyNote
import com.hesabaty.app.ui.StatBox
import com.hesabaty.app.ui.TxnRow

@Composable
fun TransactionsScreen(vm: AppViewModel) {
    val txns by vm.txns.collectAsState()
    var bank by remember { mutableStateOf("الكل") }
    var kind by remember { mutableStateOf("الكل") }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Txn?>(null) }
    var adding by remember { mutableStateOf(false) }

    val banks = listOf("الكل") + txns.map { it.bank }.distinct()
    val list = txns.filter { t ->
        (bank == "الكل" || t.bank == bank) &&
                when (kind) {
                    "مصروف" -> !t.isIncome && !t.internal
                    "دخل" -> t.isIncome && !t.internal
                    "غير مصنّفة" -> t.category == null && !t.internal
                    else -> true
                } &&
                (query.isBlank() || t.merchant.contains(query, ignoreCase = true) ||
                        money(t.amount).contains(query) || t.amount.toString().contains(query))
    }
    val outTotal = list.filter { !it.isIncome && !it.internal }.sumOf { it.amount }
    val inTotal = list.filter { it.isIncome && !it.internal }.sumOf { it.amount }
    val grouped = list.groupBy { toDate(it.time) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    Text("الحركات", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        placeholder = { Text("ابحث باسم التاجر أو المبلغ") },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        singleLine = true, shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(banks) { b -> ChoiceChip(b, bank == b) { bank = b } }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("الكل", "مصروف", "دخل", "غير مصنّفة")) { k -> ChoiceChip(k, kind == k) { kind = k } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatBox("مصروف معروض", money(outTotal), C.Red, Modifier.weight(1f))
                        StatBox("دخل معروض", money(inTotal), C.Green, Modifier.weight(1f))
                    }
                }
            }
            if (list.isEmpty()) item { EmptyNote("مفيش حركات بالفلتر ده.") }
            grouped.forEach { (_, dayTxns) ->
                item {
                    Text(
                        dayLabel(dayTxns.first().time), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        color = C.Muted, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                    )
                }
                items(dayTxns, key = { it.id }) { t -> TxnRow(t) { selected = t } }
            }
        }
        FloatingActionButton(
            onClick = { adding = true }, containerColor = C.Green, contentColor = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(20.dp)
        ) { Icon(Icons.Filled.Add, "إضافة حركة يدوي") }
    }

    selected?.let { t -> TxnDialog(vm, t) { selected = null } }
    val accs by vm.accounts.collectAsState()
    if (adding) ManualTxnDialog(vm, (accs.sortedBy { it.type != "cash" }.map { it.name } + txns.map { it.bank }).distinct()) { adding = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TxnDialog(vm: AppViewModel, t: Txn, onClose: () -> Unit) {
    var rememberIt by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    val cats = if (t.isIncome) listOf(INCOME, "أخرى") + listOf("تحويلات") else ALL_CATEGORIES.filter { it != INCOME }
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column {
                Text(t.merchant, fontWeight = FontWeight.Bold)
                Text(
                    "‎" + (if (t.isIncome) "+" else "-") + money(t.amount) + " ر.س · " + t.bank + " · " + timeLabel(t.time),
                    fontSize = 13.sp, color = C.Muted
                )
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("التصنيف", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.forEach { c ->
                        ChoiceChip(c, t.category == c) {
                            vm.setCategory(t, c, rememberIt)
                            onClose()
                        }
                    }
                }
                if (!t.isIncome) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = rememberIt, onCheckedChange = { rememberIt = it })
                        Text("افتكر التصنيف ده لـ«${t.merchant}» بعد كده", fontSize = 13.sp)
                    }
                }
                if (t.raw.isNotBlank()) {
                    Text("نص رسالة البنك", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(t.raw, fontSize = 12.sp, color = C.Muted, lineHeight = 18.sp)
                }
                if (confirmDelete) {
                    Text("متأكد إنك عايز تمسح الحركة دي؟", color = C.Red, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.setInternal(t, !t.internal); onClose()
            }) { Text(if (t.internal) "مش تحويل داخلي" else "تحويل بين حساباتي") }
        },
        dismissButton = {
            TextButton(onClick = {
                if (confirmDelete) { vm.deleteTxn(t); onClose() } else confirmDelete = true
            }) { Text(if (confirmDelete) "أيوه امسح" else "مسح", color = C.Red) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualTxnDialog(vm: AppViewModel, banks: List<String>, onClose: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var merchant by remember { mutableStateOf("") }
    var isIncome by remember { mutableStateOf(false) }
    val bankOptions = if (banks.isEmpty()) listOf("كاش") else banks
    var bank by remember { mutableStateOf(bankOptions.first()) }
    var cat by remember { mutableStateOf<String?>(null) }
    val value = amount.replace(",", "").toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("حركة يدوي (كاش مثلًا)", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("مصروف", !isIncome) { isIncome = false }
                    ChoiceChip("دخل", isIncome) { isIncome = true; cat = INCOME }
                }
                OutlinedTextField(
                    amount, { amount = it }, label = { Text("المبلغ") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(merchant, { merchant = it }, label = { Text("الجهة أو الوصف") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("من", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bankOptions.forEach { b -> ChoiceChip(b, bank == b) { bank = b } }
                }
                if (!isIncome) {
                    Text("التصنيف", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EXPENSE_CATEGORIES.forEach { c -> ChoiceChip(c, cat == c) { cat = c } }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = value != null && value > 0, onClick = {
                vm.addManual(bank, value ?: 0.0, isIncome, merchant, if (isIncome) INCOME else cat)
                onClose()
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

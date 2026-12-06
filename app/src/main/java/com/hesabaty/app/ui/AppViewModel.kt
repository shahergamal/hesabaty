package com.hesabaty.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hesabaty.app.data.Account
import com.hesabaty.app.data.AlertItem
import com.hesabaty.app.data.AppDb
import com.hesabaty.app.data.BankBalance
import com.hesabaty.app.data.Budget
import com.hesabaty.app.data.Goal
import com.hesabaty.app.data.MerchantRule
import com.hesabaty.app.data.Obligation
import com.hesabaty.app.data.ObligationPayment
import com.hesabaty.app.data.Txn
import com.hesabaty.app.logic.AccountBalance
import com.hesabaty.app.logic.Balances
import com.hesabaty.app.logic.Categorizer
import com.hesabaty.app.logic.Cycle
import com.hesabaty.app.logic.Engine
import com.hesabaty.app.logic.Prefs
import com.hesabaty.app.logic.TRANSFER
import com.hesabaty.app.sms.SmsImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val dao = AppDb.get(app).dao()

    val txns: StateFlow<List<Txn>> = dao.txns().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val obligations: StateFlow<List<Obligation>> = dao.obligations().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val payments: StateFlow<List<ObligationPayment>> = dao.payments().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val budgets: StateFlow<List<Budget>> = dao.budgets().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val goals: StateFlow<List<Goal>> = dao.goals().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val alerts: StateFlow<List<AlertItem>> = dao.alerts().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val balances: StateFlow<List<BankBalance>> = dao.balances().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accounts: StateFlow<List<Account>> = dao.accounts().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val accountBalances: StateFlow<List<AccountBalance>> =
        combine(accounts, txns, balances) { a, t, b -> Balances.compute(a, t, b) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var cycleDay by mutableIntStateOf(Prefs.cycleDay(app))
        private set
    var notifyEach by mutableStateOf(Prefs.notifyEach(app))
        private set
    var importing by mutableStateOf(false)
        private set
    var importProgress by mutableStateOf("")
        private set

    fun cycleRange(offset: Int = 0) = Cycle.range(cycleDay, offset)

    fun updateCycleDay(d: Int) { Prefs.setCycleDay(ctx, d); cycleDay = d.coerceIn(1, 28) }
    fun updateNotifyEach(v: Boolean) { Prefs.setNotifyEach(ctx, v); notifyEach = v }

    fun importSms(onDone: (Int) -> Unit = {}) {
        if (importing) return
        importing = true
        importProgress = "بنقرأ الرسائل..."
        viewModelScope.launch {
            val n = try {
                withContext(Dispatchers.IO) {
                    SmsImporter.importRecent(ctx, days = 90, live = false) { i, total ->
                        viewModelScope.launch(Dispatchers.Main) { importProgress = "قرينا $i من $total رسالة" }
                    }
                }
            } catch (e: SecurityException) {
                -1
            } catch (e: Exception) {
                com.hesabaty.app.HesabatyApp.saveCrash(ctx, e)
                -2
            }
            importing = false
            importProgress = when {
                n >= 0 -> "اتسجلت $n حركة جديدة"
                n == -1 -> "محتاجين إذن قراءة الرسائل"
                else -> "حصلت مشكلة وإحنا بنقرا الرسائل، اقفل التطبيق وافتحه تاني"
            }
            onDone(n)
        }
    }

    // ===== الحركات
    fun setCategory(t: Txn, cat: String, rememberMerchant: Boolean) = viewModelScope.launch {
        dao.updateTxn(t.copy(category = cat, internal = cat == TRANSFER))
        if (rememberMerchant && !t.isIncome && cat != TRANSFER) {
            val key = Categorizer.merchantKey(t.merchant)
            if (key.isNotEmpty()) {
                dao.upsertRule(MerchantRule(key, cat))
                dao.setCategoryForMerchant(t.merchant, cat)
            }
        }
    }

    fun setInternal(t: Txn, internal: Boolean) = viewModelScope.launch {
        dao.updateTxn(t.copy(internal = internal, category = if (internal) TRANSFER else null))
    }

    fun deleteTxn(t: Txn) = viewModelScope.launch { dao.deleteTxn(t) }

    fun addManual(bank: String, amount: Double, isIncome: Boolean, merchant: String, category: String?) =
        viewModelScope.launch {
            val t = Txn(
                bank = bank, amount = amount, isIncome = isIncome, merchant = merchant.ifBlank { "يدوي" },
                category = category, time = System.currentTimeMillis(), manual = true
            )
            val id = dao.insertTxn(t)
            if (id > 0) Engine.afterNewTxn(ctx, t.copy(id = id))
        }

    // ===== الحسابات والخزن
    fun saveAccount(a: Account, oldName: String?) = viewModelScope.launch {
        if (oldName != null && oldName != a.name) {
            accounts.value.firstOrNull { it.name == oldName }?.let { dao.deleteAccount(it) }
        }
        dao.upsertAccount(a)
    }

    fun deleteAccount(a: Account) = viewModelScope.launch { dao.deleteAccount(a) }

    /** تحويل بين حساباتك (مثلًا سحب من البنك للخزنة) */
    fun addTransfer(from: String, to: String, amount: Double, note: String) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val label = note.ifBlank { "تحويل" }
        dao.insertTxn(Txn(bank = from, amount = amount, isIncome = false, merchant = "$label إلى $to", category = TRANSFER, time = now, internal = true, manual = true))
        dao.insertTxn(Txn(bank = to, amount = amount, isIncome = true, merchant = "$label من $from", category = TRANSFER, time = now, internal = true, manual = true))
    }

    // ===== الالتزامات
    fun saveObligation(o: Obligation) = viewModelScope.launch { dao.upsertObligation(o) }
    fun deleteObligation(o: Obligation) = viewModelScope.launch { dao.deleteObligation(o) }
    fun markPaid(o: Obligation) = viewModelScope.launch {
        Engine.markPaid(ctx, o, o.amount, auto = false, time = System.currentTimeMillis())
    }
    suspend fun loadObligation(id: Long): Obligation? = dao.obligation(id)

    // ===== الميزانية والأهداف
    fun setBudget(cat: String, limit: Double) = viewModelScope.launch { dao.upsertBudget(Budget(cat, limit)) }
    fun saveGoal(g: Goal) = viewModelScope.launch { dao.upsertGoal(g) }
    fun deleteGoal(g: Goal) = viewModelScope.launch { dao.deleteGoal(g) }

    // ===== التنبيهات
    fun clearAlerts() = viewModelScope.launch { dao.clearAlerts() }

    // ===== تصدير CSV يفتح في إكسل
    fun exportCsv(uri: Uri, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            try {
                val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                ctx.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { w ->
                    w.write("﻿")
                    w.write("التاريخ,البنك,النوع,المبلغ,الجهة,التصنيف,الرصيد بعدها,تحويل داخلي\n")
                    for (t in txns.value.sortedBy { it.time }) {
                        val date = Instant.ofEpochMilli(t.time).atZone(ZoneId.systemDefault()).format(fmt)
                        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
                        w.write(
                            listOf(
                                date, q(t.bank), if (t.isIncome) "دخل" else "مصروف",
                                String.format(java.util.Locale.US, "%.2f", t.amount),
                                q(t.merchant), q(t.category ?: ""),
                                t.balance?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "",
                                if (t.internal) "نعم" else ""
                            ).joinToString(",") + "\n"
                        )
                    }
                } != null
            } catch (e: Exception) {
                false
            }
        }
        onDone(ok)
    }

    fun customSendersText(): String = Prefs.customSendersText(ctx)
    fun saveCustomSenders(v: String) = Prefs.setCustomSendersText(ctx, v)
}

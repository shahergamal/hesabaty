package com.hesabaty.app.logic

import com.hesabaty.app.data.Account
import com.hesabaty.app.data.BankBalance
import com.hesabaty.app.data.Txn

data class AccountBalance(
    val name: String,
    val type: String,          // bank أو cash
    val balance: Double,
    val fromSms: Boolean,      // الرصيد جاي من رسالة البنك
    val hasAccount: Boolean,   // ليه رصيد افتتاحي متسجل
    val updatedAt: Long
)

/** بيحسب رصيد كل بنك وخزنة */
object Balances {
    private fun net(txns: List<Txn>, name: String, after: Long, strictlyAfter: Boolean): Double =
        txns.filter { it.bank == name && (if (strictlyAfter) it.time > after else it.time >= after) }
            .sumOf { if (it.isIncome) it.amount else -it.amount }

    fun compute(accounts: List<Account>, txns: List<Txn>, sms: List<BankBalance>): List<AccountBalance> {
        val out = mutableListOf<AccountBalance>()
        for (a in accounts) {
            val s = sms.firstOrNull { it.bank == a.name }
            if (a.type == "bank" && a.useSms && s != null && s.time >= a.openingDate) {
                // آخر رصيد من رسالة البنك + أي حركات بعده ما كانش فيها رصيد
                out += AccountBalance(a.name, a.type, s.balance + net(txns, a.name, s.time, true), true, true, s.time)
            } else {
                val last = txns.filter { it.bank == a.name && it.time >= a.openingDate }.maxOfOrNull { it.time } ?: a.openingDate
                out += AccountBalance(a.name, a.type, a.opening + net(txns, a.name, a.openingDate, false), false, true, last)
            }
        }
        for (s in sms) {
            if (accounts.none { it.name == s.bank }) {
                out += AccountBalance(s.bank, "bank", s.balance + net(txns, s.bank, s.time, true), true, false, s.time)
            }
        }
        return out.sortedWith(compareBy<AccountBalance> { it.type != "bank" }.thenByDescending { it.balance })
    }
}

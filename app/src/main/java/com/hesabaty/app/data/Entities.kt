package com.hesabaty.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "txns",
    indices = [Index(value = ["dedupe"], unique = true), Index(value = ["time"])]
)
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dedupe: String? = null,
    val bank: String,
    val amount: Double,
    val isIncome: Boolean,
    val merchant: String,
    val category: String? = null,
    val balance: Double? = null,
    val time: Long,
    val raw: String = "",
    val internal: Boolean = false,
    val card: String? = null,
    val manual: Boolean = false
)

@Entity(tableName = "obligations")
data class Obligation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val amount: Double,
    val variable: Boolean = false,
    val frequency: String = "MONTHLY",
    val nextDue: Long,
    val bank: String? = null,
    val remindDays: String = "0,1,3",
    val autoMatch: Boolean = true,
    val remainingInstallments: Int? = null,
    val totalInstallments: Int? = null,
    val active: Boolean = true,
    val lastPaidAt: Long? = null
)

@Entity(tableName = "payments")
data class ObligationPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obligationId: Long,
    val name: String,
    val amount: Double,
    val dueDate: Long,
    val paidAt: Long,
    val auto: Boolean
)

@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey val category: String,
    val limitAmount: Double
)

@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val target: Double,
    val saved: Double = 0.0
)

@Entity(tableName = "merchant_rules")
data class MerchantRule(
    @PrimaryKey val merchantKey: String,
    val category: String
)

@Entity(tableName = "alerts")
data class AlertItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val title: String,
    val body: String,
    val kind: String
)

/** حساب بنكي أو خزنة كاش برصيد افتتاحي */
@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val name: String,
    val type: String, // "bank" أو "cash"
    val opening: Double,
    val openingDate: Long,
    val useSms: Boolean = true
)

data class BankBalance(
    val bank: String,
    val balance: Double,
    val time: Long
)

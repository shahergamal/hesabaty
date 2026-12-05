package com.hesabaty.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // الحركات
    @Query("SELECT * FROM txns ORDER BY time DESC")
    fun txns(): Flow<List<Txn>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTxn(t: Txn): Long

    @Update
    suspend fun updateTxn(t: Txn)

    @Delete
    suspend fun deleteTxn(t: Txn)

    @Query("SELECT * FROM txns WHERE time BETWEEN :from AND :to ORDER BY time")
    suspend fun txnsBetween(from: Long, to: Long): List<Txn>

    @Query("UPDATE txns SET category = :cat WHERE merchant = :merchant AND isIncome = 0 AND internal = 0")
    suspend fun setCategoryForMerchant(merchant: String, cat: String)

    @Query("SELECT bank, balance, MAX(time) AS time FROM txns WHERE balance IS NOT NULL GROUP BY bank")
    fun balances(): Flow<List<BankBalance>>

    @Query("SELECT bank, balance, MAX(time) AS time FROM txns WHERE balance IS NOT NULL GROUP BY bank")
    suspend fun balancesNow(): List<BankBalance>

    @Query("SELECT * FROM txns")
    suspend fun allTxns(): List<Txn>

    // الحسابات والخزن
    @Query("SELECT * FROM accounts ORDER BY type, name")
    fun accounts(): Flow<List<Account>>

    @Query("SELECT * FROM accounts")
    suspend fun accountsNow(): List<Account>

    @Upsert
    suspend fun upsertAccount(a: Account)

    @Delete
    suspend fun deleteAccount(a: Account)

    // الالتزامات
    @Query("SELECT * FROM obligations WHERE active = 1 ORDER BY nextDue")
    fun obligations(): Flow<List<Obligation>>

    @Query("SELECT * FROM obligations WHERE active = 1 ORDER BY nextDue")
    suspend fun activeObligations(): List<Obligation>

    @Query("SELECT * FROM obligations WHERE id = :id")
    suspend fun obligation(id: Long): Obligation?

    @Upsert
    suspend fun upsertObligation(o: Obligation)

    @Delete
    suspend fun deleteObligation(o: Obligation)

    @Insert
    suspend fun insertPayment(p: ObligationPayment)

    @Query("SELECT * FROM payments ORDER BY paidAt DESC LIMIT 50")
    fun payments(): Flow<List<ObligationPayment>>

    // الميزانية والأهداف
    @Query("SELECT * FROM budgets")
    fun budgets(): Flow<List<Budget>>

    @Query("SELECT * FROM budgets WHERE category = :cat")
    suspend fun budget(cat: String): Budget?

    @Upsert
    suspend fun upsertBudget(b: Budget)

    @Query("SELECT * FROM goals ORDER BY id")
    fun goals(): Flow<List<Goal>>

    @Upsert
    suspend fun upsertGoal(g: Goal)

    @Delete
    suspend fun deleteGoal(g: Goal)

    // قواعد التصنيف المتعلَّمة
    @Query("SELECT * FROM merchant_rules")
    suspend fun rules(): List<MerchantRule>

    @Upsert
    suspend fun upsertRule(r: MerchantRule)

    // التنبيهات
    @Query("SELECT * FROM alerts ORDER BY time DESC LIMIT 200")
    fun alerts(): Flow<List<AlertItem>>

    @Insert
    suspend fun insertAlert(a: AlertItem)

    @Query("DELETE FROM alerts")
    suspend fun clearAlerts()
}

@Database(
    entities = [Txn::class, Obligation::class, ObligationPayment::class, Budget::class,
        Goal::class, MerchantRule::class, AlertItem::class, Account::class],
    version = 2,
    exportSchema = false
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        /** إضافة جدول الحسابات من غير ما نمسح الحركات المسجلة */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `accounts` (`name` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                        "`opening` REAL NOT NULL, `openingDate` INTEGER NOT NULL, `useSms` INTEGER NOT NULL, PRIMARY KEY(`name`))"
                )
            }
        }

        @Volatile
        private var inst: AppDb? = null

        fun get(ctx: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "hesabaty.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { inst = it }
        }
    }
}

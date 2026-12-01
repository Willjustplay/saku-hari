package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class FinanceRepository(
    private val store: LocalDataStore
) {
    constructor(context: Context) : this(LocalDataStore.getInstance(context))

    fun observeWallets(): Flow<List<Wallet>> =
        store.snapshot.map { snap ->
            snap.wallets.sortedBy { it.createdAtMillis }
        }

    fun observeTransactions(): Flow<List<FinanceTransaction>> =
        store.snapshot.map { snap ->
            snap.transactions.sortedWith(
                compareByDescending<FinanceTransaction> { it.dateKey }
                    .thenByDescending { it.timeLabel }
                    .thenByDescending { it.createdAtMillis }
            )
        }

    fun observeBudgets(): Flow<List<MonthlyBudget>> =
        store.snapshot.map { snap ->
            snap.budgets.sortedBy { it.category }
        }

    suspend fun ensureDefaultWalletsIfEmpty(): Result<Unit> = runSafe {
        store.update { current ->
            if (current.wallets.isNotEmpty()) return@update current
            val now = System.currentTimeMillis()
            val defaults = listOf(
                Wallet(
                    id = "wallet_cash",
                    name = "Tunai",
                    type = WalletType.CASH.name,
                    balance = 0L,
                    colorHex = "#0F6A53",
                    createdAtMillis = now,
                    updatedAtMillis = now
                ),
                Wallet(
                    id = "wallet_bank",
                    name = "Bank Utama",
                    type = WalletType.BANK.name,
                    balance = 0L,
                    colorHex = "#1E5F74",
                    createdAtMillis = now + 1,
                    updatedAtMillis = now + 1
                ),
                Wallet(
                    id = "wallet_ewallet",
                    name = "E-Wallet",
                    type = WalletType.EWALLET.name,
                    balance = 0L,
                    colorHex = "#B86B2B",
                    createdAtMillis = now + 2,
                    updatedAtMillis = now + 2
                )
            )
            current.copy(wallets = defaults)
        }
    }

    suspend fun createWallet(
        name: String,
        type: WalletType,
        balance: Long,
        colorHex: String
    ): Result<Unit> = runSafe {
        val cleanName = name.trim()
        require(cleanName.length in 1..40) { "Nama dompet harus 1–40 karakter." }
        require(balance in -999_999_999_999L..999_999_999_999L) { "Nominal saldo di luar batas." }
        val safeColor = if (Regex("^#[0-9A-Fa-f]{6,8}$").matches(colorHex)) colorHex else "#0F6A53"
        val now = System.currentTimeMillis()
        val wallet = Wallet(
            id = "wallet_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            name = cleanName,
            type = type.name,
            balance = balance,
            colorHex = safeColor,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        store.update { it.copy(wallets = it.wallets + wallet) }
    }

    suspend fun updateWallet(
        walletId: String,
        name: String,
        type: WalletType,
        balance: Long,
        colorHex: String
    ): Result<Unit> = runSafe {
        require(walletId.isNotBlank()) { "ID dompet tidak valid." }
        val cleanName = name.trim()
        require(cleanName.length in 1..40) { "Nama dompet harus 1–40 karakter." }
        require(balance in -999_999_999_999L..999_999_999_999L) { "Nominal saldo di luar batas." }
        val safeColor = if (Regex("^#[0-9A-Fa-f]{6,8}$").matches(colorHex)) colorHex else "#0F6A53"
        val now = System.currentTimeMillis()

        store.update { current ->
            val updatedWallets = current.wallets.map { w ->
                if (w.id == walletId) {
                    w.copy(
                        name = cleanName,
                        type = type.name,
                        balance = balance,
                        colorHex = safeColor,
                        updatedAtMillis = now
                    )
                } else w
            }
            val updatedTx = current.transactions.map { tx ->
                if (tx.walletId == walletId) tx.copy(walletName = cleanName) else tx
            }
            current.copy(wallets = updatedWallets, transactions = updatedTx)
        }
    }

    suspend fun deleteWallet(walletId: String): Result<Unit> = runSafe {
        require(walletId.isNotBlank()) { "ID dompet tidak valid." }
        store.update { current ->
            current.copy(wallets = current.wallets.filterNot { it.id == walletId })
        }
    }

    suspend fun addTransaction(
        type: TransactionType,
        amount: Long,
        category: String,
        wallet: Wallet,
        note: String,
        dateKey: String,
        timeLabel: String
    ): Result<Unit> = runSafe {
        require(amount in 1L..999_999_999_999L) { "Nominal harus lebih dari Rp 0." }
        val cleanCategory = category.trim()
        require(cleanCategory.length in 1..40) { "Kategori tidak valid." }
        require(wallet.id.isNotBlank()) { "Pilih dompet terlebih dahulu." }
        val cleanNote = note.trim().take(200)
        val monthKey = Formatters.monthKeyFromDateKey(dateKey)
        val now = System.currentTimeMillis()
        val balanceDelta = if (type == TransactionType.INCOME) amount else -amount

        val newTx = FinanceTransaction(
            id = "tx_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            type = type.name,
            amount = amount,
            category = cleanCategory,
            walletId = wallet.id,
            walletName = wallet.name.take(40),
            note = cleanNote,
            dateKey = dateKey,
            monthKey = monthKey,
            timeLabel = timeLabel,
            createdAtMillis = now,
            updatedAtMillis = now
        )

        store.update { current ->
            val updatedWallets = current.wallets.map { w ->
                if (w.id == wallet.id) {
                    w.copy(balance = w.balance + balanceDelta, updatedAtMillis = now)
                } else w
            }
            current.copy(
                wallets = updatedWallets,
                transactions = current.transactions + newTx
            )
        }
    }

    suspend fun updateTransaction(
        oldTx: FinanceTransaction,
        newType: TransactionType,
        newAmount: Long,
        newCategory: String,
        newWallet: Wallet,
        newNote: String,
        newDateKey: String,
        newTimeLabel: String
    ): Result<Unit> = runSafe {
        require(oldTx.id.isNotBlank()) { "ID transaksi tidak valid." }
        require(newAmount in 1L..999_999_999_999L) { "Nominal harus lebih dari Rp 0." }
        val cleanCategory = newCategory.trim()
        require(cleanCategory.length in 1..40) { "Kategori tidak valid." }
        require(newWallet.id.isNotBlank()) { "Pilih dompet terlebih dahulu." }
        val cleanNote = newNote.trim().take(200)
        val monthKey = Formatters.monthKeyFromDateKey(newDateKey)
        val now = System.currentTimeMillis()

        val oldDelta = if (oldTx.transactionType == TransactionType.INCOME) oldTx.amount else -oldTx.amount
        val newDelta = if (newType == TransactionType.INCOME) newAmount else -newAmount

        store.update { current ->
            val updatedTx = current.transactions.map { tx ->
                if (tx.id == oldTx.id) {
                    tx.copy(
                        type = newType.name,
                        amount = newAmount,
                        category = cleanCategory,
                        walletId = newWallet.id,
                        walletName = newWallet.name.take(40),
                        note = cleanNote,
                        dateKey = newDateKey,
                        monthKey = monthKey,
                        timeLabel = newTimeLabel,
                        updatedAtMillis = now
                    )
                } else tx
            }
            val updatedWallets = current.wallets.map { w ->
                when {
                    oldTx.walletId == newWallet.id && w.id == newWallet.id -> {
                        w.copy(balance = w.balance + (newDelta - oldDelta), updatedAtMillis = now)
                    }
                    oldTx.walletId != newWallet.id && w.id == oldTx.walletId -> {
                        w.copy(balance = w.balance - oldDelta, updatedAtMillis = now)
                    }
                    oldTx.walletId != newWallet.id && w.id == newWallet.id -> {
                        w.copy(balance = w.balance + newDelta, updatedAtMillis = now)
                    }
                    else -> w
                }
            }
            current.copy(wallets = updatedWallets, transactions = updatedTx)
        }
    }

    suspend fun deleteTransaction(tx: FinanceTransaction): Result<Unit> = runSafe {
        require(tx.id.isNotBlank()) { "ID transaksi tidak valid." }
        val oldDelta = if (tx.transactionType == TransactionType.INCOME) tx.amount else -tx.amount
        val now = System.currentTimeMillis()

        store.update { current ->
            val updatedWallets = current.wallets.map { w ->
                if (w.id == tx.walletId) {
                    w.copy(balance = w.balance - oldDelta, updatedAtMillis = now)
                } else w
            }
            current.copy(
                wallets = updatedWallets,
                transactions = current.transactions.filterNot { it.id == tx.id }
            )
        }
    }

    suspend fun upsertBudget(
        monthKey: String,
        category: String,
        limitAmount: Long
    ): Result<Unit> = runSafe {
        val cleanCategory = category.trim()
        require(cleanCategory.length in 1..40) { "Kategori anggaran tidak valid." }
        require(limitAmount in 1L..999_999_999_999L) { "Batas anggaran harus lebih dari Rp 0." }
        val budgetId = "${monthKey}_${Formatters.slugifyCategory(cleanCategory)}"
        val now = System.currentTimeMillis()

        store.update { current ->
            val exists = current.budgets.any { it.id == budgetId }
            val updatedBudgets = if (exists) {
                current.budgets.map { b ->
                    if (b.id == budgetId) b.copy(limitAmount = limitAmount, updatedAtMillis = now) else b
                }
            } else {
                current.budgets + MonthlyBudget(
                    id = budgetId,
                    monthKey = monthKey,
                    category = cleanCategory,
                    limitAmount = limitAmount,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
            current.copy(budgets = updatedBudgets)
        }
    }

    suspend fun deleteBudget(budgetId: String): Result<Unit> = runSafe {
        require(budgetId.isNotBlank()) { "ID anggaran tidak valid." }
        store.update { current ->
            current.copy(budgets = current.budgets.filterNot { it.id == budgetId })
        }
    }

    private suspend inline fun runSafe(block: () -> Unit): Result<Unit> {
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

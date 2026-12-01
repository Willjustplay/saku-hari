package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AgendaRepository
import com.example.data.BackupImportMode
import com.example.data.DataBackupManager
import com.example.data.FinanceRepository
import com.example.data.LocalDataStore
import com.example.data.TaskPriority
import com.example.data.TransactionType
import com.example.data.WalletType
import com.example.integration.AgendaLocalMeta
import com.example.integration.AppThemeMode
import com.example.integration.IntegrationPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalDataAndBackupTest {

    private fun tempStoreFile(): File {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return File(context.cacheDir, "test_store_${UUID.randomUUID()}.json")
    }

    @Test
    fun `FinanceRepository persists default wallets and updates balances atomically across transactions`() = runTest {
        val file = tempStoreFile()
        val store = LocalDataStore.createForTest(file)
        val repo = FinanceRepository(store)

        assertTrue(repo.ensureDefaultWalletsIfEmpty().isSuccess)
        val wallets = repo.observeWallets().first()
        assertEquals(3, wallets.size)

        val cash = wallets.first { it.id == "wallet_cash" }
        val bank = wallets.first { it.id == "wallet_bank" }

        // Add income of 500,000 to cash
        assertTrue(
            repo.addTransaction(
                type = TransactionType.INCOME,
                amount = 500_000L,
                category = "Gaji",
                wallet = cash,
                note = "Bonus",
                dateKey = "2026-12-01",
                timeLabel = "09:00"
            ).isSuccess
        )
        assertEquals(500_000L, repo.observeWallets().first().first { it.id == "wallet_cash" }.balance)

        // Update transaction: move to bank and change to expense of 120,000
        val createdTx = repo.observeTransactions().first().first()
        assertTrue(
            repo.updateTransaction(
                oldTx = createdTx,
                newType = TransactionType.EXPENSE,
                newAmount = 120_000L,
                newCategory = "Makanan",
                newWallet = bank,
                newNote = "Makan siang, kopi \"arabika\"",
                newDateKey = "2026-12-01",
                newTimeLabel = "12:30"
            ).isSuccess
        )

        val updatedWallets = repo.observeWallets().first()
        assertEquals(0L, updatedWallets.first { it.id == "wallet_cash" }.balance)
        assertEquals(-120_000L, updatedWallets.first { it.id == "wallet_bank" }.balance)

        // Reload from disk to verify atomic persistence
        val reloaded = LocalDataStore.createForTest(file)
        assertEquals(1, reloaded.currentSnapshot.transactions.size)
        assertEquals(-120_000L, reloaded.currentSnapshot.wallets.first { it.id == "wallet_bank" }.balance)

        // Delete transaction restores bank balance back to 0
        val updatedTx = repo.observeTransactions().first().first()
        assertTrue(repo.deleteTransaction(updatedTx).isSuccess)
        assertEquals(0L, repo.observeWallets().first().first { it.id == "wallet_bank" }.balance)
        file.delete()
    }

    @Test
    fun `DataBackupManager exports and restores JSON backup in REPLACE and MERGE modes`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val srcFile = tempStoreFile()
        val dstFile = tempStoreFile()

        val srcStore = LocalDataStore.createForTest(srcFile)
        val financeRepo = FinanceRepository(srcStore)
        val agendaRepo = AgendaRepository(srcStore)
        val prefs = IntegrationPrefsStore.createForTest(context)

        prefs.setProfileName("Budi")
        prefs.setThemeMode(AppThemeMode.DARK)
        prefs.setHideBalance(true)
        prefs.updateDailyFinanceAlarm(true, 21, 15)

        financeRepo.createWallet("Dompet Utama", WalletType.CASH, 250_000L, "#0F6A53")
        val wallet = financeRepo.observeWallets().first().first()
        financeRepo.addTransaction(
            type = TransactionType.EXPENSE,
            amount = 45_000L,
            category = "Makanan",
            wallet = wallet,
            note = "Nasi goreng",
            dateKey = "2026-12-02",
            timeLabel = "19:00"
        )
        financeRepo.upsertBudget("2026-12", "Makanan", 1_500_000L)
        val taskId = agendaRepo.addTask(
            title = "Bayar Listrik",
            notes = "Token PLN",
            dateKey = "2026-12-05",
            startTime = "08:00",
            endTime = "08:30",
            priority = TaskPriority.HIGH,
            category = "Keuangan"
        ).getOrThrow()

        prefs.saveAgendaMeta(
            AgendaLocalMeta(
                taskId = taskId,
                alarmEnabled = true,
                alarmOffsetMinutes = 15,
                loudAlarm = true,
                cachedTitle = "Bayar Listrik",
                cachedDateKey = "2026-12-05",
                cachedStartTime = "08:00"
            )
        )

        // Export JSON
        val exportedJson = DataBackupManager.buildBackupJson(srcStore.currentSnapshot, prefs)
        val parsed = DataBackupManager.parseBackupJson(exportedJson).getOrThrow()
        assertEquals("Budi", parsed.profileName)
        assertEquals(1, parsed.snapshot.wallets.size)
        assertEquals(1, parsed.snapshot.transactions.size)
        assertEquals(1, parsed.snapshot.budgets.size)
        assertEquals(1, parsed.snapshot.tasks.size)
        assertEquals(AppThemeMode.DARK, parsed.appearance?.themeMode)
        assertTrue(parsed.agendaMeta[taskId]?.alarmEnabled == true)

        // Prepare destination store with different pre-existing item
        val dstStore = LocalDataStore.createForTest(dstFile)
        val dstFinance = FinanceRepository(dstStore)
        dstFinance.createWallet("Dompet Lama", WalletType.BANK, 100_000L, "#1E5F74")

        // MERGE keeps existing + adds imported
        val mergeSummary = DataBackupManager.applyBackup(
            context = context,
            payload = parsed,
            mode = BackupImportMode.MERGE,
            localStore = dstStore,
            prefsStore = prefs
        )
        assertEquals(2, mergeSummary.walletsCount)
        assertEquals(1, mergeSummary.transactionsCount)
        assertEquals(1, mergeSummary.budgetsCount)
        assertEquals(1, mergeSummary.tasksCount)

        // REPLACE overwrites with backup contents cleanly
        val replaceSummary = DataBackupManager.applyBackup(
            context = context,
            payload = parsed,
            mode = BackupImportMode.REPLACE,
            localStore = dstStore,
            prefsStore = prefs
        )
        assertEquals(1, replaceSummary.walletsCount)
        assertEquals("Dompet Utama", dstStore.currentSnapshot.wallets.first().name)
        assertEquals(205_000L, dstStore.currentSnapshot.wallets.first().balance)

        srcFile.delete()
        dstFile.delete()
    }

    @Test
    fun `parseBackupJson rejects invalid or foreign JSON cleanly`() {
        assertTrue(DataBackupManager.parseBackupJson("").isFailure)
        assertTrue(DataBackupManager.parseBackupJson("{not-json").isFailure)
        assertTrue(DataBackupManager.parseBackupJson("""{"hello":"world"}""").isFailure)
        assertTrue(DataBackupManager.parseBackupJson("""{"app":"OtherApp","data":{}}""").isFailure)
    }

    @Test
    fun `buildTransactionsCsv escapes commas quotes and includes signed amounts`() = runTest {
        val file = tempStoreFile()
        val store = LocalDataStore.createForTest(file)
        val repo = FinanceRepository(store)
        repo.createWallet("Tunai", WalletType.CASH, 0L, "#0F6A53")
        val wallet = repo.observeWallets().first().first()
        repo.addTransaction(
            type = TransactionType.EXPENSE,
            amount = 35_000L,
            category = "Makanan",
            wallet = wallet,
            note = "Kopi, roti \"keju\"",
            dateKey = "2026-12-01",
            timeLabel = "10:00"
        )
        repo.addTransaction(
            type = TransactionType.INCOME,
            amount = 1_000_000L,
            category = "Gaji",
            wallet = wallet,
            note = "Transfer",
            dateKey = "2026-12-02",
            timeLabel = "08:00"
        )

        val csv = DataBackupManager.buildTransactionsCsv(store.currentSnapshot.transactions)
        assertTrue(csv.startsWith("\uFEFFTanggal,Waktu,Jenis,Kategori,Nominal,Dompet,Catatan\n"))
        assertTrue(csv.contains("2026-12-02,08:00,Pemasukan,Gaji,1000000,Tunai,Transfer"))
        assertTrue(csv.contains("2026-12-01,10:00,Pengeluaran,Makanan,-35000,Tunai,\"Kopi, roti \"\"keju\"\"\""))
        assertFalse(csv.contains("null"))
        file.delete()
    }
}

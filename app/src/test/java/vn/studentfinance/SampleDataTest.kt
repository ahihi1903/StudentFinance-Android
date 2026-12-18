package vn.studentfinance

import androidx.room.Room
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import vn.studentfinance.data.local.FinanceDatabase
import vn.studentfinance.data.local.SampleData
import vn.studentfinance.data.repository.FinanceRepository
import vn.studentfinance.data.repository.RecordType
import vn.studentfinance.ui.monthlySummary
import java.util.Calendar
import java.util.GregorianCalendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SampleDataTest {
    @Test fun seedsFifteenEntriesAcrossYearsAndPreservesEdits() {
        fun open() = Room.databaseBuilder(RuntimeEnvironment.getApplication(), FinanceDatabase::class.java, "demo-check.db")
            .addCallback(FinanceDatabase.SEED)
            .addCallback(SampleData(GregorianCalendar(2027, Calendar.JANUARY, 1)))
            .allowMainThreadQueries().build()
        var db = open()
        try {
            val repo = FinanceRepository(db)
            val ledger = repo.read()
            assertEquals(15, ledger.entries.size)
            assertTrue(ledger.entries.all { it.day <= 20270101 })
            val month = monthlySummary(ledger, 202701)
            assertEquals(14, month.entries.size)
            assertEquals(2_100_000.toBigInteger(), month.income)
            assertEquals(1_120_000.toBigInteger(), month.spent)
            val report = repo.report("demo-study", 202701)
            assertEquals(listOf(1_700_000L, 700_000L, 305_000L, 2_095_000L), report.totals.map { it.second.toLong() })
            assertEquals((-85_000).toBigInteger(), month.budgets.single { it.category == "Học tập" }.remaining)
            repo.delete(RecordType.ENTRY, "demo-books")
        } finally { db.close() }
        db = open()
        try { assertEquals(14, FinanceRepository(db).read().entries.size) } finally { db.close() }
    }

    @Test fun existingLedgerCanLoadLinkedSamplesWithoutReplacingRecordsOrDuplicatingThem() {
        val today = GregorianCalendar(2026, Calendar.DECEMBER, 9)
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, FinanceDatabase::class.java)
            .addCallback(FinanceDatabase.SEED).allowMainThreadQueries().build()
        try {
            val repo = FinanceRepository(db)
            db.dao().insert(FinanceDatabase.Category("existing-tutoring", "Dạy kèm", true))
            repo.saveEntry(FinanceDatabase.Transaction("existing", "food", "PERSONAL", null, 20261209,
                25_000, "Ăn trưa"), false)
            repo.saveBudget(FinanceDatabase.Budget("existing-budget", 202612, "food", 250_000), false)
            assertFalse(repo.read().hasSamples)

            repo.loadSamples(today)
            repo.loadSamples(today)
            val ledger = repo.read()
            assertTrue(ledger.hasSamples)
            assertEquals(16, ledger.entries.size)
            assertEquals("Ăn trưa", ledger.entries.single { it.id == "existing" }.note)
            assertEquals("existing-tutoring", ledger.entries.single { it.id == "demo-tutor" }.categoryId)
            assertEquals(250_000L, ledger.budgets.single { it.categoryId == "food" }.limit)
            assertEquals("Vay học tập (mẫu)", ledger.loans.single().name)
            assertEquals(2, ledger.draws.size)

            val dashboard = monthlySummary(ledger, 202612)
            assertEquals(2_095_000.toBigInteger(), dashboard.capital)
            assertEquals(1_145_000.toBigInteger(), dashboard.spent)
            assertEquals(160_000.toBigInteger(), dashboard.budgets.single { it.category == "Ăn uống" }.spent)
            val report = repo.report("demo-study", 202612)
            assertEquals(listOf(1_700_000L, 700_000L, 305_000L, 2_095_000L), report.totals.map { it.second.toLong() })
            assertEquals("Nguyễn Minh Anh (mẫu)", report.author)
            assertEquals(1, ledger.entries.single { it.id == "demo-books" }.receipts.size)
        } finally {
            db.close()
        }
    }
}

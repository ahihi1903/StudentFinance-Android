package vn.studentfinance.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.Calendar

internal class SampleData(private val today: Calendar = Calendar.getInstance()) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) = insert(db)

    fun insert(db: SupportSQLiteDatabase) {
        fun monthOf(c: Calendar) = c.get(Calendar.YEAR) * 100 + c.get(Calendar.MONTH) + 1
        val month = monthOf(today)
        val previous = (today.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -1)
        }
        val previousMonth = monthOf(previous)
        fun day(n: Int) = month * 100 + minOf(n, today.get(Calendar.DAY_OF_MONTH))
        fun insert(sql: String, vararg args: Any?) = db.execSQL(sql, args)

        insert("INSERT INTO loans(id,name,limitVnd) VALUES (?,?,?)", "demo-study", "Vay học tập (mẫu)", 5_000_000)
        insert("INSERT OR IGNORE INTO categories(id,name,income) VALUES (?,?,?)", "demo-tutoring", "Dạy kèm", 1)
        val tutoringCategory = db.query("SELECT id FROM categories WHERE income=1 AND name='Dạy kèm'").use {
            check(it.moveToFirst())
            it.getString(0)
        }
        insert("INSERT INTO report_headers(loanId,author,lender,studentId,school,contractNo) VALUES (?,?,?,?,?,?)",
            "demo-study", "Nguyễn Minh Anh (mẫu)", "Quỹ hỗ trợ sinh viên (mẫu)",
            "SV2026001", "Đại học Công nghệ", "HDV-2026-01")
        val drawSql = "INSERT INTO disbursements(id,loanId,name,day,amount) VALUES (?,'demo-study',?,?,?)"
        insert(drawSql, "demo-first", "Đợt nhập học", previousMonth * 100 + 5, 2_000_000)
        insert(drawSql, "demo-second", "Đợt bổ sung", day(1), 700_000)

        fun entry(id: String, date: Int, category: String, amount: Long, note: String, draw: String? = null) {
            insert("INSERT INTO transactions(id,categoryId,source,disbursementId,day,amount,note) VALUES (?,?,?,?,?,?,?)",
                id, category, if (draw == null) "PERSONAL" else "LOAN", draw, date, amount, "Mẫu · $note")
        }
        entry("demo-fee", previousMonth * 100 + 9, "study", 300_000, "Lệ phí nhập học", "demo-first")
        entry("demo-income", day(1), "allowance", 1_500_000, "Gia đình gửi tiền sinh hoạt")
        entry("demo-books", day(3), "study", 120_000, "Mua giáo trình học kỳ mới", "demo-second")
        entry("demo-print", day(4), "study", 80_000, "In tài liệu ôn thi")
        entry("demo-lunch", day(5), "food", 45_000, "Ăn trưa tại căng tin")
        entry("demo-dinner", day(6), "food", 65_000, "Ăn tối sau buổi học nhóm")
        entry("demo-bus", day(7), "travel", 100_000, "Nạp thẻ xe buýt")
        entry("demo-tutor", day(8), tutoringCategory, 600_000, "Tiền dạy kèm cuối tuần")
        entry("demo-dorm", day(9), "living", 350_000, "Phí ký túc xá")
        entry("demo-electricity", day(10), "living", 90_000, "Chia tiền điện phòng")
        entry("demo-wifi", day(11), "living", 50_000, "Góp tiền Internet")
        entry("demo-parking", day(12), "travel", 10_000, "Gửi xe tại thư viện")
        entry("demo-snack", day(13), "food", 25_000, "Bữa phụ trước giờ thực hành")
        entry("demo-stationery", day(14), "study", 35_000, "Vở và dụng cụ vẽ", "demo-second")
        entry("demo-lab", day(15), "study", 150_000, "Vật tư thực hành", "demo-first")
        insert("INSERT INTO receipts(id,transactionId,uri,displayName,mimeType) VALUES (?,?,?,?,?)",
            "demo-receipt", "demo-books", "file:///android_asset/phieu-giao-trinh.svg", "Phiếu mua giáo trình.svg", "image/svg+xml")
        val budgetSql = "INSERT OR IGNORE INTO budgets(id,month,categoryId,limitVnd) VALUES (?,?,?,?)"
        insert(budgetSql, "demo-budget-study", month, "study", 300_000)
        insert(budgetSql, "demo-budget-food", month, "food", 100_000)
        insert(budgetSql, "demo-budget-travel", month, "travel", 150_000)
    }

    companion object {
        fun isLoaded(db: SupportSQLiteDatabase): Boolean = db.query(
            "SELECT EXISTS(SELECT 1 FROM loans WHERE id='demo-study') OR " +
                "EXISTS(SELECT 1 FROM categories WHERE id='demo-tutoring') OR " +
                "EXISTS(SELECT 1 FROM transactions WHERE id GLOB 'demo-*') OR " +
                "EXISTS(SELECT 1 FROM budgets WHERE id GLOB 'demo-budget-*')"
        ).use { it.moveToFirst() && it.getInt(0) != 0 }
    }
}

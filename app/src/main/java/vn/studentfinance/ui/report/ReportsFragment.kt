package vn.studentfinance.ui.report

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import vn.studentfinance.R
import vn.studentfinance.data.repository.ReceiptStorage
import vn.studentfinance.report.*
import vn.studentfinance.ui.*
import java.io.File
import java.io.IOException

class ReportsFragment : FinanceFragment(R.layout.fragment_reports) {
    private var selected: String? = null
    private var loaded: MonthlyReport? = null
    private var readJob: Job? = null
    private var headerLoan: String? = null
    private var staged: String? = null
    private var preparing = false
    private val pdf = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf"), ::finishExport)
    private val csv = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), ::finishExport)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selected = savedInstanceState?.getString("loan")
        headerLoan = savedInstanceState?.getString("headerLoan")
        staged = savedInstanceState?.getString("staged")
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("loan", selected)
        outState.putString("headerLoan", headerLoan)
        outState.putString("staged", staged)
    }

    override fun render(view: View, data: ScreenData) {
        view.label(R.id.disclosure, DECLARATION)
        val loans = data.ledger.loans
        val selector = view.findViewById<Spinner>(R.id.selector)
        selector.onItemSelectedListener = null
        selector.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, loans.map { it.name })
        selector.isEnabled = loans.isNotEmpty()
        val pos = loans.indexOfFirst { it.id == selected }.coerceAtLeast(0)
        selector.setSelection(pos)
        load(view, loans.getOrNull(pos)?.id)
        selector.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, item: View?, pos: Int, id: Long) {
                val key = loans.getOrNull(pos)?.id
                if (key != selected) load(view, key)
            }
        }
        view.findViewById<View>(R.id.exportPdf).setOnClickListener { prepare(view, ReportFormat.PDF, share = false) }
        view.findViewById<View>(R.id.exportCsv).setOnClickListener { prepare(view, ReportFormat.CSV, share = false) }
        view.findViewById<View>(R.id.sharePdf).setOnClickListener { prepare(view, ReportFormat.PDF, share = true) }
    }

    private fun buttons() {
        val enabled = loaded != null && staged == null && !preparing
        view?.findViewById<View>(R.id.exportPdf)?.isEnabled = enabled
        view?.findViewById<View>(R.id.exportCsv)?.isEnabled = enabled
        view?.findViewById<View>(R.id.sharePdf)?.isEnabled = enabled
    }

    private fun setHeaderFields(view: View, author: String, studentId: String, school: String, lender: String, contractNo: String) {
        view.findViewById<EditText>(R.id.author).setText(author)
        view.findViewById<EditText>(R.id.studentId).setText(studentId)
        view.findViewById<EditText>(R.id.school).setText(school)
        view.findViewById<EditText>(R.id.lender).setText(lender)
        view.findViewById<EditText>(R.id.contractNo).setText(contractNo)
    }

    private fun load(view: View, id: String?) {
        readJob?.cancel()
        selected = id
        loaded = null
        buttons()
        val summary = view.findViewById<LinearLayout>(R.id.summary)
        val rows = view.findViewById<LinearLayout>(R.id.rows)
        val audit = view.findViewById<TextView>(R.id.receiptAudit)
        summary.removeAllViews()
        rows.removeAllViews()
        audit.show(false)
        if (id != headerLoan) {
            headerLoan = null
            setHeaderFields(view, "", "", "", "", "")
        }
        empty(view, true, if (id == null) R.string.empty_reports else R.string.loading)
        if (id == null) return
        val month = model.month
        readJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val report = model.report(id, month)
                if (headerLoan != id) {
                    setHeaderFields(view, report.author, report.studentId, report.school, report.lender, report.contractNo)
                    headerLoan = id
                }
                report.totals.forEach { (label, value) -> record(summary, label, "", money(value)) }
                val expenseCount = report.lines.count { it.expense }
                if (expenseCount > 0) {
                    val missing = report.missingReceiptCount
                    audit.show(true)
                    if (missing > 0) {
                        audit.text = getString(R.string.missing_receipts_warning, missing)
                        audit.setTextColor(requireContext().getColor(R.color.red))
                    } else {
                        audit.text = getString(R.string.all_receipts_complete)
                        audit.setTextColor(requireContext().getColor(R.color.teal))
                    }
                }
                val codes = report.receiptCodes
                report.lines.forEach { line ->
                    val receiptText = if (!line.expense) "" else {
                        val items = if (line.attachments.isNotEmpty()) {
                            line.attachments.map { att ->
                                val code = codes[att.id]
                                if (code != null) "[$code] ${att.displayName}" else att.displayName
                            }
                        } else line.receipts
                        "\nChứng từ: " + items.ifEmpty { listOf("Chưa đính kèm") }.joinToString(", ")
                    }
                    val detail = listOf(line.draw, line.category, line.note).filter(String::isNotBlank).joinToString(" · ") + receiptText
                    record(rows, line.date + " · " + line.kind, detail, money(line.amount))
                }
                empty(view, report.lines.isEmpty(), R.string.report_empty)
                loaded = report
                buttons()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                empty(view, true, R.string.error)
                view.findViewById<View>(R.id.retry).show(true)
            }
        }
    }

    private fun prepare(view: View, format: ReportFormat, share: Boolean) {
        val report = loaded ?: return
        val person = view.findViewById<EditText>(R.id.author)
        val org = view.findViewById<EditText>(R.id.lender)
        for (field in listOf(person, org)) {
            if (field.text.isBlank()) {
                field.error = getString(R.string.required)
                field.requestFocus()
                return
            }
        }
        val studentIdText = view.findViewById<EditText>(R.id.studentId).text.toString().trim()
        val schoolText = view.findViewById<EditText>(R.id.school).text.toString().trim()
        val contractText = view.findViewById<EditText>(R.id.contractNo).text.toString().trim()
        val snapshot = report.copy(
            author = person.text.toString().trim(),
            lender = org.text.toString().trim(),
            studentId = studentIdText,
            school = schoolText,
            contractNo = contractText
        )
        val appContext = requireContext().applicationContext
        val cache = requireContext().cacheDir
        preparing = true
        buttons()
        viewLifecycleOwner.lifecycleScope.launch {
            var file: File? = null
            try {
                model.saveReportHeader(
                    snapshot.loanId, snapshot.author, snapshot.lender,
                    snapshot.studentId, snapshot.school, snapshot.contractNo
                )
                val loader: ((ReportReceipt) -> android.graphics.Bitmap?)? =
                    if (format == ReportFormat.PDF) { att -> ReceiptStorage.decodeBitmap(appContext, att.uri, 1200) }
                    else null
                if (share) {
                    val sharedFile = withContext(Dispatchers.IO) {
                        val target = File(ReceiptStorage.reportsDir(appContext), "StudentFinance-${snapshot.month}.pdf")
                        target.outputStream().use { ReportWriter.write(snapshot, ReportFormat.PDF, it, loader) }
                        target
                    }
                    val shareUri = FileProvider.getUriForFile(appContext, ReceiptStorage.authority(appContext), sharedFile)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        putExtra(Intent.EXTRA_SUBJECT, "Giải trình vốn vay tháng ${snapshot.period} - ${snapshot.author}")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, getString(R.string.share_chooser)))
                } else {
                    withContext(Dispatchers.IO) {
                        val temp = File.createTempFile("monthly-", "." + format.extension, cache)
                        file = temp
                        temp.outputStream().use { ReportWriter.write(snapshot, format, it, loader) }
                    }
                    staged = file!!.name
                    (if (format == ReportFormat.PDF) pdf else csv).launch("StudentFinance-" + snapshot.month + "." + format.extension)
                    file = null
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                staged = null
                Toast.makeText(requireContext(), R.string.export_failed, Toast.LENGTH_LONG).show()
            } finally {
                file?.delete()
                preparing = false
                buttons()
            }
        }
    }

    private fun finishExport(uri: Uri?) {
        val context = requireContext().applicationContext
        val name = staged ?: return
        val file = File(context.cacheDir, name)
        staged = null
        buttons()
        model.viewModelScope.launch {
            try {
                if (uri != null) {
                    withContext(Dispatchers.IO) {
                        file.inputStream().use { input ->
                            val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException()
                            stream.use { input.copyTo(it) }
                        }
                    }
                    Toast.makeText(context, R.string.export_saved, Toast.LENGTH_SHORT).show()
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show() }
            finally { file.delete() }
        }
    }
}

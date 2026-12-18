package vn.studentfinance.ui

import android.app.DatePickerDialog
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.studentfinance.R
import vn.studentfinance.data.local.FinanceDatabase as Db
import vn.studentfinance.data.repository.*
import java.io.File
import java.util.Calendar
import java.util.UUID

private data class Choice(val key: String, val label: String) {
    override fun toString() = label
}

class EditorDialog : DialogFragment() {
    private val model get() = ViewModelProvider(requireActivity())[FinanceViewModel::class.java]
    private val args get() = requireArguments()
    private val type get() = RecordType.valueOf(args.getString("type")!!)
    private val id get() = args.getString("id")!!
    private val token get() = args.getString("token")!!
    private val edit get() = args.getBoolean("edit")
    private val deleting get() = args.getBoolean("delete")
    private lateinit var form: View
    private lateinit var save: View
    private var draft: Bundle? = null
    private var day = Calendar.getInstance().dayKey()
    private var initialized = false
    private val pendingReceipts = mutableListOf<Db.Receipt>()
    private val removedReceiptIds = mutableSetOf<String>()
    private var pendingCameraPath: String? = null
    private var readingReceipt = false
    private var savedReceipts = emptyList<Db.Receipt>()
    private var committed = false

    private val chooseReceipt = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        readingReceipt = true
        updateSaveEnabled()
        val appContext = requireContext().applicationContext
        val entryId = id
        lifecycleScope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching { ReceiptStorage.importDocument(appContext, uri, entryId) }.getOrNull()
            }
            readingReceipt = false
            updateSaveEnabled()
            if (imported == null) {
                Toast.makeText(requireContext(), R.string.receipt_error, Toast.LENGTH_LONG).show()
            } else {
                pendingReceipts.add(imported)
                renderReceipts()
            }
        }
    }

    private val captureReceipt = registerForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
        val path = pendingCameraPath
        pendingCameraPath = null
        if (path == null) return@registerForActivityResult
        val file = File(path)
        if (captured && file.exists() && file.length() > 0L) {
            pendingReceipts.add(ReceiptStorage.buildCameraReceipt(file, id))
            renderReceipts()
        } else {
            file.delete()
        }
    }

    private fun updateSaveEnabled() {
        if (!::save.isInitialized) return
        save.isEnabled = model.state.value is LoadState.Ready && !readingReceipt && !model.pending(token)
    }

    private fun renderReceipts() {
        if (!::form.isInitialized || type != RecordType.ENTRY) return
        val list = form.findViewById<LinearLayout>(R.id.receiptList)
        val emptyView = form.findViewById<View>(R.id.receiptEmpty)
        list.removeAllViews()
        val activeSaved = savedReceipts.filterNot { it.id in removedReceiptIds }
        val all = activeSaved.map { it to false } + pendingReceipts.map { it to true }
        emptyView.show(all.isEmpty())
        all.forEach { (receipt, isPending) ->
            val row = layoutInflater.inflate(R.layout.item_receipt, list, false)
            row.label(R.id.receiptName, receipt.displayName)
            row.findViewById<View>(R.id.viewReceipt).setOnClickListener { previewReceipt(receipt) }
            row.findViewById<View>(R.id.removeReceipt).setOnClickListener {
                if (isPending) {
                    pendingReceipts.removeAll { it.id == receipt.id }
                    ReceiptStorage.deleteIfOwned(requireContext().applicationContext, receipt.uri)
                } else {
                    removedReceiptIds.add(receipt.id)
                }
                renderReceipts()
            }
            list.addView(row)
        }
    }

    private fun previewReceipt(receipt: Db.Receipt) {
        val ctx = requireContext()
        val isSvg = receipt.mimeType.contains("svg", ignoreCase = true) ||
            receipt.displayName.endsWith(".svg", ignoreCase = true)
        if (isSvg) {
            lifecycleScope.launch {
                val svg = withContext(Dispatchers.IO) {
                    ReceiptStorage.readText(ctx.applicationContext, receipt.uri)
                }
                if (!isAdded) return@launch
                if (svg == null) {
                    Toast.makeText(ctx, R.string.receipt_open_error, Toast.LENGTH_LONG).show()
                    return@launch
                }
                val web = android.webkit.WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    loadDataWithBaseURL(null, "<html><body style='margin:0;padding:12px;'>$svg</body></html>", "text/html", "utf-8", null)
                }
                MaterialAlertDialogBuilder(ctx)
                    .setTitle(receipt.displayName)
                    .setView(web)
                    .setPositiveButton(R.string.close, null)
                    .show()
            }
            return
        }
        val isBitmapImage = ReceiptStorage.isBitmapReceipt(receipt.displayName, receipt.mimeType)
        if (isBitmapImage) {
            lifecycleScope.launch {
                val bitmap = withContext(Dispatchers.IO) {
                    ReceiptStorage.decodeBitmap(ctx.applicationContext, receipt.uri, 1280)
                }
                if (!isAdded) {
                    bitmap?.recycle()
                    return@launch
                }
                if (bitmap == null) {
                    val msg = if (receipt.uri.startsWith("content://")) R.string.receipt_expired_error else R.string.receipt_open_error
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                    return@launch
                }
                val imageView = ImageView(ctx).apply {
                    setImageBitmap(bitmap)
                    adjustViewBounds = true
                    val pad = (16 * resources.displayMetrics.density).toInt()
                    setPadding(pad, pad, pad, pad)
                }
                MaterialAlertDialogBuilder(ctx)
                    .setTitle(receipt.displayName)
                    .setView(imageView)
                    .setPositiveButton(R.string.close, null)
                    .setOnDismissListener { bitmap.recycle() }
                    .show()
            }
            return
        }
        val uri = ReceiptStorage.shareableUri(ctx, receipt.uri)
        if (uri == null) {
            Toast.makeText(ctx, R.string.receipt_open_error, Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, receipt.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            val msg = if (receipt.uri.startsWith("content://")) R.string.receipt_expired_error else R.string.receipt_open_error
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
        }
    }

    private fun launchCamera() {
        val ctx = requireContext()
        val (file, uri) = runCatching { ReceiptStorage.createCameraTarget(ctx) }.getOrNull() ?: run {
            Toast.makeText(ctx, R.string.camera_unavailable, Toast.LENGTH_LONG).show()
            return
        }
        pendingCameraPath = file.absolutePath
        try {
            captureReceipt.launch(uri)
        } catch (_: ActivityNotFoundException) {
            pendingCameraPath = null
            file.delete()
            Toast.makeText(ctx, R.string.camera_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        draft = savedInstanceState
        pendingReceipts.clear()
        removedReceiptIds.clear()
        pendingCameraPath = savedInstanceState?.getString("cameraPath")
        savedInstanceState?.getStringArrayList("removedReceipts")?.let(removedReceiptIds::addAll)
        val pendingCount = savedInstanceState?.getInt("pendingCount", 0) ?: 0
        for (i in 0 until pendingCount) {
            savedInstanceState?.getStringArray("pending_$i")?.let {
                pendingReceipts.add(Db.Receipt(it[0], id, it[1], it[2], it[3]))
            }
        }
        initialized = false
        committed = false
        if (deleting) return MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (type == RecordType.ENTRY) R.string.confirm else R.string.confirm_record)
            .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.delete, null).create()
        val editor = layoutInflater.inflate(R.layout.dialog_editor, null)
        form = layoutInflater.inflate(if (type == RecordType.ENTRY) R.layout.form_transaction else R.layout.form_loan,
            editor.findViewById<FrameLayout>(R.id.fields), true)
        val title = when (type) {
            RecordType.ENTRY -> if (edit) R.string.edit_entry else R.string.new_entry
            RecordType.LOAN -> if (edit) R.string.edit_loan else R.string.new_loan
            RecordType.DRAW -> if (edit) R.string.edit_draw else R.string.new_draw
            RecordType.BUDGET -> if (edit) R.string.edit_budget else R.string.new_budget
        }
        editor.label(R.id.editorTitle, getString(title))
        editor.findViewById<View>(android.R.id.button2).setOnClickListener { dismiss() }
        save = editor.findViewById(android.R.id.button1)
        save.isEnabled = false
        return Dialog(requireContext(), R.style.Theme_StudentFinance).apply {
            setContentView(editor)
            window?.let {
                WindowCompat.setDecorFitsSystemWindows(it, false)
                it.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
            ViewCompat.setOnApplyWindowInsetsListener(editor) { root, insets ->
                val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
                    or WindowInsetsCompat.Type.displayCutout())
                root.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                WindowInsetsCompat.CONSUMED
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (deleting) {
            save = (requireDialog() as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE)
            val recordType = type
            val recordId = id
            val receiptsToClean = (model.state.value as? LoadState.Ready)
                ?.ledger?.entries?.find { it.id == recordId }?.receipts.orEmpty()
            save.setOnClickListener {
                savedReceipts = receiptsToClean
                submit { delete(recordType, recordId) }
            }
        }
        model.result.removeObservers(this)
        model.result.observe(this) { result ->
            if (result.token != token) return@observe
            if (result.error == null) {
                committed = true
                val appContext = requireContext().applicationContext
                if (deleting && type == RecordType.ENTRY) {
                    savedReceipts.forEach { ReceiptStorage.deleteIfOwned(appContext, it.uri) }
                } else if (!deleting && type == RecordType.ENTRY) {
                    savedReceipts.filter { it.id in removedReceiptIds }
                        .forEach { ReceiptStorage.deleteIfOwned(appContext, it.uri) }
                }
                dismissAllowingStateLoss()
            } else {
                save.isEnabled = true
                Toast.makeText(requireContext(), result.error, Toast.LENGTH_LONG).show()
            }
        }
        model.state.removeObservers(this)
        model.state.observe(this) { state ->
            if (!deleting && !initialized && state is LoadState.Ready) {
                bind(state.ledger)
                initialized = true
            }
            updateSaveEnabled()
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (!committed && !deleting && !requireActivity().isChangingConfigurations) {
            val appContext = requireContext().applicationContext
            pendingReceipts.forEach { ReceiptStorage.deleteIfOwned(appContext, it.uri) }
            pendingCameraPath?.let { File(it).delete() }
        }
    }

    private fun bind(ledger: Ledger) {
        val loan = ledger.loans.find { it.id == id }
        val draw = ledger.draws.find { it.id == id }
        val entry = ledger.entries.find { it.id == id }
        val budget = ledger.budgets.find { it.id == id }
        val amount = entry?.amount ?: loan?.limit ?: draw?.amount ?: budget?.limit
        field(R.id.amount).setText(draft?.getString("amount") ?: amount?.toString().orEmpty())
        day = draft?.getInt("day") ?: entry?.day ?: draw?.day ?: if (type == RecordType.BUDGET)
            (budget?.month ?: args.getInt("month")) * 100 + 1 else day
        if (type == RecordType.ENTRY || type == RecordType.BUDGET) {
            field(R.id.customCategory).setText(draft?.getString("customCategory").orEmpty())
        }

        if (type == RecordType.ENTRY) {
            savedReceipts = entry?.receipts.orEmpty()
            renderReceipts()
            form.findViewById<View>(R.id.chooseReceipt).setOnClickListener {
                chooseReceipt.launch(arrayOf("image/*", "application/pdf"))
            }
            form.findViewById<View>(R.id.captureReceipt).setOnClickListener { launchCamera() }
            field(R.id.note).setText(draft?.getString("note") ?: entry?.note.orEmpty())
            val kind = spinner(R.id.kind)
            bindOptions(kind, listOf(Choice("expense", getString(R.string.expense_kind)),
                Choice("income", getString(R.string.income_kind))), draft?.getString("kind") ?: if (entry?.income == true) "income" else "expense")
            var lastKind = key(R.id.kind)
            fun choices(income: Boolean, category: String?, source: String?) {
                categories(ledger, income, category)
                val options = mutableListOf<Choice>()
                if (!income) options.add(Choice("", getString(R.string.choose_source)))
                options.add(Choice(PERSONAL, getString(R.string.individual)))
                if (!income) ledger.draws.forEach { d ->
                    val parent = ledger.loans.first { it.id == d.loanId }
                    options.add(Choice(d.id, getString(R.string.row_detail, parent.name, d.name)))
                }
                bindOptions(spinner(R.id.source), options, source)
            }
            choices(lastKind == "income", draft?.getString("category") ?: entry?.categoryId,
                draft?.getString("source") ?: entry?.let { it.sourceId ?: PERSONAL })
            kind.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, item: View?, pos: Int, rowId: Long) {
                    val selected = key(R.id.kind)
                    if (selected != lastKind) {
                        lastKind = selected
                        field(R.id.customCategory).text.clear()
                        choices(selected == "income", null, null)
                    }
                }
            }
        } else {
            val nameField = form.findViewById<TextInputLayout>(R.id.nameField)
            nameField.show(type != RecordType.BUDGET)
            nameField.hint = getString(if (type == RecordType.DRAW) R.string.draw_name else R.string.loan_name)
            field(R.id.name).setText(draft?.getString("name") ?: loan?.name ?: draw?.name.orEmpty())
            if (type == RecordType.DRAW) form.findViewById<TextInputLayout>(R.id.amountField).hint = getString(R.string.amount)
            if (type == RecordType.BUDGET) {
                spinner(R.id.category).show(true)
                categories(ledger, false, draft?.getString("category") ?: budget?.categoryId)
            }
        }
        if (type != RecordType.LOAN) {
            val date = form.findViewById<Button>(R.id.date)
            fun label() { date.text = if (type == RecordType.BUDGET) getString(R.string.month, dayLabel(day).substring(3)) else dayLabel(day) }
            date.show(true)
            label()
            date.setOnClickListener {
                DatePickerDialog(requireContext(), { _, y, m, d -> day = y * 10000 + (m + 1) * 100 + d; label() },
                    day / 10000, day / 100 % 100 - 1, day % 100).show()
            }
        }
        save.setOnClickListener { saveForm(draw?.loanId ?: args.getString("parent")) }
    }

    private fun saveForm(parentId: String?) {
        val amount = field(R.id.amount).text.toString().trim().toLongOrNull()
        if (amount == null || amount <= 0) {
            field(R.id.amount).error = getString(R.string.positive)
            field(R.id.amount).requestFocus()
            return
        }
        val rowId = id
        val editing = edit
        val whenDay = day
        val usesCategory = type == RecordType.ENTRY || type == RecordType.BUDGET
        val categoryId = if (usesCategory) key(R.id.category) else ""
        val customCategory = if (isOtherCategory(categoryId)) {
            val input = field(R.id.customCategory)
            val name = input.text.toString().trim()
            val placeholder = spinner(R.id.category).selectedItem.toString()
            val layout = form.findViewById<TextInputLayout>(R.id.customCategoryField)
            if (name.isBlank() || name.equals(placeholder, ignoreCase = true)) {
                layout.error = getString(R.string.custom_category_required)
                input.requestFocus()
                return
            }
            layout.error = null
            name
        } else null
        when (type) {
            RecordType.ENTRY -> {
                val source = key(R.id.source)
                if (source.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.choose_source, Toast.LENGTH_SHORT).show()
                    return
                }
                val row = Db.Transaction(rowId, categoryId, if (source == PERSONAL) Funding.PERSONAL.name else Funding.LOAN.name,
                    source.takeUnless { it == PERSONAL }, whenDay, amount, field(R.id.note).text.toString().trim())
                val receipts = pendingReceipts.toList()
                val removed = removedReceiptIds.toList()
                submit { saveEntry(row, editing, receipts, removed, customCategory) }
            }
            RecordType.BUDGET -> {
                val row = Db.Budget(rowId, whenDay / 100, categoryId, amount)
                submit { saveBudget(row, editing, customCategory) }
            }
            else -> {
                val name = field(R.id.name).text.toString().trim()
                if (name.isBlank()) { field(R.id.name).error = getString(R.string.required); return }
                if (type == RecordType.LOAN) submit { saveLoan(Db.Loan(rowId, name, amount), editing) }
                else submit { saveDraw(Db.Disbursement(rowId, parentId.orEmpty(), name, whenDay, amount), editing) }
            }
        }
    }

    private fun submit(change: FinanceRepository.() -> Unit) {
        save.isEnabled = false
        model.submit(token, change)
    }
    private fun field(id: Int) = form.findViewById<EditText>(id)
    private fun spinner(id: Int) = form.findViewById<Spinner>(id)
    private fun key(id: Int) = (spinner(id).selectedItem as? Choice)?.key.orEmpty()
    private fun categories(ledger: Ledger, income: Boolean, selected: String?) {
        val category = spinner(R.id.category)
        val field = form.findViewById<TextInputLayout>(R.id.customCategoryField)
        val options = ledger.categories.filter { it.income == income }
            .sortedBy { isOtherCategory(it.id) }
            .map { Choice(it.id, it.name) }
        bindOptions(category, options, selected)
        fun updateField() {
            val show = isOtherCategory(key(R.id.category))
            field.show(show)
            if (!show) field.error = null
        }
        updateField()
        category.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = updateField()
            override fun onItemSelected(parent: AdapterView<*>?, item: View?, pos: Int, rowId: Long) = updateField()
        }
    }

    private fun bindOptions(spinner: Spinner, options: List<Choice>, selected: String?) {
        spinner.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, options)
        spinner.setSelection(options.indexOfFirst { it.key == selected }.coerceAtLeast(0))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (deleting || !initialized) return
        outState.putString("amount", field(R.id.amount).text.toString())
        outState.putInt("day", day)
        if (type != RecordType.ENTRY) outState.putString("name", field(R.id.name).text.toString())
        if (type == RecordType.BUDGET || type == RecordType.ENTRY) {
            outState.putString("category", key(R.id.category))
            outState.putString("customCategory", field(R.id.customCategory).text.toString())
        }
        if (type == RecordType.ENTRY) {
            outState.putInt("pendingCount", pendingReceipts.size)
            pendingReceipts.forEachIndexed { index, it ->
                outState.putStringArray("pending_$index", arrayOf(it.id, it.uri, it.displayName, it.mimeType))
            }
            outState.putStringArrayList("removedReceipts", ArrayList(removedReceiptIds))
            outState.putString("cameraPath", pendingCameraPath)
            outState.putString("kind", key(R.id.kind))
            outState.putString("source", key(R.id.source))
            outState.putString("note", field(R.id.note).text.toString())
        }
    }

    companion object {
        private const val PERSONAL = "personal"
        fun open(manager: FragmentManager, type: RecordType, id: String? = null, parent: String? = null,
                 month: Int = 0, delete: Boolean = false) {
            if (manager.findFragmentByTag("editor") != null) return
            EditorDialog().apply { arguments = Bundle().apply {
                putString("type", type.name); putString("id", id ?: UUID.randomUUID().toString())
                putString("token", UUID.randomUUID().toString()); putBoolean("edit", id != null)
                putBoolean("delete", delete); putString("parent", parent); putInt("month", month)
            } }.show(manager, "editor")
        }
    }
}

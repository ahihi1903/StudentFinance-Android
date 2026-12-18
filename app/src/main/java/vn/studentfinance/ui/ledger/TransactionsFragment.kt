package vn.studentfinance.ui.ledger

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import com.google.android.material.button.MaterialButton
import vn.studentfinance.R
import vn.studentfinance.data.repository.RecordType
import vn.studentfinance.ui.*

private enum class EntryFilter { ALL, INCOME, EXPENSE }

class TransactionsFragment : FinanceFragment(R.layout.fragment_transactions) {
    private var filter = EntryFilter.ALL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getString("filter")?.let { filter = EntryFilter.valueOf(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("filter", filter.name)
    }

    override fun render(view: View, data: ScreenData) {
        view.findViewById<View>(R.id.create).setOnClickListener {
            EditorDialog.open(childFragmentManager, RecordType.ENTRY)
        }
        val buttons = mapOf(
            EntryFilter.ALL to view.findViewById<MaterialButton>(R.id.filterAll),
            EntryFilter.INCOME to view.findViewById<MaterialButton>(R.id.filterIncome),
            EntryFilter.EXPENSE to view.findViewById<MaterialButton>(R.id.filterExpense)
        )
        buttons.forEach { (kind, button) ->
            button.setOnClickListener {
                if (filter != kind) {
                    filter = kind
                    render(view, data)
                }
            }
        }
        val context = requireContext()
        val activeBg = ColorStateList.valueOf(context.getColor(R.color.teal))
        val inactiveBg = ColorStateList.valueOf(context.getColor(R.color.white))
        val inactiveStroke = ColorStateList.valueOf(context.getColor(R.color.line))
        val activeText = context.getColor(R.color.white)
        val inactiveText = context.getColor(R.color.muted)
        buttons.forEach { (kind, button) ->
            val selected = kind == filter
            button.backgroundTintList = if (selected) activeBg else inactiveBg
            button.strokeColor = if (selected) activeBg else inactiveStroke
            button.setTextColor(if (selected) activeText else inactiveText)
        }
        val filtered = when (filter) {
            EntryFilter.ALL -> data.entries
            EntryFilter.INCOME -> data.entries.filter { it.income }
            EntryFilter.EXPENSE -> data.entries.filterNot { it.income }
        }
        entries(view, filtered, data, editable = true)
        empty(view, filtered.isEmpty(), R.string.empty_ledger)
    }
}

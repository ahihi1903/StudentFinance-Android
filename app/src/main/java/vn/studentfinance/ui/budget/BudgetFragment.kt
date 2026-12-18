package vn.studentfinance.ui.budget

import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.progressindicator.LinearProgressIndicator
import vn.studentfinance.R
import vn.studentfinance.data.repository.RecordType
import vn.studentfinance.ui.*
import java.math.BigInteger

class BudgetFragment : FinanceFragment(R.layout.fragment_budget) {
    override fun render(view: View, data: ScreenData) {
        val context = requireContext()
        val normalColor = context.getColor(R.color.teal)
        val overColor = context.getColor(R.color.red)
        val mutedColor = context.getColor(R.color.muted)

        view.findViewById<View>(R.id.create).setOnClickListener {
            EditorDialog.open(childFragmentManager, RecordType.BUDGET, month = model.month)
        }
        view.label(R.id.overall, if (data.budgets.isEmpty()) getString(R.string.budget_empty_value)
            else getString(R.string.percent, data.budgetPercent))
        val totalSpent = data.budgets.fold(BigInteger.ZERO) { a, b -> a + b.spent }
        val totalLimit = data.budgets.fold(BigInteger.ZERO) { a, b -> a + b.limit }
        val overallOver = data.budgets.isNotEmpty() && totalSpent > totalLimit
        view.findViewById<LinearProgressIndicator>(R.id.progress).apply {
            progress = data.budgetPercent.coerceAtMost(100)
            setIndicatorColor(if (overallOver) overColor else normalColor)
        }

        val rows = view.findViewById<LinearLayout>(R.id.rows)
        rows.removeAllViews()
        data.budgets.forEach {
            val row = layoutInflater.inflate(R.layout.item_budget, rows, false)
            val over = it.remaining.signum() < 0
            row.label(R.id.name, it.category)
            row.label(R.id.detail, getString(R.string.budget_details, money(it.spent), money(it.limit)))
            row.findViewById<LinearProgressIndicator>(R.id.progress).apply {
                progress = it.percent.coerceAtMost(100)
                setIndicatorColor(if (over) overColor else normalColor)
            }
            row.findViewById<TextView>(R.id.remaining).apply {
                text = getString(if (over) R.string.budget_over else R.string.budget_left, money(it.remaining.abs()))
                setTextColor(if (over) overColor else mutedColor)
            }
            actions(row, RecordType.BUDGET, it.id)
            rows.addView(row)
        }
        empty(view, data.budgets.isEmpty(), R.string.empty_budget)
    }
}

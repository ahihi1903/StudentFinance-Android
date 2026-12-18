package vn.studentfinance.ui.loan

import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import vn.studentfinance.R
import vn.studentfinance.data.repository.RecordType
import vn.studentfinance.ui.*
import java.math.BigInteger

class LoansFragment : FinanceFragment(R.layout.fragment_loans) {
    override fun render(view: View, data: ScreenData) {
        view.findViewById<View>(R.id.create).setOnClickListener { EditorDialog.open(childFragmentManager, RecordType.LOAN) }
        val context = requireContext()
        val tealColor = context.getColor(R.color.teal)
        val mutedColor = context.getColor(R.color.muted)
        val spentByDraw = data.ledger.entries
            .filter { it.sourceId != null && !it.income }
            .groupBy { it.sourceId }
            .mapValues { (_, list) -> list.fold(BigInteger.ZERO) { sum, entry -> sum + entry.amount.toBigInteger() } }

        val rows = view.findViewById<LinearLayout>(R.id.rows)
        rows.removeAllViews()
        data.ledger.loans.forEach { loan ->
            val draws = data.ledger.draws.filter { it.loanId == loan.id }
            val totalDrawn = draws.fold(BigInteger.ZERO) { sum, draw -> sum + draw.amount.toBigInteger() }
            val limit = loan.limit.toBigInteger()
            val percent = if (limit.signum() == 0) 0
                else (totalDrawn * 100.toBigInteger() / limit).coerceAtMost(100.toBigInteger()).toInt()

            val loanRow = layoutInflater.inflate(R.layout.item_loan, rows, false)
            loanRow.label(R.id.name, loan.name)
            loanRow.label(R.id.detail, getString(R.string.loan_disbursed_progress, money(totalDrawn), money(limit), percent))
            loanRow.findViewById<LinearProgressIndicator>(R.id.progress).progress = percent
            loanRow.label(R.id.value, getString(R.string.remaining_capital, money(data.reports.getValue(loan.id).available)))
            actions(loanRow, RecordType.LOAN, loan.id)
            rows.addView(loanRow)

            if (draws.isEmpty()) record(rows, "", getString(R.string.no_draw), "")
            draws.forEach { draw ->
                val used = spentByDraw[draw.id] ?: BigInteger.ZERO
                val remaining = draw.amount.toBigInteger() - used
                val drawRow = record(
                    rows,
                    draw.name,
                    getString(R.string.row_detail, dayLabel(draw.day), money(draw.amount)),
                    getString(R.string.draw_remaining, money(remaining))
                )
                drawRow.findViewById<TextView>(R.id.value).setTextColor(
                    if (remaining.signum() > 0) tealColor else mutedColor
                )
                actions(drawRow, RecordType.DRAW, draw.id)
            }
            rows.addView(MaterialButton(context).apply {
                setText(R.string.new_draw)
                setOnClickListener { EditorDialog.open(childFragmentManager, RecordType.DRAW, parent = loan.id) }
            })
        }
        empty(view, data.ledger.loans.isEmpty(), R.string.empty_loans)
    }
}

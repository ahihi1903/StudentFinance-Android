package vn.studentfinance.ui.dashboard

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import vn.studentfinance.R
import vn.studentfinance.ui.*
import java.util.Locale

class DashboardFragment : FinanceFragment(R.layout.fragment_dashboard) {
    override fun render(view: View, data: ScreenData) {
        view.label(R.id.balanceValue, money(data.capital))
        view.label(R.id.incomeValue, money(data.income))
        view.label(R.id.expenseValue, money(data.spent))
        view.label(R.id.drawValue, money(data.disbursed))
        view.label(R.id.netValue, money(data.net))

        val monthText = String.format(Locale.ROOT, "%02d/%04d", model.month % 100, model.month / 100)
        view.label(R.id.breakdownTitle, getString(R.string.breakdown_month, monthText))

        val chart = view.findViewById<SpendingChart>(R.id.chart)
        chart.slices = data.slices
        chart.centerValue = money(data.spent)
        chart.centerLabel = getString(R.string.total_spent)

        val legend = view.findViewById<LinearLayout>(R.id.legend)
        legend.removeAllViews()
        if (data.slices.isEmpty()) {
            record(legend, "", getString(R.string.empty_chart), "")
        } else {
            val context = requireContext()
            data.slices.forEachIndexed { index, slice ->
                val row = layoutInflater.inflate(R.layout.item_legend, legend, false)
                val dotColor = context.getColor(chart.palette[index % chart.palette.size])
                row.findViewById<View>(R.id.dot).background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(dotColor)
                }
                val percent = (slice.millionths + 5_000) / 10_000
                row.findViewById<TextView>(R.id.label).text =
                    getString(R.string.chart_percent_label, slice.category, percent)
                legend.addView(row)
            }
        }
        entries(view, data.entries.take(5), data)
        empty(view, data.entries.isEmpty(), R.string.empty_ledger)
    }
}

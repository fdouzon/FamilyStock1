package com.familystock.ui.stats

import android.graphics.Color
import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.familystock.data.model.Category
import com.familystock.data.model.StockStatus
import com.familystock.databinding.FragmentStatsBinding
import com.familystock.viewmodel.StockViewModel
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.utils.ColorTemplate
import java.text.SimpleDateFormat
import java.util.*

class StatsFragment : Fragment() {

    private var _binding: FragmentStatsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StockViewModel by activityViewModels()

    // Si appelé depuis ArticleDetail
    private var specificBarcode: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        specificBarcode = arguments?.getString("barcode")

        setupObservers()
    }

    private fun setupObservers() {
        viewModel.stockItems.observe(viewLifecycleOwner) { items ->
            if (specificBarcode != null) {
                // Stats pour un article spécifique
                val item = items.find { it.article.barcode == specificBarcode } ?: return@observe
                binding.tvStatsTitle.text = "Stats: ${item.article.name}"
                setupConsumptionChart(item.article.barcode)
            } else {
                // Stats globales
                binding.tvStatsTitle.text = "Statistiques globales"
                setupStatusPieChart(items.map { it.status })
                setupCategoryBarChart(items)
                setupAutonomyChart(items)
                updateGlobalStats(items)
            }
        }

        viewModel.consumptionStats.observe(viewLifecycleOwner) { stats ->
            stats ?: return@observe
            binding.tvWeeklyConsumption.text = "Moy. hebdo: %.1f unités".format(stats.weeklyAverage)
            binding.tvMonthlyConsumption.text = "Ce mois: %.1f unités".format(stats.monthlyTotal)
            binding.tvWasteStats.text = "Gaspillage: %.1f%%".format(stats.wastePercentage)
        }
    }

    private fun setupStatusPieChart(statuses: List<StockStatus>) {
        val counts = statuses.groupingBy { it }.eachCount()
        val entries = counts.map { (status, count) ->
            PieEntry(count.toFloat(), status.name)
        }
        val colors = listOf(
            Color.parseColor("#F44336"),  // CRITICAL - rouge
            Color.parseColor("#FF9800"),  // LOW - orange
            Color.parseColor("#FFC107"),  // EXPIRING - jaune
            Color.parseColor("#4CAF50"),  // OK - vert
            Color.parseColor("#2196F3")   // ABUNDANT - bleu
        )

        val dataSet = PieDataSet(entries, "").apply {
            this.colors = colors
            valueTextSize = 12f
            valueTextColor = Color.WHITE
        }

        binding.pieChartStatus.apply {
            data = PieData(dataSet)
            description.isEnabled = false
            legend.isEnabled = true
            setUsePercentValues(true)
            setHoleColor(Color.TRANSPARENT)
            animateY(1000)
            invalidate()
        }
    }

    private fun setupCategoryBarChart(items: List<com.familystock.data.model.StockItem>) {
        val byCategory = items.groupBy { it.article.category }
        val entries = byCategory.entries.mapIndexed { i, (_, catItems) ->
            BarEntry(i.toFloat(), catItems.size.toFloat())
        }
        val labels = byCategory.keys.map { "${it.emoji} ${it.label.take(8)}" }

        val dataSet = BarDataSet(entries, "Articles par catégorie").apply {
            colors = ColorTemplate.MATERIAL_COLORS.toList()
            valueTextSize = 10f
        }

        binding.barChartCategory.apply {
            data = BarData(dataSet)
            xAxis.apply {
                valueFormatter = IndexAxisValueFormatter(labels)
                position = XAxis.XAxisPosition.BOTTOM
                granularity = 1f
                labelRotationAngle = -30f
            }
            description.isEnabled = false
            animateY(1000)
            invalidate()
        }
    }

    private fun setupAutonomyChart(items: List<com.familystock.data.model.StockItem>) {
        val filtered = items
            .filter { it.autonomyWeeks != Double.MAX_VALUE && it.weeklyNeeds > 0 }
            .sortedBy { it.autonomyWeeks }
            .take(10)

        val entries = filtered.mapIndexed { i, item ->
            BarEntry(i.toFloat(), item.autonomyWeeks.toFloat())
        }
        val labels = filtered.map { it.article.name.take(10) }

        val colors = filtered.map { item ->
            when {
                item.autonomyWeeks < 1 -> Color.parseColor("#F44336")
                item.autonomyWeeks < 2 -> Color.parseColor("#FF9800")
                else -> Color.parseColor("#4CAF50")
            }
        }

        val dataSet = BarDataSet(entries, "Autonomie (semaines)").apply {
            this.colors = colors
            valueTextSize = 9f
        }

        binding.barChartAutonomy.apply {
            data = BarData(dataSet)
            xAxis.apply {
                valueFormatter = IndexAxisValueFormatter(labels)
                position = XAxis.XAxisPosition.BOTTOM
                granularity = 1f
                labelRotationAngle = -45f
            }
            description.isEnabled = false
            animateY(1000)
            invalidate()
        }
    }

    private fun setupConsumptionChart(barcode: String) {
        viewModel.loadStatsForArticle(barcode)
        // On pourrait afficher un graphe des consommations par semaine ici
        // avec les données de ConsumptionDao
    }

    private fun updateGlobalStats(items: List<com.familystock.data.model.StockItem>) {
        val critical = items.count { it.status == StockStatus.CRITICAL }
        val expiring = items.count { it.status == StockStatus.EXPIRING }
        val ok = items.count { it.status == StockStatus.OK || it.status == StockStatus.ABUNDANT }

        binding.tvGlobalCritical.text = "⛔ $critical critique(s)"
        binding.tvGlobalExpiring.text = "⏰ $expiring expirant(s)"
        binding.tvGlobalOk.text = "✅ $ok en stock normal"

        val minAutonomy = items
            .filter { it.weeklyNeeds > 0 && it.autonomyWeeks != Double.MAX_VALUE }
            .minOfOrNull { it.autonomyWeeks }
        binding.tvMinAutonomyGlobal.text = "Autonomie min: ${
            if (minAutonomy != null) "%.1f sem.".format(minAutonomy) else "N/A"
        }"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

package com.familystock.ui.stock

import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.familystock.R
import com.familystock.data.model.Lot
import com.familystock.databinding.FragmentArticleDetailBinding
import com.familystock.viewmodel.StockViewModel
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ArticleDetailFragment : Fragment() {

    private var _binding: FragmentArticleDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StockViewModel by activityViewModels()
    private var barcode = ""
    private val dateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.FRENCH)

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentArticleDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        barcode = arguments?.getString("barcode") ?: return
        observeStockItems()
        setupActions()
        viewModel.loadStatsForArticle(barcode)
    }

    // ── Observers ─────────────────────────────────────────────────────────────

    private fun observeStockItems() {
        viewModel.stockItems.observe(viewLifecycleOwner) { items ->
            val item = items.find { it.article.barcode == barcode } ?: return@observe
            with(binding) {
                tvArticleName.text = item.article.name
                tvBrand.text       = item.article.brand.ifBlank { "—" }
                tvCategory.text    = "${item.article.category.emoji} ${item.article.category.label}"

                if (item.article.imageUrl.isNotBlank()) {
                    ivProduct.load(item.article.imageUrl) {
                        crossfade(true); placeholder(R.drawable.ic_food_placeholder)
                        error(R.drawable.ic_food_placeholder)
                    }
                }

                tvTotalStock.text  = "${item.totalQuantity} ${item.article.unit}"
                tvWeeklyNeeds.text = "Besoins: %.1f ${item.article.unit}/sem.".format(item.weeklyNeeds)
                tvAutonomy.text    = when {
                    item.autonomyWeeks == Double.MAX_VALUE -> "Autonomie: ∞"
                    else -> "Autonomie: %.1f semaine(s)".format(item.autonomyWeeks)
                }
                tvMinStock.text    = "Min: ${item.article.minStock} · Cible: ${item.article.targetStock}"

                item.nearestExpiration?.let {
                    tvNextExpiry.text = "⏰ Expire: ${dateFmt.format(it)} (${item.daysUntilExpiration} j)"
                } ?: run { tvNextExpiry.text = "" }
            }
            setupLotsList(item.lots)
        }

        viewModel.consumptionStats.observe(viewLifecycleOwner) { stats ->
            stats ?: return@observe
            binding.tvWeeklyAvg.text    = "📊 Moy./sem: %.1f".format(stats.weeklyAverage)
            binding.tvMonthlyTotal.text = "📅 Ce mois: %.1f".format(stats.monthlyTotal)
            binding.tvWaste.text        = "🗑 Gaspillage: %.1f%%".format(stats.wastePercentage)
            binding.tvTrend.text        = when {
                stats.trend >  0.05 -> "📈 +%.0f%%".format(stats.trend * 100)
                stats.trend < -0.05 -> "📉 %.0f%%".format(stats.trend * 100)
                else                -> "➡️ Stable"
            }
        }
    }

    // ── Lots list ─────────────────────────────────────────────────────────────

    private fun setupLotsList(lots: List<Lot>) {
        binding.rvLots.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLots.adapter = LotAdapter(lots, onDelete = { lot ->
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Supprimer ce lot ?")
                .setMessage("${lot.quantity} unité(s) · exp. ${dateFmt.format(lot.expirationDate)}")
                .setPositiveButton("Supprimer") { _, _ ->
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) { viewModel.repo.deleteLot(lot) }
                        viewModel.loadStockItems()
                    }
                }
                .setNegativeButton("Annuler", null).show()
        })
    }

    // ── Actions ───────────────────────────────────────────────────────────────

    private fun setupActions() {
        binding.btnConsume.setOnClickListener { showConsumeDialog() }
        binding.btnAddLot.setOnClickListener  { showAddLotDialog() }
        binding.btnEdit.setOnClickListener {
            findNavController().navigate(
                R.id.action_articleDetail_to_editArticle,
                Bundle().apply { putString("barcode", barcode) }
            )
        }
        binding.btnStats.setOnClickListener {
            findNavController().navigate(
                R.id.action_articleDetail_to_stats,
                Bundle().apply { putString("barcode", barcode) }
            )
        }
    }

    private fun showConsumeDialog() {
        val view     = layoutInflater.inflate(R.layout.dialog_consume, null)
        val etQty    = view.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etQuantity)
        val swWaste  = view.findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.switchWaste)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Enregistrer une consommation")
            .setView(view)
            .setPositiveButton("Valider") { _, _ ->
                val qty = etQty.text.toString().toIntOrNull() ?: 1
                viewModel.consumeStock(barcode, qty, swWaste.isChecked)
                Snackbar.make(binding.root, "✓ Consommation FIFO enregistrée", Snackbar.LENGTH_SHORT).show()
            }
            .setNegativeButton("Annuler", null).show()
    }

    private fun showAddLotDialog() {
        val view      = layoutInflater.inflate(R.layout.dialog_add_lot, null)
        val etQty     = view.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etLotQuantity)
        val etLoc     = view.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etLocation)
        val btnDate   = view.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnPickDate)
        var expDate   = Date(System.currentTimeMillis() + 30L * 86_400_000)

        btnDate.text = dateFmt.format(expDate)
        btnDate.setOnClickListener {
            MaterialDatePicker.Builder.datePicker()
                .setTitleText("Date d'expiration")
                .setSelection(expDate.time)
                .build()
                .also { picker ->
                    picker.addOnPositiveButtonClickListener { ms ->
                        expDate = Date(ms)
                        btnDate.text = dateFmt.format(expDate)
                    }
                    picker.show(parentFragmentManager, "date_picker")
                }
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Ajouter un lot")
            .setView(view)
            .setPositiveButton("Ajouter") { _, _ ->
                val lot = Lot(
                    articleBarcode = barcode,
                    quantity       = etQty.text.toString().toIntOrNull() ?: 1,
                    expirationDate = expDate,
                    location       = etLoc.text.toString().ifBlank { "Garde-manger" }
                )
                viewModel.addLot(lot)
                Snackbar.make(binding.root, "✓ Lot ajouté", Snackbar.LENGTH_SHORT).show()
            }
            .setNegativeButton("Annuler", null).show()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

package com.familystock.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.familystock.R
import com.familystock.databinding.FragmentHomeBinding
import com.familystock.data.model.StockStatus
import com.familystock.ui.stock.StockItemAdapter
import com.familystock.viewmodel.StockViewModel
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StockViewModel by activityViewModels()
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.FRENCH)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupAlertsList()
        setupObservers()
        setupClickListeners()
    }

    private fun setupAlertsList() {
        binding.rvAlerts.layoutManager = LinearLayoutManager(requireContext())
    }

    private fun setupObservers() {
        val config = viewModel.familyConfig
        binding.tvFamilyInfo.text = "👨‍👩‍👧‍👦 ${config.adults} adulte(s) · ${config.children} enfant(s)"

        viewModel.stockItems.observe(viewLifecycleOwner) { items ->
            val critical = items.filter { it.status == StockStatus.CRITICAL }
            val expiring = items.filter { it.status == StockStatus.EXPIRING }
            val low = items.filter { it.status == StockStatus.LOW }
            val ok = items.filter { it.status == StockStatus.OK || it.status == StockStatus.ABUNDANT }

            // Stats cards
            binding.tvTotalProducts.text = items.size.toString()
            binding.tvCriticalCount.text = (critical.size + low.size).toString()
            binding.tvExpiringCount.text = expiring.size.toString()
            binding.tvOkCount.text = ok.size.toString()

            // Alertes combinées
            val alertItems = (critical + expiring + low).sortedBy {
                when (it.status) {
                    StockStatus.CRITICAL -> 0
                    StockStatus.EXPIRING -> 1
                    StockStatus.LOW -> 2
                    else -> 3
                }
            }

            if (alertItems.isEmpty()) {
                binding.cardNoAlerts.visibility = View.VISIBLE
                binding.rvAlerts.visibility = View.GONE
            } else {
                binding.cardNoAlerts.visibility = View.GONE
                binding.rvAlerts.visibility = View.VISIBLE
                binding.rvAlerts.adapter = AlertAdapter(alertItems) { stockItem ->
                    val bundle = Bundle().apply {
                        putString("barcode", stockItem.article.barcode)
                    }
                    findNavController().navigate(R.id.action_home_to_articleDetail, bundle)
                }
            }

            // Autonomie globale (minimum des articles critiques)
            val minAutonomy = items
                .filter { it.weeklyNeeds > 0 }
                .minOfOrNull { it.autonomyWeeks }
            if (minAutonomy != null && minAutonomy != Double.MAX_VALUE) {
                binding.tvMinAutonomy.text = String.format("%.1f semaines", minAutonomy)
                binding.progressAutonomy.progress = (minAutonomy.coerceAtMost(8.0) / 8.0 * 100).toInt()
            }
        }

        viewModel.expiringSoon.observe(viewLifecycleOwner) { lots ->
            if (lots.isNotEmpty()) {
                binding.cardExpirationWarning.visibility = View.VISIBLE
                val nearest = lots.minByOrNull { it.expirationDate }
                nearest?.let {
                    val days = TimeUnit.MILLISECONDS.toDays(
                        it.expirationDate.time - System.currentTimeMillis()
                    )
                    binding.tvNextExpiration.text = "Prochain: ${dateFormat.format(it.expirationDate)} ($days j)"
                }
            } else {
                binding.cardExpirationWarning.visibility = View.GONE
            }
        }
    }

    private fun setupClickListeners() {
        binding.fabScan.setOnClickListener {
            findNavController().navigate(R.id.scannerFragment)
        }
        binding.btnViewAll.setOnClickListener {
            findNavController().navigate(R.id.stockFragment)
        }
        binding.btnReorder.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_reorder)
        }
        binding.cardCritical.setOnClickListener {
            findNavController().navigate(R.id.stockFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

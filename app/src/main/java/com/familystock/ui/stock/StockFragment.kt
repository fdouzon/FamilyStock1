package com.familystock.ui.stock

import android.os.Bundle
import android.view.*
import androidx.appcompat.widget.SearchView
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.familystock.R
import com.familystock.data.model.Category
import com.familystock.data.model.StockItem
import com.familystock.data.model.StockStatus
import com.familystock.databinding.FragmentStockBinding
import com.familystock.viewmodel.StockViewModel
import com.google.android.material.chip.Chip

class StockFragment : Fragment() {

    private var _binding: FragmentStockBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StockViewModel by activityViewModels()
    private lateinit var adapter: StockItemAdapter

    private enum class SortMode { NAME, EXPIRY, AUTONOMY, STATUS }
    private var currentSort = SortMode.STATUS

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentStockBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupFilters()
        setupSearch()
        setupObservers()
        setupMenu()
        binding.fabAddArticle.setOnClickListener {
            findNavController().navigate(R.id.action_stock_to_addArticle)
        }
    }

    private fun setupRecyclerView() {
        adapter = StockItemAdapter { stockItem ->
            val bundle = Bundle().apply { putString("barcode", stockItem.article.barcode) }
            findNavController().navigate(R.id.action_stock_to_articleDetail, bundle)
        }
        binding.rvStock.layoutManager = LinearLayoutManager(requireContext())
        binding.rvStock.adapter = adapter
    }

    private fun setupFilters() {
        Category.values().forEach { cat ->
            val chip = Chip(requireContext()).apply {
                text = "${cat.emoji} ${cat.label}"
                isCheckable = true
                setOnCheckedChangeListener { _, checked ->
                    viewModel.setFilterCategory(if (checked) cat else null)
                }
            }
            binding.chipGroupCategory.addView(chip)
        }
        mapOf(
            "⛔ Critique" to StockStatus.CRITICAL,
            "⚠️ Bas"      to StockStatus.LOW,
            "⏰ Expire"   to StockStatus.EXPIRING,
            "✅ OK"       to StockStatus.OK
        ).forEach { (label, status) ->
            val chip = Chip(requireContext()).apply {
                text = label; isCheckable = true
                setOnCheckedChangeListener { _, checked ->
                    viewModel.setFilterStatus(if (checked) status else null)
                }
            }
            binding.chipGroupStatus.addView(chip)
        }
    }

    private fun setupSearch() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(q: String?) = false
            override fun onQueryTextChange(t: String?): Boolean {
                viewModel.setSearchQuery(t ?: ""); return true
            }
        })
    }

    private fun sortItems(items: List<StockItem>) = when (currentSort) {
        SortMode.NAME     -> items.sortedBy { it.article.name.lowercase() }
        SortMode.EXPIRY   -> items.sortedWith(compareBy(nullsLast()) { it.nearestExpiration })
        SortMode.AUTONOMY -> items.sortedBy { if (it.autonomyWeeks == Double.MAX_VALUE) Double.MAX_VALUE else it.autonomyWeeks }
        SortMode.STATUS   -> items.sortedBy { when (it.status) {
            StockStatus.CRITICAL -> 0; StockStatus.EXPIRING -> 1
            StockStatus.LOW -> 2; StockStatus.OK -> 3; StockStatus.ABUNDANT -> 4
        }}
    }

    private fun setupObservers() {
        viewModel.filteredStockItems.observe(viewLifecycleOwner) { items ->
            val sorted = sortItems(items)
            adapter.submitList(sorted)
            binding.tvEmpty.visibility = if (sorted.isEmpty()) View.VISIBLE else View.GONE
            binding.tvItemCount.text   = "${sorted.size} article(s)"
        }
        viewModel.isLoading.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        binding.swipeRefresh.setOnRefreshListener { viewModel.loadStockItems() }
    }

    private fun setupMenu() {
        (requireActivity() as MenuHost).addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, inflater: MenuInflater) =
                inflater.inflate(R.menu.menu_stock, menu)
            override fun onMenuItemSelected(item: MenuItem): Boolean {
                currentSort = when (item.itemId) {
                    R.id.action_sort_name     -> SortMode.NAME
                    R.id.action_sort_expiry   -> SortMode.EXPIRY
                    R.id.action_sort_autonomy -> SortMode.AUTONOMY
                    R.id.action_sort_status   -> SortMode.STATUS
                    else -> return false
                }
                viewModel.filteredStockItems.value?.let { adapter.submitList(sortItems(it)) }
                return true
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}

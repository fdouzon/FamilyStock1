package com.familystock.ui.stock

import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.familystock.data.model.Reorder
import com.familystock.databinding.FragmentReorderBinding
import com.familystock.viewmodel.StockViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class ReorderFragment : Fragment() {

    private var _binding: FragmentReorderBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StockViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentReorderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupObservers()
        setupButtons()
        viewModel.calculateReorder()
    }

    private fun setupObservers() {
        viewModel.weeklyReorder.observe(viewLifecycleOwner) { reorderList ->
            if (reorderList.isEmpty()) {
                binding.tvNoReorder.visibility = View.VISIBLE
                binding.rvSuggested.visibility = View.GONE
            } else {
                binding.tvNoReorder.visibility = View.GONE
                binding.rvSuggested.visibility = View.VISIBLE
                binding.rvSuggested.layoutManager = LinearLayoutManager(requireContext())
                binding.rvSuggested.adapter = ReorderSuggestionAdapter(reorderList) { article, qty ->
                    val reorder = Reorder(
                        articleBarcode = article.barcode,
                        quantity = qty,
                        notes = "Commande hebdomadaire"
                    )
                    viewModel.addReorder(reorder)
                    Snackbar.make(binding.root, "${article.name}: commande enregistrée", Snackbar.LENGTH_SHORT).show()
                }
                binding.tvReorderCount.text = "${reorderList.size} article(s) à réapprovisionner"
            }
        }

        viewModel.pendingReorders.observe(viewLifecycleOwner) { reorders ->
            binding.tvPendingCount.text = "${reorders.size} commande(s) en attente"
            binding.rvPending.layoutManager = LinearLayoutManager(requireContext())
            binding.rvPending.adapter = PendingReorderAdapter(reorders) { reorder ->
                viewModel.markReorderReceived(reorder.id)
                Snackbar.make(binding.root, "Commande reçue ✓", Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupButtons() {
        binding.btnRefreshSuggestions.setOnClickListener {
            viewModel.calculateReorder()
        }

        binding.btnOrderAll.setOnClickListener {
            val list = viewModel.weeklyReorder.value ?: return@setOnClickListener
            if (list.isEmpty()) return@setOnClickListener

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Commander tout ?")
                .setMessage("Enregistrer ${list.size} commande(s) ?")
                .setPositiveButton("Commander") { _, _ ->
                    list.forEach { (article, qty) ->
                        viewModel.addReorder(Reorder(
                            articleBarcode = article.barcode,
                            quantity = qty
                        ))
                    }
                    Snackbar.make(binding.root, "${list.size} commande(s) passées ✓", Snackbar.LENGTH_LONG).show()
                }
                .setNegativeButton("Annuler", null)
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

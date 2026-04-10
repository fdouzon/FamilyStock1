package com.familystock.ui.settings

import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.familystock.data.model.FamilyConfig
import com.familystock.databinding.FragmentSettingsBinding
import com.familystock.viewmodel.StockViewModel
import com.google.android.material.snackbar.Snackbar

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StockViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadCurrentConfig()
        setupSaveButton()
    }

    private fun loadCurrentConfig() {
        val config = viewModel.familyConfig
        binding.etAdults.setText(config.adults.toString())
        binding.etChildren.setText(config.children.toString())

        // Affichage du résumé
        updateSummary(config)
    }

    private fun setupSaveButton() {
        binding.btnSaveConfig.setOnClickListener {
            val adults = binding.etAdults.text.toString().toIntOrNull() ?: 2
            val children = binding.etChildren.text.toString().toIntOrNull() ?: 0

            if (adults < 1) {
                binding.tilAdults.error = "Au moins 1 adulte requis"
                return@setOnClickListener
            }

            val newConfig = FamilyConfig(adults = adults, children = children)
            viewModel.saveFamilyConfig(newConfig)
            updateSummary(newConfig)

            Snackbar.make(binding.root,
                "Configuration mise à jour : $adults adulte(s), $children enfant(s)",
                Snackbar.LENGTH_LONG).show()
        }

        binding.etAdults.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { updateSummaryFromFields() }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        binding.etChildren.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { updateSummaryFromFields() }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun updateSummaryFromFields() {
        val adults = binding.etAdults.text.toString().toIntOrNull() ?: 0
        val children = binding.etChildren.text.toString().toIntOrNull() ?: 0
        updateSummary(FamilyConfig(adults, children))
    }

    private fun updateSummary(config: FamilyConfig) {
        val factor = config.consumptionFactor
        binding.tvFamilySummary.text = buildString {
            append("👥 ${config.totalMembers} membres\n")
            append("🧑 ${config.adults} adulte(s)\n")
            append("👧 ${config.children} enfant(s) (coeff 0.6)\n")
            append("📊 Facteur de consommation: %.1f adultes".format(factor))
        }

        binding.tvConsumptionNote.text = buildString {
            append("Les besoins hebdomadaires seront calculés :\n")
            append("Adulte × ${config.adults} + Enfant × ${config.children} × 0.6\n")
            append("= %.1f × la consommation unitaire adulte".format(factor))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

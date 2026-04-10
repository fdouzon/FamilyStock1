package com.familystock.ui.stock

import android.os.Bundle
import android.view.*
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import coil.load
import com.familystock.R
import com.familystock.data.model.Article
import com.familystock.data.model.Category
import com.familystock.databinding.FragmentAddArticleBinding
import com.familystock.viewmodel.StockViewModel
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AddArticleFragment : Fragment() {

    private var _binding: FragmentAddArticleBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StockViewModel by activityViewModels()

    private var currentBarcode: String = ""
    private var isEditMode = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAddArticleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupCategorySpinner()
        setupUnitSpinner()
        loadArguments()
        setupSaveButton()
    }

    private fun setupCategorySpinner() {
        val categories = Category.values().map { "${it.emoji} ${it.label}" }
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, categories)
        binding.spinnerCategory.setAdapter(adapter)
    }

    private fun setupUnitSpinner() {
        val units = listOf("unité", "g", "kg", "ml", "L")
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, units)
        binding.spinnerUnit.setAdapter(adapter)
    }

    private fun loadArguments() {
        currentBarcode = arguments?.getString("barcode") ?: ""
        binding.etBarcode.setText(currentBarcode)

        // Pré-remplissage depuis Open Food Facts (via Scanner)
        arguments?.getString("name")?.let { binding.etName.setText(it) }
        arguments?.getString("brand")?.let { binding.etBrand.setText(it) }
        arguments?.getString("imageUrl")?.let { url ->
            if (url.isNotBlank()) {
                binding.ivPreview.load(url) { placeholder(R.drawable.ic_food_placeholder) }
                binding.etImageUrl.setText(url)
            }
        }

        // Mode édition : charger l'article existant
        if (currentBarcode.isNotBlank()) {
            viewLifecycleOwner.lifecycleScope.launch {
                val article = withContext(Dispatchers.IO) {
                    viewModel.repo.getArticle(currentBarcode)
                }
                article?.let {
                    isEditMode = true
                    (activity as? AppCompatActivity)?.supportActionBar?.title = "Modifier l'article"
                    populateFields(it)
                }
            }
        }
    }

    private fun populateFields(article: Article) {
        binding.etName.setText(article.name)
        binding.etBrand.setText(article.brand)
        binding.etBarcode.setText(article.barcode)
        binding.etImageUrl.setText(article.imageUrl)
        binding.etPackageSize.setText(article.packageSize.toString())
        binding.etShelfLife.setText(article.shelfLifeDays.toString())
        binding.etMinStock.setText(article.minStock.toString())
        binding.etTargetStock.setText(article.targetStock.toString())
        binding.etWeeklyAdult.setText(article.weeklyConsumptionAdult.toString())
        binding.etWeeklyChild.setText(article.weeklyConsumptionChild.toString())
        binding.etNotes.setText(article.notes)
        binding.etLocation.setText("Garde-manger")

        val catIndex = Category.values().indexOf(article.category)
        if (catIndex >= 0) binding.spinnerCategory.setText(
            "${article.category.emoji} ${article.category.label}", false
        )

        val unitIndex = listOf("unité", "g", "kg", "ml", "L").indexOf(article.unit)
        if (unitIndex >= 0) binding.spinnerUnit.setText(article.unit, false)

        if (article.imageUrl.isNotBlank()) {
            binding.ivPreview.load(article.imageUrl) { placeholder(R.drawable.ic_food_placeholder) }
        }
    }

    private fun setupSaveButton() {
        binding.etImageUrl.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                val url = s.toString()
                if (url.startsWith("http")) {
                    binding.ivPreview.load(url) { placeholder(R.drawable.ic_food_placeholder) }
                }
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        binding.btnSave.setOnClickListener { saveArticle() }
        binding.btnCancel.setOnClickListener { findNavController().popBackStack() }
    }

    private fun saveArticle() {
        val name = binding.etName.text.toString().trim()
        val barcode = binding.etBarcode.text.toString().trim()

        if (name.isBlank()) { binding.tilName.error = "Nom requis"; return }
        if (barcode.isBlank()) { binding.tilBarcode.error = "Code-barres requis"; return }

        val categoryText = binding.spinnerCategory.text.toString()
        val selectedCategory = Category.values().firstOrNull { cat ->
            categoryText.contains(cat.label)
        } ?: Category.OTHER

        val article = Article(
            barcode = barcode,
            name = name,
            brand = binding.etBrand.text.toString().trim(),
            category = selectedCategory,
            imageUrl = binding.etImageUrl.text.toString().trim(),
            unit = binding.spinnerUnit.text.toString().ifBlank { "unité" },
            packageSize = binding.etPackageSize.text.toString().toDoubleOrNull() ?: 1.0,
            weeklyConsumptionAdult = binding.etWeeklyAdult.text.toString().toDoubleOrNull() ?: 0.0,
            weeklyConsumptionChild = binding.etWeeklyChild.text.toString().toDoubleOrNull() ?: 0.0,
            minStock = binding.etMinStock.text.toString().toIntOrNull() ?: 1,
            targetStock = binding.etTargetStock.text.toString().toIntOrNull() ?: 3,
            shelfLifeDays = binding.etShelfLife.text.toString().toIntOrNull() ?: 365,
            notes = binding.etNotes.text.toString().trim()
        )

        if (isEditMode) viewModel.updateArticle(article) else viewModel.saveArticle(article)

        Snackbar.make(binding.root,
            if (isEditMode) "Article mis à jour ✓" else "Article créé ✓",
            Snackbar.LENGTH_SHORT).show()
        findNavController().popBackStack()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

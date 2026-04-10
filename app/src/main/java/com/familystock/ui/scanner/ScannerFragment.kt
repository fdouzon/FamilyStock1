package com.familystock.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import coil.load
import com.familystock.R
import com.familystock.data.model.*
import com.familystock.data.repository.OFFProduct
import com.familystock.databinding.FragmentScannerBinding
import com.familystock.viewmodel.ScannedResult
import com.familystock.viewmodel.StockViewModel
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanIntentResult
import com.journeyapps.barcodescanner.ScanOptions
import java.text.SimpleDateFormat
import java.util.*

class ScannerFragment : Fragment() {

    private var _binding: FragmentScannerBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StockViewModel by activityViewModels()
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.FRENCH)

    // ZXing scanner launcher
    private val scanLauncher = registerForActivityResult(ScanContract()) { result: ScanIntentResult ->
        if (result.contents != null) {
            onBarcodeScanned(result.contents)
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startScan() else {
            Snackbar.make(binding.root, "Permission caméra requise", Snackbar.LENGTH_LONG).show()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentScannerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupObservers()

        binding.btnScan.setOnClickListener { checkPermissionAndScan() }
        binding.btnManualEntry.setOnClickListener { showManualEntryDialog() }

        // Auto-start scan si on arrive directement
        if (arguments?.getBoolean("autoScan", false) == true) {
            checkPermissionAndScan()
        }
    }

    private fun checkPermissionAndScan() {
        when {
            ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED -> startScan()
            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startScan() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
            setPrompt("Scannez le code-barres du produit")
            setBeepEnabled(true)
            setOrientationLocked(false)
        }
        scanLauncher.launch(options)
    }

    private fun onBarcodeScanned(barcode: String) {
        binding.tvLastBarcode.text = "Code: $barcode"
        binding.progressBar.visibility = View.VISIBLE
        viewModel.processBarcode(barcode)
    }

    private fun setupObservers() {
        viewModel.isLoading.observe(viewLifecycleOwner) { loading ->
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }

        viewModel.scannedProduct.observe(viewLifecycleOwner) { result ->
            result ?: return@observe
            when (result) {
                is ScannedResult.Found -> showFoundProductSheet(result.stockItem)
                is ScannedResult.NewProduct -> showNewProductSheet(result.barcode, result.offProduct)
                is ScannedResult.Error -> {
                    Snackbar.make(binding.root, "Erreur: ${result.message}", Snackbar.LENGTH_LONG).show()
                    showNewProductSheet(result.barcode, null)
                }
            }
        }
    }

    private fun showFoundProductSheet(stockItem: StockItem) {
        val sheet = BottomSheetDialog(requireContext())
        val sheetView = layoutInflater.inflate(R.layout.sheet_found_product, null)

        sheetView.findViewById<android.widget.TextView>(R.id.tvSheetName).text = stockItem.article.name
        sheetView.findViewById<android.widget.TextView>(R.id.tvSheetBrand).text = stockItem.article.brand
        sheetView.findViewById<android.widget.TextView>(R.id.tvSheetStock).text =
            "Stock: ${stockItem.totalQuantity} ${stockItem.article.unit}"
        sheetView.findViewById<android.widget.TextView>(R.id.tvSheetAutonomy).text =
            "Autonomie: %.1f semaines".format(stockItem.autonomyWeeks)

        val imgView = sheetView.findViewById<android.widget.ImageView>(R.id.ivSheetProduct)
        if (stockItem.article.imageUrl.isNotBlank()) {
            imgView.load(stockItem.article.imageUrl)
        }

        sheetView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnAddToStock).setOnClickListener {
            sheet.dismiss()
            val bundle = Bundle().apply { putString("barcode", stockItem.article.barcode) }
            findNavController().navigate(R.id.action_scanner_to_articleDetail, bundle)
        }

        sheetView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnQuickConsume).setOnClickListener {
            viewModel.consumeStock(stockItem.article.barcode, 1)
            Snackbar.make(binding.root, "Consommation -1 enregistrée", Snackbar.LENGTH_SHORT).show()
            sheet.dismiss()
        }

        sheet.setContentView(sheetView)
        sheet.show()
        viewModel.clearScannedProduct()
    }

    private fun showNewProductSheet(barcode: String, offProduct: OFFProduct?) {
        val sheet = BottomSheetDialog(requireContext())
        val sheetView = layoutInflater.inflate(R.layout.sheet_new_product, null)

        sheetView.findViewById<android.widget.TextView>(R.id.tvNewBarcode).text = "Code: $barcode"

        if (offProduct != null) {
            sheetView.findViewById<android.widget.TextView>(R.id.tvNewName).text = offProduct.getBestName()
            sheetView.findViewById<android.widget.TextView>(R.id.tvNewBrand).text = offProduct.brands
            sheetView.findViewById<android.widget.TextView>(R.id.tvNewCategory).text =
                "Catégorie: ${offProduct.categories.take(50)}"
            val imgView = sheetView.findViewById<android.widget.ImageView>(R.id.ivNewProduct)
            if (offProduct.getBestImage().isNotBlank()) {
                imgView.load(offProduct.getBestImage())
            }
        } else {
            sheetView.findViewById<android.widget.TextView>(R.id.tvNewName).text = "Produit inconnu"
            sheetView.findViewById<android.widget.TextView>(R.id.tvNewBrand).text = ""
        }

        sheetView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCreateArticle).setOnClickListener {
            sheet.dismiss()
            // Pré-remplir le formulaire de création avec les données OFF
            val bundle = Bundle().apply {
                putString("barcode", barcode)
                offProduct?.let {
                    putString("name", it.getBestName())
                    putString("brand", it.brands)
                    putString("imageUrl", it.getBestImage())
                }
            }
            findNavController().navigate(R.id.action_scanner_to_addArticle, bundle)
        }

        sheetView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCancelScan).setOnClickListener {
            sheet.dismiss()
        }

        sheet.setContentView(sheetView)
        sheet.show()
        viewModel.clearScannedProduct()
    }

    private fun showManualEntryDialog() {
        val input = com.google.android.material.textfield.TextInputEditText(requireContext())
        input.hint = "Ex: 3017620422003"

        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle("Saisie manuelle du code-barres")
            .setView(input)
            .setPositiveButton("Rechercher") { _, _ ->
                val code = input.text.toString().trim()
                if (code.isNotBlank()) onBarcodeScanned(code)
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

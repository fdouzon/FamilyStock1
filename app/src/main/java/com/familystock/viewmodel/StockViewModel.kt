package com.familystock.viewmodel

import android.app.Application
import androidx.lifecycle.*
import com.familystock.data.model.*
import com.familystock.data.repository.OFFProduct
import com.familystock.data.repository.OpenFoodFactsRepository
import com.familystock.data.repository.StockRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class ScannedResult {
    data class Found(val stockItem: StockItem)                               : ScannedResult()
    data class NewProduct(val barcode: String, val offProduct: OFFProduct?)  : ScannedResult()
    data class Error(val barcode: String, val message: String)               : ScannedResult()
}

class StockViewModel(application: Application) : AndroidViewModel(application) {

    val repo     = StockRepository(application)
    private val offRepo = OpenFoodFactsRepository()

    // ── Stock items ───────────────────────────────────────────────────────────

    val allArticles: LiveData<List<Article>> = repo.getAllArticles()

    private val _stockItems = MutableLiveData<List<StockItem>>(emptyList())
    val stockItems: LiveData<List<StockItem>> = _stockItems

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    fun loadStockItems() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val list = withContext(Dispatchers.IO) { repo.getArticlesSync() }
                val items = withContext(Dispatchers.IO) { list.map { repo.buildStockItem(it) } }
                _stockItems.value = items
            } catch (e: Exception) {
                _error.value = "Erreur : ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    private val _articlesObserver = Observer<List<Article>> { loadStockItems() }
    init { allArticles.observeForever(_articlesObserver) }
    override fun onCleared() { super.onCleared(); allArticles.removeObserver(_articlesObserver) }

    // ── Famille ───────────────────────────────────────────────────────────────

    val familyConfig: FamilyConfig get() = repo.getFamilyConfig()

    fun saveFamilyConfig(config: FamilyConfig) { repo.saveFamilyConfig(config); loadStockItems() }

    // ── Scanner ───────────────────────────────────────────────────────────────

    private val _scannedProduct = MutableLiveData<ScannedResult?>()
    val scannedProduct: LiveData<ScannedResult?> = _scannedProduct

    fun processBarcode(barcode: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val existing = withContext(Dispatchers.IO) { repo.getArticle(barcode) }
                if (existing != null) {
                    val si = withContext(Dispatchers.IO) { repo.buildStockItem(existing) }
                    _scannedProduct.value = ScannedResult.Found(si)
                } else {
                    val off = withContext(Dispatchers.IO) { offRepo.fetchProduct(barcode) }
                    _scannedProduct.value = ScannedResult.NewProduct(barcode, off)
                }
            } catch (e: Exception) {
                _scannedProduct.value = ScannedResult.Error(barcode, e.message ?: "Erreur")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearScannedProduct() { _scannedProduct.value = null }

    // ── CRUD articles & lots ──────────────────────────────────────────────────

    fun saveArticle(article: Article)   = viewModelScope.launch(Dispatchers.IO) { repo.saveArticle(article) }
    fun updateArticle(article: Article) = viewModelScope.launch(Dispatchers.IO) { repo.updateArticle(article) }
    fun deleteArticle(article: Article) = viewModelScope.launch(Dispatchers.IO) { repo.deleteArticle(article) }

    fun addLot(lot: Lot) = viewModelScope.launch(Dispatchers.IO) { repo.addLot(lot) }

    fun consumeStock(barcode: String, quantity: Int, isWaste: Boolean = false) =
        viewModelScope.launch(Dispatchers.IO) { repo.consumeFromStock(barcode, quantity, isWaste) }

    // ── Alertes ───────────────────────────────────────────────────────────────

    val expiringSoon: LiveData<List<Lot>> = repo.getExpiringSoon(7)

    val criticalItems: LiveData<List<StockItem>> = stockItems.map { items ->
        items.filter { it.status == StockStatus.CRITICAL || it.status == StockStatus.LOW }
    }

    // ── Réapprovisionnement ───────────────────────────────────────────────────

    private val _weeklyReorder = MutableLiveData<List<Pair<Article, Int>>>(emptyList())
    val weeklyReorder: LiveData<List<Pair<Article, Int>>> = _weeklyReorder

    fun calculateReorder() = viewModelScope.launch {
        _weeklyReorder.value = withContext(Dispatchers.IO) { repo.calculateWeeklyReorder() }
    }

    val pendingReorders = repo.getPendingReorders()

    fun addReorder(reorder: Reorder)   = viewModelScope.launch(Dispatchers.IO) { repo.addReorder(reorder) }
    fun markReorderReceived(id: Long)  = viewModelScope.launch(Dispatchers.IO) { repo.markReorderReceived(id) }

    // ── Statistiques ──────────────────────────────────────────────────────────

    private val _consumptionStats = MutableLiveData<ConsumptionStats?>()
    val consumptionStats: LiveData<ConsumptionStats?> = _consumptionStats

    fun loadStatsForArticle(barcode: String) = viewModelScope.launch {
        _consumptionStats.value = withContext(Dispatchers.IO) { repo.getConsumptionStats(barcode) }
    }

    fun getConsumptionsForArticle(barcode: String) = repo.getConsumptionsForArticle(barcode)

    // ── Filtres ───────────────────────────────────────────────────────────────

    private val _filterCategory = MutableLiveData<Category?>(null)
    private val _filterStatus   = MutableLiveData<StockStatus?>(null)
    private val _searchQuery    = MutableLiveData("")

    val filteredStockItems: LiveData<List<StockItem>> = MediatorLiveData<List<StockItem>>().apply {
        fun update() {
            val items  = _stockItems.value  ?: return
            val cat    = _filterCategory.value
            val status = _filterStatus.value
            val query  = _searchQuery.value ?: ""
            value = items.filter { item ->
                (cat    == null || item.article.category == cat) &&
                (status == null || item.status == status) &&
                (query.isBlank() ||
                 item.article.name.contains(query, ignoreCase = true) ||
                 item.article.brand.contains(query, ignoreCase = true))
            }
        }
        addSource(_stockItems)     { update() }
        addSource(_filterCategory) { update() }
        addSource(_filterStatus)   { update() }
        addSource(_searchQuery)    { update() }
    }

    fun setFilterCategory(cat: Category?)     { _filterCategory.value = cat }
    fun setFilterStatus(status: StockStatus?) { _filterStatus.value   = status }
    fun setSearchQuery(q: String)             { _searchQuery.value    = q }
}

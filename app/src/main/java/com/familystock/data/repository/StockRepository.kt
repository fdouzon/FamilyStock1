package com.familystock.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.LiveData
import com.familystock.data.db.AppDatabase
import com.familystock.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

class StockRepository(context: Context) {

    private val db             = AppDatabase.getInstance(context)
    private val articleDao     = db.articleDao()
    private val lotDao         = db.lotDao()
    private val consumptionDao = db.consumptionDao()
    private val reorderDao     = db.reorderDao()

    private val prefs: SharedPreferences =
        context.getSharedPreferences("family_config", Context.MODE_PRIVATE)

    // ── Config famille ────────────────────────────────────────────────────────

    fun getFamilyConfig() = FamilyConfig(
        adults   = prefs.getInt("adults", 2),
        children = prefs.getInt("children", 2)
    )

    fun saveFamilyConfig(config: FamilyConfig) {
        prefs.edit().putInt("adults", config.adults).putInt("children", config.children).apply()
    }

    // ── Articles ──────────────────────────────────────────────────────────────

    fun getAllArticles(): LiveData<List<Article>> = articleDao.getAll()

    /** Synchronous fetch used by ViewModel when LiveData hasn't emitted yet. */
    suspend fun getArticlesSync(): List<Article> = articleDao.getAllSync()

    suspend fun getArticle(barcode: String): Article? = articleDao.getByBarcode(barcode)

    suspend fun saveArticle(article: Article)  = articleDao.insert(article)
    suspend fun updateArticle(article: Article) = articleDao.update(article)
    suspend fun deleteArticle(article: Article) = articleDao.delete(article)

    fun searchArticles(query: String): LiveData<List<Article>> = articleDao.search(query)

    // ── Lots ──────────────────────────────────────────────────────────────────

    fun getLotsForArticle(barcode: String): LiveData<List<Lot>> = lotDao.getByArticle(barcode)

    suspend fun addLot(lot: Lot): Long    = lotDao.insert(lot)
    suspend fun updateLot(lot: Lot)       = lotDao.update(lot)
    suspend fun deleteLot(lot: Lot)       = lotDao.delete(lot)

    fun getExpiringSoon(daysThreshold: Int = 7): LiveData<List<Lot>> {
        val threshold = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, daysThreshold)
        }.time
        return lotDao.getExpiringSoon(threshold)
    }

    // ── Consommation FIFO ─────────────────────────────────────────────────────

    suspend fun consumeFromStock(barcode: String, quantity: Int, isWaste: Boolean = false) {
        var remaining = quantity
        while (remaining > 0) {
            val lot = lotDao.getOldestLot(barcode) ?: break
            val consumed = minOf(remaining, lot.quantity)
            lotDao.decreaseQuantity(lot.id, consumed)
            remaining -= consumed
        }
        consumptionDao.insert(
            Consumption(articleBarcode = barcode, quantity = quantity.toDouble(),
                        date = Date(), isWaste = isWaste)
        )
    }

    // ── Calcul stock & autonomie ──────────────────────────────────────────────

    suspend fun buildStockItem(article: Article): StockItem = withContext(Dispatchers.IO) {
        val family = getFamilyConfig()
        val lots   = lotDao.getByArticleSync(article.barcode)
        val total  = lots.sumOf { it.quantity }

        val nearestExpLong = lotDao.getNearestExpiration(article.barcode)
        val nearestExp     = nearestExpLong?.let { Date(it) }
        val daysUntilExp   = nearestExp?.let {
            TimeUnit.MILLISECONDS.toDays(it.time - System.currentTimeMillis()).toInt()
        }

        val weeklyNeeds  = (article.weeklyConsumptionAdult * family.adults) +
                           (article.weeklyConsumptionChild * family.children)
        val autonomyWeeks = if (weeklyNeeds > 0) total / weeklyNeeds else Double.MAX_VALUE

        val status = when {
            total == 0 || total < article.minStock              -> StockStatus.CRITICAL
            daysUntilExp != null && daysUntilExp <= 7           -> StockStatus.EXPIRING
            weeklyNeeds > 0 && autonomyWeeks < 1.0              -> StockStatus.LOW
            weeklyNeeds > 0 && autonomyWeeks > 8.0              -> StockStatus.ABUNDANT
            else                                                 -> StockStatus.OK
        }

        StockItem(article, lots, total, nearestExp, daysUntilExp, weeklyNeeds, autonomyWeeks, status)
    }

    // ── Réapprovisionnement hebdomadaire ──────────────────────────────────────

    suspend fun calculateWeeklyReorder(): List<Pair<Article, Int>> {
        val family   = getFamilyConfig()
        val articles = articleDao.getAllSync()
        return buildList {
            for (article in articles) {
                val total = lotDao.getTotalQuantity(article.barcode) ?: 0
                val weeklyNeeds = (article.weeklyConsumptionAdult * family.adults) +
                                  (article.weeklyConsumptionChild * family.children)
                val neededForTarget = article.targetStock - total
                if (neededForTarget > 0 || total < article.minStock) {
                    val toOrder = maxOf(neededForTarget, article.minStock - total)
                    add(article to ceil(toOrder.toDouble()).toInt())
                }
            }
        }
    }

    // ── Statistiques ──────────────────────────────────────────────────────────

    suspend fun getConsumptionStats(barcode: String): ConsumptionStats {
        val now          = Date()
        val monthAgo     = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -30)  }.time
        val twoMonthsAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -60)  }.time

        val monthlyTotal   = consumptionDao.getTotalConsumed(barcode, monthAgo, now)     ?: 0.0
        val prevMonth      = consumptionDao.getTotalConsumed(barcode, twoMonthsAgo, monthAgo) ?: 0.0
        val weeklyAverage  = monthlyTotal / 4.0
        val trend          = if (prevMonth > 0) (monthlyTotal - prevMonth) / prevMonth else 0.0

        val totalConsumed  = consumptionDao.getTotalConsumed(barcode, twoMonthsAgo, now)  ?: 0.0
        val waste          = consumptionDao.getTotalWaste(barcode, twoMonthsAgo)          ?: 0.0
        val wastePercent   = if (totalConsumed > 0) (waste / totalConsumed) * 100 else 0.0

        return ConsumptionStats(barcode, weeklyAverage, monthlyTotal, wastePercent, trend)
    }

    fun getConsumptionsForArticle(barcode: String) = consumptionDao.getByArticle(barcode)

    // ── Commandes ─────────────────────────────────────────────────────────────

    fun getAllReorders()     = reorderDao.getAll()
    fun getPendingReorders() = reorderDao.getPending()

    suspend fun addReorder(reorder: Reorder)          = reorderDao.insert(reorder)
    suspend fun markReorderReceived(id: Long)         = reorderDao.markReceived(id, Date())
}

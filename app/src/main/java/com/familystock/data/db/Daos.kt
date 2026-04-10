package com.familystock.data.db

import androidx.lifecycle.LiveData
import androidx.room.*
import com.familystock.data.model.*
import java.util.Date

// ─── DAO Articles ─────────────────────────────────────────────────────────────

@Dao
interface ArticleDao {
    @Query("SELECT * FROM articles ORDER BY name ASC")
    fun getAll(): LiveData<List<Article>>

    @Query("SELECT * FROM articles ORDER BY name ASC")
    suspend fun getAllSync(): List<Article>

    @Query("SELECT * FROM articles WHERE barcode = :barcode")
    suspend fun getByBarcode(barcode: String): Article?

    @Query("SELECT * FROM articles WHERE category = :category ORDER BY name ASC")
    fun getByCategory(category: Category): LiveData<List<Article>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(article: Article)

    @Update
    suspend fun update(article: Article)

    @Delete
    suspend fun delete(article: Article)

    @Query("SELECT * FROM articles WHERE name LIKE '%' || :query || '%' OR brand LIKE '%' || :query || '%'")
    fun search(query: String): LiveData<List<Article>>
}

// ─── DAO Lots ─────────────────────────────────────────────────────────────────

@Dao
interface LotDao {
    @Query("SELECT * FROM lots WHERE articleBarcode = :barcode ORDER BY expirationDate ASC")
    fun getByArticle(barcode: String): LiveData<List<Lot>>

    @Query("SELECT * FROM lots WHERE articleBarcode = :barcode ORDER BY expirationDate ASC")
    suspend fun getByArticleSync(barcode: String): List<Lot>

    @Query("SELECT * FROM lots ORDER BY expirationDate ASC")
    fun getAll(): LiveData<List<Lot>>

    @Query("""
        SELECT * FROM lots 
        WHERE expirationDate <= :thresholdDate AND quantity > 0 
        ORDER BY expirationDate ASC
    """)
    fun getExpiringSoon(thresholdDate: Date): LiveData<List<Lot>>

    @Query("SELECT SUM(quantity) FROM lots WHERE articleBarcode = :barcode AND quantity > 0")
    suspend fun getTotalQuantity(barcode: String): Int?

    @Query("""
        SELECT MIN(expirationDate) FROM lots 
        WHERE articleBarcode = :barcode AND quantity > 0
    """)
    suspend fun getNearestExpiration(barcode: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(lot: Lot): Long

    @Update
    suspend fun update(lot: Lot)

    @Delete
    suspend fun delete(lot: Lot)

    @Query("UPDATE lots SET quantity = quantity - :consumed WHERE id = :lotId")
    suspend fun decreaseQuantity(lotId: Long, consumed: Int)

    @Query("SELECT * FROM lots WHERE id = :id")
    suspend fun getById(id: Long): Lot?

    @Query("""
        SELECT * FROM lots 
        WHERE articleBarcode = :barcode AND quantity > 0
        ORDER BY expirationDate ASC
        LIMIT 1
    """)
    suspend fun getOldestLot(barcode: String): Lot?  // FIFO
}

// ─── DAO Consommations ────────────────────────────────────────────────────────

@Dao
interface ConsumptionDao {
    @Query("SELECT * FROM consumptions WHERE articleBarcode = :barcode ORDER BY date DESC")
    fun getByArticle(barcode: String): LiveData<List<Consumption>>

    @Query("""
        SELECT * FROM consumptions 
        WHERE date >= :from AND date <= :to
        ORDER BY date DESC
    """)
    fun getInPeriod(from: Date, to: Date): LiveData<List<Consumption>>

    @Query("""
        SELECT SUM(quantity) FROM consumptions 
        WHERE articleBarcode = :barcode 
        AND date >= :from AND date <= :to
        AND isWaste = 0
    """)
    suspend fun getTotalConsumed(barcode: String, from: Date, to: Date): Double?

    @Query("""
        SELECT SUM(quantity) FROM consumptions 
        WHERE articleBarcode = :barcode AND isWaste = 1
        AND date >= :from
    """)
    suspend fun getTotalWaste(barcode: String, from: Date): Double?

    @Query("""
        SELECT * FROM consumptions 
        WHERE articleBarcode = :barcode 
        ORDER BY date DESC LIMIT 52
    """)
    suspend fun getLast52Weeks(barcode: String): List<Consumption>

    @Insert
    suspend fun insert(consumption: Consumption)

    @Query("SELECT COUNT(*) FROM consumptions WHERE articleBarcode = :barcode")
    suspend fun getCount(barcode: String): Int

    @Query("""
        SELECT articleBarcode, SUM(quantity) as total
        FROM consumptions 
        WHERE date >= :from AND isWaste = 0
        GROUP BY articleBarcode
        ORDER BY total DESC
        LIMIT 10
    """)
    suspend fun getTopConsumed(from: Date): List<ArticleConsumption>
}

data class ArticleConsumption(
    val articleBarcode: String,
    val total: Double
)

// ─── DAO Réapprovisionnements ─────────────────────────────────────────────────

@Dao
interface ReorderDao {
    @Query("SELECT * FROM reorders WHERE isReceived = 0 ORDER BY orderedDate DESC")
    fun getPending(): LiveData<List<Reorder>>

    @Query("SELECT * FROM reorders ORDER BY orderedDate DESC")
    fun getAll(): LiveData<List<Reorder>>

    @Insert
    suspend fun insert(reorder: Reorder): Long

    @Update
    suspend fun update(reorder: Reorder)

    @Query("UPDATE reorders SET isReceived = 1, receivedDate = :date WHERE id = :id")
    suspend fun markReceived(id: Long, date: Date)
}

package com.familystock.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.familystock.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

@Database(
    entities = [Article::class, Lot::class, Consumption::class, Reorder::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun articleDao(): ArticleDao
    abstract fun lotDao(): LotDao
    abstract fun consumptionDao(): ConsumptionDao
    abstract fun reorderDao(): ReorderDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "familystock.db"
                )
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        INSTANCE?.let { database ->
                            CoroutineScope(Dispatchers.IO).launch {
                                populateSampleData(database)
                            }
                        }
                    }
                })
                .build().also { INSTANCE = it }
            }
        }

        private suspend fun populateSampleData(db: AppDatabase) {
            val articleDao = db.articleDao()
            val lotDao = db.lotDao()

            val sampleArticles = listOf(
                Article(
                    barcode = "3017620422003",
                    name = "Nutella",
                    brand = "Ferrero",
                    category = Category.DRY_GOODS,
                    unit = "g",
                    packageSize = 400.0,
                    weeklyConsumptionAdult = 0.5,
                    weeklyConsumptionChild = 1.0,
                    minStock = 1, targetStock = 3,
                    shelfLifeDays = 365
                ),
                Article(
                    barcode = "3228857000166",
                    name = "Lait demi-écrémé",
                    brand = "Lactel",
                    category = Category.DAIRY,
                    unit = "L",
                    packageSize = 1.0,
                    weeklyConsumptionAdult = 1.0,
                    weeklyConsumptionChild = 2.0,
                    minStock = 3, targetStock = 8,
                    shelfLifeDays = 10
                ),
                Article(
                    barcode = "3560070976836",
                    name = "Pain de mie",
                    brand = "Harry's",
                    category = Category.BAKERY,
                    unit = "g",
                    packageSize = 500.0,
                    weeklyConsumptionAdult = 1.5,
                    weeklyConsumptionChild = 1.0,
                    minStock = 1, targetStock = 3,
                    shelfLifeDays = 10
                ),
                Article(
                    barcode = "5449000000996",
                    name = "Coca-Cola",
                    brand = "Coca-Cola",
                    category = Category.BEVERAGES,
                    unit = "L",
                    packageSize = 1.5,
                    weeklyConsumptionAdult = 1.0,
                    weeklyConsumptionChild = 0.5,
                    minStock = 2, targetStock = 6,
                    shelfLifeDays = 270
                ),
                Article(
                    barcode = "3168930010265",
                    name = "Pâtes fusilli",
                    brand = "Panzani",
                    category = Category.DRY_GOODS,
                    unit = "g",
                    packageSize = 500.0,
                    weeklyConsumptionAdult = 1.0,
                    weeklyConsumptionChild = 0.8,
                    minStock = 2, targetStock = 5,
                    shelfLifeDays = 730
                ),
                Article(
                    barcode = "3175681851737",
                    name = "Yaourt nature",
                    brand = "Danone",
                    category = Category.DAIRY,
                    unit = "unité",
                    packageSize = 1.0,
                    weeklyConsumptionAdult = 5.0,
                    weeklyConsumptionChild = 4.0,
                    minStock = 4, targetStock = 16,
                    shelfLifeDays = 21
                )
            )

            sampleArticles.forEach { articleDao.insert(it) }

            // Créer quelques lots exemples
            val now = Calendar.getInstance()

            fun addDays(days: Int): Date {
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, days)
                return cal.time
            }

            val sampleLots = listOf(
                Lot(articleBarcode = "3228857000166", quantity = 4, expirationDate = addDays(5)),
                Lot(articleBarcode = "3228857000166", quantity = 4, expirationDate = addDays(12)),
                Lot(articleBarcode = "3017620422003", quantity = 2, expirationDate = addDays(200)),
                Lot(articleBarcode = "3560070976836", quantity = 1, expirationDate = addDays(3)),
                Lot(articleBarcode = "5449000000996", quantity = 6, expirationDate = addDays(150)),
                Lot(articleBarcode = "3168930010265", quantity = 3, expirationDate = addDays(400)),
                Lot(articleBarcode = "3175681851737", quantity = 8, expirationDate = addDays(14))
            )

            sampleLots.forEach { lotDao.insert(it) }
        }
    }
}

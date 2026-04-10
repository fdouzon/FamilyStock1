package com.familystock.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.util.Date

// ─── Convertisseurs Room ───────────────────────────────────────────────────────

class Converters {
    @TypeConverter fun fromTimestamp(value: Long?): Date? = value?.let { Date(it) }
    @TypeConverter fun dateToTimestamp(date: Date?): Long? = date?.time
    @TypeConverter fun fromList(value: String?): List<String> =
        value?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
    @TypeConverter fun toList(list: List<String>?): String = list?.joinToString(",") ?: ""
}

// ─── Article (produit identifié par code-barres) ──────────────────────────────

@Entity(tableName = "articles")
data class Article(
    @PrimaryKey val barcode: String,
    val name: String,
    val brand: String = "",
    val category: Category = Category.OTHER,
    val imageUrl: String = "",
    val imageLocalPath: String = "",
    val unit: String = "unité",          // "g", "ml", "unité", "kg", "L"
    val packageSize: Double = 1.0,       // taille d'un paquet (ex: 500 pour 500g)
    val weeklyConsumptionAdult: Double = 0.0,   // consommation hebdo par adulte
    val weeklyConsumptionChild: Double = 0.0,   // consommation hebdo par enfant
    val minStock: Int = 1,               // stock minimum déclenchant une alerte
    val targetStock: Int = 3,            // stock cible
    val shelfLifeDays: Int = 365,        // durée de vie en jours après ouverture
    val notes: String = "",
    val lastUpdated: Date = Date()
)

enum class Category(val label: String, val emoji: String) {
    FRUITS_VEGETABLES("Fruits & Légumes", "🥦"),
    DAIRY("Produits laitiers", "🥛"),
    MEAT_FISH("Viandes & Poissons", "🥩"),
    BAKERY("Boulangerie", "🍞"),
    CANNED("Conserves", "🥫"),
    DRY_GOODS("Épicerie sèche", "🌾"),
    FROZEN("Surgelés", "❄️"),
    BEVERAGES("Boissons", "🍶"),
    CONDIMENTS("Condiments", "🧂"),
    HYGIENE("Hygiène", "🧴"),
    OTHER("Autre", "📦")
}

// ─── Lot (une instance physique dans le stock) ────────────────────────────────

@Entity(tableName = "lots")
data class Lot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val articleBarcode: String,
    val quantity: Int = 1,               // nombre de paquets
    val purchaseDate: Date = Date(),
    val expirationDate: Date,
    val location: String = "Garde-manger",  // emplacement physique
    val isOpened: Boolean = false,
    val openedDate: Date? = null,
    val notes: String = ""
)

// ─── Consommation (événement de consommation) ─────────────────────────────────

@Entity(tableName = "consumptions")
data class Consumption(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val articleBarcode: String,
    val lotId: Long? = null,
    val quantity: Double = 1.0,
    val date: Date = Date(),
    val isWaste: Boolean = false,        // gaspillage (périmé)
    val notes: String = ""
)

// ─── Réapprovisionnement ──────────────────────────────────────────────────────

@Entity(tableName = "reorders")
data class Reorder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val articleBarcode: String,
    val quantity: Int,
    val orderedDate: Date = Date(),
    val receivedDate: Date? = null,
    val isReceived: Boolean = false,
    val notes: String = ""
)

// ─── Famille ─────────────────────────────────────────────────────────────────

data class FamilyConfig(
    val adults: Int = 2,
    val children: Int = 2,
    val childrenAges: List<Int> = emptyList()
) {
    val totalMembers get() = adults + children
    val consumptionFactor get() = adults + (children * 0.6)  // enfant = 60% adulte
}

// ─── ViewModel states ─────────────────────────────────────────────────────────

data class StockItem(
    val article: Article,
    val lots: List<Lot>,
    val totalQuantity: Int,
    val nearestExpiration: Date?,
    val daysUntilExpiration: Int?,
    val weeklyNeeds: Double,
    val autonomyWeeks: Double,
    val status: StockStatus
)

enum class StockStatus {
    CRITICAL,    // stock = 0 ou inférieur au minimum
    LOW,         // stock faible
    EXPIRING,    // expire dans les 7 jours
    OK,          // tout va bien
    ABUNDANT     // stock très élevé
}

data class ConsumptionStats(
    val articleBarcode: String,
    val weeklyAverage: Double,
    val monthlyTotal: Double,
    val wastePercentage: Double,
    val trend: Double  // positif = augmentation, négatif = réduction
)

data class OpenFoodFactsProduct(
    val code: String = "",
    val product_name: String = "",
    val brands: String = "",
    val categories: String = "",
    val image_url: String = "",
    val quantity: String = "",
    val nutriments: Map<String, Any> = emptyMap()
)

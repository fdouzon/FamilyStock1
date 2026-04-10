package com.familystock.data.repository

import com.google.gson.annotations.SerializedName
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

// ─── API Response Models ──────────────────────────────────────────────────────

data class OFFResponse(
    val status: Int,
    val product: OFFProduct? = null
)

data class OFFProduct(
    val code: String = "",
    @SerializedName("product_name") val productName: String = "",
    @SerializedName("product_name_fr") val productNameFr: String = "",
    val brands: String = "",
    val categories: String = "",
    @SerializedName("categories_tags") val categoriesTags: List<String> = emptyList(),
    @SerializedName("image_url") val imageUrl: String = "",
    @SerializedName("image_front_url") val imageFrontUrl: String = "",
    val quantity: String = "",
    @SerializedName("serving_size") val servingSize: String = "",
    val nutriments: Map<String, Any> = emptyMap(),
    @SerializedName("ingredients_text_fr") val ingredientsFr: String = ""
) {
    fun getBestName(): String = when {
        productNameFr.isNotBlank() -> productNameFr
        productName.isNotBlank() -> productName
        else -> ""
    }

    fun getBestImage(): String = when {
        imageFrontUrl.isNotBlank() -> imageFrontUrl
        imageUrl.isNotBlank() -> imageUrl
        else -> ""
    }
}

// ─── Retrofit Interface ───────────────────────────────────────────────────────

interface OpenFoodFactsApi {
    @GET("api/v0/product/{barcode}.json")
    suspend fun getProduct(@Path("barcode") barcode: String): OFFResponse
}

// ─── Repository ───────────────────────────────────────────────────────────────

class OpenFoodFactsRepository {

    private val api: OpenFoodFactsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://world.openfoodfacts.org/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenFoodFactsApi::class.java)
    }

    suspend fun fetchProduct(barcode: String): OFFProduct? {
        return try {
            val response = api.getProduct(barcode)
            if (response.status == 1) response.product else null
        } catch (e: Exception) {
            null
        }
    }
}

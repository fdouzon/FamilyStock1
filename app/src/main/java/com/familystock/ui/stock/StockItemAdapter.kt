package com.familystock.ui.stock

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.familystock.R
import com.familystock.data.model.StockItem
import com.familystock.data.model.StockStatus
import com.familystock.databinding.ItemStockBinding
import java.text.SimpleDateFormat
import java.util.Locale

class StockItemAdapter(
    private val onClick: (StockItem) -> Unit
) : ListAdapter<StockItem, StockItemAdapter.ViewHolder>(DiffCallback) {

    private val dateFormat = SimpleDateFormat("dd/MM/yy", Locale.FRENCH)

    inner class ViewHolder(val binding: ItemStockBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemStockBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = currentList[position]
        with(holder.binding) {
            val ctx = holder.itemView.context

            // Infos article
            tvName.text = item.article.name
            tvBrand.text = item.article.brand.ifBlank { item.article.category.label }
            tvCategory.text = item.article.category.emoji

            // Image
            if (item.article.imageUrl.isNotBlank()) {
                ivProduct.load(item.article.imageUrl) {
                    crossfade(true)
                    placeholder(R.drawable.ic_food_placeholder)
                    error(R.drawable.ic_food_placeholder)
                }
            } else {
                ivProduct.setImageResource(R.drawable.ic_food_placeholder)
            }

            // Stock
            tvQuantity.text = "${item.totalQuantity} ${item.article.unit}"

            // Autonomie
            val autonomyText = when {
                item.weeklyNeeds <= 0 -> "∞"
                item.autonomyWeeks == Double.MAX_VALUE -> "∞"
                item.autonomyWeeks < 1.0 -> "< 1 sem."
                else -> "%.1f sem.".format(item.autonomyWeeks)
            }
            tvAutonomy.text = "⏱ $autonomyText"

            // Expiration
            item.nearestExpiration?.let { exp ->
                tvExpiration.text = "📅 ${dateFormat.format(exp)}"
            } ?: run { tvExpiration.text = "" }

            // Status badge
            val (color, bgColor) = when (item.status) {
                StockStatus.CRITICAL -> Pair(R.color.error, R.color.error_light)
                StockStatus.EXPIRING -> Pair(R.color.warning, R.color.warning_light_bg)
                StockStatus.LOW -> Pair(R.color.warning_light, R.color.warning_light_bg)
                StockStatus.OK -> Pair(R.color.success, R.color.success_light)
                StockStatus.ABUNDANT -> Pair(R.color.info, R.color.info_light)
            }
            tvStatus.setTextColor(ContextCompat.getColor(ctx, color))
            tvStatus.text = when (item.status) {
                StockStatus.CRITICAL -> "⛔ CRITIQUE"
                StockStatus.EXPIRING -> "⏰ EXPIRE"
                StockStatus.LOW -> "⚠️ BAS"
                StockStatus.OK -> "✅ OK"
                StockStatus.ABUNDANT -> "📦 ABONDANT"
            }

            // Barre de progression autonomie
            val progress = when {
                item.autonomyWeeks == Double.MAX_VALUE -> 100
                else -> (item.autonomyWeeks.coerceAtMost(4.0) / 4.0 * 100).toInt()
            }
            progressAutonomy.progress = progress
            progressAutonomy.setIndicatorColor(ContextCompat.getColor(ctx, color))

            root.setOnClickListener { onClick(item) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<StockItem>() {
        override fun areItemsTheSame(a: StockItem, b: StockItem) =
            a.article.barcode == b.article.barcode
        override fun areContentsTheSame(a: StockItem, b: StockItem) =
            a == b
    }
}

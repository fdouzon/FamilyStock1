package com.familystock.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.familystock.R
import com.familystock.data.model.StockItem
import com.familystock.data.model.StockStatus
import com.familystock.databinding.ItemAlertBinding
import java.text.SimpleDateFormat
import java.util.Locale

class AlertAdapter(
    private val items: List<StockItem>,
    private val onClick: (StockItem) -> Unit
) : RecyclerView.Adapter<AlertAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("dd/MM", Locale.FRENCH)

    inner class ViewHolder(val binding: ItemAlertBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemAlertBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        with(holder.binding) {
            tvName.text = item.article.name
            tvBrand.text = item.article.brand.ifBlank { item.article.category.label }
            tvQuantity.text = "${item.totalQuantity} ${item.article.unit}"

            val ctx = holder.itemView.context
            when (item.status) {
                StockStatus.CRITICAL -> {
                    tvStatus.text = "⛔ CRITIQUE"
                    tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.error))
                    tvDetail.text = "Stock insuffisant (min: ${item.article.minStock})"
                    cardAlert.strokeColor = ContextCompat.getColor(ctx, R.color.error)
                }
                StockStatus.EXPIRING -> {
                    tvStatus.text = "⏰ EXPIRE BIENTÔT"
                    tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.warning))
                    val exp = item.nearestExpiration?.let { dateFormat.format(it) } ?: "?"
                    tvDetail.text = "Expire le $exp (${item.daysUntilExpiration} j)"
                    cardAlert.strokeColor = ContextCompat.getColor(ctx, R.color.warning)
                }
                StockStatus.LOW -> {
                    tvStatus.text = "⚠️ STOCK BAS"
                    tvStatus.setTextColor(ContextCompat.getColor(ctx, R.color.warning_light))
                    tvDetail.text = "%.1f semaines d'autonomie".format(item.autonomyWeeks)
                    cardAlert.strokeColor = ContextCompat.getColor(ctx, R.color.warning_light)
                }
                else -> {}
            }

            tvCategory.text = item.article.category.emoji
            root.setOnClickListener { onClick(item) }
        }
    }
}

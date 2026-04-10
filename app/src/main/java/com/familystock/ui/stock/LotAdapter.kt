package com.familystock.ui.stock

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.familystock.R
import com.familystock.data.model.Lot
import com.familystock.databinding.ItemLotBinding
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

class LotAdapter(
    private val lots: List<Lot>,
    private val onDelete: (Lot) -> Unit
) : RecyclerView.Adapter<LotAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.FRENCH)

    inner class ViewHolder(val binding: ItemLotBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemLotBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun getItemCount() = lots.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val lot = lots[position]
        val ctx = holder.itemView.context
        with(holder.binding) {
            tvLotQuantity.text = "${lot.quantity} unité(s)"
            tvLotLocation.text = "📍 ${lot.location}"
            tvLotPurchase.text = "Acheté: ${dateFormat.format(lot.purchaseDate)}"

            val daysLeft = TimeUnit.MILLISECONDS.toDays(
                lot.expirationDate.time - System.currentTimeMillis()
            )
            tvLotExpiry.text = "Exp: ${dateFormat.format(lot.expirationDate)}"

            val color = when {
                daysLeft <= 3 -> R.color.error
                daysLeft <= 7 -> R.color.warning
                daysLeft <= 30 -> R.color.warning_light
                else -> R.color.success
            }
            tvDaysLeft.text = "$daysLeft j"
            tvDaysLeft.setTextColor(ContextCompat.getColor(ctx, color))

            // FIFO badge pour le premier lot
            if (position == 0) {
                tvFifo.visibility = android.view.View.VISIBLE
                tvFifo.text = "🥇 FIFO"
            } else {
                tvFifo.visibility = android.view.View.GONE
            }

            btnDeleteLot.setOnClickListener { onDelete(lot) }
        }
    }
}

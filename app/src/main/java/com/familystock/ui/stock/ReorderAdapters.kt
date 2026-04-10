package com.familystock.ui.stock

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.familystock.data.model.Article
import com.familystock.data.model.Reorder
import com.familystock.databinding.ItemReorderSuggestionBinding
import com.familystock.databinding.ItemPendingReorderBinding
import java.text.SimpleDateFormat
import java.util.Locale

// ─── Suggestions de réapprovisionnement ──────────────────────────────────────

class ReorderSuggestionAdapter(
    private val items: List<Pair<Article, Int>>,
    private val onOrder: (Article, Int) -> Unit
) : RecyclerView.Adapter<ReorderSuggestionAdapter.ViewHolder>() {

    inner class ViewHolder(val binding: ItemReorderSuggestionBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemReorderSuggestionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val (article, qty) = items[position]
        with(holder.binding) {
            tvSuggestName.text = article.name
            tvSuggestBrand.text = article.brand.ifBlank { article.category.label }
            tvSuggestCategory.text = article.category.emoji
            tvSuggestQty.text = "Commander: $qty ${article.unit}"
            tvSuggestTarget.text = "Stock cible: ${article.targetStock}"

            // Ajustement quantité
            var currentQty = qty
            tvQtyAdjust.text = currentQty.toString()

            btnMinus.setOnClickListener {
                if (currentQty > 1) {
                    currentQty--
                    tvQtyAdjust.text = currentQty.toString()
                }
            }
            btnPlus.setOnClickListener {
                currentQty++
                tvQtyAdjust.text = currentQty.toString()
            }

            btnOrderItem.setOnClickListener { onOrder(article, currentQty) }
        }
    }
}

// ─── Commandes en attente ─────────────────────────────────────────────────────

class PendingReorderAdapter(
    private val items: List<Reorder>,
    private val onReceived: (Reorder) -> Unit
) : RecyclerView.Adapter<PendingReorderAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.FRENCH)

    inner class ViewHolder(val binding: ItemPendingReorderBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemPendingReorderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val reorder = items[position]
        with(holder.binding) {
            tvPendingBarcode.text = reorder.articleBarcode
            tvPendingQty.text = "Qté: ${reorder.quantity}"
            tvPendingDate.text = "Commandé: ${dateFormat.format(reorder.orderedDate)}"
            tvPendingNotes.text = reorder.notes.ifBlank { "—" }

            btnMarkReceived.setOnClickListener { onReceived(reorder) }
        }
    }
}

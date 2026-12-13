package com.example.accountingprogram.ui.charts

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.accountingprogram.databinding.ItemChartBreakdownBinding
import com.example.accountingprogram.ui.ChartBreakdownItem
import com.example.accountingprogram.util.CategoryIconCatalog
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.UiMotion.animateProgressTo

class ChartBreakdownAdapter(
    private val onItemClick: (ChartBreakdownItem) -> Unit = {}
) : ListAdapter<ChartBreakdownItem, ChartBreakdownAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemChartBreakdownBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onItemClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        private val binding: ItemChartBreakdownBinding,
        private val onItemClick: (ChartBreakdownItem) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ChartBreakdownItem) {
            val softBg = ColorUtils.setAlphaComponent(item.colorInt, 38)
            binding.iconBg.backgroundTintList = ColorStateList.valueOf(softBg)
            binding.ivIcon.setImageResource(CategoryIconCatalog.iconResForKey(item.iconKey))
            binding.ivIcon.imageTintList = ColorStateList.valueOf(item.colorInt)

            binding.tvLabel.text = item.label
            binding.tvPercent.text = Formatters.formatPercent(item.percentage)
            binding.tvAmount.text = Formatters.formatCurrency(item.amountCents)
            binding.tvSubtitle.text = item.subtitle

            val barColor = if (item.budgetCents > 0L && item.amountCents > item.budgetCents) {
                0xFFC85A48.toInt()
            } else {
                item.colorInt
            }
            binding.progressShare.setIndicatorColor(barColor)
            binding.progressShare.animateProgressTo((item.percentage * 1000f).toInt().coerceIn(0, 1000))

            binding.root.setOnClickListener { onItemClick(item) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ChartBreakdownItem>() {
        override fun areItemsTheSame(
            oldItem: ChartBreakdownItem,
            newItem: ChartBreakdownItem
        ): Boolean = oldItem.id == newItem.id && oldItem.label == newItem.label

        override fun areContentsTheSame(
            oldItem: ChartBreakdownItem,
            newItem: ChartBreakdownItem
        ): Boolean = oldItem == newItem
    }
}

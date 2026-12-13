package com.example.accountingprogram.ui.transactions

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.accountingprogram.R
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import com.example.accountingprogram.databinding.ItemTransactionBinding
import com.example.accountingprogram.databinding.ItemTransactionDateHeaderBinding
import com.example.accountingprogram.util.CategoryIconCatalog
import com.example.accountingprogram.util.Formatters

sealed class TransactionListItem {
    data class DateHeader(
        val dayKey: String,
        val title: String,
        val subtotalText: String
    ) : TransactionListItem()

    data class Entry(
        val detail: TransactionWithDetails
    ) : TransactionListItem()
}

class TransactionAdapter(
    private val onItemClick: (TransactionWithDetails) -> Unit
) : ListAdapter<TransactionListItem, RecyclerView.ViewHolder>(DiffCallback) {

    fun getEntryAt(position: Int): TransactionWithDetails? {
        if (position !in 0 until itemCount) return null
        return (getItem(position) as? TransactionListItem.Entry)?.detail
    }

    fun submitTransactions(transactions: List<TransactionWithDetails>) {
        val grouped = mutableListOf<TransactionListItem>()
        val byDay = LinkedHashMap<String, MutableList<TransactionWithDetails>>()

        for (item in transactions) {
            val key = Formatters.formatDayGroupKey(item.transaction.timestampMillis)
            byDay.getOrPut(key) { mutableListOf() }.add(item)
        }

        for ((dayKey, list) in byDay) {
            var dayExpense = 0L
            var dayIncome = 0L
            var transferCount = 0
            for (tx in list) {
                when (tx.transaction.type) {
                    TransactionType.EXPENSE -> dayExpense += tx.transaction.amountCents
                    TransactionType.INCOME -> dayIncome += tx.transaction.amountCents
                    TransactionType.TRANSFER -> transferCount++
                }
            }
            val parts = mutableListOf<String>()
            if (dayExpense > 0L) parts.add("支 ${Formatters.formatCurrency(dayExpense)}")
            if (dayIncome > 0L) parts.add("收 ${Formatters.formatCurrency(dayIncome)}")
            if (parts.isEmpty() && transferCount > 0) parts.add("轉帳 $transferCount 筆")

            grouped.add(
                TransactionListItem.DateHeader(
                    dayKey = dayKey,
                    title = Formatters.formatDayHeader(list.first().transaction.timestampMillis),
                    subtotalText = parts.joinToString("  ·  ")
                )
            )
            for (tx in list) {
                grouped.add(TransactionListItem.Entry(tx))
            }
        }
        submitList(grouped)
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is TransactionListItem.DateHeader -> TYPE_HEADER
        is TransactionListItem.Entry -> TYPE_ENTRY
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HEADER -> HeaderViewHolder(
                ItemTransactionDateHeaderBinding.inflate(inflater, parent, false)
            )
            else -> EntryViewHolder(
                ItemTransactionBinding.inflate(inflater, parent, false),
                onItemClick
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is TransactionListItem.DateHeader -> (holder as HeaderViewHolder).bind(item)
            is TransactionListItem.Entry -> (holder as EntryViewHolder).bind(item.detail)
        }
    }

    class HeaderViewHolder(
        private val binding: ItemTransactionDateHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: TransactionListItem.DateHeader) {
            binding.tvDayTitle.text = item.title
            binding.tvDaySubtotal.text = item.subtotalText
        }
    }

    class EntryViewHolder(
        private val binding: ItemTransactionBinding,
        private val onItemClick: (TransactionWithDetails) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: TransactionWithDetails) {
            val ctx = binding.root.context
            val tx = item.transaction
            val category = item.category
            val account = item.account

            // Soft Japanese pastel halo behind tinted icon
            val softBg = ColorUtils.setAlphaComponent(category.colorInt, 38)
            binding.iconBg.backgroundTintList = ColorStateList.valueOf(softBg)
            binding.ivCategoryIcon.setImageResource(CategoryIconCatalog.iconResForKey(category.iconKey))
            binding.ivCategoryIcon.imageTintList = ColorStateList.valueOf(category.colorInt)

            binding.tvCategoryName.text = category.name
            binding.tvAccountBadge.text = if (tx.type == TransactionType.TRANSFER && item.toAccount != null) {
                "${account.name} → ${item.toAccount.name}"
            } else {
                account.name
            }

            val hasNote = tx.note.isNotBlank()
            binding.tvNote.isVisible = hasNote
            binding.tvNote.text = tx.note

            when (tx.type) {
                TransactionType.EXPENSE -> {
                    binding.tvAmount.text = Formatters.formatCurrency(-tx.amountCents)
                    binding.tvAmount.setTextColor(ContextCompat.getColor(ctx, R.color.expense_color))
                }
                TransactionType.INCOME -> {
                    binding.tvAmount.text = Formatters.formatCurrency(tx.amountCents, showPlusSign = true)
                    binding.tvAmount.setTextColor(ContextCompat.getColor(ctx, R.color.income_color))
                }
                TransactionType.TRANSFER -> {
                    binding.tvAmount.text = Formatters.formatCurrency(tx.amountCents)
                    binding.tvAmount.setTextColor(ContextCompat.getColor(ctx, R.color.account_bank))
                }
            }

            binding.root.setOnClickListener { onItemClick(item) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<TransactionListItem>() {
        override fun areItemsTheSame(
            oldItem: TransactionListItem,
            newItem: TransactionListItem
        ): Boolean = when {
            oldItem is TransactionListItem.DateHeader && newItem is TransactionListItem.DateHeader ->
                oldItem.dayKey == newItem.dayKey
            oldItem is TransactionListItem.Entry && newItem is TransactionListItem.Entry ->
                oldItem.detail.transaction.id == newItem.detail.transaction.id
            else -> false
        }

        override fun areContentsTheSame(
            oldItem: TransactionListItem,
            newItem: TransactionListItem
        ): Boolean = oldItem == newItem
    }

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_ENTRY = 1
    }
}

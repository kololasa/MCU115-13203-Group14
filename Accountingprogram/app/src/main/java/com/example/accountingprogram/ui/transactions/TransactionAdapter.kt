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
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import com.example.accountingprogram.databinding.ItemTransactionBinding
import com.example.accountingprogram.databinding.ItemTransactionDateHeaderBinding
import com.example.accountingprogram.util.CategoryIconCatalog
import com.example.accountingprogram.util.Formatters

enum class GroupPosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM
}

sealed class TransactionListItem {
    data class DateHeader(
        val dayKey: String,
        val summaryLine: String
    ) : TransactionListItem()

    data class Entry(
        val detail: TransactionWithDetails,
        val position: GroupPosition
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
            for (tx in list) {
                when (tx.transaction.type) {
                    TransactionType.EXPENSE -> dayExpense += tx.transaction.amountCents
                    TransactionType.INCOME -> dayIncome += tx.transaction.amountCents
                    TransactionType.TRANSFER -> Unit
                }
            }
            val dayTitle = Formatters.formatDayHeader(list.first().transaction.timestampMillis)
            val summaryLine = "$dayTitle · 支出 ${Formatters.formatCurrency(dayExpense)} · 收入 ${Formatters.formatCurrency(dayIncome)}"

            grouped.add(TransactionListItem.DateHeader(dayKey, summaryLine))

            list.forEachIndexed { idx, tx ->
                val pos = when {
                    list.size == 1 -> GroupPosition.SINGLE
                    idx == 0 -> GroupPosition.TOP
                    idx == list.lastIndex -> GroupPosition.BOTTOM
                    else -> GroupPosition.MIDDLE
                }
                grouped.add(TransactionListItem.Entry(tx, pos))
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
            is TransactionListItem.Entry -> (holder as EntryViewHolder).bind(item.detail, item.position)
        }
    }

    class HeaderViewHolder(
        private val binding: ItemTransactionDateHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: TransactionListItem.DateHeader) {
            binding.tvDaySummary.text = item.summaryLine
        }
    }

    class EntryViewHolder(
        private val binding: ItemTransactionBinding,
        private val onItemClick: (TransactionWithDetails) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: TransactionWithDetails, groupPosition: GroupPosition) {
            val ctx = binding.root.context
            val tx = item.transaction
            val category = item.category
            val account = item.account

            val bgRes = when (groupPosition) {
                GroupPosition.SINGLE -> R.drawable.bg_card_group_single
                GroupPosition.TOP -> R.drawable.bg_card_group_top
                GroupPosition.MIDDLE -> R.drawable.bg_card_group_mid
                GroupPosition.BOTTOM -> R.drawable.bg_card_group_bottom
            }
            binding.rowCardContainer.setBackgroundResource(bgRes)
            binding.rowInnerDivider.isVisible =
                groupPosition == GroupPosition.TOP || groupPosition == GroupPosition.MIDDLE

            // Semantic tinted circular badge matching Mockup 1
            val semanticAccent = when (tx.type) {
                TransactionType.EXPENSE -> ContextCompat.getColor(ctx, R.color.expense_color)
                TransactionType.INCOME -> ContextCompat.getColor(ctx, R.color.income_color)
                TransactionType.TRANSFER -> ContextCompat.getColor(ctx, R.color.account_bank)
            }
            val softHalo = ColorUtils.setAlphaComponent(semanticAccent, 30)
            binding.iconBg.backgroundTintList = ColorStateList.valueOf(softHalo)
            binding.ivCategoryIcon.setImageResource(CategoryIconCatalog.iconResForKey(category.iconKey))
            binding.ivCategoryIcon.imageTintList = ColorStateList.valueOf(semanticAccent)

            binding.tvPrimaryTitle.text = if (tx.note.isNotBlank()) {
                "${category.name} - ${tx.note}"
            } else {
                category.name
            }

            val baseSubtitle = if (tx.type == TransactionType.TRANSFER && item.toAccount != null) {
                "${account.name} → ${item.toAccount.name}"
            } else {
                account.name.ifBlank { shortAccountName(account.type) }
            }
            binding.tvAccountSubtitle.text = if (!tx.invoiceNumber.isNullOrBlank()) {
                "$baseSubtitle · 發票 ${tx.invoiceNumber}"
            } else {
                baseSubtitle
            }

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

        private fun shortAccountName(type: AccountType): String = when (type) {
            AccountType.BANK -> "銀行"
            AccountType.CASH -> "現金"
            AccountType.COINS -> "零錢"
            AccountType.EWALLET -> "電支"
            AccountType.CREDIT_CARD -> "信用卡"
            AccountType.INVESTMENT -> "投資"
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

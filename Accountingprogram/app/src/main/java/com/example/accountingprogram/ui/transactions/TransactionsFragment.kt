package com.example.accountingprogram.ui.transactions

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.accountingprogram.R
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.data.TransactionWithDetails
import com.example.accountingprogram.databinding.FragmentTransactionsBinding
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.entry.AddEditTransactionBottomSheet
import com.example.accountingprogram.ui.settings.ReminderSettingsBottomSheet
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.UiMotion
import com.example.accountingprogram.util.UiMotion.animateCurrencyTo
import com.example.accountingprogram.util.UiMotion.animateProgressTo
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick
import com.example.accountingprogram.util.UiMotion.popBounce
import com.example.accountingprogram.util.UiMotion.slideHint
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class TransactionsFragment : Fragment() {

    private enum class ListFilter {
        ALL,
        BANK,
        CASH,
        COINS,
        EXPENSE,
        INCOME,
        TRANSFER
    }

    private var _binding: FragmentTransactionsBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AccountingViewModel
    private lateinit var adapter: TransactionAdapter

    private val searchQuery = MutableStateFlow("")
    private val activeFilter = MutableStateFlow(ListFilter.ALL)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTransactionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[AccountingViewModel::class.java]

        adapter = TransactionAdapter { item ->
            AddEditTransactionBottomSheet.newEditInstance(item.transaction)
                .show(parentFragmentManager, AddEditTransactionBottomSheet.TAG)
        }

        binding.rvTransactions.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTransactions.adapter = adapter
        attachSwipeToDelete()

        listOf(
            binding.btnPrevMonth,
            binding.btnNextMonth,
            binding.btnToday,
            binding.btnSearch,
            binding.btnReminder
        ).forEach { it.attachBouncePress(0.90f) }

        binding.btnPrevMonth.setOnClickListener { v ->
            v.hapticTick()
            binding.tvYearMonth.slideHint(-1)
            viewModel.previousMonth()
        }
        binding.btnNextMonth.setOnClickListener { v ->
            v.hapticTick()
            binding.tvYearMonth.slideHint(1)
            viewModel.nextMonth()
        }
        binding.btnToday.setOnClickListener { v ->
            v.hapticTick()
            v.popBounce(1.06f)
            viewModel.resetToCurrentMonth()
        }
        binding.tvYearMonth.setOnClickListener { v ->
            v.hapticTick()
            showYearMonthPickerDialog()
        }
        binding.layoutBudgetBlock.setOnClickListener { v ->
            v.hapticTick()
            showBudgetDialog()
        }

        binding.btnReminder.setOnClickListener { v ->
            v.hapticTick()
            if (parentFragmentManager.findFragmentByTag(ReminderSettingsBottomSheet.TAG) == null) {
                ReminderSettingsBottomSheet.newInstance()
                    .show(parentFragmentManager, ReminderSettingsBottomSheet.TAG)
            }
        }

        setupSearchAndFilter()
        observeState()
    }

    private fun setupSearchAndFilter() {
        binding.btnSearch.setOnClickListener { v ->
            v.hapticTick()
            UiMotion.beginSmoothLayoutTransition(binding.root, 200L)
            val nowVisible = !binding.layoutSearchPanel.isVisible
            binding.layoutSearchPanel.isVisible = nowVisible
            if (!nowVisible) {
                binding.etSearchQuery.setText("")
                searchQuery.value = ""
                activeFilter.value = ListFilter.ALL
                refreshFilterPills()
            }
            updateSearchButtonTint()
        }

        binding.btnClearSearch.setOnClickListener {
            binding.etSearchQuery.setText("")
        }

        binding.etSearchQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString().orEmpty()
                searchQuery.value = text
                binding.btnClearSearch.isVisible = text.isNotEmpty()
                updateSearchButtonTint()
            }
        })

        val filterMap = mapOf(
            binding.filterAll to ListFilter.ALL,
            binding.filterBank to ListFilter.BANK,
            binding.filterCash to ListFilter.CASH,
            binding.filterCoins to ListFilter.COINS,
            binding.filterExpense to ListFilter.EXPENSE,
            binding.filterIncome to ListFilter.INCOME,
            binding.filterTransfer to ListFilter.TRANSFER
        )
        filterMap.forEach { (pill, filter) ->
            pill.attachBouncePress(0.93f)
            pill.setOnClickListener { v ->
                v.hapticTick()
                v.popBounce(1.05f)
                activeFilter.value = filter
                refreshFilterPills()
                updateSearchButtonTint()
            }
        }
        refreshFilterPills()
    }

    private fun refreshFilterPills() {
        val ctx = requireContext()
        val selected = activeFilter.value
        val activeBg = ContextCompat.getColor(ctx, R.color.brand_primary)
        val activeText = ContextCompat.getColor(ctx, R.color.brand_on_primary)
        val inactiveBg = ContextCompat.getColor(ctx, R.color.card_surface_subtle)
        val inactiveText = ContextCompat.getColor(ctx, R.color.text_secondary)
        val radius = 16f * resources.displayMetrics.density

        fun style(view: TextView, isActive: Boolean) {
            view.background = GradientDrawable().apply {
                cornerRadius = radius
                setColor(if (isActive) activeBg else inactiveBg)
            }
            view.setTextColor(if (isActive) activeText else inactiveText)
            view.setTypeface(null, if (isActive) Typeface.BOLD else Typeface.NORMAL)
        }

        style(binding.filterAll, selected == ListFilter.ALL)
        style(binding.filterBank, selected == ListFilter.BANK)
        style(binding.filterCash, selected == ListFilter.CASH)
        style(binding.filterCoins, selected == ListFilter.COINS)
        style(binding.filterExpense, selected == ListFilter.EXPENSE)
        style(binding.filterIncome, selected == ListFilter.INCOME)
        style(binding.filterTransfer, selected == ListFilter.TRANSFER)
    }

    private fun updateSearchButtonTint() {
        val ctx = requireContext()
        val isActive = binding.layoutSearchPanel.isVisible ||
            searchQuery.value.isNotBlank() ||
            activeFilter.value != ListFilter.ALL
        val iconColor = ContextCompat.getColor(
            ctx,
            if (isActive) R.color.expense_color else R.color.brand_primary
        )
        binding.btnSearch.imageTintList = ColorStateList.valueOf(iconColor)
    }

    private fun attachSwipeToDelete() {
        val ctx = requireContext()
        val deleteBgColor = ContextCompat.getColor(ctx, R.color.expense_color)
        val deleteIcon = ContextCompat.getDrawable(ctx, R.drawable.ic_delete)?.mutate()?.apply {
            setTint(Color.WHITE)
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = deleteBgColor }
        val density = resources.displayMetrics.density
        val cornerRadius = 18f * density
        val iconSize = (24 * density).toInt()
        val iconMargin = (20 * density).toInt()

        val callback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun getSwipeDirs(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ): Int {
                return if (viewHolder is TransactionAdapter.EntryViewHolder) {
                    ItemTouchHelper.LEFT
                } else {
                    0
                }
            }

            override fun onChildDraw(
                c: Canvas,
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                if (dX < 0f) {
                    val itemView = viewHolder.itemView
                    val marginV = (4 * density)
                    val rect = RectF(
                        itemView.right + dX,
                        itemView.top + marginV,
                        itemView.right.toFloat(),
                        itemView.bottom - marginV
                    )
                    c.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)

                    deleteIcon?.let { icon ->
                        val iconTop = itemView.top + (itemView.height - iconSize) / 2
                        val iconRight = itemView.right - iconMargin
                        val iconLeft = iconRight - iconSize
                        if (itemView.right + dX < iconLeft) {
                            icon.setBounds(iconLeft, iconTop, iconRight, iconTop + iconSize)
                            icon.draw(c)
                        }
                    }
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val deleted = adapter.getEntryAt(position) ?: return
                viewModel.deleteTransaction(deleted.transaction.id)

                val label = "${deleted.category.name} ${Formatters.formatCurrency(deleted.transaction.amountCents)}"
                val anchor = requireActivity().findViewById<View>(R.id.fab_quick_add)
                Snackbar.make(
                    binding.root,
                    getString(R.string.deleted_snackbar, label),
                    Snackbar.LENGTH_LONG
                )
                    .setAnchorView(anchor)
                    .setAction(R.string.undo) {
                        viewModel.restoreTransaction(deleted.transaction)
                    }
                    .show()
            }
        }
        ItemTouchHelper(callback).attachToRecyclerView(binding.rvTransactions)
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.accounts.collect { accounts ->
                        val byType = accounts.associateBy { it.type }
                        binding.tvMiniBank.animateCurrencyTo(byType[AccountType.BANK]?.balanceCents ?: 0L)
                        binding.tvMiniCash.animateCurrencyTo(byType[AccountType.CASH]?.balanceCents ?: 0L)
                        binding.tvMiniCoins.animateCurrencyTo(byType[AccountType.COINS]?.balanceCents ?: 0L)
                    }
                }
                launch {
                    viewModel.reminderState.collect { reminder ->
                        val ctx = requireContext()
                        val iconColor = ContextCompat.getColor(
                            ctx,
                            if (reminder.enabled) R.color.income_color else R.color.brand_primary
                        )
                        binding.btnReminder.imageTintList = ColorStateList.valueOf(iconColor)
                    }
                }
                launch {
                    viewModel.selectedYearMonth.collect { ym ->
                        binding.tvYearMonth.text = Formatters.formatYearMonth(ym.year, ym.month)
                        val (curY, curM) = Formatters.currentYearMonth()
                        binding.btnToday.isVisible = (ym.year != curY || ym.month != curM)
                    }
                }
                launch {
                    combine(
                        viewModel.monthlySummary,
                        viewModel.monthlyBudgetCents
                    ) { summary, budgetCents ->
                        summary to budgetCents
                    }.collect { (summary, budgetCents) ->
                        binding.tvMonthlyExpense.animateCurrencyTo(summary.totalExpenseCents, suffix = " ↓")
                        binding.tvMonthlyIncome.animateCurrencyTo(summary.totalIncomeCents, suffix = " ↑")
                        binding.tvMonthlyNet.animateCurrencyTo(summary.netCents, showPlusSign = true)
                        binding.tvTxCount.text = "共 ${summary.transactionCount} 筆"
                        val netColor = when {
                            summary.netCents < 0L -> R.color.expense_color
                            summary.netCents > 0L -> R.color.income_color
                            else -> R.color.text_primary
                        }
                        binding.tvMonthlyNet.setTextColor(ContextCompat.getColor(requireContext(), netColor))
                        renderBudgetProgress(summary.totalExpenseCents, budgetCents)
                    }
                }
                launch {
                    combine(
                        viewModel.monthlyTransactions,
                        searchQuery,
                        activeFilter
                    ) { list, query, filter ->
                        filterTransactions(list, query, filter)
                    }.collect { filtered ->
                        adapter.submitTransactions(filtered)
                        val hasFilter = searchQuery.value.isNotBlank() || activeFilter.value != ListFilter.ALL
                        binding.layoutEmpty.isVisible = filtered.isEmpty()
                        binding.rvTransactions.isVisible = filtered.isNotEmpty()
                        if (filtered.isEmpty()) {
                            binding.tvEmptyTitle.setText(
                                if (hasFilter) R.string.empty_search_title else R.string.empty_transactions_title
                            )
                            binding.tvEmptySubtitle.setText(
                                if (hasFilter) R.string.empty_search_subtitle else R.string.empty_transactions_subtitle
                            )
                        }
                    }
                }
            }
        }
    }

    private fun filterTransactions(
        list: List<TransactionWithDetails>,
        query: String,
        filter: ListFilter
    ): List<TransactionWithDetails> {
        val q = query.trim().lowercase()
        return list.filter { item ->
            val tx = item.transaction
            val matchesFilter = when (filter) {
                ListFilter.ALL -> true
                ListFilter.BANK -> tx.accountId == AccountType.BANK.defaultId || tx.toAccountId == AccountType.BANK.defaultId
                ListFilter.CASH -> tx.accountId == AccountType.CASH.defaultId || tx.toAccountId == AccountType.CASH.defaultId
                ListFilter.COINS -> tx.accountId == AccountType.COINS.defaultId || tx.toAccountId == AccountType.COINS.defaultId
                ListFilter.EXPENSE -> tx.type == TransactionType.EXPENSE
                ListFilter.INCOME -> tx.type == TransactionType.INCOME
                ListFilter.TRANSFER -> tx.type == TransactionType.TRANSFER
            }
            if (!matchesFilter) return@filter false

            if (q.isEmpty()) {
                true
            } else {
                item.category.name.lowercase().contains(q) ||
                    tx.note.lowercase().contains(q) ||
                    item.account.name.lowercase().contains(q) ||
                    (item.toAccount?.name?.lowercase()?.contains(q) == true)
            }
        }
    }

    private fun renderBudgetProgress(expenseCents: Long, budgetCents: Long) {
        val hasBudget = budgetCents > 0L
        binding.layoutBudgetUnset.isVisible = !hasBudget
        binding.layoutBudgetActive.isVisible = hasBudget
        if (!hasBudget) return

        val ctx = requireContext()
        val ratio = expenseCents.toFloat() / budgetCents.toFloat()
        val pctInt = (ratio * 100f).roundToInt()
        val remaining = budgetCents - expenseCents

        binding.tvBudgetLabel.text = "月預算 ${Formatters.formatCurrency(budgetCents)}"
        binding.progressBudget.animateProgressTo((ratio * 1000f).toInt().coerceIn(0, 1000))

        val statusColor: Int
        val statusText: String
        when {
            remaining < 0L -> {
                statusColor = ContextCompat.getColor(ctx, R.color.expense_color)
                statusText = "已超支 ${Formatters.formatCurrency(-remaining)} ($pctInt%)"
            }
            ratio >= 0.8f -> {
                statusColor = ContextCompat.getColor(ctx, R.color.account_coins)
                statusText = "注意！剩餘 ${Formatters.formatCurrency(remaining)} ($pctInt%)"
            }
            else -> {
                statusColor = ContextCompat.getColor(ctx, R.color.income_color)
                statusText = "剩餘 ${Formatters.formatCurrency(remaining)} ($pctInt%)"
            }
        }

        binding.tvBudgetStatus.text = statusText
        binding.tvBudgetStatus.setTextColor(statusColor)
        binding.progressBudget.setIndicatorColor(statusColor)
    }

    private fun showBudgetDialog() {
        val ctx = requireContext()
        val currentBudget = viewModel.monthlyBudgetCents.value
        val inputLayout = TextInputLayout(ctx).apply {
            hint = getString(R.string.budget_dialog_hint)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val editText = TextInputEditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (currentBudget > 0L) {
                setText(Formatters.formatEditableAmount(currentBudget))
                selectAll()
            }
        }
        inputLayout.addView(editText)

        val container = FrameLayout(ctx).apply {
            val padH = (20 * resources.displayMetrics.density).toInt()
            val padT = (12 * resources.displayMetrics.density).toInt()
            setPadding(padH, padT, padH, 0)
            addView(inputLayout)
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.budget_dialog_title)
            .setView(container)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val raw = editText.text?.toString()?.trim().orEmpty()
                if (raw.isEmpty()) {
                    viewModel.setMonthlyBudget(0L)
                    Toast.makeText(ctx, R.string.budget_cleared_toast, Toast.LENGTH_SHORT).show()
                } else {
                    val cents = Formatters.parseCurrencyToCents(raw)
                    if (cents == null || cents < 0L) {
                        Toast.makeText(ctx, R.string.invalid_amount_error, Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.setMonthlyBudget(cents)
                        val msg = if (cents == 0L) R.string.budget_cleared_toast else R.string.budget_saved_toast
                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showYearMonthPickerDialog() {
        val current = viewModel.selectedYearMonth.value
        val ctx = requireContext()

        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
            setPadding(32, 24, 32, 8)
        }

        val yearPicker = NumberPicker(ctx).apply {
            minValue = 2000
            maxValue = 2100
            value = current.year
            setFormatter { "${it}年" }
        }
        val monthPicker = NumberPicker(ctx).apply {
            minValue = 1
            maxValue = 12
            value = current.month
            setFormatter { "${it}月" }
        }

        val spacer = View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(48, 1)
        }

        container.addView(yearPicker)
        container.addView(spacer)
        container.addView(monthPicker)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("選擇年份與月份")
            .setView(container)
            .setPositiveButton(R.string.confirm) { _, _ ->
                viewModel.setYearMonth(yearPicker.value, monthPicker.value)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

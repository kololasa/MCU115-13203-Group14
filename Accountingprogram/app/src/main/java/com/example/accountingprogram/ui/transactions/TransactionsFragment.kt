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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ViewCompositionStrategy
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
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.util.BudgetPacingInfo
import com.example.accountingprogram.util.BudgetPacingStatus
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
import java.util.Calendar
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
    private val isGlobalSearch = MutableStateFlow(false)
    private val isCalendarExpanded = MutableStateFlow(false)
    private val selectedCalendarDay = MutableStateFlow<Int?>(null)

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
            binding.btnReminder,
            binding.btnToggleCalendar
        ).forEach { it.attachBouncePress(0.90f) }

        binding.btnPrevMonth.setOnClickListener { v ->
            v.hapticTick()
            binding.tvYearMonth.slideHint(-1)
            selectedCalendarDay.value = null
            viewModel.previousMonth()
        }
        binding.btnNextMonth.setOnClickListener { v ->
            v.hapticTick()
            binding.tvYearMonth.slideHint(1)
            selectedCalendarDay.value = null
            viewModel.nextMonth()
        }
        binding.btnToday.setOnClickListener { v ->
            v.hapticTick()
            v.popBounce(1.06f)
            selectedCalendarDay.value = null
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

        setupCalendarPanel()
        setupSearchAndFilter()
        observeState()
    }

    private fun setupCalendarPanel() {
        binding.composeCalendarPanel.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.composeCalendarPanel.setContent {
            AccountingTheme {
                val ym by viewModel.selectedYearMonth.collectAsState()
                val dailySummaries by viewModel.dailyCalendarSummaries.collectAsState()
                val streak by viewModel.loggingStreakDays.collectAsState()
                val noSpend by viewModel.noSpendDaysInMonth.collectAsState()
                val selectedDay by selectedCalendarDay.collectAsState()
                TransactionsCalendarCard(
                    year = ym.year,
                    month = ym.month,
                    dailySummaries = dailySummaries,
                    selectedDay = selectedDay,
                    streakDays = streak,
                    noSpendDays = noSpend,
                    onSelectDay = { day -> selectedCalendarDay.value = day }
                )
            }
        }

        binding.btnToggleCalendar.setOnClickListener { v ->
            v.hapticTick()
            v.popBounce(1.06f)
            UiMotion.beginSmoothLayoutTransition(binding.root, 200L)
            val expanded = !isCalendarExpanded.value
            isCalendarExpanded.value = expanded
            binding.composeCalendarPanel.isVisible = expanded
            if (!expanded) {
                selectedCalendarDay.value = null
            }
            updateCalendarToggleAppearance(expanded)
        }
        updateCalendarToggleAppearance(isCalendarExpanded.value)
    }

    private fun updateCalendarToggleAppearance(expanded: Boolean) {
        val ctx = requireContext()
        val radius = 14f * resources.displayMetrics.density
        binding.btnToggleCalendar.text = if (expanded) "收合月曆" else "月曆"
        binding.btnToggleCalendar.background = GradientDrawable().apply {
            cornerRadius = radius
            setColor(
                ContextCompat.getColor(
                    ctx,
                    if (expanded) R.color.brand_primary else R.color.card_surface_subtle
                )
            )
        }
        binding.btnToggleCalendar.setTextColor(
            ContextCompat.getColor(
                ctx,
                if (expanded) R.color.brand_on_primary else R.color.brand_primary
            )
        )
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
                isGlobalSearch.value = false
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

        binding.filterScopeGlobal.attachBouncePress(0.93f)
        binding.filterScopeGlobal.setOnClickListener { v ->
            v.hapticTick()
            v.popBounce(1.05f)
            isGlobalSearch.value = !isGlobalSearch.value
            refreshFilterPills()
            updateSearchButtonTint()
        }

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
        val global = isGlobalSearch.value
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

        binding.filterScopeGlobal.text = if (global) "跨月全部" else "僅搜本月"
        style(binding.filterScopeGlobal, global)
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
            activeFilter.value != ListFilter.ALL ||
            isGlobalSearch.value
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
                val snackbar = Snackbar.make(
                    binding.root,
                    getString(R.string.deleted_snackbar, label),
                    Snackbar.LENGTH_LONG
                )
                    .setAction(R.string.undo) {
                        viewModel.restoreTransaction(deleted.transaction)
                    }
                if (anchor != null) snackbar.setAnchorView(anchor)
                snackbar.show()
            }
        }
        ItemTouchHelper(callback).attachToRecyclerView(binding.rvTransactions)
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.accounts.collect { accounts ->
                        val bankSum = accounts.filter { it.type == AccountType.BANK }.sumOf { it.balanceCents }
                        val cashSum = accounts.filter { it.type == AccountType.CASH }.sumOf { it.balanceCents }
                        val coinsSum = accounts.filter { it.type == AccountType.COINS }.sumOf { it.balanceCents }
                        binding.tvMiniBank.animateCurrencyTo(bankSum)
                        binding.tvMiniCash.animateCurrencyTo(cashSum)
                        binding.tvMiniCoins.animateCurrencyTo(coinsSum)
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
                    viewModel.loggingStreakDays.collect { streak ->
                        binding.tvStreakBadge.isVisible = streak > 0
                        if (streak > 0) {
                            binding.tvStreakBadge.text = "連續 $streak 天"
                        }
                    }
                }
                launch {
                    viewModel.autoPostedRecurringCount.collect { posted ->
                        if (posted > 0) {
                            Toast.makeText(
                                requireContext(),
                                "已自動入帳 $posted 筆到期固定收支",
                                Toast.LENGTH_LONG
                            ).show()
                            viewModel.consumeAutoPostedNotice()
                        }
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
                        viewModel.monthlyBudgetCents,
                        viewModel.budgetPacing
                    ) { summary, budgetCents, pacing ->
                        Triple(summary, budgetCents, pacing)
                    }.collect { (summary, budgetCents, pacing) ->
                        binding.tvMonthlyExpense.animateCurrencyTo(summary.totalExpenseCents, suffix = " ↓")
                        binding.tvMonthlyIncome.animateCurrencyTo(summary.totalIncomeCents, suffix = " ↑")
                        binding.tvMonthlyNet.animateCurrencyTo(summary.netCents, showPlusSign = true)
                        val netColor = when {
                            summary.netCents < 0L -> R.color.expense_color
                            summary.netCents > 0L -> R.color.income_color
                            else -> R.color.text_primary
                        }
                        binding.tvMonthlyNet.setTextColor(ContextCompat.getColor(requireContext(), netColor))
                        renderBudgetProgress(summary.totalExpenseCents, budgetCents, pacing)
                    }
                }
                launch {
                    combine(
                        viewModel.monthlyTransactions,
                        viewModel.allTransactions,
                        combine(searchQuery, activeFilter, isGlobalSearch, selectedCalendarDay) { q, f, g, d ->
                            FilterParams(q, f, g, d)
                        }
                    ) { monthly, all, params ->
                        val source = if (params.globalSearch) all else monthly
                        val filtered = filterTransactions(source, params)
                        Triple(filtered, params, monthly.size)
                    }.collect { (filtered, params, _) ->
                        adapter.submitTransactions(filtered)
                        val hasFilter = params.query.isNotBlank() ||
                            params.filter != ListFilter.ALL ||
                            params.globalSearch ||
                            params.selectedDay != null

                        binding.tvSectionTitle.text = when {
                            params.globalSearch -> "跨月搜尋結果"
                            params.selectedDay != null -> "${viewModel.selectedYearMonth.value.month}月${params.selectedDay}日 明細"
                            else -> "收支明細"
                        }
                        binding.tvTxCount.text = "共 ${filtered.size} 筆"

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
        params: FilterParams
    ): List<TransactionWithDetails> {
        val q = params.query.trim().lowercase()
        val dayCal = Calendar.getInstance()
        return list.filter { item ->
            val tx = item.transaction

            if (!params.globalSearch && params.selectedDay != null) {
                dayCal.timeInMillis = tx.timestampMillis
                if (dayCal.get(Calendar.DAY_OF_MONTH) != params.selectedDay) {
                    return@filter false
                }
            }

            val matchesFilter = when (params.filter) {
                ListFilter.ALL -> true
                ListFilter.BANK -> item.account.type == AccountType.BANK || item.toAccount?.type == AccountType.BANK
                ListFilter.CASH -> item.account.type == AccountType.CASH || item.toAccount?.type == AccountType.CASH
                ListFilter.COINS -> item.account.type == AccountType.COINS || item.toAccount?.type == AccountType.COINS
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

    private fun renderBudgetProgress(
        expenseCents: Long,
        budgetCents: Long,
        pacing: BudgetPacingInfo
    ) {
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
            ratio >= 0.8f || pacing.status == BudgetPacingStatus.CAUTION -> {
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

        binding.tvBudgetPacing.isVisible = pacing.summaryText.isNotBlank()
        binding.tvBudgetPacing.text = pacing.summaryText
        binding.tvBudgetPacing.setTextColor(
            when (pacing.status) {
                BudgetPacingStatus.OVER_BUDGET -> ContextCompat.getColor(ctx, R.color.expense_color)
                BudgetPacingStatus.CAUTION -> ContextCompat.getColor(ctx, R.color.account_coins)
                else -> ContextCompat.getColor(ctx, R.color.text_secondary)
            }
        )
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
                selectedCalendarDay.value = null
                viewModel.setYearMonth(yearPicker.value, monthPicker.value)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class FilterParams(
        val query: String,
        val filter: ListFilter,
        val globalSearch: Boolean,
        val selectedDay: Int?
    )
}

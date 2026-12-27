package com.example.accountingprogram.ui.charts

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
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
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.accountingprogram.R
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.databinding.FragmentChartsBinding
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.ChartBreakdownItem
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.view.PieSlice
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick
import com.example.accountingprogram.util.UiMotion.slideHint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ChartsFragment : Fragment() {

    private enum class ChartMode {
        EXPENSE,
        INCOME,
        TREND,
        ASSETS
    }

    private var _binding: FragmentChartsBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AccountingViewModel
    private lateinit var breakdownAdapter: ChartBreakdownAdapter
    private val currentMode = MutableStateFlow(ChartMode.EXPENSE)
    private var lastDisplayedItems: List<ChartBreakdownItem> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChartsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[AccountingViewModel::class.java]

        breakdownAdapter = ChartBreakdownAdapter { item ->
            val mode = currentMode.value
            if (mode == ChartMode.EXPENSE || mode == ChartMode.INCOME) {
                val txType = if (mode == ChartMode.EXPENSE) TransactionType.EXPENSE else TransactionType.INCOME
                if (parentFragmentManager.findFragmentByTag(CategoryDrillDownBottomSheet.TAG) == null) {
                    CategoryDrillDownBottomSheet.newInstance(
                        categoryId = item.id,
                        categoryName = item.label,
                        txType = txType,
                        colorInt = item.colorInt
                    ).show(parentFragmentManager, CategoryDrillDownBottomSheet.TAG)
                }
            }
        }

        binding.rvChartBreakdown.layoutManager = LinearLayoutManager(requireContext())
        binding.rvChartBreakdown.adapter = breakdownAdapter

        binding.pieChartMain.setOnSliceInteractionListener(
            onSliceSelected = { /* Slice highlight handled inside PieChartView */ },
            onCenterTapped = { selectedIdx ->
                val mode = currentMode.value
                if (selectedIdx != null && (mode == ChartMode.EXPENSE || mode == ChartMode.INCOME)) {
                    val positiveItems = lastDisplayedItems.filter { it.amountCents > 0L }
                    val item = positiveItems.getOrNull(selectedIdx)
                    if (item != null && parentFragmentManager.findFragmentByTag(CategoryDrillDownBottomSheet.TAG) == null) {
                        val txType = if (mode == ChartMode.EXPENSE) TransactionType.EXPENSE else TransactionType.INCOME
                        CategoryDrillDownBottomSheet.newInstance(
                            categoryId = item.id,
                            categoryName = item.label,
                            txType = txType,
                            colorInt = item.colorInt
                        ).show(parentFragmentManager, CategoryDrillDownBottomSheet.TAG)
                    }
                }
            }
        )

        binding.composeTrendPanel.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.composeTrendPanel.setContent {
            AccountingTheme {
                val points by viewModel.monthlyTrend.collectAsState()
                val ym by viewModel.selectedYearMonth.collectAsState()
                MonthlyTrendSection(
                    points = points,
                    selectedYear = ym.year,
                    selectedMonth = ym.month,
                    onSelectMonth = { y, m -> viewModel.setYearMonth(y, m) }
                )
            }
        }

        binding.btnChartPrevMonth.attachBouncePress(0.90f)
        binding.btnChartNextMonth.attachBouncePress(0.90f)
        binding.btnChartPrevMonth.setOnClickListener { v ->
            v.hapticTick()
            binding.tvChartYearMonth.slideHint(-1)
            viewModel.previousMonth()
        }
        binding.btnChartNextMonth.setOnClickListener { v ->
            v.hapticTick()
            binding.tvChartYearMonth.slideHint(1)
            viewModel.nextMonth()
        }

        binding.tabModeExpense.setOnClickListener { v ->
            v.hapticTick()
            setMode(ChartMode.EXPENSE)
        }
        binding.tabModeIncome.setOnClickListener { v ->
            v.hapticTick()
            setMode(ChartMode.INCOME)
        }
        binding.tabModeTrend.setOnClickListener { v ->
            v.hapticTick()
            setMode(ChartMode.TREND)
        }
        binding.tabModeAssets.setOnClickListener { v ->
            v.hapticTick()
            setMode(ChartMode.ASSETS)
        }
        updateModeTabs(currentMode.value)

        observeState()
    }

    private fun setMode(mode: ChartMode) {
        if (currentMode.value == mode) return
        currentMode.value = mode
        updateModeTabs(mode)
    }

    private fun updateModeTabs(active: ChartMode) {
        val ctx = requireContext()
        val activeColor = ContextCompat.getColor(ctx, R.color.text_primary)
        val inactiveColor = ContextCompat.getColor(ctx, R.color.text_secondary)

        fun styleTab(tab: TextView, isActive: Boolean) {
            tab.setBackgroundResource(if (isActive) R.drawable.bg_pill_card_active else 0)
            tab.setTextColor(if (isActive) activeColor else inactiveColor)
            tab.setTypeface(null, if (isActive) Typeface.BOLD else Typeface.NORMAL)
        }

        styleTab(binding.tabModeExpense, active == ChartMode.EXPENSE)
        styleTab(binding.tabModeIncome, active == ChartMode.INCOME)
        styleTab(binding.tabModeTrend, active == ChartMode.TREND)
        styleTab(binding.tabModeAssets, active == ChartMode.ASSETS)
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.selectedYearMonth.collect { ym ->
                        binding.tvChartYearMonth.text = Formatters.formatYearMonth(ym.year, ym.month)
                    }
                }
                launch {
                    combine(
                        currentMode,
                        viewModel.expenseBreakdown,
                        viewModel.incomeBreakdown,
                        viewModel.assetBreakdown,
                        viewModel.totalAssetsCents
                    ) { mode, expense, income, assets, totalAssets ->
                        RenderPayload(mode, expense, income, assets, totalAssets)
                    }.collect { payload ->
                        renderChart(payload)
                    }
                }
            }
        }
    }

    private fun renderChart(payload: RenderPayload) {
        val mode = payload.mode
        val isTrend = mode == ChartMode.TREND

        binding.layoutChartMonthBar.isVisible = mode != ChartMode.ASSETS
        binding.composeTrendPanel.isVisible = isTrend
        binding.cardPieChart.isVisible = !isTrend

        if (isTrend) {
            binding.rvChartBreakdown.isVisible = false
            binding.tvBreakdownEmpty.isVisible = false
            return
        }

        val items: List<ChartBreakdownItem>
        val centerTitle: String
        val centerTotalCents: Long

        when (mode) {
            ChartMode.EXPENSE -> {
                items = payload.expense
                centerTitle = getString(R.string.monthly_expense)
                centerTotalCents = items.sumOf { it.amountCents }
            }
            ChartMode.INCOME -> {
                items = payload.income
                centerTitle = getString(R.string.monthly_income)
                centerTotalCents = items.sumOf { it.amountCents }
            }
            ChartMode.ASSETS -> {
                items = payload.assets
                centerTitle = getString(R.string.total_assets)
                centerTotalCents = payload.totalAssetsCents
            }
            ChartMode.TREND -> return
        }

        lastDisplayedItems = items
        val slices = items
            .filter { it.amountCents > 0L }
            .map { PieSlice(it.label, it.amountCents.toFloat(), it.colorInt) }

        binding.pieChartMain.setData(
            newSlices = slices,
            title = centerTitle,
            amountText = Formatters.formatCurrency(centerTotalCents),
            animate = true
        )

        breakdownAdapter.submitList(items)
        val hasItems = items.isNotEmpty()
        binding.rvChartBreakdown.isVisible = hasItems
        binding.tvBreakdownEmpty.isVisible = !hasItems
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class RenderPayload(
        val mode: ChartMode,
        val expense: List<ChartBreakdownItem>,
        val income: List<ChartBreakdownItem>,
        val assets: List<ChartBreakdownItem>,
        val totalAssetsCents: Long
    )
}

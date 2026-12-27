package com.example.accountingprogram.ui.entry

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.example.accountingprogram.R
import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.data.AccountingRepository
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.data.QuickTemplateWithDetails
import com.example.accountingprogram.data.TransactionEntity
import com.example.accountingprogram.data.TransactionType
import com.example.accountingprogram.databinding.BottomSheetAddEditTransactionBinding
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.components.showMuntjacAddCategorySheet
import com.example.accountingprogram.ui.components.showMuntjacConfirmSheet
import com.example.accountingprogram.ui.components.showMuntjacDatePickerSheet
import com.example.accountingprogram.ui.components.showMuntjacInvoiceInputSheet
import com.example.accountingprogram.ui.components.showMuntjacTextInputSheet
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.KeypadCalculator
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick
import com.example.accountingprogram.util.UiMotion.microPulse
import com.example.accountingprogram.util.UiMotion.popBounce
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

class AddEditTransactionBottomSheet : DialogFragment() {

    private var _binding: BottomSheetAddEditTransactionBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AccountingViewModel
    private val calculator = KeypadCalculator()

    private var editingTransactionId: Long = NO_ID
    private var selectedType: TransactionType = TransactionType.EXPENSE
    private var selectedAccountId: Long = AccountType.CASH.defaultId
    private var selectedToAccountId: Long = AccountType.BANK.defaultId
    private var selectedCategoryId: Long = NO_ID
    private var selectedTimestampMillis: Long = System.currentTimeMillis()
    private var selectedInvoiceNumber: String? = null
    private val smartNoteSuggestions = MutableStateFlow<List<String>>(emptyList())

    private var accounts: List<AccountEntity> = emptyList()
    private var expenseCategories: List<CategoryEntity> = emptyList()
    private var incomeCategories: List<CategoryEntity> = emptyList()

    private lateinit var categoryAdapter: CategoryGridAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, R.style.Theme_Accounting_FullScreenDialog)
        arguments?.let { args ->
            editingTransactionId = args.getLong(ARG_TX_ID, NO_ID)
            val initialTypeName = args.getString(ARG_TYPE)
            if (initialTypeName != null) {
                selectedType = TransactionType.valueOf(initialTypeName)
            }
            if (editingTransactionId != NO_ID) {
                selectedAccountId = args.getLong(ARG_ACCOUNT_ID, AccountType.CASH.defaultId)
                val toId = args.getLong(ARG_TO_ACCOUNT_ID, NO_ID)
                selectedToAccountId = if (toId != NO_ID) {
                    toId
                } else {
                    defaultOtherAccountId(selectedAccountId)
                }
                selectedCategoryId = args.getLong(ARG_CATEGORY_ID, NO_ID)
                selectedTimestampMillis = args.getLong(ARG_TIMESTAMP, System.currentTimeMillis())
                selectedInvoiceNumber = args.getString(ARG_INVOICE_NUMBER)?.takeIf { it.isNotBlank() }
                calculator.setInitialAmountCents(args.getLong(ARG_AMOUNT_CENTS, 0L))
            } else if (selectedType == TransactionType.TRANSFER) {
                selectedAccountId = AccountType.BANK.defaultId
                selectedToAccountId = AccountType.CASH.defaultId
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetAddEditTransactionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { window ->
            window.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            WindowCompat.setDecorFitsSystemWindows(window, false)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[AccountingViewModel::class.java]

        val baseTopPad = binding.topBar.paddingTop
        val baseKeypadBottomPad = binding.keypadTray.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootEntryScreen) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime()) || ime.bottom > sysBars.bottom

            binding.topBar.updatePadding(top = baseTopPad + sysBars.top)
            if (imeVisible) {
                binding.keypadTray.isVisible = false
                binding.rootEntryScreen.updatePadding(bottom = ime.bottom)
            } else {
                binding.rootEntryScreen.updatePadding(bottom = 0)
                binding.keypadTray.isVisible = true
                binding.keypadTray.updatePadding(bottom = baseKeypadBottomPad + sysBars.bottom)
            }
            insets
        }

        setupHeaderAndInputs()
        setupQuickTemplatesBar()
        setupSmartNotesBar()
        setupCategoryGrid()
        setupKeypad()
        observeCategories()

        refreshTypeTabs()
        refreshAccountPills()
        refreshModeLayout()
        refreshAmountDisplay()
        refreshDateChip()
        refreshInvoiceChip()
    }

    private fun setupHeaderAndInputs() {
        val isEditing = editingTransactionId != NO_ID
        binding.btnDeleteTx.isVisible = isEditing
        binding.btnClose.isVisible = !isEditing
        binding.btnBack.setOnClickListener { dismiss() }
        binding.btnClose.setOnClickListener { dismiss() }

        if (isEditing) {
            binding.etNote.setText(arguments?.getString(ARG_NOTE).orEmpty())
        }

        binding.tabTypeExpense.setOnClickListener { v ->
            v.hapticTick()
            switchTransactionType(TransactionType.EXPENSE)
        }
        binding.tabTypeIncome.setOnClickListener { v ->
            v.hapticTick()
            switchTransactionType(TransactionType.INCOME)
        }
        binding.tabTypeTransfer.setOnClickListener { v ->
            v.hapticTick()
            switchTransactionType(TransactionType.TRANSFER)
        }

        // Dynamic account pills & action controls
        listOf(
            binding.pillDate, binding.pillInvoice, binding.btnSwapAccounts
        ).forEach { it.attachBouncePress(0.93f) }

        binding.pillInvoice.setOnClickListener { v ->
            v.hapticTick()
            hideSystemKeyboard()
            showMuntjacInvoiceInputSheet(currentInvoice = selectedInvoiceNumber) { normalized ->
                selectedInvoiceNumber = normalized
                refreshInvoiceChip()
            }
        }

        binding.btnSwapAccounts.setOnClickListener { v ->
            v.hapticTick()
            v.animate().cancel()
            v.animate().rotationBy(180f).setDuration(240L).start()
            hideSystemKeyboard()
            val prevFrom = selectedAccountId
            selectedAccountId = selectedToAccountId
            selectedToAccountId = prevFrom
            refreshAccountPills()
        }

        binding.pillDate.setOnClickListener {
            hideSystemKeyboard()
            showDatePicker()
        }

        binding.layoutAmountPanel.setOnClickListener {
            hideSystemKeyboard()
        }

        binding.etNote.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                hideSystemKeyboard()
                true
            } else {
                false
            }
        }

        binding.btnDeleteTx.setOnClickListener {
            confirmDeleteTransaction()
        }
    }

    private fun switchTransactionType(newType: TransactionType) {
        hideSystemKeyboard()
        if (newType == selectedType) return
        selectedType = newType
        if (newType == TransactionType.TRANSFER) {
            if (selectedToAccountId == selectedAccountId) {
                selectedToAccountId = defaultOtherAccountId(selectedAccountId)
            }
        } else {
            selectedCategoryId = NO_ID
        }
        refreshTypeTabs()
        refreshAccountPills()
        refreshModeLayout()
        refreshAmountDisplay()
    }

    private fun refreshModeLayout() {
        val isTransfer = selectedType == TransactionType.TRANSFER
        binding.layoutCategorySection.isVisible = !isTransfer
        binding.layoutTransferPanel.isVisible = isTransfer
        binding.groupSingleAccountPills.isVisible = !isTransfer
        binding.pillInvoice.isVisible = selectedType == TransactionType.EXPENSE
        binding.composeSmartNotes.isVisible = !isTransfer

        binding.tvAccountSectionLabel.text = if (selectedType == TransactionType.INCOME) {
            "入帳帳戶"
        } else {
            "扣款帳戶"
        }

        if (!isTransfer) {
            updateCategoryListForCurrentType()
        }
    }

    private fun refreshTypeTabs() {
        val ctx = requireContext()
        val inactiveText = ContextCompat.getColor(ctx, R.color.text_secondary)
        val expenseColor = ContextCompat.getColor(ctx, R.color.expense_color)
        val incomeColor = ContextCompat.getColor(ctx, R.color.income_color)
        val transferColor = ContextCompat.getColor(ctx, R.color.brand_primary)
        val radius = 22f * resources.displayMetrics.density

        fun styleTab(tab: TextView, active: Boolean, activeBgColor: Int) {
            if (active) {
                tab.background = GradientDrawable().apply {
                    cornerRadius = radius
                    setColor(activeBgColor)
                }
                tab.setTextColor(Color.WHITE)
                tab.setTypeface(null, Typeface.BOLD)
            } else {
                tab.background = null
                tab.setTextColor(inactiveText)
                tab.setTypeface(null, Typeface.NORMAL)
            }
        }

        styleTab(binding.tabTypeExpense, selectedType == TransactionType.EXPENSE, expenseColor)
        styleTab(binding.tabTypeIncome, selectedType == TransactionType.INCOME, incomeColor)
        styleTab(binding.tabTypeTransfer, selectedType == TransactionType.TRANSFER, transferColor)
    }

    private fun selectAccount(accountId: Long) {
        hideSystemKeyboard()
        selectedAccountId = accountId
        if (selectedToAccountId == selectedAccountId) {
            selectedToAccountId = defaultOtherAccountId(selectedAccountId)
        }
        refreshAccountPills()
    }

    private fun selectTransferFrom(fromId: Long) {
        hideSystemKeyboard()
        if (fromId == selectedToAccountId) {
            selectedToAccountId = selectedAccountId
        }
        selectedAccountId = fromId
        refreshAccountPills()
    }

    private fun selectTransferTo(toId: Long) {
        hideSystemKeyboard()
        if (toId == selectedAccountId) {
            selectedAccountId = selectedToAccountId
        }
        selectedToAccountId = toId
        refreshAccountPills()
    }

    private fun setupQuickTemplatesBar() {
        val isEditing = editingTransactionId != NO_ID
        binding.composeQuickTemplates.isVisible = !isEditing
        if (isEditing) return

        binding.composeQuickTemplates.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.composeQuickTemplates.setContent {
            AccountingTheme {
                val templates by viewModel.quickTemplates.collectAsState()
                QuickTemplatesBar(
                    templates = templates,
                    onApplyTemplate = { applyQuickTemplate(it) },
                    onDeleteTemplate = { confirmDeleteTemplate(it) },
                    onSaveCurrentAsTemplate = { showSaveTemplateDialog() }
                )
            }
        }
    }

    private fun applyQuickTemplate(item: QuickTemplateWithDetails) {
        hideSystemKeyboard()
        val tpl = item.template
        selectedType = tpl.type
        selectedAccountId = tpl.accountId
        if (tpl.type == TransactionType.TRANSFER && tpl.toAccountId != null) {
            selectedToAccountId = tpl.toAccountId
        }
        selectedCategoryId = tpl.categoryId
        if (tpl.amountCents > 0L) {
            calculator.setInitialAmountCents(tpl.amountCents)
        }
        binding.etNote.setText(tpl.note)
        viewModel.recordQuickTemplateUsed(tpl.id)

        refreshTypeTabs()
        refreshAccountPills()
        refreshModeLayout()
        refreshAmountDisplay()
        Toast.makeText(requireContext(), "已套用範本「${tpl.name}」", Toast.LENGTH_SHORT).show()
    }

    private fun showSaveTemplateDialog() {
        val ctx = requireContext()
        val currentAmount = calculator.evaluateToCents().coerceAtLeast(0L)
        val note = binding.etNote.text?.toString()?.trim().orEmpty()
        val suggestedName = when {
            note.isNotBlank() -> note.take(12)
            selectedType == TransactionType.TRANSFER -> "常用轉帳"
            else -> {
                val cats = if (selectedType == TransactionType.INCOME) incomeCategories else expenseCategories
                cats.firstOrNull { it.id == selectedCategoryId }?.name ?: "常用記帳"
            }
        }

        showMuntjacTextInputSheet(
            title = "存為常用快速範本",
            subtitle = "下次點一下範本就能 2 秒帶入分類、帳戶與金額",
            label = "範本名稱（例：早餐、拿鐵、捷運）",
            initialValue = suggestedName,
            suggestions = listOf("早餐", "午餐", "咖啡", "通勤捷運", "手搖飲"),
            confirmText = "儲存範本"
        ) { name ->
            val catId = if (selectedType == TransactionType.TRANSFER) {
                AccountingRepository.TRANSFER_CATEGORY_ID
            } else {
                val cats = if (selectedType == TransactionType.INCOME) incomeCategories else expenseCategories
                selectedCategoryId.takeIf { it != NO_ID } ?: cats.firstOrNull()?.id ?: 1L
            }
            viewModel.saveQuickTemplate(
                name = name,
                type = selectedType,
                amountCents = currentAmount,
                accountId = selectedAccountId,
                toAccountId = if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
                categoryId = catId,
                note = note
            ) {
                if (isAdded) {
                    Toast.makeText(ctx, "已儲存常用範本「$name」", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun confirmDeleteTemplate(item: QuickTemplateWithDetails) {
        showMuntjacConfirmSheet(
            title = "刪除常用範本？",
            message = "確定要刪除「${item.template.name}」範本嗎？",
            confirmText = "確定刪除",
            isDestructive = true
        ) {
            viewModel.deleteQuickTemplate(item.template.id)
        }
    }

    private fun refreshAccountPills() {
        val ctx = requireContext()
        val list = if (accounts.isNotEmpty()) accounts else AccountingRepository.defaultAccounts()
        if (list.none { it.id == selectedAccountId }) {
            selectedAccountId = list.first().id
        }
        if (list.none { it.id == selectedToAccountId } || selectedToAccountId == selectedAccountId) {
            selectedToAccountId = defaultOtherAccountId(selectedAccountId)
        }

        val activeText = ContextCompat.getColor(ctx, R.color.text_primary)
        val inactiveText = ContextCompat.getColor(ctx, R.color.text_secondary)
        val density = resources.displayMetrics.density

        fun populateContainer(
            container: LinearLayout,
            selectedId: Long,
            heightDp: Int,
            onPick: (Long) -> Unit
        ) {
            container.removeAllViews()
            list.forEachIndexed { idx, acc ->
                val isSelected = acc.id == selectedId
                val pill = TextView(ctx).apply {
                    text = acc.name
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setPadding((14 * density).toInt(), 0, (14 * density).toInt(), 0)
                    setBackgroundResource(
                        if (isSelected) R.drawable.bg_account_pill_selected else R.drawable.bg_account_pill_outline
                    )
                    setTextColor(if (isSelected) activeText else inactiveText)
                    setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        (heightDp * density).toInt()
                    ).apply {
                        if (idx > 0) marginStart = (8 * density).toInt()
                    }
                    attachBouncePress(0.93f)
                    setOnClickListener { v ->
                        v.hapticTick()
                        v.popBounce(1.05f)
                        onPick(acc.id)
                    }
                }
                container.addView(pill)
            }
        }

        populateContainer(binding.containerSingleAccounts, selectedAccountId, 34) { selectAccount(it) }
        populateContainer(binding.containerFromAccounts, selectedAccountId, 38) { selectTransferFrom(it) }
        populateContainer(binding.containerToAccounts, selectedToAccountId, 38) { selectTransferTo(it) }
    }

    private fun setupSmartNotesBar() {
        binding.composeSmartNotes.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.composeSmartNotes.setContent {
            AccountingTheme {
                val suggestions by smartNoteSuggestions.collectAsState()
                SmartNoteChipsBar(
                    suggestions = suggestions,
                    onSelectNote = { note ->
                        binding.etNote.setText(note)
                        binding.etNote.setSelection(note.length)
                    }
                )
            }
        }
    }

    private fun refreshSmartNoteSuggestions() {
        if (selectedType == TransactionType.TRANSFER || selectedCategoryId == NO_ID) {
            smartNoteSuggestions.value = emptyList()
            return
        }
        val history = viewModel.frequentNotesForCategory(selectedCategoryId)
        if (history.isNotEmpty()) {
            smartNoteSuggestions.value = history
            return
        }
        val currentCats = if (selectedType == TransactionType.INCOME) incomeCategories else expenseCategories
        val iconKey = currentCats.firstOrNull { it.id == selectedCategoryId }?.iconKey
        smartNoteSuggestions.value = when (iconKey) {
            "food" -> listOf("早餐", "午餐", "晚餐", "便當", "宵夜")
            "coffee" -> listOf("美式", "拿鐵", "手搖飲", "超商咖啡")
            "transport" -> listOf("捷運", "公車", "加油", "高鐵", "計程車")
            "shopping" -> listOf("日用品", "網購", "服飾", "超商")
            "entertainment" -> listOf("電影", "串流訂閱", "聚餐", "遊戲")
            "salary" -> listOf("月薪", "加班費", "津貼")
            else -> emptyList()
        }
    }

    private fun refreshInvoiceChip() {
        val ctx = requireContext()
        val inv = selectedInvoiceNumber
        if (inv.isNullOrBlank()) {
            binding.pillInvoice.text = "發票"
            binding.pillInvoice.setBackgroundResource(R.drawable.bg_account_pill_outline)
            binding.pillInvoice.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
            binding.pillInvoice.setTypeface(null, Typeface.NORMAL)
        } else {
            binding.pillInvoice.text = inv
            binding.pillInvoice.setBackgroundResource(R.drawable.bg_account_pill_selected)
            binding.pillInvoice.setTextColor(ContextCompat.getColor(ctx, R.color.brand_primary))
            binding.pillInvoice.setTypeface(null, Typeface.BOLD)
        }
    }

    private fun setupCategoryGrid() {
        categoryAdapter = CategoryGridAdapter(
            onCategorySelected = { category ->
                hideSystemKeyboard()
                selectedCategoryId = category.id
                categoryAdapter.setSelectedId(category.id)
                refreshSmartNoteSuggestions()
            },
            onAddCustomClicked = {
                hideSystemKeyboard()
                showAddCustomCategoryDialog()
            }
        )
        // 4 columns matches Mockup 2 cleanly
        binding.rvCategories.layoutManager = GridLayoutManager(requireContext(), 4)
        binding.rvCategories.adapter = categoryAdapter
    }

    private fun observeCategories() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.accounts.collect { list ->
                        accounts = list
                        refreshAccountPills()
                    }
                }
                launch {
                    viewModel.expenseCategories.collect { list ->
                        expenseCategories = list
                        if (selectedType == TransactionType.EXPENSE) {
                            updateCategoryListForCurrentType()
                        }
                    }
                }
                launch {
                    viewModel.incomeCategories.collect { list ->
                        incomeCategories = list
                        if (selectedType == TransactionType.INCOME) {
                            updateCategoryListForCurrentType()
                        }
                    }
                }
            }
        }
    }

    private fun updateCategoryListForCurrentType() {
        if (selectedType == TransactionType.TRANSFER) return
        val currentList = if (selectedType == TransactionType.INCOME) {
            incomeCategories
        } else {
            expenseCategories
        }
        if (currentList.isEmpty()) return

        val matched = currentList.firstOrNull { it.id == selectedCategoryId } ?: currentList.first()
        selectedCategoryId = matched.id
        categoryAdapter.submitData(currentList, selectedCategoryId)
        refreshSmartNoteSuggestions()
    }

    private fun setupKeypad() {
        val digitButtons = mapOf(
            binding.key0 to '0',
            binding.key1 to '1',
            binding.key2 to '2',
            binding.key3 to '3',
            binding.key4 to '4',
            binding.key5 to '5',
            binding.key6 to '6',
            binding.key7 to '7',
            binding.key8 to '8',
            binding.key9 to '9'
        )
        digitButtons.forEach { (button, digit) ->
            button.attachBouncePress(0.91f)
            button.setOnClickListener { v ->
                v.hapticTick()
                hideSystemKeyboard()
                calculator.inputDigit(digit)
                refreshAmountDisplay()
            }
        }

        listOf(
            binding.keyDot,
            binding.keyPlus,
            binding.keyMinus,
            binding.keyBackspace,
            binding.keyClear,
            binding.keySubmit
        ).forEach { it.attachBouncePress(0.91f) }

        binding.keyDot.setOnClickListener { v ->
            v.hapticTick()
            hideSystemKeyboard()
            calculator.inputDecimal()
            refreshAmountDisplay()
        }

        binding.keyPlus.setOnClickListener { v ->
            v.hapticTick()
            hideSystemKeyboard()
            calculator.inputOperator('+')
            refreshAmountDisplay()
        }

        binding.keyMinus.setOnClickListener { v ->
            v.hapticTick()
            hideSystemKeyboard()
            calculator.inputOperator('-')
            refreshAmountDisplay()
        }

        binding.keyBackspace.setOnClickListener { v ->
            v.hapticTick()
            hideSystemKeyboard()
            calculator.backspace()
            refreshAmountDisplay()
        }

        binding.keyClear.setOnClickListener { v ->
            v.hapticTick()
            hideSystemKeyboard()
            calculator.clear()
            refreshAmountDisplay()
            binding.tvAmountDisplay.microPulse()
        }

        binding.keySubmit.setOnClickListener { v ->
            v.hapticTick()
            hideSystemKeyboard()
            if (calculator.hasOperator()) {
                calculator.evaluateAndCollapse()
                refreshAmountDisplay()
                binding.tvAmountDisplay.microPulse()
            } else {
                submitTransaction()
            }
        }
    }

    private fun refreshAmountDisplay() {
        val ctx = requireContext()
        val expr = calculator.getDisplayExpression()
        val prefix = when (selectedType) {
            TransactionType.EXPENSE -> "- $"
            TransactionType.INCOME -> "+ $"
            TransactionType.TRANSFER -> "$"
        }
        binding.tvAmountDisplay.text = "$prefix $expr"

        val amountColor = ContextCompat.getColor(
            ctx,
            when (selectedType) {
                TransactionType.INCOME -> R.color.income_color
                TransactionType.EXPENSE -> R.color.brand_primary
                TransactionType.TRANSFER -> R.color.account_bank
            }
        )
        binding.tvAmountDisplay.setTextColor(amountColor)

        val hasOp = calculator.hasOperator()
        binding.tvCalcPreview.isVisible = hasOp
        if (hasOp) {
            val previewCents = calculator.evaluateToCents()
            binding.tvCalcPreview.text = "= ${Formatters.formatCurrency(previewCents)}"
        }

        binding.keySubmit.text = if (hasOp) "=" else getString(R.string.save)
        binding.keySubmit.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(ctx, R.color.brand_primary)
        )
    }

    private fun refreshDateChip() {
        binding.tvDateLabel.text = Formatters.formatDateChipLabel(selectedTimestampMillis)
    }

    private fun showDatePicker() {
        val cal = Calendar.getInstance().apply { timeInMillis = selectedTimestampMillis }
        showMuntjacDatePickerSheet(initialTimestampMillis = selectedTimestampMillis) { year, month, dayOfMonth ->
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, month)
            cal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
            selectedTimestampMillis = cal.timeInMillis
            refreshDateChip()
        }
    }

    private fun submitTransaction() {
        val amountCents = calculator.evaluateToCents()
        if (amountCents <= 0L) {
            Toast.makeText(requireContext(), R.string.amount_must_be_positive, Toast.LENGTH_SHORT).show()
            return
        }

        if (selectedType == TransactionType.TRANSFER) {
            if (selectedAccountId == selectedToAccountId) {
                Toast.makeText(requireContext(), R.string.transfer_same_account_error, Toast.LENGTH_SHORT).show()
                return
            }
        } else if (selectedCategoryId == NO_ID) {
            return
        }

        val effectiveCategoryId = if (selectedType == TransactionType.TRANSFER) {
            AccountingRepository.TRANSFER_CATEGORY_ID
        } else {
            selectedCategoryId
        }
        val effectiveToAccountId = if (selectedType == TransactionType.TRANSFER) {
            selectedToAccountId
        } else {
            null
        }

        val note = binding.etNote.text?.toString().orEmpty()
        val effectiveInvoice = if (selectedType == TransactionType.EXPENSE) selectedInvoiceNumber else null
        if (editingTransactionId == NO_ID) {
            viewModel.addTransaction(
                type = selectedType,
                amountCents = amountCents,
                accountId = selectedAccountId,
                categoryId = effectiveCategoryId,
                note = note,
                timestampMillis = selectedTimestampMillis,
                toAccountId = effectiveToAccountId,
                invoiceNumber = effectiveInvoice
            )
        } else {
            viewModel.updateTransaction(
                TransactionEntity(
                    id = editingTransactionId,
                    type = selectedType,
                    amountCents = amountCents,
                    accountId = selectedAccountId,
                    categoryId = effectiveCategoryId,
                    note = note,
                    timestampMillis = selectedTimestampMillis,
                    toAccountId = effectiveToAccountId,
                    invoiceNumber = effectiveInvoice
                )
            )
        }
        dismiss()
    }

    private fun confirmDeleteTransaction() {
        if (editingTransactionId == NO_ID) return

        val message = if (selectedType == TransactionType.TRANSFER) {
            getString(
                R.string.delete_transfer_confirm_message,
                accountDisplayName(selectedAccountId),
                accountDisplayName(selectedToAccountId)
            )
        } else {
            getString(R.string.delete_confirm_message, accountDisplayName(selectedAccountId))
        }

        showMuntjacConfirmSheet(
            title = getString(R.string.delete_confirm_title),
            message = message,
            confirmText = getString(R.string.delete),
            isDestructive = true
        ) {
            viewModel.deleteTransaction(editingTransactionId)
            dismiss()
        }
    }

    private fun accountDisplayName(id: Long): String =
        accounts.firstOrNull { it.id == id }?.name ?: when (id) {
            AccountType.BANK.defaultId -> AccountType.BANK.displayName
            AccountType.COINS.defaultId -> AccountType.COINS.displayName
            else -> AccountType.CASH.displayName
        }

    private fun defaultOtherAccountId(currentId: Long): Long =
        accounts.firstOrNull { it.id != currentId }?.id
            ?: if (currentId == AccountType.BANK.defaultId) AccountType.CASH.defaultId else AccountType.BANK.defaultId

    private fun showAddCustomCategoryDialog() {
        showMuntjacAddCategorySheet { name, iconKey, colorInt ->
            viewModel.addCustomCategory(
                name = name,
                type = selectedType,
                iconKey = iconKey,
                colorInt = colorInt
            ) { newId ->
                selectedCategoryId = newId
            }
        }
    }

    private fun hideSystemKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.etNote.windowToken, 0)
        binding.etNote.clearFocus()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "AddEditTransactionBottomSheet"
        private const val NO_ID = -1L
        private const val ARG_TX_ID = "arg_tx_id"
        private const val ARG_TYPE = "arg_type"
        private const val ARG_AMOUNT_CENTS = "arg_amount_cents"
        private const val ARG_ACCOUNT_ID = "arg_account_id"
        private const val ARG_TO_ACCOUNT_ID = "arg_to_account_id"
        private const val ARG_CATEGORY_ID = "arg_category_id"
        private const val ARG_NOTE = "arg_note"
        private const val ARG_TIMESTAMP = "arg_timestamp"
        private const val ARG_INVOICE_NUMBER = "arg_invoice_number"

        fun newAddInstance(): AddEditTransactionBottomSheet = AddEditTransactionBottomSheet()

        fun newTransferInstance(): AddEditTransactionBottomSheet {
            return AddEditTransactionBottomSheet().apply {
                arguments = Bundle().apply {
                    putString(ARG_TYPE, TransactionType.TRANSFER.name)
                }
            }
        }

        fun newEditInstance(tx: TransactionEntity): AddEditTransactionBottomSheet {
            return AddEditTransactionBottomSheet().apply {
                arguments = Bundle().apply {
                    putLong(ARG_TX_ID, tx.id)
                    putString(ARG_TYPE, tx.type.name)
                    putLong(ARG_AMOUNT_CENTS, tx.amountCents)
                    putLong(ARG_ACCOUNT_ID, tx.accountId)
                    putLong(ARG_TO_ACCOUNT_ID, tx.toAccountId ?: NO_ID)
                    putLong(ARG_CATEGORY_ID, tx.categoryId)
                    putString(ARG_NOTE, tx.note)
                    putLong(ARG_TIMESTAMP, tx.timestampMillis)
                    putString(ARG_INVOICE_NUMBER, tx.invoiceNumber)
                }
            }
        }
    }
}

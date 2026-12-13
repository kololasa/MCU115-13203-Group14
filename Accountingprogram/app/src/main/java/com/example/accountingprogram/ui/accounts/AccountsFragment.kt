package com.example.accountingprogram.ui.accounts

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.accountingprogram.R
import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.data.AccountType
import com.example.accountingprogram.databinding.FragmentAccountsBinding
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.entry.AddEditTransactionBottomSheet
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.view.PieSlice
import com.example.accountingprogram.util.AccountingInsightsMath
import com.example.accountingprogram.util.CategoryIconCatalog
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.UiMotion.animateCurrencyTo
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

class AccountsFragment : Fragment() {

    private var _binding: FragmentAccountsBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AccountingViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAccountsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[AccountingViewModel::class.java]

        binding.btnQuickTransfer.attachBouncePress(0.92f)
        binding.btnAddAccount.attachBouncePress(0.92f)

        binding.btnQuickTransfer.setOnClickListener { v ->
            v.hapticTick()
            if (parentFragmentManager.findFragmentByTag(AddEditTransactionBottomSheet.TAG) == null) {
                AddEditTransactionBottomSheet.newTransferInstance()
                    .show(parentFragmentManager, AddEditTransactionBottomSheet.TAG)
            }
        }

        binding.btnAddAccount.setOnClickListener { v ->
            v.hapticTick()
            showAddOrEditAccountDialog(existing = null)
        }

        binding.composeAccountsList.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.composeAccountsList.setContent {
            AccountingTheme {
                val accounts by viewModel.accounts.collectAsState()
                AccountsCardList(
                    accounts = accounts,
                    onClickAccount = { acc -> showAddOrEditAccountDialog(acc) }
                )
            }
        }

        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.accounts.collect { accounts ->
                        bindAccountsHero(accounts)
                    }
                }
            }
        }
    }

    private fun bindAccountsHero(accounts: List<AccountEntity>) {
        val overview = AccountingInsightsMath.computeAssetsOverview(accounts)
        binding.tvTotalAssets.animateCurrencyTo(overview.netWorthCents)

        binding.tvNetWorthBreakdown.text = if (overview.totalLiabilitiesCents > 0L) {
            "總資產 ${Formatters.formatCurrency(overview.totalAssetsCents)} · 負債 ${Formatters.formatCurrency(overview.totalLiabilitiesCents)} · 共 ${accounts.size} 個帳戶"
        } else {
            "共 ${accounts.size} 個帳戶 · 點擊任一帳戶即可調整或管理"
        }

        // Dynamic ratio bar
        val positiveTotal = accounts.sumOf { it.balanceCents.coerceAtLeast(0L) }
        binding.barAssetRatio.removeAllViews()
        val ctx = requireContext()
        if (positiveTotal > 0L) {
            accounts.filter { it.balanceCents > 0L }.forEach { acc ->
                val seg = View(ctx).apply {
                    setBackgroundColor(acc.colorInt)
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        acc.balanceCents.toFloat()
                    )
                }
                binding.barAssetRatio.addView(seg)
            }
        } else {
            accounts.forEach { acc ->
                val seg = View(ctx).apply {
                    setBackgroundColor(acc.colorInt)
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        1f
                    )
                }
                binding.barAssetRatio.addView(seg)
            }
        }

        val slices = accounts
            .filter { it.balanceCents > 0L }
            .map { PieSlice(it.name, it.balanceCents.toFloat(), it.colorInt) }

        binding.pieAssetsPreview.setData(
            newSlices = slices,
            title = "淨資產",
            amountText = Formatters.formatCurrency(overview.netWorthCents),
            animate = true
        )
    }

    private fun showAddOrEditAccountDialog(existing: AccountEntity?) {
        val ctx = requireContext()
        val density = resources.displayMetrics.density
        val padH = (20 * density).toInt()
        val padT = (12 * density).toInt()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padT, padH, 0)
        }

        val nameLayout = TextInputLayout(ctx).apply {
            hint = "帳戶名稱（例：台新 Richart、玉山信用卡、LINE Pay）"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val nameEdit = TextInputEditText(ctx).apply {
            setText(existing?.name.orEmpty())
            isSingleLine = true
        }
        nameLayout.addView(nameEdit)
        root.addView(nameLayout)

        val balanceLayout = TextInputLayout(ctx).apply {
            hint = getString(R.string.edit_balance_hint)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (10 * density).toInt() }
        }
        val balanceEdit = TextInputEditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or
                InputType.TYPE_NUMBER_FLAG_SIGNED
            setText(if (existing != null) Formatters.formatEditableAmount(existing.balanceCents) else "0")
            selectAll()
        }
        balanceLayout.addView(balanceEdit)
        root.addView(balanceLayout)

        val typeGroup = RadioGroup(ctx).apply {
            orientation = RadioGroup.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (10 * density).toInt() }
        }
        var selectedType = existing?.type ?: AccountType.BANK
        val isBuiltIn = existing != null && existing.id in 1L..3L
        if (!isBuiltIn) {
            AccountType.entries.forEach { accType ->
                val rb = RadioButton(ctx).apply {
                    text = if (accType.isLiability) "${accType.displayName}（負債帳戶）" else accType.displayName
                    isChecked = accType == selectedType
                    setOnClickListener { selectedType = accType }
                }
                typeGroup.addView(rb)
            }
            root.addView(typeGroup)
        }

        val builder = MaterialAlertDialogBuilder(ctx)
            .setTitle(if (existing == null) "新增自訂帳戶" else "編輯「${existing.name}」")
            .setView(root)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val name = nameEdit.text?.toString()?.trim().orEmpty()
                val cents = Formatters.parseCurrencyToCents(balanceEdit.text?.toString().orEmpty())
                when {
                    name.isEmpty() -> Toast.makeText(ctx, "請輸入帳戶名稱", Toast.LENGTH_SHORT).show()
                    cents == null -> Toast.makeText(ctx, R.string.invalid_amount_error, Toast.LENGTH_SHORT).show()
                    existing == null -> {
                        viewModel.addCustomAccount(
                            name = name,
                            type = selectedType,
                            balanceCents = cents,
                            colorInt = selectedType.colorHex
                        ) {
                            if (isAdded) Toast.makeText(ctx, "已新增帳戶「$name」", Toast.LENGTH_SHORT).show()
                        }
                    }
                    else -> {
                        viewModel.updateAccount(
                            existing.copy(
                                name = name,
                                type = if (isBuiltIn) existing.type else selectedType,
                                balanceCents = cents,
                                colorInt = if (isBuiltIn) existing.colorInt else selectedType.colorHex
                            )
                        )
                    }
                }
            }
            .setNegativeButton(R.string.cancel, null)

        if (existing != null && !isBuiltIn) {
            builder.setNeutralButton(R.string.delete) { _, _ ->
                viewModel.deleteAccountIfUnused(existing.id) { deleted ->
                    if (!isAdded) return@deleteAccountIfUnused
                    val msg = if (deleted) {
                        "已刪除帳戶「${existing.name}」"
                    } else {
                        "此帳戶仍有收支紀錄，請先移除或轉移紀錄後再刪除"
                    }
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                }
            }
        }

        builder.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

@Composable
private fun AccountsCardList(
    accounts: List<AccountEntity>,
    onClickAccount: (AccountEntity) -> Unit
) {
    val positiveTotal = accounts.sumOf { it.balanceCents.coerceAtLeast(0L) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        accounts.forEach { acc ->
            val shareText = when {
                acc.type.isLiability && acc.balanceCents < 0L -> "信用卡待繳（計入負債）"
                acc.balanceCents < 0L -> "目前為負餘額"
                positiveTotal <= 0L -> "${acc.type.displayName} · 佔比 0.0%"
                else -> "${acc.type.displayName} · 佔正資產 ${Formatters.formatPercent(acc.balanceCents.toFloat() / positiveTotal.toFloat())}"
            }
            val accent = Color(acc.colorInt)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onClickAccount(acc) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(CategoryIconCatalog.iconResForKey(acc.type.iconKey)),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = acc.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = shareText,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.formatCurrency(acc.balanceCents),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (acc.balanceCents < 0L) Color(0xFFC85A48) else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "調整",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

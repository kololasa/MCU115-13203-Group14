package com.example.accountingprogram.ui.accounts

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.accountingprogram.data.AccountEntity
import com.example.accountingprogram.databinding.FragmentAccountsBinding
import com.example.accountingprogram.ui.AccountingViewModel
import com.example.accountingprogram.ui.components.showMuntjacAccountEditorSheet
import com.example.accountingprogram.ui.components.showMuntjacConfirmSheet
import com.example.accountingprogram.ui.entry.AddEditTransactionBottomSheet
import com.example.accountingprogram.ui.theme.AccountingTheme
import com.example.accountingprogram.ui.theme.MuntjacShapes
import com.example.accountingprogram.ui.theme.MuntjacTheme
import com.example.accountingprogram.ui.view.PieSlice
import com.example.accountingprogram.util.AccountingInsightsMath
import com.example.accountingprogram.util.CategoryIconCatalog
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.UiMotion.animateCurrencyTo
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick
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
            showAddOrEditAccountSheet(existing = null)
        }

        binding.composeAccountsList.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
        )
        binding.composeAccountsList.setContent {
            AccountingTheme {
                val accounts by viewModel.accounts.collectAsState()
                AccountsCardList(
                    accounts = accounts,
                    onClickAccount = { acc -> showAddOrEditAccountSheet(acc) }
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

    private fun showAddOrEditAccountSheet(existing: AccountEntity?) {
        val ctx = requireContext()
        showMuntjacAccountEditorSheet(
            existing = existing,
            onSave = { name, type, cents ->
                if (existing == null) {
                    viewModel.addCustomAccount(
                        name = name,
                        type = type,
                        balanceCents = cents,
                        colorInt = type.colorHex
                    ) {
                        if (isAdded) Toast.makeText(ctx, "已新增帳戶「$name」", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    val isBuiltIn = existing.id in 1L..3L
                    viewModel.updateAccount(
                        existing.copy(
                            name = name,
                            type = if (isBuiltIn) existing.type else type,
                            balanceCents = cents,
                            colorInt = if (isBuiltIn) existing.colorInt else type.colorHex
                        )
                    )
                }
            },
            onDelete = if (existing != null && existing.id !in 1L..3L) {
                {
                    showMuntjacConfirmSheet(
                        title = "確定刪除「${existing.name}」？",
                        message = "若此帳戶沒有綁定任何收支明細將會永久刪除，確定要繼續嗎？",
                        confirmText = "確定刪除",
                        isDestructive = true
                    ) {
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
            } else null
        )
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
                    .clip(MuntjacShapes.Card)
                    .clickable { onClickAccount(acc) },
                shape = MuntjacShapes.Card,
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
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = shareText,
                            fontSize = 12.sp,
                            color = MuntjacTheme.colors.secondaryTextAccessible,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.formatCurrency(acc.balanceCents),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (acc.balanceCents < 0L) MuntjacTheme.colors.expense
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 9.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "調整",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MuntjacTheme.colors.secondaryTextAccessible
                            )
                        }
                    }
                }
            }
        }
    }
}

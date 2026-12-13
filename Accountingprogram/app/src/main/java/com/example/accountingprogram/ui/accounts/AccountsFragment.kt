package com.example.accountingprogram.ui.accounts

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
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
import com.example.accountingprogram.ui.view.PieSlice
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
    private var currentAccounts: Map<AccountType, AccountEntity> = emptyMap()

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

        binding.cardBank.attachBouncePress(0.97f)
        binding.cardCash.attachBouncePress(0.97f)
        binding.cardCoins.attachBouncePress(0.97f)
        binding.btnQuickTransfer.attachBouncePress(0.92f)

        binding.cardBank.setOnClickListener { v ->
            v.hapticTick()
            currentAccounts[AccountType.BANK]?.let { showEditBalanceDialog(it) }
        }
        binding.cardCash.setOnClickListener { v ->
            v.hapticTick()
            currentAccounts[AccountType.CASH]?.let { showEditBalanceDialog(it) }
        }
        binding.cardCoins.setOnClickListener { v ->
            v.hapticTick()
            currentAccounts[AccountType.COINS]?.let { showEditBalanceDialog(it) }
        }
        binding.btnQuickTransfer.setOnClickListener { v ->
            v.hapticTick()
            if (parentFragmentManager.findFragmentByTag(AddEditTransactionBottomSheet.TAG) == null) {
                AddEditTransactionBottomSheet.newTransferInstance()
                    .show(parentFragmentManager, AddEditTransactionBottomSheet.TAG)
            }
        }

        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.accounts.collect { accounts ->
                        currentAccounts = accounts.associateBy { it.type }
                        bindAccounts(accounts)
                    }
                }
            }
        }
    }

    private fun bindAccounts(accounts: List<AccountEntity>) {
        val totalCents = accounts.sumOf { it.balanceCents }
        binding.tvTotalAssets.animateCurrencyTo(totalCents)

        val positiveTotal = accounts.sumOf { it.balanceCents.coerceAtLeast(0L) }

        fun shareText(balanceCents: Long): String = when {
            balanceCents < 0L -> "目前為負餘額"
            positiveTotal <= 0L -> "佔比 0.0%"
            else -> "佔正資產 ${Formatters.formatPercent(balanceCents.toFloat() / positiveTotal.toFloat())}"
        }

        fun balanceColor(balanceCents: Long): Int {
            val res = if (balanceCents < 0L) R.color.expense_color else R.color.text_primary
            return ContextCompat.getColor(requireContext(), res)
        }

        currentAccounts[AccountType.BANK]?.let { bank ->
            binding.tvBankName.text = bank.name
            binding.tvBankBalance.animateCurrencyTo(bank.balanceCents)
            binding.tvBankBalance.setTextColor(balanceColor(bank.balanceCents))
            binding.tvBankPercent.text = shareText(bank.balanceCents)
        }

        currentAccounts[AccountType.CASH]?.let { cash ->
            binding.tvCashName.text = cash.name
            binding.tvCashBalance.animateCurrencyTo(cash.balanceCents)
            binding.tvCashBalance.setTextColor(balanceColor(cash.balanceCents))
            binding.tvCashPercent.text = shareText(cash.balanceCents)
        }

        currentAccounts[AccountType.COINS]?.let { coins ->
            binding.tvCoinsName.text = coins.name
            binding.tvCoinsBalance.animateCurrencyTo(coins.balanceCents)
            binding.tvCoinsBalance.setTextColor(balanceColor(coins.balanceCents))
            binding.tvCoinsPercent.text = shareText(coins.balanceCents)
        }

        val bankPos = (currentAccounts[AccountType.BANK]?.balanceCents ?: 0L).coerceAtLeast(0L)
        val cashPos = (currentAccounts[AccountType.CASH]?.balanceCents ?: 0L).coerceAtLeast(0L)
        val coinsPos = (currentAccounts[AccountType.COINS]?.balanceCents ?: 0L).coerceAtLeast(0L)

        fun setWeight(v: View, w: Float) {
            val lp = v.layoutParams as android.widget.LinearLayout.LayoutParams
            lp.weight = w
            v.layoutParams = lp
        }
        if (positiveTotal > 0L) {
            setWeight(binding.segBank, bankPos.toFloat())
            setWeight(binding.segCash, cashPos.toFloat())
            setWeight(binding.segCoins, coinsPos.toFloat())
        } else {
            setWeight(binding.segBank, 1f)
            setWeight(binding.segCash, 1f)
            setWeight(binding.segCoins, 1f)
        }

        val slices = accounts
            .filter { it.balanceCents > 0L }
            .map { PieSlice(it.name, it.balanceCents.toFloat(), it.type.colorHex) }

        binding.pieAssetsPreview.setData(
            newSlices = slices,
            title = getString(R.string.total_assets),
            amountText = Formatters.formatCurrency(totalCents),
            animate = true
        )
    }

    private fun showEditBalanceDialog(account: AccountEntity) {
        val ctx = requireContext()
        val inputLayout = TextInputLayout(ctx).apply {
            hint = getString(R.string.edit_balance_hint)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
        }
        val editText = TextInputEditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or
                InputType.TYPE_NUMBER_FLAG_SIGNED
            setText(Formatters.formatEditableAmount(account.balanceCents))
            selectAll()
        }
        inputLayout.addView(editText)

        val container = FrameLayout(ctx).apply {
            val padH = (20 * resources.displayMetrics.density).toInt()
            val padT = (12 * resources.displayMetrics.density).toInt()
            setPadding(padH, padT, padH, 0)
            addView(inputLayout)
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle(getString(R.string.edit_balance_title, account.name))
            .setView(container)
            .setPositiveButton(R.string.confirm) { _, _ ->
                val raw = editText.text?.toString().orEmpty()
                val cents = Formatters.parseCurrencyToCents(raw)
                if (cents == null) {
                    Toast.makeText(ctx, R.string.invalid_amount_error, Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.updateAccountBalance(account.id, cents)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

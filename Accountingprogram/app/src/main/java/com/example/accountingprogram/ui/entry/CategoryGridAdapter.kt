package com.example.accountingprogram.ui.entry

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.accountingprogram.R
import com.example.accountingprogram.data.CategoryEntity
import com.example.accountingprogram.databinding.ItemCategoryGridBinding
import com.example.accountingprogram.util.CategoryIconCatalog
import com.example.accountingprogram.util.UiMotion.attachBouncePress
import com.example.accountingprogram.util.UiMotion.hapticTick

class CategoryGridAdapter(
    private val onCategorySelected: (CategoryEntity) -> Unit,
    private val onAddCustomClicked: () -> Unit
) : RecyclerView.Adapter<CategoryGridAdapter.ViewHolder>() {

    private var categories: List<CategoryEntity> = emptyList()
    private var selectedCategoryId: Long = -1L

    fun submitData(newCategories: List<CategoryEntity>, selectedId: Long) {
        categories = newCategories
        selectedCategoryId = selectedId
        notifyDataSetChanged()
    }

    fun setSelectedId(selectedId: Long) {
        if (selectedCategoryId == selectedId) return
        selectedCategoryId = selectedId
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = categories.size + 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCategoryGridBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        if (position < categories.size) {
            val category = categories[position]
            holder.bindCategory(category, category.id == selectedCategoryId) {
                onCategorySelected(category)
            }
        } else {
            holder.bindAddCustom(onAddCustomClicked)
        }
    }

    class ViewHolder(
        private val binding: ItemCategoryGridBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bindCategory(
            category: CategoryEntity,
            isSelected: Boolean,
            onClick: () -> Unit
        ) {
            val ctx = binding.root.context
            val brandBrown = ContextCompat.getColor(ctx, R.color.brand_primary)
            val textPrimary = ContextCompat.getColor(ctx, R.color.text_primary)
            val textSecondary = ContextCompat.getColor(ctx, R.color.text_secondary)

            binding.tvName.text = category.name
            binding.ivIcon.setImageResource(CategoryIconCatalog.iconResForKey(category.iconKey))

            if (isSelected) {
                // Mockup 2: rounded warm square with chestnut border
                binding.rootItem.setBackgroundResource(R.drawable.bg_category_selected_box)
                binding.ivIcon.imageTintList = ColorStateList.valueOf(brandBrown)
                binding.tvName.setTextColor(textPrimary)
                binding.tvName.setTypeface(null, Typeface.BOLD)
            } else {
                binding.rootItem.setBackgroundResource(0)
                binding.ivIcon.imageTintList = ColorStateList.valueOf(brandBrown)
                binding.tvName.setTextColor(textSecondary)
                binding.tvName.setTypeface(null, Typeface.NORMAL)
            }

            binding.root.attachBouncePress(0.93f)
            binding.root.setOnClickListener { v ->
                v.hapticTick()
                onClick()
            }
        }

        fun bindAddCustom(onClick: () -> Unit) {
            val ctx = binding.root.context
            binding.tvName.text = ctx.getString(R.string.add_custom_category)
            binding.tvName.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
            binding.tvName.setTypeface(null, Typeface.NORMAL)
            binding.rootItem.setBackgroundResource(0)
            binding.ivIcon.setImageResource(R.drawable.ic_add)
            binding.ivIcon.imageTintList = ColorStateList.valueOf(
                ContextCompat.getColor(ctx, R.color.brand_primary)
            )
            binding.root.attachBouncePress(0.93f)
            binding.root.setOnClickListener { v ->
                v.hapticTick()
                onClick()
            }
        }
    }
}

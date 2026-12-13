package com.example.accountingprogram.util

import androidx.annotation.DrawableRes
import com.example.accountingprogram.R

data class IconOption(
    val key: String,
    @DrawableRes val resId: Int,
    val label: String
)

object CategoryIconCatalog {

    val selectableIcons: List<IconOption> = listOf(
        IconOption("food", R.drawable.ic_cat_food, "餐飲"),
        IconOption("coffee", R.drawable.ic_cat_coffee, "飲品"),
        IconOption("transport", R.drawable.ic_cat_transport, "交通"),
        IconOption("shopping", R.drawable.ic_cat_shopping, "購物"),
        IconOption("entertainment", R.drawable.ic_cat_entertainment, "娛樂"),
        IconOption("daily", R.drawable.ic_cat_daily, "日用"),
        IconOption("home", R.drawable.ic_cat_home, "居家"),
        IconOption("medical", R.drawable.ic_cat_medical, "醫療"),
        IconOption("education", R.drawable.ic_cat_education, "學習"),
        IconOption("fitness", R.drawable.ic_cat_fitness, "運動"),
        IconOption("pet", R.drawable.ic_cat_pet, "寵物"),
        IconOption("gift", R.drawable.ic_cat_gift, "禮金"),
        IconOption("salary", R.drawable.ic_cat_salary, "薪資"),
        IconOption("bonus", R.drawable.ic_cat_bonus, "獎金"),
        IconOption("investment", R.drawable.ic_cat_investment, "投資"),
        IconOption("other", R.drawable.ic_cat_other, "其他")
    )

    val selectableColors: List<Int> = listOf(
        0xFFD97264.toInt(), // Terracotta Coral
        0xFFD99559.toInt(), // Caramel Apricot
        0xFFD99B4E.toInt(), // Honey Mustard
        0xFF88A866.toInt(), // Olive Matcha
        0xFF4E9A74.toInt(), // Forest Sage
        0xFF5BA396.toInt(), // Soft Mint Teal
        0xFF5B8FB9.toInt(), // Denim Mist
        0xFF7B87B8.toInt(), // Periwinkle Slate
        0xFF947EB5.toInt(), // Lavender Taupe
        0xFFD47B92.toInt(), // Dusty Rose
        0xFF9E9286.toInt()  // Warm Linen Gray
    )

    @DrawableRes
    fun iconResForKey(key: String): Int = when (key) {
        "food" -> R.drawable.ic_cat_food
        "coffee" -> R.drawable.ic_cat_coffee
        "transport" -> R.drawable.ic_cat_transport
        "shopping" -> R.drawable.ic_cat_shopping
        "entertainment" -> R.drawable.ic_cat_entertainment
        "daily" -> R.drawable.ic_cat_daily
        "home" -> R.drawable.ic_cat_home
        "medical" -> R.drawable.ic_cat_medical
        "education" -> R.drawable.ic_cat_education
        "fitness" -> R.drawable.ic_cat_fitness
        "pet" -> R.drawable.ic_cat_pet
        "gift", "allowance" -> R.drawable.ic_cat_gift
        "salary", "parttime" -> R.drawable.ic_cat_salary
        "bonus" -> R.drawable.ic_cat_bonus
        "investment" -> R.drawable.ic_cat_investment
        "bank" -> R.drawable.ic_account_bank
        "cash" -> R.drawable.ic_account_cash
        "coins" -> R.drawable.ic_account_coins
        "ewallet" -> R.drawable.ic_account_cash
        "credit_card" -> R.drawable.ic_account_bank
        "transfer" -> R.drawable.ic_transfer
        else -> R.drawable.ic_cat_other
    }
}

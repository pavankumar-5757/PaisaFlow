package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryItem(
    val id: String,
    val name: String,
    val type: TransactionType,
    val color: Color,
    val icon: ImageVector
)

/**
 * Helper function to return specific Material Icons based on transaction categories
 * like Food, Transport, and Shopping for better visual representation.
 */
fun getCategoryIcon(categoryName: String): ImageVector {
    val clean = categoryName.trim().lowercase()
    return when {
        // Food & Dining
        clean.contains("food") || clean.contains("dining") || clean.contains("restaurant") ||
            clean.contains("cafe") || clean.contains("coffee") || clean.contains("snack") ||
            clean.contains("swiggy") || clean.contains("zomato") || clean.contains("meal") ||
            clean.contains("burger") || clean.contains("pizza") || clean.contains("bakery") -> Icons.Default.Fastfood

        // Transport & Travel & Fuel
        clean.contains("transport") || clean.contains("travel") || clean.contains("cab") ||
            clean.contains("uber") || clean.contains("ola") || clean.contains("auto") ||
            clean.contains("taxi") || clean.contains("car") || clean.contains("bus") ||
            clean.contains("train") || clean.contains("metro") || clean.contains("flight") ||
            clean.contains("commute") || clean.contains("vehicle") || clean.contains("toll") -> Icons.Default.DirectionsCar

        clean.contains("fuel") || clean.contains("petrol") || clean.contains("diesel") ||
            clean.contains("gas station") || clean.contains("cng") -> Icons.Default.LocalGasStation

        // Shopping & Retail
        clean.contains("shopping") || clean.contains("cloth") || clean.contains("fashion") ||
            clean.contains("apparel") || clean.contains("mall") || clean.contains("amazon") ||
            clean.contains("flipkart") || clean.contains("myntra") || clean.contains("electronic") ||
            clean.contains("gadget") || clean.contains("retail") || clean.contains("store") -> Icons.Default.ShoppingBag

        // Groceries & Provisions
        clean.contains("grocer") || clean.contains("supermarket") || clean.contains("vegetable") ||
            clean.contains("fruit") || clean.contains("milk") || clean.contains("provision") ||
            clean.contains("blinkit") || clean.contains("instamart") || clean.contains("zepto") ||
            clean.contains("bigbasket") -> Icons.Default.LocalGroceryStore

        // Bills & Utilities
        clean.contains("bill") || clean.contains("utilit") || clean.contains("electric") ||
            clean.contains("water") || clean.contains("wifi") || clean.contains("recharge") ||
            clean.contains("internet") || clean.contains("broadband") || clean.contains("dth") ||
            clean.contains("postpaid") || clean.contains("gas bill") -> Icons.Default.ReceiptLong

        // Rent & Housing
        clean.contains("hous") || clean.contains("rent") || clean.contains("flat") ||
            clean.contains("apartment") || clean.contains("home") || clean.contains("maintenance") ||
            clean.contains("furniture") -> Icons.Default.Weekend

        // Entertainment & OTT
        clean.contains("entertain") || clean.contains("movie") || clean.contains("cinema") ||
            clean.contains("theatre") || clean.contains("ott") || clean.contains("netflix") ||
            clean.contains("prime") || clean.contains("hotstar") || clean.contains("game") ||
            clean.contains("gaming") || clean.contains("music") || clean.contains("spotify") -> Icons.Default.Movie

        // Healthcare & Medical
        clean.contains("health") || clean.contains("medic") || clean.contains("hospital") ||
            clean.contains("clinic") || clean.contains("doctor") || clean.contains("pharma") ||
            clean.contains("chemist") || clean.contains("dentist") -> Icons.Default.LocalHospital

        // Education & Books
        clean.contains("educat") || clean.contains("school") || clean.contains("college") ||
            clean.contains("tuition") || clean.contains("course") || clean.contains("book") ||
            clean.contains("fee") || clean.contains("exam") -> Icons.Default.School

        // Fitness & Sports
        clean.contains("fit") || clean.contains("gym") || clean.contains("sport") ||
            clean.contains("workout") || clean.contains("yoga") -> Icons.Default.FitnessCenter

        // Salary & Career
        clean.contains("salary") || clean.contains("wage") || clean.contains("paycheck") ||
            clean.contains("stipend") || clean.contains("job") -> Icons.Default.Work

        // Investments & Stocks
        clean.contains("invest") || clean.contains("stock") || clean.contains("share") ||
            clean.contains("mutual fund") || clean.contains("trad") || clean.contains("crypto") ||
            clean.contains("gold") || clean.contains("dividend") -> Icons.Default.TrendingUp

        // Gifts & Grants
        clean.contains("gift") || clean.contains("grant") || clean.contains("donat") ||
            clean.contains("charity") -> Icons.Default.CardGiftcard

        // Cashback, Refunds & Savings
        clean.contains("cashback") || clean.contains("refund") || clean.contains("reward") ||
            clean.contains("discount") || clean.contains("interest") || clean.contains("bonus") -> Icons.Default.AccountBalance

        // P2P and Transfers
        clean.contains("p2p") || clean.contains("friend") || clean.contains("upi") ||
            clean.contains("contact") -> Icons.Default.SwapHoriz

        clean.contains("transfer") || clean.contains("self transfer") -> Icons.Default.SyncAlt

        clean.contains("freelance") || clean.contains("business") || clean.contains("consult") -> Icons.Default.Payments

        // Default fallback icon
        else -> Icons.Default.Payments
    }
}

/**
 * Helper function to return specific vibrant theme color based on transaction category.
 */
fun getCategoryColor(categoryName: String): Color {
    val clean = categoryName.trim().lowercase()
    return when {
        clean.contains("food") || clean.contains("dining") || clean.contains("restaurant") || clean.contains("swiggy") || clean.contains("zomato") -> Color(0xFFF97316) // Warm Orange
        clean.contains("transport") || clean.contains("travel") || clean.contains("fuel") || clean.contains("petrol") || clean.contains("cab") -> Color(0xFFEAB308) // Amber
        clean.contains("shopping") || clean.contains("cloth") || clean.contains("fashion") || clean.contains("amazon") || clean.contains("flipkart") -> Color(0xFFEC4899) // Pink
        clean.contains("grocer") || clean.contains("supermarket") || clean.contains("blinkit") || clean.contains("zepto") -> Color(0xFF10B981) // Emerald
        clean.contains("bill") || clean.contains("utilit") || clean.contains("electric") || clean.contains("recharge") -> Color(0xFF3B82F6) // Blue
        clean.contains("hous") || clean.contains("rent") || clean.contains("home") -> Color(0xFF8B5CF6) // Purple
        clean.contains("entertain") || clean.contains("movie") || clean.contains("netflix") || clean.contains("game") -> Color(0xFF06B6D4) // Cyan
        clean.contains("health") || clean.contains("medic") || clean.contains("hospital") || clean.contains("doctor") -> Color(0xFFEF4444) // Red
        clean.contains("educat") || clean.contains("school") || clean.contains("book") -> Color(0xFF6366F1) // Indigo
        clean.contains("fit") || clean.contains("gym") || clean.contains("sport") -> Color(0xFF14B8A6) // Teal
        clean.contains("salary") || clean.contains("wage") -> Color(0xFF10B981) // Green
        clean.contains("invest") || clean.contains("stock") -> Color(0xFF8B5CF6) // Purple
        clean.contains("gift") -> Color(0xFFEC4899) // Pink
        clean.contains("cashback") || clean.contains("refund") -> Color(0xFFF59E0B) // Amber
        clean.contains("transfer") -> Color(0xFF0284C7) // Sky Blue
        clean.contains("p2p") -> Color(0xFF6366F1) // Indigo
        else -> Color(0xFF64748B) // Slate Gray
    }
}

object CategoryConstants {
    val expenseCategories = listOf(
        CategoryItem("p2p", "P2P (Normal / Transfer)", TransactionType.DEBIT, Color(0xFF6366F1), Icons.Default.SwapHoriz),
        CategoryItem("transfer", "Self Transfer", TransactionType.DEBIT, Color(0xFF0284C7), Icons.Default.SyncAlt),
        CategoryItem("food", "Food & Dining", TransactionType.DEBIT, Color(0xFFF97316), Icons.Default.Fastfood),
        CategoryItem("groceries", "Groceries", TransactionType.DEBIT, Color(0xFF10B981), Icons.Default.LocalGroceryStore),
        CategoryItem("shopping", "Shopping", TransactionType.DEBIT, Color(0xFFEC4899), Icons.Default.ShoppingBag),
        CategoryItem("bills", "Bills & Utilities", TransactionType.DEBIT, Color(0xFF3B82F6), Icons.Default.ReceiptLong),
        CategoryItem("housing", "Rent & Housing", TransactionType.DEBIT, Color(0xFF8B5CF6), Icons.Default.Weekend),
        CategoryItem("transport", "Transport & Fuel", TransactionType.DEBIT, Color(0xFFEAB308), Icons.Default.LocalGasStation),
        CategoryItem("entertainment", "Entertainment", TransactionType.DEBIT, Color(0xFF06B6D4), Icons.Default.Movie),
        CategoryItem("healthcare", "Health & Medical", TransactionType.DEBIT, Color(0xFFEF4444), Icons.Default.LocalHospital),
        CategoryItem("education", "Education", TransactionType.DEBIT, Color(0xFF6366F1), Icons.Default.School),
        CategoryItem("fitness", "Fitness & Sports", TransactionType.DEBIT, Color(0xFF14B8A6), Icons.Default.FitnessCenter),
        CategoryItem("other_expense", "Other Expense", TransactionType.DEBIT, Color(0xFF64748B), Icons.Default.Payments)
    )

    val incomeCategories = listOf(
        CategoryItem("salary", "Salary", TransactionType.CREDIT, Color(0xFF10B981), Icons.Default.Work),
        CategoryItem("p2p_income", "P2P (Received)", TransactionType.CREDIT, Color(0xFF6366F1), Icons.Default.SwapHoriz),
        CategoryItem("transfer_income", "Self Transfer", TransactionType.CREDIT, Color(0xFF0284C7), Icons.Default.SyncAlt),
        CategoryItem("freelance", "Freelance / Business", TransactionType.CREDIT, Color(0xFF3B82F6), Icons.Default.Payments),
        CategoryItem("investments", "Investments", TransactionType.CREDIT, Color(0xFF8B5CF6), Icons.Default.TrendingUp),
        CategoryItem("gifts", "Gifts & Grants", TransactionType.CREDIT, Color(0xFFEC4899), Icons.Default.CardGiftcard),
        CategoryItem("cashback", "Cashback & Refunds", TransactionType.CREDIT, Color(0xFFF59E0B), Icons.Default.AccountBalance),
        CategoryItem("other_income", "Other Income", TransactionType.CREDIT, Color(0xFF14B8A6), Icons.Default.Payments)
    )

    val allCategories = expenseCategories + incomeCategories

    fun getCategoryByName(name: String): CategoryItem {
        val trimmed = name.trim()
        val exactMatch = allCategories.find { it.name.equals(trimmed, ignoreCase = true) }
        if (exactMatch != null) return exactMatch

        // Check common aliases (e.g. "Food" -> "Food & Dining", "Transport" -> "Transport & Fuel", "Bills" -> "Bills & Utilities")
        val clean = trimmed.lowercase()
        val aliasMatch = allCategories.find {
            val catLower = it.name.lowercase()
            catLower.contains(clean) || clean.contains(catLower.substringBefore(" &").substringBefore(" /"))
        }
        if (aliasMatch != null) {
            return aliasMatch.copy(
                name = trimmed,
                icon = getCategoryIcon(trimmed),
                color = getCategoryColor(trimmed)
            )
        }

        return CategoryItem(
            id = "custom_${clean.replace(" ", "_")}",
            name = trimmed,
            type = TransactionType.DEBIT,
            color = getCategoryColor(trimmed),
            icon = getCategoryIcon(trimmed)
        )
    }
}

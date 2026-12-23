package com.example.util

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object CurrencyUtils {

    private val symbols = DecimalFormatSymbols(Locale("en", "IN")).apply {
        currencySymbol = "₹"
    }

    // ThreadLocal DecimalFormat instances for high concurrency and zero garbage allocation during fast scroll/swipe
    private val dfWithDecimals = ThreadLocal.withInitial {
        DecimalFormat("##,##,##0.00", symbols)
    }

    private val dfWithoutDecimals = ThreadLocal.withInitial {
        DecimalFormat("##,##,##0", symbols)
    }

    /**
     * Formats an amount into standard Indian Rupee notation, e.g. ₹1,24,500.00 or ₹2,500
     */
    fun formatInr(amount: Double, showDecimals: Boolean = true): String {
        val isNegative = amount < 0
        val absAmount = Math.abs(amount)
        val df = if (showDecimals) dfWithDecimals.get() else dfWithoutDecimals.get()
        val formatted = df.format(absAmount)
        return if (isNegative) {
            "-₹$formatted"
        } else {
            "₹$formatted"
        }
    }

    /**
     * Formats signed amount: +₹5,000.00 or -₹2,500.00
     */
    fun formatSigned(amount: Double, isCredit: Boolean): String {
        val absVal = Math.abs(amount)
        val formatted = formatInr(absVal, showDecimals = true)
        return if (isCredit) "+$formatted" else "-$formatted"
    }

    /**
     * Safely parse user input string to Double
     */
    fun parseAmount(input: String): Double? {
        val sanitized = input.replace("₹", "").replace(",", "").trim()
        return sanitized.toDoubleOrNull()
    }

    /** Parses an amount expression such as `120 + 45.50` without floating-point addition drift. */
    fun parseAmountExpression(input: String): Double? {
        val sanitized = input.replace("₹", "").replace(",", "").trim()
        if (sanitized.isBlank()) return null

        return try {
            val parts = sanitized.split('+')
            if (parts.any { it.isBlank() }) return null

            val total = parts.fold(BigDecimal.ZERO) { sum, part ->
                sum.add(BigDecimal(part.trim()))
            }
            total.toDouble().takeIf { it.isFinite() }
        } catch (_: NumberFormatException) {
            null
        }
    }
}

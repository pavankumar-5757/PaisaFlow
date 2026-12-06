package com.example.util

import com.example.data.model.CategoryConstants
import com.example.data.model.PredefinedBanks
import com.example.data.model.TransactionType
import java.util.UUID
import java.util.regex.Pattern

data class ParsedBankTransaction(
    val id: String = UUID.randomUUID().toString(),
    val sender: String,
    val bankName: String,
    val accountSnippet: String?,
    val amount: Double,
    val type: TransactionType,
    val category: String,
    val note: String,
    val timestamp: Long,
    val balanceAfter: Double? = null,
    val rawBody: String,
    var targetAccountId: Long? = null
)

object BankSmsParser {

    private val KNOWN_BANK_KEYWORDS = listOf(
        "HDFC" to "HDFC Bank",
        "SBI" to "State Bank of India (SBI)",
        "ICICI" to "ICICI Bank",
        "AXIS" to "Axis Bank",
        "KOTAK" to "Kotak Mahindra Bank",
        "PNB" to "Punjab National Bank (PNB)",
        "BOB" to "Bank of Baroda",
        "CANARA" to "Canara Bank",
        "UNION" to "Union Bank of India",
        "INDUS" to "IndusInd Bank",
        "YES" to "Yes Bank",
        "FED" to "Federal Bank",
        "IDFC" to "IDFC FIRST Bank",
        "PAYTM" to "Paytm Payments Bank",
        "AIRTEL" to "Airtel Payments Bank",
        "CITI" to "Citibank",
        "HSBC" to "HSBC Bank",
        "SCB" to "Standard Chartered",
        "RBL" to "RBL Bank",
        "BANDHAN" to "Bandhan Bank",
        "AUBANK" to "AU Small Finance Bank"
    )

    private val AMOUNT_PATTERN_1 = Pattern.compile(
        "(?i)(?:rs\\.?|inr|inr\\.)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"
    )
    private val AMOUNT_PATTERN_2 = Pattern.compile(
        "(?i)([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:rs\\.?|inr)"
    )
    private val AMOUNT_PATTERN_3 = Pattern.compile(
        "(?i)(?:debited|credited|spent|paid|withdrawn|sent|transferred)\\s+(?:by|with|of)?\\s*(?:rs\\.?|inr)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"
    )

    private val ACCOUNT_PATTERN_1 = Pattern.compile(
        "(?i)(?:a/c|acct|account|card|ac)\\s*(?:no\\.?)?\\s*[:\\s]*[*xX]*([0-9]{3,6})"
    )
    private val ACCOUNT_PATTERN_2 = Pattern.compile(
        "(?i)(?:ending with|ending in)\\s*[:\\s]*[*xX]*([0-9]{3,6})"
    )
    private val ACCOUNT_PATTERN_3 = Pattern.compile(
        "(?i)[*xX]+([0-9]{3,4})"
    )

    private val BAL_PATTERN = Pattern.compile(
        "(?i)(?:avl\\s*bal|avlbl\\s*bal|available\\s*bal|avail\\s*bal|balance\\s*is|bal\\s*is|total\\s*bal|bal:?)\\s*(?:rs\\.?|inr)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"
    )

    private val MERCHANT_PATTERN = Pattern.compile(
        "(?i)(?:at|to|towards|info[:\\s]+|vpa\\s+)\\s*([A-Za-z0-9\\s._&-]{2,32}?)(?:\\s+(?:on|ref|upi|avl|bal|avail|val|dated|limit|thru|through|for|using|\\.)|\\.|,|$)"
    )

    /**
     * Determines whether an SMS sender or message looks like a bank transaction message.
     */
    fun isBankSms(sender: String, body: String): Boolean {
        val upperSender = sender.uppercase()
        val upperBody = body.uppercase()

        val isKnownSender = KNOWN_BANK_KEYWORDS.any { (key, _) -> upperSender.contains(key) }
        val hasTransactionKeywords = (upperBody.contains("DEBIT") || upperBody.contains("CREDIT") ||
            upperBody.contains("SPENT") || upperBody.contains("PAID") || upperBody.contains("TRANSFERRED") ||
            upperBody.contains("WITHDRAWN") || upperBody.contains("RECEIVED")) &&
            (upperBody.contains("RS") || upperBody.contains("INR") || upperBody.contains("A/C") || upperBody.contains("ACCOUNT"))

        // Reject OTP or non-financial alert SMS
        val isOtp = upperBody.contains("OTP") || upperBody.contains("ONE TIME PASSWORD") ||
            upperBody.contains("VERIFICATION CODE") || upperBody.contains("DO NOT SHARE")

        return (isKnownSender || hasTransactionKeywords) && !isOtp
    }

    /**
     * Parses a bank SMS message into a structured ParsedBankTransaction.
     */
    fun parse(sender: String, body: String, timestamp: Long): ParsedBankTransaction? {
        if (!isBankSms(sender, body)) return null

        val upperBody = body.uppercase()
        val upperSender = sender.uppercase()

        // 1. Determine Bank Name
        var bankName = "Bank"
        for ((key, name) in KNOWN_BANK_KEYWORDS) {
            if (upperSender.contains(key) || upperBody.contains(key)) {
                bankName = name
                break
            }
        }
        if (bankName == "Bank") {
            val matchedPredefined = PredefinedBanks.list.find {
                upperSender.contains(it.shortCode) || upperBody.contains(it.shortCode) ||
                    upperBody.contains(it.name.uppercase())
            }
            if (matchedPredefined != null) {
                bankName = matchedPredefined.name
            }
        }

        // 2. Determine Transaction Type
        val isCredit = upperBody.contains("CREDITED") || upperBody.contains("RECEIVED") ||
            upperBody.contains("REFUNDED") || upperBody.contains("DEPOSITED") ||
            upperBody.contains("ADDED TO") || upperBody.contains("CASHBACK")

        val isDebit = upperBody.contains("DEBITED") || upperBody.contains("SPENT") ||
            upperBody.contains("PAID") || upperBody.contains("WITHDRAWN") ||
            upperBody.contains("SENT") || upperBody.contains("DEDUCTED") ||
            upperBody.contains("TXN OF") || upperBody.contains("PAYMENT OF")

        val type = when {
            isCredit -> TransactionType.CREDIT
            isDebit -> TransactionType.DEBIT
            else -> return null // Ambiguous message without credit/debit intent
        }

        // 3. Extract Amount
        var amount: Double? = null
        val matcher1 = AMOUNT_PATTERN_1.matcher(body)
        if (matcher1.find()) {
            amount = matcher1.group(1)?.replace(",", "")?.toDoubleOrNull()
        }
        if (amount == null) {
            val matcher2 = AMOUNT_PATTERN_2.matcher(body)
            if (matcher2.find()) {
                amount = matcher2.group(1)?.replace(",", "")?.toDoubleOrNull()
            }
        }
        if (amount == null) {
            val matcher3 = AMOUNT_PATTERN_3.matcher(body)
            if (matcher3.find()) {
                amount = matcher3.group(1)?.replace(",", "")?.toDoubleOrNull()
            }
        }
        if (amount == null || amount <= 0.0) return null

        // 4. Extract Account Number Snippet
        var accountSnippet: String? = null
        val accMatcher1 = ACCOUNT_PATTERN_1.matcher(body)
        if (accMatcher1.find()) {
            accountSnippet = accMatcher1.group(1)
        }
        if (accountSnippet == null) {
            val accMatcher2 = ACCOUNT_PATTERN_2.matcher(body)
            if (accMatcher2.find()) {
                accountSnippet = accMatcher2.group(1)
            }
        }
        if (accountSnippet == null) {
            val accMatcher3 = ACCOUNT_PATTERN_3.matcher(body)
            if (accMatcher3.find()) {
                accountSnippet = accMatcher3.group(1)
            }
        }

        // 5. Extract Available Balance if present
        var balanceAfter: Double? = null
        val balMatcher = BAL_PATTERN.matcher(body)
        if (balMatcher.find()) {
            balanceAfter = balMatcher.group(1)?.replace(",", "")?.toDoubleOrNull()
        }

        // 6. Extract Merchant / Note
        var merchantOrNote = ""
        val merchMatcher = MERCHANT_PATTERN.matcher(body)
        if (merchMatcher.find()) {
            val candidate = merchMatcher.group(1)?.trim() ?: ""
            // Filter out common false positives
            if (!candidate.equals("your", ignoreCase = true) &&
                !candidate.equals("account", ignoreCase = true) &&
                !candidate.equals("card", ignoreCase = true) &&
                !candidate.equals("a/c", ignoreCase = true)
            ) {
                merchantOrNote = candidate
            }
        }

        if (merchantOrNote.isBlank()) {
            merchantOrNote = if (type == TransactionType.DEBIT) {
                "Bank Payment ($bankName)"
            } else {
                "Deposit / Credit ($bankName)"
            }
        }

        // 7. Auto-Categorize
        val category = autoCategorize(merchantOrNote, body, type)

        return ParsedBankTransaction(
            sender = sender,
            bankName = bankName,
            accountSnippet = accountSnippet,
            amount = amount,
            type = type,
            category = category,
            note = merchantOrNote,
            timestamp = timestamp,
            balanceAfter = balanceAfter,
            rawBody = body
        )
    }

    private fun autoCategorize(merchant: String, body: String, type: TransactionType): String {
        return GeminiCategorySuggester.localClassify(merchant + " " + body, type).category
    }
}

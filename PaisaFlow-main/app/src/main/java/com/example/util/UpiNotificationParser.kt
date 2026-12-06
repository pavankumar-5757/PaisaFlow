package com.example.util

import com.example.data.model.PaymentAppConstants
import com.example.data.model.PaymentAppOption
import com.example.data.model.TransactionType
import java.util.regex.Pattern

data class ParsedUpiNotification(
    val appOption: PaymentAppOption,
    val amount: Double,
    val type: TransactionType,
    val timestamp: Long,
    val payeeOrSender: String,
    val accountSnippet: String? = null,
    val rawTitle: String = "",
    val rawText: String = ""
)

/**
 * Parses notifications posted by supported UPI apps (Google Pay, PhonePe, Paytm, BHIM, CRED,
 * Amazon Pay, WhatsApp Pay, etc.) into structured transaction events.
 */
object UpiNotificationParser {

    private const val WHATSAPP_PACKAGE = "com.whatsapp"

    private val AMOUNT_INR_SYMBOL_PATTERN = Pattern.compile(
        "(?i)₹\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"
    )
    private val AMOUNT_PREFIX_PATTERN = Pattern.compile(
        "(?i)(?:rs\\.?|inr)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"
    )
    private val AMOUNT_SUFFIX_PATTERN = Pattern.compile(
        "(?i)([0-9,]+(?:\\.[0-9]{1,2})?)\\s*(?:rs\\.?|inr)"
    )

    private val ACCOUNT_SNIPPET_PATTERN = Pattern.compile(
        "(?i)(?:a/c|acct|account|card|bank|\\*+|x+|•+)\\s*[:\\s•*xX-]*([0-9]{4})\\b"
    )

    private val PAYEE_TO_PATTERN = Pattern.compile(
        "(?i)\\b(?:paid|sent|transferred)\\s+(?:to\\s+|(?:(?:₹|rs\\.?|inr)\\s*)?[0-9,]+(?:\\.[0-9]{1,2})?\\s+(?:to|at)\\s+)([A-Za-z0-9\\s.&'_-]{2,40}?)(?=\\s+(?:via|using|from|on|for|is|was|successfully|successful|completed|upi|ref|a/c|\\.)|\\.|,|$)"
    )

    private val PAYER_FROM_PATTERN = Pattern.compile(
        "(?i)\\b(?:received|credited)\\s+(?:from\\s+|(?:(?:₹|rs\\.?|inr)\\s*)?[0-9,]+(?:\\.[0-9]{1,2})?\\s+from\\s+)([A-Za-z0-9\\s.&'_-]{2,40}?)(?=\\s+(?:via|using|in|to|on|for|successfully|successful|completed|upi|ref|a/c|\\.)|\\.|,|$)"
    )

    private val PAID_YOU_PATTERN = Pattern.compile(
        "(?i)^([A-Za-z0-9\\s.&'_-]{2,40}?)\\s+(?:paid|sent)\\s+you\\b"
    )

    private val REJECT_FAILURE_OR_PENDING = listOf(
        "failed", "declined", "unsuccessful", "cancelled", "canceled",
        "could not", "couldn't", "unable to", "expired", "rejected",
        "timed out", "timeout", "payment pending", "pending approval",
        "processing"
    )

    private val REJECT_REQUEST_OR_PROMO = listOf(
        "requested", "is requesting", "requesting money", "collect request",
        "has requested", "pay now", "due tomorrow", "due on", "bill due",
        "payment reminder", "reminder:", "win up to", "earn up to", "get up to",
        "scratch card", "cashback up to", "refer and earn", "pre-approved",
        "instant loan", "credit score", "complete kyc", "spin and win",
        "flat ₹", "flat rs", "discount", "offer valid", "unlock reward",
        "otp", "one time password", "verification code", "do not share"
    )

    private val CREDIT_KEYWORDS = listOf(
        "paid you", "sent you", "received", "credited", "money received",
        "cashback received", "refunded", "refund of", "deposited", "money credited"
    )

    private val DEBIT_KEYWORDS = listOf(
        "you paid", "you sent", "paid", "sent", "debited", "payment successful",
        "payment completed", "payment of", "transaction successful", "transferred",
        "transaction completed", "successfully paid", "successfully sent", "payment to",
        "money sent", "withdrawn", "spent", "autopay", "auto-pay", "deducted"
    )

    fun parse(
        packageName: String?,
        title: String?,
        text: String?,
        bigText: String? = null,
        subText: String? = null,
        timestamp: Long = System.currentTimeMillis(),
        isOngoing: Boolean = false,
        isGroupSummary: Boolean = false,
        textLines: List<String> = emptyList()
    ): ParsedUpiNotification? {
        if (packageName.isNullOrBlank() || isOngoing || isGroupSummary) return null

        val appOption = PaymentAppConstants.getByPackageName(packageName) ?: return null

        val cleanTitle = normalizeWhitespace(title.orEmpty())
        val cleanText = normalizeWhitespace(text.orEmpty())
        val cleanBigText = normalizeWhitespace(bigText.orEmpty())
        val cleanSubText = normalizeWhitespace(subText.orEmpty())

        val cleanTextLines = textLines.map(::normalizeWhitespace)
        val expandedText = (listOf(cleanText, cleanSubText) + cleanTextLines)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val combined = (listOf(cleanTitle, cleanText, cleanBigText, cleanSubText) + cleanTextLines)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .trim()

        if (combined.isBlank()) return null

        val lower = combined.lowercase()

        // 1. Reject failed, pending, OTP, bill reminder, collect request, or promo notifications
        if (REJECT_FAILURE_OR_PENDING.any { lower.contains(it) }) return null
        if (REJECT_REQUEST_OR_PROMO.any { lower.contains(it) }) return null

        // 2. Special guard for WhatsApp so ordinary chat messages mentioning money aren't captured
        if (appOption.packageName.equals(WHATSAPP_PACKAGE, ignoreCase = true)) {
            if (!isWhatsAppPaymentNotification(cleanTitle, expandedText, cleanBigText)) {
                return null
            }
        }

        // 3. Determine Credit vs Debit intent (check Credit first to avoid "paid you" matching "paid")
        val type = when {
            CREDIT_KEYWORDS.any { lower.contains(it) } -> TransactionType.CREDIT
            DEBIT_KEYWORDS.any { lower.contains(it) } -> TransactionType.DEBIT
            else -> return null
        }

        // 4. Extract Amount
        val amount = extractAmount(combined) ?: return null
        if (amount <= 0.0) return null

        // 5. Extract optional payee/sender and bank account snippet
        val payeeOrSender = extractPayeeOrSender(
            cleanTitle,
            expandedText,
            (listOf(cleanBigText) + cleanTextLines).filter { it.isNotBlank() }.joinToString(" "),
            type
        )
        val accountSnippet = extractAccountSnippet(combined)

        return ParsedUpiNotification(
            appOption = appOption,
            amount = amount,
            type = type,
            timestamp = timestamp,
            payeeOrSender = payeeOrSender,
            accountSnippet = accountSnippet,
            rawTitle = cleanTitle,
            rawText = cleanBigText.ifBlank { expandedText }
        )
    }

    private fun isWhatsAppPaymentNotification(title: String, text: String, bigText: String): Boolean {
        val body = bigText.ifBlank { text }.trim().lowercase()
        val titleLower = title.trim().lowercase()
        val hasPaymentTitle = titleLower == "payments" || titleLower == "payment" ||
            titleLower.contains("whatsapp pay") ||
            titleLower.startsWith("you sent") ||
            titleLower.startsWith("you paid") ||
            titleLower.startsWith("payment ")
        val hasPaymentBody = body.startsWith("you sent ") ||
            body.startsWith("you paid ") ||
            body.startsWith("you received ") ||
            body.startsWith("payment of ") ||
            (body.contains("payment") && (body.contains("completed") || body.contains("received")))
        return hasPaymentTitle || hasPaymentBody
    }

    private fun extractAmount(text: String): Double? {
        val patterns = listOf(
            AMOUNT_INR_SYMBOL_PATTERN,
            AMOUNT_PREFIX_PATTERN,
            AMOUNT_SUFFIX_PATTERN
        )
        for (pattern in patterns) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                val raw = matcher.group(1)?.replace(",", "")
                val parsed = raw?.toDoubleOrNull()
                if (parsed != null && parsed > 0.0) {
                    return parsed
                }
            }
        }
        return null
    }

    private fun normalizeWhitespace(value: String): String = value
        .replace('\u00A0', ' ')
        .replace('\u2007', ' ')
        .replace('\u202F', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun extractAccountSnippet(text: String): String? {
        val matcher = ACCOUNT_SNIPPET_PATTERN.matcher(text)
        return if (matcher.find()) matcher.group(1) else null
    }

    private fun extractPayeeOrSender(
        title: String,
        text: String,
        bigText: String,
        type: TransactionType
    ): String {
        val sources = listOf(title, bigText, text).filter { it.isNotBlank() }
        for (src in sources) {
            if (type == TransactionType.CREDIT) {
                val paidYou = PAID_YOU_PATTERN.matcher(src)
                if (paidYou.find()) {
                    val candidate = cleanPartyName(paidYou.group(1))
                    if (candidate.isNotBlank()) return candidate
                }
                val fromMatcher = PAYER_FROM_PATTERN.matcher(src)
                if (fromMatcher.find()) {
                    val candidate = cleanPartyName(fromMatcher.group(1))
                    if (candidate.isNotBlank()) return candidate
                }
            } else {
                val toMatcher = PAYEE_TO_PATTERN.matcher(src)
                if (toMatcher.find()) {
                    val candidate = cleanPartyName(toMatcher.group(1))
                    if (candidate.isNotBlank()) return candidate
                }
            }
        }
        return ""
    }

    private fun cleanPartyName(raw: String?): String {
        val candidate = raw?.trim().orEmpty()
        if (candidate.isBlank()) return ""
        val ignored = setOf("upi", "your", "account", "bank", "a/c", "you", "payment")
        if (candidate.lowercase() in ignored) return ""
        return candidate
    }
}

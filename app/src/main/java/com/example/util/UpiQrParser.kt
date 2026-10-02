package com.example.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Parsed UPI Payment details from a scanned QR code or UPI URI string.
 */
data class UpiPaymentDetails(
    val upiId: String,                    // Payee VPA / UPI ID (pa)
    val payeeName: String,                // Payee / Account Holder Name (pn)
    val merchantCode: String? = null,     // Merchant Category Code (mc)
    val transactionRef: String? = null,   // Transaction Reference (tr)
    val transactionNote: String? = null,  // Transaction Note (tn)
    val initialAmount: Double? = null,    // Pre-filled Amount (am)
    val currency: String = "INR",         // Currency (cu)
    val bankName: String? = null,         // Detected recipient bank name
    val rawQrString: String,
    val isDirectUrlPayment: Boolean = false
)

object UpiQrParser {

    private val UPI_PATTERN = Regex("[a-zA-Z0-9.\\-_]{2,100}@[a-zA-Z0-9]{2,40}")

    /**
     * Parses a QR code string or UPI deep link into structured UpiPaymentDetails.
     * Handles:
     * 1. Standard `upi://pay?...` and case variants (`UPI://PAY?...`)
     * 2. Embedded UPI links inside URLs (e.g. `https://.../pay?pa=...`)
     * 3. BharatQR / EMVCo QR payloads (`000201...`)
     * 4. Plain UPI VPA handles (`username@bank`)
     * 5. Known UPI provider shortlinks (PhonePe, Paytm, Google Pay)
     */
    fun parse(qrContent: String): UpiPaymentDetails? {
        val trimmed = qrContent.trim()
        if (trimmed.isEmpty()) return null

        try {
            // 1. Direct or embedded `upi://` scheme
            val upiIndex = trimmed.indexOf("upi://", ignoreCase = true)
            if (upiIndex >= 0) {
                val upiSub = trimmed.substring(upiIndex)
                val params = extractQueryParams(upiSub)
                val pa = params["pa"]?.let { decodeParam(it) }
                if (!pa.isNullOrBlank()) {
                    val pn = params["pn"]?.let { decodeParam(it) } ?: formatPayeeFromVpa(pa)
                    val mc = params["mc"]
                    val tr = params["tr"]
                    val tn = params["tn"]?.let { decodeParam(it) }
                    val am = params["am"]?.toDoubleOrNull()
                    val cu = params["cu"] ?: "INR"
                    val bank = detectBankFromVpa(pa)

                    return UpiPaymentDetails(
                        upiId = pa.trim(),
                        payeeName = pn.trim(),
                        merchantCode = mc?.trim(),
                        transactionRef = tr?.trim(),
                        transactionNote = tn?.trim(),
                        initialAmount = am,
                        currency = cu,
                        bankName = bank,
                        rawQrString = trimmed
                    )
                }
            }

            // 2. Query string or URL containing `pa=` (e.g. https://domain.com/pay?pa=... or pa=xxx&pn=yyy)
            if (trimmed.contains("pa=", ignoreCase = true)) {
                val params = extractQueryParams(trimmed)
                val pa = params["pa"]?.let { decodeParam(it) }
                if (!pa.isNullOrBlank()) {
                    val pn = params["pn"]?.let { decodeParam(it) } ?: formatPayeeFromVpa(pa)
                    val am = params["am"]?.toDoubleOrNull()
                    val tn = params["tn"]?.let { decodeParam(it) }
                    val mc = params["mc"]
                    val tr = params["tr"]
                    val cu = params["cu"] ?: "INR"
                    val bank = detectBankFromVpa(pa)

                    return UpiPaymentDetails(
                        upiId = pa.trim(),
                        payeeName = pn.trim(),
                        merchantCode = mc?.trim(),
                        transactionRef = tr?.trim(),
                        transactionNote = tn?.trim(),
                        initialAmount = am,
                        currency = cu,
                        bankName = bank,
                        rawQrString = trimmed
                    )
                }
            }

            // 3. BharatQR / EMVCo format starting with 000201
            if (trimmed.startsWith("000201")) {
                val emvDetails = parseEmvCoQr(trimmed)
                if (emvDetails != null) {
                    return emvDetails
                }
            }

            // 4. Embedded or plain UPI ID pattern (e.g. "someone@okaxis", "9876543210@paytm")
            val match = UPI_PATTERN.find(trimmed)
            if (match != null) {
                val pa = match.value
                val pn = formatPayeeFromVpa(pa)
                val bank = detectBankFromVpa(pa)
                return UpiPaymentDetails(
                    upiId = pa.trim(),
                    payeeName = pn,
                    bankName = bank,
                    rawQrString = trimmed
                )
            }

            // 5. Check for known payment links (PhonePe, Paytm, Google Pay)
            if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                val lower = trimmed.lowercase(Locale.ROOT)
                if (lower.contains("phon.pe") || lower.contains("paytm.me") || lower.contains("gpay.app.goo.gl") || lower.contains("bharatpe")) {
                    val providerName = when {
                        lower.contains("phon.pe") -> "PhonePe Merchant"
                        lower.contains("paytm.me") -> "Paytm Merchant"
                        lower.contains("gpay") -> "Google Pay Merchant"
                        lower.contains("bharatpe") -> "BharatPe Merchant"
                        else -> "UPI Merchant"
                    }
                    return UpiPaymentDetails(
                        upiId = "",
                        payeeName = providerName,
                        bankName = providerName,
                        rawQrString = trimmed,
                        isDirectUrlPayment = true
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return null
    }

    /**
     * Parses standard BharatQR / EMVCo QR code payloads (Tag-Length-Value format).
     */
    private fun parseEmvCoQr(payload: String): UpiPaymentDetails? {
        try {
            val tlv = parseTlv(payload)
            if (tlv["00"] != "01") return null

            var vpa: String? = null
            // Merchant account information templates are in tags 26 to 51
            for (tagNum in 26..51) {
                val tagKey = String.format(Locale.ROOT, "%02d", tagNum)
                val subData = tlv[tagKey] ?: continue
                val subTlv = parseTlv(subData)
                val candidateVpa = subTlv["01"]
                if (!candidateVpa.isNullOrBlank() && candidateVpa.contains("@")) {
                    vpa = candidateVpa
                    break
                }
            }

            if (vpa == null) {
                vpa = UPI_PATTERN.find(payload)?.value
            }
            if (vpa == null) return null

            val merchantName = tlv["59"]?.trim()?.ifBlank { null } ?: formatPayeeFromVpa(vpa)
            val merchantCode = tlv["52"]?.trim()?.takeIf { it.matches(Regex("^\\d{4}$")) }
            val amount = tlv["54"]?.toDoubleOrNull()
            
            var tr: String? = null
            var tn: String? = null
            val addData = tlv["62"]
            if (addData != null) {
                val addTlv = parseTlv(addData)
                tr = addTlv["05"] ?: addTlv["01"]
                tn = addTlv["08"]
            }

            return UpiPaymentDetails(
                upiId = vpa.trim(),
                payeeName = merchantName,
                merchantCode = merchantCode,
                transactionRef = tr,
                transactionNote = tn,
                initialAmount = amount,
                currency = "INR",
                bankName = detectBankFromVpa(vpa),
                rawQrString = payload
            )
        } catch (e: Exception) {
            return null
        }
    }

    private fun parseTlv(data: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        var i = 0
        while (i + 4 <= data.length) {
            val tag = data.substring(i, i + 2)
            val len = data.substring(i + 2, i + 4).toIntOrNull() ?: break
            i += 4
            if (i + len > data.length) break
            val value = data.substring(i, i + len)
            map[tag] = value
            i += len
        }
        return map
    }

    private fun decodeParam(param: String?): String? {
        if (param.isNullOrEmpty()) return null
        return try {
            URLDecoder.decode(param, StandardCharsets.UTF_8.name())
        } catch (e: Exception) {
            param
        }
    }

    /**
     * Extracts query parameters from a URL or query string safely without relying on Android's Uri.parse,
     * ensuring reliability in both runtime and test environments.
     */
    fun extractQueryParams(url: String): Map<String, String> {
        val query = url.substringAfter("?", "").substringBefore("#")
        if (query.isBlank()) return emptyMap()
        return query.split("&").mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq > 0) {
                val k = part.substring(0, eq).lowercase(Locale.ROOT)
                val v = part.substring(eq + 1)
                k to v
            } else null
        }.toMap()
    }

    private fun urlEncode(value: String): String {
        return try {
            URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
        } catch (e: Exception) {
            value
        }
    }

    private fun sanitizePayeeName(name: String): String {
        val clean = name.trim()
            .replace(Regex("[^a-zA-Z0-9 ._-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return clean.ifBlank { "Verified Merchant" }.take(50)
    }

    /**
     * Infers a friendly account holder name from UPI ID prefix (e.g. "starbucks.coffee" -> "Starbucks Coffee").
     */
    fun formatPayeeFromVpa(vpa: String): String {
        val handle = vpa.substringBefore("@")
        return handle
            .replace(".", " ")
            .replace("_", " ")
            .replace("-", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            }.ifEmpty { vpa }
    }

    /**
     * Detects bank name based on NPCI standard UPI handle suffixes.
     */
    fun detectBankFromVpa(vpa: String): String {
        val lower = vpa.lowercase()
        return when {
            lower.endsWith("@oksbi") || lower.endsWith("@sbi") -> "State Bank of India (SBI)"
            lower.endsWith("@okhdfcbank") || lower.endsWith("@hdfcbank") || lower.endsWith("@hdfc") -> "HDFC Bank"
            lower.endsWith("@okicici") || lower.endsWith("@icici") -> "ICICI Bank"
            lower.endsWith("@okaxis") || lower.endsWith("@axisbank") || lower.endsWith("@axis") -> "Axis Bank"
            lower.endsWith("@kotak") || lower.endsWith("@kmbl") -> "Kotak Mahindra Bank"
            lower.endsWith("@pnb") -> "Punjab National Bank"
            lower.endsWith("@barodampay") || lower.endsWith("@bob") -> "Bank of Baroda"
            lower.endsWith("@cnrb") || lower.endsWith("@canarabank") -> "Canara Bank"
            lower.endsWith("@unionbank") || lower.endsWith("@uboi") -> "Union Bank of India"
            lower.endsWith("@idfcbank") || lower.endsWith("@idfc") -> "IDFC FIRST Bank"
            lower.endsWith("@indus") || lower.endsWith("@indusind") -> "IndusInd Bank"
            lower.endsWith("@yesbank") || lower.endsWith("@ybl") -> "Yes Bank"
            lower.endsWith("@federal") -> "Federal Bank"
            lower.endsWith("@boi") -> "Bank of India"
            lower.endsWith("@cboi") -> "Central Bank of India"
            lower.endsWith("@indianbank") || lower.endsWith("@allbank") -> "Indian Bank"
            lower.endsWith("@paytm") -> "Paytm Payments Bank"
            lower.endsWith("@apl") -> "Amazon Pay (Axis Bank)"
            lower.endsWith("@postbank") || lower.endsWith("@ippb") -> "India Post Payments Bank"
            else -> {
                val suffix = lower.substringAfter("@", "")
                if (suffix.isNotBlank()) {
                    suffix.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() } + " UPI"
                } else "UPI Verified Account"
            }
        }
    }

    /**
     * Builds a strict NPCI-compliant UPI URI String.
     * Crucially:
     * - Keeps literal '@' in 'pa' (avoiding '%40' which crashes or fails on GPay/PhonePe).
     * - Preserves valid cryptographic signatures on dynamic QRs when amount is unmodified.
     * - Safely removes invalid signatures if amount was edited.
     * - Strictly formats amount with 2 decimal places using US locale.
     * - Validates 4-digit MCC code.
     */
    fun buildUpiUriString(
        details: UpiPaymentDetails,
        amount: Double,
        note: String,
        overrideUpiId: String? = null
    ): String {
        val targetUpiId = (overrideUpiId?.takeIf { it.isNotBlank() } ?: details.upiId).trim()

        if (details.rawQrString.startsWith("upi://pay", ignoreCase = true)) {
            val originalParams = extractQueryParams(details.rawQrString)
            val origPa = originalParams["pa"]?.let { decodeParam(it) } ?: details.upiId
            val origAm = originalParams["am"]?.toDoubleOrNull()
            val hasSign = !originalParams["sign"].isNullOrBlank()

            val isAmountUnchanged = (origAm != null && Math.abs(origAm - amount) < 0.01) || (origAm == null && amount <= 0.0)
            val isUpiIdUnchanged = origPa.equals(targetUpiId, ignoreCase = true)

            // If it's a signed dynamic QR and user didn't modify it, preserve original untouched string!
            if (hasSign && isAmountUnchanged && isUpiIdUnchanged) {
                return details.rawQrString
            }

            // Otherwise, construct a clean, valid NPCI URI without breaking parameter constraints
            val sb = StringBuilder("upi://pay?")
            // Payee VPA with literal @
            sb.append("pa=").append(targetUpiId)

            val origPn = originalParams["pn"]?.let { decodeParam(it) } ?: details.payeeName
            val cleanPn = sanitizePayeeName(origPn)
            sb.append("&pn=").append(urlEncode(cleanPn))

            val mc = originalParams["mc"] ?: details.merchantCode
            if (mc != null && mc.matches(Regex("^\\d{4}$"))) {
                sb.append("&mc=").append(mc)
            }

            val tr = originalParams["tr"]?.let { decodeParam(it) } ?: details.transactionRef
            if (!tr.isNullOrBlank()) {
                sb.append("&tr=").append(urlEncode(tr.trim().take(35)))
            }

            if (amount > 0.0) {
                sb.append("&am=").append(String.format(Locale.US, "%.2f", amount))
            }

            val cu = originalParams["cu"] ?: details.currency
            sb.append("&cu=").append(if (cu.isNotBlank()) cu else "INR")

            val cleanNote = note.ifBlank { details.transactionNote ?: "Payment to $cleanPn" }
            if (cleanNote.isNotBlank()) {
                sb.append("&tn=").append(urlEncode(cleanNote.take(50)))
            }

            val url = originalParams["url"]
            if (!url.isNullOrBlank()) {
                sb.append("&url=").append(urlEncode(url))
            }

            // Only retain sign/mode if amount was untouched
            if (hasSign && isAmountUnchanged) {
                val sign = originalParams["sign"]
                if (sign != null) {
                    sb.append("&sign=").append(urlEncode(sign))
                }
                val mode = originalParams["mode"]
                if (mode != null) {
                    sb.append("&mode=").append(mode)
                }
                val orgid = originalParams["orgid"]
                if (orgid != null) {
                    sb.append("&orgid=").append(orgid)
                }
            }

            return sb.toString()
        }

        // Standard construction from parsed data
        val sb = StringBuilder("upi://pay?")
        sb.append("pa=").append(targetUpiId)

        val cleanPn = sanitizePayeeName(details.payeeName)
        sb.append("&pn=").append(urlEncode(cleanPn))

        if (!details.merchantCode.isNullOrBlank() && details.merchantCode.matches(Regex("^\\d{4}$"))) {
            sb.append("&mc=").append(details.merchantCode.trim())
        }

        val tr = details.transactionRef?.takeIf { it.isNotBlank() } ?: "TR${System.currentTimeMillis()}"
        sb.append("&tr=").append(urlEncode(tr.take(35)))

        if (amount > 0.0) {
            sb.append("&am=").append(String.format(Locale.US, "%.2f", amount))
        }

        sb.append("&cu=").append(details.currency.ifBlank { "INR" })

        val cleanNote = note.ifBlank { details.transactionNote ?: "Payment to $cleanPn" }
        if (cleanNote.isNotBlank()) {
            sb.append("&tn=").append(urlEncode(cleanNote.take(50)))
        }

        return sb.toString()
    }

    /**
     * Builds standard android.net.Uri for UPI payments.
     */
    fun buildUpiUri(
        details: UpiPaymentDetails,
        amount: Double,
        note: String,
        overrideUpiId: String? = null
    ): Uri {
        return Uri.parse(buildUpiUriString(details, amount, note, overrideUpiId))
    }

    /**
     * Builds standard Android UPI Intent and launches payment chooser or targeted app.
     */
    fun launchUpiPayment(
        context: Context,
        details: UpiPaymentDetails,
        amount: Double,
        note: String,
        packageName: String? = null,
        overrideUpiId: String? = null,
        onLaunched: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            // Direct web payment links (PhonePe / Paytm shortlinks)
            if (details.isDirectUrlPayment && details.rawQrString.startsWith("http", ignoreCase = true)) {
                val urlIntent = Intent(Intent.ACTION_VIEW, Uri.parse(details.rawQrString))
                if (!packageName.isNullOrBlank()) {
                    try {
                        context.packageManager.getPackageInfo(packageName, 0)
                        urlIntent.setPackage(packageName)
                    } catch (_: Exception) {}
                }
                if (context !is Activity) {
                    urlIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(urlIntent)
                onLaunched()
                return
            }

            val upiUri = buildUpiUri(details, amount, note, overrideUpiId)
            val intent = Intent(Intent.ACTION_VIEW, upiUri)

            // Direct launch to selected UPI app if specified and installed
            if (!packageName.isNullOrBlank()) {
                try {
                    val pm = context.packageManager
                    pm.getPackageInfo(packageName, 0)
                    intent.setPackage(packageName)
                    if (context !is Activity) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    onLaunched()
                    return
                } catch (e: Exception) {
                    // Fall back to general intent
                    intent.setPackage(null)
                }
            }

            // General system chooser
            val chooserTitle = if (amount > 0.0) {
                "Pay ${String.format(Locale.US, "₹%.2f", amount)} with UPI"
            } else {
                "Choose UPI Payment App"
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            onLaunched()
        } catch (e: ActivityNotFoundException) {
            onError("No UPI payment app (Google Pay, PhonePe, Paytm, etc.) found on this device.")
        } catch (e: Exception) {
            onError("Could not launch payment app: ${e.localizedMessage}")
        }
    }

    /**
     * Pre-defined sample UPI QR codes for rapid testing on emulator and devices.
     */
    val sampleUpiCodes = listOf(
        SampleUpiQr(
            label = "Starbucks Coffee (SBI)",
            rawString = "upi://pay?pa=starbucks.pay@oksbi&pn=Starbucks%20Coffee%20India&am=350.00&cu=INR&tn=Caramel%20Frappuccino",
            suggestedCategory = "Food & Dining"
        ),
        SampleUpiQr(
            label = "Swiggy Food (HDFC)",
            rawString = "upi://pay?pa=swiggyorder@okhdfcbank&pn=Swiggy%20Delivery&am=420.00&cu=INR&tn=Dinner%20Order",
            suggestedCategory = "Food & Dining"
        ),
        SampleUpiQr(
            label = "Uber Ride (ICICI)",
            rawString = "upi://pay?pa=uber.india@okicici&pn=Uber%20India%20Technologies&am=285.00&cu=INR&tn=Cab%20Trip%20to%20Airport",
            suggestedCategory = "Transportation"
        ),
        SampleUpiQr(
            label = "Apollo Pharmacy (Axis)",
            rawString = "upi://pay?pa=apollopharmacy@okaxis&pn=Apollo%20Pharmacy%20Retail&am=540.00&cu=INR&tn=Prescription%20Medicines",
            suggestedCategory = "Healthcare"
        ),
        SampleUpiQr(
            label = "Friend Transfer (Kotak)",
            rawString = "upi://pay?pa=rohit.sharma@kotak&pn=Rohit%20Sharma&am=1000.00&cu=INR&tn=Dinner%20Split%20Payment",
            suggestedCategory = "Personal"
        )
    )
}

data class SampleUpiQr(
    val label: String,
    val rawString: String,
    val suggestedCategory: String
)

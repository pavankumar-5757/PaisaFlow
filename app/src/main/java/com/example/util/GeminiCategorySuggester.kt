package com.example.util

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.CategoryConstants
import com.example.data.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CategorySuggestion(
    val category: String,
    val confidence: String = "High",
    val reasoning: String = "",
    val isAiGenerated: Boolean = true
)

object GeminiCategorySuggester {
    private const val TAG = "GeminiCategorySuggester"
    private const val MODEL = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Suggests the best category for a transaction using Gemini 3.5 Flash,
     * with graceful local fallback if API key is absent or network fails.
     */
    suspend fun suggestCategory(
        merchantOrDescription: String,
        transactionType: TransactionType = TransactionType.DEBIT
    ): CategorySuggestion = withContext(Dispatchers.IO) {
        val query = merchantOrDescription.trim()
        if (query.isBlank()) {
            val defaultCat = if (transactionType == TransactionType.DEBIT) {
                CategoryConstants.expenseCategories.first().name
            } else {
                CategoryConstants.incomeCategories.first().name
            }
            return@withContext CategorySuggestion(
                category = defaultCat,
                confidence = "Low",
                reasoning = "Default category",
                isAiGenerated = false
            )
        }

        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Throwable) {
            ""
        }

        // If no real API key is configured, use local intelligent heuristic fallback
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            Log.d(TAG, "Gemini API key is placeholder or empty; using local heuristic classifier")
            return@withContext localClassify(query, transactionType)
        }

        try {
            val availableCategories = if (transactionType == TransactionType.DEBIT) {
                CategoryConstants.expenseCategories.map { it.name }
            } else {
                CategoryConstants.incomeCategories.map { it.name }
            }

            val prompt = """
                You are a smart financial categorization assistant for an expense tracker.
                Given a merchant name or transaction description, determine the single most accurate category from the following allowed categories list:
                ${availableCategories.joinToString(", ")}

                Merchant / Description: "$query"
                Transaction Type: ${transactionType.name}

                Respond ONLY with a JSON object in this exact format:
                {
                  "category": "<Exact category name from the allowed list>",
                  "confidence": "High" | "Medium" | "Low",
                  "reasoning": "<Short explanation, max 10 words>"
                }
            """.trimIndent()

            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", prompt)
                            })
                        })
                    })
                }
                put("contents", contentsArray)

                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                })
            }

            val requestBody = requestJson.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("$BASE_URL?key=$apiKey")
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string()

            if (!response.isSuccessful || responseBody.isNullOrBlank()) {
                Log.w(TAG, "Gemini API failed with code ${response.code}: $responseBody")
                return@withContext localClassify(query, transactionType)
            }

            val jsonResponse = JSONObject(responseBody)
            val candidates = jsonResponse.optJSONArray("candidates")
            val firstCandidate = candidates?.optJSONObject(0)
            val content = firstCandidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text")

            if (!text.isNullOrBlank()) {
                val cleanedText = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                val parsedObj = JSONObject(cleanedText)
                val rawCategory = parsedObj.optString("category")
                val confidence = parsedObj.optString("confidence", "High")
                val reasoning = parsedObj.optString("reasoning", "Classified by Gemini AI")

                // Match with known categories
                val matched = availableCategories.firstOrNull { it.equals(rawCategory, ignoreCase = true) }
                    ?: availableCategories.firstOrNull { rawCategory.contains(it, ignoreCase = true) }
                    ?: CategoryConstants.allCategories.firstOrNull { it.name.equals(rawCategory, ignoreCase = true) }?.name

                if (matched != null) {
                    return@withContext CategorySuggestion(
                        category = matched,
                        confidence = confidence,
                        reasoning = reasoning,
                        isAiGenerated = true
                    )
                }
            }

            // If parsing had no direct match, fallback locally
            localClassify(query, transactionType)
        } catch (e: Exception) {
            Log.e(TAG, "Error in Gemini API category suggestion", e)
            localClassify(query, transactionType)
        }
    }

    /**
     * Offline heuristic classifier as fallback when Gemini API key is missing or offline.
     */
    fun localClassify(text: String, type: TransactionType): CategorySuggestion {
        val lower = text.lowercase()

        if (type == TransactionType.CREDIT) {
            return when {
                lower.contains("salary") || lower.contains("payroll") || lower.contains("wages") || lower.contains("stipend") ->
                    CategorySuggestion("Salary", "High", "Salary or payroll identified", false)
                lower.contains("cashback") || lower.contains("reward") || lower.contains("refund") ->
                    CategorySuggestion("Cashback & Refunds", "High", "Reward or refund identified", false)
                lower.contains("dividend") || lower.contains("interest") || lower.contains("mutual fund") || lower.contains("stock") || lower.contains("crypto") ->
                    CategorySuggestion("Investments", "High", "Investment return identified", false)
                lower.contains("freelance") || lower.contains("client") || lower.contains("invoice") || lower.contains("consulting") ->
                    CategorySuggestion("Freelance / Business", "High", "Freelance or business earning", false)
                lower.contains("gift") || lower.contains("birthday") || lower.contains("prize") ->
                    CategorySuggestion("Gifts & Grants", "High", "Gift or grant identified", false)
                lower.contains("p2p") || lower.contains("received from") || lower.contains("sent by") ->
                    CategorySuggestion("P2P (Received)", "High", "P2P transfer received", false)
                else ->
                    CategorySuggestion("Other Income", "Medium", "General credit/income", false)
            }
        }

        // DEBIT / Expenses
        return when {
            // Food & Dining
            lower.contains("swiggy") || lower.contains("zomato") || lower.contains("restaurant") ||
                    lower.contains("cafe") || lower.contains("mcdonald") || lower.contains("starbucks") ||
                    lower.contains("burger") || lower.contains("pizza") || lower.contains("domino") ||
                    lower.contains("kfc") || lower.contains("subway") || lower.contains("dhabha") ||
                    lower.contains("biryani") || lower.contains("tea") || lower.contains("coffee") ||
                    lower.contains("bakery") || lower.contains("snack") || lower.contains("eats") ->
                CategorySuggestion("Food & Dining", "High", "Food & dining merchant identified", false)

            // Groceries
            lower.contains("blinkit") || lower.contains("zepto") || lower.contains("instamart") ||
                    lower.contains("dmart") || lower.contains("bigbasket") || lower.contains("grocery") ||
                    lower.contains("supermarket") || lower.contains("market") || lower.contains("vegetable") ||
                    lower.contains("fruit") || lower.contains("milk") || lower.contains("nature's basket") ||
                    lower.contains("more retail") || lower.contains("reliance fresh") || lower.contains("spencer") ->
                CategorySuggestion("Groceries", "High", "Grocery merchant identified", false)

            // Transport & Fuel
            lower.contains("uber") || lower.contains("ola") || lower.contains("rapido") ||
                    lower.contains("metro") || lower.contains("fuel") || lower.contains("petrol") ||
                    lower.contains("diesel") || lower.contains("indian oil") || lower.contains("bharat petroleum") ||
                    lower.contains("hpcl") || lower.contains("shell") || lower.contains("fastag") ||
                    lower.contains("toll") || lower.contains("parking") || lower.contains("flight") ||
                    lower.contains("irctc") || lower.contains("train") || lower.contains("railway") ||
                    lower.contains("bus") || lower.contains("auto") ->
                CategorySuggestion("Transport & Fuel", "High", "Travel or transport identified", false)

            // Shopping
            lower.contains("amazon") || lower.contains("flipkart") || lower.contains("myntra") ||
                    lower.contains("ajio") || lower.contains("nykaa") || lower.contains("meesho") ||
                    lower.contains("zara") || lower.contains("h&m") || lower.contains("clothing") ||
                    lower.contains("shoes") || lower.contains("retail") || lower.contains("mall") ||
                    lower.contains("electronics") || lower.contains("croma") || lower.contains("apple") ->
                CategorySuggestion("Shopping", "High", "E-commerce or shopping identified", false)

            // Bills & Utilities
            lower.contains("airtel") || lower.contains("jio") || lower.contains("vodafone") ||
                    lower.contains("vi") || lower.contains("recharge") || lower.contains("electricity") ||
                    lower.contains("power") || lower.contains("water") || lower.contains("bescom") ||
                    lower.contains("gas") || lower.contains("broadband") || lower.contains("wifi") ||
                    lower.contains("bill") || lower.contains("dth") || lower.contains("tata play") ->
                CategorySuggestion("Bills & Utilities", "High", "Utility or bill payment identified", false)

            // Rent & Housing
            lower.contains("rent") || lower.contains("landlord") || lower.contains("maintenance") ||
                    lower.contains("society") || lower.contains("flat") || lower.contains("house") ||
                    lower.contains("apartment") || lower.contains("furniture") || lower.contains("plumber") ->
                CategorySuggestion("Rent & Housing", "High", "Housing or rent expense identified", false)

            // Entertainment
            lower.contains("netflix") || lower.contains("spotify") || lower.contains("prime video") ||
                    lower.contains("hotstar") || lower.contains("bookmyshow") || lower.contains("pvr") ||
                    lower.contains("inox") || lower.contains("movie") || lower.contains("cinema") ||
                    lower.contains("game") || lower.contains("gaming") || lower.contains("steam") ||
                    lower.contains("playstation") || lower.contains("youtube") || lower.contains("concert") ->
                CategorySuggestion("Entertainment", "High", "Entertainment or subscription identified", false)

            // Health & Medical
            lower.contains("apollo") || lower.contains("pharmacy") || lower.contains("medical") ||
                    lower.contains("doctor") || lower.contains("hospital") || lower.contains("clinic") ||
                    lower.contains("netmeds") || lower.contains("pharmeasy") || lower.contains("1mg") ||
                    lower.contains("medicine") || lower.contains("lab") || lower.contains("diagnostics") ->
                CategorySuggestion("Health & Medical", "High", "Healthcare or medicine identified", false)

            // Education
            lower.contains("tuition") || lower.contains("school") || lower.contains("college") ||
                    lower.contains("university") || lower.contains("course") || lower.contains("udemy") ||
                    lower.contains("coursera") || lower.contains("book") || lower.contains("fees") ||
                    lower.contains("education") ->
                CategorySuggestion("Education", "High", "Education or tuition fee identified", false)

            // Fitness & Sports
            lower.contains("cult") || lower.contains("gym") || lower.contains("fitness") ||
                    lower.contains("sports") || lower.contains("decathlon") || lower.contains("yoga") ||
                    lower.contains("badminton") || lower.contains("swimming") || lower.contains("protein") ->
                CategorySuggestion("Fitness & Sports", "High", "Fitness or sports identified", false)

            // P2P / Transfer
            lower.contains("transfer to") || lower.contains("sent to") || lower.contains("paid to") ||
                    lower.contains("p2p") || lower.contains("upi to") ->
                CategorySuggestion("P2P (Normal / Transfer)", "High", "Person to person payment identified", false)

            else ->
                CategorySuggestion("Other Expense", "Low", "General debit expense", false)
        }
    }
}

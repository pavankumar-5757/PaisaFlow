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
    private const val MODEL = "gemini-3.8-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Suggests the best category for a payment reason using Gemini AI,
     * with an immediate intelligent fallback classifier.
     */
    suspend fun suggestCategory(
        merchantOrDescription: String,
        transactionType: TransactionType = TransactionType.DEBIT
    ): CategorySuggestion = withContext(Dispatchers.IO) {
        val query = merchantOrDescription.trim()
        if (query.isBlank()) {
            val defaultCat = if (transactionType == TransactionType.DEBIT) {
                CategoryConstants.expenseCategories.first { it.name == "Food & Dining" }.name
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

        // 1. First, check fast semantic heuristic for instantaneous categorization
        val fastMatch = localClassify(query, transactionType)
        if (fastMatch.confidence == "High") {
            // Highly confident match (e.g. "food", "dinner", "pizza", "swiggy", "uber", etc.)
            return@withContext fastMatch
        }

        // 2. If ambiguous or medium confidence, consult Gemini 3.8 Flash if API key is present
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Throwable) {
            ""
        }

        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext fastMatch
        }

        try {
            val availableCategories = if (transactionType == TransactionType.DEBIT) {
                CategoryConstants.expenseCategories.map { it.name }
            } else {
                CategoryConstants.incomeCategories.map { it.name }
            }

            val prompt = """
                You are a smart financial categorization assistant for an Indian expense tracker app.
                Given the payment reason or merchant note, determine the single most accurate category from the following allowed default list:
                ${availableCategories.joinToString(", ")}

                Payment Reason / Description: "$query"
                Transaction Type: ${transactionType.name}

                Rules:
                - If the reason is related to food, dining, meals, beverages, restaurants, or snacks, ALWAYS pick "Food & Dining".
                - If it is supermarket, vegetables, provisions, fruits, or groceries, pick "Groceries".
                - If it is travel, cabs, auto, fuel, petrol, toll, or transit, pick "Transport & Fuel".
                - If it is online or offline goods, apparel, or electronics, pick "Shopping".
                - Pick strictly from the allowed list.

                Respond ONLY with a JSON object in this exact format:
                {
                  "category": "<Exact category name from the allowed list>",
                  "confidence": "High" | "Medium" | "Low",
                  "reasoning": "<Short explanation, max 8 words>"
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
                return@withContext fastMatch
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
                val reasoning = parsedObj.optString("reasoning", "Categorized by Gemini AI")

                // Match with known allowed categories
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

            fastMatch
        } catch (e: Exception) {
            Log.e(TAG, "Error in Gemini API category suggestion", e)
            fastMatch
        }
    }

    /**
     * Comprehensive semantic heuristic classifier to ensure instant, accurate categorization
     * from the default categories list.
     */
    fun localClassify(text: String, type: TransactionType): CategorySuggestion {
        val lower = text.lowercase().trim()

        if (type == TransactionType.CREDIT) {
            return when {
                lower.containsWord("salary") || lower.containsWord("payroll") || lower.containsWord("wages") ||
                        lower.containsWord("stipend") || lower.containsWord("paycheck") ->
                    CategorySuggestion("Salary", "High", "Salary or payroll identified", true)

                lower.containsWord("cashback") || lower.containsWord("reward") || lower.containsWord("refund") ||
                        lower.containsWord("reimbursement") || lower.containsWord("discount") ->
                    CategorySuggestion("Cashback & Refunds", "High", "Reward or refund identified", true)

                lower.containsWord("dividend") || lower.containsWord("interest") || lower.contains("mutual fund") ||
                        lower.containsWord("stock") || lower.containsWord("crypto") || lower.containsWord("trading") ||
                        lower.containsWord("zerodha") || lower.containsWord("groww") ->
                    CategorySuggestion("Investments", "High", "Investment return identified", true)

                lower.containsWord("freelance") || lower.containsWord("client") || lower.containsWord("invoice") ||
                        lower.containsWord("consulting") || lower.containsWord("contract") ->
                    CategorySuggestion("Freelance / Business", "High", "Freelance or business earning", true)

                lower.containsWord("gift") || lower.containsWord("birthday") || lower.containsWord("prize") ||
                        lower.containsWord("shagun") || lower.containsWord("donation") ->
                    CategorySuggestion("Gifts & Grants", "High", "Gift or grant identified", true)

                lower.contains("p2p") || lower.contains("received from") || lower.contains("sent by") ||
                        lower.containsWord("upi from") ->
                    CategorySuggestion("P2P (Received)", "High", "P2P transfer received", true)

                lower.contains("self transfer") || lower.contains("transfer from") ->
                    CategorySuggestion("Self Transfer", "High", "Self account transfer", true)

                else ->
                    CategorySuggestion("Other Income", "Medium", "General credit/income", true)
            }
        }

        // DEBIT / Expenses
        return when {
            // Food & Dining: comprehensive coverage for food, meals, eating, dining, restaurants, cafes, snacks
            isFoodAndDining(lower) ->
                CategorySuggestion("Food & Dining", "High", "Food & dining reason identified", true)

            // Groceries: provisions, supermarkets, produce, daily essentials
            isGroceries(lower) ->
                CategorySuggestion("Groceries", "High", "Grocery item or store identified", true)

            // Transport & Fuel: cabs, transit, fuel, vehicles, toll
            isTransport(lower) ->
                CategorySuggestion("Transport & Fuel", "High", "Travel or transport identified", true)

            // Bills & Utilities: recharges, telecom, electricity, piped gas, water
            isBills(lower) ->
                CategorySuggestion("Bills & Utilities", "High", "Utility or bill payment identified", true)

            // Rent & Housing: accommodations, rent, maintenance, home repairs
            isHousing(lower) ->
                CategorySuggestion("Rent & Housing", "High", "Housing or rent expense identified", true)

            // Shopping: clothes, electronics, ecommerce, retail goods
            isShopping(lower) ->
                CategorySuggestion("Shopping", "High", "Shopping or purchase identified", true)

            // Entertainment: movies, subscriptions, OTT, games, music, events
            isEntertainment(lower) ->
                CategorySuggestion("Entertainment", "High", "Entertainment or subscription identified", true)

            // Health & Medical: medicine, clinic, doctor, hospital, diagnostics
            isMedical(lower) ->
                CategorySuggestion("Health & Medical", "High", "Healthcare or medicine identified", true)

            // Education: school, college, tuition, courses, books
            isEducation(lower) ->
                CategorySuggestion("Education", "High", "Education or fee identified", true)

            // Fitness & Sports: gym, workout, sportswear, yoga, fitness
            isFitness(lower) ->
                CategorySuggestion("Fitness & Sports", "High", "Fitness or sports identified", true)

            // P2P / Transfer
            lower.contains("transfer to") || lower.contains("sent to") || lower.contains("paid to") ||
                    lower.containsWord("p2p") || lower.contains("upi to") || lower.containsWord("splitwise") ->
                CategorySuggestion("P2P (Normal / Transfer)", "High", "Person to person payment identified", true)

            lower.contains("self transfer") || lower.contains("to my other account") ->
                CategorySuggestion("Self Transfer", "High", "Self transfer identified", true)

            else ->
                CategorySuggestion("Other Expense", "Low", "General expense", true)
        }
    }

    private fun isFoodAndDining(lower: String): Boolean {
        // Direct food indicators
        val foodKeywords = listOf(
            "food", "dining", "swiggy", "zomato", "restaurant", "cafe", "coffee", "tea", "chai",
            "lunch", "dinner", "breakfast", "brunch", "supper", "snack", "snacks", "meal", "meals",
            "pizza", "burger", "biryani", "mcdonald", "starbucks", "domino", "kfc", "subway",
            "bakery", "cake", "pastry", "dessert", "icecream", "ice cream", "sushi", "noodles",
            "pasta", "roll", "rolls", "shawarma", "falooda", "juice", "shake", "beverage",
            "sweets", "mithai", "haldiram", "bikanervala", "dosa", "idli", "thali", "paneer",
            "chicken", "mutton", "fish", "tiffin", "mess", "canteen", "dhaba", "barbeque",
            "bbq", "eats", "treat", "party", "food court", "hotel dining", "eating", "eat",
            "biscuit", "cookies", "donut", "doughnut", "waffle", "sandwich", "chaat", "samosa",
            "momos", "roti", "curry", "paratha", "chole", "bhature", "bavarchis", "paradise"
        )
        return foodKeywords.any { lower.contains(it) }
    }

    private fun isGroceries(lower: String): Boolean {
        val groceryKeywords = listOf(
            "blinkit", "zepto", "instamart", "dmart", "bigbasket", "grocery", "groceries",
            "supermarket", "vegetable", "vegetables", "sabzi", "fruit", "fruits", "milk",
            "dairy", "bread", "eggs", "provision", "provisions", "ration", "nature's basket",
            "more retail", "reliance fresh", "spencer", "kirana", "rice", "dal", "flour",
            "atta", "oil", "spices", "raw food", "produce"
        )
        return groceryKeywords.any { lower.contains(it) }
    }

    private fun isTransport(lower: String): Boolean {
        val transportKeywords = listOf(
            "uber", "ola", "rapido", "metro", "fuel", "petrol", "diesel", "gas station",
            "indian oil", "iocl", "bharat petroleum", "bpcl", "hpcl", "shell", "fastag",
            "toll", "parking", "flight", "airline", "indigo", "air india", "irctc", "train",
            "railway", "bus", "auto", "cab", "taxi", "commute", "rickshaw", "cng", "redbus",
            "ticket", "fare"
        )
        return transportKeywords.any { lower.contains(it) }
    }

    private fun isBills(lower: String): Boolean {
        val billKeywords = listOf(
            "airtel", "jio", "vodafone", "vi", "bsnl", "recharge", "electricity", "power",
            "electric", "water", "bescom", "tneb", "bill", "bills", "broadband", "wifi",
            "internet", "dth", "tata play", "tata sky", "cylinder", "lpg", "piped gas",
            "utility", "utilities", "postpaid", "prepaid"
        )
        return billKeywords.any { lower.contains(it) }
    }

    private fun isHousing(lower: String): Boolean {
        val housingKeywords = listOf(
            "rent", "landlord", "maintenance", "society", "flat", "house", "apartment",
            "home", "room", "furniture", "plumber", "electrician", "maid", "housekeeping",
            "carpenter", "repair", "repairs"
        )
        return housingKeywords.any { lower.contains(it) }
    }

    private fun isShopping(lower: String): Boolean {
        val shoppingKeywords = listOf(
            "amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "tata cliq", "zara",
            "h&m", "clothing", "clothes", "shirt", "pant", "tshirt", "dress", "shoes",
            "footwear", "retail", "mall", "electronics", "croma", "reliance digital", "apple",
            "gadget", "purchase", "shopping", "bought", "store", "apparel"
        )
        return shoppingKeywords.any { lower.contains(it) }
    }

    private fun isEntertainment(lower: String): Boolean {
        val entertainmentKeywords = listOf(
            "netflix", "spotify", "prime video", "hotstar", "disney", "bookmyshow", "pvr",
            "inox", "movie", "movies", "cinema", "theatre", "game", "gaming", "steam",
            "playstation", "ps5", "xbox", "youtube", "concert", "ott", "subscription",
            "entertainment", "club", "outing"
        )
        return entertainmentKeywords.any { lower.contains(it) }
    }

    private fun isMedical(lower: String): Boolean {
        val medicalKeywords = listOf(
            "apollo", "pharmacy", "medical", "medicine", "medicines", "doctor", "hospital",
            "clinic", "netmeds", "pharmeasy", "1mg", "lab", "diagnostics", "test", "dental",
            "dentist", "eye", "glasses", "optical", "prescription", "health", "healthcare",
            "chemist", "bandage", "tablet", "syrup"
        )
        return medicalKeywords.any { lower.contains(it) }
    }

    private fun isEducation(lower: String): Boolean {
        val educationKeywords = listOf(
            "tuition", "school", "college", "university", "course", "udemy", "coursera",
            "book", "books", "fee", "fees", "education", "exam", "study", "coaching",
            "academy", "training", "stationery"
        )
        return educationKeywords.any { lower.contains(it) }
    }

    private fun isFitness(lower: String): Boolean {
        val fitnessKeywords = listOf(
            "cult", "gym", "fitness", "sports", "decathlon", "yoga", "badminton", "swimming",
            "protein", "supplement", "workout", "trainer", "fit", "exercise"
        )
        return fitnessKeywords.any { lower.contains(it) }
    }

    private fun String.containsWord(word: String): Boolean {
        return this.split(Regex("[^a-zA-Z0-9]")).any { it.equals(word, ignoreCase = true) }
    }
}

package com.example.data.model

data class PredefinedBank(
    val id: String,
    val name: String,
    val shortCode: String,
    val primaryColorHex: String,
    val category: String, // "Public Sector", "Private Sector", "Payments/Fintech"
    val tagline: String,
    val ifscPrefix: String
)

object PredefinedBanks {
    val list = listOf(
        PredefinedBank(
            id = "sbi",
            name = "State Bank of India (SBI)",
            shortCode = "SBI",
            primaryColorHex = "#1E3A8A",
            category = "Public Sector (Largest)",
            tagline = "The Banker to Every Indian",
            ifscPrefix = "SBIN"
        ),
        PredefinedBank(
            id = "hdfc",
            name = "HDFC Bank",
            shortCode = "HDFC",
            primaryColorHex = "#004C8F",
            category = "Private Sector (Top 1)",
            tagline = "We Understand Your World",
            ifscPrefix = "HDFC"
        ),
        PredefinedBank(
            id = "icici",
            name = "ICICI Bank",
            shortCode = "ICICI",
            primaryColorHex = "#B02A30",
            category = "Private Sector",
            tagline = "Hum Hai Na, Khayal Aapka",
            ifscPrefix = "ICIC"
        ),
        PredefinedBank(
            id = "axis",
            name = "Axis Bank",
            shortCode = "AXIS",
            primaryColorHex = "#97144D",
            category = "Private Sector",
            tagline = "Badhti Ka Naam Zindagi",
            ifscPrefix = "UTIB"
        ),
        PredefinedBank(
            id = "kotak",
            name = "Kotak Mahindra Bank",
            shortCode = "KOTAK",
            primaryColorHex = "#ED1C24",
            category = "Private Sector",
            tagline = "Let's Make Money Simple",
            ifscPrefix = "KKBK"
        ),
        PredefinedBank(
            id = "pnb",
            name = "Punjab National Bank (PNB)",
            shortCode = "PNB",
            primaryColorHex = "#A20037",
            category = "Public Sector",
            tagline = "The Name You Can Bank Upon",
            ifscPrefix = "PUNB"
        ),
        PredefinedBank(
            id = "bob",
            name = "Bank of Baroda",
            shortCode = "BOB",
            primaryColorHex = "#F26522",
            category = "Public Sector",
            tagline = "India's International Bank",
            ifscPrefix = "BARB"
        ),
        PredefinedBank(
            id = "canara",
            name = "Canara Bank",
            shortCode = "CANARA",
            primaryColorHex = "#0091DF",
            category = "Public Sector",
            tagline = "Together We Can",
            ifscPrefix = "CNRB"
        ),
        PredefinedBank(
            id = "union",
            name = "Union Bank of India",
            shortCode = "UBI",
            primaryColorHex = "#00529B",
            category = "Public Sector",
            tagline = "Good People to Bank With",
            ifscPrefix = "UBIN"
        ),
        PredefinedBank(
            id = "idfc",
            name = "IDFC FIRST Bank",
            shortCode = "IDFC",
            primaryColorHex = "#9E1B32",
            category = "Private Sector",
            tagline = "Always You First",
            ifscPrefix = "IDFB"
        ),
        PredefinedBank(
            id = "indusind",
            name = "IndusInd Bank",
            shortCode = "INDUSIND",
            primaryColorHex = "#8B1C28",
            category = "Private Sector",
            tagline = "We Make You Feel Richer",
            ifscPrefix = "INDB"
        ),
        PredefinedBank(
            id = "yes",
            name = "Yes Bank",
            shortCode = "YES",
            primaryColorHex = "#002E6E",
            category = "Private Sector",
            tagline = "Experience Our Expertise",
            ifscPrefix = "YESB"
        ),
        PredefinedBank(
            id = "federal",
            name = "Federal Bank",
            shortCode = "FEDERAL",
            primaryColorHex = "#003A70",
            category = "Private Sector",
            tagline = "Your Perfect Banking Partner",
            ifscPrefix = "FDRL"
        ),
        PredefinedBank(
            id = "boi",
            name = "Bank of India (BOI)",
            shortCode = "BOI",
            primaryColorHex = "#E31E24",
            category = "Public Sector",
            tagline = "Relationship Beyond Banking",
            ifscPrefix = "BKID"
        ),
        PredefinedBank(
            id = "central",
            name = "Central Bank of India",
            shortCode = "CBI",
            primaryColorHex = "#1565C0",
            category = "Public Sector",
            tagline = "Central To You Since 1911",
            ifscPrefix = "CBIN"
        ),
        PredefinedBank(
            id = "indian_bank",
            name = "Indian Bank",
            shortCode = "INDBANK",
            primaryColorHex = "#0288D1",
            category = "Public Sector",
            tagline = "Your Tech-Friendly Bank",
            ifscPrefix = "IDIB"
        ),
        PredefinedBank(
            id = "paytm",
            name = "Paytm Payments Bank",
            shortCode = "PAYTM",
            primaryColorHex = "#002970",
            category = "Payments/Fintech",
            tagline = "Paytm Karo",
            ifscPrefix = "PYTM"
        ),
        PredefinedBank(
            id = "airtel",
            name = "Airtel Payments Bank",
            shortCode = "AIRTEL",
            primaryColorHex = "#ED1C24",
            category = "Payments/Fintech",
            tagline = "Banking is now at your fingertips",
            ifscPrefix = "AIRP"
        )
    )

    fun findByShortCode(code: String): PredefinedBank? {
        return list.find { it.shortCode.equals(code.trim(), ignoreCase = true) }
    }

    /**
     * Accurately maps any account name or SMS sender to the exact corresponding PredefinedBank.
     * Uses strict ordered specificity to eliminate false collisions.
     */
    fun findByName(name: String): PredefinedBank? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null

        // 1. Direct match on shortCode (e.g. "SBI", "HDFC", "ICICI", "AXIS", "KOTAK", "PNB", "BOB", "BOI", "PAYTM")
        list.find { it.shortCode.equals(trimmed, ignoreCase = true) }?.let { return it }

        // 2. Direct match on bank ID
        list.find { it.id.equals(trimmed, ignoreCase = true) }?.let { return it }

        // 3. Direct match on bank name or bank name without parenthesized shortCode
        list.find {
            it.name.equals(trimmed, ignoreCase = true) ||
            it.name.substringBefore(" (").trim().equals(trimmed, ignoreCase = true)
        }?.let { return it }

        // 4. Token boundary match for short codes (e.g. "SBI 4920", "HDFC Salary", "My Axis Bank")
        val tokens = trimmed.split(Regex("[\\s-_()/:,.]+")).filter { it.isNotBlank() }
        for (token in tokens) {
            list.find { it.shortCode.equals(token, ignoreCase = true) }?.let { return it }
        }

        // 5. Explicit, ordered full-name detection
        // More specific multi-word bank names MUST be evaluated before simpler substrings
        val orderedPatterns = listOf(
            "State Bank of India" to "sbi",
            "State Bank" to "sbi",
            "Punjab National Bank" to "pnb",
            "Kotak Mahindra Bank" to "kotak",
            "Kotak" to "kotak",
            "HDFC Bank" to "hdfc",
            "HDFC" to "hdfc",
            "ICICI Bank" to "icici",
            "ICICI" to "icici",
            "Axis Bank" to "axis",
            "Bank of Baroda" to "bob",
            "Baroda" to "bob",
            "Canara Bank" to "canara",
            "Canara" to "canara",
            "Union Bank of India" to "union",
            "Union Bank" to "union",
            "Central Bank of India" to "central",
            "Central Bank" to "central",
            "IDFC FIRST Bank" to "idfc",
            "IDFC First" to "idfc",
            "IDFC" to "idfc",
            "IndusInd Bank" to "indusind",
            "IndusInd" to "indusind",
            "Federal Bank" to "federal",
            "Yes Bank" to "yes",
            "Bank of India" to "boi",
            "Indian Bank" to "indian_bank",
            "Paytm Payments Bank" to "paytm",
            "Paytm" to "paytm",
            "Airtel Payments Bank" to "airtel",
            "Airtel" to "airtel"
        )

        for ((pattern, targetId) in orderedPatterns) {
            if (trimmed.contains(pattern, ignoreCase = true)) {
                list.find { it.id == targetId }?.let { return it }
            }
        }

        return null
    }

    /**
     * Resolves a concise shortcut / abbreviated name for any bank account name.
     * E.g.:
     * - "State Bank of India (SBI)" -> "SBI"
     * - "HDFC Bank" -> "HDFC"
     * - "Punjab National Bank (PNB) - 4920" -> "PNB 4920"
     * - "ICICI Bank - Salary" -> "ICICI Salary"
     * - Custom accounts: returns clean short representation
     */
    fun getShortcut(name: String, type: AccountType? = null): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "Account"

        // 1. Direct match or partial match in PredefinedBanks
        val matched = findByName(trimmed)
        if (matched != null) {
            // Check for suffix like " - 4920" or " (Salary)"
            val dashSuffix = Regex("[-–—:]\\s*([a-zA-Z0-9]+)$").find(trimmed)
            if (dashSuffix != null) {
                return "${matched.shortCode} ${dashSuffix.groupValues[1]}"
            }
            val numSuffix = Regex("\\s+(\\d{3,4})$").find(trimmed)
            if (numSuffix != null) {
                return "${matched.shortCode} ${numSuffix.groupValues[1]}"
            }
            return matched.shortCode
        }

        // 2. Parentheses acronym like "Cooperative Bank (CB)" -> "CB"
        val parenMatch = Regex("\\((.*?)\\)").find(trimmed)?.groupValues?.get(1)?.trim()
        if (!parenMatch.isNullOrBlank() && parenMatch.length in 2..8) {
            return parenMatch
        }

        // 3. Known special account types
        if (type == AccountType.CASH || trimmed.contains("cash", ignoreCase = true)) return "Cash"
        if (type == AccountType.WALLET) {
            return when {
                trimmed.contains("paytm", ignoreCase = true) -> "Paytm"
                trimmed.contains("phonepe", ignoreCase = true) -> "PhonePe"
                trimmed.contains("gpay", ignoreCase = true) || trimmed.contains("google", ignoreCase = true) -> "GPay"
                trimmed.contains("amazon", ignoreCase = true) -> "Amazon Pay"
                else -> trimmed.take(8)
            }
        }

        // 4. Strip words "Bank" or "Account"
        val stripped = trimmed
            .replace("Bank", "", ignoreCase = true)
            .replace("Account", "", ignoreCase = true)
            .trim()
        if (stripped.isNotBlank() && stripped.length <= 10) {
            return stripped
        }

        // 5. Acronym for multi-word bank names e.g. "Bank of Baroda" -> "BOB"
        val words = stripped.split("\\s+".toRegex()).filter { it.isNotBlank() }
        if (words.size in 2..4) {
            val acronym = words.map { it.first().uppercaseChar() }.joinToString("")
            if (acronym.length in 2..5) return acronym
        }

        return trimmed.take(10)
    }
}

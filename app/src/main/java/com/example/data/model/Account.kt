package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AccountType(val displayName: String) {
    BANK("Bank Account"),
    CASH("Cash / In-Hand"),
    WALLET("Digital Wallet / UPI"),
    CREDIT_CARD("Credit Card"),
    SAVINGS("Savings / Deposit"),
    OTHER("Other")
}

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val type: AccountType,
    val initialBalance: Double = 0.0,
    val colorHex: String = "#047857",
    val iconName: String = "account_balance",
    val createdAt: Long = System.currentTimeMillis()
)

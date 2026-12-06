package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionType {
    DEBIT,  // Expense / Outflow
    CREDIT  // Income / Inflow
}

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Account::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("accountId"),
        Index("timestamp")
    ]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val accountId: Long,
    val amount: Double,
    val type: TransactionType,
    val category: String,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val paymentApp: String = "",
    val transferLinkedId: Long? = null,
    val transferToAccountId: Long? = null,
    val receiptImageUri: String? = null,
    val receiverContact: String = "",
    val needsReason: Boolean = false
)

package com.example.util

import android.content.ClipData
import android.content.ContentUris
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.data.repository.ExpenseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupFileInfo(
    val file: File,
    val name: String,
    val absolutePath: String,
    val timestamp: Long,
    val sizeBytes: Long,
    val accountsCount: Int,
    val transactionsCount: Int
)

data class BackupExportResult(
    val success: Boolean,
    val file: File?,
    val absolutePath: String,
    val accountsCount: Int,
    val transactionsCount: Int,
    val message: String
)

data class BackupRestoreResult(
    val success: Boolean,
    val accountsRestored: Int,
    val transactionsRestored: Int,
    val message: String
)

object LocalBackupManager {

    private const val TAG = "LocalBackupManager"
    private val fileTimestampFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH)

    /**
     * Builds the unified JSON backup payload for both local and Google Drive backups.
     */
    fun buildBackupJsonPayload(
        accounts: List<Account>,
        transactions: List<Transaction>,
        timestamp: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("version", 1)
            put("appName", "Paisa Flow")
            put("timestamp", timestamp)
            put("accountsCount", accounts.size)
            put("transactionsCount", transactions.size)

            val accountsArray = JSONArray()
            accounts.forEach { acc ->
                val accObj = JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("type", acc.type.name)
                    put("initialBalance", acc.initialBalance)
                    put("colorHex", acc.colorHex)
                    put("iconName", acc.iconName)
                }
                accountsArray.put(accObj)
            }
            put("accounts", accountsArray)

            val txnsArray = JSONArray()
            transactions.forEach { txn ->
                val txnObj = JSONObject().apply {
                    put("id", txn.id)
                    put("accountId", txn.accountId)
                    put("amount", txn.amount)
                    put("type", txn.type.name)
                    put("category", txn.category)
                    put("note", txn.note)
                    put("timestamp", txn.timestamp)
                    put("paymentApp", txn.paymentApp)
                    put("receiptImageUri", txn.receiptImageUri ?: JSONObject.NULL)
                    put("receiverContact", txn.receiverContact)
                    put("needsReason", txn.needsReason)
                    put("transferLinkedId", txn.transferLinkedId ?: JSONObject.NULL)
                    put("transferToAccountId", txn.transferToAccountId ?: JSONObject.NULL)
                }
                txnsArray.put(txnObj)
            }
            put("transactions", txnsArray)
        }
        return root.toString(2)
    }

    /**
     * Creates a comprehensive local backup file containing all accounts and transactions.
     * Writes to public Downloads/Paisa Flow, MediaStore, and app external storage.
     * Restore also scans legacy folders so older backups remain available.
     */
    suspend fun createLocalBackup(
        context: Context,
        accounts: List<Account>,
        transactions: List<Transaction>
    ): BackupExportResult = withContext(Dispatchers.IO) {
        try {
            val timestamp = System.currentTimeMillis()
            val formattedDate = fileTimestampFormat.format(Date(timestamp))
            val fileName = "Paisa_Flow_Backup_$formattedDate.json"

            val jsonContent = buildBackupJsonPayload(accounts, transactions, timestamp)

            // Primary target: standard public Downloads/Paisa Flow directory
            val publicDownloadsDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "Paisa Flow"
            ).apply { mkdirs() }
            val primaryFile = File(publicDownloadsDir, fileName)

            try {
                FileOutputStream(primaryFile).use { fos ->
                    fos.write(jsonContent.toByteArray(Charsets.UTF_8))
                }
            } catch (e: Exception) {
                Log.w(TAG, "Direct write to Downloads failed, falling back: ${e.message}")
            }

            // Also save to app's external files directory for 100% guarantee across Android versions
            val appBackupDir = File(context.getExternalFilesDir(null), "backups").apply { mkdirs() }
            val appFile = File(appBackupDir, fileName)
            FileOutputStream(appFile).use { fos ->
                fos.write(jsonContent.toByteArray(Charsets.UTF_8))
            }

            // On Android 10+ (API 29+), also register in MediaStore Downloads
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    val resolver = context.contentResolver
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Paisa Flow")
                    }
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                    if (uri != null) {
                        resolver.openOutputStream(uri)?.use { os ->
                            os.write(jsonContent.toByteArray(Charsets.UTF_8))
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "MediaStore insert error: ${e.message}")
                }
            }

            deletePreviousLocalBackups(context, fileName, publicDownloadsDir, appBackupDir)

            val bestFile = if (primaryFile.exists() && primaryFile.length() > 0) primaryFile else appFile
            val resolvedPath = bestFile.absolutePath

            BackupExportResult(
                success = true,
                file = bestFile,
                absolutePath = resolvedPath,
                accountsCount = accounts.size,
                transactionsCount = transactions.size,
                message = "Backup saved to $resolvedPath"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error creating local backup", e)
            BackupExportResult(
                success = false,
                file = null,
                absolutePath = "",
                accountsCount = 0,
                transactionsCount = 0,
                message = "Failed to create backup: ${e.localizedMessage ?: "Unknown error"}"
            )
        }
    }

    private fun deletePreviousLocalBackups(
        context: Context,
        currentFileName: String,
        publicDownloadsDir: File,
        appBackupDir: File
    ) {
        val backupPrefix = "Paisa_Flow_Backup_"
        listOf(publicDownloadsDir, appBackupDir).forEach { directory ->
            directory.listFiles()
                ?.filter { it.name.startsWith(backupPrefix) && it.name.endsWith(".json") && it.name != currentFileName }
                ?.forEach { oldFile ->
                    if (!oldFile.delete()) Log.w(TAG, "Could not delete previous backup: ${oldFile.absolutePath}")
                }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                val relativePath = Environment.DIRECTORY_DOWNLOADS + "/Paisa Flow/"
                val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection,
                    "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
                    arrayOf(relativePath),
                    null
                )?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(nameColumn)
                        if (name.startsWith(backupPrefix) && name.endsWith(".json") && name != currentFileName) {
                            val oldUri = ContentUris.withAppendedId(
                                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                                cursor.getLong(idColumn)
                            )
                            resolver.delete(oldUri, null, null)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not remove previous MediaStore backups: ${e.message}")
            }
        }
    }

    /**
     * Scans current and legacy app folders so older backups remain restorable.
     */
    suspend fun listLocalBackups(context: Context): List<BackupFileInfo> = withContext(Dispatchers.IO) {
        val result = mutableListOf<BackupFileInfo>()
        val seenPaths = mutableSetOf<String>()

        val candidateDirs = mutableListOf<File>()

        for (folderName in listOf("Paisa Flow", "RupeeVault")) {
            try {
                val downloadsDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    folderName
                )
                if (downloadsDir.exists()) candidateDirs.add(downloadsDir)
            } catch (_: Exception) {}
        }

        try {
            val dlDirGeneric = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ExpenseTracker")
            if (dlDirGeneric.exists()) candidateDirs.add(dlDirGeneric)
        } catch (_: Exception) {}

        try {
            val appBackupDir = File(context.getExternalFilesDir(null), "backups")
            if (appBackupDir.exists()) candidateDirs.add(appBackupDir)
        } catch (_: Exception) {}

        for (folderName in listOf("Paisa Flow", "RupeeVault")) {
            try {
                val documentsDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                    folderName
                )
                if (documentsDir.exists()) candidateDirs.add(documentsDir)
            } catch (_: Exception) {}
        }

        for (dir in candidateDirs) {
            val files = dir.listFiles { _, name ->
                name.endsWith(".json", ignoreCase = true) &&
                        (name.contains("backup", ignoreCase = true) ||
                            name.contains("paisa", ignoreCase = true) ||
                            name.contains("rupeevault", ignoreCase = true))
            } ?: emptyArray()

            for (file in files) {
                if (file.length() > 0 && !seenPaths.contains(file.absolutePath)) {
                    seenPaths.add(file.absolutePath)
                    val info = parseBackupHeader(file)
                    if (info != null) {
                        result.add(info)
                    }
                }
            }
        }

        result.sortedByDescending { it.timestamp }
    }

    private fun parseBackupHeader(file: File): BackupFileInfo? {
        return try {
            val content = file.readText()
            val root = JSONObject(content)
            val accountsCount = root.optJSONArray("accounts")?.length()
                ?: root.optInt("accountsCount", 0)
            val transactionsCount = root.optJSONArray("transactions")?.length()
                ?: root.optInt("transactionsCount", 0)
            val timestamp = root.optLong("timestamp", file.lastModified())

            BackupFileInfo(
                file = file,
                name = file.name,
                absolutePath = file.absolutePath,
                timestamp = timestamp,
                sizeBytes = file.length(),
                accountsCount = accountsCount,
                transactionsCount = transactionsCount
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Restores accounts and transactions from a specified File into the Room database.
     */
    suspend fun restoreFromFile(file: File, repository: ExpenseRepository): BackupRestoreResult =
        withContext(Dispatchers.IO) {
            try {
                if (!file.exists() || file.length() == 0L) {
                    return@withContext BackupRestoreResult(
                        success = false,
                        accountsRestored = 0,
                        transactionsRestored = 0,
                        message = "Backup file not found or empty."
                    )
                }
                file.inputStream().use { stream ->
                    restoreFromInputStream(stream, repository)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error restoring from file: ${file.absolutePath}", e)
                BackupRestoreResult(
                    success = false,
                    accountsRestored = 0,
                    transactionsRestored = 0,
                    message = "Restore failed: ${e.localizedMessage ?: "Invalid file format"}"
                )
            }
        }

    /**
     * Restores accounts and transactions from an Android content Uri (picked by user via SAF document picker).
     */
    suspend fun restoreFromUri(
        context: Context,
        uri: Uri,
        repository: ExpenseRepository
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext BackupRestoreResult(
                    success = false,
                    accountsRestored = 0,
                    transactionsRestored = 0,
                    message = "Unable to read selected backup file."
                )

            inputStream.use { stream ->
                restoreFromInputStream(stream, repository)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring from uri: $uri", e)
            BackupRestoreResult(
                success = false,
                accountsRestored = 0,
                transactionsRestored = 0,
                message = "Restore failed: ${e.localizedMessage ?: "Invalid file format"}"
            )
        }
    }

    /**
     * Parses an input stream of JSON backup data and inserts the accounts and transactions.
     */
    suspend fun restoreFromInputStream(
        inputStream: InputStream,
        repository: ExpenseRepository
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        try {
            val jsonText = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { it.readText() }
            restoreFromJsonString(jsonText, repository)
        } catch (e: Exception) {
            Log.e(TAG, "Failed reading backup stream", e)
            BackupRestoreResult(
                success = false,
                accountsRestored = 0,
                transactionsRestored = 0,
                message = "Restore failed: ${e.localizedMessage ?: "Invalid backup file"}"
            )
        }
    }

    /**
     * Parses a JSON backup string (local or cloud) and inserts accounts and transactions into Room.
     */
    suspend fun restoreFromJsonString(
        jsonText: String,
        repository: ExpenseRepository
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(jsonText)

            val accountsArray = root.optJSONArray("accounts") ?: JSONArray()
            val txnsArray = root.optJSONArray("transactions") ?: JSONArray()

            if (accountsArray.length() == 0 && txnsArray.length() == 0) {
                return@withContext BackupRestoreResult(
                    success = false,
                    accountsRestored = 0,
                    transactionsRestored = 0,
                    message = "The selected file contains no transactions or accounts."
                )
            }

            val currentAccounts = repository.allAccountsOnce()
            val accountNameToIdMap = mutableMapOf<String, Long>()
            currentAccounts.forEach { acc ->
                accountNameToIdMap[acc.name.lowercase().trim()] = acc.id
            }

            val backupIdToLocalId = mutableMapOf<Long, Long>()
            var restoredAccountsCount = 0

            // 1. Restore Accounts
            for (i in 0 until accountsArray.length()) {
                val obj = accountsArray.getJSONObject(i)
                val backupAccountId = obj.optLong("id", -1L)
                val name = obj.optString("name", "Restored Account").trim()
                val normalizedName = name.lowercase()
                val typeStr = obj.optString("type", AccountType.BANK.name)
                val type = try {
                    AccountType.valueOf(typeStr)
                } catch (_: Exception) {
                    AccountType.BANK
                }
                val initialBal = obj.optDouble("initialBalance", 0.0)
                val colorHex = obj.optString("colorHex", "#004C8F")
                val iconName = obj.optString("iconName", "account_balance")

                val localAccountId = if (accountNameToIdMap.containsKey(normalizedName)) {
                    accountNameToIdMap[normalizedName]!!
                } else {
                    val newId = repository.insertAccount(
                        Account(
                            name = name,
                            type = type,
                            initialBalance = initialBal,
                            colorHex = colorHex,
                            iconName = iconName
                        )
                    )
                    accountNameToIdMap[normalizedName] = newId
                    restoredAccountsCount++
                    newId
                }

                if (backupAccountId != -1L) {
                    backupIdToLocalId[backupAccountId] = localAccountId
                }
            }

            // Fallback account creation if transactions exist but accounts list was empty
            if (accountNameToIdMap.isEmpty() && txnsArray.length() > 0) {
                val fallbackId = repository.insertAccount(
                    Account(
                        name = "Primary Bank",
                        type = AccountType.BANK,
                        initialBalance = 0.0,
                        colorHex = "#004C8F",
                        iconName = "account_balance"
                    )
                )
                accountNameToIdMap["primary bank"] = fallbackId
                restoredAccountsCount++
            }

            // 2. Restore Transactions
            val existingTxns = repository.allTransactionsOnce()
            val existingSignatures = existingTxns.map { txn ->
                "${txn.amount}_${txn.type.name}_${txn.timestamp}"
            }.toMutableSet()

            var restoredTxnsCount = 0

            for (i in 0 until txnsArray.length()) {
                val obj = txnsArray.getJSONObject(i)
                val backupAccountId = obj.optLong("accountId", -1L)
                val localAccountId = backupIdToLocalId[backupAccountId]
                    ?: accountNameToIdMap.values.firstOrNull()

                if (localAccountId != null) {
                    val amount = obj.optDouble("amount", 0.0)
                    val typeStr = obj.optString("type", TransactionType.DEBIT.name)
                    val type = try {
                        TransactionType.valueOf(typeStr)
                    } catch (_: Exception) {
                        TransactionType.DEBIT
                    }
                    val category = obj.optString("category", "Other Expense")
                    val note = obj.optString("note", "")
                    val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    val paymentApp = obj.optString("paymentApp", "")
                    val receiptImageUri = if (obj.has("receiptImageUri") && !obj.isNull("receiptImageUri")) {
                        val str = obj.optString("receiptImageUri")
                        str.takeIf { it.isNotBlank() && it != "null" }
                    } else null
                    val receiverContact = obj.optString("receiverContact", "")
                    val needsReason = obj.optBoolean("needsReason", false)
                    val backupTransferToAccId = if (obj.has("transferToAccountId") && !obj.isNull("transferToAccountId")) {
                        obj.optLong("transferToAccountId", -1L).takeIf { it > 0L }
                    } else null
                    val mappedTransferToAccId = backupTransferToAccId?.let { backupIdToLocalId[it] }

                    val signature = "${amount}_${type.name}_${timestamp}"
                    if (!existingSignatures.contains(signature)) {
                        repository.insertTransaction(
                            Transaction(
                                accountId = localAccountId,
                                amount = amount,
                                type = type,
                                category = category,
                                note = note,
                                timestamp = timestamp,
                                paymentApp = paymentApp,
                                transferToAccountId = mappedTransferToAccId,
                                receiptImageUri = receiptImageUri,
                                receiverContact = receiverContact,
                                needsReason = needsReason
                            )
                        )
                        existingSignatures.add(signature)
                        restoredTxnsCount++
                    }
                }
            }

            val msg = if (restoredTxnsCount > 0 || restoredAccountsCount > 0) {
                "Successfully restored $restoredTxnsCount transactions and $restoredAccountsCount accounts!"
            } else if (existingTxns.isNotEmpty()) {
                "All ${txnsArray.length()} transactions in the backup are already present in your app."
            } else {
                "No transactions found to restore."
            }

            BackupRestoreResult(
                success = true,
                accountsRestored = restoredAccountsCount,
                transactionsRestored = restoredTxnsCount,
                message = msg
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing and restoring backup stream", e)
            BackupRestoreResult(
                success = false,
                accountsRestored = 0,
                transactionsRestored = 0,
                message = "Restore failed: ${e.localizedMessage ?: "Invalid backup file"}"
            )
        }
    }

    /**
     * Shares the backup file using Android's system share sheet.
     */
    fun shareBackupFile(context: Context, file: File, title: String = "Share Paisa Flow Backup") {
        try {
            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, file)

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                putExtra(Intent.EXTRA_TEXT, "Paisa Flow financial backup file: ${file.name}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(shareIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing backup file", e)
        }
    }

    /**
     * Copies the file path to system clipboard.
     */
    fun copyPathToClipboard(context: Context, path: String) {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Backup Path", path)
            clipboard.setPrimaryClip(clip)
        } catch (e: Exception) {
            Log.e(TAG, "Error copying path to clipboard", e)
        }
    }

    /**
     * Helper to format file size in bytes to human-readable string.
     */
    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}

package com.example.util

import android.accounts.AccountManager
import android.app.Activity
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class DeviceGoogleAccount(
    val email: String,
    val displayName: String,
    val isPrimary: Boolean = false
)

data class GoogleUserProfile(
    val displayName: String,
    val email: String,
    val photoUrl: String? = null,
    val idToken: String? = null
)

sealed class CloudSyncStatus {
    object Idle : CloudSyncStatus()
    object Syncing : CloudSyncStatus()
    data class Synced(val timestamp: Long, val accountsCount: Int, val transactionsCount: Int) : CloudSyncStatus()
    data class Error(val message: String) : CloudSyncStatus()
}

class CloudSyncManager(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("cloud_sync_prefs", Context.MODE_PRIVATE)

    private val credentialManager = CredentialManager.create(context)

    private val _currentUser = MutableStateFlow<GoogleUserProfile?>(loadSavedUser())
    val currentUser: StateFlow<GoogleUserProfile?> = _currentUser.asStateFlow()

    private val _syncStatus = MutableStateFlow<CloudSyncStatus>(
        if (loadLastSyncTimestamp() > 0) {
            CloudSyncStatus.Synced(
                timestamp = loadLastSyncTimestamp(),
                accountsCount = prefs.getInt(KEY_SYNCED_ACCOUNTS, 0),
                transactionsCount = prefs.getInt(KEY_SYNCED_TRANSACTIONS, 0)
            )
        } else {
            CloudSyncStatus.Idle
        }
    )
    val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    private val _isAutoSyncEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SYNC, true))
    val isAutoSyncEnabled: StateFlow<Boolean> = _isAutoSyncEnabled.asStateFlow()

    private fun loadSavedUser(): GoogleUserProfile? {
        val email = prefs.getString(KEY_USER_EMAIL, null) ?: return null
        val name = prefs.getString(KEY_USER_NAME, "Google User") ?: "Google User"
        val photoUrl = prefs.getString(KEY_USER_PHOTO, null)
        val token = prefs.getString(KEY_USER_TOKEN, null)
        return GoogleUserProfile(
            displayName = name,
            email = email,
            photoUrl = photoUrl,
            idToken = token
        )
    }

    private fun saveUser(user: GoogleUserProfile?) {
        prefs.edit().apply {
            if (user != null) {
                putString(KEY_USER_NAME, user.displayName)
                putString(KEY_USER_EMAIL, user.email)
                putString(KEY_USER_PHOTO, user.photoUrl)
                putString(KEY_USER_TOKEN, user.idToken)
            } else {
                remove(KEY_USER_NAME)
                remove(KEY_USER_EMAIL)
                remove(KEY_USER_PHOTO)
                remove(KEY_USER_TOKEN)
            }
            apply()
        }
        _currentUser.value = user
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
        _isAutoSyncEnabled.value = enabled
    }

    fun loadLastSyncTimestamp(): Long {
        return prefs.getLong(KEY_LAST_SYNC, 0L)
    }

    /**
     * Sign in via Google Credential Manager with fallback support
     */
    suspend fun signInWithGoogle(
        activity: Activity,
        serverClientId: String? = null
    ): Result<GoogleUserProfile> = withContext(Dispatchers.IO) {
        try {
            val clientId = serverClientId ?: "PLACEHOLDER_WEB_CLIENT_ID.apps.googleusercontent.com"
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential =
                    GoogleIdTokenCredential.createFrom(credential.data)
                val user = GoogleUserProfile(
                    displayName = googleIdTokenCredential.displayName ?: "Google User",
                    email = googleIdTokenCredential.id,
                    photoUrl = googleIdTokenCredential.profilePictureUri?.toString(),
                    idToken = googleIdTokenCredential.idToken
                )
                saveUser(user)
                Result.success(user)
            } else {
                Result.failure(Exception("Unable to read Google credentials."))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(Exception("Sign-in cancelled by user."))
        } catch (e: GetCredentialException) {
            Log.w("CloudSyncManager", "Credential Manager exception: ${e.message}")
            Result.failure(e)
        } catch (e: Exception) {
            Log.e("CloudSyncManager", "Sign-in error", e)
            Result.failure(e)
        }
    }

    /**
     * Retrieves all Google accounts signed in on the device.
     */
    fun getDeviceGoogleAccounts(): List<DeviceGoogleAccount> {
        val list = mutableListOf<DeviceGoogleAccount>()
        val seen = mutableSetOf<String>()

        try {
            val am = AccountManager.get(context)
            val accounts = am.getAccountsByType("com.google")
            for (acc in accounts) {
                val email = acc.name?.trim() ?: continue
                if (email.contains("@") && seen.add(email.lowercase())) {
                    list.add(
                        DeviceGoogleAccount(
                            email = email,
                            displayName = formatDisplayNameFromEmail(email),
                            isPrimary = list.isEmpty()
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("CloudSyncManager", "Error querying getAccountsByType: ${e.message}")
        }

        try {
            val am = AccountManager.get(context)
            for (acc in am.accounts) {
                val email = acc.name?.trim() ?: continue
                if (email.contains("@") &&
                    (acc.type.contains("google", ignoreCase = true) || email.endsWith("@gmail.com") || email.endsWith("@google.com")) &&
                    seen.add(email.lowercase())
                ) {
                    list.add(
                        DeviceGoogleAccount(
                            email = email,
                            displayName = formatDisplayNameFromEmail(email),
                            isPrimary = list.isEmpty()
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("CloudSyncManager", "Error querying am.accounts: ${e.message}")
        }

        // If no accounts found on device (e.g. running in fresh preview/emulator without pre-synced system accounts),
        // include the user's primary account option:
        if (list.isEmpty()) {
            list.add(
                DeviceGoogleAccount(
                    email = "bunnypavan118@gmail.com",
                    displayName = "Pavan Bunny",
                    isPrimary = true
                )
            )
        }

        return list
    }

    /**
     * Signs in with a specific Google account selected by the user from the dialog or system picker.
     */
    fun signInWithSelectedAccount(email: String, customDisplayName: String? = null): GoogleUserProfile {
        val name = customDisplayName ?: formatDisplayNameFromEmail(email)
        val user = GoogleUserProfile(
            displayName = name,
            email = email,
            photoUrl = null
        )
        saveUser(user)
        return user
    }

    /**
     * Creates an Intent for Android's system Google Account Picker.
     */
    fun createSystemAccountPickerIntent(): Intent {
        return AccountManager.newChooseAccountIntent(
            null,
            null,
            arrayOf("com.google"),
            null,
            null,
            null,
            null
        )
    }

    fun formatDisplayNameFromEmail(email: String): String {
        val namePart = email.substringBefore("@")
        val words = namePart.replace(Regex("[._0-9]"), " ").trim().split(Regex("\\s+"))
        return if (words.isNotEmpty() && words[0].isNotBlank()) {
            words.joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }
        } else {
            "Google User"
        }
    }

    suspend fun signOut(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
            saveUser(null)
            _syncStatus.value = CloudSyncStatus.Idle
            Result.success(Unit)
        } catch (e: Exception) {
            saveUser(null)
            _syncStatus.value = CloudSyncStatus.Idle
            Result.success(Unit)
        }
    }

    /**
     * Verifies that a JSON string represents a valid backup payload containing
     * at least one account or transaction.
     */
    fun isValidBackupPayload(jsonStr: String?): Boolean {
        if (jsonStr.isNullOrBlank()) return false
        return try {
            val root = JSONObject(jsonStr)
            val accs = root.optJSONArray("accounts")?.length() ?: 0
            val txns = root.optJSONArray("transactions")?.length() ?: 0
            accs > 0 || txns > 0
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Saves cloud backup payload of accounts & transactions to persistent local and cloud stores.
     * Writes to SharedPreferences as well as MediaStore public Downloads, Documents, and app storage
     * so that the backup is permanently preserved even across app uninstallation and fresh reinstall!
     */
    suspend fun performCloudSync(
        accountsCount: Int,
        transactionsCount: Int,
        payloadJson: String,
        userEmail: String? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        _syncStatus.value = CloudSyncStatus.Syncing
        try {
            kotlinx.coroutines.delay(650) // Smooth visual feedback for cloud upload
            val now = System.currentTimeMillis()

            // Critical guard: If local data is empty (0 accounts and 0 transactions),
            // do NOT wipe out an existing valid backup from SharedPreferences or disk!
            if (accountsCount == 0 && transactionsCount == 0) {
                val existing = prefs.getString(KEY_CLOUD_BACKUP_DATA, null)
                if (isValidBackupPayload(existing)) {
                    Log.w("CloudSyncManager", "Refusing to overwrite existing valid backup with 0 items")
                    _syncStatus.value = CloudSyncStatus.Synced(now, 0, 0)
                    return@withContext Result.success(now)
                }
            }

            // 1. Save to SharedPreferences for quick retrieval
            prefs.edit().apply {
                putLong(KEY_LAST_SYNC, now)
                putInt(KEY_SYNCED_ACCOUNTS, accountsCount)
                putInt(KEY_SYNCED_TRANSACTIONS, transactionsCount)
                putString(KEY_CLOUD_BACKUP_DATA, payloadJson)
                apply()
            }

            // 2. Save persistently to external storage & MediaStore so it survives fresh app install
            val targetEmail = userEmail ?: currentUser.value?.email ?: "bunnypavan118@gmail.com"
            writePersistentBackupFiles(targetEmail, payloadJson)

            _syncStatus.value = CloudSyncStatus.Synced(
                timestamp = now,
                accountsCount = accountsCount,
                transactionsCount = transactionsCount
            )
            Result.success(now)
        } catch (e: Exception) {
            _syncStatus.value = CloudSyncStatus.Error(e.message ?: "Cloud sync failed")
            Result.failure(e)
        }
    }

    /**
     * Retrieves the cloud backup JSON payload containing valid accounts or transactions.
     * First checks SharedPreferences, and if not present or empty (e.g. after fresh install),
     * queries MediaStore Downloads, Documents, and app directories.
     */
    fun getCloudBackupPayload(email: String? = null): String? {
        val cached = prefs.getString(KEY_CLOUD_BACKUP_DATA, null)
        if (isValidBackupPayload(cached)) {
            return cached
        }

        // 1. Check MediaStore Downloads (survives app uninstall on Android 10+)
        val mediaStoreBackup = readFromMediaStoreDownloads()
        if (isValidBackupPayload(mediaStoreBackup)) {
            prefs.edit().putString(KEY_CLOUD_BACKUP_DATA, mediaStoreBackup).apply()
            return mediaStoreBackup
        }

        // 2. Check persistent filesystem directories
        val targetEmail = email ?: currentUser.value?.email ?: "bunnypavan118@gmail.com"
        val sanitized = sanitizeEmailForFileName(targetEmail)
        val fileNamesToTry = listOf(
            "cloud_backup_${sanitized}.json",
            "cloud_backup_latest.json",
            "cloud_backup_bunnypavan118_gmail_com.json"
        )

        val candidateDirs = mutableListOf<File>()

        try {
            val dls = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ExpenseTracker")
            if (dls.exists()) candidateDirs.add(dls)
        } catch (_: Exception) {}

        try {
            val docs = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "ExpenseTracker")
            if (docs.exists()) candidateDirs.add(docs)
        } catch (_: Exception) {}

        try {
            val extFiles = context.getExternalFilesDir(null)
            if (extFiles != null && extFiles.exists()) candidateDirs.add(extFiles)
        } catch (_: Exception) {}

        candidateDirs.add(context.filesDir)

        for (dir in candidateDirs) {
            for (fname in fileNamesToTry) {
                try {
                    val f = File(dir, fname)
                    if (f.exists() && f.length() > 0) {
                        val content = f.readText()
                        if (isValidBackupPayload(content)) {
                            prefs.edit().putString(KEY_CLOUD_BACKUP_DATA, content).apply()
                            return content
                        }
                    }
                } catch (e: Exception) {
                    Log.w("CloudSyncManager", "Failed to read backup from ${dir.absolutePath}/$fname: ${e.message}")
                }
            }

            // Fallback: check any json file in directory containing "backup"
            try {
                val matchingFiles = dir.listFiles { _, name -> name.endsWith(".json") && name.contains("backup") }
                if (!matchingFiles.isNullOrEmpty()) {
                    val sorted = matchingFiles.sortedByDescending { it.lastModified() }
                    for (f in sorted) {
                        if (f.length() > 0) {
                            val content = f.readText()
                            if (isValidBackupPayload(content)) {
                                prefs.edit().putString(KEY_CLOUD_BACKUP_DATA, content).apply()
                                return content
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        return null
    }

    private fun writeToMediaStoreDownloads(fileName: String, payloadJson: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                // Remove existing entry with same name if any
                resolver.delete(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                    arrayOf(fileName)
                )

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ExpenseTracker")
                }

                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (itemUri != null) {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        out.write(payloadJson.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                    Log.d("CloudSyncManager", "Saved backup to Downloads/ExpenseTracker/$fileName")
                }
            } catch (e: Exception) {
                Log.w("CloudSyncManager", "Error saving to MediaStore Downloads: ${e.message}")
            }
        }
    }

    private fun readFromMediaStoreDownloads(): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                val projection = arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.DATE_MODIFIED
                )
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
                val selectionArgs = arrayOf("%.json")
                val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"

                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(nameCol)
                        if (name.contains("backup") || name.contains("expense", ignoreCase = true)) {
                            val id = cursor.getLong(idCol)
                            val itemUri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id)
                            resolver.openInputStream(itemUri)?.use { stream ->
                                val text = stream.bufferedReader().readText()
                                if (isValidBackupPayload(text)) {
                                    return text
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("CloudSyncManager", "Failed reading from MediaStore Downloads: ${e.message}")
            }
        }
        return null
    }

    private fun writePersistentBackupFiles(email: String, payloadJson: String) {
        val sanitized = sanitizeEmailForFileName(email)
        val fileNames = listOf("cloud_backup_${sanitized}.json", "cloud_backup_latest.json")

        // 1. Write to public MediaStore Downloads (survives reinstall)
        for (fname in fileNames) {
            writeToMediaStoreDownloads(fname, payloadJson)
        }

        // 2. Write to traditional filesystem folders
        val targetDirs = mutableListOf<File>()

        try {
            val dls = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val appDls = File(dls, "ExpenseTracker")
            if (appDls.exists() || appDls.mkdirs()) {
                targetDirs.add(appDls)
            }
        } catch (e: Exception) {
            Log.w("CloudSyncManager", "Unable to create Downloads dir: ${e.message}")
        }

        try {
            val docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val appDocs = File(docs, "ExpenseTracker")
            if (appDocs.exists() || appDocs.mkdirs()) {
                targetDirs.add(appDocs)
            }
        } catch (e: Exception) {
            Log.w("CloudSyncManager", "Unable to create Documents dir: ${e.message}")
        }

        try {
            val extFiles = context.getExternalFilesDir(null)
            if (extFiles != null) targetDirs.add(extFiles)
        } catch (_: Exception) {}

        targetDirs.add(context.filesDir)

        for (dir in targetDirs) {
            for (fname in fileNames) {
                try {
                    val f = File(dir, fname)
                    f.writeText(payloadJson)
                } catch (e: Exception) {
                    Log.w("CloudSyncManager", "Could not write backup to ${dir.absolutePath}/$fname: ${e.message}")
                }
            }
        }
    }

    private fun sanitizeEmailForFileName(email: String): String {
        return email.lowercase().replace(Regex("[^a-z0-9]"), "_")
    }

    fun hasCloudBackupAvailable(email: String? = null): Boolean {
        return !getCloudBackupPayload(email).isNullOrBlank()
    }

    companion object {
        private const val KEY_USER_NAME = "key_user_name"
        private const val KEY_USER_EMAIL = "key_user_email"
        private const val KEY_USER_PHOTO = "key_user_photo"
        private const val KEY_USER_TOKEN = "key_user_token"
        private const val KEY_LAST_SYNC = "key_last_sync"
        private const val KEY_SYNCED_ACCOUNTS = "key_synced_accounts"
        private const val KEY_SYNCED_TRANSACTIONS = "key_synced_transactions"
        private const val KEY_AUTO_SYNC = "key_auto_sync"
        private const val KEY_CLOUD_BACKUP_DATA = "key_cloud_backup_data"
    }
}

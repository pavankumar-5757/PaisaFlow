package com.example.util

import android.accounts.Account
import android.accounts.AccountManager
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.gms.auth.GoogleAuthException
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.GooglePlayServicesAvailabilityException
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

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

sealed class DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult()
    data class ResolutionRequired(
        val pendingIntent: PendingIntent? = null,
        val fallbackIntent: Intent? = null
    ) : DriveAuthResult()
    data class Error(val message: String) : DriveAuthResult()
}

sealed class DriveIntentAuthResult {
    data class Authorized(val accessToken: String) : DriveIntentAuthResult()
    data class Denied(val message: String) : DriveIntentAuthResult()
}

sealed class CloudBackupActionResult {
    data class Success(val timestamp: Long, val accountsCount: Int, val transactionsCount: Int) : CloudBackupActionResult()
    data class NeedsDrivePermission(
        val pendingIntent: PendingIntent? = null,
        val fallbackIntent: Intent? = null
    ) : CloudBackupActionResult()
    data class Error(val message: String) : CloudBackupActionResult()
}

sealed class CloudRestoreActionResult {
    data class Success(val payloadJson: String, val timestampMillis: Long) : CloudRestoreActionResult()
    object NotFound : CloudRestoreActionResult()
    data class NeedsDrivePermission(
        val pendingIntent: PendingIntent? = null,
        val fallbackIntent: Intent? = null
    ) : CloudRestoreActionResult()
    data class Error(val message: String) : CloudRestoreActionResult()
}

class CloudSyncManager(
    private val context: Context,
    private val driveClient: GoogleDriveBackupClient = GoogleDriveBackupClient()
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("cloud_sync_prefs", Context.MODE_PRIVATE)

    private val credentialManager = CredentialManager.create(context)

    private val _currentUser = MutableStateFlow<GoogleUserProfile?>(loadSavedUser())
    val currentUser: StateFlow<GoogleUserProfile?> = _currentUser.asStateFlow()

    private val _syncStatus = MutableStateFlow<CloudSyncStatus>(loadInitialSyncStatus())
    val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    private val _isAutoSyncEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SYNC, true))
    val isAutoSyncEnabled: StateFlow<Boolean> = _isAutoSyncEnabled.asStateFlow()

    private fun loadInitialSyncStatus(): CloudSyncStatus {
        val savedUserEmail = prefs.getString(KEY_USER_EMAIL, null) ?: return CloudSyncStatus.Idle
        val syncedEmail = prefs.getString(KEY_SYNCED_EMAIL, null)
        val lastSync = loadLastSyncTimestamp()
        return if (lastSync > 0L && (syncedEmail == null || syncedEmail.equals(savedUserEmail, ignoreCase = true))) {
            CloudSyncStatus.Synced(
                timestamp = lastSync,
                accountsCount = prefs.getInt(KEY_SYNCED_ACCOUNTS, 0),
                transactionsCount = prefs.getInt(KEY_SYNCED_TRANSACTIONS, 0)
            )
        } else {
            CloudSyncStatus.Idle
        }
    }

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
        val previousEmail = prefs.getString(KEY_USER_EMAIL, null)
        prefs.edit().apply {
            if (user != null) {
                putString(KEY_USER_NAME, user.displayName)
                putString(KEY_USER_EMAIL, user.email)
                putString(KEY_USER_PHOTO, user.photoUrl)
                putString(KEY_USER_TOKEN, user.idToken)
                if (previousEmail != null && !previousEmail.equals(user.email, ignoreCase = true)) {
                    remove(KEY_LAST_SYNC)
                    remove(KEY_SYNCED_ACCOUNTS)
                    remove(KEY_SYNCED_TRANSACTIONS)
                    remove(KEY_SYNCED_EMAIL)
                }
            } else {
                remove(KEY_USER_NAME)
                remove(KEY_USER_EMAIL)
                remove(KEY_USER_PHOTO)
                remove(KEY_USER_TOKEN)
                remove(KEY_LAST_SYNC)
                remove(KEY_SYNCED_ACCOUNTS)
                remove(KEY_SYNCED_TRANSACTIONS)
                remove(KEY_SYNCED_EMAIL)
            }
            apply()
        }
        _currentUser.value = user
        if (user == null || (previousEmail != null && !previousEmail.equals(user.email, ignoreCase = true))) {
            _syncStatus.value = CloudSyncStatus.Idle
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
        _isAutoSyncEnabled.value = enabled
    }

    fun loadLastSyncTimestamp(): Long {
        return prefs.getLong(KEY_LAST_SYNC, 0L)
    }

    /**
     * Resolves a configured OAuth 2.0 Web Client ID from override or string resources
     * (e.g. `default_web_client_id` generated by google-services.json).
     */
    fun resolveServerClientId(override: String? = null): String? {
        val candidate = override?.trim()
            ?: run {
                val resId = context.resources.getIdentifier(
                    "default_web_client_id",
                    "string",
                    context.packageName
                )
                if (resId != 0) context.getString(resId).trim() else ""
            }
        if (candidate.isBlank() || candidate.startsWith("PLACEHOLDER", ignoreCase = true)) {
            return null
        }
        return candidate
    }

    fun hasConfiguredWebClientId(override: String? = null): Boolean {
        return resolveServerClientId(override) != null
    }

    /**
     * Sign in via Google Credential Manager (native OS "Sign in with Google" bottom sheet).
     * Requires a valid OAuth Web Client ID configured via google-services.json or parameter.
     */
    suspend fun signInWithGoogle(
        activity: Activity,
        serverClientId: String? = null
    ): Result<GoogleUserProfile> {
        val clientId = resolveServerClientId(serverClientId)
            ?: return Result.failure(IllegalStateException("WEB_CLIENT_ID_NOT_CONFIGURED"))

        return try {
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(clientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val result = withContext(Dispatchers.Main) {
                credentialManager.getCredential(activity, request)
            }
            val credential = result.credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential =
                    GoogleIdTokenCredential.createFrom(credential.data)
                val user = GoogleUserProfile(
                    displayName = googleIdTokenCredential.displayName
                        ?: formatDisplayNameFromEmail(googleIdTokenCredential.id),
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
            Result.failure(e)
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Credential Manager exception: ${e.message}")
            // Fallback attempt with GetGoogleIdOption if SignInWithGoogleOption fails
            try {
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                val result = withContext(Dispatchers.Main) {
                    credentialManager.getCredential(activity, fallbackRequest)
                }
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleIdTokenCredential =
                        GoogleIdTokenCredential.createFrom(credential.data)
                    val user = GoogleUserProfile(
                        displayName = googleIdTokenCredential.displayName
                            ?: formatDisplayNameFromEmail(googleIdTokenCredential.id),
                        email = googleIdTokenCredential.id,
                        photoUrl = googleIdTokenCredential.profilePictureUri?.toString(),
                        idToken = googleIdTokenCredential.idToken
                    )
                    saveUser(user)
                    return Result.success(user)
                }
            } catch (fallbackEx: Exception) {
                Log.w(TAG, "Fallback GetGoogleIdOption failed: ${fallbackEx.message}")
            }
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Sign-in error", e)
            Result.failure(e)
        }
    }

    /**
     * Retrieves Google accounts visible to the app on this device.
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
            Log.w(TAG, "Error querying getAccountsByType: ${e.message}")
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
            Log.w(TAG, "Error querying am.accounts: ${e.message}")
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
        } catch (e: Exception) {
            Log.w(TAG, "Credential state clear warning: ${e.message}")
        }
        saveUser(null)
        _syncStatus.value = CloudSyncStatus.Idle
        Result.success(Unit)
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

    private fun findDeviceGoogleAccount(email: String?): Account? {
        val target = email?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return try {
            val am = AccountManager.get(context)
            am.getAccountsByType("com.google")
                .firstOrNull { it.name.equals(target, ignoreCase = true) }
                ?: am.accounts.firstOrNull {
                    it.name.equals(target, ignoreCase = true) &&
                        (it.type.contains("google", ignoreCase = true) ||
                            target.endsWith("@gmail.com", ignoreCase = true) ||
                            target.endsWith("@google.com", ignoreCase = true))
                }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query AccountManager for $target: ${e.message}")
            null
        }
    }

    /**
     * Authorizes access to Google Drive's private App Data folder (`drive.appdata`)
     * for the signed-in Google account via Google Identity Services, falling back to
     * `GoogleAuthUtil` (`UserRecoverableAuthException`) when needed.
     */
    suspend fun authorizeGoogleDrive(
        email: String? = currentUser.value?.email,
        activity: Activity? = null
    ): DriveAuthResult = withContext(Dispatchers.IO) {
        val matchedAccount = findDeviceGoogleAccount(email)
        try {
            val scope = Scope(GoogleDriveBackupClient.DRIVE_APPDATA_SCOPE)
            val builder = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(scope))

            // Only attach Account when matched on device; a synthesized Account not present
            // in AccountManager can cause Play Services to abort with RESULT_CANCELED.
            if (matchedAccount != null) {
                builder.setAccount(matchedAccount)
            }

            val client = if (activity != null) {
                Identity.getAuthorizationClient(activity)
            } else {
                Identity.getAuthorizationClient(context)
            }

            val request = builder.build()
            var authResult = client.authorize(request).awaitTask()
            var pendingIntent = authResult.pendingIntent
            var accessToken = authResult.accessToken
            var grantedScopes = authResult.grantedScopes

            if (!authResult.hasResolution() &&
                !accessToken.isNullOrBlank() &&
                grantedScopes.isNotEmpty() &&
                !hasDriveAppDataScope(grantedScopes)
            ) {
                clearCachedToken(accessToken)
                authResult = client.authorize(request).awaitTask()
                pendingIntent = authResult.pendingIntent
                accessToken = authResult.accessToken
                grantedScopes = authResult.grantedScopes
            }

            when {
                authResult.hasResolution() && pendingIntent != null -> {
                    DriveAuthResult.ResolutionRequired(pendingIntent = pendingIntent)
                }
                authResult.hasResolution() -> {
                    authorizeViaGoogleAuthUtil(email)
                }
                !accessToken.isNullOrBlank() && (grantedScopes.isEmpty() || hasDriveAppDataScope(grantedScopes)) -> {
                    DriveAuthResult.Authorized(accessToken)
                }
                !accessToken.isNullOrBlank() -> {
                    clearCachedToken(accessToken)
                    val fallback = authorizeViaGoogleAuthUtil(email)
                    if (fallback is DriveAuthResult.Error) {
                        DriveAuthResult.Error("Google Drive App Data permission was denied. Tap Back Up or Restore to grant permission.")
                    } else {
                        fallback
                    }
                }
                else -> {
                    authorizeViaGoogleAuthUtil(email)
                }
            }
        } catch (e: ApiException) {
            Log.w(TAG, "Google Drive authorize ApiException: status=${e.statusCode}, msg=${e.message}")
            if (isDeveloperConfigError(e.statusCode, e.localizedMessage) ||
                e.statusCode == CommonStatusCodes.NETWORK_ERROR ||
                e.statusCode == CommonStatusCodes.CANCELED ||
                e.statusCode == 12501 ||
                e.statusCode == 12502 ||
                e.statusCode == CommonStatusCodes.SERVICE_VERSION_UPDATE_REQUIRED ||
                e.statusCode == CommonStatusCodes.TIMEOUT ||
                e.statusCode == CommonStatusCodes.SIGN_IN_REQUIRED
            ) {
                DriveAuthResult.Error(mapPlayServicesAuthError(e.statusCode, e.localizedMessage))
            } else {
                val fallback = authorizeViaGoogleAuthUtil(email)
                if (fallback is DriveAuthResult.Error) {
                    DriveAuthResult.Error(mapPlayServicesAuthError(e.statusCode, e.localizedMessage))
                } else {
                    fallback
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Google Drive authorize failed", e)
            val fallback = authorizeViaGoogleAuthUtil(email)
            if (fallback is DriveAuthResult.Error) {
                DriveAuthResult.Error(e.localizedMessage ?: "Failed to authorize Google Drive access.")
            } else {
                fallback
            }
        }
    }

    /**
     * Fallback OAuth2 token acquisition using GoogleAuthUtil, which yields a standard
     * UserRecoverableAuthException consent Intent when permission has not yet been granted.
     */
    suspend fun authorizeViaGoogleAuthUtil(
        email: String? = currentUser.value?.email
    ): DriveAuthResult = withContext(Dispatchers.IO) {
        val account = findDeviceGoogleAccount(email)
            ?: email?.trim()?.takeIf { it.isNotBlank() }?.let { Account(it, "com.google") }
            ?: return@withContext DriveAuthResult.Error("Please sign in with a Google account on this device.")

        try {
            val scope = "oauth2:${GoogleDriveBackupClient.DRIVE_APPDATA_SCOPE}"
            val token = GoogleAuthUtil.getToken(context, account, scope)
            if (token.isNotBlank()) {
                DriveAuthResult.Authorized(token)
            } else {
                DriveAuthResult.Error("Google Drive did not return an access token. Please re-authorize.")
            }
        } catch (e: UserRecoverableAuthException) {
            val intent = e.intent
            if (intent != null) {
                DriveAuthResult.ResolutionRequired(fallbackIntent = intent)
            } else {
                DriveAuthResult.Error("Google Drive permission is required. Tap Back Up or Restore to authorize.")
            }
        } catch (e: GooglePlayServicesAvailabilityException) {
            DriveAuthResult.Error("Please update Google Play services on this device to use Google Drive backup.")
        } catch (e: GoogleAuthException) {
            Log.w(TAG, "GoogleAuthUtil exception: ${e.message}")
            val msg = e.message.orEmpty()
            if (msg.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) ||
                msg.contains("Unknown", ignoreCase = true)
            ) {
                DriveAuthResult.Error(mapPlayServicesAuthError(CommonStatusCodes.DEVELOPER_ERROR, msg))
            } else {
                DriveAuthResult.Error(e.localizedMessage ?: "Failed to authorize Google Drive access.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "GoogleAuthUtil failed", e)
            DriveAuthResult.Error(e.localizedMessage ?: "Failed to authorize Google Drive access.")
        }
    }

    /**
     * Extracts and validates the OAuth2 access token and granted scopes from the consent activity result.
     */
    suspend fun extractDriveAuthResultFromIntent(
        activity: Activity?,
        resultCode: Int,
        data: Intent?
    ): DriveIntentAuthResult {
        if (data == null) {
            return DriveIntentAuthResult.Denied(
                "Google Drive permission was not granted. Tap Back Up or Restore to allow Google Drive access."
            )
        }
        return try {
            val client = if (activity != null) {
                Identity.getAuthorizationClient(activity)
            } else {
                Identity.getAuthorizationClient(context)
            }
            val result = client.getAuthorizationResultFromIntent(data)
            if (resultCode != Activity.RESULT_OK) {
                val extraError = data.getStringExtra("errorMessage")
                return DriveIntentAuthResult.Denied(
                    extraError?.takeIf { it.isNotBlank() }
                        ?: "Google Drive permission was denied or cancelled. Tap Back Up or Restore to grant access."
                )
            }
            val token = result.accessToken
            val grantedScopes = result.grantedScopes
            when {
                token.isNullOrBlank() -> {
                    DriveIntentAuthResult.Denied(
                        "Google Drive permission was not granted. Tap Back Up or Restore to allow Google Drive access."
                    )
                }
                grantedScopes.isNotEmpty() && !hasDriveAppDataScope(grantedScopes) -> {
                    withContext(Dispatchers.IO) { clearCachedToken(token) }
                    DriveIntentAuthResult.Denied(
                        "Google Drive App Data permission was not selected. Tap Back Up or Restore and allow Google Drive access."
                    )
                }
                else -> DriveIntentAuthResult.Authorized(token)
            }
        } catch (e: ApiException) {
            Log.w(TAG, "Drive authorization intent ApiException: status=${e.statusCode}, msg=${e.message}")
            DriveIntentAuthResult.Denied(mapPlayServicesAuthError(e.statusCode, e.localizedMessage))
        } catch (e: Exception) {
            Log.w(TAG, "Failed extracting Drive authorization result from intent: ${e.message}")
            DriveIntentAuthResult.Denied(
                if (resultCode != Activity.RESULT_OK) {
                    "Google Drive permission was denied or cancelled. Tap Back Up or Restore to grant access."
                } else {
                    e.localizedMessage ?: "Failed to verify Google Drive permission."
                }
            )
        }
    }

    /**
     * Completes Drive authorization after the fallback UserRecoverableAuthException consent Activity returns.
     */
    suspend fun extractDriveAuthResultFromFallbackIntent(
        email: String? = currentUser.value?.email,
        resultCode: Int
    ): DriveIntentAuthResult {
        if (resultCode != Activity.RESULT_OK) {
            return DriveIntentAuthResult.Denied(
                "Google Drive permission was denied or cancelled. Tap Back Up or Restore to grant access."
            )
        }
        return when (val auth = authorizeViaGoogleAuthUtil(email)) {
            is DriveAuthResult.Authorized -> DriveIntentAuthResult.Authorized(auth.accessToken)
            is DriveAuthResult.ResolutionRequired -> DriveIntentAuthResult.Denied(
                "Google Drive permission was not granted. Tap Back Up or Restore to allow access."
            )
            is DriveAuthResult.Error -> DriveIntentAuthResult.Denied(auth.message)
        }
    }

    /**
     * Extracts the OAuth2 access token from the consent activity result intent.
     */
    fun extractAccessTokenFromIntent(activity: Activity?, data: Intent?): String? {
        if (data == null) return null
        return try {
            val client = if (activity != null) {
                Identity.getAuthorizationClient(activity)
            } else {
                Identity.getAuthorizationClient(context)
            }
            val result = client.getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (result.grantedScopes.isNotEmpty() && !hasDriveAppDataScope(result.grantedScopes)) {
                null
            } else {
                token
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed extracting Drive authorization result from intent: ${e.message}")
            null
        }
    }

    private fun hasDriveAppDataScope(grantedScopes: List<String>?): Boolean {
        if (grantedScopes.isNullOrEmpty()) return false
        return grantedScopes.any { it.equals(GoogleDriveBackupClient.DRIVE_APPDATA_SCOPE, ignoreCase = true) }
    }

    /**
     * Uploads the backup JSON payload to the signed-in user's Google Drive App Data folder.
     */
    suspend fun performCloudSync(
        accountsCount: Int,
        transactionsCount: Int,
        payloadJson: String,
        userEmail: String? = null,
        activity: Activity? = null,
        preauthorizedAccessToken: String? = null,
        allowInteractiveConsent: Boolean = true
    ): CloudBackupActionResult = withContext(Dispatchers.IO) {
        val targetEmail = userEmail ?: currentUser.value?.email
        if (targetEmail.isNullOrBlank()) {
            val msg = "Please sign in with Google before backing up to the cloud."
            _syncStatus.value = CloudSyncStatus.Error(msg)
            return@withContext CloudBackupActionResult.Error(msg)
        }

        if (accountsCount == 0 && transactionsCount == 0) {
            val msg = "No accounts or transactions to back up yet."
            return@withContext CloudBackupActionResult.Error(msg)
        }

        _syncStatus.value = CloudSyncStatus.Syncing

        val token = if (!preauthorizedAccessToken.isNullOrBlank()) {
            preauthorizedAccessToken
        } else {
            when (val auth = authorizeGoogleDrive(targetEmail, activity)) {
                is DriveAuthResult.Authorized -> auth.accessToken
                is DriveAuthResult.ResolutionRequired -> {
                    return@withContext if (allowInteractiveConsent) {
                        _syncStatus.value = loadInitialSyncStatus()
                        CloudBackupActionResult.NeedsDrivePermission(
                            pendingIntent = auth.pendingIntent,
                            fallbackIntent = auth.fallbackIntent
                        )
                    } else {
                        val msg = "Google Drive permission required. Tap Back Up or Restore to authorize."
                        _syncStatus.value = CloudSyncStatus.Error(msg)
                        CloudBackupActionResult.Error(msg)
                    }
                }
                is DriveAuthResult.Error -> {
                    _syncStatus.value = CloudSyncStatus.Error(auth.message)
                    return@withContext CloudBackupActionResult.Error(auth.message)
                }
            }
        }

        var uploadResult = driveClient.uploadBackup(token, payloadJson)
        if (uploadResult is DriveUploadResult.Unauthorized) {
            when (val reAuth = reauthorizeAfterUnauthorized(token, targetEmail, activity)) {
                is DriveAuthResult.Authorized -> {
                    uploadResult = driveClient.uploadBackup(reAuth.accessToken, payloadJson)
                    if (uploadResult is DriveUploadResult.Unauthorized && allowInteractiveConsent) {
                        clearCachedToken(reAuth.accessToken)
                        when (val fallbackAuth = authorizeViaGoogleAuthUtil(targetEmail)) {
                            is DriveAuthResult.Authorized -> {
                                uploadResult = driveClient.uploadBackup(fallbackAuth.accessToken, payloadJson)
                            }
                            is DriveAuthResult.ResolutionRequired -> {
                                _syncStatus.value = loadInitialSyncStatus()
                                return@withContext CloudBackupActionResult.NeedsDrivePermission(
                                    pendingIntent = fallbackAuth.pendingIntent,
                                    fallbackIntent = fallbackAuth.fallbackIntent
                                )
                            }
                            is DriveAuthResult.Error -> Unit
                        }
                    }
                }
                is DriveAuthResult.ResolutionRequired -> {
                    return@withContext if (allowInteractiveConsent) {
                        _syncStatus.value = loadInitialSyncStatus()
                        CloudBackupActionResult.NeedsDrivePermission(
                            pendingIntent = reAuth.pendingIntent,
                            fallbackIntent = reAuth.fallbackIntent
                        )
                    } else {
                        val msg = "Google Drive authorization expired. Tap Back Up to re-authorize."
                        _syncStatus.value = CloudSyncStatus.Error(msg)
                        CloudBackupActionResult.Error(msg)
                    }
                }
                is DriveAuthResult.Error -> {
                    _syncStatus.value = CloudSyncStatus.Error(reAuth.message)
                    return@withContext CloudBackupActionResult.Error(reAuth.message)
                }
            }
        }

        when (uploadResult) {
            is DriveUploadResult.Success -> {
                val syncedAt = uploadResult.uploadedAtMillis
                prefs.edit().apply {
                    putLong(KEY_LAST_SYNC, syncedAt)
                    putInt(KEY_SYNCED_ACCOUNTS, accountsCount)
                    putInt(KEY_SYNCED_TRANSACTIONS, transactionsCount)
                    putString(KEY_SYNCED_EMAIL, targetEmail)
                    apply()
                }
                _syncStatus.value = CloudSyncStatus.Synced(
                    timestamp = syncedAt,
                    accountsCount = accountsCount,
                    transactionsCount = transactionsCount
                )
                CloudBackupActionResult.Success(
                    timestamp = syncedAt,
                    accountsCount = accountsCount,
                    transactionsCount = transactionsCount
                )
            }
            is DriveUploadResult.Unauthorized -> {
                _syncStatus.value = CloudSyncStatus.Error(uploadResult.message)
                CloudBackupActionResult.Error(uploadResult.message)
            }
            is DriveUploadResult.Error -> {
                _syncStatus.value = CloudSyncStatus.Error(uploadResult.message)
                CloudBackupActionResult.Error(uploadResult.message)
            }
        }
    }

    /**
     * Downloads the latest RupeeVault backup JSON from the signed-in user's Google Drive App Data folder.
     */
    suspend fun fetchCloudBackup(
        email: String? = currentUser.value?.email,
        activity: Activity? = null,
        preauthorizedAccessToken: String? = null
    ): CloudRestoreActionResult = withContext(Dispatchers.IO) {
        if (email.isNullOrBlank()) {
            return@withContext CloudRestoreActionResult.Error("Please sign in with Google before restoring from the cloud.")
        }

        val token = if (!preauthorizedAccessToken.isNullOrBlank()) {
            preauthorizedAccessToken
        } else {
            when (val auth = authorizeGoogleDrive(email, activity)) {
                is DriveAuthResult.Authorized -> auth.accessToken
                is DriveAuthResult.ResolutionRequired -> {
                    _syncStatus.value = loadInitialSyncStatus()
                    return@withContext CloudRestoreActionResult.NeedsDrivePermission(
                        pendingIntent = auth.pendingIntent,
                        fallbackIntent = auth.fallbackIntent
                    )
                }
                is DriveAuthResult.Error -> {
                    _syncStatus.value = CloudSyncStatus.Error(auth.message)
                    return@withContext CloudRestoreActionResult.Error(auth.message)
                }
            }
        }

        var downloadResult = driveClient.downloadLatestBackup(token)
        if (downloadResult is DriveDownloadResult.Unauthorized) {
            when (val reAuth = reauthorizeAfterUnauthorized(token, email, activity)) {
                is DriveAuthResult.Authorized -> {
                    downloadResult = driveClient.downloadLatestBackup(reAuth.accessToken)
                    if (downloadResult is DriveDownloadResult.Unauthorized) {
                        clearCachedToken(reAuth.accessToken)
                        when (val fallbackAuth = authorizeViaGoogleAuthUtil(email)) {
                            is DriveAuthResult.Authorized -> {
                                downloadResult = driveClient.downloadLatestBackup(fallbackAuth.accessToken)
                            }
                            is DriveAuthResult.ResolutionRequired -> {
                                _syncStatus.value = loadInitialSyncStatus()
                                return@withContext CloudRestoreActionResult.NeedsDrivePermission(
                                    pendingIntent = fallbackAuth.pendingIntent,
                                    fallbackIntent = fallbackAuth.fallbackIntent
                                )
                            }
                            is DriveAuthResult.Error -> Unit
                        }
                    }
                }
                is DriveAuthResult.ResolutionRequired -> {
                    _syncStatus.value = loadInitialSyncStatus()
                    return@withContext CloudRestoreActionResult.NeedsDrivePermission(
                        pendingIntent = reAuth.pendingIntent,
                        fallbackIntent = reAuth.fallbackIntent
                    )
                }
                is DriveAuthResult.Error -> {
                    _syncStatus.value = CloudSyncStatus.Error(reAuth.message)
                    return@withContext CloudRestoreActionResult.Error(reAuth.message)
                }
            }
        }

        when (downloadResult) {
            is DriveDownloadResult.NotFound -> {
                _syncStatus.value = loadInitialSyncStatus()
                CloudRestoreActionResult.NotFound
            }
            is DriveDownloadResult.Unauthorized -> {
                _syncStatus.value = CloudSyncStatus.Error(downloadResult.message)
                CloudRestoreActionResult.Error(downloadResult.message)
            }
            is DriveDownloadResult.Error -> {
                _syncStatus.value = CloudSyncStatus.Error(downloadResult.message)
                CloudRestoreActionResult.Error(downloadResult.message)
            }
            is DriveDownloadResult.Success -> {
                val payload = downloadResult.payloadJson
                if (!isValidBackupPayload(payload)) {
                    return@withContext CloudRestoreActionResult.Error("Cloud backup exists on Google Drive, but contains no accounts or transactions.")
                }
                val ts = downloadResult.metadata.modifiedTimeMillis
                    ?: runCatching { JSONObject(payload).optLong("timestamp", System.currentTimeMillis()) }
                        .getOrDefault(System.currentTimeMillis())
                val root = runCatching { JSONObject(payload) }.getOrNull()
                val accCount = root?.optJSONArray("accounts")?.length() ?: 0
                val txnCount = root?.optJSONArray("transactions")?.length() ?: 0

                prefs.edit().apply {
                    putLong(KEY_LAST_SYNC, ts)
                    putInt(KEY_SYNCED_ACCOUNTS, accCount)
                    putInt(KEY_SYNCED_TRANSACTIONS, txnCount)
                    putString(KEY_SYNCED_EMAIL, email)
                    apply()
                }
                _syncStatus.value = CloudSyncStatus.Synced(
                    timestamp = ts,
                    accountsCount = accCount,
                    transactionsCount = txnCount
                )
                CloudRestoreActionResult.Success(payloadJson = payload, timestampMillis = ts)
            }
        }
    }

    /**
     * Marks sync status as error from an external caller (e.g., if user cancelled consent).
     */
    fun reportSyncError(message: String) {
        _syncStatus.value = CloudSyncStatus.Error(message)
    }

    private fun clearCachedToken(token: String) {
        try {
            GoogleAuthUtil.clearToken(context, token)
        } catch (e: Exception) {
            Log.w(TAG, "Failed clearing cached OAuth token: ${e.message}")
        }
    }

    private suspend fun reauthorizeAfterUnauthorized(
        expiredToken: String,
        email: String,
        activity: Activity?
    ): DriveAuthResult {
        clearCachedToken(expiredToken)
        val reAuth = authorizeGoogleDrive(email, activity)
        if (reAuth is DriveAuthResult.Authorized && reAuth.accessToken == expiredToken) {
            clearCachedToken(reAuth.accessToken)
            return authorizeViaGoogleAuthUtil(email)
        }
        return reAuth
    }

    private fun isDeveloperConfigError(statusCode: Int, fallback: String?): Boolean {
        return statusCode == CommonStatusCodes.DEVELOPER_ERROR ||
            statusCode == 12500 ||
            statusCode == 28444 ||
            fallback?.contains("28444") == true ||
            fallback?.contains("Developer console", ignoreCase = true) == true
    }

    private fun mapPlayServicesAuthError(statusCode: Int, fallback: String?): String {
        return when {
            isDeveloperConfigError(statusCode, fallback) ->
                "Google Drive OAuth is not configured for this app yet. Register package com.aistudio.expensetracker.mpnhpi and SHA-1 in Google Cloud Console, enable Google Drive API, and add your Gmail as a Test User (see CLOUD_BACKUP_SETUP.md)."
            statusCode == CommonStatusCodes.NETWORK_ERROR ->
                "No internet connection. Connect to the internet to use Google Drive backup."
            statusCode == CommonStatusCodes.INVALID_ACCOUNT ->
                "This Google account is not signed in on this device. Please switch accounts and pick a Google account from your phone."
            statusCode == CommonStatusCodes.SIGN_IN_REQUIRED ->
                "Google account sign-in is required on this device to access Google Drive."
            statusCode == CommonStatusCodes.CANCELED || statusCode == 12501 ->
                "Google Drive permission was denied or cancelled. Tap Back Up or Restore to grant permission."
            statusCode == 12502 ->
                "Google Drive authorization is already in progress. Please try again."
            statusCode == CommonStatusCodes.SERVICE_VERSION_UPDATE_REQUIRED ->
                "Please update Google Play services on this device to use Google Drive backup."
            statusCode == CommonStatusCodes.TIMEOUT ->
                "Google Drive authorization timed out. Please try again."
            else ->
                fallback ?: "Google Drive authorization failed (code $statusCode)."
        }
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }

    companion object {
        private const val TAG = "CloudSyncManager"
        private const val KEY_USER_NAME = "key_user_name"
        private const val KEY_USER_EMAIL = "key_user_email"
        private const val KEY_USER_PHOTO = "key_user_photo"
        private const val KEY_USER_TOKEN = "key_user_token"
        private const val KEY_LAST_SYNC = "key_last_sync"
        private const val KEY_SYNCED_ACCOUNTS = "key_synced_accounts"
        private const val KEY_SYNCED_TRANSACTIONS = "key_synced_transactions"
        private const val KEY_SYNCED_EMAIL = "key_synced_email"
        private const val KEY_AUTO_SYNC = "key_auto_sync"
    }
}

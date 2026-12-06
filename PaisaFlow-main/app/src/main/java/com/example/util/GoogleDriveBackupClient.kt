package com.example.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

data class DriveBackupFileMetadata(
    val fileId: String,
    val name: String,
    val modifiedTimeMillis: Long?,
    val sizeBytes: Long
)

sealed class DriveUploadResult {
    data class Success(val fileId: String, val uploadedAtMillis: Long) : DriveUploadResult()
    data class Unauthorized(val message: String) : DriveUploadResult()
    data class Error(val message: String) : DriveUploadResult()
}

sealed class DriveDownloadResult {
    data class Success(val payloadJson: String, val metadata: DriveBackupFileMetadata) : DriveDownloadResult()
    object NotFound : DriveDownloadResult()
    data class Unauthorized(val message: String) : DriveDownloadResult()
    data class Error(val message: String) : DriveDownloadResult()
}

/**
 * REST client for reading and writing Paisa Flow's backup JSON in the user's
 * private Google Drive App Data folder (`spaces=appDataFolder`).
 */
class GoogleDriveBackupClient(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val baseUrl: String = DEFAULT_BASE_URL
) {

    private sealed class FindResult {
        data class Found(val metadata: DriveBackupFileMetadata?) : FindResult()
        data class Unauthorized(val message: String) : FindResult()
        data class Error(val message: String) : FindResult()
    }

    suspend fun uploadBackup(accessToken: String, payloadJson: String): DriveUploadResult =
        withContext(Dispatchers.IO) {
            try {
                when (val existing = findLatestBackupInternal(accessToken)) {
                    is FindResult.Unauthorized -> DriveUploadResult.Unauthorized(existing.message)
                    is FindResult.Error -> DriveUploadResult.Error(existing.message)
                    is FindResult.Found -> {
                        if (existing.metadata != null) {
                            updateExistingFile(accessToken, existing.metadata, payloadJson)
                        } else {
                            createNewFile(accessToken, payloadJson)
                        }
                    }
                }
            } catch (e: IOException) {
                DriveUploadResult.Error("Network error while uploading backup: ${e.localizedMessage ?: "Check connection"}")
            } catch (e: Exception) {
                DriveUploadResult.Error(e.localizedMessage ?: "Failed to upload backup to Google Drive")
            }
        }

    suspend fun downloadLatestBackup(accessToken: String): DriveDownloadResult =
        withContext(Dispatchers.IO) {
            try {
                when (val existing = findLatestBackupInternal(accessToken)) {
                    is FindResult.Unauthorized -> DriveDownloadResult.Unauthorized(existing.message)
                    is FindResult.Error -> DriveDownloadResult.Error(existing.message)
                    is FindResult.Found -> {
                        val metadata = existing.metadata ?: return@withContext DriveDownloadResult.NotFound
                        val url = "$baseUrl/drive/v3/files/${metadata.fileId}".toHttpUrl()
                            .newBuilder()
                            .addQueryParameter("alt", "media")
                            .build()
                        val request = Request.Builder()
                            .url(url)
                            .header("Authorization", "Bearer $accessToken")
                            .get()
                            .build()

                        httpClient.newCall(request).execute().use { response ->
                            val bodyText = response.body?.string().orEmpty()
                            when {
                                response.code == 401 -> DriveDownloadResult.Unauthorized("Google Drive session expired.")
                                response.code == 403 && isInsufficientScopeError(bodyText) ->
                                    DriveDownloadResult.Unauthorized("Google Drive permission is missing or expired. Re-authorize Google Drive access.")
                                response.code == 404 -> DriveDownloadResult.NotFound
                                !response.isSuccessful -> DriveDownloadResult.Error(
                                    extractDriveErrorMessage(response.code, bodyText)
                                )
                                bodyText.isBlank() -> DriveDownloadResult.Error("Downloaded backup file from Google Drive was empty.")
                                else -> DriveDownloadResult.Success(bodyText, metadata)
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                DriveDownloadResult.Error("Network error while downloading backup: ${e.localizedMessage ?: "Check connection"}")
            } catch (e: Exception) {
                DriveDownloadResult.Error(e.localizedMessage ?: "Failed to download backup from Google Drive")
            }
        }

    suspend fun findLatestBackupMetadata(accessToken: String): Result<DriveBackupFileMetadata?> =
        withContext(Dispatchers.IO) {
            when (val res = findLatestBackupInternal(accessToken)) {
                is FindResult.Found -> Result.success(res.metadata)
                is FindResult.Unauthorized -> Result.failure(IllegalStateException(res.message))
                is FindResult.Error -> Result.failure(IllegalStateException(res.message))
            }
        }

    private fun findLatestBackupInternal(accessToken: String): FindResult {
        val url = "$baseUrl/drive/v3/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter("spaces", "appDataFolder")
            .addQueryParameter(
                "q",
                "(name = '$BACKUP_FILE_NAME' or name = '$LEGACY_BACKUP_FILE_NAME') and trashed = false"
            )
            .addQueryParameter("fields", "files(id,name,modifiedTime,size)")
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("pageSize", "10")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (response.code == 401) {
                    return FindResult.Unauthorized("Google Drive authorization expired.")
                }
                if (response.code == 403 && isInsufficientScopeError(bodyText)) {
                    return FindResult.Unauthorized("Google Drive permission is missing or expired. Re-authorize Google Drive access.")
                }
                if (!response.isSuccessful) {
                    return FindResult.Error(extractDriveErrorMessage(response.code, bodyText))
                }
                val root = JSONObject(bodyText)
                val files = root.optJSONArray("files")
                if (files == null || files.length() == 0) {
                    return FindResult.Found(null)
                }
                val first = (0 until files.length())
                    .map { files.getJSONObject(it) }
                    .maxByOrNull { parseRfc3339Millis(it.optString("modifiedTime")) ?: 0L }
                    ?: return FindResult.Found(null)
                val fileId = first.optString("id")
                if (fileId.isBlank()) {
                    return FindResult.Found(null)
                }
                val metadata = DriveBackupFileMetadata(
                    fileId = fileId,
                    name = first.optString("name", BACKUP_FILE_NAME),
                    modifiedTimeMillis = parseRfc3339Millis(first.optString("modifiedTime")),
                    sizeBytes = first.optString("size").toLongOrNull() ?: 0L
                )
                FindResult.Found(metadata)
            }
        } catch (e: IOException) {
            FindResult.Error("Network error connecting to Google Drive: ${e.localizedMessage ?: "Check connection"}")
        } catch (e: Exception) {
            FindResult.Error(e.localizedMessage ?: "Failed to query Google Drive")
        }
    }

    private fun createNewFile(accessToken: String, payloadJson: String): DriveUploadResult {
        val boundary = "paisa_flow_${UUID.randomUUID().toString().replace("-", "")}" 
        val metadataJson = JSONObject().apply {
            put("name", BACKUP_FILE_NAME)
            put("parents", org.json.JSONArray().put("appDataFolder"))
            put("mimeType", JSON_MIME_TYPE)
        }.toString()

        val multipartPayload = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadataJson).append("\r\n")
            append("--").append(boundary).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(payloadJson).append("\r\n")
            append("--").append(boundary).append("--")
        }

        val url = "$baseUrl/upload/drive/v3/files".toHttpUrl()
            .newBuilder()
            .addQueryParameter("uploadType", "multipart")
            .addQueryParameter("fields", "id,modifiedTime")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .post(multipartPayload.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
            .build()

        return executeUploadCall(request)
    }

    private fun updateExistingFile(
        accessToken: String,
        metadata: DriveBackupFileMetadata,
        payloadJson: String
    ): DriveUploadResult {
        val isLegacyName = metadata.name != BACKUP_FILE_NAME
        val urlBuilder = "$baseUrl/upload/drive/v3/files/${metadata.fileId}".toHttpUrl().newBuilder()
            .addQueryParameter("uploadType", if (isLegacyName) "multipart" else "media")
            .addQueryParameter("fields", "id,name,modifiedTime")

        val requestBody = if (isLegacyName) {
            // Rename the legacy Drive backup and replace its contents in one update.
            val boundary = "paisa_flow_${UUID.randomUUID().toString().replace("-", "")}" 
            val metadataJson = JSONObject().put("name", BACKUP_FILE_NAME).toString()
            val multipartPayload = buildString {
                append("--").append(boundary).append("\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadataJson).append("\r\n")
                append("--").append(boundary).append("\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(payloadJson).append("\r\n")
                append("--").append(boundary).append("--")
            }
            multipartPayload.toRequestBody("multipart/related; boundary=$boundary".toMediaType())
        } else {
            payloadJson.toRequestBody("application/json; charset=UTF-8".toMediaType())
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("Authorization", "Bearer $accessToken")
            .patch(requestBody)
            .build()

        return executeUploadCall(request)
    }

    private fun executeUploadCall(request: Request): DriveUploadResult {
        httpClient.newCall(request).execute().use { response ->
            val bodyText = response.body?.string().orEmpty()
            if (response.code == 401) {
                return DriveUploadResult.Unauthorized("Google Drive authorization expired.")
            }
            if (response.code == 403 && isInsufficientScopeError(bodyText)) {
                return DriveUploadResult.Unauthorized("Google Drive permission is missing or expired. Re-authorize Google Drive access.")
            }
            if (!response.isSuccessful) {
                return DriveUploadResult.Error(extractDriveErrorMessage(response.code, bodyText))
            }
            val parsed = try {
                JSONObject(bodyText)
            } catch (_: Exception) {
                JSONObject()
            }
            val fileId = parsed.optString("id")
            val modifiedMillis = parseRfc3339Millis(parsed.optString("modifiedTime"))
                ?: System.currentTimeMillis()
            return DriveUploadResult.Success(fileId = fileId, uploadedAtMillis = modifiedMillis)
        }
    }

    private fun isInsufficientScopeError(bodyText: String): Boolean {
        if (bodyText.isBlank()) return false
        return try {
            val errorObj = JSONObject(bodyText).optJSONObject("error") ?: return false
            val errors = errorObj.optJSONArray("errors")
            if (errors != null) {
                for (i in 0 until errors.length()) {
                    val reason = errors.optJSONObject(i)?.optString("reason").orEmpty()
                    if (reason.equals("accessNotConfigured", ignoreCase = true) ||
                        reason.equals("serviceDisabled", ignoreCase = true) ||
                        reason.equals("storageQuotaExceeded", ignoreCase = true) ||
                        reason.equals("quotaExceeded", ignoreCase = true)
                    ) {
                        return false
                    }
                    if (reason.equals("insufficientPermissions", ignoreCase = true) ||
                        reason.equals("insufficientScopes", ignoreCase = true) ||
                        reason.equals("authError", ignoreCase = true)
                    ) {
                        return true
                    }
                }
            }
            val message = errorObj.optString("message").orEmpty()
            !message.contains("Drive API", ignoreCase = true) &&
                (message.contains("insufficient", ignoreCase = true) ||
                    message.contains("scope", ignoreCase = true) ||
                    message.contains("ACCESS_TOKEN_SCOPE_INSUFFICIENT", ignoreCase = true))
        } catch (_: Exception) {
            false
        }
    }

    private fun extractDriveErrorMessage(httpCode: Int, bodyText: String): String {
        val errorObj = try {
            JSONObject(bodyText).optJSONObject("error")
        } catch (_: Exception) {
            null
        }
        val apiMessage = errorObj?.optString("message").orEmpty()
        val firstReason = errorObj?.optJSONArray("errors")?.optJSONObject(0)?.optString("reason").orEmpty()
        return when {
            httpCode == 403 && (firstReason.equals("accessNotConfigured", ignoreCase = true) ||
                apiMessage.contains("Drive API", ignoreCase = true)) ->
                "Google Drive API is not enabled in Google Cloud Console for this app."
            httpCode == 403 ->
                "Google Drive access denied ($apiMessage). Re-authorize Google Drive permission."
            apiMessage.isNotBlank() ->
                "Google Drive error ($httpCode): $apiMessage"
            else ->
                "Google Drive request failed (HTTP $httpCode)"
        }
    }

    private fun parseRfc3339Millis(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = fmt.parse(value)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://www.googleapis.com"
        const val BACKUP_FILE_NAME = "paisa_flow_cloud_backup.json"
        const val LEGACY_BACKUP_FILE_NAME = "rupeevault_cloud_backup.json"
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        private const val JSON_MIME_TYPE = "application/json"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}

package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.model.Account
import com.example.data.model.AccountType
import com.example.data.model.Transaction
import com.example.data.model.TransactionType
import com.example.data.repository.ExpenseRepository
import com.example.util.CloudSyncManager
import com.example.util.CloudSyncStatus
import com.example.util.DriveDownloadResult
import com.example.util.DriveUploadResult
import com.example.util.GoogleDriveBackupClient
import com.example.util.LocalBackupManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudBackupTest {

  private class FakeDriveServerInterceptor : Interceptor {
    var storedFileId: String? = null
    var storedContent: String? = null
    var storedModifiedTime: String = "2026-11-30T15:30:00.000Z"
    var nextHttpErrorCode: Int? = null
    var nextHttpErrorBody: String? = null
    val recordedRequests = mutableListOf<String>()

    override fun intercept(chain: Interceptor.Chain): Response {
      val request = chain.request()
      val path = request.url.encodedPath
      val method = request.method
      recordedRequests.add("$method $path?${request.url.encodedQuery.orEmpty()}")

      nextHttpErrorCode?.let { code ->
        nextHttpErrorCode = null
        val errorBody = nextHttpErrorBody ?: """{"error":{"message":"Simulated error $code"}}"""
        nextHttpErrorBody = null
        return buildResponse(request, code, errorBody)
      }

      val auth = request.header("Authorization")
      if (auth != "Bearer valid-token") {
        return buildResponse(request, 401, """{"error":{"message":"Invalid Credentials"}}""")
      }

      return when {
        method == "GET" && path == "/drive/v3/files" -> {
          val json = if (storedFileId != null) {
            """{"files":[{"id":"$storedFileId","name":"rupeevault_cloud_backup.json","modifiedTime":"$storedModifiedTime","size":"${storedContent?.length ?: 0}"}]}"""
          } else {
            """{"files":[]}"""
          }
          buildResponse(request, 200, json)
        }
        method == "POST" && path == "/upload/drive/v3/files" -> {
          val buf = Buffer()
          request.body?.writeTo(buf)
          val rawMultipart = buf.readUtf8()
          // Extract second part JSON payload from multipart/related
          val parts = rawMultipart.split("\r\n\r\n")
          storedContent = parts.lastOrNull()?.substringBefore("\r\n--") ?: ""
          storedFileId = "drive-file-123"
          buildResponse(request, 200, """{"id":"drive-file-123","modifiedTime":"$storedModifiedTime"}""")
        }
        method == "PATCH" && path.startsWith("/upload/drive/v3/files/") -> {
          val buf = Buffer()
          request.body?.writeTo(buf)
          storedContent = buf.readUtf8()
          buildResponse(request, 200, """{"id":"$storedFileId","modifiedTime":"$storedModifiedTime"}""")
        }
        method == "GET" && path == "/drive/v3/files/$storedFileId" && request.url.queryParameter("alt") == "media" -> {
          buildResponse(request, 200, storedContent.orEmpty())
        }
        else -> buildResponse(request, 404, """{"error":{"message":"Not found"}}""")
      }
    }

    private fun buildResponse(request: okhttp3.Request, code: Int, body: String): Response {
      return Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message(if (code in 200..299) "OK" else "Error")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()
    }
  }

  @Test
  fun `drive client creates updates and downloads backup in appDataFolder`() = runBlocking {
    val fakeDrive = FakeDriveServerInterceptor()
    val client = GoogleDriveBackupClient(
      httpClient = OkHttpClient.Builder().addInterceptor(fakeDrive).build(),
      baseUrl = "https://mock.googleapis.com"
    )

    // Initially no backup exists
    val initialDownload = client.downloadLatestBackup("valid-token")
    assertTrue(initialDownload is DriveDownloadResult.NotFound)

    // First upload creates file in appDataFolder via POST multipart
    val payloadV1 = """{"accounts":[{"id":1,"name":"HDFC"}],"transactions":[]}"""
    val upload1 = client.uploadBackup("valid-token", payloadV1)
    assertTrue(upload1 is DriveUploadResult.Success)
    assertEquals("drive-file-123", (upload1 as DriveUploadResult.Success).fileId)
    assertTrue(fakeDrive.recordedRequests.any { it.startsWith("POST /upload/drive/v3/files") })

    // Second upload updates existing file via PATCH media
    val payloadV2 = """{"accounts":[{"id":1,"name":"HDFC"}],"transactions":[{"id":10,"accountId":1,"amount":250.0,"type":"DEBIT","category":"Food & Dining","timestamp":1780000000000}]}"""
    val upload2 = client.uploadBackup("valid-token", payloadV2)
    assertTrue(upload2 is DriveUploadResult.Success)
    assertTrue(fakeDrive.recordedRequests.any { it.startsWith("PATCH /upload/drive/v3/files/drive-file-123") })

    // Download returns latest content
    val download = client.downloadLatestBackup("valid-token")
    assertTrue(download is DriveDownloadResult.Success)
    val downloaded = (download as DriveDownloadResult.Success)
    assertEquals(payloadV2, downloaded.payloadJson)
    assertEquals("drive-file-123", downloaded.metadata.fileId)
  }

  @Test
  fun `drive client reports Unauthorized on 401`() = runBlocking {
    val fakeDrive = FakeDriveServerInterceptor()
    val client = GoogleDriveBackupClient(
      httpClient = OkHttpClient.Builder().addInterceptor(fakeDrive).build(),
      baseUrl = "https://mock.googleapis.com"
    )

    val upload = client.uploadBackup("expired-token", """{"accounts":[],"transactions":[]}""")
    assertTrue(upload is DriveUploadResult.Unauthorized)

    val download = client.downloadLatestBackup("expired-token")
    assertTrue(download is DriveDownloadResult.Unauthorized)
  }

  @Test
  fun `drive client treats 403 insufficientPermissions as Unauthorized and accessNotConfigured as Error`() = runBlocking {
    val fakeDrive = FakeDriveServerInterceptor()
    val client = GoogleDriveBackupClient(
      httpClient = OkHttpClient.Builder().addInterceptor(fakeDrive).build(),
      baseUrl = "https://mock.googleapis.com"
    )

    fakeDrive.nextHttpErrorCode = 403
    fakeDrive.nextHttpErrorBody = """{"error":{"code":403,"message":"Request had insufficient authentication scopes.","errors":[{"reason":"insufficientPermissions"}]}}"""
    val insufficientUpload = client.uploadBackup("valid-token", """{"accounts":[],"transactions":[]}""")
    assertTrue(insufficientUpload is DriveUploadResult.Unauthorized)

    fakeDrive.nextHttpErrorCode = 403
    fakeDrive.nextHttpErrorBody = """{"error":{"code":403,"message":"Google Drive API has not been used in project before or it is disabled.","errors":[{"reason":"accessNotConfigured"}]}}"""
    val disabledUpload = client.uploadBackup("valid-token", """{"accounts":[],"transactions":[]}""")
    assertTrue(disabledUpload is DriveUploadResult.Error)
    assertTrue((disabledUpload as DriveUploadResult.Error).message.contains("not enabled", ignoreCase = true))
  }

  @Test
  fun `cloud backup round-trip restores accounts and transactions into clean database`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val fakeDrive = FakeDriveServerInterceptor()
    val driveClient = GoogleDriveBackupClient(
      httpClient = OkHttpClient.Builder().addInterceptor(fakeDrive).build(),
      baseUrl = "https://mock.googleapis.com"
    )
    val syncManager = CloudSyncManager(context, driveClient)
    syncManager.signInWithSelectedAccount("test.user@gmail.com", "Test User")

    val accounts = listOf(
      Account(id = 7L, name = "ICICI Bank", type = AccountType.BANK, initialBalance = 12000.0, colorHex = "#B02A30")
    )
    val txns = listOf(
      Transaction(
        id = 42L,
        accountId = 7L,
        amount = 450.0,
        type = TransactionType.DEBIT,
        category = "Groceries",
        note = "Milk & fruits",
        timestamp = 1786963200000L
      )
    )
    val payload = LocalBackupManager.buildBackupJsonPayload(accounts, txns)

    val syncRes = syncManager.performCloudSync(
      accountsCount = accounts.size,
      transactionsCount = txns.size,
      payloadJson = payload,
      userEmail = "test.user@gmail.com",
      preauthorizedAccessToken = "valid-token"
    )
    assertTrue(syncRes is com.example.util.CloudBackupActionResult.Success)
    assertTrue(syncManager.syncStatus.value is CloudSyncStatus.Synced)

    // Restore into fresh in-memory DB
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = ExpenseRepository(db.accountDao(), db.transactionDao())
      val fetchRes = syncManager.fetchCloudBackup(
        email = "test.user@gmail.com",
        preauthorizedAccessToken = "valid-token"
      )
      assertTrue(fetchRes is com.example.util.CloudRestoreActionResult.Success)
      val downloadedJson = (fetchRes as com.example.util.CloudRestoreActionResult.Success).payloadJson
      val restoreResult = LocalBackupManager.restoreFromJsonString(downloadedJson, repo)

      assertTrue(restoreResult.success)
      assertEquals(1, restoreResult.accountsRestored)
      assertEquals(1, restoreResult.transactionsRestored)

      val restoredAccounts = repo.allAccountsOnce()
      val restoredTxns = repo.allTransactionsOnce()
      assertEquals(1, restoredAccounts.size)
      assertEquals("ICICI Bank", restoredAccounts[0].name)
      assertEquals(1, restoredTxns.size)
      assertEquals(450.0, restoredTxns[0].amount, 0.001)
      assertEquals(restoredAccounts[0].id, restoredTxns[0].accountId)
    } finally {
      db.close()
    }
  }

  @Test
  fun `performCloudSync fails without signed-in user and does not fake Synced status`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val syncManager = CloudSyncManager(context)
    syncManager.signOut()

    val res = syncManager.performCloudSync(
      accountsCount = 1,
      transactionsCount = 1,
      payloadJson = """{"accounts":[{"id":1,"name":"SBI"}],"transactions":[]}""",
      userEmail = null
    )
    assertTrue(res is com.example.util.CloudBackupActionResult.Error)
    assertFalse(syncManager.syncStatus.value is CloudSyncStatus.Synced)
    assertNotNull(syncManager.syncStatus.value as? CloudSyncStatus.Error)
  }

  @Test
  fun `fetchCloudBackup NotFound clears stale permission error status`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val fakeDrive = FakeDriveServerInterceptor()
    val driveClient = GoogleDriveBackupClient(
      httpClient = OkHttpClient.Builder().addInterceptor(fakeDrive).build(),
      baseUrl = "https://mock.googleapis.com"
    )
    val syncManager = CloudSyncManager(context, driveClient)
    syncManager.signInWithSelectedAccount("test.user@gmail.com", "Test User")
    syncManager.reportSyncError("Google Drive permission required. Tap Back Up or Restore to authorize.")
    assertTrue(syncManager.syncStatus.value is CloudSyncStatus.Error)

    val fetchRes = syncManager.fetchCloudBackup(
      email = "test.user@gmail.com",
      preauthorizedAccessToken = "valid-token"
    )
    assertTrue(fetchRes is com.example.util.CloudRestoreActionResult.NotFound)
    assertTrue(syncManager.syncStatus.value is CloudSyncStatus.Idle)
  }

  @Test
  fun `extractDriveAuthResultFromFallbackIntent returns Denied when cancelled`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val syncManager = CloudSyncManager(context)
    val res = syncManager.extractDriveAuthResultFromFallbackIntent(
      email = "test.user@gmail.com",
      resultCode = android.app.Activity.RESULT_CANCELED
    )
    assertTrue(res is com.example.util.DriveIntentAuthResult.Denied)
  }
}

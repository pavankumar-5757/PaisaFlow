package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.AccountWithBalance
import com.example.data.model.TransactionWithAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExcelExportManager {

    private val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
    private val fileTimestampFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH)

    /**
     * Creates a multi-sheet Microsoft Excel Workbook (.xlsx) file in the app's cache directory.
     * Sheet 1: Bank Accounts Summary
     * Sheet 2: Transactions Statement
     */
    suspend fun generateExcelWorkbook(
        context: Context,
        accounts: List<AccountWithBalance>,
        transactions: List<TransactionWithAccount>,
        accountFilterName: String? = null,
        dateRangeLabel: String? = null
    ): File = withContext(Dispatchers.IO) {
        val timestamp = fileTimestampFormat.format(Date())
        val filename = if (accountFilterName.isNullOrBlank()) {
            "RupeeVault_Statement_$timestamp.xlsx"
        } else {
            val safeName = accountFilterName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            "RupeeVault_${safeName}_$timestamp.xlsx"
        }

        val cacheDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outputFile = File(cacheDir, filename)

        FileOutputStream(outputFile).use { fos ->
            ZipOutputStream(fos).use { zos ->
                // 1. [Content_Types].xml
                addZipEntry(zos, "[Content_Types].xml", buildContentTypesXml())

                // 2. _rels/.rels
                addZipEntry(zos, "_rels/.rels", buildRootRelsXml())

                // 3. xl/workbook.xml
                addZipEntry(zos, "xl/workbook.xml", buildWorkbookXml())

                // 4. xl/_rels/workbook.xml.rels
                addZipEntry(zos, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml())

                // 5. xl/styles.xml
                addZipEntry(zos, "xl/styles.xml", buildStylesXml())

                // 6. xl/worksheets/sheet1.xml (Accounts Summary)
                addZipEntry(zos, "xl/worksheets/sheet1.xml", buildAccountsSheetXml(accounts))

                // 7. xl/worksheets/sheet2.xml (Transactions Statement)
                addZipEntry(zos, "xl/worksheets/sheet2.xml", buildTransactionsSheetXml(transactions, accountFilterName, dateRangeLabel))
            }
        }

        outputFile
    }

    /**
     * Generates a standard UTF-8 CSV statement with BOM for quick opening in spreadsheets.
     */
    suspend fun generateCsvStatement(
        context: Context,
        transactions: List<TransactionWithAccount>,
        accountFilterName: String? = null,
        dateRangeLabel: String? = null
    ): File = withContext(Dispatchers.IO) {
        val timestamp = fileTimestampFormat.format(Date())
        val filename = if (accountFilterName.isNullOrBlank()) {
            "RupeeVault_Transactions_$timestamp.csv"
        } else {
            val safeName = accountFilterName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            "RupeeVault_${safeName}_$timestamp.csv"
        }

        val cacheDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outputFile = File(cacheDir, filename)

        FileOutputStream(outputFile).use { fos ->
            // Write UTF-8 BOM so Excel displays characters correctly
            fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            val sb = StringBuilder()
            if (!dateRangeLabel.isNullOrBlank()) {
                sb.append("# Statement Period: $dateRangeLabel\n")
            }
            sb.append("Transaction ID,Date & Time,Account / Bank,Type,Category,Amount (INR),Note / Description\n")

            transactions.forEach { txnWithAcc ->
                val txn = txnWithAcc.transaction
                val dateStr = dateFormat.format(Date(txn.timestamp))
                val accName = escapeCsv(txnWithAcc.accountName)
                val type = txn.type.name
                val category = escapeCsv(txn.category)
                val amount = String.format(Locale.US, "%.2f", txn.amount)
                val note = escapeCsv(txn.note.ifBlank { "N/A" })

                sb.append("${txn.id},\"$dateStr\",$accName,$type,$category,$amount,$note\n")
            }

            fos.write(sb.toString().toByteArray(Charsets.UTF_8))
        }

        outputFile
    }

    /**
     * Saves the exported file to the user's public Downloads directory.
     */
    suspend fun saveToDownloads(context: Context, sourceFile: File, mimeType: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, sourceFile.name)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/RupeeVault")
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                        ?: return@withContext false

                    resolver.openOutputStream(uri)?.use { outputStream ->
                        sourceFile.inputStream().use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    } ?: return@withContext false
                    true
                } else {
                    val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    val targetDir = File(publicDir, "RupeeVault").apply { mkdirs() }
                    val targetFile = File(targetDir, sourceFile.name)
                    sourceFile.copyTo(targetFile, overwrite = true)
                    true
                }
            } catch (e: Exception) {
                android.util.Log.e("ExcelExportManager", "Failed to save file to Downloads", e)
                false
            }
        }

    /**
     * Shares or opens the exported file using Android FileProvider.
     */
    fun shareFile(context: Context, file: File, mimeType: String, title: String = "Share Financial Statement") {
        try {
            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, file)

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                putExtra(Intent.EXTRA_TEXT, "Exported financial statement from RupeeVault.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(shareIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (e: Exception) {
            Toast.makeText(context, "Error sharing file: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addZipEntry(zos: ZipOutputStream, entryName: String, content: String) {
        zos.putNextEntry(ZipEntry(entryName))
        val bytes = content.toByteArray(Charsets.UTF_8)
        zos.write(bytes, 0, bytes.size)
        zos.closeEntry()
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }

    private fun escapeXml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    // --- OpenXML Template Builders ---

    private fun buildContentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun buildRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun buildWorkbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun buildWorkbookXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Bank Accounts" sheetId="1" r:id="rId1"/>
    <sheet name="Transactions Statement" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="3">
    <font><sz val="11"/><name val="Segoe UI"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Segoe UI"/></font>
    <font><b/><sz val="14"/><color rgb="FF003366"/><name val="Segoe UI"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF003366"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFCBD5E1"/></left>
      <right style="thin"><color rgb="FFCBD5E1"/></right>
      <top style="thin"><color rgb="FFCBD5E1"/></top>
      <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="4">
    <!-- 0: Regular cell -->
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0"/>
    <!-- 1: Table Header (Navy fill, bold white font) -->
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <!-- 2: Currency/Number cell -->
    <xf numFmtId="2" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1"/>
    <!-- 3: Big Title -->
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
</styleSheet>"""

    private fun buildAccountsSheetXml(accounts: List<AccountWithBalance>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <cols>
    <col min="1" max="1" width="6"/>
    <col min="2" max="2" width="28"/>
    <col min="3" max="3" width="18"/>
    <col min="4" max="4" width="20"/>
    <col min="5" max="5" width="20"/>
  </cols>
  <sheetData>
""")

        // Row 1: Title
        sb.append("""    <row r="1">
      <c r="A1" s="3" t="inlineStr"><is><t>RupeeVault - Bank Accounts Overview</t></is></c>
    </row>
    <row r="2">
      <c r="A2" t="inlineStr"><is><t>Generated on: ${escapeXml(dateFormat.format(Date()))}</t></is></c>
    </row>
""")

        // Row 4: Header
        sb.append("""    <row r="4">
      <c r="A4" s="1" t="inlineStr"><is><t>#</t></is></c>
      <c r="B4" s="1" t="inlineStr"><is><t>Bank / Account Name</t></is></c>
      <c r="C4" s="1" t="inlineStr"><is><t>Account Type</t></is></c>
      <c r="D4" s="1" t="inlineStr"><is><t>Initial Balance (INR)</t></is></c>
      <c r="E4" s="1" t="inlineStr"><is><t>Current Balance (INR)</t></is></c>
    </row>
""")

        var rowIndex = 5
        var totalBal = 0.0
        accounts.forEachIndexed { index, item ->
            val acc = item.account
            totalBal += item.currentBalance
            sb.append("""    <row r="$rowIndex">
      <c r="A$rowIndex" s="0"><v>${index + 1}</v></c>
      <c r="B$rowIndex" s="0" t="inlineStr"><is><t>${escapeXml(acc.name)}</t></is></c>
      <c r="C$rowIndex" s="0" t="inlineStr"><is><t>${escapeXml(acc.type.name)}</t></is></c>
      <c r="D$rowIndex" s="2"><v>${String.format(Locale.US, "%.2f", acc.initialBalance)}</v></c>
      <c r="E$rowIndex" s="2"><v>${String.format(Locale.US, "%.2f", item.currentBalance)}</v></c>
    </row>
""")
            rowIndex++
        }

        // Total Row
        sb.append("""    <row r="$rowIndex">
      <c r="A$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="B$rowIndex" s="1" t="inlineStr"><is><t>TOTAL VAULT BALANCE</t></is></c>
      <c r="C$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="D$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="E$rowIndex" s="1"><v>${String.format(Locale.US, "%.2f", totalBal)}</v></c>
    </row>
""")

        sb.append("""  </sheetData>
</worksheet>""")
        return sb.toString()
    }

    private fun buildTransactionsSheetXml(
        transactions: List<TransactionWithAccount>,
        accountFilterName: String?,
        dateRangeLabel: String? = null
    ): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <cols>
    <col min="1" max="1" width="10"/>
    <col min="2" max="2" width="24"/>
    <col min="3" max="3" width="26"/>
    <col min="4" max="4" width="14"/>
    <col min="5" max="5" width="20"/>
    <col min="6" max="6" width="18"/>
    <col min="7" max="7" width="36"/>
  </cols>
  <sheetData>
""")

        val scopeTitle = if (accountFilterName.isNullOrBlank()) "All Accounts" else accountFilterName
        val periodInfo = if (!dateRangeLabel.isNullOrBlank()) " | Period: $dateRangeLabel" else ""
        sb.append("""    <row r="1">
      <c r="A1" s="3" t="inlineStr"><is><t>RupeeVault - Transaction Statement</t></is></c>
    </row>
    <row r="2">
      <c r="A2" t="inlineStr"><is><t>Scope: ${escapeXml(scopeTitle)}${escapeXml(periodInfo)} | Generated: ${escapeXml(dateFormat.format(Date()))}</t></is></c>
    </row>
""")

        // Header
        sb.append("""    <row r="4">
      <c r="A4" s="1" t="inlineStr"><is><t>TXN ID</t></is></c>
      <c r="B4" s="1" t="inlineStr"><is><t>Date &amp; Time</t></is></c>
      <c r="C4" s="1" t="inlineStr"><is><t>Account / Bank</t></is></c>
      <c r="D4" s="1" t="inlineStr"><is><t>Type</t></is></c>
      <c r="E4" s="1" t="inlineStr"><is><t>Category</t></is></c>
      <c r="F4" s="1" t="inlineStr"><is><t>Amount (INR)</t></is></c>
      <c r="G4" s="1" t="inlineStr"><is><t>Note / Remarks</t></is></c>
    </row>
""")

        var rowIndex = 5
        var totalCredit = 0.0
        var totalDebit = 0.0

        transactions.forEach { item ->
            val txn = item.transaction
            val dateStr = dateFormat.format(Date(txn.timestamp))
            if (txn.type.name == "CREDIT") totalCredit += txn.amount else totalDebit += txn.amount

            sb.append("""    <row r="$rowIndex">
      <c r="A$rowIndex" s="0"><v>${txn.id}</v></c>
      <c r="B$rowIndex" s="0" t="inlineStr"><is><t>${escapeXml(dateStr)}</t></is></c>
      <c r="C$rowIndex" s="0" t="inlineStr"><is><t>${escapeXml(item.accountName)}</t></is></c>
      <c r="D$rowIndex" s="0" t="inlineStr"><is><t>${escapeXml(txn.type.name)}</t></is></c>
      <c r="E$rowIndex" s="0" t="inlineStr"><is><t>${escapeXml(txn.category)}</t></is></c>
      <c r="F$rowIndex" s="2"><v>${String.format(Locale.US, "%.2f", txn.amount)}</v></c>
      <c r="G$rowIndex" s="0" t="inlineStr"><is><t>${escapeXml(txn.note.ifBlank { "-" })}</t></is></c>
    </row>
""")
            rowIndex++
        }

        // Summary Rows
        sb.append("""    <row r="$rowIndex">
      <c r="A$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="B$rowIndex" s="1" t="inlineStr"><is><t>TOTAL CREDITS (INCOME)</t></is></c>
      <c r="C$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="D$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="E$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="F$rowIndex" s="1"><v>${String.format(Locale.US, "%.2f", totalCredit)}</v></c>
      <c r="G$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
    </row>
""")
        rowIndex++
        sb.append("""    <row r="$rowIndex">
      <c r="A$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="B$rowIndex" s="1" t="inlineStr"><is><t>TOTAL DEBITS (EXPENSES)</t></is></c>
      <c r="C$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="D$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="E$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
      <c r="F$rowIndex" s="1"><v>${String.format(Locale.US, "%.2f", totalDebit)}</v></c>
      <c r="G$rowIndex" s="1" t="inlineStr"><is><t></t></is></c>
    </row>
""")

        sb.append("""  </sheetData>
</worksheet>""")
        return sb.toString()
    }
}

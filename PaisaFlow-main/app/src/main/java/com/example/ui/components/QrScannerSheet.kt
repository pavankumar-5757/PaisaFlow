package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.AccountType
import com.example.data.model.AccountWithBalance
import com.example.data.model.CategoryConstants
import com.example.data.model.PaymentAppConstants
import com.example.data.model.PaymentAppInfo
import com.example.data.model.PredefinedBanks
import com.example.data.model.TransactionType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.util.CategorySuggestion
import com.example.util.CurrencyUtils
import com.example.util.GeminiCategorySuggester
import com.example.util.QrDecoder
import com.example.util.UpiPaymentDetails
import com.example.util.UpiQrParser
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ScannerStage {
    SCANNING,
    PAYMENT_DETAILS,
    AWAITING_CONFIRMATION,
    PAYMENT_SUCCESS
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QrScannerSheet(
    accounts: List<AccountWithBalance>,
    onDismiss: () -> Unit,
    onPaymentCompleted: (
        accountId: Long,
        amount: Double,
        category: String,
        note: String,
        paymentApp: String,
        receiptImageUri: String?,
        receiverContact: String
    ) -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val isImeVisible = WindowInsets.isImeVisible

    var stage by remember { mutableStateOf(ScannerStage.SCANNING) }
    var scannedDetails by remember { mutableStateOf<UpiPaymentDetails?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var paymentErrorMessage by remember { mutableStateOf<String?>(null) }

    // Payment Form States
    var selectedAccountId by remember {
        mutableLongStateOf(accounts.firstOrNull()?.account?.id ?: 0L)
    }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Food & Dining") }
    var selectedUpiApp by remember { mutableStateOf<PaymentAppInfo?>(null) }
    var upiIdOverride by remember { mutableStateOf("") }
    var isProcessingPayment by remember { mutableStateOf(false) }
    var didUpdateAccount by remember { mutableStateOf(true) }
    var launchedAppName by remember { mutableStateOf("UPI") }
    var submittedAmount by remember { mutableDoubleStateOf(0.0) }

    var aiSuggestedCategory by remember { mutableStateOf<CategorySuggestion?>(null) }
    var isAiSuggestingCategory by remember { mutableStateOf(false) }
    var userOverrodeCategory by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    fun triggerAiCategorization(force: Boolean = false) {
        val inputReason = noteText.ifBlank {
            listOfNotNull(scannedDetails?.transactionNote, scannedDetails?.payeeName).joinToString(" ").trim()
        }
        if (inputReason.isNotBlank() || force) {
            coroutineScope.launch {
                isAiSuggestingCategory = true
                val suggestion = GeminiCategorySuggester.suggestCategory(
                    merchantOrDescription = inputReason,
                    transactionType = TransactionType.DEBIT
                )
                aiSuggestedCategory = suggestion
                isAiSuggestingCategory = false
                if (suggestion.category.isNotBlank() && (!userOverrodeCategory || force)) {
                    selectedCategory = suggestion.category
                    if (force) userOverrodeCategory = false
                }
            }
        }
    }

    LaunchedEffect(noteText, scannedDetails) {
        val inputReason = noteText.ifBlank {
            listOfNotNull(scannedDetails?.transactionNote, scannedDetails?.payeeName).joinToString(" ").trim()
        }
        if (inputReason.isNotBlank()) {
            delay(300)
            triggerAiCategorization(force = false)
        }
    }

    // Photo picker launcher for scanning from gallery
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val qrText = QrDecoder.decodeUri(context, uri)
            if (qrText != null) {
                val parsed = UpiQrParser.parse(qrText)
                if (parsed != null) {
                    scannedDetails = parsed
                    upiIdOverride = parsed.upiId
                    amountText = parsed.initialAmount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
                    noteText = parsed.transactionNote ?: ""
                    scanError = null
                    paymentErrorMessage = null
                    stage = ScannerStage.PAYMENT_DETAILS
                } else {
                    scanError = "QR found but not a valid UPI format: $qrText"
                }
            } else {
                scanError = "No QR code detected in the selected image. Please try another image."
            }
        }
    }

    // Full-screen non-draggable Dialog: completely eliminates any slide-down-to-discard gesture
    // whether the software keyboard is open or closed. Only the top-right ✕ button can discard.
    Dialog(
        onDismissRequest = {
            // Disabled: sliding down, back press, or outside tap never discards.
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        BackHandler(enabled = true) {
            if (isImeVisible) {
                keyboardController?.hide()
                focusManager.clearFocus(force = true)
            } else {
                when (stage) {
                    ScannerStage.SCANNING, ScannerStage.PAYMENT_SUCCESS -> onDismiss()
                    ScannerStage.PAYMENT_DETAILS -> {
                        scannedDetails = null
                        stage = ScannerStage.SCANNING
                    }
                    ScannerStage.AWAITING_CONFIRMATION -> stage = ScannerStage.PAYMENT_DETAILS
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .testTag("qr_scanner_sheet"),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Pinned Sticky Header - Discard "X" button always in top right, aligned to clear the notch
                Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (stage) {
                                ScannerStage.SCANNING -> Icons.Default.QrCodeScanner
                                ScannerStage.PAYMENT_DETAILS -> Icons.Default.Payment
                                ScannerStage.AWAITING_CONFIRMATION -> Icons.Default.HourglassTop
                                ScannerStage.PAYMENT_SUCCESS -> Icons.Default.CheckCircle
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = when (stage) {
                                ScannerStage.SCANNING -> "Scan & Pay UPI QR"
                                ScannerStage.PAYMENT_DETAILS -> "UPI Payment Details"
                                ScannerStage.AWAITING_CONFIRMATION -> "Verify UPI Payment"
                                ScannerStage.PAYMENT_SUCCESS -> "Payment Completed"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (stage) {
                                ScannerStage.SCANNING -> "Point camera at any UPI QR code"
                                ScannerStage.PAYMENT_DETAILS -> "Choose amount and payment app"
                                ScannerStage.AWAITING_CONFIRMATION -> "Confirm if payment completed in $launchedAppName"
                                ScannerStage.PAYMENT_SUCCESS -> if (didUpdateAccount) "Transaction updated automatically" else "Paid without updating account"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_qr_scanner_btn")
                        .testTag("discard_scanner_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Discard transaction",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Scrollable Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                AnimatedContent(
                    targetState = stage,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "scanner_stage_transition"
                ) { currentStage ->
                when (currentStage) {
                    ScannerStage.SCANNING -> {
                        ScanningView(
                            onQrDetected = { qrString ->
                                val parsed = UpiQrParser.parse(qrString)
                                if (parsed != null) {
                                    scannedDetails = parsed
                                    upiIdOverride = parsed.upiId
                                    amountText = parsed.initialAmount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
                                    noteText = parsed.transactionNote ?: ""
                                    scanError = null
                                    paymentErrorMessage = null
                                    stage = ScannerStage.PAYMENT_DETAILS
                                } else {
                                    scanError = "Scanned text is not a UPI QR code. Please scan a valid merchant or UPI QR code."
                                }
                            },
                            onPickFromGallery = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            scanError = scanError,
                            onClearError = { scanError = null }
                        )
                    }

                    ScannerStage.PAYMENT_DETAILS -> {
                        val details = scannedDetails
                        if (details != null) {
                            PaymentDetailsView(
                                details = details,
                                accounts = accounts,
                                selectedAccountId = selectedAccountId,
                                onSelectAccount = { selectedAccountId = it },
                                amountText = amountText,
                                onAmountChange = { 
                                    amountText = it
                                    paymentErrorMessage = null
                                },
                                noteText = noteText,
                                onNoteChange = { noteText = it },
                                selectedCategory = selectedCategory,
                                onSelectCategory = { 
                                    selectedCategory = it
                                    userOverrodeCategory = true
                                },
                                aiSuggestedCategory = aiSuggestedCategory,
                                isAiSuggestingCategory = isAiSuggestingCategory,
                                onGeminiSuggestClick = { triggerAiCategorization(force = true) },
                                selectedUpiApp = selectedUpiApp,
                                onSelectUpiApp = { selectedUpiApp = it },
                                upiIdOverride = upiIdOverride,
                                onUpiIdOverrideChange = {
                                    upiIdOverride = it
                                    paymentErrorMessage = null
                                },
                                errorMessage = paymentErrorMessage,
                                onClearErrorMessage = { paymentErrorMessage = null },
                                isProcessing = isProcessingPayment,
                                onPayWithUpdateClick = {
                                    val amt = amountText.toDoubleOrNull() ?: 0.0
                                    val effectiveUpiId = if (upiIdOverride.isNotBlank()) upiIdOverride.trim() else details.upiId.trim()
                                    if (amt <= 0.0) {
                                        paymentErrorMessage = "Please enter an amount greater than ₹0."
                                        return@PaymentDetailsView
                                    }
                                    if (!details.isDirectUrlPayment && !effectiveUpiId.contains("@")) {
                                        paymentErrorMessage = "Please enter a valid UPI ID (e.g. name@bank)."
                                        return@PaymentDetailsView
                                    }

                                    isProcessingPayment = true
                                    didUpdateAccount = true
                                    val appName = selectedUpiApp?.name ?: "UPI"
                                    launchedAppName = appName
                                    submittedAmount = amt

                                    UpiQrParser.launchUpiPayment(
                                        context = context,
                                        details = details,
                                        amount = amt,
                                        note = noteText,
                                        packageName = selectedUpiApp?.packageName,
                                        overrideUpiId = if (upiIdOverride.isNotBlank()) upiIdOverride else null,
                                        onLaunched = {
                                            isProcessingPayment = false
                                            paymentErrorMessage = null
                                            stage = ScannerStage.AWAITING_CONFIRMATION
                                        },
                                        onError = { errMsg ->
                                            isProcessingPayment = false
                                            paymentErrorMessage = errMsg
                                        }
                                    )
                                },
                                onPayWithoutUpdateClick = {
                                    val amt = amountText.toDoubleOrNull() ?: 0.0
                                    val effectiveUpiId = if (upiIdOverride.isNotBlank()) upiIdOverride.trim() else details.upiId.trim()
                                    if (amt <= 0.0) {
                                        paymentErrorMessage = "Please enter an amount greater than ₹0."
                                        return@PaymentDetailsView
                                    }
                                    if (!details.isDirectUrlPayment && !effectiveUpiId.contains("@")) {
                                        paymentErrorMessage = "Please enter a valid UPI ID (e.g. name@bank)."
                                        return@PaymentDetailsView
                                    }

                                    isProcessingPayment = true
                                    didUpdateAccount = false
                                    val appName = selectedUpiApp?.name ?: "UPI"
                                    launchedAppName = appName
                                    submittedAmount = amt

                                    UpiQrParser.launchUpiPayment(
                                        context = context,
                                        details = details,
                                        amount = amt,
                                        note = noteText,
                                        packageName = selectedUpiApp?.packageName,
                                        overrideUpiId = if (upiIdOverride.isNotBlank()) upiIdOverride else null,
                                        onLaunched = {
                                            isProcessingPayment = false
                                            paymentErrorMessage = null
                                            stage = ScannerStage.AWAITING_CONFIRMATION
                                        },
                                        onError = { errMsg ->
                                            isProcessingPayment = false
                                            paymentErrorMessage = errMsg
                                        }
                                    )
                                }
                            )
                        }
                    }

                    ScannerStage.AWAITING_CONFIRMATION -> {
                        val details = scannedDetails
                        if (details != null) {
                            val effectiveUpiId = if (upiIdOverride.isNotBlank()) upiIdOverride.trim() else details.upiId.trim()
                            AwaitingConfirmationView(
                                payeeName = details.payeeName,
                                upiId = effectiveUpiId,
                                bankName = details.bankName,
                                amount = submittedAmount,
                                appName = launchedAppName,
                                didUpdateAccount = didUpdateAccount,
                                onConfirmSuccess = {
                                    if (didUpdateAccount) {
                                        onPaymentCompleted(
                                            selectedAccountId,
                                            submittedAmount,
                                            selectedCategory,
                                            "UPI Payment to ${details.payeeName} ($effectiveUpiId)" +
                                                    if (noteText.isNotBlank()) " - $noteText" else "",
                                            launchedAppName,
                                            null,
                                            "${details.payeeName} ($effectiveUpiId)"
                                        )
                                    }
                                    stage = ScannerStage.PAYMENT_SUCCESS
                                },
                                onPaymentFailed = {
                                    paymentErrorMessage = "Payment was not completed in $launchedAppName. Your account balance was not modified."
                                    stage = ScannerStage.PAYMENT_DETAILS
                                },
                                onRetryWithApp = { retryApp ->
                                    selectedUpiApp = retryApp
                                    val appName = retryApp?.name ?: "UPI"
                                    launchedAppName = appName
                                    isProcessingPayment = true
                                    UpiQrParser.launchUpiPayment(
                                        context = context,
                                        details = details,
                                        amount = submittedAmount,
                                        note = noteText,
                                        packageName = retryApp?.packageName,
                                        overrideUpiId = if (upiIdOverride.isNotBlank()) upiIdOverride else null,
                                        onLaunched = {
                                            isProcessingPayment = false
                                        },
                                        onError = { errMsg ->
                                            isProcessingPayment = false
                                            paymentErrorMessage = errMsg
                                            stage = ScannerStage.PAYMENT_DETAILS
                                        }
                                    )
                                },
                                onBackToDetails = {
                                    stage = ScannerStage.PAYMENT_DETAILS
                                }
                            )
                        }
                    }

                    ScannerStage.PAYMENT_SUCCESS -> {
                        val details = scannedDetails
                        val amt = submittedAmount
                        val account = accounts.find { it.account.id == selectedAccountId }?.account
                        val effectiveUpiId = if (upiIdOverride.isNotBlank()) upiIdOverride.trim() else details?.upiId ?: ""

                        PaymentSuccessView(
                            payeeName = details?.payeeName ?: "Payee",
                            upiId = effectiveUpiId,
                            bankName = details?.bankName ?: "Bank",
                            amount = amt,
                            accountName = account?.name ?: "Bank Account",
                            wasAccountUpdated = didUpdateAccount,
                            onDone = onDismiss
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
            }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScanningView(
    onQrDetected: (String) -> Unit,
    onPickFromGallery: () -> Unit,
    scanError: String?,
    onClearError: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (scanError != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = scanError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearError, modifier = Modifier.size(20.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Camera Viewfinder Box
        Box(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black)
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                .testTag("camera_viewfinder_box"),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                CameraPreviewView(onQrDetected = onQrDetected)
            } else {
                // Permission Request Box
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Camera Permission Required",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Enable camera to scan UPI QR codes in real time, or pick a QR image from your gallery",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Grant Camera Access")
                    }
                }
            }

            // Laser scanner animation overlay
            val infiniteTransition = rememberInfiniteTransition(label = "scan_laser")
            val laserOffset by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "laser_pos"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(2.dp)
                    .offset(y = ((laserOffset - 0.5f) * 220).dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color(0xFF00E676), Color.Transparent)
                        )
                    )
            )

            // Reticle corner accents
            Box(
                modifier = Modifier
                    .fillMaxSize(0.78f)
                    .border(1.5.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Single clean action: Pick QR Image from Gallery
        OutlinedButton(
            onClick = onPickFromGallery,
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .height(48.dp)
                .testTag("upload_qr_image_btn"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Pick QR Image from Gallery", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CameraPreviewView(
    onQrDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var isDetected by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Exception) {
            }
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        try {
                            if (!isDetected) {
                                val qr = QrDecoder.decodeImageProxy(imageProxy)
                                if (qr != null) {
                                    isDetected = true
                                    previewView.post {
                                        onQrDetected(qr)
                                    }
                                }
                            }
                        } finally {
                            imageProxy.close()
                        }
                    }

                    val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                } catch (exc: Exception) {
                    exc.printStackTrace()
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentDetailsView(
    details: UpiPaymentDetails,
    accounts: List<AccountWithBalance>,
    selectedAccountId: Long,
    onSelectAccount: (Long) -> Unit,
    amountText: String,
    onAmountChange: (String) -> Unit,
    noteText: String,
    onNoteChange: (String) -> Unit,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    aiSuggestedCategory: CategorySuggestion? = null,
    isAiSuggestingCategory: Boolean = false,
    onGeminiSuggestClick: () -> Unit = {},
    selectedUpiApp: PaymentAppInfo?,
    onSelectUpiApp: (PaymentAppInfo?) -> Unit,
    upiIdOverride: String,
    onUpiIdOverrideChange: (String) -> Unit,
    errorMessage: String?,
    onClearErrorMessage: () -> Unit,
    isProcessing: Boolean,
    onPayWithUpdateClick: () -> Unit,
    onPayWithoutUpdateClick: () -> Unit
) {
    val context = LocalContext.current
    var isEditingUpiId by remember { mutableStateOf(details.upiId.isBlank()) }
    val effectiveUpiId = if (upiIdOverride.isNotBlank()) upiIdOverride else details.upiId
    val installedApps = remember(context) { PaymentAppConstants.getInstalledUpiApps(context) }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Error banner if any error occurred during launch or validation
        if (errorMessage != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClearErrorMessage,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Scanned Payee Identity Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("scanned_payee_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Recipient Bank / Account Badge
                    val matchedBank = PredefinedBanks.findByName(details.bankName ?: "")
                    if (matchedBank != null) {
                        BankLogoView(bank = matchedBank, size = 44.dp)
                    } else {
                        AccountBrandBadge(
                            accountName = details.bankName ?: details.payeeName,
                            accountType = AccountType.BANK,
                            colorHex = "#1E88E5",
                            size = 44.dp,
                            showUserIndicator = false
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = details.payeeName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Default.Verified,
                                contentDescription = "Verified Payee",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = details.bankName ?: "UPI Verified Account",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (effectiveUpiId.isNotBlank()) effectiveUpiId else "No UPI ID detected",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (effectiveUpiId.isNotBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            TextButton(
                                onClick = { isEditingUpiId = !isEditingUpiId },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                modifier = Modifier.height(24.dp)
                            ) {
                                Text(
                                    text = if (isEditingUpiId) "Done" else "Edit",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (isEditingUpiId || effectiveUpiId.isBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = upiIdOverride,
                        onValueChange = onUpiIdOverrideChange,
                        label = { Text("Recipient UPI ID (VPA)") },
                        placeholder = { Text("e.g. merchant@okhdfcbank") },
                        singleLine = true,
                        isError = upiIdOverride.isNotBlank() && !upiIdOverride.contains("@"),
                        supportingText = {
                            if (upiIdOverride.isNotBlank() && !upiIdOverride.contains("@")) {
                                Text("Must include '@' (e.g. username@bank)", color = MaterialTheme.colorScheme.error)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upi_id_override_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Select Account to Pay From (Relevant Bank Account)
        Text(
            text = "Pay From Account",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            accounts.forEach { accWithBal ->
                val acc = accWithBal.account
                val isSelected = selectedAccountId == acc.id
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectAccount(acc.id) },
                    leadingIcon = {
                        AccountBrandBadge(
                            accountName = acc.name,
                            accountType = acc.type,
                            colorHex = acc.colorHex,
                            size = 18.dp,
                            showUserIndicator = false
                        )
                    },
                    label = {
                        Text(
                            text = "${acc.name} (${CurrencyUtils.formatInr(accWithBal.currentBalance, showDecimals = false)})",
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("pay_from_account_${acc.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Payment Amount Input
        Text(
            text = "Payment Amount",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = amountText,
            onValueChange = { input ->
                if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                    onAmountChange(input)
                }
            },
            prefix = {
                Text(
                    "₹ ",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = ExpenseRed
                )
            },
            placeholder = { Text("0.00") },
            textStyle = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("upi_amount_input"),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ExpenseRed,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        // Quick amount options
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Preset amounts: 100, 200, 500, 1000, 2000
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(100, 200, 500, 1000, 2000).forEach { preset ->
                    Surface(
                        onClick = { onAmountChange(preset.toString()) },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Text(
                            text = "₹$preset",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            // Incremental additions: +100, +250, +500
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(100.0, 250.0, 500.0).forEach { quickAmt ->
                    Surface(
                        onClick = {
                            val current = amountText.toDoubleOrNull() ?: 0.0
                            val newTotal = current + quickAmt
                            onAmountChange(if (newTotal % 1.0 == 0.0) newTotal.toInt().toString() else newTotal.toString())
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                        )
                    ) {
                        Text(
                            text = "+₹${quickAmt.toInt()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Preferred UPI App selection
        Text(
            text = "Open Through UPI App",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Option 1: Any installed app (Default Chooser)
            FilterChip(
                selected = selectedUpiApp == null,
                onClick = { onSelectUpiApp(null) },
                label = { Text("System Chooser (All Apps)", style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("upi_app_any")
            )

            // Installed & popular apps
            installedApps.forEach { app ->
                val isSelected = selectedUpiApp?.name == app.name
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        onSelectUpiApp(if (isSelected) null else app)
                    },
                    leadingIcon = if (app.isInstalled) {
                        {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(IncomeGreen, CircleShape)
                            )
                        }
                    } else null,
                    label = {
                        Text(
                            text = if (app.isInstalled) "${app.name} • Ready" else app.name,
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier.testTag("upi_app_${app.name}")
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Reason of Payment / Description
        OutlinedTextField(
            value = noteText,
            onValueChange = onNoteChange,
            label = { Text("Reason of Payment / Description") },
            placeholder = { Text("e.g. Food, Dinner with friends, Swiggy, Groceries, Uber, Rent") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                keyboardType = KeyboardType.Text,
                autoCorrectEnabled = true
            ),
            trailingIcon = {
                if (noteText.isNotBlank()) {
                    IconButton(
                        onClick = { onNoteChange("") },
                        modifier = Modifier.testTag("upi_clear_note_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear Note",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("upi_note_input"),
            shape = RoundedCornerShape(12.dp)
        )

        // Prominent AI Categorization banner when suggestion is available
        if (aiSuggestedCategory != null) {
            val sug = aiSuggestedCategory
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .testTag("upi_ai_categorized_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-categorized as: ${sug.category}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Confidence: ${sug.confidence} • ${if (sug.isAiGenerated) "Gemini AI" else "Smart Suggester"}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    if (selectedCategory != sug.category) {
                        TextButton(
                            onClick = { onSelectCategory(sug.category) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Apply", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Transaction Category Header with Gemini Action
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !isAiSuggestingCategory) { onGeminiSuggestClick() }
                    .background(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("upi_ai_suggest_category_btn")
            ) {
                if (isAiSuggestingCategory) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Gemini Auto-Categorize",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = if (isAiSuggestingCategory) "Categorizing..." else "Gemini Suggest",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CategoryConstants.expenseCategories.forEach { cat ->
                val isSelected = selectedCategory == cat.name
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategory(cat.name) },
                    label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("upi_category_${cat.id}")
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Two Payment Options: Pay with update AND Pay without update
        val parsedAmt = amountText.toDoubleOrNull() ?: 0.0
        val targetAppLabel = selectedUpiApp?.name?.let { " via $it" } ?: ""
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onPayWithUpdateClick,
                enabled = parsedAmt > 0 && !isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pay_with_update_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (parsedAmt > 0) "Pay$targetAppLabel & Record (${CurrencyUtils.formatInr(parsedAmt)})" else "Pay$targetAppLabel & Record",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            OutlinedButton(
                onClick = onPayWithoutUpdateClick,
                enabled = parsedAmt > 0 && !isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pay_without_update_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (parsedAmt > 0) "Pay$targetAppLabel only (${CurrencyUtils.formatInr(parsedAmt)})" else "Pay$targetAppLabel only",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AwaitingConfirmationView(
    payeeName: String,
    upiId: String,
    bankName: String?,
    amount: Double,
    appName: String,
    didUpdateAccount: Boolean,
    onConfirmSuccess: () -> Unit,
    onPaymentFailed: () -> Unit,
    onRetryWithApp: (PaymentAppInfo?) -> Unit,
    onBackToDetails: () -> Unit
) {
    val context = LocalContext.current
    val installedApps = remember(context) { PaymentAppConstants.getInstalledUpiApps(context) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Status Radar
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Sync,
                contentDescription = "Awaiting status",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Payment Opened via $appName",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Did you complete the payment of ${CurrencyUtils.formatInr(amount)} in $appName?",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Receipt preview card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Payee:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(payeeName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("UPI ID:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(upiId, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Amount:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(CurrencyUtils.formatInr(amount), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ExpenseRed)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Account Sync:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (didUpdateAccount) "Will record as expense" else "Skip account balance deduction",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Two Big Interactive Decision Buttons
        Button(
            onClick = onConfirmSuccess,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("confirm_payment_success_btn"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = IncomeGreen,
                contentColor = Color.White
            )
        ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "Yes, Payment Completed",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onPaymentFailed,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("report_payment_failed_btn"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            ),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            )
        ) {
            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "Payment Failed or Cancelled",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Quick Retry With Different App
        Text(
            text = "Didn't work? Try another UPI app:",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            installedApps.take(4).forEach { app ->
                OutlinedButton(
                    onClick = { onRetryWithApp(app) },
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Try ${app.shortName}", style = MaterialTheme.typography.labelSmall)
                }
            }
            OutlinedButton(
                onClick = { onRetryWithApp(null) },
                modifier = Modifier.height(36.dp),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("All Apps", style = MaterialTheme.typography.labelSmall)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(
            onClick = onBackToDetails,
            modifier = Modifier.testTag("back_to_payment_details_btn")
        ) {
            Text("Edit Amount or Payee Details", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PaymentSuccessView(
    payeeName: String,
    upiId: String,
    bankName: String,
    amount: Double,
    accountName: String,
    wasAccountUpdated: Boolean = true,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(IncomeGreen.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Success",
                tint = IncomeGreen,
                modifier = Modifier.size(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (wasAccountUpdated) "Payment Initiated & Recorded!" else "Payment Initiated!",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (wasAccountUpdated) {
                "Redirected to UPI app. The debit of ${CurrencyUtils.formatInr(amount)} has been automatically posted to your $accountName."
            } else {
                "Redirected to UPI app for payment of ${CurrencyUtils.formatInr(amount)}. Paisa Flow account balance was not modified as requested."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Paid To:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(payeeName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("UPI ID:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(upiId, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Recipient Bank:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(bankName, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Account Update:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (wasAccountUpdated) "Debited from $accountName" else "None (Pay without update)",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = if (wasAccountUpdated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Amount:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(CurrencyUtils.formatInr(amount), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ExpenseRed)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("done_payment_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Done", fontWeight = FontWeight.Bold)
        }
    }
}

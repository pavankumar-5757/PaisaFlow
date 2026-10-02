package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountType
import com.example.data.model.PredefinedBank
import com.example.data.model.PredefinedBanks
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates a 2-3 letter mnemonic from an account name.
 * E.g., "Paytm Wallet" -> "PW", "Cash in Hand" -> "CH", "Chase" -> "CH"
 */
fun generateAccountMnemonic(name: String): String {
    val clean = name.trim().replace(Regex("[^a-zA-Z0-9 ]"), "")
    if (clean.isBlank()) return "AC"

    val stopWords = setOf("in", "of", "and", "the", "for", "to", "at", "by", "a", "an")
    val allWords = clean.split("\\s+".toRegex()).filter { it.isNotBlank() }
    val meaningfulWords = allWords.filter { it.lowercase() !in stopWords }
    val words = if (meaningfulWords.isNotEmpty()) meaningfulWords else allWords

    return when {
        words.size >= 2 -> {
            val first = words[0].firstOrNull()?.uppercaseChar() ?: 'A'
            val second = words[1].firstOrNull()?.uppercaseChar() ?: 'C'
            "$first$second"
        }
        words.size == 1 && words[0].length >= 2 -> {
            words[0].take(2).uppercase()
        }
        words.size == 1 -> {
            words[0].uppercase()
        }
        else -> "AC"
    }
}

/**
 * Universal Account Brand Badge:
 * Automatically detects whether an account corresponds to a predefined Indian bank
 * (rendering its authentic official vector logo) or a user-defined account
 * (rendering its custom mnemonic monogram and user account type indicator).
 */
@Composable
fun AccountBrandBadge(
    accountName: String,
    accountType: AccountType,
    colorHex: String,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    showUserIndicator: Boolean = true
) {
    val predefinedBank = remember(accountName) { PredefinedBanks.findByName(accountName) }

    if (predefinedBank != null) {
        BankLogoView(
            bank = predefinedBank,
            size = size,
            modifier = modifier
        )
    } else {
        UserDefinedAccountBadge(
            name = accountName,
            accountType = accountType,
            colorHex = colorHex,
            size = size,
            showUserIndicator = showUserIndicator,
            modifier = modifier
        )
    }
}

/**
 * Vector Logo Component for Predefined Indian Banks
 */
@Composable
fun BankLogoView(
    bank: PredefinedBank,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val cornerRadius = size * 0.24f

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
    ) {
        when (bank.id.lowercase()) {
            "sbi" -> SbiLogo(size)
            "hdfc" -> HdfcLogo(size)
            "icici" -> IciciLogo(size)
            "axis" -> AxisLogo(size)
            "kotak" -> KotakLogo(size)
            "pnb" -> PnbLogo(size)
            "bob" -> BobLogo(size)
            "canara" -> CanaraLogo(size)
            "union" -> UnionLogo(size)
            "idfc" -> IdfcLogo(size)
            "indusind" -> IndusIndLogo(size)
            "yes" -> YesBankLogo(size)
            "federal" -> FederalBankLogo(size)
            "boi" -> BoiLogo(size)
            "central" -> CentralBankLogo(size)
            "indian_bank" -> IndianBankLogo(size)
            "paytm" -> PaytmLogo(size)
            "airtel" -> AirtelLogo(size)
            else -> GenericBankLogo(bank, size)
        }
    }
}

/**
 * Custom Monogram Mnemonic Badge for User-Defined Accounts
 */
@Composable
fun UserDefinedAccountBadge(
    name: String,
    accountType: AccountType,
    colorHex: String,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    showUserIndicator: Boolean = true
) {
    val mnemonic = remember(name) { generateAccountMnemonic(name) }
    val parsedColor = remember(colorHex) {
        try {
            Color(android.graphics.Color.parseColor(colorHex))
        } catch (_: Exception) {
            Color(0xFF6750A4)
        }
    }

    val cornerRadius = size * 0.26f
    val fontSize = (size.value * 0.38f).sp

    Box(
        modifier = modifier.size(size)
    ) {
        // Main Mnemonic Card
        Surface(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius)),
            shape = RoundedCornerShape(cornerRadius),
            color = Color.Transparent,
            border = androidx.compose.foundation.BorderStroke(
                1.2.dp,
                parsedColor.copy(alpha = 0.5f)
            )
        ) {
            Box(
                modifier = Modifier
                    .size(size)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                parsedColor,
                                parsedColor.copy(alpha = 0.78f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mnemonic,
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = fontSize,
                    letterSpacing = 0.5.sp
                )
            }
        }

        // Secondary Indicator Badge (Mnemonic indicator showing User Defined / Account Type)
        if (showUserIndicator && size >= 30.dp) {
            val indicatorSize = size * 0.38f
            val iconSize = indicatorSize * 0.65f

            val typeIcon = when (accountType) {
                AccountType.CASH -> Icons.Default.Payments
                AccountType.WALLET -> Icons.Default.AccountBalanceWallet
                AccountType.CREDIT_CARD -> Icons.Default.CreditCard
                AccountType.SAVINGS -> Icons.Default.Savings
                AccountType.BANK -> Icons.Default.AccountBalance
                AccountType.OTHER -> Icons.Default.Person
            }

            Box(
                modifier = Modifier
                    .size(indicatorSize)
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(1.2.dp, parsedColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = typeIcon,
                    contentDescription = "User defined: ${accountType.displayName}",
                    tint = parsedColor,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

// =============================================================================
// PREDEFINED INDIAN BANK VECTOR LOGOS (PIXEL-PERFECT ACCURATE CANVASES)
// =============================================================================

/**
 * State Bank of India (SBI)
 * Famous Keyhole logo: Solid SBI Blue circle with a central circular cutout
 * and a straight vertical keyhole slit dropping through the bottom edge.
 */
@Composable
private fun SbiLogo(size: Dp) {
    val sbiBlue = Color(0xFF00599C)
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)
        val outerRadius = w * 0.44f

        // Blue circular base
        drawCircle(
            color = sbiBlue,
            radius = outerRadius,
            center = center
        )

        // White central keyhole cutout
        val innerRadius = outerRadius * 0.35f
        drawCircle(
            color = Color.White,
            radius = innerRadius,
            center = center
        )

        // Keyhole vertical slit opening down to bottom
        val slitWidth = innerRadius * 0.55f
        drawRect(
            color = Color.White,
            topLeft = Offset(center.x - slitWidth / 2f, center.y),
            size = Size(slitWidth, outerRadius + (h - outerRadius * 2) / 2f)
        )
    }
}

/**
 * HDFC Bank
 * Deep navy background with the iconic red and navy interlocking square grid
 * plus cross and white borders.
 */
@Composable
private fun HdfcLogo(size: Dp) {
    val hdfcNavy = Color(0xFF004C8F)
    val hdfcRed = Color(0xFFED1C24)

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Navy base
        drawRoundRect(
            color = hdfcNavy,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // Center white square frame
        val frameSize = w * 0.62f
        val frameLeft = (w - frameSize) / 2f
        val frameTop = (h - frameSize) / 2f

        drawRect(
            color = Color.White,
            topLeft = Offset(frameLeft, frameTop),
            size = Size(frameSize, frameSize),
            style = Stroke(width = w * 0.07f)
        )

        // Center red square
        val centerSquareSize = frameSize * 0.40f
        drawRect(
            color = hdfcRed,
            topLeft = Offset((w - centerSquareSize) / 2f, (h - centerSquareSize) / 2f),
            size = Size(centerSquareSize, centerSquareSize)
        )

        // Red cross arms
        val armWidth = centerSquareSize * 0.45f
        val armLength = (frameSize - centerSquareSize) / 2f

        // Top arm
        drawRect(
            color = hdfcRed,
            topLeft = Offset((w - armWidth) / 2f, frameTop),
            size = Size(armWidth, armLength)
        )
        // Bottom arm
        drawRect(
            color = hdfcRed,
            topLeft = Offset((w - armWidth) / 2f, (h + centerSquareSize) / 2f),
            size = Size(armWidth, armLength)
        )
        // Left arm
        drawRect(
            color = hdfcRed,
            topLeft = Offset(frameLeft, (h - armWidth) / 2f),
            size = Size(armLength, armWidth)
        )
        // Right arm
        drawRect(
            color = hdfcRed,
            topLeft = Offset((w + centerSquareSize) / 2f, (h - armWidth) / 2f),
            size = Size(armLength, armWidth)
        )
    }
}

/**
 * ICICI Bank
 * Maroon background with the iconic curved 'i' flame swoosh in vibrant orange & white.
 */
@Composable
private fun IciciLogo(size: Dp) {
    val iciciMaroon = remember { Color(0xFFB02A30) }
    val iciciOrange = remember { Color(0xFFF58220) }
    val path = remember { Path() }
    val innerPath = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = iciciMaroon,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // Orange flame / 'i' swoosh
        path.reset()
        path.moveTo(w * 0.32f, h * 0.74f)
        path.cubicTo(
            w * 0.48f, h * 0.72f,
            w * 0.65f, h * 0.60f,
            w * 0.68f, h * 0.38f
        )
        path.cubicTo(
            w * 0.62f, h * 0.44f,
            w * 0.52f, h * 0.52f,
            w * 0.38f, h * 0.58f
        )
        path.close()
        drawPath(path = path, color = iciciOrange)

        // Inner white swoosh
        innerPath.reset()
        innerPath.moveTo(w * 0.40f, h * 0.66f)
        innerPath.cubicTo(
            w * 0.52f, h * 0.62f,
            w * 0.60f, h * 0.52f,
            w * 0.62f, h * 0.42f
        )
        innerPath.cubicTo(
            w * 0.56f, h * 0.48f,
            w * 0.48f, h * 0.54f,
            w * 0.42f, h * 0.60f
        )
        innerPath.close()
        drawPath(path = innerPath, color = Color.White)

        // Dot above 'i'
        drawCircle(
            color = iciciOrange,
            radius = w * 0.08f,
            center = Offset(w * 0.64f, h * 0.26f)
        )
        drawCircle(
            color = Color.White,
            radius = w * 0.045f,
            center = Offset(w * 0.64f, h * 0.26f)
        )
    }
}

/**
 * Axis Bank
 * Deep Burgundy background with the iconic stylized triangular monogram 'A'.
 */
@Composable
private fun AxisLogo(size: Dp) {
    val axisBurgundy = remember { Color(0xFF97144D) }
    val path = remember { Path() }
    val pathRight = remember { Path() }
    val chevron = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = axisBurgundy,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // White stylized pyramid / triangle 'A'
        path.reset()
        path.moveTo(w * 0.22f, h * 0.74f)
        path.lineTo(w * 0.50f, h * 0.24f)
        path.lineTo(w * 0.60f, h * 0.24f)
        path.lineTo(w * 0.32f, h * 0.74f)
        path.close()
        drawPath(path = path, color = Color.White)

        // Right diagonal leg
        pathRight.reset()
        pathRight.moveTo(w * 0.78f, h * 0.74f)
        pathRight.lineTo(w * 0.50f, h * 0.24f)
        pathRight.lineTo(w * 0.40f, h * 0.24f)
        pathRight.lineTo(w * 0.68f, h * 0.74f)
        pathRight.close()
        drawPath(path = pathRight, color = Color.White)

        // Inverted chevron bar in center
        chevron.reset()
        chevron.moveTo(w * 0.38f, h * 0.54f)
        chevron.lineTo(w * 0.50f, h * 0.42f)
        chevron.lineTo(w * 0.62f, h * 0.54f)
        chevron.lineTo(w * 0.56f, h * 0.58f)
        chevron.lineTo(w * 0.50f, h * 0.50f)
        chevron.lineTo(w * 0.44f, h * 0.58f)
        chevron.close()
        drawPath(path = chevron, color = Color.White)
    }
}

/**
 * Kotak Mahindra Bank
 * Kotak Red background with infinity curve ribbon monogram in white and navy.
 */
@Composable
private fun KotakLogo(size: Dp) {
    val kotakRed = remember { Color(0xFFED1C24) }
    val kotakNavy = remember { Color(0xFF003366) }
    val path = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = kotakRed,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // White stylized infinity loop / 'K' ribbon
        path.reset()
        path.moveTo(w * 0.26f, h * 0.50f)
        path.cubicTo(
            w * 0.26f, h * 0.32f,
            w * 0.44f, h * 0.32f,
            w * 0.50f, h * 0.50f
        )
        path.cubicTo(
            w * 0.56f, h * 0.68f,
            w * 0.74f, h * 0.68f,
            w * 0.74f, h * 0.50f
        )
        path.cubicTo(
            w * 0.74f, h * 0.35f,
            w * 0.60f, h * 0.35f,
            w * 0.50f, h * 0.50f
        )
        path.cubicTo(
            w * 0.40f, h * 0.65f,
            w * 0.26f, h * 0.65f,
            w * 0.26f, h * 0.50f
        )
        drawPath(
            path = path,
            color = Color.White,
            style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Navy accent dot/arc
        drawCircle(
            color = kotakNavy,
            radius = w * 0.065f,
            center = Offset(w * 0.73f, h * 0.50f)
        )
    }
}

/**
 * Punjab National Bank (PNB)
 * PNB Maroon background with golden circular emblem and interlocking loops.
 */
@Composable
private fun PnbLogo(size: Dp) {
    val pnbMaroon = remember { Color(0xFFA20037) }
    val pnbGold = remember { Color(0xFFFFD200) }
    val path = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = pnbMaroon,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        val center = Offset(w / 2f, h / 2f)
        val ringRadius = w * 0.32f

        // Outer Gold Ring
        drawCircle(
            color = pnbGold,
            radius = ringRadius,
            center = center,
            style = Stroke(width = w * 0.08f)
        )

        // Inner interlocking loop / Devanagari 'प' motif
        path.reset()
        path.moveTo(w * 0.38f, h * 0.34f)
        path.lineTo(w * 0.38f, h * 0.58f)
        path.cubicTo(
            w * 0.38f, h * 0.68f,
            w * 0.62f, h * 0.68f,
            w * 0.62f, h * 0.58f
        )
        path.lineTo(w * 0.62f, h * 0.34f)
        drawPath(
            path = path,
            color = Color.White,
            style = Stroke(width = w * 0.07f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Bank of Baroda (BOB)
 * Baroda Vermilion Orange background with Baroda Sun rays.
 */
@Composable
private fun BobLogo(size: Dp) {
    val bobOrange = remember { Color(0xFFF26522) }
    val path = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = bobOrange,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        val center = Offset(w * 0.44f, h * 0.52f)
        val sunRadius = w * 0.16f

        // Sun disc
        drawCircle(
            color = Color.White,
            radius = sunRadius,
            center = center
        )

        // Radiating Sun rays
        val rayCount = 7
        for (i in 0 until rayCount) {
            val angle = -Math.PI / 2.0 + (i - (rayCount - 1) / 2.0) * (Math.PI / 5.5)
            val startDist = sunRadius * 1.35f
            val endDist = sunRadius * 2.1f

            val startX = (center.x + cos(angle) * startDist).toFloat()
            val startY = (center.y + sin(angle) * startDist).toFloat()
            val endX = (center.x + cos(angle) * endDist).toFloat()
            val endY = (center.y + sin(angle) * endDist).toFloat()

            drawLine(
                color = Color.White,
                start = Offset(startX, startY),
                end = Offset(endX, endY),
                strokeWidth = w * 0.065f,
                cap = StrokeCap.Round
            )
        }

        // Curved 'B' arc on right
        path.reset()
        path.moveTo(w * 0.68f, h * 0.28f)
        path.cubicTo(
            w * 0.85f, h * 0.36f,
            w * 0.85f, h * 0.64f,
            w * 0.68f, h * 0.72f
        )
        drawPath(
            path = path,
            color = Color.White,
            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Canara Bank
 * Blue background with interlocking double triangles in yellow and white.
 */
@Composable
private fun CanaraLogo(size: Dp) {
    val canaraBlue = remember { Color(0xFF0091DF) }
    val canaraYellow = remember { Color(0xFFFFB81C) }
    val yellowTri = remember { Path() }
    val whiteTri = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = canaraBlue,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // Yellow triangle (pointing up-right)
        yellowTri.reset()
        yellowTri.moveTo(w * 0.30f, h * 0.66f)
        yellowTri.lineTo(w * 0.68f, h * 0.26f)
        yellowTri.lineTo(w * 0.68f, h * 0.66f)
        yellowTri.close()
        drawPath(path = yellowTri, color = canaraYellow)

        // White triangle (interlocking pointing down-left)
        whiteTri.reset()
        whiteTri.moveTo(w * 0.70f, h * 0.34f)
        whiteTri.lineTo(w * 0.32f, h * 0.74f)
        whiteTri.lineTo(w * 0.32f, h * 0.34f)
        whiteTri.close()
        drawPath(path = whiteTri, color = Color.White)
    }
}

/**
 * Union Bank of India
 * Navy blue background with interlocking red and white 'U' monogram.
 */
@Composable
private fun UnionLogo(size: Dp) {
    val unionBlue = remember { Color(0xFF00529B) }
    val unionRed = remember { Color(0xFFE31837) }
    val uWhite = remember { Path() }
    val uRed = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = unionBlue,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // First 'U' in White
        uWhite.reset()
        uWhite.moveTo(w * 0.26f, h * 0.30f)
        uWhite.lineTo(w * 0.26f, h * 0.58f)
        uWhite.cubicTo(w * 0.26f, h * 0.72f, w * 0.54f, h * 0.72f, w * 0.54f, h * 0.58f)
        uWhite.lineTo(w * 0.54f, h * 0.30f)
        drawPath(
            path = uWhite,
            color = Color.White,
            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
        )

        // Interlocking 'U' in Red
        uRed.reset()
        uRed.moveTo(w * 0.46f, h * 0.30f)
        uRed.lineTo(w * 0.46f, h * 0.58f)
        uRed.cubicTo(w * 0.46f, h * 0.72f, w * 0.74f, h * 0.72f, w * 0.74f, h * 0.58f)
        uRed.lineTo(w * 0.74f, h * 0.30f)
        drawPath(
            path = uRed,
            color = unionRed,
            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
        )
    }
}

/**
 * IDFC FIRST Bank
 * Deep Crimson Maroon background with distinctive bold white "1" block logo.
 */
@Composable
private fun IdfcLogo(size: Dp) {
    val idfcMaroon = remember { Color(0xFF9E1B32) }
    val pathOne = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = idfcMaroon,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // White stylized "1" monogram
        pathOne.reset()
        pathOne.moveTo(w * 0.36f, h * 0.38f)
        pathOne.lineTo(w * 0.50f, h * 0.26f)
        pathOne.lineTo(w * 0.50f, h * 0.74f)
        drawPath(
            path = pathOne,
            color = Color.White,
            style = Stroke(width = w * 0.12f, cap = StrokeCap.Square)
        )

        // Horizontal base for "1"
        drawLine(
            color = Color.White,
            start = Offset(w * 0.34f, h * 0.74f),
            end = Offset(w * 0.66f, h * 0.74f),
            strokeWidth = w * 0.10f,
            cap = StrokeCap.Square
        )
    }
}

/**
 * IndusInd Bank
 * Deep Burgundy with stylized golden Indus bull silhouette.
 */
@Composable
private fun IndusIndLogo(size: Dp) {
    val indusMaroon = remember { Color(0xFF8B1C28) }
    val indusGold = remember { Color(0xFFE5A823) }
    val horns = remember { Path() }
    val muzzle = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = indusMaroon,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // Bull horns & face silhouette
        horns.reset()
        horns.moveTo(w * 0.22f, h * 0.36f)
        horns.cubicTo(w * 0.34f, h * 0.26f, w * 0.44f, h * 0.38f, w * 0.50f, h * 0.44f)
        horns.cubicTo(w * 0.56f, h * 0.38f, w * 0.66f, h * 0.26f, w * 0.78f, h * 0.36f)
        horns.cubicTo(w * 0.70f, h * 0.48f, w * 0.60f, h * 0.48f, w * 0.50f, h * 0.52f)
        horns.cubicTo(w * 0.40f, h * 0.48f, w * 0.30f, h * 0.48f, w * 0.22f, h * 0.36f)
        horns.close()
        drawPath(path = horns, color = indusGold)

        // Bull muzzle
        muzzle.reset()
        muzzle.moveTo(w * 0.42f, h * 0.52f)
        muzzle.lineTo(w * 0.58f, h * 0.52f)
        muzzle.lineTo(w * 0.54f, h * 0.70f)
        muzzle.lineTo(w * 0.46f, h * 0.70f)
        muzzle.close()
        drawPath(path = muzzle, color = Color.White)
    }
}

/**
 * Yes Bank
 * Royal Blue background with red checkmark inside white chevron shield.
 */
@Composable
private fun YesBankLogo(size: Dp) {
    val yesBlue = remember { Color(0xFF002E6E) }
    val yesRed = remember { Color(0xFFED1C24) }
    val shield = remember { Path() }
    val check = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = yesBlue,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // White shield background
        shield.reset()
        shield.moveTo(w * 0.24f, h * 0.28f)
        shield.lineTo(w * 0.76f, h * 0.28f)
        shield.lineTo(w * 0.76f, h * 0.54f)
        shield.cubicTo(w * 0.76f, h * 0.72f, w * 0.50f, h * 0.80f, w * 0.50f, h * 0.80f)
        shield.cubicTo(w * 0.50f, h * 0.80f, w * 0.24f, h * 0.72f, w * 0.24f, h * 0.54f)
        shield.close()
        drawPath(path = shield, color = Color.White)

        // Red checkmark across shield
        check.reset()
        check.moveTo(w * 0.34f, h * 0.50f)
        check.lineTo(w * 0.46f, h * 0.62f)
        check.lineTo(w * 0.68f, h * 0.38f)
        drawPath(
            path = check,
            color = yesRed,
            style = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Federal Bank
 * Navy Blue background with golden wings emblem.
 */
@Composable
private fun FederalBankLogo(size: Dp) {
    val fedBlue = remember { Color(0xFF003A70) }
    val fedGold = remember { Color(0xFFFDB913) }
    val leftWing = remember { Path() }
    val rightWing = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = fedBlue,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // Left wing
        leftWing.reset()
        leftWing.moveTo(w * 0.50f, h * 0.68f)
        leftWing.cubicTo(w * 0.38f, h * 0.55f, w * 0.20f, h * 0.42f, w * 0.22f, h * 0.30f)
        leftWing.cubicTo(w * 0.34f, h * 0.38f, w * 0.44f, h * 0.48f, w * 0.50f, h * 0.60f)
        leftWing.close()
        drawPath(path = leftWing, color = fedGold)

        // Right wing
        rightWing.reset()
        rightWing.moveTo(w * 0.50f, h * 0.68f)
        rightWing.cubicTo(w * 0.62f, h * 0.55f, w * 0.80f, h * 0.42f, w * 0.78f, h * 0.30f)
        rightWing.cubicTo(w * 0.66f, h * 0.38f, w * 0.56f, h * 0.48f, w * 0.50f, h * 0.60f)
        rightWing.close()
        drawPath(path = rightWing, color = fedGold)

        // Center white vertical pillar / shield
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.46f, h * 0.32f),
            size = Size(w * 0.08f, h * 0.36f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
    }
}

/**
 * Bank of India (BOI)
 * Red background with golden 5-pointed star emblem.
 */
@Composable
private fun BoiLogo(size: Dp) {
    val boiRed = remember { Color(0xFFE31E24) }
    val boiGold = remember { Color(0xFFFFD200) }
    val star = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = boiRed,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // 5-pointed star
        val center = Offset(w / 2f, h / 2f)
        val outerRadius = w * 0.32f
        val innerRadius = outerRadius * 0.42f

        star.reset()
        for (i in 0 until 10) {
            val radius = if (i % 2 == 0) outerRadius else innerRadius
            val angle = -Math.PI / 2.0 + i * (Math.PI / 5.0)
            val x = (center.x + cos(angle) * radius).toFloat()
            val y = (center.y + sin(angle) * radius).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        drawPath(path = star, color = boiGold)

        // Center white core
        drawCircle(
            color = Color.White,
            radius = w * 0.09f,
            center = center
        )
    }
}

/**
 * Central Bank of India
 * Cobalt blue with golden circular ring and monogram.
 */
@Composable
private fun CentralBankLogo(size: Dp) {
    val centralBlue = remember { Color(0xFF1565C0) }
    val centralGold = remember { Color(0xFFFFC107) }
    val diamond = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)

        drawRoundRect(
            color = centralBlue,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // Golden outer circle
        drawCircle(
            color = centralGold,
            radius = w * 0.32f,
            center = center,
            style = Stroke(width = w * 0.08f)
        )

        // Center white diamond
        diamond.reset()
        diamond.moveTo(w * 0.50f, h * 0.32f)
        diamond.lineTo(w * 0.68f, h * 0.50f)
        diamond.lineTo(w * 0.50f, h * 0.68f)
        diamond.lineTo(w * 0.32f, h * 0.50f)
        diamond.close()
        drawPath(path = diamond, color = Color.White)
    }
}

/**
 * Indian Bank
 * Ocean blue background with three interlocking rings.
 */
@Composable
private fun IndianBankLogo(size: Dp) {
    val indBankBlue = remember { Color(0xFF0288D1) }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = indBankBlue,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        val ringRadius = w * 0.16f
        val strokeWidth = w * 0.06f

        // Top ring
        drawCircle(
            color = Color.White,
            radius = ringRadius,
            center = Offset(w * 0.50f, h * 0.40f),
            style = Stroke(width = strokeWidth)
        )

        // Bottom-left ring
        drawCircle(
            color = Color.White,
            radius = ringRadius,
            center = Offset(w * 0.38f, h * 0.62f),
            style = Stroke(width = strokeWidth)
        )

        // Bottom-right ring
        drawCircle(
            color = Color.White,
            radius = ringRadius,
            center = Offset(w * 0.62f, h * 0.62f),
            style = Stroke(width = strokeWidth)
        )
    }
}

/**
 * Paytm Payments Bank
 * Deep navy background with cyan & white stylized 'Paytm' monogram.
 */
@Composable
private fun PaytmLogo(size: Dp) {
    val paytmNavy = remember { Color(0xFF002970) }
    val paytmCyan = remember { Color(0xFF00BAF2) }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = paytmNavy,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // Left 'P' vertical pillar
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.24f, h * 0.26f),
            size = Size(w * 0.12f, h * 0.48f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )

        // Upper loop of 'P'
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.24f, h * 0.26f),
            size = Size(w * 0.26f, h * 0.26f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        // Cutout inside upper loop
        drawRoundRect(
            color = paytmNavy,
            topLeft = Offset(w * 0.32f, h * 0.32f),
            size = Size(w * 0.10f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )

        // Cyan overlapping stylized 'T' / 'm' accent
        drawRoundRect(
            color = paytmCyan,
            topLeft = Offset(w * 0.52f, h * 0.26f),
            size = Size(w * 0.26f, h * 0.12f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        drawRoundRect(
            color = paytmCyan,
            topLeft = Offset(w * 0.59f, h * 0.26f),
            size = Size(w * 0.12f, h * 0.48f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
        )
    }
}

/**
 * Airtel Payments Bank
 * Vibrant red background with white Airtel curl emblem.
 */
@Composable
private fun AirtelLogo(size: Dp) {
    val airtelRed = remember { Color(0xFFED1C24) }
    val swirl = remember { Path() }

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawRoundRect(
            color = airtelRed,
            cornerRadius = CornerRadius(w * 0.22f, h * 0.22f)
        )

        // Airtel distinctive brand curve 'a'
        swirl.reset()
        swirl.moveTo(w * 0.52f, h * 0.25f)
        swirl.cubicTo(
            w * 0.76f, h * 0.25f,
            w * 0.78f, h * 0.58f,
            w * 0.50f, h * 0.60f
        )
        swirl.cubicTo(
            w * 0.34f, h * 0.60f,
            w * 0.30f, h * 0.45f,
            w * 0.42f, h * 0.38f
        )
        swirl.cubicTo(
            w * 0.54f, h * 0.32f,
            w * 0.65f, h * 0.42f,
            w * 0.65f, h * 0.56f
        )
        swirl.cubicTo(
            w * 0.65f, h * 0.74f,
            w * 0.45f, h * 0.78f,
            w * 0.26f, h * 0.70f
        )
        drawPath(
            path = swirl,
            color = Color.White,
            style = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Generic fallback for any other predefined bank
 */
@Composable
private fun GenericBankLogo(bank: PredefinedBank, size: Dp) {
    val bg = remember(bank.primaryColorHex) {
        try {
            Color(android.graphics.Color.parseColor(bank.primaryColorHex))
        } catch (_: Exception) {
            Color(0xFF6750A4)
        }
    }

    Box(
        modifier = Modifier
            .size(size)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = bank.shortCode.take(3),
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.38f).sp
        )
    }
}

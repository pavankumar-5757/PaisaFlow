package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import java.io.InputStream
import java.nio.ByteBuffer

object QrDecoder {

    private val QR_HINTS: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(
            BarcodeFormat.QR_CODE,
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.AZTEC
        ),
        DecodeHintType.TRY_HARDER to java.lang.Boolean.TRUE,
        DecodeHintType.CHARACTER_SET to "UTF-8"
    )

    /**
     * Decodes QR text from an Android Bitmap, trying both Hybrid and GlobalHistogram binarizers.
     */
    fun decodeBitmap(bitmap: Bitmap): String? {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

            val source = RGBLuminanceSource(width, height, pixels)
            decodeLuminanceSource(source)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Loads a Bitmap from a content Uri, applies EXIF rotation if needed, downsamples large images,
     * and decodes any QR code present.
     */
    fun decodeUri(context: Context, uri: Uri): String? {
        return try {
            // First check bounds
            var inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(inputStream, null, options)
            inputStream?.close()

            // Downsample if image is overly large (> 1600px)
            val maxDim = maxOf(options.outWidth, options.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 1600) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            inputStream = context.contentResolver.openInputStream(uri)
            var bitmap = BitmapFactory.decodeStream(inputStream, null, decodeOptions)
            inputStream?.close()

            if (bitmap != null) {
                // Apply EXIF orientation
                val orientation = try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val exif = ExifInterface(stream)
                        exif.getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                } catch (_: Exception) {
                    ExifInterface.ORIENTATION_NORMAL
                }

                val rotationDegrees = when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }

                if (rotationDegrees != 0f) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees) }
                    val rotatedBitmap = Bitmap.createBitmap(
                        bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
                    )
                    bitmap.recycle()
                    bitmap = rotatedBitmap
                }

                val decoded = decodeBitmap(bitmap)
                bitmap.recycle()
                decoded
            } else null
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Decodes QR code from a CameraX ImageProxy (YUV format).
     * Accounts for camera sensor rotation (typically 90° or 270° on vertical phones),
     * cleans row stride padding, and applies multi-algorithm binarization.
     */
    fun decodeImageProxy(imageProxy: ImageProxy): String? {
        return try {
            val plane = imageProxy.planes[0]
            val buffer: ByteBuffer = plane.buffer
            val width = imageProxy.width
            val height = imageProxy.height
            val rowStride = plane.rowStride
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees

            // Extract contiguous luminance data without rowStride padding
            val yData = ByteArray(width * height)
            if (rowStride == width) {
                buffer.rewind()
                buffer.get(yData, 0, width * height)
            } else {
                buffer.rewind()
                for (row in 0 until height) {
                    buffer.position(row * rowStride)
                    buffer.get(yData, row * width, width)
                }
            }

            // Rotate luminance bytes to match portrait camera preview
            val (rotatedData, rotWidth, rotHeight) = when (rotationDegrees) {
                90 -> Triple(rotateYuv90(yData, width, height), height, width)
                180 -> Triple(rotateYuv180(yData, width, height), width, height)
                270 -> Triple(rotateYuv270(yData, width, height), height, width)
                else -> Triple(yData, width, height)
            }

            val source = PlanarYUVLuminanceSource(
                rotatedData,
                rotWidth,
                rotHeight,
                0,
                0,
                rotWidth,
                rotHeight,
                false
            )

            val result = decodeLuminanceSource(source)
            if (result != null) return result

            // Fallback: If rotated source failed, also attempt unrotated source
            if (rotationDegrees != 0) {
                val fallbackSource = PlanarYUVLuminanceSource(
                    yData,
                    width,
                    height,
                    0,
                    0,
                    width,
                    height,
                    false
                )
                decodeLuminanceSource(fallbackSource)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Tries decoding with HybridBinarizer, GlobalHistogramBinarizer, and inverted luminance.
     */
    private fun decodeLuminanceSource(source: LuminanceSource): String? {
        val reader = MultiFormatReader().apply { setHints(QR_HINTS) }

        // Attempt 1: HybridBinarizer (standard for high contrast)
        try {
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            return reader.decodeWithState(binaryBitmap).text
        } catch (_: Exception) {}

        // Attempt 2: GlobalHistogramBinarizer (great for phone screens, glares, or low contrast)
        try {
            val binaryBitmap = BinaryBitmap(GlobalHistogramBinarizer(source))
            return reader.decodeWithState(binaryBitmap).text
        } catch (_: Exception) {}

        // Attempt 3: Inverted luminance (for dark-mode QR codes or negative prints)
        try {
            val inverted = source.invert()
            val binaryBitmap = BinaryBitmap(HybridBinarizer(inverted))
            return reader.decodeWithState(binaryBitmap).text
        } catch (_: Exception) {}

        return null
    }

    /**
     * Rotates YUV luminance array by 90 degrees clockwise.
     */
    private fun rotateYuv90(data: ByteArray, imageWidth: Int, imageHeight: Int): ByteArray {
        val yuv = ByteArray(imageWidth * imageHeight)
        var i = 0
        for (x in 0 until imageWidth) {
            for (y in imageHeight - 1 downTo 0) {
                yuv[i++] = data[y * imageWidth + x]
            }
        }
        return yuv
    }

    /**
     * Rotates YUV luminance array by 180 degrees.
     */
    private fun rotateYuv180(data: ByteArray, imageWidth: Int, imageHeight: Int): ByteArray {
        val yuv = ByteArray(imageWidth * imageHeight)
        val count = imageWidth * imageHeight
        for (i in 0 until count) {
            yuv[i] = data[count - 1 - i]
        }
        return yuv
    }

    /**
     * Rotates YUV luminance array by 270 degrees clockwise (90 counter-clockwise).
     */
    private fun rotateYuv270(data: ByteArray, imageWidth: Int, imageHeight: Int): ByteArray {
        val yuv = ByteArray(imageWidth * imageHeight)
        var i = 0
        for (x in imageWidth - 1 downTo 0) {
            for (y in 0 until imageHeight) {
                yuv[i++] = data[y * imageWidth + x]
            }
        }
        return yuv
    }
}

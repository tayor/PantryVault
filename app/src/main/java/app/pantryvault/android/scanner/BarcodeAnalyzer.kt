package app.pantryvault.android.scanner

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.EnumMap

data class DecodedBarcode(
    val value: String,
    val format: String,
)

/**
 * Pure on-device CameraX ImageAnalysis.Analyzer backed by ZXing Core.
 * Reads directly from the Y luminance plane cropped to a central ROI for high FPS and low CPU load.
 */
class BarcodeAnalyzer(
    private val isPausedProvider: () -> Boolean,
    private val onBarcodeDecoded: (DecodedBarcode) -> Unit,
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java)
        hints[DecodeHintType.POSSIBLE_FORMATS] = listOf(
            BarcodeFormat.EAN_13,
            BarcodeFormat.EAN_8,
            BarcodeFormat.UPC_A,
            BarcodeFormat.UPC_E,
            BarcodeFormat.CODE_128,
            BarcodeFormat.CODE_39,
            BarcodeFormat.ITF,
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.QR_CODE,
        )
        hints[DecodeHintType.TRY_HARDER] = true
        setHints(hints)
    }

    private var lastValue: String? = null
    private var lastDecodedMillis: Long = 0L

    override fun analyze(image: ImageProxy) {
        try {
            if (isPausedProvider()) return
            if (image.planes.isEmpty()) return

            val yPlane = image.planes[0]
            val buffer = yPlane.buffer
            val rowStride = yPlane.rowStride
            val width = image.width
            val height = image.height

            val yBytes = ByteArray(buffer.remaining())
            buffer.get(yBytes)

            // Normalize stride into tightly packed width*height Y luminance array
            val packed = if (rowStride == width) {
                yBytes
            } else {
                ByteArray(width * height).also { dst ->
                    for (row in 0 until height) {
                        val srcOffset = row * rowStride
                        if (srcOffset + width <= yBytes.size) {
                            System.arraycopy(yBytes, srcOffset, dst, row * width, width)
                        }
                    }
                }
            }

            // Center 75% x 60% viewfinder ROI for fast, low-false-positive decoding
            val roiWidth = (width * 0.78f).toInt().coerceAtLeast(1)
            val roiHeight = (height * 0.60f).toInt().coerceAtLeast(1)
            val roiLeft = ((width - roiWidth) / 2).coerceAtLeast(0)
            val roiTop = ((height - roiHeight) / 2).coerceAtLeast(0)

            val result = tryDecode(packed, width, height, roiLeft, roiTop, roiWidth, roiHeight)
                ?: tryDecodeRotated90(packed, width, height, roiLeft, roiTop, roiWidth, roiHeight)

            if (result != null) {
                val now = System.currentTimeMillis()
                val raw = result.text.trim()
                if (raw.isNotEmpty() && (raw != lastValue || now - lastDecodedMillis > 2000L)) {
                    lastValue = raw
                    lastDecodedMillis = now
                    onBarcodeDecoded(DecodedBarcode(raw, result.barcodeFormat.name))
                }
            }
        } catch (_: Exception) {
            // Frame decode miss is expected on frames without a barcode
        } finally {
            reader.reset()
            image.close()
        }
    }

    private fun tryDecode(
        data: ByteArray,
        dataWidth: Int,
        dataHeight: Int,
        left: Int,
        top: Int,
        width: Int,
        height: Int,
    ) = try {
        val source = PlanarYUVLuminanceSource(
            data,
            dataWidth,
            dataHeight,
            left,
            top,
            width,
            height,
            false,
        )
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
    } catch (_: Exception) {
        null
    }

    private fun tryDecodeRotated90(
        data: ByteArray,
        dataWidth: Int,
        dataHeight: Int,
        left: Int,
        top: Int,
        width: Int,
        height: Int,
    ) = try {
        // Rotate only the cropped ROI 90 degrees so 1D barcodes held vertically in portrait mode decode cleanly
        val rotated = ByteArray(width * height)
        for (y in 0 until height) {
            val srcRow = (top + y) * dataWidth
            for (x in 0 until width) {
                rotated[x * height + (height - 1 - y)] = data[srcRow + left + x]
            }
        }
        val source = PlanarYUVLuminanceSource(
            rotated,
            height,
            width,
            0,
            0,
            height,
            width,
            false,
        )
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
    } catch (_: Exception) {
        null
    }
}

package com.btscanner.app.scanner

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

/**
 * CameraX analyzer backed by the bundled (offline) ML Kit barcode model.
 * `imageProxy.close()` is guaranteed on every path so CameraX never stalls.
 */
class BarcodeAnalyzer(
    private val isListening: () -> Boolean,
    private val onBarcode: (value: String, format: String) -> Unit
) : ImageAnalysis.Analyzer {

    /** Switch between all formats and 1D product barcodes only; applied on the next frame. */
    @Volatile var oneDimensionalOnly: Boolean = false

    private var scanner: BarcodeScanner? = null
    private var scannerIsOneD: Boolean? = null
    @Volatile private var closed = false

    private fun scannerFor(oneD: Boolean): BarcodeScanner {
        val current = scanner
        if (current != null && scannerIsOneD == oneD) return current
        current?.close()
        val formats = if (oneD) ONE_D_FORMATS else ONE_D_FORMATS + TWO_D_FORMATS
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(formats.first(), *formats.drop(1).toIntArray())
            .build()
        return BarcodeScanning.getClient(options).also {
            scanner = it
            scannerIsOneD = oneD
        }
    }

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (closed || mediaImage == null || !isListening()) {
            imageProxy.close()
            return
        }
        try {
            val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            scannerFor(oneDimensionalOnly).process(input)
                .addOnSuccessListener { barcodes ->
                    val hit = barcodes.firstOrNull { !it.rawValue.isNullOrEmpty() }
                    if (hit != null && !closed) onBarcode(hit.rawValue!!, formatName(hit.format))
                }
                .addOnCompleteListener { imageProxy.close() }
        } catch (e: Exception) {
            imageProxy.close()
        }
    }

    fun close() {
        closed = true
        scanner?.close()
        scanner = null
    }

    companion object {
        val ONE_D_FORMATS = listOf(
            Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E,
            Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39, Barcode.FORMAT_CODE_93,
            Barcode.FORMAT_CODABAR, Barcode.FORMAT_ITF
        )
        val TWO_D_FORMATS = listOf(
            Barcode.FORMAT_QR_CODE, Barcode.FORMAT_DATA_MATRIX, Barcode.FORMAT_PDF417, Barcode.FORMAT_AZTEC
        )

        fun formatName(format: Int): String = when (format) {
            Barcode.FORMAT_EAN_13 -> "EAN_13"
            Barcode.FORMAT_EAN_8 -> "EAN_8"
            Barcode.FORMAT_UPC_A -> "UPC_A"
            Barcode.FORMAT_UPC_E -> "UPC_E"
            Barcode.FORMAT_CODE_128 -> "CODE_128"
            Barcode.FORMAT_CODE_39 -> "CODE_39"
            Barcode.FORMAT_CODE_93 -> "CODE_93"
            Barcode.FORMAT_CODABAR -> "CODABAR"
            Barcode.FORMAT_ITF -> "ITF"
            Barcode.FORMAT_QR_CODE -> "QR_CODE"
            Barcode.FORMAT_DATA_MATRIX -> "DATA_MATRIX"
            Barcode.FORMAT_PDF417 -> "PDF417"
            Barcode.FORMAT_AZTEC -> "AZTEC"
            else -> "UNKNOWN"
        }
    }
}

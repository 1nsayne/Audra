package com.audra.music.ui.components

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Launches Google Play Services' built-in QR scanner sheet (zero CAMERA permission
 * required, ~30 KB APK footprint, instant auto-zoom). Falls back gracefully on
 * devices without Google Play Services so manual 8-char code entry always works.
 */
fun launchAudraQrScanner(
    context: Context,
    onScanned: (String) -> Unit,
    onUnavailableOrError: (String) -> Unit
) {
    runCatching {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue?.trim().orEmpty()
                if (raw.isNotBlank()) {
                    onScanned(raw)
                } else {
                    onUnavailableOrError("QR code was empty — try scanning again")
                }
            }
            .addOnFailureListener { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "QR scanner unavailable on this device — enter the 8-character code manually"
                onUnavailableOrError(msg)
            }
    }.onFailure {
        onUnavailableOrError("QR scanner unavailable — enter the 8-character code manually")
    }
}

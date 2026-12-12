package com.skyplus.shopping.ui.scan

import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.skyplus.shopping.R

/**
 * The household QR scanner.
 *
 * Three things were wrong with the stock one: it opened in landscape because the orientation was
 * not locked, it took over the whole screen so the camera filled the display, and it had a torch
 * button nobody asked for. This replaces the layout with one square in the middle of a dark screen
 * and keeps the activity in portrait.
 *
 * The camera is not cropped — the preview view is only as large as the square, so there is nothing
 * outside it to mask. In this version of the library the way in is [initializeContent], which is
 * what the base class calls to build its own layout.
 */
class HouseholdScanActivity : CaptureActivity() {

    override fun initializeContent(): DecoratedBarcodeView {
        setContentView(R.layout.activity_scan_household)
        return findViewById(R.id.zxing_barcode_scanner)
    }
}

package com.squaregroup.iphonescanner

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.api.services.sheets.v4.SheetsScopes
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * MainActivity with multi-user support
 * - Each user signs in with their own Google account
 * - Each user gets a personal Google Sheet (auto-created)
 * - Scans are uploaded to user's personal sheet
 */
class MainActivity : AppCompatActivity() {

    // Enum for Scan Mode
    private enum class ScanMode {
        FULL_DATA, IMEI_ONLY
    }

    private lateinit var previewView: PreviewView
    private lateinit var overlayView: BarcodeOverlayView
    private lateinit var statusText: TextView
    private lateinit var scannedCountText: TextView
    private lateinit var scannedListText: TextView
    private lateinit var progressBar: ProgressBar
    // Removed Button declarations (uploadButton, clearButton, signInButton, logoutButton, pauseResumeButton)
    private lateinit var backButton: Button
    private lateinit var userInfoText: TextView
    private lateinit var viewSheetButton: Button
    private var toneGenerator: ToneGenerator? = null



    private var camera: Camera? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var textAnalyzer: InstantTextAnalyzer

    private val iphoneBoxScanner = IPhoneBoxScanner()
    private val scannedBoxes = mutableListOf<IPhoneBoxData>()

    // Multi-user support
    private lateinit var userPreferences: UserPreferences
    private lateinit var googleSheetsIntegration: GoogleSheetsIntegration
    private var googleSignInClient: GoogleSignInClient? = null
    private var isSignedIn = false

    // New Scan Mode State - IMEI_ONLY for now
    private var scanMode: ScanMode = ScanMode.IMEI_ONLY

    // Configuration
    private var enableDuplicatePrevention = true

    private var isProcessing = false
    private var isScanningPaused = false
    private var lastScanTime = 0L
    private val minTimeBetweenScans = 1000L
    private val statusHandler = Handler(Looper.getMainLooper())
    private val HIDE_STATUS_DELAY = 5000L // 5 seconds delay

    // Defines the action to reset the status message to the continuous scanning state
    private val hideStatusRunnable = Runnable {
        val modeText = if (scanMode == ScanMode.FULL_DATA) "Full Data" else "IMEI Only"
        statusText.text = "Mode: $modeText. ✨ Scanning continuously..."
    }
    companion object {
        private const val TAG = "MainActivity"
        private const val REQUEST_CODE_PERMISSIONS = 10
        private const val REQUEST_CODE_SIGN_IN = 100
        private const val REQUEST_CODE_AUTHORIZATION = 101
        private val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)

        // Must match LoginActivity.WEB_CLIENT_ID
        private const val WEB_CLIENT_ID = "205600204553-c31on1iuth7fu1jmi9ec139kap6qcj4t.apps.googleusercontent.com"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Keep screen on during scanning
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Initialize multi-user components
        userPreferences = UserPreferences(this)
        googleSheetsIntegration = GoogleSheetsIntegration(this)

        initializeViews()
        initializeGoogleSignIn()
        setupBackButton() // Only need to setup the Back button listener

        cameraExecutor = Executors.newSingleThreadExecutor()

        // for beep sound
        toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 100)


        // Check if user is already signed in
        checkExistingSignIn()

        if (allPermissionsGranted()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS
            )
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Scanned Data", text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    private fun initializeViews() {
        previewView = findViewById(R.id.previewView)
        overlayView = findViewById(R.id.overlayView)
        statusText = findViewById(R.id.statusText)
        progressBar = findViewById(R.id.progressBar)
        scannedCountText = findViewById(R.id.scannedCountText)
        scannedListText = findViewById(R.id.scannedListText)
        backButton = findViewById(R.id.backButton)

        // New UI elements
        userInfoText = findViewById(R.id.userInfoText)
        viewSheetButton = Button(this).apply {
            text = "View My Sheet"
            visibility = View.GONE
        }
        // Initialize with default states (not signed in, no scans)
        updateStatus("🔍 Ready to scan...")
        updateScannedCount()
        // Ensure UI elements that are now controlled by the menu are not accessed as standalone buttons
    }

    private fun initializeGoogleSignIn() {
        val signInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(WEB_CLIENT_ID)
            .requestEmail()
            .requestScopes(Scope(SheetsScopes.SPREADSHEETS))
            .build()

        googleSignInClient = GoogleSignIn.getClient(this, signInOptions)
    }

    /**
     * Check if user is already signed in from previous session
     */
    private fun checkExistingSignIn() {
        if (userPreferences.isSignedIn()) {
            val email = userPreferences.userEmail
            Log.d(TAG, "User already signed in: $email")

            // Try to get account from Google
            val account = GoogleSignIn.getLastSignedInAccount(this)
            if (account != null && account.email == email) {
                handleSignInResult(account, isReturningUser = true)
            } else {
                // Credentials expired, need fresh sign-in
                userInfoText.text = "Session expired. Please sign in again."
                // Invalidate options menu to show 'Sign In'
                invalidateOptionsMenu()
            }
        }
        // Initial state update for menu
        invalidateOptionsMenu()
    }

    /**
     * Setup back button listener only
     */
    private fun setupBackButton() {
        backButton.setOnClickListener {
            onBackPressed()
        }

        viewSheetButton.setOnClickListener {
            openUserSheet()
        }
    }
//    private fun setupButtons() {
//        uploadButton.setOnClickListener {
//            uploadToGoogleSheets()
//        }
//
//        clearButton.setOnClickListener {
//            clearScannedBoxes()
//        }
//
//        signInButton.setOnClickListener {
//            signInToGoogle()
//        }
//
//        logoutButton.setOnClickListener {
//            showDisconnectSheetDialog()
//        }
//
//        changeSheetButton.setOnClickListener {
//            showSheetManagementDialog()
//        }
//
//        viewSheetButton.setOnClickListener {
//            openUserSheet()
//        }
//
//        pauseResumeButton.setOnClickListener {
//            togglePauseResume()
//        }
//
//        backButton.setOnClickListener {
//            AlertDialog.Builder(this)
//                .setTitle("Log Out")
//                .setMessage("Are you sure you want to log out from the app?")
//                .setPositiveButton("Log Out") { _, _ ->
//                    performLogout() // Reusing existing logout logic
//                }
//                .setNegativeButton("Cancel", null)
//                .show()
//        }
//
//        // Initially disable upload button
//        uploadButton.isEnabled = isSignedIn && scannedBoxes.isNotEmpty()
//    }
    /**
     * Toggle pause/resume scanning
     */
    private fun togglePauseResume() {
        isScanningPaused = !isScanningPaused

        val toastMessage: String
        val statusMessage: String

        if (isScanningPaused) {
            statusMessage = "⏸ Scanning paused (${scannedBoxes.size} IMEIs in memory)"
            toastMessage = "Scanning paused. IMEIs retained in memory."
        } else {
            val modeText = if(scanMode == ScanMode.FULL_DATA) "Full Data" else "IMEI Only"
            statusMessage = "Mode: $modeText. ✨ Scanning resumed..."
            toastMessage = "Scanning resumed"
        }

        updateStatus(statusMessage)
        Toast.makeText(this, toastMessage, Toast.LENGTH_SHORT).show()

        // Update menu item title
        invalidateOptionsMenu()

        Log.d(TAG, "Scanning ${if (isScanningPaused) "paused" else "resumed"}")
    }

    private fun signInToGoogle() {
        googleSignInClient?.signInIntent?.let { intent ->
            startActivityForResult(intent, REQUEST_CODE_SIGN_IN)
        }
    }

    /**
     * Handle successful Google sign-in
     */
    private fun handleSignInResult(account: GoogleSignInAccount, isReturningUser: Boolean = false) {
        val email = account.email ?: return
        val displayName = account.displayName

        Log.d(TAG, "Sign-in successful: $email")

        // Setup Google Sheets API
        googleSheetsIntegration.setupAccount(email, displayName)

        // Check if user has a spreadsheet
        if (isReturningUser && userPreferences.hasSpreadsheet()) {
            // Returning user with existing sheet
            val spreadsheetId = userPreferences.spreadsheetId!!
            googleSheetsIntegration.setSpreadsheetId(spreadsheetId)

            isSignedIn = true
            updateUIForSignedInUser(email, displayName)

            // Verify the sheet still exists
            lifecycleScope.launch {
                val result = googleSheetsIntegration.verifySpreadsheet(spreadsheetId)
                runOnUiThread {
                    result.onSuccess { title ->
                        updateStatus("✅ Connected to: $title")
                    }.onFailure { error ->
                        updateStatus("⚠️ Sheet verification failed: ${error.message}")
                        Toast.makeText(
                            this@MainActivity,
                            "Your sheet may have been deleted. Creating new one...",
                            Toast.LENGTH_LONG
                        ).show()
                        createPersonalSpreadsheet(email, displayName, "iPhone Scans - $email")
                    }
                }
            }
        } else {
            // New user or returning user without sheet - create one
            showNameSheetDialog(email, displayName)
        }
    }

    private fun showNameSheetDialog(email: String, displayName: String?) {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Name Your Spreadsheet")
        builder.setMessage("Enter a name for your new Google Sheet.")

        // Set up the input
        val input = EditText(this)
        input.setText("My iPhone Scans") // Pre-fill with a default name
        builder.setView(input)

        // Set up the buttons
        builder.setPositiveButton("Create") { dialog, _ ->
            val sheetTitle = input.text.toString().trim()
            if (sheetTitle.isNotEmpty()) {
                // Call the creation function with the user's title
                createPersonalSpreadsheet(email, displayName, sheetTitle)
            } else {
                Toast.makeText(this, "Sheet name cannot be empty", Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
        }
        builder.setNegativeButton("Cancel") { dialog, _ -> dialog.cancel() }

        builder.show()
    }

    private fun showSheetManagementDialog() {
        val options = arrayOf("Select an existing sheet", "Create a new sheet", "Rename current sheet")
        AlertDialog.Builder(this)
            .setTitle("Sheet Management")
            .setItems(options) { dialog, which ->
                when (which) {
                    0 -> { // Select an existing sheet

                        showSheetSelectionDialog()

                    }
                    1 -> { // Create a new sheet
                        val email = userPreferences.userEmail
                        val name = userPreferences.displayName
                        if (email != null) {
                            showNameSheetDialog(email, name)
                        } else {
                            Toast.makeText(this, "Not signed in.", Toast.LENGTH_SHORT).show()
                        }
                    }
                    2 -> { // Rename current sheet

                        showRenameSheetDialog()
                    }
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /**
     * Create a new personal spreadsheet for the user
     */
    private fun createPersonalSpreadsheet(email: String, displayName: String?, sheetTitle: String) {
        updateStatus("📄 Creating your personal spreadsheet...")
        showProgress(true)

        lifecycleScope.launch {
            val result = googleSheetsIntegration.createPersonalSpreadsheet(email, sheetTitle)

            runOnUiThread {
                showProgress(false)

                result.onSuccess { sheetInfo ->
                    // Save to preferences
                    userPreferences.saveUserInfo(
                        email = email,
                        name = displayName,
                        spreadsheetId = sheetInfo.id,
                        sheetUrl = sheetInfo.url
                    )

                    isSignedIn = true
                    updateUIForSignedInUser(email, displayName)

                    updateStatus("✅ Personal sheet created: ${sheetInfo.title}")

                    // Show success dialog
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Sheet Created! 🎉")
                        .setMessage(
                            "Your personal iPhone scanning sheet has been created!\n\n" +
                                    "Title: ${sheetInfo.title}\n\n" +
                                    "All your scans will be saved to this sheet."
                        )
                        .setPositiveButton("View Sheet") { _, _ ->
                            openUserSheet()
                        }
                        .setNegativeButton("Start Scanning", null)
                        .show()

                }.onFailure { error ->
                    updateStatus("❌ Failed to create sheet: ${error.message}")
                    Toast.makeText(
                        this@MainActivity,
                        "Failed to create spreadsheet: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    /**
     * Update UI for signed-in user
     */
    private fun updateUIForSignedInUser(email: String, displayName: String?) {

//        signInButton.visibility = View.GONE
//        logoutButton.visibility = View.VISIBLE
//        changeSheetButton.visibility = View.VISIBLE
//        viewSheetButton.visibility = View.VISIBLE
//        uploadButton.isEnabled = scannedBoxes.isNotEmpty()

        viewSheetButton.visibility = View.VISIBLE

        val userDisplay = displayName ?: email
        userInfoText.text = "👤 $userDisplay"

        // Invalidate the options menu to update the Sign In/Logout text and Upload button state
        invalidateOptionsMenu()

        Log.d(TAG, "UI updated for signed-in user: $email")
    }

    /**
     * Logout user and return to login screen
     */
    private fun logout() {
        AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Are you sure you want to logout?\n\nAny unuploaded IMEIs will be lost.")
            .setPositiveButton("Logout") { _, _ ->
                performLogout()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performLogout() {
        Log.d(TAG, "Logging out user")

        // Sign out from Google
        googleSignInClient?.signOut()?.addOnCompleteListener(this) { task ->
            if (task.isSuccessful) {
                Log.d(TAG, "Google sign-out successful")
            } else {
                Log.w(TAG, "Google sign-out failed", task.exception)
            }

            // Clear user preferences
            userPreferences.clear()

            // Clear scanned boxes
            scannedBoxes.clear()

            // Reset UI state
            isSignedIn = false

            // Update status
            updateStatus("👋 Logged out successfully")
            updateScannedCount()
            updateScannedList()
            userInfoText.text = "Not signed in"
            viewSheetButton.visibility = View.GONE

            // Invalidate options menu to update Sign In/Logout text and Upload button state
            invalidateOptionsMenu()

            // Toast notification
            Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show()

            // Navigate to LoginActivity
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }
    }

    /**
     * Open user's personal sheet in browser
     */
    private fun openUserSheet() {
        val sheetUrl = userPreferences.sheetUrl
        if (sheetUrl != null) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(sheetUrl))
            startActivity(intent)
        } else {
            Toast.makeText(this, "Sheet URL not available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                bindCameraUseCases()
            } catch (e: Exception) {
                Log.e(TAG, "Error starting camera", e)
                updateStatus("Camera error: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCameraUseCases() {
        val cameraProvider = cameraProvider ?: return

        cameraProvider.unbindAll()

        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        val preview = Preview.Builder()
            .build()
            .also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

        val imageAnalyzer = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setTargetResolution(android.util.Size(1280, 720))
            .build()

        textAnalyzer = InstantTextAnalyzer(
            onTextExtracted = { text, textBlocks ->
                handleTextExtracted(text, textBlocks)
            },
            onError = { exception ->
                Log.e(TAG, "OCR error", exception)
                runOnUiThread {
                    updateStatus("❌ OCR error: ${exception.message}")
                }
            }
        )

        imageAnalyzer.setAnalyzer(cameraExecutor, textAnalyzer)

        try {
            camera = cameraProvider.bindToLifecycle(
                this,
                cameraSelector,
                preview,
                imageAnalyzer
            )
            val modeText = if(scanMode == ScanMode.FULL_DATA) "Full Data" else "IMEI Only"

            updateStatus("Mode: $modeText. ✨ Scanning continuously...")

        } catch (e: Exception) {
            Log.e(TAG, "Use case binding failed", e)
            updateStatus("Camera binding failed: ${e.message}")
        }
    }

    private fun handleTextExtracted(text: String, textBlocks: List<InstantTextAnalyzer.TextBlock>) {
        // Check if scanning is paused
        if (isScanningPaused) {
            // Clear overlay when paused
            runOnUiThread {
                overlayView.clear()
            }
            return
        }

        runOnUiThread {
            val overlayBoxes = textBlocks.map { block ->
                BarcodeOverlayView.DetectionBox(
                    rect = android.graphics.RectF(block.boundingBox),
                    label = block.text.take(20),
                    confidence = block.confidence
                )
            }
            overlayView.updateBoundingBoxes(overlayBoxes, 1280, 720)
        }

        val result = iphoneBoxScanner.scanIPhoneBox(text)
        val hasIMEI = result.identifiers?.imei?.isNotEmpty() == true

        if (hasIMEI) {
            val currentTime = System.currentTimeMillis()

            if (currentTime - lastScanTime < minTimeBetweenScans) {
                return
            }
            // Create Box Data based on scan mode
            val boxData =
                IPhoneBoxData(
                    model = null, capacity = null, color = null, modelNumber = null,
                    partNumber = null, serial = null, imei = result.identifiers?.imei,
                    imei2 = null, eid = null, upc = null
                )


            if (enableDuplicatePrevention) {
                val isDuplicate = scannedBoxes.any { existing ->
                    existing.imei == boxData.imei ||
                            (existing.serial?.isNotEmpty() == true && existing.serial == boxData.serial)
                }

                if (isDuplicate) {
                    runOnUiThread {
                        updateStatus("⚠️ Duplicate detected - already scanned")
                        statusHandler.postDelayed(hideStatusRunnable, HIDE_STATUS_DELAY)
                    }
                    return
                }
            }


            scannedBoxes.add(boxData)
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_PIP, 150)
            lastScanTime = currentTime

            runOnUiThread {
                updateStatus("✅ Box added! (${scannedBoxes.size} total)")
                statusHandler.postDelayed(hideStatusRunnable, HIDE_STATUS_DELAY)
                updateScannedCount()
                updateScannedList()
                // Invalidate options menu to update Upload button state
                invalidateOptionsMenu()
                overlayView.clear()
            }

            Log.d(TAG, "Added box: IMEI=${boxData.imei}, Model=${boxData.model}, Mode=${scanMode}")
        }
    }

    private fun updateScannedCount() {
        scannedCountText.text = "📦 Scanned: ${scannedBoxes.size} IMEIs"
    }

    // Helper method for the Copy Button logic
    private fun copyScannedData() {
        val text = scannedListText.text.toString().trim()
        if (text.isNotEmpty()) {
            copyToClipboard(text)
        } else {
            Toast.makeText(this, "No scanned data available", Toast.LENGTH_SHORT).show()
        }
    }

    // Helper method for Sign In/Out logic
    private fun handleSignInOut() {
        if (isSignedIn) {
            logout()
        } else {
            signInToGoogle()
        }
    }

    // Inflate the menu
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        // 'menu' is non-nullable here, so safe calls are not needed on 'menu'
        menuInflater.inflate(R.menu.menu_main, menu)

        // 'findItem' returns a nullable MenuItem?, so we still use ?. here
        val changeSheetItem = menu.findItem(R.id.action_change_sheet)

        changeSheetItem?.isVisible = isSignedIn

        return true
    }

    // ⭐ Prepare the menu (dynamically update titles and states) ⭐
    override fun onPrepareOptionsMenu(menu: Menu?): Boolean {
        // Update Sign In / Logout title
        val signInOutItem = menu?.findItem(R.id.action_sign_in_out)
        signInOutItem?.title = if (isSignedIn) "Logout" else "Sign In with Google"

        // Update Pause / Resume title
        val pauseResumeItem = menu?.findItem(R.id.action_pause_resume)
        pauseResumeItem?.title = if (isScanningPaused) "▶ Resume Scanning" else "⏸ Pause Scanning"

        // Update Upload button state (enabled only if signed in AND there are scans)
        val uploadItem = menu?.findItem(R.id.action_upload)
        uploadItem?.isEnabled = isSignedIn && scannedBoxes.isNotEmpty()
        uploadItem?.title = if (isSignedIn && scannedBoxes.isNotEmpty()) "Upload to Sheet (${scannedBoxes.size})" else "Upload to Sheet"

        // Update Clear button state
        val clearItem = menu?.findItem(R.id.action_clear)
        clearItem?.isEnabled = scannedBoxes.isNotEmpty()

        return super.onPrepareOptionsMenu(menu)
    }

    // ⭐ THIS IS THE KEY FUNCTION TO CONNECT MENU TO BUTTON LOGIC ⭐
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {

            // Map Menu Item to Copy Function
            R.id.action_copy -> {
                copyScannedData() // Calls the logic originally attached to copyAllButton
                true
            }

            // Map Menu Item to Pause/Resume Function
            R.id.action_pause_resume -> {
                togglePauseResume() // Calls the logic originally attached to pauseResumeButton
                true
            }

            // Map Menu Item to Upload Function
            R.id.action_upload -> {
                uploadToGoogleSheets() // Calls the logic originally attached to uploadButton
                true
            }

            // Map Menu Item to Clear Function
            R.id.action_clear -> {
                clearScannedBoxes() // Calls the logic originally attached to clearButton
                true
            }

            // Map Menu Item to Sign In/Out Function
            R.id.action_sign_in_out -> {
                handleSignInOut() // Calls the combined logic for signInButton/logoutButton
                // Refresh the menu title if the sign-in status changes
                invalidateOptionsMenu()
                true
            }
            R.id.action_change_sheet -> {
                showSheetManagementDialog() // This is the existing function
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun updateScannedList() {
        val sb = StringBuilder()
        sb.append("━━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("IMEI SCANNED\n")
        sb.append("━━━━━━━━━━━━━━━━━━━━━\n\n")

        scannedBoxes.forEachIndexed { index, box ->
            sb.append("${index + 1}. ")
            if (box.model?.isNotEmpty() == true) {
                sb.append("${box.model} ")
            }
            if (box.capacity?.isNotEmpty() == true) {
                sb.append("${box.capacity} ")
            }
            if (box.color?.isNotEmpty() == true) {
                sb.append("${box.color}")
            }
            sb.append("\n")
            if (box.imei?.isNotEmpty() == true) {
                sb.append("   IMEI: ${box.imei}\n")
            }
            if (box.serial?.isNotEmpty() == true) {
                sb.append("   Serial: ${box.serial}\n")
            }
            sb.append("\n")
        }

        scannedListText.text = sb.toString()
        // Ensure menu state is updated when list changes
        invalidateOptionsMenu()
    }

    private fun clearScannedBoxes() {
        if (scannedBoxes.isEmpty()) {
            Toast.makeText(this, "No boxes to clear", Toast.LENGTH_SHORT).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Clear All Boxes?")
            .setMessage("This will remove ${scannedBoxes.size} scanned boxes from memory.")
            .setPositiveButton("Clear") { _, _ ->
                scannedBoxes.clear()
                updateScannedCount()
                updateScannedList()
                updateStatus("🗑️ Cleared all boxes")
                statusHandler.postDelayed(hideStatusRunnable, HIDE_STATUS_DELAY)
                // Update menu state
                invalidateOptionsMenu()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun uploadToGoogleSheets() {
        if (scannedBoxes.isEmpty()) {
            Toast.makeText(this, "No boxes to upload", Toast.LENGTH_SHORT).show()
            return
        }

        if (!isSignedIn) {
            Toast.makeText(this, "Please sign in first", Toast.LENGTH_SHORT).show()
            signInToGoogle()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Upload to Your Sheet?")
            .setMessage("Upload ${scannedBoxes.size} boxes to your personal Google Sheet?")
            .setPositiveButton("Upload") { _, _ ->
                performUpload()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performUpload() {
        showProgress(true)
        updateStatus("📤 Uploading ${scannedBoxes.size} boxes...")
        statusHandler.removeCallbacks(hideStatusRunnable)

        lifecycleScope.launch {
            try {
                // new IMEI-Only Upload function
                val imeiList = scannedBoxes.mapNotNull { it.imei }
                val result = googleSheetsIntegration.uploadImeiListBatch(imeiList)


                runOnUiThread {
                    showProgress(false)

                    result.onSuccess { message ->
                        updateStatus("✅ $message")
                        statusHandler.postDelayed(hideStatusRunnable, HIDE_STATUS_DELAY)
                        Toast.makeText(
                            this@MainActivity,
                            message,
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { error ->
                        updateStatus("❌ Upload failed: ${error.message}")
                        Toast.makeText(
                            this@MainActivity,
                            "Upload failed: ${error.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    // Update menu state regardless of success/failure
                    invalidateOptionsMenu()
                }

            } catch (e: com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException) {
                runOnUiThread {
                    showProgress(false)
                    startActivityForResult(e.intent, REQUEST_CODE_AUTHORIZATION)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Upload error", e)
                runOnUiThread {
                    showProgress(false)
                    updateStatus("❌ Upload failed: ${e.message}")
                    statusHandler.postDelayed(hideStatusRunnable, HIDE_STATUS_DELAY)
                    Toast.makeText(
                        this@MainActivity,
                        "Upload failed: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun updateStatus(message: String) {
        statusHandler.removeCallbacks(hideStatusRunnable)
        statusText.text = message
        Log.d(TAG, "Status: $message")
    }

    private fun showProgress(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(baseContext, it) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_PERMISSIONS) {
            if (allPermissionsGranted()) {
                startCamera()
            } else {
                Toast.makeText(
                    this,
                    "Camera permission required for scanning",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        when (requestCode) {
            REQUEST_CODE_SIGN_IN -> {
                try {
                    val task = GoogleSignIn.getSignedInAccountFromIntent(data)
                    val account = task.getResult(ApiException::class.java)
                    handleSignInResult(account, isReturningUser = false)
                } catch (e: ApiException) {
                    Log.e(TAG, "Sign in failed", e)
                    Toast.makeText(this, "Sign in failed: ${e.message}", Toast.LENGTH_LONG).show()
                    // Update menu state
                    invalidateOptionsMenu()
                }
            }
            REQUEST_CODE_AUTHORIZATION -> {
                if (resultCode == RESULT_OK) {
                    performUpload()
                } else {
                    Toast.makeText(this, "Authorization required for upload", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showRenameSheetDialog() {
        if (!userPreferences.hasSpreadsheet()) {
            Toast.makeText(this, "No sheet is currently connected.", Toast.LENGTH_SHORT).show()
            return
        }

        val builder = AlertDialog.Builder(this)
        builder.setTitle("Rename Current Sheet")
        builder.setMessage("Enter the new name for your spreadsheet.")

        val input = EditText(this).apply {
            // You can pre-fill the current name if you want, but it's optional
            // hint = "Current name: ${userPreferences.sheetTitle}"
        }
        builder.setView(input)

        builder.setPositiveButton("Rename") { dialog, _ ->
            val newTitle = input.text.toString().trim()
            if (newTitle.isNotEmpty()) {
                val spreadsheetId = userPreferences.spreadsheetId!!
                renameSheet(spreadsheetId, newTitle)
            } else {
                Toast.makeText(this, "New name cannot be empty", Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
        }
        builder.setNegativeButton("Cancel", null)
        builder.show()
    }

    private fun renameSheet(spreadsheetId: String, newTitle: String) {
        showProgress(true)
        updateStatus("Renaming sheet...")
        lifecycleScope.launch {
            val result = googleSheetsIntegration.renameSpreadsheet(spreadsheetId, newTitle)
            runOnUiThread {
                showProgress(false)
                result.onSuccess { successMessage ->
                    updateStatus(successMessage)
                    Toast.makeText(this@MainActivity, successMessage, Toast.LENGTH_LONG).show()
                }.onFailure { error ->
                    updateStatus("❌ Rename failed: ${error.message}")
                    Toast.makeText(this@MainActivity, "Rename failed: ${error.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showSheetSelectionDialog() {
        showProgress(true)
        updateStatus("Fetching your spreadsheets...")
        lifecycleScope.launch {
            val result = googleSheetsIntegration.listUserSpreadsheets()
            runOnUiThread {
                showProgress(false)
                result.onSuccess { sheets ->
                    if (sheets.isEmpty()) {
                        updateStatus("No spreadsheets found.")
                        Toast.makeText(this@MainActivity, "You don't have any Google Sheets files.", Toast.LENGTH_LONG).show()
                        return@runOnUiThread
                    }
                    val sheetNames = sheets.map { it.name }.toTypedArray()
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Select a Spreadsheet")
                        .setItems(sheetNames) { dialog, which ->
                            val selectedSheet = sheets[which]
                            connectToSheet(selectedSheet.id, selectedSheet.name)
                            dialog.dismiss()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }.onFailure { error ->
                    updateStatus("❌ Error fetching sheets: ${error.message}")
                    Toast.makeText(this@MainActivity, "Error: ${error.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun connectToSheet(spreadsheetId: String, spreadsheetTitle: String) {
        val sheetUrl = "https://docs.google.com/spreadsheets/d/$spreadsheetId/edit"
        userPreferences.saveUserInfo(
            email = userPreferences.userEmail!!,
            name = userPreferences.displayName,
            spreadsheetId = spreadsheetId,
            sheetUrl = sheetUrl
        )
        googleSheetsIntegration.setSpreadsheetId(spreadsheetId)
        updateStatus("✅ Connected to: $spreadsheetTitle")
        Toast.makeText(this, "Connected to '$spreadsheetTitle'", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        toneGenerator?.release()
        textAnalyzer.cleanup()
    }
}
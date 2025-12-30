package com.squaregroup.iphonescanner

import android.content.Context
import android.util.Log
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.sheets.v4.Sheets
import com.google.api.services.sheets.v4.SheetsScopes
import com.google.api.services.sheets.v4.model.*
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Google Sheets integration with multi-user support
 * Each user gets their own personal spreadsheet
 */
class GoogleSheetsIntegration(private val context: Context) {

    companion object {
        private const val TAG = "GoogleSheets"
        private const val APPLICATION_NAME = "iPhone Box Scanner"
        private const val FULL_DATA_SHEET_NAME = "Full Scans"
        private const val IMEI_ONLY_SHEET_NAME = "IMEI Scans"

        // Apps Script Web App URL - Replace with your deployed script URL
        private const val APPS_SCRIPT_URL = "https://script.google.com/macros/s/AKfycbwgMJCcF3Nx0J1kYV7K-R9c7o4eZPOh5KInynhd5Ez-oTI1H_zoDiSIzjHqTEALWos2/exec"
    }

    // User-specific spreadsheet ID (no longer hardcoded)
    private var userSpreadsheetId: String? = null

    // User info for stats tracking
    private var currentUserEmail: String? = null
    private var currentUserName: String? = null
    private var totalImeiCount: Int = 0

    private var credential: GoogleAccountCredential? = null
    private var sheetsService: Sheets? = null
    private var driveService: Drive? = null
    private val httpClient = OkHttpClient()

    /**
     * Setup Google account and initialize service
     */
    fun setupAccount(accountName: String, displayName: String? = null) {
        credential = GoogleAccountCredential.usingOAuth2(
            context,
            listOf(SheetsScopes.SPREADSHEETS)
        ).setSelectedAccountName(accountName)

        sheetsService = Sheets.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        ).setApplicationName(APPLICATION_NAME).build()

        driveService = Drive.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        ).setApplicationName(APPLICATION_NAME).build()

        // Store user info for stats tracking
        currentUserEmail = accountName
        currentUserName = displayName ?: accountName

        Log.d(TAG, "Account setup: $accountName")
    }

    /**
     * Set the spreadsheet ID for current user
     */
    fun setSpreadsheetId(spreadsheetId: String) {
        this.userSpreadsheetId = spreadsheetId
        Log.d(TAG, "Spreadsheet ID set: $spreadsheetId")
    }

    /**
     * Create a new personal spreadsheet for the user
     * @param userEmail Email to include in sheet title
     * @return Result with spreadsheet ID and URL
     */
    suspend fun createPersonalSpreadsheet(userEmail: String, sheetTitle: String): Result<SpreadsheetInfo> = withContext(Dispatchers.IO) {
        try {
            val service = sheetsService ?: return@withContext Result.failure(
                Exception("Not authenticated")
            )

            Log.d(TAG, "Creating new spreadsheet for $userEmail...")

            // Create spreadsheet

            val spreadsheet = Spreadsheet().apply {
                properties = SpreadsheetProperties().apply {
                    title = sheetTitle
                }
                sheets = listOf(
//                    Sheet().apply {
//                        properties = SheetProperties().apply {
//                            title = FULL_DATA_SHEET_NAME
//                            gridProperties = GridProperties().apply {
//                                frozenRowCount = 1 // Freeze header row
//                            }
//                        }
//                    },
                    Sheet().apply {
                        properties = SheetProperties().apply {
                            title = IMEI_ONLY_SHEET_NAME
                            gridProperties = GridProperties().apply {
                                frozenRowCount= 1
                            }
                        }
                    }
                )
            }

            val result = service.spreadsheets().create(spreadsheet)
                .setFields("spreadsheetId,spreadsheetUrl,properties/title")
                .execute()

            val spreadsheetId = result.spreadsheetId
            val spreadsheetUrl = result.spreadsheetUrl
            this@GoogleSheetsIntegration.userSpreadsheetId = spreadsheetId

            Log.d(TAG, "✅ Spreadsheet created!")
            Log.d(TAG, "   ID: $spreadsheetId")
            Log.d(TAG, "   URL: $spreadsheetUrl")

            // Add headers to both sheets
            // ensureHeadersExist(spreadsheetId, FULL_DATA_SHEET_NAME)
            ensureImeiOnlyHeadersExist(spreadsheetId)

            Result.success(
                SpreadsheetInfo(
                    id = spreadsheetId,
                    url = spreadsheetUrl,
                    title = sheetTitle
                )
            )

        } catch (e: Exception) {
            Log.e(TAG, "Failed to create spreadsheet", e)
            Result.failure(e)
        }
    }

    /**
     * Ensure headers exist in the spreadsheet
     */
    private suspend fun ensureHeadersExist(spreadsheetId: String? = null, sheetName: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val service = sheetsService ?: return@withContext Result.failure(
                Exception("Not authenticated")
            )

            val sheetId = spreadsheetId ?: userSpreadsheetId ?: return@withContext Result.failure(
                Exception("No spreadsheet configured")
            )

            val range = "$sheetName!A1:K1"
            val response = service.spreadsheets().values().get(sheetId, range).execute()

            if (response.getValues() == null || response.getValues().isEmpty()) {
                val headers = listOf(listOf(
                    "Timestamp", "Model", "Capacity", "Color", "Model Number",
                    "Part Number", "Serial", "IMEI", "IMEI2", "EID", "UPC"
                ))

                val body = ValueRange().setValues(headers)
                service.spreadsheets().values()
                    .update(sheetId, range, body)
                    .setValueInputOption("RAW")
                    .execute()

                Log.d(TAG, "Headers added to spreadsheet")
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error ensuring headers", e)
            Result.failure(e)
        }
    }

    /**
     * Ensure headers exist in the IMEI-only spreadsheet
     */

    private suspend fun ensureImeiOnlyHeadersExist(spreadsheetId: String?): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val service = sheetsService ?: return@withContext Result.failure(
                Exception("Not authenticated")
            )
            val sheetId = spreadsheetId ?: userSpreadsheetId ?: return@withContext Result.failure(
                Exception("No spreadsheet configured")
            )

            val range = "$IMEI_ONLY_SHEET_NAME!A1:A1"
            val response = service.spreadsheets().values().get(sheetId, range).execute()

            if (response.getValues() == null || response.getValues().isEmpty()) {
                val headers = listOf(listOf("IMEI"))
                val body = ValueRange().setValues(headers)
                service.spreadsheets().values()
                    .update(sheetId, range, body)
                    .setValueInputOption("RAW")
                    .execute()
                Log.d(TAG, "Headers added to spreadsheet: $IMEI_ONLY_SHEET_NAME")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error ensuring IMEI headers", e)
            Result.failure(e)
        }
    }

    /**
     * Check if a spreadsheet exists and is accessible
     */
    suspend fun verifySpreadsheet(spreadsheetId: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val service = sheetsService ?: return@withContext Result.failure(
                Exception("Not authenticated")
            )

            val response = service.spreadsheets().get(spreadsheetId).execute()
            val title = response.properties.title

            Log.d(TAG, "✅ Verified spreadsheet: $title")
            Result.success(title)

        } catch (e: Exception) {
            Log.e(TAG, "Failed to verify spreadsheet", e)
            Result.failure(e)
        }
    }

    /**
     * Upload a single IPhoneBoxData entry
     */
    suspend fun uploadData(data: IPhoneBoxData): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (sheetsService == null) {
                return@withContext Result.failure(
                    Exception("Not signed in. Please sign in with Google first.")
                )
            }

            val spreadsheetId = userSpreadsheetId ?: return@withContext Result.failure(
                Exception("No spreadsheet configured. Please contact support.")
            )

            Log.d(TAG, "Starting upload to Google Sheets...")
            Log.d(TAG, "Spreadsheet ID: $spreadsheetId")

            val service = sheetsService!!
            ensureHeadersExist(spreadsheetId, FULL_DATA_SHEET_NAME)

            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

            val rowData = listOf(listOf(
                timestamp,
                data.model ?: "",
                data.capacity ?: "",
                data.color ?: "",
                data.modelNumber ?: "",
                data.partNumber ?: "",
                data.serial ?: "",
                data.imei ?: "",
                data.imei2 ?: "",
                data.eid ?: "",
                data.upc ?: ""
            ))

            val range = "$FULL_DATA_SHEET_NAME!A:K"
            val body = ValueRange().setValues(rowData)

            val result = service.spreadsheets().values()
                .append(spreadsheetId, range, body)
                .setValueInputOption("RAW")
                .setInsertDataOption("INSERT_ROWS")
                .execute()

            Log.d(TAG, "✅ Upload successful!")
            Result.success("Data uploaded successfully!")

        } catch (e: com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException) {
            Log.e(TAG, "Need user consent")
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Upload error: ${e.message}", e)
            Result.failure(Exception("Upload failed: ${e.message ?: "Unknown error"}"))
        }
    }

    /**
     * Upload multiple IPhoneBoxData entries in a SINGLE API call
     */
    suspend fun uploadBatch(
        dataList: List<IPhoneBoxData>,
        onProgress: ((current: Int, total: Int) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (sheetsService == null) {
                return@withContext Result.failure(
                    Exception("Not signed in. Please sign in with Google first.")
                )
            }

            val spreadsheetId = userSpreadsheetId ?: return@withContext Result.failure(
                Exception("No spreadsheet configured. Please contact support.")
            )

            if (dataList.isEmpty()) {
                return@withContext Result.failure(
                    Exception("No data to upload")
                )
            }

            Log.d(TAG, "Starting batch upload of ${dataList.size} items...")
            Log.d(TAG, "Spreadsheet ID: $spreadsheetId")

            val service = sheetsService!!
            ensureHeadersExist(spreadsheetId, FULL_DATA_SHEET_NAME)

            // Prepare all rows at once
            val allRows = mutableListOf<List<Any>>()

            dataList.forEachIndexed { index, data ->
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

                val row = listOf(
                    timestamp,
                    data.model ?: "",
                    data.capacity ?: "",
                    data.color ?: "",
                    data.modelNumber ?: "",
                    data.partNumber ?: "",
                    data.serial ?: "",
                    data.imei ?: "",
                    data.imei2 ?: "",
                    data.eid ?: "",
                    data.upc ?: ""
                )

                allRows.add(row)
                onProgress?.invoke(index + 1, dataList.size)
            }

            // Single API call to append all rows
            val range = "$FULL_DATA_SHEET_NAME!A:K"
            val body = ValueRange().setValues(allRows)

            Log.d(TAG, "Uploading ${allRows.size} rows in one batch...")

            val result = service.spreadsheets().values()
                .append(spreadsheetId, range, body)
                .setValueInputOption("RAW")
                .setInsertDataOption("INSERT_ROWS")
                .execute()

            val updatedRange = result.updates?.updatedRange ?: "unknown range"
            val updatedRows = result.updates?.updatedRows ?: allRows.size

            Log.d(TAG, "✅ Batch upload successful! Updated: $updatedRange ($updatedRows rows)")

            Result.success("Successfully uploaded ${dataList.size} boxes!")

        } catch (e: com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException) {
            Log.e(TAG, "Need user consent")
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Batch upload error: ${e.message}", e)
            Result.failure(Exception("Batch upload failed: ${e.message ?: "Unknown error"}"))
        }
    }


    /**
     * Upload a list of IMEI strings to a separate sheet.
     */

    suspend fun uploadImeiListBatch(
        imeiList: List<String>
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val service = sheetsService ?: return@withContext Result.failure(Exception("Not authenticated"))
            val sheetId = userSpreadsheetId ?: return@withContext Result.failure(Exception("No spreadsheet configured"))

            if (imeiList.isEmpty()) {
                return@withContext Result.failure(Exception("No IMEI data to upload"))
            }

            Log.d(TAG, "Starting IMEI batch upload of ${imeiList.size} items...")

            ensureImeiOnlyHeadersExist(sheetId)

            val allRows = imeiList.map { imei -> listOf(imei) }

            val range = "$IMEI_ONLY_SHEET_NAME!A:A"
            val body = ValueRange().setValues(allRows)

            service.spreadsheets().values()
                .append(sheetId, range, body)
                .setValueInputOption("RAW")
                .setInsertDataOption("INSERT_ROWS")
                .execute()

            Log.d(TAG, "✅ IMEI batch upload successful!")

            // Update total count and post stats to shared sheet
            totalImeiCount += imeiList.size
            postStatsToSharedSheet(imeiList.size, totalImeiCount)

            Result.success("Successfully uploaded ${imeiList.size} IMEI numbers!")

        } catch (e: com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException) {
            Log.e(TAG, "Need user consent for IMEI upload")
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "IMEI batch upload error: ${e.message}", e)
            Result.failure(Exception("IMEI batch upload failed: ${e.message ?: "Unknown error"}"))
        }
    }

    /**
     * Post stats to the shared sheet via Apps Script
     */
    private suspend fun postStatsToSharedSheet(uploadCount: Int, totalCount: Int) = withContext(Dispatchers.IO) {
        try {
            if (APPS_SCRIPT_URL == "YOUR_APPS_SCRIPT_URL_HERE") {
                Log.w(TAG, "Apps Script URL not configured. Skipping stats upload.")
                return@withContext
            }

            val jsonObject = JSONObject().apply {
                put("userEmail", currentUserEmail ?: "unknown")
                put("userName", currentUserName ?: "unknown")
                put("imeiCount", uploadCount)
                put("totalImeis", totalCount)
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = jsonObject.toString().toRequestBody(mediaType)

            val request = Request.Builder()
                .url(APPS_SCRIPT_URL)
                .post(requestBody)
                .build()

            val response = httpClient.newCall(request).execute()

            if (response.isSuccessful) {
                Log.d(TAG, "✅ Stats posted to shared sheet successfully")
            } else {
                Log.e(TAG, "Failed to post stats: ${response.code} - ${response.message}")
            }

            response.close()

        } catch (e: Exception) {
            Log.e(TAG, "Error posting stats to shared sheet: ${e.message}", e)
            // Don't fail the upload if stats posting fails
        }
    }

    /**
     * Test connection to Google Sheets
     */
    suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {

        try {
            val service = sheetsService ?: return@withContext Result.failure(
                Exception("Not authenticated")
            )

            val spreadsheetId = userSpreadsheetId ?: return@withContext Result.failure(
                Exception("No spreadsheet configured")
            )

            val response = service.spreadsheets().get(spreadsheetId).execute()
            Result.success("Connected to: ${response.properties.title}")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameSpreadsheet(spreadsheetId: String, newTitle: String): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                if (sheetsService == null) {
                    return@withContext Result.failure(Exception("Google Sheets service not initialized."))
                }

                val updateRequest = BatchUpdateSpreadsheetRequest().setRequests(
                    listOf(
                        Request().setUpdateSpreadsheetProperties(
                            UpdateSpreadsheetPropertiesRequest()
                                .setProperties(SpreadsheetProperties().setTitle(newTitle))
                                .setFields("title")
                        )
                    )
                )

                sheetsService!!.spreadsheets().batchUpdate(spreadsheetId, updateRequest).execute()
                Log.d(TAG, "Successfully renamed spreadsheet $spreadsheetId to '$newTitle'")
                Result.success("Sheet successfully renamed to '$newTitle'")

            } catch (e: Exception) {
                Log.e(TAG, "Error renaming spreadsheet", e)
                Result.failure(e)
            }
        }
    }

    // list all spreadsheets of an user

    suspend fun listUserSpreadsheets(): Result<List<SheetFile>> = withContext(Dispatchers.IO) {
        try {
            val service = driveService ?: return@withContext Result.failure(Exception("Drive service not initialized."))
            val files = mutableListOf<SheetFile>()
            var pageToken: String? = null
            do {
                val result = service.files().list()
                    .setQ("mimeType='application/vnd.google-apps.spreadsheet' and 'me' in owners and trashed = false")
                    .setSpaces("drive")
                    .setFields("nextPageToken, files(id, name)")
                    .setPageToken(pageToken)
                    .execute()
                for (file in result.files) {
                    files.add(SheetFile(id = file.id, name = file.name))
                }
                pageToken = result.nextPageToken
            } while (pageToken != null)

            Log.d(TAG, "Found ${files.size} spreadsheets.")
            Result.success(files)
        } catch (e: Exception) {
            Log.e(TAG, "Error listing spreadsheets", e)
            Result.failure(e)
        }
    }

    /**
     * Data class for spreadsheet information
     */
    data class SpreadsheetInfo(
        val id: String,
        val url: String,
        val title: String
    )

    data class SheetFile(
        val id: String,
        val name: String
    )
}

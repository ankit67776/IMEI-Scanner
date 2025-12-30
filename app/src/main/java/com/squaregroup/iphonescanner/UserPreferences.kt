package com.squaregroup.iphonescanner

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * Manages user-specific preferences including Google account and spreadsheet ID
 * Each user gets their own personal Google Sheet
 */
class UserPreferences(context: Context) {

    companion object {
        private const val TAG = "UserPreferences"
        private const val PREFS_NAME = "iphone_scanner_prefs"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_SPREADSHEET_ID = "spreadsheet_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_SHEET_URL = "sheet_url"
    }

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Current signed-in user's email
     */
    var userEmail: String?
        get() = prefs.getString(KEY_USER_EMAIL, null)
        set(value) {
            prefs.edit().putString(KEY_USER_EMAIL, value).apply()
            Log.d(TAG, "User email saved: $value")
        }

    /**
     * User's personal spreadsheet ID
     */
    var spreadsheetId: String?
        get() = prefs.getString(KEY_SPREADSHEET_ID, null)
        set(value) {
            prefs.edit().putString(KEY_SPREADSHEET_ID, value).apply()
            Log.d(TAG, "Spreadsheet ID saved: $value")
        }

    /**
     * User's display name
     */
    var displayName: String?
        get() = prefs.getString(KEY_DISPLAY_NAME, null)
        set(value) {
            prefs.edit().putString(KEY_DISPLAY_NAME, value).apply()
        }

    /**
     * Full URL to user's sheet
     */
    var sheetUrl: String?
        get() = prefs.getString(KEY_SHEET_URL, null)
        set(value) {
            prefs.edit().putString(KEY_SHEET_URL, value).apply()
        }

    /**
     * Check if user has a configured spreadsheet
     */
    fun hasSpreadsheet(): Boolean {
        return !spreadsheetId.isNullOrEmpty()
    }

    /**
     * Check if user is signed in
     */
    fun isSignedIn(): Boolean {
        return !userEmail.isNullOrEmpty()
    }

    /**
     * Clear all user data (sign out)
     */
    fun clear() {
        prefs.edit().clear().apply()
        Log.d(TAG, "User preferences cleared")
    }

    /**
     * Get short display info for UI
     */
    fun getDisplayInfo(): String {
        return displayName ?: userEmail ?: "Not signed in"
    }

    /**
     * Save complete user info
     */
    fun saveUserInfo(email: String, name: String?, spreadsheetId: String?, sheetUrl: String?) {
        prefs.edit().apply {
            putString(KEY_USER_EMAIL, email)
            putString(KEY_DISPLAY_NAME, name)
            if (spreadsheetId != null) {
                putString(KEY_SPREADSHEET_ID, spreadsheetId)
            }
            if (sheetUrl != null) {
                putString(KEY_SHEET_URL, sheetUrl)
            }
            apply()
        }
        Log.d(TAG, "Complete user info saved: $email")
    }
}
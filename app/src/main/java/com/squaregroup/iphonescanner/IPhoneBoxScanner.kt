package com.squaregroup.iphonescanner

import android.util.Log
import java.util.regex.Pattern

/**
 * Scanner for extracting iPhone box information from OCR text
 * Parses product details and device identifiers
 */
class IPhoneBoxScanner {

    companion object {
        private const val TAG = "IPhoneBoxScanner"
    }

    /**
     * Result class containing all extracted data
     */
    data class ScanResult(
        val isSuccess: Boolean,
        val productDetails: ProductDetails?,
        val identifiers: DeviceIdentifiers?,
        val rawText: String = ""
    )

    /**
     * Product information from the box
     */
    data class ProductDetails(
        val deviceName: String = "",
        val modelNumber: String = "",
        val color: String = "",
        val storageCapacity: String = "",
        val partNumber: String = "",
        val serialNumber: String = ""
    )

    /**
     * Device identifiers (IMEI, serial, etc.)
     */
    data class DeviceIdentifiers(
        val imei: String = "",
        val imei2: String? = null,
        val serialNumber: String = "",
        val eid: String = "",
        val meid: String = "",
        val upc: String = ""
    )

    /**
     * Scan iPhone box text and extract all information
     */
    fun scanIPhoneBox(text: String): ScanResult {
        Log.d(TAG, "Scanning text: ${text.take(200)}...")

        val productDetails = extractProductDetails(text)
        val identifiers = extractIdentifiers(text)

        val isSuccess = isValidScan(productDetails, identifiers)

        return ScanResult(
            isSuccess = isSuccess,
            productDetails = productDetails,
            identifiers = identifiers,
            rawText = text
        )
    }

    /**
     * Extract product details from text
     */
    private fun extractProductDetails(text: String): ProductDetails {
        return ProductDetails(
            deviceName = extractDeviceName(text),
            modelNumber = extractModelNumber(text),
            color = extractColor(text),
            storageCapacity = extractStorage(text),
            partNumber = extractPartNumber(text),
            serialNumber = extractSerialNumber(text)
        )
    }

    /**
     * Extract device identifiers from text
     */
    private fun extractIdentifiers(text: String): DeviceIdentifiers {
        val imeis = extractIMEIs(text)

        return DeviceIdentifiers(
            imei = imeis.firstOrNull() ?: "",
            imei2 = imeis.getOrNull(1),
            serialNumber = extractSerialNumber(text),
            eid = extractEID(text),
            meid = extractMEID(text),
            upc = extractUPC(text)
        )
    }

    /**
     * Extract iPhone device name (e.g., "iPhone 15 Pro Max")
     */
    private fun extractDeviceName(text: String): String {
        // Pattern to match iPhone model names
        val patterns = listOf(
            "iPhone\\s*\\d+\\s*Pro\\s*Max",
            "iPhone\\s*\\d+\\s*Plus",
            "iPhone\\s*\\d+\\s*Pro",
            "iPhone\\s*\\d+",
            "iPhone\\s*SE",
            "iPhone\\s*XS\\s*Max",
            "iPhone\\s*XR",
            "iPhone\\s*XS",
            "iPhone\\s*X"
        )

        for (pattern in patterns) {
            val matcher = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE).matcher(text)
            if (matcher.find()) {
                return matcher.group().replace("\\s+".toRegex(), " ").trim()
            }
        }

        return ""
    }

    /**
     * Extract model number (e.g., "A2848", "MLX03LL/A")
     */
    private fun extractModelNumber(text: String): String {
        // Pattern for model numbers like A2848, A1234
        val aModelPattern = Pattern.compile("\\bA\\d{4}\\b")
        var matcher = aModelPattern.matcher(text)
        if (matcher.find()) {
            return matcher.group()
        }

        // Pattern for full model numbers like MLX03LL/A
        val fullModelPattern = Pattern.compile("\\b[A-Z]{3,5}\\d{2}[A-Z]{2}/[A-Z]\\b")
        matcher = fullModelPattern.matcher(text)
        if (matcher.find()) {
            return matcher.group()
        }

        return ""
    }

    /**
     * Extract color from common iPhone colors
     */
    private fun extractColor(text: String): String {
        val colors = listOf(
            "Natural Titanium", "Blue Titanium", "White Titanium", "Black Titanium",
            "Deep Purple", "Gold", "Silver", "Space Black", "Space Gray",
            "Graphite", "Pacific Blue", "Sierra Blue", "Alpine Green",
            "Midnight", "Starlight", "Blue", "Pink", "Yellow", "Green",
            "Red", "White", "Black", "Purple", "Coral", "Jet Black"
        )

        // Check for each color in the text (case insensitive)
        for (color in colors) {
            if (text.contains(color, ignoreCase = true)) {
                return color
            }
        }

        return ""
    }

    /**
     * Extract storage capacity (e.g., "128GB", "256GB", "1TB")
     */
    private fun extractStorage(text: String): String {
        val storagePattern = Pattern.compile("\\b(\\d+)(GB|TB)\\b", Pattern.CASE_INSENSITIVE)
        val matcher = storagePattern.matcher(text)

        if (matcher.find()) {
            return matcher.group().uppercase()
        }

        return ""
    }

    /**
     * Extract part number (e.g., "MLX03LL/A")
     */
    private fun extractPartNumber(text: String): String {
        // Part number pattern: Letters + Numbers + Letters / Letter
        val partPattern = Pattern.compile("\\b([A-Z]{3,5}\\d{2}[A-Z]{2}/[A-Z])\\b")
        val matcher = partPattern.matcher(text)

        if (matcher.find()) {
            return matcher.group()
        }

        return ""
    }

    /**
     * Extract serial number
     */
    private fun extractSerialNumber(text: String): String {
        // Look for "Serial" or "S/N" followed by the serial number
        val serialPatterns = listOf(
            "(?:Serial|S/N|SN)\\s*:?\\s*([A-Z0-9]{12})",
            "(?:Serial|S/N|SN)\\s*:?\\s*([A-Z0-9]{10,14})"
        )

        for (pattern in serialPatterns) {
            val matcher = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE).matcher(text)
            if (matcher.find()) {
                return matcher.group(1) ?: ""
            }
        }

        // If no labeled serial found, look for 12-character alphanumeric
        val genericPattern = Pattern.compile("\\b[A-Z0-9]{12}\\b")
        val matcher = genericPattern.matcher(text)
        if (matcher.find()) {
            return matcher.group()
        }

        return ""
    }

    /**
     *  Validates a number using Luhn algorithm
     *  @param code The number string to validate.
     *  @return True if the code is valid, false otherwise.
     */

    private fun isValidLuhn(code: String): Boolean{
        if(code.length != 15 || !code.all { it.isDigit() }) {
            return false;
        }
        var sum = 0;
        var alternate = false;
        for(i in code.length - 1 downTo 0) {
            var n = Character.getNumericValue(code[i])
            if(alternate) {
                n *= 2
                if(n > 9) {
                    n = (n%10)+1
                }
            }
            sum += n
            alternate = !alternate
        }
        return (sum % 10 == 0)
    }

    /**
     * Extract IMEI numbers (can have IMEI and IMEI2 for dual-SIM)
     * Robust extraction that handles:
     * - Multiple spaces/special characters
     * - Various separators (spaces, dashes, dots) in the IMEI
     * - Different label formats (IMEI, ESN/SERIAL, SERIAL #, etc.)
     *
     * Examples:
     * - IMEI: 357154678374137
     * - IMEI / MEID : 357 154 678 374 137
     * - ESN/SERIAL # 357-154-678-374-137
     * - ESN / SERIAL  #  357.154.678.374.137
     */
    private fun extractIMEIs(text: String): List<String> {
        val imeis = mutableListOf<String>()

        // Normalize text: replace multiple spaces/special chars with single space
        val normalizedText = text.replace("[\\s\\.\\-_]+".toRegex(), " ")

        // Pattern 1: Standard IMEI/MEID format
        // Matches: IMEI, IMEI/MEID, IMEI / MEID, etc.
        val imeiPattern = Pattern.compile(
            "(?:IMEI\\s*\\/\\s*MEID|IMEI)(?!2)\\s*[:\\s]*([\\d\\s\\-\\.]{17,25})",
            Pattern.CASE_INSENSITIVE
        )
        var matcher = imeiPattern.matcher(normalizedText)

        while (matcher.find()) {
            val rawImei = matcher.group(1)
            val cleanImei = cleanDigits(rawImei)
            if (cleanImei.length == 15 && !imeis.contains(cleanImei) && isValidLuhn(cleanImei)) {
                imeis.add(cleanImei)
                Log.d(TAG, "Found IMEI (standard format): $cleanImei (from: $rawImei)")
            }
        }

        // Pattern 2: ESN/SERIAL # format
        // Matches: ESN/SERIAL #, ESN / SERIAL #, ESN#, etc.
        val esnPattern = Pattern.compile(
            "(?:ESN\\s*\\/\\s*SERIAL|ESN)\\s*#?\\s*([\\d\\s\\-\\.]{17,25})",
            Pattern.CASE_INSENSITIVE
        )
        matcher = esnPattern.matcher(normalizedText)

        while (matcher.find()) {
            val rawImei = matcher.group(1)
            val cleanImei = cleanDigits(rawImei)
            if (cleanImei.length == 15 && !imeis.contains(cleanImei) && isValidLuhn(cleanImei)) {
                imeis.add(cleanImei)
                Log.d(TAG, "Found IMEI (ESN/SERIAL format): $cleanImei (from: $rawImei)")
            }
        }

        // Pattern 3: SERIAL # format (fallback)
        // Matches: SERIAL #, SERIAL#, SERIAL :, etc.
        if (imeis.isEmpty()) {
            val serialPattern = Pattern.compile(
                "(?:SERIAL)\\s*[#:\\s]*([\\d\\s\\-\\.]{17,25})",
                Pattern.CASE_INSENSITIVE
            )
            matcher = serialPattern.matcher(normalizedText)

            while (matcher.find()) {
                val rawImei = matcher.group(1)
                val cleanImei = cleanDigits(rawImei)
                if (cleanImei.length == 15 && !imeis.contains(cleanImei) && isValidLuhn(cleanImei)) {
                    imeis.add(cleanImei)
                    Log.d(TAG, "Found IMEI (SERIAL # format): $cleanImei (from: $rawImei)")
                }
            }
        }

        // Pattern 4: Unlabeled 15-digit sequences (last resort)
        // Only if no labeled IMEI found
        if (imeis.isEmpty()) {
            val genericPattern = Pattern.compile("([\\d\\s\\-\\.]{17,25})")
            matcher = genericPattern.matcher(normalizedText)

            while (matcher.find() && imeis.size < 2) {
                val rawNumber = matcher.group(1)
                val cleanNumber = cleanDigits(rawNumber)
                if (cleanNumber.length == 15 && !imeis.contains(cleanNumber) && isValidLuhn(cleanNumber)) {
                    imeis.add(cleanNumber)
                    Log.d(TAG, "Found IMEI (unlabeled): $cleanNumber (from: $rawNumber)")
                }
            }
        }

        if (imeis.isEmpty()) {
            Log.d(TAG, "No valid IMEI found in text")
        } else {
            Log.d(TAG, "Extracted ${imeis.size} IMEI(s): ${imeis.joinToString(", ")}")
        }

        return imeis
    }

    /**
     * Clean a string to contain only digits
     * Removes spaces, dashes, dots, and any other non-digit characters
     */
    private fun cleanDigits(input: String?): String {
        return input?.replace("[^0-9]".toRegex(), "") ?: ""
    }

    /**
     * Extract EID (eSIM identifier)
     */
    private fun extractEID(text: String): String {
        // EID pattern: typically 32 digits
        val eidPattern = Pattern.compile("(?:EID)\\s*:?\\s*([0-9]{32})", Pattern.CASE_INSENSITIVE)
        val matcher = eidPattern.matcher(text)

        if (matcher.find()) {
            return matcher.group(1) ?: ""
        }

        return ""
    }

    /**
     * Extract MEID
     */
    private fun extractMEID(text: String): String {
        // MEID pattern: 14 hex digits
        val meidPattern = Pattern.compile("(?:MEID)\\s*:?\\s*([A-F0-9]{14})", Pattern.CASE_INSENSITIVE)
        val matcher = meidPattern.matcher(text)

        if (matcher.find()) {
            return matcher.group(1) ?: ""
        }

        return ""
    }

    /**
     * Extract UPC barcode
     */
    private fun extractUPC(text: String): String {
        // UPC pattern: 12 digits
        val upcPattern = Pattern.compile("\\b(\\d{12})\\b")
        val matcher = upcPattern.matcher(text)

        // Look for patterns that might be UPC (usually starts with specific prefixes for Apple)
        while (matcher.find()) {
            val upc = matcher.group(1) ?: continue
            // Apple UPCs often start with 190198, 190199, 194252, etc.
            if (upc.startsWith("19019") || upc.startsWith("19425")) {
                return upc
            }
        }

        // If no Apple-specific UPC found, return first 12-digit number
        val genericMatcher = upcPattern.matcher(text)
        if (genericMatcher.find()) {
            return genericMatcher.group(1) ?: ""
        }

        return ""
    }

    /**
     * Check if the scan has enough valid data
     */
    private fun isValidScan(productDetails: ProductDetails, identifiers: DeviceIdentifiers): Boolean {
        val hasProductInfo = productDetails.deviceName.isNotEmpty() ||
                productDetails.modelNumber.isNotEmpty()

        val hasIdentifier = identifiers.imei.isNotEmpty() ||
                identifiers.serialNumber.isNotEmpty()

        return hasProductInfo && hasIdentifier
    }
}

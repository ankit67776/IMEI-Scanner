import kotlinx.coroutines.tasks.await
import kotlin.collections.any
import kotlin.collections.filter
import kotlin.collections.find
import kotlin.collections.firstOrNull
import kotlin.collections.indexOfFirst
import kotlin.collections.map
import kotlin.ranges.until
import kotlin.sequences.toList
import kotlin.text.contains
import kotlin.text.equals
import kotlin.text.isNotEmpty
import kotlin.text.lines
import kotlin.text.matches
import kotlin.text.replace
import kotlin.text.split
import kotlin.text.toIntOrNull
import kotlin.text.toRegex
import kotlin.text.trim
import kotlin.text.uppercase

class IPhoneBoxScannerV2 {

    private val textRecognizer = com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS)

    companion object {
        private const val TAG = "IPhoneBoxScanner"
    }

    suspend fun scanImage(bitmap: android.graphics.Bitmap): com.example.iphonescanner.IPhoneBoxData? {
        return try {
            val image = com.google.mlkit.vision.common.InputImage.fromBitmap(bitmap, 0)
            val visionText = textRecognizer.process(image).await()
            val extractedText = visionText.text

            android.util.Log.d(TAG, "=== ML Kit OCR Result ===")
            android.util.Log.d(TAG, extractedText)
            android.util.Log.d(TAG, "========================")

            extractIPhoneData(extractedText)
        } catch (e: kotlin.Exception) {
            android.util.Log.e(TAG, "Text recognition failed", e)
            null
        }
    }

    fun extractIPhoneData(text: String): com.example.iphonescanner.IPhoneBoxData? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

        android.util.Log.d(TAG, "=== Extracting iPhone Data ===")
        android.util.Log.d(TAG, "Total lines: ${lines.size}")

        // Extract model
        val model = extractModel(lines, text)
        if (model == null) {
            android.util.Log.w(TAG, "❌ No iPhone model found")
            return null
        }
        android.util.Log.d(TAG, "✅ Model: $model")

        // Extract other fields
        val capacity = extractCapacity(text, lines)
        android.util.Log.d(TAG, "✅ Capacity: $capacity")

        val color = extractColor(text, lines)
        android.util.Log.d(TAG, "✅ Color: $color")

        val serial = extractSerial(text, lines)
        android.util.Log.d(TAG, "✅ Serial: ${serial ?: "Not found"}")

        val imei = extractImei(text, lines)
        android.util.Log.d(TAG, "✅ IMEI: ${imei ?: "Not found"}")

        val modelNumber = extractModelNumber(text)
        android.util.Log.d(TAG, "✅ Model Number: ${modelNumber ?: "Not found"}")

        val partNumber = extractPartNumber(text, lines)
        android.util.Log.d(TAG, "✅ Part Number: ${partNumber ?: "Not found"}")

        val eid = extractEID(text)
        android.util.Log.d(TAG, "✅ EID: ${eid ?: "Not found"}")

        val imei2 = extractIMEI2(text)
        android.util.Log.d(TAG, "✅ IMEI2: ${imei2 ?: "Not found"}")

        val upc = extractUPC(text)
        android.util.Log.d(TAG, "✅ UPC: ${upc ?: "Not found"}")

        val result = com.example.iphonescanner.IPhoneBoxData(
            model = model,
            capacity = capacity ?: "Unknown",
            color = color ?: "Unknown",
            serialNumber = serial,
            imei = imei,
            modelNumber = modelNumber,
            partNumber = partNumber,
            eid = eid,
            imei2 = imei2,
            upc = upc
        )

        android.util.Log.d(TAG, "=== Extraction Complete ===")

        return result
    }

    private fun extractModel(lines: List<String>, fullText: String): String? {
        android.util.Log.d(TAG, "--- Extracting Model ---")

        // Strategy 1: Look for standalone "iPhone X" line at the top
        for (i in 0 until kotlin.comparisons.minOf(10, lines.size)) {
            val line = lines[i].trim()
            android.util.Log.d(TAG, "Checking line $i: $line")

            // Match "iPhone Air", "iPhone 16 Pro", etc.
            if (line.matches(
                    kotlin.text.Regex(
                        "^iPhone\\s+.{1,30}$",
                        kotlin.text.RegexOption.IGNORE_CASE
                    )
                ) &&
                !line.contains("Designed", ignoreCase = true) &&
                !line.contains("Includes", ignoreCase = true)) {
                android.util.Log.d(TAG, "✅ Found model (Strategy 1): $line")
                return line.trim()
            }
        }

        // Strategy 2: Look in product details line with part number
        // Format: "MG184LL/A iPhone Air, Space Black, 256GB Model A3260"
        val productPatterns = kotlin.collections.listOf(
            kotlin.text.Regex(
                "[A-Z0-9]{5,}LL/[A-Z]\\s+(iPhone[^,]+?)(?:,|\\s+\\d+GB)",
                kotlin.text.RegexOption.IGNORE_CASE
            ),
            kotlin.text.Regex(
                "\\b(iPhone\\s+[A-Za-z0-9\\s]+?)(?:,|\\s+\\d+\\s*GB)",
                kotlin.text.RegexOption.IGNORE_CASE
            )
        )

        for (pattern in productPatterns) {
            val match = pattern.find(fullText)
            if (match != null && match.groupValues.size > 1) {
                val model = match.groupValues[1].trim()
                if (model.length < 40 && model.length > 5) {
                    android.util.Log.d(TAG, "✅ Found model (Strategy 2): $model")
                    return model
                }
            }
        }

        // Strategy 3: Fallback - any line with iPhone
        for (line in lines) {
            if (line.contains("iPhone", ignoreCase = true) && line.length < 50) {
                val cleaned = line
                    .replace(
                        kotlin.text.Regex(
                            "Designed by.*",
                            kotlin.text.RegexOption.IGNORE_CASE
                        ), "")
                    .replace(kotlin.text.Regex("Product of.*", kotlin.text.RegexOption.IGNORE_CASE), "")
                    .replace(kotlin.text.Regex("Includes.*", kotlin.text.RegexOption.IGNORE_CASE), "")
                    .trim()

                if (cleaned.contains("iPhone", ignoreCase = true) && cleaned.length < 40) {
                    android.util.Log.d(TAG, "✅ Found model (Strategy 3): $cleaned")
                    return cleaned
                }
            }
        }

        android.util.Log.d(TAG, "❌ No model found")
        return null
    }

    private fun extractCapacity(text: String, lines: List<String>): String? {
        val skipPhrases = kotlin.collections.listOf(
            "billion bytes",
            "trillion bytes",
            "1GB =",
            "1TB =",
            "formatted capacity"
        )

        // Look in line with part number first
        val productLine = lines.find {
            it.contains(
                kotlin.text.Regex(
                    "[A-Z0-9]{5,}LL/[A-Z]",
                    kotlin.text.RegexOption.IGNORE_CASE
                )
            )
        }

        if (productLine != null) {
            val pattern =
                kotlin.text.Regex("(\\d+)\\s*(GB|TB)", kotlin.text.RegexOption.IGNORE_CASE)
            val match = pattern.find(productLine)
            if (match != null) {
                return match.value.replace("\\s+".toRegex(), "").uppercase()
            }
        }

        // Search all lines
        for (line in lines) {
            if (skipPhrases.any { line.contains(it, ignoreCase = true) }) continue

            val pattern =
                kotlin.text.Regex("(\\d+)\\s*(GB|TB)", kotlin.text.RegexOption.IGNORE_CASE)
            val match = pattern.find(line)
            if (match != null) {
                val value = match.groupValues[1].toIntOrNull() ?: 0
                val unit = match.groupValues[2].uppercase()

                val validCapacities = if (unit == "GB") kotlin.collections.listOf(
                    64,
                    128,
                    256,
                    512
                ) else kotlin.collections.listOf(1, 2)

                if (value in validCapacities) {
                    return match.value.replace("\\s+".toRegex(), "").uppercase()
                }
            }
        }

        return null
    }

    private fun extractColor(text: String, lines: List<String>): String? {
        val colorWords = kotlin.collections.listOf(
            "Black", "White", "Red", "Blue", "Green", "Purple", "Yellow", "Pink",
            "Space", "Midnight", "Starlight", "Titanium", "Natural", "Desert",
            "Rose", "Gold", "Silver", "Gray", "Grey"
        )

        val skipPhrases = kotlin.collections.listOf(
            "Product of", "Designed by", "Model", "Serial", "IMEI",
            "Includes", "Origin of"
        )

        // Strategy 1: Look in product line
        // Format: "MG184LL/A iPhone Air, Space Black, 256GB"
        val productPattern = kotlin.text.Regex(
            "[A-Z0-9]{5,}LL/[A-Z]\\s+iPhone[^,]+,\\s*([^,]+?)(?:,|\\s+\\d+GB)",
            kotlin.text.RegexOption.IGNORE_CASE
        )
        val match = productPattern.find(text)
        if (match != null && match.groupValues.size > 1) {
            val colorCandidate = match.groupValues[1].trim()
            if (colorCandidate.length < 30 && !colorCandidate.matches(kotlin.text.Regex("\\d+.*"))) {
                return colorCandidate
            }
        }

        // Strategy 2: Search for color words
        for (line in lines) {
            if (skipPhrases.any { line.contains(it, ignoreCase = true) }) continue

            for (color in colorWords) {
                if (line.contains(color, ignoreCase = true)) {
                    val words = line.split(kotlin.text.Regex("[\\s,]+")).filter { it.isNotEmpty() }
                    val idx = words.indexOfFirst { it.equals(color, ignoreCase = true) }

                    if (idx >= 0) {
                        // Try to get two-word color like "Space Black"
                        val nextWord = if (idx + 1 < words.size) words[idx + 1] else ""

                        if (nextWord.isNotEmpty() &&
                            nextWord.length > 2 &&
                            !nextWord.matches(kotlin.text.Regex("\\d+.*"))) {
                            return "${words[idx]} $nextWord".trim()
                        }

                        return words[idx]
                    }
                }
            }
        }

        return null
    }

    private fun extractSerial(text: String, lines: List<String>): String? {
        val patterns = kotlin.collections.listOf(
            kotlin.text.Regex(
                "\\(S\\)\\s*Serial\\s*No\\.?\\s*:?\\s*([A-Z0-9]{8,15})",
                kotlin.text.RegexOption.IGNORE_CASE
            ),
            kotlin.text.Regex(
                "Serial\\s*(?:No|Number)\\.?\\s*:?\\s*([A-Z0-9]{8,15})",
                kotlin.text.RegexOption.IGNORE_CASE
            ),
            kotlin.text.Regex("S/N\\s*:?\\s*([A-Z0-9]{8,15})", kotlin.text.RegexOption.IGNORE_CASE)
        )

        for (pattern in patterns) {
            val match = pattern.find(text)
            if (match != null && match.groupValues.size > 1) {
                return match.groupValues[1]
            }
        }

        return null
    }

    private fun extractImei(text: String, lines: List<String>): String? {
        val patterns = kotlin.collections.listOf(
            kotlin.text.Regex("IMEI/MEID[:\\s]+([0-9]{15})", kotlin.text.RegexOption.IGNORE_CASE),
            kotlin.text.Regex("IMEI[:\\s]+([0-9]{15})", kotlin.text.RegexOption.IGNORE_CASE)
        )

        for (pattern in patterns) {
            val match = pattern.find(text)
            if (match != null && match.groupValues.size > 1) {
                return match.groupValues[1]
            }
        }

        // Fallback: find first standalone 15-digit number
        val standalone = kotlin.text.Regex("\\b(\\d{15})\\b")
        return standalone.find(text)?.groupValues?.get(1)
    }

    private fun extractModelNumber(text: String): String? {
        val pattern =
            kotlin.text.Regex("Model\\s*[#:]?\\s*(A\\d{4})", kotlin.text.RegexOption.IGNORE_CASE)
        val match = pattern.find(text)
        if (match != null && match.groupValues.size > 1) {
            return match.groupValues[1]
        }

        val standalone = kotlin.text.Regex("\\b(A\\d{4})\\b")
        return standalone.find(text)?.groupValues?.get(1)
    }

    private fun extractPartNumber(text: String, lines: List<String>): String? {
        val pattern =
            kotlin.text.Regex("\\b([A-Z0-9]{5,}LL/[A-Z])\\b", kotlin.text.RegexOption.IGNORE_CASE)
        return pattern.find(text)?.value?.uppercase()
    }

    private fun extractEID(text: String): String? {
        val pattern =
            kotlin.text.Regex("EID[:\\s]+([0-9]{32})", kotlin.text.RegexOption.IGNORE_CASE)
        val match = pattern.find(text)
        if (match != null && match.groupValues.size > 1) {
            return match.groupValues[1]
        }

        val standalone = kotlin.text.Regex("\\b(\\d{32})\\b")
        return standalone.find(text)?.groupValues?.get(1)
    }

    private fun extractIMEI2(text: String): String? {
        val patterns = kotlin.collections.listOf(
            kotlin.text.Regex("IMEI\\s*2[:/\\s]+([0-9]{15})", kotlin.text.RegexOption.IGNORE_CASE),
            kotlin.text.Regex("IMEI2[:/\\s]+([0-9]{15})", kotlin.text.RegexOption.IGNORE_CASE)
        )

        for (pattern in patterns) {
            val match = pattern.find(text)
            if (match != null && match.groupValues.size > 1) {
                return match.groupValues[1]
            }
        }

        // Get second 15-digit number
        val all = kotlin.text.Regex("\\b(\\d{15})\\b").findAll(text).toList()
        return if (all.size >= 2) all[1].groupValues[1] else null
    }

    private fun extractUPC(text: String): String? {
        val pattern =
            kotlin.text.Regex("UPC[:\\s]+([0-9]{12,14})", kotlin.text.RegexOption.IGNORE_CASE)
        val match = pattern.find(text)
        if (match != null && match.groupValues.size > 1) {
            return match.groupValues[1]
        }

        val standalone = kotlin.text.Regex("\\b(\\d{12,13})\\b")
        val matches = standalone.findAll(text).toList()
        return matches.firstOrNull { it.groupValues[1].length in 12..13 }?.groupValues?.get(1)
    }

    fun cleanup() {
        textRecognizer.close()
    }
}
package com.example.iphonescanner

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class IPhoneBoxScannerTest {
    
    private lateinit var scanner: IPhoneBoxScanner
    
    @Before
    fun setup() {
        scanner = IPhoneBoxScanner()
    }
    
    @Test
    fun testExtractModel_iPhone15ProMax() {
        val sampleText = """
            iPhone 15 Pro Max
            256GB
            Natural Titanium
        """.trimIndent()
        
        val result = scanner.extractIPhoneData(sampleText)
        
        assertNotNull(result)
        assertEquals("iPhone 15 Pro Max", result?.model)
    }
    
    @Test
    fun testExtractModel_iPhone14Pro() {
        val sampleText = "iPhone 14 Pro\n512GB\nDeep Purple"
        
        val result = scanner.extractIPhoneData(sampleText)
        
        assertNotNull(result)
        assertEquals("iPhone 14 Pro", result?.model)
    }
    
    @Test
    fun testExtractModel_iPhoneSE() {
        val sampleText = "iPhone SE\n64GB\nMidnight"
        
        val result = scanner.extractIPhoneData(sampleText)
        
        assertNotNull(result)
        assertEquals("iPhone SE", result?.model)
    }
    
    @Test
    fun testExtractCapacity_GB() {
        val testCases = mapOf(
            "128GB" to "128GB",
            "256GB" to "256GB",
            "512GB" to "512GB",
            "128 GB" to "128GB",
            "1TB" to "1TB"
        )
        
        testCases.forEach { (input, expected) ->
            val result = scanner.extractCapacity(input)
            assertEquals("Failed for input: $input", expected, result)
        }
    }
    
    @Test
    fun testExtractColor_BasicColors() {
        val testCases = mapOf(
            "Black" to "Black",
            "White" to "White",
            "Blue" to "Blue",
            "Red" to "Red",
            "Deep Purple" to "Deep Purple"
        )
        
        testCases.forEach { (input, expected) ->
            val result = scanner.extractColor(input)
            assertNotNull("Failed for input: $input", result)
            assertTrue("Expected '$expected' but got '${result}'",
                result!!.contains(expected, ignoreCase = true))
        }
    }
    
    @Test
    fun testExtractColor_TitaniumColors() {
        val testCases = listOf(
            "Natural Titanium",
            "Blue Titanium",
            "Black Titanium",
            "White Titanium"
        )
        
        testCases.forEach { input ->
            val result = scanner.extractColor(input)
            assertNotNull("Failed for input: $input", result)
            assertTrue("Result should contain 'Titanium'",
                result!!.contains("Titanium", ignoreCase = true))
        }
    }
    
    @Test
    fun testExtractIPhoneData_Complete() {
        val sampleText = """
            iPhone 15 Pro Max
            256GB
            Natural Titanium
            A2849
            IMEI: 123456789012345
            Serial: F2LWQ8XTMP
        """.trimIndent()
        
        val result = scanner.extractIPhoneData(sampleText)
        
        assertNotNull(result)
        assertEquals("iPhone 15 Pro Max", result?.model)
        assertEquals("256GB", result?.capacity)
        assertTrue(result?.color?.contains("Titanium") == true)
        assertEquals("Apple", result?.make)
    }
    
    @Test
    fun testExtractIPhoneData_MinimalInfo() {
        val sampleText = "iPhone 15\n128GB"
        
        val result = scanner.extractIPhoneData(sampleText)
        
        assertNotNull(result)
        assertEquals("iPhone 15", result?.model)
        assertEquals("128GB", result?.capacity)
    }
    
    @Test
    fun testExtractIPhoneData_NoModel_ReturnsNull() {
        val sampleText = "256GB\nBlue\nA2849"
        
        val result = scanner.extractIPhoneData(sampleText)
        
        assertNull("Should return null when no model is found", result)
    }
    
    @Test
    fun testExtractIPhoneData_CaseInsensitive() {
        val sampleText = "iphone 15 pro\n256gb\nblue"
        
        val result = scanner.extractIPhoneData(sampleText)
        
        assertNotNull(result)
        assertTrue(result?.model?.contains("iPhone", ignoreCase = true) == true)
    }
    
    @Test
    fun testExtractCapacity_DifferentFormats() {
        val inputs = listOf(
            "Storage: 256GB",
            "Capacity 512 GB",
            "1TB Storage",
            "Memory: 128GB"
        )
        
        inputs.forEach { input ->
            val result = scanner.extractCapacity(input)
            assertNotNull("Failed for: $input", result)
            assertTrue("Should contain GB or TB", 
                result!!.contains("GB") || result.contains("TB"))
        }
    }
    
    @Test
    fun testMake_AlwaysApple() {
        val sampleText = "iPhone 15\n256GB\nBlue"
        
        val result = scanner.extractIPhoneData(sampleText)
        
        assertNotNull(result)
        assertEquals("Apple", result?.make)
    }
    
    @Test
    fun testTimestamp_IsSet() {
        val sampleText = "iPhone 15\n256GB\nBlue"
        
        val result = scanner.extractIPhoneData(sampleText)
        
        assertNotNull(result)
        assertTrue("Timestamp should be set", result!!.scannedAt > 0)
    }
}

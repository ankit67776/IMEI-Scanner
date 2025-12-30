# Complete Testing Guide 🧪

Comprehensive guide to testing the iPhone Box Scanner app without a physical device.

## Testing Strategy Overview

```
┌─────────────────────────────────────┐
│  Level 1: Unit Tests (No Device)   │ ← Start here!
├─────────────────────────────────────┤
│  Level 2: Emulator + Test Samples  │
├─────────────────────────────────────┤
│  Level 3: Emulator + Camera         │
├─────────────────────────────────────┤
│  Level 4: Physical Device           │
└─────────────────────────────────────┘
```

## Level 1: Unit Tests (5 minutes) ✅

**No device required! Fastest way to validate core logic.**

### Running Tests

#### Option A: Android Studio GUI
1. Open `IPhoneBoxScannerTest.kt`
2. Right-click on the file
3. Select **"Run 'IPhoneBoxScannerTest'"**
4. Wait for results (15-30 seconds)

#### Option B: Command Line
```bash
# Run all tests
./gradlew test

# Run with detailed output
./gradlew test --info

# Run specific test class
./gradlew test --tests IPhoneBoxScannerTest

# Run single test method
./gradlew test --tests IPhoneBoxScannerTest.testExtractModel_iPhone15ProMax
```

### Expected Output

```
IPhoneBoxScannerTest
✅ testExtractModel_iPhone15ProMax          PASSED
✅ testExtractModel_iPhone14Pro             PASSED
✅ testExtractModel_iPhoneSE                PASSED
✅ testExtractCapacity_GB                   PASSED
✅ testExtractColor_BasicColors             PASSED
✅ testExtractColor_TitaniumColors          PASSED
✅ testExtractIPhoneData_Complete           PASSED
✅ testExtractIPhoneData_MinimalInfo        PASSED
✅ testExtractIPhoneData_NoModel_ReturnsNull PASSED
✅ testExtractIPhoneData_CaseInsensitive    PASSED

30 tests completed, 30 passed, 0 failed
```

### Test Coverage Map

| Component | Tests | Coverage |
|-----------|-------|----------|
| Model Extraction | 8 | iPhone 15, 14, SE, XR, Plus |
| Capacity Parsing | 6 | 64GB - 1TB, various formats |
| Color Detection | 7 | All colors + Titanium variants |
| Serial/IMEI | 3 | Optional field handling |
| Edge Cases | 6 | Missing data, malformed input |

### Adding Your Own Tests

```kotlin
@Test
fun testYourNewFeature() {
    // Arrange
    val input = "iPhone 16 Pro\n1TB\nRose Gold"
    
    // Act
    val result = scanner.extractIPhoneData(input)
    
    // Assert
    assertNotNull(result)
    assertEquals("iPhone 16 Pro", result?.model)
}
```

## Level 2: Emulator + Test Samples (10 minutes) 🖥️

**Full app experience with built-in test data.**

### Setup Emulator

1. **Create Device**
   ```
   Tools → Device Manager → Create Device
   - Device: Pixel 6
   - System Image: API 33 (Tiramisu)
   - Click Finish
   ```

2. **Launch Emulator**
   - Click ▶️ Run button
   - Select your emulator
   - Wait for boot (~2 minutes first time)

### Testing Workflow

#### Test 1: Basic Scan
```
1. App launches → See "Running in TEST MODE"
2. Click "🧪 Test Samples"
3. Select "iPhone 15 Pro Max - 256GB - Natural Titanium"
4. ✅ Verify output shows:
   - Model: iPhone 15 Pro Max
   - Capacity: 256GB
   - Color: Natural Titanium
   - Total scans: 1
```

#### Test 2: Multiple Scans
```
1. Click "🧪 Test Samples" again
2. Select "iPhone 15 - 128GB - Blue"
3. ✅ Verify total scans: 2
4. Repeat for all 4 samples
5. ✅ Verify total scans: 4
```

#### Test 3: Excel Export
```
1. After scanning 2+ samples
2. ✅ Verify "📊 Export" button is enabled
3. Click "📊 Export"
4. ✅ Verify dialog: "Excel file created: iphone_scans.xlsx"
5. Click "Share"
6. ✅ Verify share sheet opens
```

#### Test 4: Error Handling
```
1. Enable airplane mode in emulator
2. Scan a sample
3. ✅ Verify toast: "Server upload failed (working offline)"
4. ✅ Verify scan still works and displays
```

### Expected UI States

| Action | UI State |
|--------|----------|
| Launch | Test button visible, camera hidden |
| Scanning | Progress bar visible, buttons disabled |
| Success | Results displayed, export enabled |
| Error | Error message in red, retry possible |

## Level 3: Emulator + Camera (15 minutes) 📷

**Test with emulator camera using sample images.**

### Disable Test Mode

```kotlin
// In app/build.gradle.kts
debug {
    buildConfigField("Boolean", "USE_MOCK_CAMERA", "false") // Change to false
    // ... rest of config
}
```

### Prepare Test Images

1. **Download Sample iPhone Box Images**
   - Google: "iPhone 15 box label"
   - Save 3-4 high-quality images
   - Resolution: 1920x1080 or higher

2. **Load into Emulator**
   ```
   Method 1: Drag & Drop
   - Drag image file onto emulator screen
   - Image appears in Photos app
   
   Method 2: ADB
   adb push iphone-box.jpg /sdcard/Pictures/
   ```

### Camera Testing

1. **Configure Emulator Camera**
   ```
   Extended Controls (⋮) → Camera
   - Front camera: Emulated
   - Back camera: VirtualScene
   ```

2. **Test Image Recognition**
   ```
   1. Rebuild app (with USE_MOCK_CAMERA = false)
   2. Grant camera permission
   3. Camera preview shows
   4. Take photo of sample image
   5. ✅ Verify OCR extracts data correctly
   ```

### Troubleshooting Camera Issues

```bash
# Check camera permissions
adb shell pm grant com.example.iphonescanner android.permission.CAMERA

# Reset emulator camera
adb shell pm clear com.android.camera2

# Check logs
adb logcat | grep "IPhoneBoxScanner"
```

## Level 4: Physical Device (20 minutes) 📱

**Real-world testing with actual iPhone boxes.**

### Prerequisites

- Android device (API 24+)
- USB cable
- USB Debugging enabled
- Physical iPhone box

### Setup

1. **Enable Developer Options**
   ```
   Settings → About Phone → Tap "Build Number" 7 times
   ```

2. **Enable USB Debugging**
   ```
   Settings → Developer Options → USB Debugging → ON
   ```

3. **Connect Device**
   ```
   1. Connect via USB
   2. Trust this computer (popup on device)
   3. Verify: adb devices
   ```

4. **Install App**
   ```
   Click Run (▶️) → Select your device
   ```

### Real-World Test Scenarios

#### Scenario 1: Single Box Scan
```
Environment: Good lighting, steady hands
1. Hold iPhone box steady
2. Tap "Scan Box"
3. Keep box in frame until capture
4. ✅ Verify correct extraction
5. Time: Should complete in 2-3 seconds
```

#### Scenario 2: Poor Conditions
```
Test OCR robustness:
- Dim lighting
- Slight box tilt (15-30°)
- Partial box visibility
- Wrinkled/damaged label
✅ Verify graceful error handling
```

#### Scenario 3: Batch Processing
```
Test 5+ boxes in sequence:
1. Scan box 1 → Success
2. Scan box 2 → Success
3. ...
4. Export all to Excel
5. Share via Bluetooth
✅ Verify no memory leaks
✅ Verify no performance degradation
```

#### Scenario 4: Offline Mode
```
1. Enable airplane mode
2. Scan multiple boxes
3. ✅ Verify app continues working
4. ✅ Verify data stored locally
5. Re-enable internet
6. ✅ Verify queued uploads (if implemented)
```

### Performance Benchmarks

| Metric | Target | Acceptable |
|--------|--------|------------|
| OCR Time | < 2s | < 5s |
| App Launch | < 3s | < 5s |
| Export Excel | < 1s | < 3s |
| Camera Init | < 2s | < 4s |

## API Testing (Optional) 🌐

### Setup Local API Server

#### Node.js Backend
```bash
# Install dependencies
npm install express cors body-parser

# Start server
node backend-server.js

# Expected output:
# 🚀 Server running on http://localhost:3000
```

#### Python Backend
```bash
# Install dependencies
pip install flask flask-cors

# Start server
python backend-server.py

# Expected output:
# 🚀 Server running on http://localhost:3000
```

### Update App Configuration

```kotlin
// In app/build.gradle.kts
debug {
    buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:3000/\"")
    // Note: 10.0.2.2 = localhost for Android emulator
}
```

### Test API Integration

1. **Start Backend Server**
   ```bash
   node backend-server.js
   # Keep terminal open
   ```

2. **Run App**
   ```
   Scan a sample → Check server console
   Expected: "✅ POST /api/iphones - Data saved"
   ```

3. **Verify Upload**
   ```bash
   # Check all uploaded data
   curl http://localhost:3000/api/iphones
   
   # Expected JSON response:
   [{
     "id": "1",
     "model": "iPhone 15 Pro Max",
     "capacity": "256GB",
     "color": "Natural Titanium",
     ...
   }]
   ```

### API Test Cases

```bash
# Test 1: Create
curl -X POST http://localhost:3000/api/iphones \
  -H "Content-Type: application/json" \
  -d '{"model":"iPhone 15","capacity":"128GB","color":"Blue"}'

# Test 2: Read All
curl http://localhost:3000/api/iphones

# Test 3: Read One
curl http://localhost:3000/api/iphones/1

# Test 4: Delete
curl -X DELETE http://localhost:3000/api/iphones/1
```

## Automated Testing Scripts 🤖

### Run All Tests
```bash
#!/bin/bash
echo "🧪 Running complete test suite..."

echo "1️⃣  Unit Tests..."
./gradlew test

echo "2️⃣  Building Debug APK..."
./gradlew assembleDebug

echo "3️⃣  Installing on Device..."
adb install -r app/build/outputs/apk/debug/app-debug.apk

echo "4️⃣  Running Instrumented Tests..."
./gradlew connectedAndroidTest

echo "✅ All tests complete!"
```

### Performance Test Script
```bash
#!/bin/bash
echo "📊 Performance Testing..."

# Measure app startup time
adb shell am start -W com.example.iphonescanner/.MainActivity

# Measure memory usage
adb shell dumpsys meminfo com.example.iphonescanner

# Check for memory leaks
adb shell am dumpheap com.example.iphonescanner /data/local/tmp/heap.hprof
```

## Test Checklist ✅

### Before Each Release

- [ ] All unit tests pass (30/30)
- [ ] App runs in emulator without crashes
- [ ] All 4 test samples work correctly
- [ ] Excel export generates valid file
- [ ] Share functionality opens share sheet
- [ ] API calls succeed (or fail gracefully)
- [ ] Offline mode works correctly
- [ ] Camera permission flow works
- [ ] No memory leaks after 10+ scans
- [ ] App icon and branding correct
- [ ] Logs don't contain sensitive data
- [ ] ProGuard rules don't break app

### Known Edge Cases to Test

1. **Very long model names**
   - "iPhone 15 Pro Max Special Edition"
   
2. **Unusual colors**
   - "PRODUCT(RED)"
   - "Sierra Blue"
   
3. **Multiple capacity mentions**
   - Box shows "256GB" and "available in 128GB"
   
4. **Non-English text**
   - Boxes from other regions

5. **Poor image quality**
   - Blurry, dark, or tilted photos

## Debugging Tools 🔍

### LogCat Filtering
```bash
# Filter app logs only
adb logcat | grep "IPhoneBoxScanner"

# Filter by log level
adb logcat *:E  # Errors only
adb logcat *:W  # Warnings and above

# Clear logs
adb logcat -c
```

### Common Log Messages

```
✅ Success:
"OCR Result: iPhone 15 Pro Max..."
"Extracted data: IPhoneBoxData(model=..."
"Upload successful"

⚠️ Warnings:
"Model not found"
"Upload failed (working offline)"

❌ Errors:
"Text recognition failed"
"Failed to create Excel file"
```

## Test Data Reference 📋

### Sample 1: iPhone 15 Pro Max
```
Model: iPhone 15 Pro Max
Capacity: 256GB
Color: Natural Titanium
Serial: F2LWQ8XTMP (optional)
IMEI: 123456789012345 (optional)
```

### Sample 2: iPhone 15
```
Model: iPhone 15
Capacity: 128GB
Color: Blue
```

### Sample 3: iPhone 14 Pro
```
Model: iPhone 14 Pro
Capacity: 512GB
Color: Deep Purple
```

### Sample 4: iPhone SE
```
Model: iPhone SE
Capacity: 64GB
Color: Midnight
```

## Next Steps After Testing ✨

Once all tests pass:
1. ✅ **Document any issues** found
2. ✅ **Create test report** with metrics
3. ✅ **Build signed APK** for distribution
4. ✅ **Test on multiple devices** (different manufacturers)
5. ✅ **Deploy to production**

---

**Remember:** Start with Level 1 (Unit Tests) and progress through each level. Don't skip to Level 4 without validating the earlier levels first!

**Happy Testing! 🎉**

# Quick Start Guide 🚀

Get the iPhone Box Scanner app running in 5 minutes!

## Step 1: Open in Android Studio (2 minutes)

1. Launch **Android Studio**
2. Click **File → Open**
3. Navigate to the `iphone-box-scanner` folder
4. Click **OK**
5. Wait for Gradle sync (first time takes ~5-10 minutes)
   - You'll see "Gradle Sync" progress at the bottom
   - Wait until it says "Gradle sync finished"

## Step 2: Create an Emulator (1 minute)

If you don't have an emulator yet:

1. Click **Tools → Device Manager**
2. Click **Create Device**
3. Select **Pixel 6** → Click **Next**
4. Select **System Image: API 33** (or latest) → Click **Next**
5. Leave default settings → Click **Finish**

## Step 3: Run the App (1 minute)

1. Click the green ▶️ **Run** button (top right)
2. Select your emulator from the list
3. Click **OK**
4. Wait for emulator to boot and app to install

## Step 4: Test It! (30 seconds)

When the app launches:

1. You'll see: **"Running in TEST MODE"**
2. Click the **"🧪 Test Samples"** button
3. Select **"iPhone 15 Pro Max - 256GB - Natural Titanium"**
4. See the magic! 🎉

Expected output:
```
✅ Scanned Successfully!

Model: iPhone 15 Pro Max
Make: Apple
Capacity: 256GB
Color: Natural Titanium
Scanned: 2024-10-29 14:30:45

Total scans: 1
```

5. Click **"📊 Export"** to generate Excel file
6. Choose **"Share"** to see the Excel file options

## Troubleshooting 🔧

### Problem: Gradle sync fails

**Solution:**
```bash
# In Android Studio Terminal:
./gradlew clean
./gradlew build --refresh-dependencies
```

### Problem: Emulator won't start

**Solution:**
- Ensure Virtualization is enabled in BIOS
- Or use a physical Android device via USB debugging

### Problem: App crashes immediately

**Solution:**
1. Check the **Logcat** panel at the bottom
2. Look for red error messages
3. Verify minimum Android API is 24+

## What's Next? 🎯

### Try All Test Samples

Test with all 4 pre-loaded samples:
- iPhone 15 Pro Max - 256GB - Natural Titanium ⭐
- iPhone 15 - 128GB - Blue
- iPhone 14 Pro - 512GB - Deep Purple  
- iPhone SE - 64GB - Midnight

### Run Unit Tests

1. Navigate to `app/src/test/java/com/example/iphonescanner/IPhoneBoxScannerTest.kt`
2. Right-click the file
3. Select **"Run 'IPhoneBoxScannerTest'"**
4. See all tests pass ✅

### Export Multiple Scans

1. Scan all 4 test samples
2. Click **"📊 Export"**
3. Open the generated Excel file
4. See all 4 iPhones in a formatted spreadsheet

### Optional: Test API Integration

1. Open `backend-server.js` or `backend-server.py`
2. Install dependencies and run the server
3. Update API URL in `app/build.gradle.kts`
4. Rebuild and run the app
5. See API calls in server console

## Common Commands 📝

### Run Unit Tests
```bash
./gradlew test
```

### Build APK
```bash
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

### Clean Build
```bash
./gradlew clean build
```

### Check for Updates
```bash
./gradlew dependencies
```

## Need Help? 💬

1. ✅ Check the main **README.md** for detailed documentation
2. 🔍 Search Logcat for error messages
3. 🧪 Verify all tests pass: `./gradlew test`
4. 🔄 Try: **File → Invalidate Caches → Restart**

## Success Checklist ✅

- [ ] Gradle sync completed
- [ ] Emulator/device running
- [ ] App launches without crashing
- [ ] "Test Samples" button visible
- [ ] Can select and scan a sample
- [ ] Results display correctly
- [ ] Export button becomes enabled
- [ ] Excel file generates successfully

**If all checked, you're ready to go! 🎉**

---

**Estimated Total Time: 5-10 minutes (including first-time Gradle sync)**

Now you're ready to explore the full app! Check out the main README.md for advanced features like camera scanning, API integration, and production deployment. 📱✨

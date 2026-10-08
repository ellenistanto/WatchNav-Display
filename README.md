# WatchNav Display

Navigation companion for smartwatch: an Android utility that bridges Google Maps turn-by-turn navigation notifications to smartwatches and smartbands via their phone companion apps.

## Overview

WatchNav Display listens to active turn-by-turn navigation notifications from Google Maps, extracts the direction type, distance, and road name, and reformats them into clean, compact notifications. These formatted notifications are forwarded by your smartwatch companion app to display turn prompts and arrival alerts directly on the wearable screen.

The app requires no custom firmware, no device rooting, no backend server, and no Bluetooth reverse engineering. All processing occurs locally on the Android device.

## Architecture

```text
[ Google Maps ]
      ↓ (Posts navigation status notification)
[ NotificationListenerService (WatchNav Display) ]
      ↓ (Parses direction, distance, and street name)
[ NavigationProcessor ]
      ↓ (Debounces updates based on distance threshold)
[ WatchNotificationManager ]
      ↓ (Generates compact, wearable-friendly notification)
[ Wearable Companion App ]
      ↓ (Forwards notification over Bluetooth)
[ Smartwatch / Smartband Display ]
```

## Features

- **Direction Parsing**: Automatically detects turns (left, right, slight turns, sharp turns, U-turns, roundabouts), route start / heading, and destination arrival.
- **Adaptive Distance Handling**: Formats distances in meters and kilometers with unit conversion.
- **Wearable Display Optimization**: Formats notification titles and bodies to prevent blank-message firmware placeholders (`"you have one new message"`).
- **Turn Alert Distance**: Configurable alert threshold (default 50 m; presets 30 m, 50 m, 100 m, 200 m, or custom) to alert upon approaching turns instead of continuous vibration spam.
- **Auto-Clear Notifications**: Configurable auto-dismiss timer (default 10s) with clean message replacement to avoid notification buildup on smartband screens.
- **Bilingual Support**: Configurable notification output in Indonesian (`id`) and English (`en`).
- **Offline and Private**: 100% on-device processing. No internet permissions, no telemetry, no location tracking, and no historical logging.
- **Built-in Test Simulator**: Dedicated test screen to simulate navigation turns and arrival states without opening Google Maps.

## Requirements

- **Android Version**: Android 8.0 (API level 26) or higher.
- **Navigation App**: Google Maps (`com.google.android.apps.maps`).
- **Companion App**: The official companion app for your smartwatch/smartband with notifications enabled for WatchNav Display.
- **Hardware**: Smartwatch or smartband receiving Android notifications via phone companion apps.

## Setup Instructions

1. **Grant Notification Access**:
   - Open WatchNav Display.
   - Tap **Notification Access** and toggle **WatchNav Display** on in Android's Notification Access settings.
2. **Enable Android Notifications**:
   - Ensure WatchNav Display is allowed to post notifications in system settings.
3. **Configure Wearable Companion App**:
   - Open your smartwatch companion app.
   - Navigate to **Devices** → **Notifications** (or equivalent).
   - Enable notification forwarding for **WatchNav Display**.
4. **OEM Background Execution (Important for Xiaomi / HyperOS / MIUI)**:
   - **Autostart**: Go to **Settings** → **Apps** → **Manage Apps** → **WatchNav Display** → Enable **Autostart**.
   - **Battery Optimization**: Set **Battery Saver** to **No restrictions**.
   - **Lock App**: Lock WatchNav Display in the Recent Apps overview so the system memory cleaner does not terminate the listener service.

## Project Structure

```text
app/src/main/java/com/watchnav/display/
├── WatchNavApp.kt                            # Application entry point
├── data/
│   ├── model/
│   │   ├── DirectionType.kt                  # Direction types and icon resources
│   │   └── NavigationInstruction.kt          # Parsed instruction data model
│   └── parser/
│       ├── DirectionMapper.kt                # Keyword and regex matcher for turns
│       ├── DistanceParser.kt                 # Distance unit parser
│       └── GoogleMapsParser.kt               # Google Maps notification parser
├── domain/
│   └── NavigationProcessor.kt                # Update debouncing and state management
├── platform/
│   ├── notification/
│   │   ├── WatchNotificationManager.kt       # Notification builder and dispatcher
│   │   └── NavigationNotificationListener.kt # Android NotificationListenerService
│   └── system/
│       ├── BatteryOptimizationHelper.kt      # OEM battery and autostart helpers
│       ├── BootReceiver.kt                   # Post-boot listener re-registration
│       └── NotificationAccessChecker.kt      # System permission verification
├── ui/
│   ├── MainActivity.kt                       # Main status and setup screen
│   ├── SettingsActivity.kt                   # Configuration and system settings
│   └── TestNavigationActivity.kt             # Navigation simulation tool
└── util/
    ├── Constants.kt                          # App constants and preference keys
    └── Logger.kt                             # Scoped logging utility
```

## Building and Testing

### Prerequisites
- JDK 17
- Android SDK (API 26+)
- Physical Android device with USB Debugging enabled, or an Android emulator

### Build Debug APK
Builds the debug package without deploying to a device:
```bash
./gradlew assembleDebug
```
The output APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

### Run Unit Tests
Executes local unit tests verifying parser logic, distance thresholds, and navigation debounce rules:
```bash
./gradlew testDebugUnitTest
```

### Install to Connected Device
Ensure the device is recognized by ADB (`adb devices`), then install using either method:

**Option 1: Direct via Gradle**
```bash
./gradlew installDebug
```

**Option 2: Via ADB**
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
On Windows PowerShell (if ADB is not configured in system PATH):
```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
```

### On-Device Verification

1. **Initial Setup**:
   - Open WatchNav Display on the device.
   - Tap **Notification Access** and toggle on access for WatchNav Display in system settings.
   - Grant **Android notifications** permission (required on Android 13+).
   - Review **Battery Optimization** and whitelist WatchNav Display to prevent background suspension on OEM skins (MIUI/HyperOS, ColorOS, etc.).

2. **Simulation Testing (No GPS required)**:
   - Tap the **Left** quick test button in the top header, or tap **Test Navigation** to open the simulation console.
   - Select turn presets (Left, Right, Straight, U-turn, Arrival) or simulate a route.
   - Verify that WatchNav Display displays the live preview and posts a compact notification to the notification shade that forwards to your smartwatch companion app.

3. **Live Google Maps Testing**:
   - Start active route navigation in Google Maps.
   - Return to WatchNav Display to verify the status indicator changes to **Navigation active** with live turn-by-turn distance and direction updates.

## License

This project is licensed under the MIT License - see the LICENSE file for details.

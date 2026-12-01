# WatchNav Display

Navigation companion for smartwatch: an Android and iOS utility that delivers compact turn-by-turn navigation notifications to smartwatches and smartbands.

![WatchNav Display Smartwatch and Smartband Preview](docs/smartwatch-preview.png)

## Overview

- **Android**: Listens to active turn-by-turn navigation notifications from Google Maps, extracts the direction type, distance, and road name, and reformats them into clean, compact notifications forwarded by your smartwatch companion app.
- **iOS**: Because iOS sandboxing does not allow third-party apps to read notifications from other apps (such as Google Maps), the iOS app provides built-in turn-by-turn route search and GPS navigation via Apple MapKit (`MKDirections` + `CoreLocation`), posting compact local notifications that iOS forwards to your paired smartwatch/smartband over Bluetooth (ANCS).

The app requires no custom firmware, no device rooting/jailbreaking, no backend server, and no Bluetooth reverse engineering. All processing occurs locally on the device.

## Architecture

### Android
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

### iOS
```text
[ Apple MapKit (MKDirections + CoreLocation) ]
      ↓ (Tracks route progress and distance to next maneuver)
[ DirectionParser & NavigationProcessor ]
      ↓ (Debounces updates based on distance threshold)
[ NotificationService (UNUserNotificationCenter) ]
      ↓ (Posts compact local notification)
[ iOS Bluetooth ANCS / Companion App ]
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

### Android
- **Android Version**: Android 8.0 (API level 26) or higher.
- **Navigation App**: Google Maps (`com.google.android.apps.maps`).
- **Companion App**: The official companion app for your smartwatch/smartband with notifications enabled for WatchNav Display.
- **Hardware**: Smartwatch or smartband receiving Android notifications via phone companion apps.

### iOS
- **iOS Version**: iOS 16.0 or higher.
- **Navigation Engine**: Built-in Apple MapKit (`MKDirections` + `CoreLocation`). No external Google Maps app required.
- **Bluetooth / Companion App**: iPhone Bluetooth **Share System Notifications** enabled for your smartwatch/smartband (and WatchNav Display enabled in your companion app's notification settings if applicable).
- **Build Environment**: macOS with Xcode 15+ (for building from source or exporting an `.ipa`).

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

### Android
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

### iOS
```text
ios/
├── WatchNavDisplay.xcodeproj/                # Xcode project
└── WatchNavDisplay/
    ├── WatchNavDisplayApp.swift              # SwiftUI app entry point
    ├── Info.plist                            # Location & background mode permissions
    ├── Models/
    │   ├── DirectionType.swift               # Direction types, symbols, and SF Symbols
    │   └── NavigationInstruction.swift       # Instruction data model and formatter
    ├── Services/
    │   ├── AppSettings.swift                 # UserDefaults-backed configuration
    │   ├── DirectionParser.swift             # MapKit step instruction parser
    │   ├── MapNavigationService.swift        # CoreLocation + MKDirections route tracker
    │   ├── NavigationProcessor.swift         # Debounce and alert threshold engine
    │   └── NotificationService.swift         # UNUserNotificationCenter & auto-clear
    ├── Theme/
    │   └── AppTheme.swift                    # Dark UI palette and card modifiers
    └── Views/
        ├── MainView.swift                    # Route search, map, and live preview
        ├── RouteMapView.swift                # MKMapView route overlay wrapper
        ├── SettingsView.swift                # Threshold, language, and display settings
        └── TestNavigationView.swift          # Turn presets and route playback simulator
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
   - Tap **Battery Optimization** and select **No restrictions** to prevent background termination on OEM skins (MIUI/HyperOS, ColorOS, etc.).

2. **Simulation Testing (No GPS required)**:
   - Tap the **Left** quick test button in the top header, or tap **Test Navigation** to open the simulation console.
   - Select turn presets (Left, Right, Straight, U-turn, Arrival) or simulate a route.
   - Verify that WatchNav Display displays the live preview and posts a compact notification to the notification shade that forwards to your smartwatch companion app.

3. **Live Google Maps Testing**:
   - Start active route navigation in Google Maps.
   - Return to WatchNav Display to verify the status indicator changes to **Navigation active** with live turn-by-turn distance and direction updates.

## Building and Installing on iOS

### Prerequisites
- macOS with **Xcode 15** or newer
- iPhone running **iOS 16.0** or newer
- An Apple ID (free Apple ID works for personal device builds with 7-day re-signing; a paid Apple Developer account is required for 1-year signing)

### Option 1: Direct Install via Xcode + USB Cable

1. **Open the Project**:
   ```bash
   open ios/WatchNavDisplay.xcodeproj
   ```
2. **Configure Signing**:
   - Select the **WatchNavDisplay** project in the left navigator.
   - Select the **WatchNavDisplay** target → **Signing & Capabilities**.
   - Check **Automatically manage signing**, choose your **Team** (your Apple ID), and change **Bundle Identifier** if needed (for example, `com.yourname.watchnav.display`) so it is unique to your Apple ID.
3. **Connect & Run**:
   - Connect your iPhone via USB and unlock it.
   - Select your iPhone as the run destination in Xcode and press **Cmd + R** (Run).
4. **Trust Developer Certificate on iPhone** (first install with a free Apple ID):
   - Open **Settings** → **General** → **VPN & Device Management**.
   - Tap your Apple ID under **Developer App** and tap **Trust**.
   - On iOS 16+, also enable **Settings** → **Privacy & Security** → **Developer Mode** if prompted.

### Option 2: Sideloading `.ipa` (AltStore / SideStore / Sideloadly)

1. **Get an `.ipa` file** (either **without a Mac** via GitHub Actions, or exported from Xcode on macOS):
   - **Without a Mac (GitHub Actions)**:
     1. Push this repository to GitHub (or open the **Actions** tab → **Build iOS IPA** → **Run workflow**).
     2. Once the workflow finishes, download the **`WatchNavDisplay-iOS-unsigned`** artifact and extract `WatchNavDisplay.ipa` on Windows.
   - **With a Mac (Xcode)**:
     1. In Xcode, select **Any iOS Device (arm64)** as the destination and run **Product** → **Archive** (or via CLI):
        ```bash
        xcodebuild -project ios/WatchNavDisplay.xcodeproj \
          -scheme WatchNavDisplay \
          -configuration Release \
          -archivePath build/WatchNavDisplay.xcarchive \
          archive
        ```
     2. Export the `.ipa` from the Xcode Organizer (**Distribute App** → **Debugging** / **Ad Hoc** / **Development**).
     3. If you do not have a paid developer account, package the `.app` inside `Payload/WatchNavDisplay.app` and zip it as `WatchNavDisplay.ipa` for sideloading tools to re-sign.
2. **Install onto iPhone (Windows or macOS)**:
   - **Sideloadly (Windows / macOS)**: Connect your iPhone via USB, drag `WatchNavDisplay.ipa` into Sideloadly, enter your Apple ID, and click **Start** (Sideloadly signs the `.ipa` automatically).
   - **AltStore / AltServer (Windows / macOS)**: Install AltStore on your iPhone via AltServer, open AltStore → **My Apps** → **+** → select `WatchNavDisplay.ipa` (supports Wi-Fi 7-day refresh).
   - Trust the developer certificate in **Settings** → **General** → **VPN & Device Management** on your iPhone (and enable **Privacy & Security** → **Developer Mode** on iOS 16+ if prompted).

### iOS On-Device Setup & Verification

1. **Grant Permissions**:
   - Open **WatchNav Display** on your iPhone.
   - Tap **Allow** for **Notifications** and **Location Access** (choose **Always** in **Settings** → **WatchNav Display** → **Location** so turn prompts continue when the screen is locked).
2. **Enable Smartwatch Forwarding**:
   - Open **Settings** → **Bluetooth** on your iPhone.
   - Tap the **(i)** icon next to your smartwatch/smartband and ensure **Share System Notifications** is turned **On**.
   - If your wearable uses a companion app (such as Zepp, Mi Fitness, Garmin Connect, Huawei Health), also enable notifications for **WatchNav Display** inside the companion app.
3. **Simulation Testing (No GPS required)**:
   - Tap **Left** in the header or tap the **Play** icon to open **Test Navigation**.
   - Trigger individual turn presets or **Start Route Simulation** and confirm the notification appears on your smartwatch.
4. **Live Apple MapKit Testing**:
   - Search a destination in the **Route Navigation (Apple Maps)** card and tap a result to start turn-by-turn navigation.

## License

This project is licensed under the MIT License - see the LICENSE file for details.

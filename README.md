# ThermoControl — Android Bluetooth App

A minimal, aesthetic Android app that replicates the App Inventor logic from your screenshot — built in native Kotlin with real Bluetooth SPP communication.

---

## 📁 Project Structure

```
ThermoControl/
├── app/
│   └── src/main/
│       ├── AndroidManifest.xml          ← All Bluetooth permissions
│       ├── java/com/example/thermocontrol/
│       │   └── MainActivity.kt          ← All logic (BT + UI + alerts)
│       └── res/
│           ├── layout/activity_main.xml ← Full UI layout
│           ├── drawable/                ← Cards, buttons, ring, slider
│           └── values/                  ← Colors, strings, themes
├── build.gradle                         ← Project build config
├── settings.gradle
└── app_preview.html                     ← Visual UI preview (open in browser)
```

---

## 🔧 How to Open in Android Studio

1. **Open Android Studio** → `File → Open` → select the `ThermoControl/` folder
2. Let Gradle sync complete (may take a few minutes first time)
3. Click **Run ▶** on a real Android device (emulators don't have Bluetooth)

> ⚠️ **Must use a physical Android device** — Bluetooth doesn't work on emulators.

---

## 📱 Requirements

| Item | Requirement |
|------|------------|
| Android SDK | minSdk 23 (Android 6.0+) |
| Target SDK | 34 (Android 14) |
| Language | Kotlin |
| Build tool | Gradle 8.4 |
| Android Studio | Hedgehog 2023.1+ recommended |

---

## 🔵 Bluetooth Setup (Your Hardware)

This app connects to any **classic Bluetooth SPP** (Serial Port Profile) device.

**Compatible modules:**
- HC-05 / HC-06 (most common)
- ESP32 (classic BT mode)
- Arduino with Bluetooth shield

**Pairing:**
1. Go to your phone's **Settings → Bluetooth**
2. Pair your module (HC-05 default PIN: `1234` or `0000`)
3. Open ThermoControl → tap **Connect** → select your device

---

## 📡 Data Protocol

### Receiving (Device → Phone)
Send **newline-terminated numeric strings** from your microcontroller:

```cpp
// Arduino example
float temperature = readSensor();
Serial.println(temperature);   // e.g. sends "87.30\n"
```

The app parses this as a float and displays it on the ring gauge.

### Sending (Phone → Device)
When you move the slider, the app sends:
```
140\n    ← slider value (0–255) as a string
```

---

## 🌡️ Adjusting the Alert Threshold

In `MainActivity.kt`, find line ~162:

```kotlin
val threshold = 100f   // ← change this to your target temperature
```

---

## 🎨 App Logic (mirrors your App Inventor blocks)

| App Inventor Block | Kotlin Equivalent |
|---|---|
| `ListPicker1.BeforePicking → BluetoothClient1.AddressesAndNames` | `showDevicePicker()` — lists paired devices |
| `ListPicker1.AfterPicking → BluetoothClient1.Connect` | `connectToDevice(device)` in a background Thread |
| `Slider1.PositionChanged → BluetoothClient1.SendText` | `seekBar.setOnSeekBarChangeListener → connectedThread.write()` |
| `Clock1.Timer → BluetoothClient1.ReceiveText` | `ConnectedThread.run()` reads continuously |
| `compare texts Label2 F/E` (threshold check) | `if (temp >= threshold && !alertFired)` |
| `Screen1.BackgroundColor = Red` | `ValueAnimator.ofArgb(...)` flash animation |
| `Sound1.Play` | `Vibrator.vibrate(...)` |
| `Notifier1.ShowChooseDialog` | `overlayAlert` full-screen modal |
| `global C = 1` (prevent repeat alerts) | `alertFired = true` |
| `AfterChoosing → Screen1.BackgroundColor reset` | `dismissAlert()` |

---

## ✅ Permissions Handled Automatically

- **Android 12+**: `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`
- **Android 6–11**: `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_FINE_LOCATION`
- **Vibration**: `VIBRATE`

The app requests missing permissions on launch automatically.

---

## 🎨 Design

- **Color palette**: Deep black `#0D0D0D` + amber accent `#F5A623`
- **Typography**: System `sans-serif-light / medium` — clean and readable
- **Components**: Custom ring gauge, animated slider, status pill, alert overlay
- **Animations**: Temperature counter animation, ring arc progress, flash-on-alert

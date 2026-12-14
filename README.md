# CHS — Pulse, Blood Oxygen & VitalSense

An Android app (Jetpack Compose, Romanian UI) that measures **heart rate** and **blood oxygen saturation (SpO₂)** in two ways:

- with the built-in heart-rate sensor of the **Samsung Galaxy S10**, and
- with **VitalSense**, an external ESP32-C3 board (MAX30102, MPU6500, DS18B20) connected over **Bluetooth Low Energy**, which also provides **skin temperature** and **physical activity**.

Readings are stored per profile, with history, averages and charts.

> Measurements are indicative only and are **not** a medical diagnosis. The phone's SpO₂ value is an uncalibrated estimate.

## Features

### Navigation

On first launch a 3-page **onboarding** guide is shown (*Sari peste* skips it; it can be replayed from Settings). After that the app has a bottom bar with three tabs:

| Tab | Content |
|---|---|
| **Acasă** | Dashboard: greeting, profile picker, VitalSense card (live ♥ bpm and O₂ % when connected, *Atinge pentru conectare* otherwise), latest pulse and SpO₂ of the selected profile. |
| **Live** | Live values from VitalSense in tiles, plus the pulse trend of the session. Tiles open the **Temperature** and **Activity** detail screens. |
| **Setări** | Rename the profile, theme (*Sistem / Luminoasă / Întunecată*), VitalSense connection, app version, replay the onboarding. |

```
onboarding ──► [ Acasă | Live | Setări ]   (bottom bar)
                 │       │
                 │       ├──► temperature, activity
                 ├──► history/{metric} ──► measure/{metric}/{source}
                 └──► device ◄──────────────────────┘ (device not connected)
```

### Profiles

A personal profile plus 5 demo profiles with a year of simulated pulse and SpO₂ data (seeded on first install), and the option to add new profiles (name, optional age 1–120, optional description). The selected profile is shared by all screens and remembered between launches.

### History (per metric)

*Zile / Săptămâni / Luni* tabs (7 days / 8 weeks / 12 months), navigation back in time, number of measurements and average for the period, a chart and the list of readings. Weeks run Monday–Sunday. **+ Măsoară** asks for the source: **Telefon** or **VitalSense**.

### Measuring with the phone

- **Pulse** (Samsung Health style): a single progress bar for the whole measurement (detection phase up to ~30 %, then stable readings), animated heart that beats at the measured rate, live bpm trend for the last 30 s, result = median, resting-range hint (60–100 bpm), *Salvează* / *Repetă*.
- **SpO₂**: reads raw **red and infrared** light from the S10's PPG sensor, shows the live pulse waveform (last 5 s) and a progress bar, result = median of the estimates, *Salvează* / *Repetă*. A *Senzori detectați* section lists the phone's sensors for troubleshooting.
- Finger lifted → progress restarts; no usable signal for too long → timeout message; leaving the app stops the sensor and offers *Încearcă din nou*.

### Measuring with VitalSense

- The ESP32 sends one packet per second. Only values the firmware marks as valid count, and only with the finger on the sensor, a stable signal and no saturation. Pulse must be in 30–220 bpm and SpO₂ in 70–100 %.
- After **10** valid values the result is their median. If they are not collected within **60** packets, the measurement times out.
- While waiting, the screen tells the user what to do: *Așază degetul pe senzor*, *Ține degetul nemișcat*, *Apasă mai ușor*, *Senzorul MAX30102 nu răspunde*.
- The saved reading is tagged with its source (*VitalSense*), so the history shows where each value came from.

### Temperature and activity (VitalSense only)

- **Temperature** (DS18B20): current skin temperature, min / max / average for the session, trend in °C per minute over the last 5 minutes, and a hint (*under 30 °C* cold skin, *30–36 °C* normal for skin, *over 36 °C* warm). This is **skin** temperature, not body temperature.
- **Activity** (MPU6500): current level (*Repaus / Ușor / Activ*), time spent at each level in the session, share of time moving, and a chart of motion intensity (RMS, in g).

Temperature and activity are shown live only and are not saved to the database.

## How it works

### Phone pulse

Uses the standard Android `Sensor.TYPE_HEART_RATE` (Samsung's own algorithm). Values outside 30–220 bpm or marked `SENSOR_STATUS_UNRELIABLE` are ignored; `SENSOR_STATUS_NO_CONTACT` means no finger.

### Phone SpO₂

Android has no public SpO₂ sensor. On the Galaxy S10 (SM-G973F) the MAX86915 chip exposes its raw LED channels to any app holding `BODY_SENSORS`:

| Sensor | String type | Used for |
|---|---|---|
| `MAX86915 IR` | `com.samsung.sensor.hrm_led_ir` | infrared light |
| `MAX86915 RED` | `com.samsung.sensor.hrm_led_red` | red light |

Both stream at ~100 Hz. Other LED sensors on the chip (e.g. `rear_led_red`) need Samsung-only permissions and are deliberately not used.

The app uses the classic **ratio-of-ratios** method (`domain/Spo2Calculator.kt`):

1. Keep the last 8 s of IR and RED samples; red is interpolated at the IR timestamps.
2. Ignore zero readings and the first second after the LEDs start (the S10 reports zeros and a short plateau for ~220 ms).
3. DC = mean, AC = RMS after removing a 1 s moving average.
4. `R = (AC_red / DC_red) / (AC_ir / DC_ir)`, `SpO₂ ≈ 110 − 25·R`, clamped to 70–100 %.
5. Quality gates (no value if any fails): at least 4 s of data at ≥ 20 Hz, perfusion index 0.05–20 %, no jump > 5 % between consecutive samples, IR/RED correlation ≥ 0.6.

The 110/25 coefficients are the textbook approximation and are **not calibrated** for this phone; compare with Samsung Health or a finger oximeter. The small grey line under the waveform (`R = … • PI = …%`) helps with calibration.

### VitalSense over BLE

The ESP32-C3 computes pulse, SpO₂, temperature and activity itself and sends only the results. The app scans, connects, subscribes to notifications and **reconnects automatically** if the link drops (back-off from 2 s up to 30 s). A single `VitalSenseRepository` instance keeps the connection alive across screens and holds the last 600 packets (~10 minutes) of the session.

| Item | Value |
|---|---|
| Device name | `VitalSense` (scan also matches by service UUID) |
| Service | `77640001-6f68-4405-8f91-f3ae0157a34c` |
| Live characteristic (NOTIFY) | `77640002-6f68-4405-8f91-f3ae0157a34c` |
| Info characteristic (READ) | `77640003-6f68-4405-8f91-f3ae0157a34c` |

**Live packet**, protocol version 1, 20 bytes, little-endian. It mirrors the firmware's `src/ble_protocol.h`, which lives in the firmware project, not in this repository. Change both together.

| Offset | Type | Field |
|---|---|---|
| 0 | u8 | protocol version (= 1) |
| 1 | u8 | flags: bit0 pulse sensor OK, bit1 finger present, bit2 bpm valid, bit3 SpO₂ valid, bit4 temp sensor OK, bit5 temp valid, bit6 temp stable, bit7 motion sensor OK |
| 2 | u8 | flags2: bit0 signal unstable, bit1 saturated, bit2 motion calibrated |
| 3 | u8 | activity level (0 rest, 1 light, 2 active) |
| 4 | u16 | bpm × 10 |
| 6 | u16 | SpO₂ × 10 |
| 8 | i16 | skin temperature × 100 (°C) |
| 10 | u16 | perfusion index × 100 |
| 12 | u16 | activity RMS × 1000 (g) |
| 14 | u16 | sequence number (used to count lost packets) |
| 16 | u32 | uptime (s) |

Sensor roles on the board:

| Sensor | Role |
|---|---|
| MAX30102 | red + infrared PPG → pulse and SpO₂ (same principle as the S10's MAX86915) |
| MPU6500 | motion → activity level and intensity (RMS) |
| DS18B20 | skin temperature |

## Architecture

MVVM with a single activity and Compose Navigation. Each destination has its own ViewModel, destroyed when the screen is left (so the phone sensor stops automatically). Screens only display state and forward user actions.

Dependencies are wired by hand in `di/AppContainer.kt` (no Hilt): one place builds the database, DataStore, repositories, the BLE repository and the phone sensor source. `ui/AppViewModelFactory.kt` hands them to the ViewModels.

```
app/src/main/java/com/example/chs/
├── CHSApplication.kt           # creates the AppContainer
├── MainActivity.kt             # splash screen, theme, AppNavHost
├── di/AppContainer.kt          # manual dependency injection
├── model/Models.kt             # Metric (PULSE / OXYGEN), Source (PHONE / DEVICE), Reading, Profile
├── data/
│   ├── ProfileRepository.kt            # profiles + selected profile
│   ├── MeasurementRepository.kt        # readings of the selected profile
│   ├── UserPreferencesRepository.kt    # DataStore: selected profile, onboarding done, theme
│   └── local/                          # Room: AppDatabase, entities, DAOs, converters,
│                                       # migration 4→5, demo profiles + seeding
├── domain/
│   ├── Spo2Calculator.kt       # PPG buffer, ratio-of-ratios, measurement session, waveform
│   ├── OxygenSensors.kt        # finds the raw IR/RED PPG sensors on the phone
│   ├── MeasurementProgress.kt  # pulse progress bar, PPG signal description
│   ├── DeviceMeasurement.kt    # measurement with VitalSense (10 valid values → median)
│   ├── PulseStatistics.kt      # day/week/month buckets and averages
│   └── SessionStats.kt         # temperature and activity summaries for the live session
├── sensors/PhoneSensors.kt     # SensorManager callbacks as Flows
├── ble/
│   ├── VitalsPacket.kt         # BLE UUIDs and packet decoder
│   ├── VitalSenseBleClient.kt  # scan, connect, notify, auto-reconnect
│   └── VitalSenseRepository.kt # app-wide connection + session buffer
└── ui/
    ├── navigation/AppNavHost.kt
    ├── onboarding/  home/  live/  history/  measure/  device/
    ├── temperature/  activity/  settings/
    ├── components/             # charts, profile picker, shared cards and badges
    └── theme/
```

### Data

Room database `pulse.db`, schema version 5 (exported to `app/schemas/`):

- `profiles(id, name, age, description, is_sample)`
- `measurements(id, profile_id, metric, value, time, source)`: `metric` is `PULSE` or `OXYGEN`, `source` is `PHONE` or `DEVICE`. Foreign key to `profiles` with `ON DELETE CASCADE`, index on `(profile_id, metric, time)`.

Versions 1–4 were hand-written with `SQLiteOpenHelper`. `MIGRATION_4_5` merges the old `readings` and `oxygen_readings` tables into `measurements` and keeps existing data. Versions 1–3 only existed during development and are recreated from scratch. All database access goes through suspend functions and Flows, off the main thread.

Small settings live in DataStore (`user_prefs`). The selected profile is migrated from the old `profiles` SharedPreferences.

## Requirements

- Android 12+ (`minSdk 31`, `targetSdk 37`, `compileSdk 37`), Android Studio with AGP 9.4, Kotlin 2.2, KSP (for Room).
- **Phone measurements:** a phone with a heart-rate sensor. SpO₂ needs raw IR/RED PPG access (tested on Galaxy S10 SM-G973F, Android 12). The Galaxy S10e has no heart-rate sensor.
- **VitalSense:** an ESP32-C3 board running the VitalSense firmware (protocol 1). The manifest declares `bluetooth_le` as **required**, so the app will not install on phones without BLE.
- Permissions: `BODY_SENSORS` (asked before a phone measurement), `BLUETOOTH_SCAN` (with `neverForLocation`) and `BLUETOOTH_CONNECT` (asked on the device screen).

## Build & run

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Tests

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
```

JVM unit tests (`app/src/test`) cover:

- the SpO₂ algorithm: synthetic signals, noise, drift, jumps, rate limits, and the measurement session;
- a **real S10 recording** with no finger on the sensor (`app/src/test/resources/ppg/s10_no_finger.csv`), which must never produce a value;
- phone sensor matching, including the S10's real sensor list;
- BLE packet decoding, the VitalSense measurement, and the temperature and activity summaries;
- statistics, chart scales and demo data.

Instrumented tests (`app/src/androidTest`) cover the Room database and migration, navigation UI, and `PpgSensorProbeTest`, which reads the real sensors.

**Do not use `connectedAndroidTest` on a phone with real data**, because it uninstalls the app afterwards. Install both APKs and run with `am instrument` instead:

```bash
./gradlew assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.example.chs.test/androidx.test.runner.AndroidJUnitRunner

# record raw PPG for 30 s to a CSV on the phone
adb shell am instrument -w -e class com.example.chs.PpgSensorProbeTest \
  -e probeSeconds 30 -e probeFile finger.csv com.example.chs.test/androidx.test.runner.AndroidJUnitRunner
adb logcat -d -s PpgProbe:I
```

## Further development

- Calibrate the phone SpO₂ coefficients against a reference finger oximeter.
- Request `android.permission.health.READ_HEART_RATE` for Android 16+, where heart rate moves out of `BODY_SENSORS`.
- Save VitalSense live packets to the database (temperature and activity history); `VitalSenseRepository` is the planned place for this.
- Remember the last VitalSense board and reconnect to it on app start (today the address is kept only for the current session).

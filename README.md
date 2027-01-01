# BatteryDrain

BatteryDrain shows **what is really draining your battery** and helps you fix it. It reads the same
data the system uses (`dumpsys batterystats`, `dumpsys cpuinfo`), turns it into a readable diagnosis and
suggests concrete fixes. Every fix can be undone.

This is a fork of [BatteryWatch](https://github.com/FoxSoftware-code/BatteryWatch) by **Piotr Foks**, used
under the MIT licence. The original author keeps his credits; the changes listed below are mine.

> **No internet permission.** All measurements and history stay on your phone. No ads, no trackers, nothing
> leaves the device.

The interface is available in **English** and **Spanish** and follows the system language. On Android 13 and
later you can also pick it per app: Settings → Apps → BatteryDrain → Language, or inside the app under Actions.

## What this fork adds

- **Unlimited battery history.** The original pruned samples to 30 days; this one keeps them. Charging
  samples (one every 10 s) are still pruned after a year so the database does not grow forever.
- **CSV export**: history samples, a daily summary (screen-on hours, screen-off rate, battery drop, charges,
  max temperature, deep sleep share, hours with data and the three apps that drained most with the screen off),
  charging sessions, the samples of a single session, and the app table of the Diagnosis screen. The buttons:
  **Export CSV** and **Export daily summary** in History, **Export sessions (CSV)** and **Export this session
  (CSV)** in Charging, **Export app table (CSV)** in Diagnosis. That screen also has **Export system log
  (TXT)**, which saves the phone's own battery report as plain text. The file name carries the range you picked
  (`batterydrain-history-7d-2026-12-21.csv`), and the separator and decimals follow the interface language:
  ";" and comma in Spanish, so Excel in Spanish opens it correctly, "," and point in English. The history
  samples and the charging samples carry the millisecond timestamp (`timestamp_ms`), to line the data up with
  other programs.
- **Cycle report**: when you unplug, it measures what the battery drained since the previous unplug and
  compares it with your average over the last five cycles. Unplug at night and it waits until 08:00; with the
  switch off in History it stays quiet and the sampling carries on.
- **Colour themes**: system colours (Material You), green, amber or violet, each in light and dark.
- **Spanish translation**, complete, including the diagnosis findings and the CSV headers.
- Screen-on time is now split proportionally across each sample interval instead of requiring a whole
  interval to be on or off, and the interval's starting state comes from the previous sample.

## Requirements

- Android 12 (API 31) or later.
- Some features read system data that needs permissions granted once over ADB, or through
  [Shizuku](https://shizuku.rikka.app/) if you prefer not to use a computer. The app shows the exact
  commands and can grant them itself through Shizuku.

## Build

- Kotlin 2.4.0, Android Gradle Plugin 9.2.1, Gradle 9.4.1 (the wrapper downloads it).
- JDK 21 and Android SDK build-tools 36.0.0. `compileSdk` and `targetSdk` 36, `minSdk` 31.

```
./gradlew testDebugUnitTest assembleDebug
```

A release build needs a `keystore.properties` file in the project root (not in the repository) with
`storeFile`, `storePassword`, `keyAlias` and `keyPassword`. On machines with little memory the release lint
runs out of RAM; skipping it works:

```
./gradlew assembleRelease -x lintVitalAnalyzeRelease -x lintVitalReportRelease -x lintVitalRelease
```

## Screenshots

| Live | Diagnosis | Charging |
|---|---|---|
| ![Live](docs/screenshots/live.jpg) | ![Diagnosis](docs/screenshots/diagnosis.jpg) | ![Charging](docs/screenshots/charging.jpg) |

| History | Actions |
|---|---|
| ![History](docs/screenshots/history.jpg) | ![Actions](docs/screenshots/actions.jpg) |

Light theme, English interface. The Charging tab does not fit in one screen: the table shows the session
summary, and the [full screen](docs/screenshots/charging-full.jpg) has the level, current, temperature and
voltage graphs and the charging history.

## Licence and credits

MIT. See [LICENSE](LICENSE), which keeps Piotr Foks' copyright notice and adds mine for the changes.

Original project: https://github.com/FoxSoftware-code/BatteryWatch

Third-party: AndroidX and Jetpack Compose (Apache 2.0), Shizuku API by RikkaW (MIT).

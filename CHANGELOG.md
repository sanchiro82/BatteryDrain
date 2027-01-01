# Changelog

All notable changes to BatteryDrain are listed here. BatteryDrain is a fork of BatteryWatch (Strażnik
Baterii) by Piotr Foks, used under the MIT licence; the original project's history is kept below under
"Upstream history".

The fork restarted the version numbers at 1.0.0, so 1.1 here follows 1.0.0 and not upstream 1.4.2.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.4] - 2027-01-01

Brings the reliability fixes from BatteryWatch 1.5.0 (upstream commit `65775fe`), reviewed file by file and
ported where our code had diverged. Nothing stored is rewritten: samples and sessions already saved keep the
values they were written with.

### Changed

- **Live: the rate keeps the long window, now filtered.** The fork averages the whole visible window on purpose,
  because with 30 s the figure jumped and the hours forecast was worthless. What it did not do was separate power
  states, so just after unplugging the charging readings dragged the rate down or made it false. The window is
  unchanged; readings with a different power state than the last one are left out.
- **The capacity is no longer guessed.** The rate in %/h and the capacity note of a session assumed 5500 mAh for
  every phone. They now use the capacity the system reports in Diagnosis or the one measured in charging sessions,
  and show "–" until one of them exists. The note no longer calls the system figure "design".
- Charging alerts: with notifications off the alert is no longer marked as sent, so it appears once they are
  turned on; changing the threshold after the first alert arms a new one in the same session; a restart in the
  middle of a session no longer repeats the level alert. When the alerts cannot show, the screen says so and
  offers a button to the notification settings.
- Stopping an app asks first, from Actions and from Diagnosis.
- Texts: "Power" is now "Power into the battery", and "Charging slowed down because of temperature" is now
  "Charging may have slowed down because of temperature", which is what the data can support.
- CSV: the history samples and the charging samples carry the millisecond timestamp (`timestamp_ms`), to join
  them with data from other programs.

### Fixed

- History: the chart and the day summary reload when the app comes back to the foreground, instead of showing
  what was there the last time.
- Live: right after unplugging, the rate no longer includes the readings taken on the charger.
- Charging: a session left open because the system killed the monitor is closed with its last sample, so it
  stops showing as active and can be deleted.
- Actions: two changes in the same millisecond no longer share a log entry (undoing one undid both); "Done" is
  only shown when the system saved the value, and undo keeps the entry when the restore fails; undoing
  "Restrict" works on apps exempt from battery optimisation; if the second command of a restriction fails, the
  first one is reverted.
- Current: after a clean install a small reading (8 mA at rest) was read as 8 A until the unit was learned. Small
  readings are now left blank ("–") instead of shown, stored and exported as 8000 mA.
- Battery level and temperature: a level the system does not report no longer becomes a junk value, and a missing
  temperature is stored as empty instead of 0 °C, through the history, the CSV, the charts and the cycle report.
- The charging monitor and the overlay no longer take the app down when the system restarts them in the background
  and refuses the foreground service; Stop and Undo no longer close the app if Shizuku dies mid-command.
- Status reads (permissions, battery, appops dump) happen off the main thread, so coming back to the app no longer
  stutters.
- A phone held at 80% by battery protection is recorded as plugged in, not as "on battery without drain", which
  was lowering the rate and inventing charges and cycles.
- Without usage access the screen state is unknown: those stretches no longer enter the rates with the state of
  the previous sample.
- Android 12: the "tap to start the monitor" notice can appear again (it checked a permission that only exists
  from Android 13).
- Android 12 to 15: Diagnosis reads the battery report again, which uses another indentation and does not split
  app use into screen on and off; the app list came out empty. The screens now say when the system gives no split
  instead of showing zeros.

## [1.3] - 2026-12-21

### Changed

- **The morning report is now a cycle report.** It fires when the charger is unplugged instead of at 08:00, and
  it measures the cycle that just ended: from the previous unplug to the plug that closed it. It shows the rate
  in %/h, the points dropped and the hours counted, and compares them with the average of the previous five
  cycles (up to thirty are kept for that average). The old version measured only 00:00-07:00 and threw away any
  night with the charger in it, so whoever charges every night had the switch on and never saw a single
  report. A cycle compares by %/h, so a 6-hour day and an 18-hour day are comparable.
- Unplugging between 23:00 and 07:00 holds the notification until 08:00 instead of ringing at night; at any
  other hour it appears at once. One notification per cycle at most.
- Fewer than two hours of usable data in the cycle and nothing is sent. The same rules as before decide what
  counts: no stretch with the charger, no gap over three hours between samples, no rising level.
- The switch in History works exactly as before and keeps its state: off means no notifications and the
  sampling carries on untouched; on means it reports again from the next unplug. Under the description there
  is now a line with the count while the five cycles are not there yet ("3 of 5 cycles counted").
- Nothing is migrated: cycles are worked out from the samples already stored, so the days already in the
  history count towards the five. Past nights are not re-sent as notifications.

### Fixed

- History: the cycle counter under the report card counted only the cycles inside the range selected above,
  so with 24 h chosen it said "1 of 5 cycles counted" when there were three. It now always looks at the same
  32 days the notification does, whatever range is selected.
- Texts: the app called itself BatteryWatch in five permission and Shizuku messages (English) and Batería in
  four (Spanish). It is BatteryDrain everywhere except the credit to the original author in About, which stays
  as it is on purpose.
- Texts: the Language section read "Per-app language, Android 13 and later", which repeated Android 13 and was
  unclear; it now says what the setting does and what happens on Android 12. The Shizuku paragraph was three
  ideas in one sentence and never said which app's screen it opens; it now says what Shizuku is for, what
  happens without it and how to start it. The section title says "restrict apps from here".
- Texts: two permission messages used German quotation marks; they now use the ones of each language. One
  confirmation spoke in the first person ("I'll open the app's settings"), which no other text does.
- Charging: the "Health (system)" row is hidden when Android does not report it, instead of showing "unknown".
- Charging: deleting a session asks for confirmation before removing it and its samples.
- Charging: the four charts of a session (level, current, temperature, voltage) now use a time axis: each
  point takes the width of the time it covers instead of the same width as every other sample. The grey band
  that marks the screen being on is worked out by time too, so it matches the "Screen on" percentage of the
  summary instead of looking wider when the phone was sampled more often with the screen on.

## [1.2] - 2026-12-21

### Added

- History, **Charging** card: a fourth figure under the two screen rates showing the hours the phone spent
  plugged in within the selected range. Before, those hours were taken out of both rates and then landed in
  "No data", so a night on the charger looked like missing samples. The four cards (screen off, screen on,
  charging, no data) add up to the selected range, and the line underneath says how many hours that is. No
  setting: the card is there whenever the range has charging in it.
- History, **Battery optimization** card, with the button **Allow unrestricted** (Spanish: *Permitir sin
  restricciones*): it sits under the four cards and only shows up while the app is not exempt from battery
  optimization. The button opens the system dialog that lets the app keep sampling with the screen off; once
  granted, the card reads "Unrestricted: Android leaves the sampling alone" and the button goes away. Nothing
  is forced: without the exemption the app works the same, only with possible gaps in the history.
- Diagnosis, **Export app table (CSV)** button (Spanish: *Exportar tabla de apps (CSV)*), next to *Analyze
  again*: writes `batterydrain-apps-<date>.csv`, one row per app that used any battery, sorted by consumption
  with the screen on or off. Columns: app name, uid, total mAh since the last full charge, mAh with the screen
  off, mAh with the screen on, mAh while charging, share of the on-battery total, minutes in the foreground,
  in the background and cached, wake-up alarms, CPU minutes, and Wi-Fi and mobile megabytes. The field
  separator and the decimal follow the app language, like the other CSVs.
- Diagnosis, **Export system log (TXT)** button (Spanish: *Exportar registro del sistema (TXT)*): writes
  `batterydrain-batterystats-<date>.txt` with the phone's own battery report, the whole `dumpsys batterystats`
  output the app reads to build the screen, as plain text to hand to another program. It is read when the
  button is pressed, not when the screen opens. Needs the DUMP permission granted by adb; if it is missing,
  a message says so instead of writing an empty file.
- Diagnosis: a line under those two buttons explaining that the log is the system's own battery report, the
  same one the screen is built from.

### Changed

- History: the two export buttons name the selected range in their label, **Export CSV (7 days)** and
  **Export daily summary (7 days)**, with the same seven options as the chips above (24 h, 3 days, 7 days,
  30 days, 90 days, 1 year, All). The file name already carried the range; the label did not.

## [1.1] - 2026-12-21

### Added

- History: third card with the hours that fall in neither figure ("No data"), so screen off, screen on and
  the rest add up to the selected range instead of leaving the reader to guess what is missing.
- Daily summary CSV: battery drop in points, number of charges, maximum temperature and hours with data. The
  apps column now starts with the time the snapshot was taken, because it is a snapshot of the cycle since
  the last charge, not of the whole day.

### Changed

- CSV file names are in English and carry the selected range: `batterydrain-history-7d-2026-12-21.csv` and
  `batterydrain-days-7d-2026-12-21.csv`, plus `batterydrain-sessions-<date>.csv` and
  `batterydrain-session-<id>.csv` on the Charging tab. Before, the name was in Spanish and had only the date.
- CSV numbers follow the interface language: with the app in English the separator is "," and the decimal
  point; in Spanish it stays ";" and the decimal comma, which is what Excel in Spanish expects.
- Morning report: only sent when there is an average of five nights to compare with. Without it the
  notification said the night's figure and that there was nothing to compare it to, which is noise.
- Repair plan: below one hour of data it now says there is not enough data yet, instead of "nothing to fix:
  battery use looks normal". The conclusion and the plan's rate already needed an hour; the message did not
  say so.
- New icon: a segmented battery with a heart holding a plus, overlapping at the bottom right, black on white.
  Adaptive, drawn to fill the launcher's circle without being clipped, with a monochrome layer for themed
  icons. The old one was a battery with a magnifier on a dark green plate.

### Fixed

- Charging sessions that start more than two minutes after plugging in stored the level of the first 10-second
  sample as the start level, so the charge added and the capacity estimate came out low. They now use the
  level of the last history sample before the plug, and the session keeps saying "estimated start".

## [1.0.0] - 2026-12-18

First release of the fork.

### Added

- Spanish translation, complete, including the diagnosis findings and the CSV headers.
- CSV export: history samples, charging sessions, the samples of a single session and a daily summary.
- Unlimited battery history (the original pruned samples to 30 days).
- Morning report at around 8:00 comparing last night's drain with the previous nights.
- Colour themes: system colours (Material You), green, amber or violet, each in light and dark.
- Adaptive icon (battery with a magnifier) with a monochrome layer for themed icons.
- Light and dark screenshots in the README and in the F-Droid metadata.

### Changed

- Screen-on time is split proportionally across each sample interval, and the interval's starting state comes
  from the previous sample, so the screen-on and screen-off cards stop landing at 0,0 h with normal use.
- Diagnosis titles state only what was measured, so the title and the body of a card no longer contradict
  each other.
- Status and navigation bar icons follow the theme chosen in the app, not the system's.

## Upstream history

The entries below are the original project's, unchanged.

## [1.4.2] - 2026-12-15

### Added
- App icon: a shield with a lightning bolt (the app guards the battery against what drains it), adaptive, with a monochrome layer for themed icons (Android 13+). Before, the app used a system bitmap.
- F-Droid metadata: icon and five screenshots in `fastlane/metadata/android/en-US/images`.

### Changed
- The release APK no longer contains the dependency info block, which only Google can read. F-Droid flags that block.

## [1.4.1] - 2026-12-15

### Added
- Diagnosis: new "Weak cellular signal" finding when the signal was weak at least 20% of the time on battery (high severity from 40%), or when the phone searched for a network at least 5% of the time (high from 15%). It explains why a weak signal drains the battery. With two active SIM cards it suggests turning off the one you don't need at the moment. It also suggests Wi-Fi calling plus airplane mode with Wi-Fi where the signal is weak but Wi-Fi is good, and has buttons for mobile network and airplane mode settings. The SIM count comes from the SIM state, so no new permission is needed. Phones without the RSRP breakdown (AOSP, Pixel) are read from "Phone signal levels" and "Signal scanning time".
- The gestures shortcut (flashlight with the screen off, sensor wakeups, Actions screen) is no longer OnePlus/OPPO only. The app checks the phone for a gestures screen it can really open: OnePlus/OPPO/realme screen-off gestures, Moto Actions on Motorola, Settings → Gestures on Pixel and other AOSP-based phones. Where none opens, the flashlight finding names the menu path for that brand instead (Samsung: Advanced features → Motions and gestures; Motorola: Moto app → Gestures; Pixel; Xiaomi; or a hint to search Settings for "gestures").
- No computer needed for setup: with Shizuku running (it can be started through Wireless debugging), the "Missing permissions" banner has a "Grant via Shizuku" button that runs the same commands as `setup_permissions.sh`. The permissions stay after Shizuku is stopped. If the phone still rejects some of them, the message names which ones and points to "Disable permission monitoring" on OnePlus / OPPO / realme.
- Without the `DUMP` permission, Diagnosis and the other `dumpsys` reads fall back to Shizuku when it is running with access, so they work on phones where ADB was never used (e.g. Samsung). After Shizuku access is allowed, a diagnosis that failed on missing permissions runs again by itself.
- Release workflow: APKs in Releases are built by GitHub Actions from a version tag, with a SHA-256 checksum and a build provenance attestation (`gh attestation verify`).
- README: FAQ (differences from the system screen and other apps, the app's own battery use, safety, capacity estimate, platforms) and install notes (which file to download, "problem parsing the package", Play Protect).

### Changed
- Bottom bar: own 24 dp vector icons instead of the system bitmaps, which came in different sizes (the Charging icon was tiny and its label sat higher than the others, and the selection indicator on Live went past the screen edge).
- Actions screen: screen timeout options are one row of equal buttons (30 s to 10 min) with the current value highlighted. The settings shortcuts (Gestures, Display / AOD, Wi-Fi) are one even row. In the app list, name and mAh share a line, the stats fit on one line (alarms only when there are any), the buttons line up with the text, and the entries are separated by dividers.

## [1.4.0] - 2026-12-15

### Added
- Diagnosis is now a "Repair plan". At the top: screen-off drain now and the estimate after the steps, progress ("Done: 2 of 6") and an "Apply settings" button that applies the reversible setting changes from the plan in one go, after confirmation (restricting apps is left to each step). Below it, numbered steps sorted by severity and estimated gain in %/h, each with its buttons. A step is marked done from the phone's real state (setting value, app restricted in background); steps that only open a settings screen can be marked done by hand. Findings without an action are under "Other findings", the tiles and raw data under "Detailed data".
- Repair plan: after the next full charge, the plan compares screen-off drain with the previous charge cycle ("Previous charge cycle: 4.5%/h → now 2.1%/h"). The cycle is recognized by the stats reset time in batterystats; hand-made marks are cleared when a new cycle starts.
- Diagnosis: the "Screen off" finding now names the three biggest causes (apps and the flashlight) with their share in %/h, estimates the drain without them, and has a "Restrict <app>" button for each. When apps explain only part of the drain, it points to the modem, Wi-Fi and wakeup findings.
- Diagnosis: new per-app findings for GPS used with the screen off (opens the app's permissions to set location to "only while using") and for mobile data with the screen off (opens the app's background data screen, plus "Restrict in background").
- Diagnosis: kernel wakelocks and wakeup reasons are grouped by hardware source (modem, Wi-Fi, Bluetooth, sensors, app alarms). Each group that wakes the phone often gets a finding with a step-by-step plan and buttons: mobile network settings, Wi-Fi or Bluetooth settings, Bluetooth scanning off, screen-off gestures and display settings, or "Restrict" for the apps with the most alarms.

### Changed
- Live screen: while plugged in, the current chart is titled "Charging current" instead of "Current draw".
- Without Shizuku, "Restrict in background" and "Stop" now open the app's own battery screen (Restricted / Don't allow and Force stop in one place) instead of the general App info page. Phones without that screen still get App info.
- Apps that already have background work restricted show "Restricted in background" instead of the button, on the Actions and Diagnosis screens. The state is read with the existing DUMP permission (`dumpsys appops`), so no new permission or Shizuku is needed, and it refreshes when you come back from Settings.
- The current home screen app (e.g. Moto App Launcher) no longer gets "Restrict in background" or "Stop", so the launcher cannot be stopped or restricted by accident. The same applies to the enabled keyboards (e.g. Gboard), since a stopped keyboard leaves you unable to type. On the Diagnosis screen "Stop" now follows the same exclusions as "Restrict" (system core, Google services, the launcher).
- Apps that are currently stopped (after "Stop" here or Force stop in Settings) are hidden from the Actions list until they run again. The list refreshes right after "Stop" and when you come back from Settings.
- Chrome (`com.android.chrome`) can now get "Restrict in background" and "Stop". Its package name starts with `com.android`, so it was treated like a part of the system and never offered them.
- A vendor package name (e.g. `com.oneplus`, `com.coloros`, `com.oplus`) now protects an app only when it is a system app. Apps from these vendors installed from a store, such as OnePlus Notes, Recorder or ColorOS Translate, can get "Restrict in background" and "Stop" like any other app.
- The default SMS app and the default phone app no longer get "Restrict in background" or "Stop", so messages and calls keep arriving. The same applies to apps with an enabled accessibility service (e.g. a call recorder) and to companion apps of paired devices (a watch or band app, Android Auto), read from `dumpsys companiondevice` with the existing DUMP permission.

### Fixed
- Live screen: while charging, the current chart was a flat line at 0, because charging current is negative and the chart started at 0. The chart now includes negative values.
- Charging monitor: after pressing "Stop", auto-start came back only with the next history sample (15 minutes or more, much later in Doze), so unplugging and plugging in again soon after did not start the monitor. The same happened after the system blocked a start in the background. Auto-start is now re-armed as soon as the charger is unplugged.
- The "Wi-Fi scanning" switch on the Actions screen and the scanning finding read a setting that Android 11+ no longer keeps up to date, so the switch could show the wrong state and not move after being changed. The state now comes from the Wi-Fi service.
- After opening the app from a notification, rotating the phone switched back to the notification's tab.
- "Undo" for a setting that had no value before wrote 0 instead of restoring the system default.
- The "Screen-off gestures" button, and the same action on the flashlight finding, opened the main Settings on phones other than OnePlus/OPPO. They are now shown only on phones that have this screen.
- On phones that report the battery current in µA, small currents (below 20 mA, e.g. at 100% or in deep sleep) were read as mA, so 8 mA showed as 8000 mA on the Live screen, in the overlay, in History and in the charging monitor. The app now learns the unit from the readings and remembers it.
- The direction of the current was taken from the battery status, so while plugged in (also at "Full") a phone using more than the charger gives was still shown as charging. The app now learns the sign convention of the phone (on battery, and confirmed once while charging) and shows the real direction; the Live screen labels it "Draw" in that case. Phones that always report a positive value keep the old behaviour.
- Charging monitor: stopping it ("Stop" or unplugging) while it was taking a sample could still save that sample under no session (it stayed in the database forever) and bring back the removed monitor notification. Saving a sample and ending the session no longer overlap, and the session is ended only once.
- Shizuku commands could hang forever when a command wrote more than ~64 KB to stderr, because stdout was read to the end before stderr. Both are now read at the same time, and the command's input is closed so it cannot wait for it.
- The Actions screen asked the system for the home screen app and the enabled keyboards for every app on every redraw. They are now read once per analysis, and the Actions and Diagnosis screens use that result.
- Every wakelock finding said "Audio/music playback is a normal reason", also for wakelocks that have nothing to do with audio (e.g. a background job of an ad library). The sentence is now shown only for audio wakelocks (AudioMix, AudioOffload and similar).
- Motorola "Battery care" (`com.motorola.batterycare`) was offered "Restrict in background" when it set many wakeup alarms. It is a system app that handles charging protection, so it is now protected like other system apps.
- OnePlus/OPPO system services outside the protected vendor prefixes (AON service `com.aiunit.aon`, WAPI certificates, carrier notifications `com.cota`, FIDO) could get "Restrict in background". They are now protected like other system apps.

## [1.3.2] - 2026-12-09

### Fixed
- Diagnosis failed with "getPackagesForUid … requires INTERACT_ACROSS_USERS" when Private Space (or another profile) was set up, e.g. on Pixel with Android 15+ (#13). Apps from another profile are now marked "(other profile)" instead of "(clone)" and are not offered for background restriction, because the commands act on the main profile.

### Added
- `setup_permissions.sh` optionally grants `INTERACT_ACROSS_USERS`, so apps in Private Space or a work profile show their names instead of UID numbers.

## [1.3.1] - 2026-12-08

### Fixed
- The floating overlay could disappear off screen: a position saved in landscape, or after dragging past the right edge, left the bubble outside the screen in portrait while its notification stayed on. The bubble now always stays fully on screen, also after rotating the phone; an existing wrong position is corrected on the next start.

### Changed
- The Live and Charging screens refresh only while the app is visible. Before, they kept reading the battery, CPU and charging state every few seconds in the background and with the screen off.
- The APK is much smaller (about 2.6 MB instead of 21.7 MB): the release build is now minified and unused resources are removed.

## [1.3.0] - 2026-12-04

### Added
- **Floating overlay** on the Live screen. Shows current (mA), power (W) and temperature (°C) over other apps; level (%) and voltage (V) can be turned on too. Green while charging, orange on battery. Close it with ✕ (long-press the bubble), from its notification or with the switch.
- **App search in Diagnosis.** Find any app by name or package name, not only the top 25 by battery use.
- **App details in Diagnosis.** Tap an app to see battery use on battery, screen on, screen off and while charging; what used power with the screen off; time in foreground, foreground service, background and cached; CPU time; wakeup alarms; data downloaded over Wi-Fi and mobile; its wakelocks. With **Restrict background** and **Stop** buttons.
- `setup_permissions.sh` also grants `SYSTEM_ALERT_WINDOW` for the overlay (optional; the app can ask for it itself).

## [1.2.0] - 2026-12-02

### Added
- History keeps 30 days of samples (was 14), with a new "30 days" range.
- Battery level and temperature charts use a real time axis; gaps in the data show as gaps in the line.
- Per-day summary: battery used, screen-off drain rate, screen-on time, number of charges and max temperature.

### Fixed
- Empty "Top processes" section on the Live screen ([#4](https://github.com/FoxSoftware-code/BatteryWatch/issues/4)). The live list needs Shizuku; without it the section shows apps by battery use since the last charge.

### Changed
- Clearer names for system components (e.g. "Media codecs" instead of "UID 1046"); apps that share a name are told apart.

## [1.1.0] - 2026-11-25

### Added
- English interface. The app follows the system language: English by default, Polish on Polish phones.
- Per-app language on Android 13+.
- `TranslationsTest` checks that every language has the same strings and format arguments.

### Changed
- Dates and times use the locale's format.

## [BatteryWatch 1.0.0] - 2026-11-25

First public release.

### Added
- **Live**: current draw (mA/W), temperature, drain rate, top CPU processes.
- **Charging**: monitoring while plugged in, charge rate, time to 80%/100%, estimated capacity, overheating and throttling detection, 30-day history, alerts.
- **Diagnosis**: `batterystats` analysis with findings sorted by severity and one-tap fixes.
- **History**: screen-on vs screen-off drain, sampled every 15 minutes.
- **Actions**: brightness, timeout, background scanning, restricting apps. Every change can be undone.

[1.3]: https://github.com/sanchiro82/BatteryDrain/compare/batterydrain-1.2...batterydrain-1.3
[1.2]: https://github.com/sanchiro82/BatteryDrain/compare/batterydrain-1.1...batterydrain-1.2
[1.1]: https://github.com/sanchiro82/BatteryDrain/compare/batterydrain-1.0.0...batterydrain-1.1
[1.0.0]: https://github.com/sanchiro82/BatteryDrain/releases/tag/batterydrain-1.0.0
[1.4.2]: https://github.com/FoxSoftware-code/BatteryWatch/compare/v1.4.1...v1.4.2
[1.4.1]: https://github.com/FoxSoftware-code/BatteryWatch/compare/v1.4.0...v1.4.1
[1.4.0]: https://github.com/FoxSoftware-code/BatteryWatch/compare/v1.3.2...v1.4.0
[1.3.2]: https://github.com/FoxSoftware-code/BatteryWatch/compare/v1.3.1...v1.3.2
[1.3.1]: https://github.com/FoxSoftware-code/BatteryWatch/compare/v1.3.0...v1.3.1
[1.3.0]: https://github.com/FoxSoftware-code/BatteryWatch/compare/v1.2.0...v1.3.0
[1.2.0]: https://github.com/FoxSoftware-code/BatteryWatch/compare/v1.1.0...v1.2.0
[1.1.0]: https://github.com/FoxSoftware-code/BatteryWatch/compare/v1.0.0...v1.1.0
[BatteryWatch 1.0.0]: https://github.com/FoxSoftware-code/BatteryWatch/releases/tag/v1.0.0

# Kangoo ZE Spy

Notes for contributors, and for Claude Code, which reads this file on its own.

Android app that shows data of a Renault Kangoo ZE (X61, 22 kWh battery; tested with a phase 1 car, phase 2 not checked) via an ELM327 adapter with Bluetooth, Bluetooth LE or WLAN. Fork of FluenceZESpy. Plain Java and XML layouts, one module (`app`).

## Rules that must not be broken

- **Reading is the default. Writing to an ECU is allowed only to gather more information. Write features are noted for an extended version, not planned.** A write is an active change of ECU parameters, as workshop diagnostic tools make it: for example changing the wiper behaviour, switching off the seat belt warning, or resetting or writing SOH or km values. Writes never run while the car is driven, and each write needs an explicit confirmation by the user. Services `21` and `22` are the normal read path. No write is implemented yet: `UdsResponse.isReadRequest()` and `BTELMAsyncTask.isAllowed()` still allow only reads. Change them only together with a decision on the write feature. Do not bypass them.
- **No personal data in the repository, issues or pull requests:** no recordings, vehicle identification numbers, licence plates or adapter addresses. Tests use invented data. Documentation and commit messages do not describe other users or their cars. Mileages and dates of tests are allowed.
- **No code, pictures or files without the permission to use them.** Mark the source of a signal in `docs/signals-kangoo.md` with one of its marks. Name only public sources such as OVMS, CanZE or Fluence ZE Spy, and only for what really comes from them. Everything else gets the mark X, without names of tools, databases or files.
- **Never invent a value.** If a signal is unknown, not plausible or not checked, show `-` or mark it as open.
- No signing keys or passwords in the repository.

## Commands

Needs JDK 17 or newer and the Android SDK (`ANDROID_HOME` or `local.properties`). On Windows use `gradlew.bat`.

```
./gradlew assembleDebug testDebugUnitTest                 # before every commit
./gradlew testDebugUnitTest --tests '*KangooSignalsTest'  # one test class
./gradlew assembleRelease                                 # unsigned
```

The tests run on the JVM, without a device, adapter or car.

## Where things are

All classes are in `app/src/main/java/pt/alexmol/fluencezespy`. The package keeps the name of the original app, the application id is `io.github.thesmartgerman.kangoozespy`.

| Class | Purpose |
|---|---|
| `KangooSignals` | table of all requests, frames and signals |
| `KangooValues` | scaling, plausibility limits and calculations, `NaN` = unknown |
| `DriveStatistics` | values that the app works out over a drive |
| `BTELMAsyncTask` | sets up the ELM327 and polls the car on its own thread |
| `EcuScan` | "Scan ECUs" in the settings, only in debug builds |
| `UdsResponse` | checks and decodes an answer |
| `ElmService` | owns the connection, also in the background |
| `ElmTransport` | one connection: Bluetooth, Bluetooth LE, WLAN, simulation or replay |
| `GattBleLink`, `BleProfile` | Bluetooth LE of Android, finds the service of the adapter |
| `SignalOrigin`, `SignalOriginTip` | where each shown value comes from, only visible in the debug version |
| `RecordedDrive`, `DriveTimeline` | a recorded drive for the replay, and when eco mode, lights and others were on in it |
| `ElmTrafficLog` | "Diagnostic data", masks the vehicle identification number |
| `DisplayInfo` | line about the display for "Diagnostic data" |
| `MainActivity` | events, stored values, phone and tablet view |
| `Page2`, `Page1`, `Page0` | pages Driving, General, Battery |
| `Page3`, `Journal` | page Journal and its values. `JournalActivity` shows it in the tablet view. |
| `BatteryVoltages` | page Cells |
| `Settings`, `ConnectionSettings`, `BleSelection`, `CarSettings` | settings |
| `UpdateCheck`, `UpdateSettings`, `AppVersion` | search for a newer version on GitHub, its lines in the settings, and the comparison of versions |
| `ServiceDates`, `ServiceReminder`, `ReminderBar`, `ServiceSettings` | service and inspection dates of the user: when they are due, storage and notification, the line below the pages, and the lines in the settings |
| `CellWarning`, `CellAlarm`, `CellVoice`, `CellWarningBar`, `CellSettings` | warnings of the cells: when to warn, watching the connection, voice, the red line above the pages, and the lines in the settings |
| `CarPicture`, `ColourPalette` | picture of the car in the selected colours, and the palettes for them |

The way of a value: `BTELMAsyncTask` reads it, `KangooSignals` decodes it, `MyBus` brings it to `MainActivity`, which keeps the raw value in `valoresmemorizados`. The pages show it through `KangooValues`.

## Add or change a signal

1. Add it to `KangooSignals` and to the table in `docs/signals-kangoo.md`. Both must stay the same.
2. Put scaling and limits into `KangooValues`, not into the pages.
3. Let `SimulatedElmTransport` answer the request.
4. Give it a short name and its view in `SignalOrigin`.
5. Add tests, and explain a visible value in `docs/pages.md`.
6. Say whether it was checked at a car. The simulation and the tests only prove the code, not the meaning of a value.

Read as rarely as the value allows (`Cycle`): every request slows down the speed and the power needle.

## Pitfalls

- Each page has four layouts with the same ids: `sectionN`, `sectionN_land`, `sectionN_noite` and `sectionN_land_noite` ("noite" = night). Change all four. `ScreensTest` finds missing ids. Only the journal creates its views in the code.
- The tablet view shows the first three pages at once. Look at phone and tablet, portrait and landscape, day and night.
- Bytes count from 1, and bit 0 is the most significant one, see `docs/signals-kangoo.md`.
- Cheap adapters differ. Keep the fallbacks for older ones: version 1.4 must still work, and new commands need a fallback.
- `minSdk` is 26. Runtime permissions differ on Android 12, 13 and 17.
- Simulation and replay must stay in debug builds only (`ElmSimulation.AVAILABLE`), and their values must not replace the stored values of the car.

## Style

- English for code, comments, texts of the app, documentation and commits. Portuguese comments of the original may stay.
- Java 8 language level, no Kotlin. Add a new library only if it is really needed, and list it in `app/src/main/assets/third_party_licenses.txt`.
- Keep protocol and calculation code free of Android classes, so that it can be tested on the JVM.
- Keep changes small, and do not reformat code that you do not change.
- The pictures of the cars, the battery and the power scale come from `tools/*.py`. Change the scripts, not the results.

## Branches

| Branch | Content |
|---|---|
| `develop` | default branch, the current state of the development |
| `master` | released versions only, each with a tag `vX.Y.Z` |
| `feature/...`, `fix/...`, `docs/...` | one change each, started from `develop` |

- Create a branch before the first change. Never commit directly to `develop` or `master`.
- Merge a branch into `develop` only after it was checked: the build and all tests pass, and a visible change was looked at in the app. Keep the branch, delete it only if the maintainer asks for it.
- `develop` is merged into `master` only for a release.
- An urgent fix of a release starts from `master` and goes into `master` and `develop`.

## Contributing

- For larger changes, a new layout or a new signal, open an [issue](https://github.com/TheSmartGerman/KangooZESpy/issues) first. For a layout, add a sketch or a picture.
- Pull requests go to `develop`. Say what changed, how it was tested (simulation, replay or car) and what is not checked.
- The app is under the MIT License (see [LICENSE](LICENSE)). What you contribute is under the same license, see the [README](README.md#license).
- Never operate the app while driving to test something.

More: [Development](docs/development.md), [Signals](docs/signals-kangoo.md), [Help with testing](docs/testing.md)

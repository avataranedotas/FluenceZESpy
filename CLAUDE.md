# Kangoo ZE Spy

Notes for contributors, and for Claude Code, which reads this file on its own.

Android app that shows data of a Renault Kangoo ZE (X61, 22 kWh battery; tested with a phase 1 car, phase 2 not checked) via an ELM327 adapter with Bluetooth or WLAN. Fork of FluenceZESpy. Plain Java and XML layouts, one module (`app`).

## Rules that must not be broken

- **The app only reads.** It sends only the services `21` and `22`. No diagnostic session, security access, write or clearing of fault codes. `UdsResponse.isReadRequest()` and `BTELMAsyncTask.isAllowed()` enforce this. Do not loosen or bypass them.
- **No personal data in the repository, issues or pull requests:** no recordings, vehicle identification numbers, licence plates or adapter addresses. Tests use invented data.
- **No code, pictures or files without the permission to use them.** Name the source of a signal in `docs/signals-kangoo.md`.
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
| `UdsResponse` | checks and decodes an answer |
| `ElmService` | owns the connection, also in the background |
| `ElmTransport` | one connection: Bluetooth, WLAN, simulation or replay |
| `ElmTrafficLog` | "Diagnostic data", masks the vehicle identification number |
| `MainActivity` | events, stored values, phone and tablet view |
| `Page2`, `Page1`, `Page0` | pages Driving, General, Battery |
| `BatteryVoltages` | page Cells |
| `Settings`, `ConnectionSettings` | settings |

The way of a value: `BTELMAsyncTask` reads it, `KangooSignals` decodes it, `MyBus` brings it to `MainActivity`, which keeps the raw value in `valoresmemorizados`. The pages show it through `KangooValues`.

## Add or change a signal

1. Add it to `KangooSignals` and to the table in `docs/signals-kangoo.md`. Both must stay the same.
2. Put scaling and limits into `KangooValues`, not into the pages.
3. Let `SimulatedElmTransport` answer the request.
4. Add tests, and explain a visible value in `docs/pages.md`.
5. Say whether it was checked at a car. The simulation and the tests only prove the code, not the meaning of a value.

Read as rarely as the value allows (`Cycle`): every request slows down the speed and the power needle.

## Pitfalls

- Each page has four layouts with the same ids: `sectionN`, `sectionN_land`, `sectionN_noite` and `sectionN_land_noite` ("noite" = night). Change all four. `ScreensTest` finds missing ids.
- The tablet view shows all three pages at once. Look at phone and tablet, portrait and landscape, day and night.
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
- Merge a branch into `develop` only after it was checked: the build and all tests pass, and a visible change was looked at in the app. Then delete the branch.
- `develop` is merged into `master` only for a release.
- An urgent fix of a release starts from `master` and goes into `master` and `develop`.

## Contributing

- For larger changes, a new layout or a new signal, open an [issue](https://github.com/TheSmartGerman/KangooZESpy/issues) first. For a layout, add a sketch or a picture.
- Pull requests go to `develop`. Say what changed, how it was tested (simulation, replay or car) and what is not checked.
- "You are free to use the source code", as with the original app. This also applies to what you contribute, see the [README](README.md#license).
- Never operate the app while driving to test something.

More: [Development](docs/development.md), [Signals](docs/signals-kangoo.md), [Help with testing](docs/testing.md)

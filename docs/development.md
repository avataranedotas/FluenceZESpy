# Development

The development takes place in the branch `develop`, `master` has the released versions. [CLAUDE.md](../CLAUDE.md) has the rules for branches and code.

## Build

Needs the Android SDK and a JDK, for example the one of Android Studio.

```
./gradlew assembleDebug testDebugUnitTest
```

The APK is then in `app/build/outputs/apk/debug`. This debug version is called "Kangoo ZE Spy Debug". It has the same application id as the release version, so it replaces it and uses its settings and files. For this both need the same signature. `./gradlew assembleRelease` builds the release version, which has to be signed before it can be installed.

`./gradlew lintDebug` runs Android Lint, the report is `app/build/reports/lint-results-debug.html`. Run it before a release. `app/lint-baseline.xml` has the older warnings, so the report only shows new ones, and a new error stops the build. Fix new findings in place of adding them to the baseline.

## Simulation and replay

Only the debug version has these, in its settings under "SIMULATION":

- **Synthetic data:** a simulated adapter and car with invented values.
- **Recorded drive:** replays a file written with ["Diagnostic data"](diagnostic-data.md) on. In fast forward the app asks less often in relation to the drive and may miss short events.

The bar of a recorded drive and the list of the files show three lines over its time:

| Line | Colours |
|---|---|
| 1 | eco mode (green) and kickdown (red) |
| 2 | low beam (yellow) and high beam (blue) |
| 3 | cruise control (light green) and speed limiter (orange), not in standby |

Grey means off. A dark gap means that the value was not read: the high speed mode leaves out all of them except the kickdown, and files of older versions have no lights. The lights are only read every ten seconds, so their times are not exact.

The values of both do not replace the stored values of the car.

## Where a value comes from

The debug version shows the origin of a value when you tap it.

| Shown | Meaning |
|---|---|
| `7bb:2101:HV_A` | response id of the controller, request, short name |
| `654:42-51:RANGE` | broadcast frame, first and last bit, short name. Bit 0 is the most significant bit of the first byte |
| `calc:HV_KW` | calculated by the app, the lines below are the sources |

- Bars on the page Cells show the requests of the cell.
- A tap on a value does not press a button below it. Tap next to the value for the button.
- The short names are made up for this app. They are in `SignalOrigin.java`, ids and requests come from `KangooSignals.java`.

## Signals

[signals-kangoo.md](signals-kangoo.md) has the table of all requests and frames. `KangooSignals.java` is the same table in code, so change both.

## Pictures

The pictures of the Kangoo Transporter, the Kangoo Maxi and the traction battery are own drawings. `python tools/car_pictures.py` writes them as vector drawables. It also writes the palettes and styles for the colours to `values/car_colours.xml`. The settings select vehicle, colour and tint, `CarPicture` puts them together. `python tools/dash_pictures.py` draws the power scale of the Kangoo (up to 60 kW, orange from 44 kW) on the dashboard pictures of Fluence ZE Spy.

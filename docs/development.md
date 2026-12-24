# Development

The development takes place in the branch `develop`, `master` has the released versions. [CLAUDE.md](../CLAUDE.md) has the rules for branches and code.

## Build

Needs the Android SDK and a JDK, for example the one of Android Studio.

```
./gradlew assembleDebug testDebugUnitTest
```

The APK is then in `app/build/outputs/apk/debug`. `./gradlew assembleRelease` builds the release version, which has to be signed before it can be installed.

## Simulation and replay

Only the debug version has these, in its settings under "SIMULATION":

- **Synthetic data:** a simulated adapter and car with invented values.
- **Recorded drive:** replays a file written with ["Diagnostic data"](diagnostic-data.md) on. In fast forward the app asks less often in relation to the drive and may miss short events.

The values of both do not replace the stored values of the car.

## Signals

[signals-kangoo.md](signals-kangoo.md) has the table of all requests and frames. `KangooSignals.java` is the same table in code, so change both.

## Pictures

The pictures of the Kangoo Transporter, the Kangoo Maxi and the traction battery are own drawings. `python tools/car_pictures.py` writes them as vector drawables. The settings select the vehicle. `python tools/dash_pictures.py` draws the power scale of the Kangoo (up to 60 kW, orange from 44 kW) on the dashboard pictures of Fluence ZE Spy.

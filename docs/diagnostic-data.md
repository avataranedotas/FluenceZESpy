# Diagnostic data

With "Diagnostic data" in the settings the app writes the traffic with the adapter to text files, one for each time the connection is started. The option is off at first, in the debug version it is on.

## What is in the files

- The first line names the version of the app, the Android version, the model of the device and whether the adapter is connected with Bluetooth or WLAN, but not the address of the adapter.
- After that comes each command and answer with its time.
- While the option is on, the app also reads values that it does not show: accelerator pedal, eco mode request and the last refused starts.
- The digits of the vehicle identification number are masked. Everything else that the car answered is in the files, for example the odometer. Share them only with people you trust.

## Where the files are

- They stay on the device and are left out of backups.
- Above 100 MB the oldest ones are deleted.
- Uninstalling the app deletes all of them.

## Save or share them

"Save or share diagnostic files" in the settings packs the files of the latest day or all of them into one ZIP file. It also names the version of the app, the model of the device and its Android version.

To copy the files to a computer with adb:

```
adb pull /sdcard/Android/data/io.github.thesmartgerman.kangoozespy/files/elm-logs
```

The debug version can [replay](development.md#simulation-and-replay) a recorded drive.

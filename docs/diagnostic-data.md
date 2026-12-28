# Diagnostic data

With "Diagnostic data" in the settings the app writes the traffic with the adapter to text files, one for each time the connection is started. The option is off at first, in the debug version it is on.

## What is in the files

- The first line names the version of the app, the Android version, the model of the device and whether the adapter is connected with Bluetooth, Bluetooth LE or WLAN, but not the address of the adapter.
- The second line describes the display: resolution, density (dpi), the space for the app (dp), portrait or landscape, and phone or tablet view. The display size (zoom) and the font size of Android are only named if they differ from the default. If something of it changes, for example because the device is turned, there is a new line. This helps to understand a picture of the app from another device.
- After that comes each command and answer with its time.
- While the option is on, the app also reads values that it does not show: eco mode request, and a second source for motor speed, range, mean consumption and DC/DC converter load. It also asks the instrument cluster for the maintenance values, the reasons for the warning lamps, its configuration and inputs such as the lights. From the EVC it reads the brake pedal, the parking brake and, once per connection, two more lists about the last ten charges and two about the last ten battery swaps, with the numbers of the batteries. The body controller is asked for the brake switch, indicators and doors every 10 seconds. In the high speed mode none of these extra values is read.
- The debug version can also write a file for "Scan ECUs", see [Settings](settings.md#elm327-connection).
- The digits of the vehicle identification number are masked, and so is the content of all frames that are received without a filter: only their ids are kept. Everything else that the car answered is in the files, for example the odometer. Share them only with people you trust.

## Where the files are

- They stay on the device and are left out of backups.
- Above 100 MB the oldest ones are deleted.
- Uninstalling the app deletes all of them.

## Save or share them

"Save or share diagnostic files" in the settings packs the files of the latest day or all of them into one ZIP file. It also names the version of the app, the model of the device, its Android version and the display.

To copy the files to a computer with adb:

```
adb pull /sdcard/Android/data/io.github.thesmartgerman.kangoozespy/files/elm-logs
```

The debug version can [replay](development.md#simulation-and-replay) a recorded drive.

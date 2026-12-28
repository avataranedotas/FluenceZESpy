# Settings

The gear at the top opens the settings.

<img src="images/settings.png" alt="First part of the settings of the debug version, with the connection and the cell warnings" width="300">
<img src="images/settings-end.png" alt="Last part of the settings, with the colours, the dates and the version" width="300">

The pictures show the debug version. The release version has no "SIMULATION" and no "Scan ECUs".

- **✓** at the top saves all changes, **✕** or the back button of Android drops them.
- The app disconnects from the adapter while the settings are open and connects again afterwards.

## ELM327 connection

| Setting | Meaning | At first |
|---|---|---|
| Bluetooth | The list shows the devices that are paired in the Bluetooth settings of Android. Choose the adapter. On Android 12 and newer the list needs the "Nearby devices" permission. | on |
| Bluetooth LE | Tap the line below to search for adapters nearby. Those that are probably an OBD adapter are at the top, but yours may also be under "Other devices". The adapter does not have to be paired in the settings of Android. The search needs the "Nearby devices" permission on Android 12 and newer, on older versions the location, which also has to be switched on. The app does not use or store your location. | off |
| WLAN | IP address or name and port of the adapter. They are in its manual. Connect the device to the WLAN of the adapter first. | off, `192.168.0.10`, port `35000` |

**Test connection** tries what is entered at the moment, without saving it:

| Result | Meaning |
|---|---|
| ✓ Connected to …, supported | The adapter works with the app. The line also shows the version of the ELM327 and, if the adapter reports it, the voltage it measures. The test does not ask the car. |
| ⚠ … but v1.4 or newer is needed | The adapter is too old for the app. |
| ⚠ … does not answer like an ELM327 | Something answers there, but it is not a suitable adapter. |
| ⚠ No answer. Check WLAN, address and port | The adapter can not be reached with WLAN. |
| ⚠ No connection. Is the adapter powered and in range? | The adapter can not be reached with Bluetooth or Bluetooth LE. |
| ⚠ Select a device first | No Bluetooth device is chosen. |
| ⚠ Not paired. … | This adapter with Bluetooth LE only talks to a paired device, see [Adapters](adapters.md#bluetooth-le). |

**Scan ECUs** is only in the debug version. It shows which control units the car has, for example if the icon stays yellow. Test the connection first, then switch the key on and scan while the car is parked. With SIMULATION on it scans the simulated car. The scan

1. listens to the frames on the CAN bus,
2. asks the broadcast address `7DF` for an identification. In the car that was checked only the EVC answers to it,
3. asks each known address of the Kangoo II (X61, phase 1 and 2) for its identification,
4. reads once all values that the pages show, and those that are only for the log, from the control units that answered.

| Row | Meaning |
|---|---|
| `79B / 7BB` LBC … | This control unit answered. On the right is its part number, or "refused" if it is there but does not know the request. |
| 7DF | the control units that answered to the broadcast address |
| Frames | how many different frames were received, and whether `1F8` and `42E` are among them. Without both the release version stays yellow. |
| Values | how many of the requests for the pages were answered |
| No answer | not in this car, asleep, or it does not know the request |

The scan only reads. With "Diagnostic data" on, everything is in the files.

## Diagnostic data

| Setting | Meaning | At first |
|---|---|---|
| SIMULATION | Only in the debug version: shows invented values or a recorded drive, without car and adapter. See [Development](development.md#simulation-and-replay). | off |
| Diagnostic data | Writes the traffic with the adapter to files on the device. See [Diagnostic data](diagnostic-data.md). | off, in the debug version on |
| Save or share diagnostic files | Packs these files into one ZIP file. The line shows how many there are, their size and the time of the latest one. | |

## Behaviour and display

| Setting | Meaning | At first |
|---|---|---|
| Run in background | On: the app keeps reading while another app is open or the screen is off, and shows a notification. This needs more battery. While the car sleeps it only looks every few seconds. Off: it disconnects shortly after you leave it. | off |
| Keep screen On | The screen does not switch off while the app is open. | off |
| Simple Regen Needle | The power scale on the page Driving only shows a wide needle, without the coloured band from zero to the needle. This applies to power and regeneration. | off |
| Switch to tablet mode / Switch to phone mode | Changes between one page at a time (phone) and Driving, General and Battery together (tablet). The name depends on the device: phones offer the tablet mode, tablets the phone mode. | off |
| Distance/Speed in miles | Speed, range, odometer and the other distances in mph and miles. The consumption has its own setting, the next one. | off |
| Consumption Units | kWh/100km, kWh/100mi, Wh/km, Wh/mi, MPGe, km/kWh or mi/kWh | kWh/100km |
| Select Day/Night Mode | "Automatic" follows the dark mode of Android, "Day" is always light, "Night" always dark. | Day |
| Vehicle Picture | The car on the page General: Kangoo Transporter or Kangoo Maxi. It does not change any value. | Kangoo Maxi |
| Body Colour | 16 colours for the drawing of the car. Each vehicle keeps its own colour. They are not the original colours of Renault. | Maxi: Light blue, Transporter: White |
| Rear Window Tint | 8 steps from white to black for the rear side windows, only for the Kangoo Maxi. The other windows are always white. | 7 / 8 |

## Cell warnings

The app can warn of a weak cell of the high voltage battery while driving. Everything here is off at first.

| Setting | What it does | At first |
|---|---|---|
| Warn if a cell voltage is low | Warns if the lowest cell falls to the limit of the slider, 3.00 to 3.60 V | off, 3.20 V |
| Warn if the cells differ | Warns if the difference between the highest and the lowest cell reaches the limit of the slider, 50 to 300 mV | off, 120 mV |
| Voice output | Speaks the warning in German or English. "Test voice" speaks an example. Music gets quieter meanwhile | off, German on a German device, else English |

- **The limits are a choice of the app, not of Renault.** They come from one car with a 22 kWh battery:
  - On normal drives in December the lowest cell stayed above 3.3 V and the difference below 110 mV, also at full throttle with a cold battery. There would have been no warning.
  - On a drive down to 0 % on the dashboard the difference was already about 300 mV at 3 %. Close to 0 % the lowest cell fell to 3.0 V. Both warnings would have come. Between 27 % and 3 % nothing was measured.
- The warning comes after three measurements in a row, usually within a few seconds, and only while the car moves. It ends when the voltage is 0.05 V above the limit again, or the difference 20 mV below it.
- The sliders of the debug version go up to 4.00 V and down to 20 mV. Such limits are passed in normal driving, they are only for testing the warning. The release version uses its own nearest limit instead.
- [Where the warning is shown](pages.md#warning-of-the-cells)
- The voice repeats the same warning after two minutes at the earliest. It uses the voice of the device. If there is none for the language, the app plays the notification sound instead.
- With "Run in background" the voice also works while another app is open.
- In the high speed mode the app reads the cells every five seconds if one of the warnings is on, and more often once a limit is passed. This slows the speed down a little.

## Service and inspection dates

All of them are optional, ✕ deletes an entry. They do not change anything in the car, and the service message of the car stays as it is.

| Setting | Meaning | At first |
|---|---|---|
| My service date | the day of the next service | not set |
| or at odometer | the odometer of the next service, as the dashboard shows it. If both are set, the one that comes first counts. | not set |
| Inspection | the month of the next inspection. Only the month of the chosen day counts. The time left counts to the first day of the month, and it is overdue after the last one. | not set |
| Remind me | when the [reminder](pages.md#general) in the app starts: 2, 4 or 8 weeks, or 500, 1000 or 2000 km before. "Never": no reminder, only the red colour when it is overdue. | 4 weeks or 1000 km |
| Also notify while the app is closed | Shows a notification of Android at the start of this time and once more when the date has come, about 9 o'clock. Android may delay it by some hours. The distance only counts up to the last odometer that the app has read. On Android 13 and newer it needs the permission for notifications. | off |

The dates stay on the device. They are not in the diagnostic files.

## Version

The first line shows the version of the app. A tap opens the project page on GitHub in the browser, or the download page if there is a newer version. Then the line is green, and the icon of the settings has an orange mark.

| Setting | Meaning | At first |
|---|---|---|
| Check for new versions at start | Asks GitHub after the start for the released versions, at most once a day. Without internet access nothing happens until a later start. If it is off, the icon gets no mark. | on |
| Check now | Asks at once, also if the setting above is off. | |
| Include alpha and beta versions | On: versions for testers count as new, too. Off: only finished versions. | on if the installed version is an alpha or beta version itself, otherwise off |

The app only reads the public list of the releases. It sends no data about you, the device or the car, but GitHub sees the IP address, as with every web page. The app never downloads or installs a version itself.

The WLAN of an adapter has no internet access. The app then uses the mobile network if it is available.

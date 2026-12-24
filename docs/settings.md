# Settings

The gear at the top opens the settings.

<img src="images/settings.png" alt="Settings of the debug version" width="300">

The picture shows the debug version. The release version has no "SIMULATION".

- **✓** at the top saves all changes, **✕** or the back button of Android drops them.
- The app disconnects from the adapter while the settings are open and connects again afterwards.

## ELM327 connection

| Setting | Meaning | At first |
|---|---|---|
| Bluetooth | The list shows the devices that are paired in the Bluetooth settings of Android. Choose the adapter. On Android 12 and newer the list needs the "Nearby devices" permission. | on |
| WLAN | IP address or name and port of the adapter. They are in its manual. Connect the device to the WLAN of the adapter first. | off, `192.168.0.10`, port `35000` |

**Test connection** tries what is entered at the moment, without saving it:

| Result | Meaning |
|---|---|
| ✓ Connected to …, supported | The adapter works with the app. The line also shows the version of the ELM327 and, if the adapter reports it, the voltage it measures. The test does not ask the car. |
| ⚠ … but v1.4 or newer is needed | The adapter is too old for the app. |
| ⚠ … does not answer like an ELM327 | Something answers there, but it is not a suitable adapter. |
| ⚠ No answer. Check WLAN, address and port | The adapter can not be reached with WLAN. |
| ⚠ No connection. Is the adapter powered and in range? | The adapter can not be reached with Bluetooth. |
| ⚠ Select a device first | No Bluetooth device is chosen. |

## Diagnostic data

| Setting | Meaning | At first |
|---|---|---|
| SIMULATION | Only in the debug version: shows invented values or a recorded drive, without car and adapter. See [Development](development.md#simulation-and-replay). | off |
| Diagnostic data | Writes the traffic with the adapter to files on the device. See [Diagnostic data](diagnostic-data.md). | off, in the debug version on |
| Save or share diagnostic files | Packs these files into one ZIP file. The line shows how many there are, their size and the time of the latest one. | |

## Behaviour and display

| Setting | Meaning | At first |
|---|---|---|
| Run in background | On: the app keeps reading while another app is open or the screen is off, and shows a notification. This needs more battery. Off: it disconnects shortly after you leave it. | off |
| Keep screen On | The screen does not switch off while the app is open. | off |
| Simple Regen Needle | The power scale on the page Driving only shows a wide needle, without the coloured band from zero to the needle. This applies to power and regeneration. | off |
| Switch to tablet mode / Switch to phone mode | Changes between one page at a time (phone) and all three pages together (tablet). The name depends on the device: phones offer the tablet mode, tablets the phone mode. | off |
| Distance/Speed in miles | Speed, range, odometer and the other distances in mph and miles. The consumption has its own setting, the next one. | off |
| Consumption Units | kWh/100km, kWh/100mi, Wh/km, Wh/mi, MPGe, km/kWh or mi/kWh | kWh/100km |
| Select Day/Night Mode | "Automatic" follows the dark mode of Android, "Day" is always light, "Night" always dark. | Day |
| Vehicle Picture | The car on the page General: Kangoo Transporter or Kangoo Maxi. It does not change any value. | Kangoo Maxi |

## Version

The last line shows the version of the app. A tap opens the project page on GitHub in the browser.

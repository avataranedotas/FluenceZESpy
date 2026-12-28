# Troubleshooting

Do not operate the app while driving. Stop first.

## The icon at the top

| Icon | Meaning | What to do |
|---|---|---|
| Red | no connection to the adapter | [Red](#red-no-connection-to-the-adapter) |
| Yellow | the adapter answers, the car does not | [Yellow](#yellow-the-car-does-not-answer) |
| Green | everything answers | nothing |

"Test connection" in the [settings](settings.md#elm327-connection) shows quickly whether the adapter is the problem.

## Red: no connection to the adapter

Tap the red icon to try again. If it stays red:

1. Is the adapter plugged in firmly, and does its light come on?
2. Is another app or another device connected to the adapter? Most adapters accept only one connection.
3. Is the right connection chosen in the settings, Bluetooth, Bluetooth LE or WLAN?
4. Some adapters sleep while the car is off, for example the WiCAN Pro. Switch the key on.
5. Unplug the adapter, wait a few seconds and plug it in again.

With Bluetooth also:

- Is Bluetooth on, and is the adapter paired and chosen in the settings of the app?
- Does the app have the "Nearby devices" permission (Android 12 and newer)?
- Remove the adapter from the Bluetooth settings of Android and pair it again.

With Bluetooth LE also:

- Is Bluetooth on, and does the search in the settings of the app find the adapter?
- Is the location on, and allowed for the app (Android 11 and older)?
- Does the adapter need to be paired? "Test connection" tells it. If it was paired before, remove it from the Bluetooth settings of Android and test again.

With WLAN also:

- Is the device still in the WLAN of the adapter? Android may change to another network on its own.
- Are address and port correct?
- Does the app have the permission for the local network (Android 17 and newer)?

## Yellow: the car does not answer

- Switch the key on, or start charging. When the car sleeps, it sends nothing.
- The debug version has "Scan ECUs" in the [settings](settings.md#elm327-connection). It shows whether anything of the car can be heard at all. It also reads a car that sends neither `1F8` nor `42E`, if its control units answer. See [What happens at the start](usage.md#what-happens-at-the-start).
- Push the adapter in firmly. It can have power without good contact to the data lines.
- The app is made for the Kangoo ZE with the 22 kWh battery. Other cars may not answer. For the 33 kWh battery see [Help with testing](testing.md#33-kwh-battery).

## Messages

| Message | Meaning |
|---|---|
| Please choose remote device in Settings | No Bluetooth adapter is chosen yet, see [Adapters](adapters.md#bluetooth). |
| Please turn on Bluetooth. | Bluetooth is off and was not allowed to be switched on. |
| Bluetooth was turned off! | Switch it on again and tap the red icon. |
| Bluetooth permission needed | Tap "App settings" and allow "Nearby devices". |
| This device does not seem to have bluetooth support. | Use an adapter with WLAN. |
| Trying to connect to remote device, wait... | The adapter did not answer. The app keeps trying as long as it is open. |
| Bluetooth connection lost! | The adapter is out of reach or without power. Tap the red icon. |
| WLAN connection lost, trying again… | The adapter closed the connection or did not answer for 10 seconds. The app connects again on its own. |
| Bluetooth LE connection lost, trying again… | The adapter is out of reach, without power or did not answer for 10 seconds. The app connects again on its own. |
| The adapter needs to be paired. … | Open the settings and tap "Test connection", see [Adapters](adapters.md#bluetooth-le). |
| Trying to reset ELM... | The adapter did not answer the first command. The app tries once more. |
| No response, check ELM327 | The adapter is connected but silent. Unplug it, plug it in again and tap the red icon. |
| ELM327 version 1.4 or newer needed! | The adapter is too old, or it did not name its version. |
| Bad response to command … | The adapter did not accept this command. |
| Incompatible ELM327, only …/9 tests passed. | At least one of the commands the app needs is missing. Try again once. If the message stays, the adapter does not work with this app. |
| Connected to ELM327 | The adapter is ready, the car comes next. |
| Please wait for disconnection... | The app closes the connection, because you opened the settings or closed the app. |

[Settings](settings.md#elm327-connection) explains the results of "Test connection".

## Values are missing or look wrong

- **`-` or "Wait":** there is no value yet. Some values are read only once a minute, others only exist while the key is on or while the car is charging.
- **Old values right after the start:** until the car answers, the app shows the values of the last connection.
- **Values do not change:** the [high speed mode](usage.md#high-speed-mode) is on. It only reads a few values, the others keep their last state.
- **State of charge differs from the dashboard:** the app shows the value of the battery controller. "Dashboard SoC" on the page Battery is the one of the dashboard.
- **Distance on the page Battery differs from the odometer:** it is the battery's own counter, for example after a battery swap.
- **Speed and needle are slow:** use the high speed mode, or an adapter with version 2.0 or newer.
- **Vehicle does not start:** the bottom line on the page Driving names the reason if the car reports one, see [Pages](pages.md#driving).

## The app stops when I leave it

This is normal. Switch on "Run in background" in the [settings](settings.md#behaviour-and-display) if it should keep reading. Some phones stop apps in the background to save battery. In that case exclude the app from this in the battery settings of Android.

## Still not working

Record the traffic with the adapter: switch on "Diagnostic data" in the settings, save, let the app try to connect for a minute and save the files, see [Diagnostic data](diagnostic-data.md). They show where the connection stops. Read there what the files contain before you give them to anyone. [Help with testing](testing.md#report) explains what belongs in a report.

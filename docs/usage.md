# Using Kangoo ZE Spy

Read [Very important](../README.md#very-important) first. Do not operate the app while driving.

## Install

1. Download the APK from the [releases page](https://github.com/TheSmartGerman/KangooZESpy/releases) or [build it](development.md). The [README](../README.md#download) explains the difference between the release and the debug version.
2. Open the APK on the device. Android asks once to allow the installation from this source.
3. Connect the adapter: pair it in the Bluetooth settings of Android, or connect the device to the WLAN of the adapter. An adapter with Bluetooth LE needs neither.
4. In the settings of the app, choose Bluetooth or Bluetooth LE and the adapter, or WLAN with address and port. "Test connection" shows whether it works, and the version of the ELM327. [Adapters step by step](adapters.md) explains it in detail, [Troubleshooting](troubleshooting.md) helps if it does not work.

## Adapters

- v1.4 or newer, tested with v1.5 and v2.3. The app refuses older versions.
- Version 2.0 or newer is faster, because one receive filter then covers all ECUs.
- Bluetooth: tested on short drives. WLAN (TCP): tested on a short drive.
- Bluetooth LE: only tested with a WiCAN Pro, on short drives.
- USB adapters are not supported.
- [Adapters step by step](adapters.md) lists the tested models.
- An adapter that sleeps can not be reached. The WiCAN Pro wakes up when the ignition is switched on.
- Many low-cost adapters can drain the 12 V battery if they stay plugged in, see [Power consumption](adapters.md#power-consumption).

## Pages

- **Driving:** speed, power of the motor, state of charge, range, consumption, eco mode, kickdown, cruise control and speed limiter, and why the car refuses to start, for example because the charging cable is plugged in.
- **General:** the temperatures, the 12 V supply, the charger, the odometer, the last four characters of the vehicle identification number, and the next service and inspection.
- **Battery:** state of charge and state of health, cell voltages with their spread, battery temperatures, the number of charges and the battery's own distance counter, which differs from the odometer after a battery swap.
- **Journal:** the last ten charges, the consumption between them and the last five refused starts, which the car stores itself.
- **Cells:** the voltages of all 96 cells as a chart. It opens with a tap on the battery.

[Pages](pages.md) explains every value, symbol and colour.

Two functions are off or empty at first: [warnings](settings.md#cell-warnings) of a low cell voltage or a large cell difference while driving, also spoken, and [reminders](settings.md#service-and-inspection-dates) of your next service and inspection.

Phones show one page at a time, tablets [three of them](pages.md#tablet-view). There is a day and a night mode, and the units can be changed to miles. [Settings](settings.md) explains every option.

While connecting, the app first shows the values of the last connection. The current ones follow within a few seconds.

## What happens at the start

1. The app connects to the adapter and sets it up. The icon turns yellow.
2. It listens for the frame `1F8` of the motor and, if that does not come, for `42E` of the charger. One of them is enough: the car is awake, and the icon turns green.
3. The first pass reads all values once, except the journal and the identification of the car and of the battery, which hardly ever change. They follow in the second pass. If the car still sleeps when the app connects, the first pass starts as soon as it is awake. Speed and power are refreshed about every second in between, so they do not wait for the rest. After that, each value is read as often as it needs, from several times per second to once in ten minutes.

If neither of the two frames comes, the release and the debug version differ:

| | Release version | Debug version |
|---|---|---|
| Neither `1F8` nor `42E` | keeps listening for them and asks the car nothing | listens for any other traffic. If there is some, it asks EVC, LBC and PEB one after the other until one of them answers |
| Icon | stays yellow | turns green with the first answer, then all values are read as above |
| No traffic at all, for example a sleeping car | stays yellow, asks nothing | the same, so that the app does not wake up the car |
| One of the two frames was there, but is gone | turns yellow, asks nothing until it is back | the same |
| "Diagnostic data" at first | off | on. The app then also reads some values that are only for the log, so the first pass takes a little longer |

This is only in the debug version because it is not checked yet whether a car without these frames still falls asleep while the app is connected.

At the tested car the setup of the adapter took less than 1 second, the state of charge was there after about 4 to 7 seconds and the first pass usually ended after 10 to 17 seconds, with "Diagnostic data" on. This was measured while the journal and the identification were still part of the first pass, without them it should be about 2 seconds shorter (calculated). The time for the connection itself comes on top. Without the two frames it takes about one second more (estimated).

## High speed mode

The lightning icon at the top turns the high speed mode on (red and blue) and off (white). The app then only reads the values that change quickly: speed, motor speed, power, kickdown, pedals and the available energy, while charging also the main values of the battery with the state of charge, and the highest and lowest cell if a [cell warning](settings.md#cell-warnings) is on. This leaves more time for the speed and the power needle.

All other values keep their last state and are not marked as old, for example the temperatures, the cell voltages, eco mode, cruise control and, while driving, the state of charge. The mode needs a connection to the adapter and is off again after each new connection.

## Android versions and permissions

- **Version:** Android 8.0 or newer. Tested on Android 11 and 12, and briefly on Android 17.
- **Nearby devices:** on Android 12 and newer the app asks for the "Nearby devices" permission, which it needs to connect to a Bluetooth adapter. An adapter with WLAN does not need it. If you denied it, you can still allow it in the app settings of Android, there is no need to install the app again.
- **Location:** only on Android 11 and older and only for an adapter with Bluetooth LE. Android does not allow the search for it without the location. The app does not use or store your location.
- **Local network:** on Android 17 and newer an adapter with WLAN also needs the permission for the local network. The app uses this permission only for the adapter.
- **Notifications:** on Android 13 and newer, for "Run in background" and the reminders of your dates.
- **Internet:** the app only asks GitHub for a newer version, at most once a day. You can [switch it off](settings.md#version).

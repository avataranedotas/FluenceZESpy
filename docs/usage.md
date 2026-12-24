# Using Kangoo ZE Spy

Read [Very important](../README.md#very-important) first. Do not operate the app while driving.

## Install

1. Download the APK from the [releases page](https://github.com/TheSmartGerman/KangooZESpy/releases) or [build it](development.md). The [README](../README.md#download) explains the difference between the release and the debug version.
2. Open the APK on the device. Android asks once to allow the installation from this source.
3. Connect the adapter: pair it in the Bluetooth settings of Android, or connect the device to the WLAN of the adapter.
4. In the settings of the app, choose Bluetooth and the adapter, or WLAN with address and port. "Test connection" shows whether it works, and the version of the ELM327. [Adapters step by step](adapters.md) explains it in detail, [Troubleshooting](troubleshooting.md) helps if it does not work.

## Adapters

- v1.4 or newer, tested with v1.5 and v2.3. The app refuses older versions.
- Version 2.0 or newer is faster, because one receive filter then covers all ECUs.
- Bluetooth: tested on short drives. WLAN (TCP): tested at the parked car, not yet on a drive.
- Bluetooth LE and USB adapters are not supported.
- [Adapters step by step](adapters.md) lists the tested models.

## Pages

- **Driving:** speed, power of the motor, state of charge, range, consumption, eco mode, kickdown, cruise control and speed limiter, and why the car refuses to start, for example because the charging cable is plugged in.
- **General:** the temperatures, the 12 V supply, the charger, the odometer and the last four characters of the vehicle identification number.
- **Battery:** state of charge and state of health, cell voltages with their spread, battery temperatures, the number of charges and the battery's own distance counter, which differs from the odometer after a battery swap.
- **Cells:** the voltages of all 96 cells as a chart.

[Pages](pages.md) explains every value, symbol and colour.

Phones show one page at a time, tablets [all three](pages.md#tablet-view). There is a day and a night mode, and the units can be changed to miles. [Settings](settings.md) explains every option.

While connecting, the app first shows the values of the last connection. The current ones follow within a few seconds.

## High speed mode

The lightning icon at the top turns the high speed mode on (red and blue) and off (white). The app then only reads the values that change quickly: speed, motor speed, power, kickdown and the available energy, and while charging also the main values of the battery with the state of charge. This leaves more time for the speed and the power needle.

All other values keep their last state and are not marked as old, for example the temperatures, the cell voltages, eco mode, cruise control and, while driving, the state of charge. The mode needs a connection to the adapter and is off again after each new connection.

## Android versions and permissions

- **Version:** Android 8.0 or newer. Tested on Android 11 and 12, and briefly on Android 17.
- **Nearby devices:** on Android 12 and newer the app asks for the "Nearby devices" permission, which it needs to connect to a Bluetooth adapter. An adapter with WLAN does not need it. If you denied it, you can still allow it in the app settings of Android, there is no need to install the app again.
- **Local network:** on Android 17 and newer an adapter with WLAN also needs the permission for the local network. The app uses the network only for the adapter.

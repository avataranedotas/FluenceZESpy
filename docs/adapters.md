# Adapters step by step

The app needs an ELM327 adapter with Bluetooth, Bluetooth LE or WLAN for the diagnostic socket (OBD2) of the car. If something does not work, see [Troubleshooting](troubleshooting.md).

## Which adapter

| Connection | Works | Notes |
|---|---|---|
| Bluetooth ("classic", serial port) | yes | tested on short drives |
| WLAN (TCP) | yes | tested on a short drive |
| Bluetooth LE | tested with a [WiCAN Pro](https://github.com/meatpiHQ/wican-fw) on short drives | often sold as "for iPhone" |
| USB | no | |

The ELM327 has to be version 1.4 or newer. Version 2.0 or newer is faster. Many cheap adapters report a version that they do not really support, so the number alone is no guarantee.

Tested adapters:

| Adapter | Reports | Speed updated about every |
|---|---|---|
| KONNWEI, Bluetooth | v1.5 | 1.1 s |
| Vgate iCar Pro 2S (vLink), Bluetooth | v2.3 | 0.7 s |
| Low-cost adapter without a brand, WLAN | v1.5 | 1.1 s |
| [WiCAN Pro](https://github.com/meatpiHQ/wican-fw) with firmware v6.0.0p-beta.19, Bluetooth LE | v2.3 | 1.0 s |

The speed was measured on short drives, on a phone and on a tablet, with WLAN only on a phone. A low-cost adapter is enough for the app, but look at its [power consumption](#power-consumption).

## Power consumption

The diagnostic socket has power from the 12 V battery, also while the car is off. Many low-cost adapters never switch off. They can drain the 12 V battery over time, and then the car does not start.

- Unplug the adapter after the drive if you can.
- When you buy one, look for an automatic sleep mode.
- The Vgate iCar Pro 2S has one and can stay plugged in.
- The [WiCAN and WiCAN Pro](https://github.com/meatpiHQ/wican-fw) have a sleep mode with a voltage that you can set. Check in their settings that it is on. A WiCAN Pro that sleeps can not be reached by the app. In the test it woke up when the ignition was switched on. The WiCAN is not tested with this app.

## Bluetooth

1. Plug the adapter into the diagnostic socket and switch the key on.
2. Open the Bluetooth settings of Android and pair the adapter. If Android asks for a PIN, it is in the manual of the adapter, often `1234` or `0000`.
3. If the adapter appears with two names, one for Android and one for iPhones, take the one for Android.
4. Open the app and allow "Nearby devices" if Android asks for it (Android 12 and newer).
5. Tap the gear, choose "Bluetooth" and then the adapter in the list. The list only shows paired devices.
6. Tap "Test connection". A green line with ✓ means that the adapter works with the app.
7. Tap ✓ at the top to save. The app connects, and the icon at the top turns yellow and then green.

## Bluetooth LE

Many adapters that are sold for iPhones only have Bluetooth LE. Some have both, then "Bluetooth" is the tested way.

1. Plug the adapter into the diagnostic socket and switch the key on. Do not pair it in the settings of Android.
2. Open the app, tap the gear and choose "Bluetooth LE".
3. Allow what the app asks for: "Nearby devices" on Android 12 and newer. Android 11 and older only find such adapters if the location is allowed and switched on. The app does not use or store your location.
4. Tap the line "No adapter chosen" and then your adapter in the list. An adapter that is connected to another app or device is usually not found.
5. Tap "Test connection". If Android asks for a number, it is in the manual or the settings of the adapter. A green line with ✓ means that the adapter works with the app.
6. Tap ✓ at the top to save. The app connects, and the icon at the top turns yellow and then green.

The app knows the services of common adapters and tries others by their properties.

**WiCAN Pro:** according to the [WiCAN project](https://github.com/meatpiHQ/wican-fw), Bluetooth is off at first and has to be switched on in its settings. Newer firmware also wants a number of your own there, and pairs a new device only for a few minutes after you allowed it. After several wrong numbers it makes you wait. While Bluetooth LE is connected, its WLAN pauses. Pairing, "Test connection", the ECU scan and reading were tested with the app and firmware v6.0.0p-beta.19, reading also on short drives.

## WLAN

1. Plug the adapter into the diagnostic socket and switch the key on.
2. Open the WLAN settings of Android and connect to the network of the adapter. Its name and password are in the manual of the adapter.
3. If Android says that this network has no internet access, stay connected anyway. The app uses the WLAN for the adapter even if Android prefers the mobile network for everything else.
4. Open the app, tap the gear and choose "WLAN". On Android 17 and newer, allow the access to the local network.
5. Enter address and port from the manual of the adapter. The app suggests `192.168.0.10` and `35000`, which many adapters use.
6. Tap "Test connection". A green line with ✓ means that the adapter works with the app.
7. Tap ✓ at the top to save. The app connects, and the icon at the top turns yellow and then green.

An adapter that joins another network, for example the hotspot of the phone, also works if you enter the address it has there.

## Good to know

- Most adapters accept only one connection. Close other apps that use the adapter, also on other devices.
- "Test connection" only checks the adapter. Whether the car answers is shown by the [icon](troubleshooting.md#the-icon-at-the-top) on the main page.
- The adapter draws power from the 12 V battery, see [Power consumption](#power-consumption).
- The app only reads from the car.

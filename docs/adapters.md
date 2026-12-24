# Adapters step by step

The app needs an ELM327 adapter with Bluetooth or WLAN for the diagnostic socket (OBD2) of the car. If something does not work, see [Troubleshooting](troubleshooting.md).

## Which adapter

| Connection | Works | Notes |
|---|---|---|
| Bluetooth ("classic", serial port) | yes | tested on short drives |
| WLAN (TCP) | yes | tested at the parked car, not yet on a drive |
| Bluetooth LE only | no | often sold as "for iPhone" |
| USB | no | |

The ELM327 has to be version 1.4 or newer. Version 2.0 or newer is faster. Many cheap adapters report a version that they do not really support, so the number alone is no guarantee.

Tested adapters:

| Adapter | Reports | Speed updated about every |
|---|---|---|
| KONNWEI, Bluetooth | v1.5 | 1.1 s |
| Vgate iCar Pro 2S (vLink), Bluetooth | v2.3 | 0.7 s |

The speed was measured on one drive with each adapter, on a phone and on a tablet.

## Bluetooth

1. Plug the adapter into the diagnostic socket and switch the key on.
2. Open the Bluetooth settings of Android and pair the adapter. If Android asks for a PIN, it is in the manual of the adapter, often `1234` or `0000`.
3. If the adapter appears with two names, one for Android and one for iPhones, take the one for Android.
4. Open the app and allow "Nearby devices" if Android asks for it (Android 12 and newer).
5. Tap the gear, choose "Bluetooth" and then the adapter in the list. The list only shows paired devices.
6. Tap "Test connection". A green line with ✓ means that the adapter works with the app.
7. Tap ✓ at the top to save. The app connects, and the icon at the top turns yellow and then green.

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
- The adapter draws power from the 12 V battery. Unplug it if the car is parked for a longer time.
- The app only reads from the car.

# Kangoo ZE Spy

Android app that shows data of a Renault Kangoo ZE via an ELM327 adapter with Bluetooth, Bluetooth LE or WLAN: battery values, the voltages of all 96 cells, values for charging and driving, and a journal of the last charges.

It is a fork of [FluenceZESpy](https://github.com/avataranedotas/FluenceZESpy) by [@avataranedotas](https://github.com/avataranedotas), who wrote the original app for the Renault Fluence ZE. Many thanks for publishing the source code.

- **Status:** tested on short drives with one car. Only some of the signals are confirmed at the car, so values can be wrong or missing. Do not operate the app while driving, and read [Very important](#very-important) first.
- **Supported car:** Renault Kangoo ZE (X61) with the 22 kWh battery. It was tested with a car from before the facelift of 2013 (phase 1). Cars after the facelift (phase 2) are [not checked yet](docs/testing.md#phase-1-or-phase-2). The 33 kWh battery is not supported yet. It can be added if there is interest and someone with such a car [helps with testing](docs/testing.md#33-kwh-battery). [Model variants](docs/variants.md) shows how to recognize them.
- **Read-only:** the app only listens to broadcast frames and sends read requests. It changes nothing in the car and clears no fault codes.
- **Adapter:** ELM327 v1.4 or newer with Bluetooth classic, Bluetooth LE or WLAN. Bluetooth LE was only tested with a WiCAN Pro, on short drives. USB is not supported.
- **Android:** 8.0 or newer, phone or tablet.

<p>
<img src="docs/images/driving.png" alt="Page Driving" width="30%">
<img src="docs/images/general.png" alt="Page General" width="30%">
<img src="docs/images/battery.png" alt="Page Battery" width="30%">
</p>

The pictures show simulated values. [Pages](docs/pages.md) explains them.

## Download

The APKs are on the [releases page](https://github.com/TheSmartGerman/KangooZESpy/releases). So far there are only alpha versions for testers. You can also [build the app](docs/development.md) yourself. There are two versions, **most people need the release version**:

| | Release | Debug |
|---|---|---|
| Name on the device | Kangoo ZE Spy | Kangoo ZE Spy Debug |
| File | `KangooZESpy-<version>.apk` | `KangooZESpy-<version>-debug.apk` |
| Meant for | normal use | development and tests without a car |
| Simulation and replay of recorded drives | no | yes |
| Shows where a tapped value comes from | no | yes |
| Reads a car that sends neither `1F8` nor `42E`, see [the start](docs/usage.md#what-happens-at-the-start) | no | yes |
| "Diagnostic data" at first | off | on |
| Settings and values in Android backups | yes | no |
| Can be debugged with adb | no | yes |
| Size | about 7 MB | about 10 MB |

Only one of them can be installed at a time. Install one over the other to change: the settings, the values and the diagnostic files are kept. Do not uninstall the app before, that deletes them. This only works if both have the same signature and the new one is not older.

[docs/usage.md](docs/usage.md#install) explains the installation. `Fluence_ZE_Spy_1.0.8.apk` in this repository is the original app for the Fluence, not this one.

## Documentation

- [Usage](docs/usage.md): installation, adapters, pages, high speed mode, permissions
- [Model variants](docs/variants.md): phase 1 and 2, 22 and 33 kWh, Transporter and Maxi, and how to recognize them
- [Adapters](docs/adapters.md): set up Bluetooth, Bluetooth LE or WLAN step by step, tested adapters
- [Pages](docs/pages.md): every value, symbol and colour explained
- [Settings](docs/settings.md): every setting explained
- [Troubleshooting](docs/troubleshooting.md): what the icon and the messages mean, what to do without a connection
- [Diagnostic data](docs/diagnostic-data.md): record the traffic with the adapter and share the files
- [Help with testing](docs/testing.md): what to check at the car, how to report it, 33 kWh battery
- [Development](docs/development.md): build, simulation and replay, pictures
- [CLAUDE.md](CLAUDE.md): rules and structure of the code for contributors, also read by Claude Code
- [Signals](docs/signals-kangoo.md): all requests and frames, their scaling, sources and open points

## Planned

Nothing of this has been started, and there is no date for it.

- Status of the doors and the lights, so far they are only in the diagnostic data
- Colour of the state of health icon by the ageing of the battery
- The 33 kWh battery, if testers are found
- Adapters with USB, with the lowest priority

## Credits

- [FluenceZESpy](https://github.com/avataranedotas/FluenceZESpy) by [@avataranedotas](https://github.com/avataranedotas): the original app, its code is the base of this one.
- [CanZE](https://github.com/fesch/CanZE): its definitions for the ZOE were used to compare the broadcast frames.
- [OVMS](https://github.com/openvehicles/Open-Vehicle-Monitoring-System-3) (Open Vehicle Monitoring System): its module for the ZOE and the Kangoo is the reference for planned signals, such as the status of the doors.

Many thanks to the authors of these projects.

## License

The app is released under the MIT License, see [LICENSE](LICENSE). The code and graphics of the original app, [FluenceZESpy](https://github.com/avataranedotas/FluenceZESpy), are used with the permission of their author, Alexandre Moleiro. The copyright notice of the original app is kept in the LICENSE file.

The changes in this fork are under the same license. The [disclaimer](#formal-disclaimer) below applies as well.

The libraries in the app are under the Apache License 2.0, see [third_party_licenses.txt](app/src/main/assets/third_party_licenses.txt). The file is also part of the APK and has the MIT License of the app as well.

## VERY IMPORTANT

Before you download and use this software consider the following: you are interfering with your car and doing that with hardware and software beyond your control created by interested amateurs in this field.
Any car is a possibly lethal piece of machinery and you might hurt or kill yourself or others using it, or even paying attention to the displays instead of watching the road.
Be extremely prudent!

By even downloading this software, or the source code provided on github, you agree to have completely understand this.

## Formal disclaimer

KANGOO ZE SPY (“THE SOFTWARE”) IS PROVIDED AS IS. USE THE SOFTWARE AT YOUR OWN RISK. THE AUTHORS MAKE NO WARRANTIES AS TO PERFORMANCE OR FITNESS FOR A PARTICULAR PURPOSE, OR ANY OTHER WARRANTIES WHETHER EXPRESSED OR IMPLIED. NO ORAL OR WRITTEN COMMUNICATION FROM OR INFORMATION PROVIDED BY THE AUTHORS SHALL CREATE A WARRANTY. UNDER NO CIRCUMSTANCES SHALL THE AUTHORS BE LIABLE FOR DIRECT, INDIRECT, SPECIAL, INCIDENTAL, OR CONSEQUENTIAL DAMAGES RESULTING FROM THE USE, MISUSE, OR INABILITY TO USE THE SOFTWARE, EVEN IF THE AUTHOR HAS BEEN ADVISED OF THE POSSIBILITY OF SUCH DAMAGES. THESE EXCLUSIONS AND LIMITATIONS MAY NOT APPLY IN ALL JURISDICTIONS. YOU MAY HAVE ADDITIONAL RIGHTS AND SOME OF THESE LIMITATIONS MAY NOT APPLY TO YOU. THIS SOFTWARE IS ONLY INTENDED FOR SCIENTIFIC USAGE.

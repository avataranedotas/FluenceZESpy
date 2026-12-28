# Help with testing

So far the app was only tested with very few cars, so every report from another Kangoo ZE helps, also "everything works". Read [Very important](../README.md#very-important) first.

## Safety

- Do not operate the app while driving. Start it before the drive and read the recording afterwards, or let a passenger watch it.
- The app only reads. Do not try commands of other apps or tools for a test.

## What you need

- A Renault Kangoo ZE (X61), [phase 1 or phase 2](#phase-1-or-phase-2). With the 33 kWh battery read [the section below](#33-kwh-battery) first.
- An ELM327 adapter v1.4 or newer with Bluetooth classic, Bluetooth LE or WLAN, see [Adapters](adapters.md)
- A phone or tablet with Android 8.0 or newer
- The release version is enough, see [Download](../README.md#download).

## A test in five steps

1. Switch on "Diagnostic data" in the [settings](settings.md#diagnostic-data) and save. In the release version it is off at first.
2. Switch the key on and wait until the icon at the top is green. Stay connected for at least two minutes, because some values are read only once a minute.
3. Look at all pages. Note the time, what the app shows and what the car shows, or take a photo of both.
4. If you like, take a short drive or connect the charging cable, with the app open.
5. Stop, then save the files with "Save or share diagnostic files" and "Latest day".

If the icon stays yellow, use the debug version: switch the key on while parked, and with "Diagnostic data" on tap "Test connection" and then "Scan ECUs" in the [settings](settings.md#elm327-connection). A picture of the result and the files help to find the reason.

## What to compare

| In the app | Compare with |
|---|---|
| Odometer, range, Dashboard SoC, average consumption | dashboard of the car |
| Speed | speedometer, which may show a little more |
| Outside temperature | display of the car |
| Time until full, while charging | display of the car, if it shows it |
| Cells | 96 bars, all with similar voltages while the car is parked |

These points are still open, so they help most:

- Page General: do "Service (car)" and the months fit to the page about the next service in the trip computer of the car?
- Journal: does a new charge appear after its end, with the right state of charge?
- Battery Swaps: a car with a replaced battery
- An adapter with WLAN on a longer drive
- Any adapter with Bluetooth LE other than the WiCAN Pro
- Android 17: layout, permission for the local network, "Run in background"
- Adapters that are not in the [list](adapters.md#which-adapter)

## Report

Open an [issue](https://github.com/TheSmartGerman/KangooZESpy/issues), in English or German, with:

- Version of the app (at the end of the settings), release or debug
- Device and Android version
- Model of the adapter, Bluetooth, Bluetooth LE or WLAN, and the version that "Test connection" shows
- Car: model year, [phase 1 or phase 2](#phase-1-or-phase-2), Transporter or Maxi, size of the battery, and whether the battery was replaced
- What you did, what you expected and what the app showed, with the time

**Issues are public.** The form also asks for the diagnostic files. They help most, but attach them only if you want to publish them, otherwise write that you have some. They contain for example the odometer and the times of your drives, see [What is in the files](diagnostic-data.md#what-is-in-the-files). Hide the vehicle identification number and the number plate in pictures. The page General shows the last four characters of the number.

## Phase 1 or phase 2

So far the app was only tested with a car from before the facelift of spring 2013 (phase 1). Reports from phase 2 cars are very welcome. [Model variants](variants.md#phase-1-or-phase-2) shows how to tell them apart: the position of the charging socket is the best sign.

## 33 kWh battery

**The app does not support this battery yet.** Its battery controller arranges some answers differently. The app does not recognize the battery, so on the page Battery values can be missing, or look plausible and still be wrong. Do not rely on them.

Testers with such a car are welcome. This is how it could work:

1. Open an issue and name the model year and the adapter.
2. Record "Diagnostic data" with the key on while parked, for about five minutes, and once while charging. The recording holds the raw answers of the car, even where the app shows nothing.
3. Note at the same time what the dashboard shows: state of charge, range and odometer. Known values are needed to find them in the answers.
4. The recording only has answers to the requests that the app knows. Probably a test version with more read requests is needed after that, and then a second recording.

[Signals](signals-kangoo.md#33-kwh-battery-not-supported-yet) lists what is known so far. None of it was checked at a car.

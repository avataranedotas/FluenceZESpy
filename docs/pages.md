# The pages

What the values, symbols and colours mean. [signals-kangoo.md](signals-kangoo.md) lists where each value comes from.

- `-` or "Wait" means that there is no value (yet).
- Most values that cannot be right are left out instead of shown.
- The pictures show the simulation of the debug version, not a real car.
- "Calculated" means that the app works the value out itself. All others come from the car.

## Symbols at the top

| Symbol | Meaning |
|---|---|
| Red | not connected to the adapter. A tap tries again. |
| Yellow | the adapter answers, but the car does not. See [Troubleshooting](troubleshooting.md). |
| Green | the car answers as well |
| Lightning | [high speed mode](usage.md#high-speed-mode), red and blue is on, white is off. |
| Gear | [settings](settings.md) |
| Door | closes the app |

## Tablet view

Tablets show Driving, General and Battery at the same time, side by side or, in portrait, below each other. The values and symbols are the same as on the single pages. The cells still open with a tap on the battery. The [settings](settings.md#behaviour-and-display) can switch between the phone and the tablet view.

<img src="images/tablet-landscape.png" alt="Tablet in landscape while driving with eco mode, kickdown and cruise control" width="800">

<img src="images/tablet-portrait.png" alt="Tablet in portrait while charging" width="450">

## Driving

<img src="images/driving.png" alt="Page Driving with eco mode, kickdown and cruise control" width="300">
<img src="images/driving-night.png" alt="Page Driving in night mode" width="300">

**Dashboard**

| Value | Meaning |
|---|---|
| Needle, kW | power of the motor, orange while driving, green during regeneration. While the car is charging it is the power into the battery. Calculated. The scale is even for driving, for regeneration it gets coarser above 5 kW. |
| Orange area | from 44 kW, high power |
| Two marks | highest power (blue) and highest regeneration (green, in night mode yellow) since the key was switched on. Calculated. |
| Large number | speed |
| ECO, KICK | eco mode is selected, the accelerator pedal is pressed beyond its resistance (kickdown) |
| Top left | outside temperature |
| Top right | battery temperature, orange from 28 °C, red from 35 °C |
| Bar | state of charge as the battery controller reports it. It differs from the dashboard of the car, see [Battery](#battery). |
| Next to the bar | range from the car, unknown below 10 km. A tap changes to the available energy in kWh, shown in blue. |
| Below the bar | cruise control or speed limiter with the set speed: green while active, grey in standby, red after a failure |

**Other values**

| Value | Meaning |
|---|---|
| Battery symbols with arrow | current and power of the high voltage battery and of the 12 V network. The arrow points to the battery while it is charged and gets longer with more power. A dot means that no current flows. |
| Consumption | the average that the car shows |
| Instant, rpm | power as a number, and the speed of the motor |
| Average Speed | since the key was switched on, including stops. Calculated, therefore "≈". |
| Trip, kWh / km | energy and distance since the trip was reset in the car. The date is when the app saw the reset, otherwise `??/??/????`. |
| Bottom line | "Key on", "Ready to drive" or "Charging", and why the car refuses to start: charging cable plugged in, steering lock, selector lever not in N or not in P, battery locked, motor |

## General

<img src="images/general.png" alt="Page General while charging" width="300">

| Value | Meaning |
|---|---|
| Range | of the car |
| Odometer | the counter of the vehicle controller. It can differ from the dashboard, at one car it was 42 km higher. |
| VIN | the last four characters of the vehicle identification number. A tap shows all of it, so be careful with screenshots. |
| Isol. | insulation resistance of the high voltage network |
| DC/DC | the converter that supplies the 12 V network: current, power (calculated) and load. The power is orange from 1000 W, red from 1500 W. |
| External, water temp | outside, and the water of the heater |
| HV battery temp | orange from 28 °C, red from 35 °C |
| DCDC converter, inverter temp | orange from 50 °C, red from 60 °C |
| Stator temp | of the motor, orange from 70 °C, red from 90 °C |
| 12 V battery | voltage, orange up to 11.7 V, red up to 10.5 V |
| HV loads | power for everything but the motor. Calculated from the heater and the converter with 10 % losses. |
| Motor, Heater | their power |
| At the car | only while charging: hours and minutes until full. The current is what the charging station allows. |

The colours are limits of the app, not warnings of the car.

## Battery

<img src="images/battery.png" alt="Page Battery while charging" width="300">

| Value | Meaning |
|---|---|
| SOC | state of charge as the battery controller reports it |
| Dashboard SoC | what the dashboard of the car shows |
| kWh left | available energy |
| kWh total | estimated energy of a full battery. Calculated from the available energy and the state of charge, or from the capacity up to 25 % ("≈"). |
| First-aid kit | state of health, orange below 72 %, red below 70 % |
| Ah | present capacity |
| km | distance of this battery. It differs from the odometer after a battery swap. |
| Voltage | sum of all cells |
| Max., Avg., Min., Dif. | highest, average and lowest cell voltage, and the difference between the highest and the lowest |
| Plug, A, Max | while charging: what the charging station allows, and the highest power in kW that the battery accepts |
| Arrow | points into the battery while it is charged, with current and power |
| Thermometer | battery temperature: blue below 15 °C, green from 15 °C, yellow from 26 °C, orange from 28 °C, red from 35 °C |

A tap on the battery ("Tap Info") opens the [cells](#cells).

**The list**

| Value | Meaning |
|---|---|
| Temperatures | the four sensors and the lowest temperature |
| Max Input Power, Max Output Power | what the battery can take and give at the moment |
| Battery Life | energy over the life of the battery |
| Average since new | consumption since the car was new. Calculated, and too low as soon as the counter in the car has stopped at 9,999 kWh. |
| IR | internal resistance |
| Ah Degradation, IR Degradation, KCAPL | coefficients that the battery controller uses for the ageing |
| Slow, quick, full, partial charges | counters of the battery controller |
| Battery Swaps | counter of the car |
| LBC, SW, Ed, Cal | part number and software of the battery controller |
| Capacity Meter | the 12 bars of the capacity, calculated by the app |
| Alarms | insulation failure or battery failure, only visible if there is one |

## Cells

<img src="images/cells.png" alt="Voltages of the 96 cells, cell 23 is low" width="700">

Every bar is the voltage of one of the 96 cells. The scale adapts to the highest and the lowest cell.

| Colour | Meaning |
|---|---|
| Blue | normal |
| Green | the battery controller is balancing the cell (shunt active) |
| Red | low: 30 mV or more below the average of all cells, or below 3.0 V. These limits are a choice of the app. |

The line "Low cells" names the numbers of the red ones. Under load the voltages differ more, so compare them while the car is parked. The app reads the bars only once a minute, but the values above them more often, so the two can differ.

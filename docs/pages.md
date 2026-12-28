# The pages

What the values, symbols and colours mean. [signals-kangoo.md](signals-kangoo.md) lists where each value comes from.

- `-` or "Wait" means that there is no value (yet).
- Most values that cannot be right are left out instead of shown.
- The pictures show the simulation of the debug version, not a real car. The service and inspection dates in them are examples.
- "Calculated" means that the app works the value out itself. All others come from the car.

## Symbols at the top

| Symbol | Meaning |
|---|---|
| Red | not connected to the adapter. A tap tries again. |
| Yellow | the adapter answers, but the car does not. See [Troubleshooting](troubleshooting.md). |
| Green | the car answers as well |
| Page | [journal](#journal), only in the tablet view |
| Lightning | [high speed mode](usage.md#high-speed-mode), red and blue is on, white is off. |
| Gear | [settings](settings.md) |
| Door | closes the app |

## Warning of the cells

If the [cell warnings](settings.md#cell-warnings) are on, a red line above the page shows a low cell voltage or a large difference between the cells, with the worst value since the warning has started and the limit. It stays until the value has recovered, but at least ten seconds. The cross hides it until the next warning. On the page Battery the lowest cell or the difference is red meanwhile.

<img src="images/cell-warning.png" alt="Red line with a warning of the cell difference above the page Driving" width="300">

## Tablet view

Tablets show Driving, General and Battery at the same time, side by side or, in portrait, below each other. The values and symbols are the same as on the single pages. The cells still open with a tap on the battery. The page symbol at the top opens the [journal](#journal). The [settings](settings.md#behaviour-and-display) can switch between the phone and the tablet view.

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
| Bar with BRAKE, COAST and ACCEL | BRAKE is red while the brake pedal is pressed. The car does not tell how far. COAST is blue while the car rolls with nearly no motor power, neither driving nor regenerating. This is usually with a light touch of the accelerator, as the car regenerates without a pedal. ACCEL is the position of the accelerator pedal, 100 % = pressed to the end. |
| Below the bars | cruise control or speed limiter with the set speed: green while active, grey in standby, red after a failure |

**Other values**

| Value | Meaning |
|---|---|
| Battery symbols with arrow | current and power of the high voltage battery and of the 12 V network. The arrow points to the battery while it is charged and gets longer with more power. A dot means that no current flows. |
| Consumption | average of the car since the trip was reset, see [below](#trip-and-its-date). Unknown for a short time after a reset. |
| Instant, rpm | power as a number, and the speed of the motor |
| Average Speed | since the key was switched on, including stops. Calculated, therefore "≈". |
| Trip, kWh / km | energy and distance since the trip was reset in the car. The [date](#trip-and-its-date) is the day of the reset. |
| Bottom line | "Key on", "Ready to drive" or "Charging", and why the car refuses to start: charging cable plugged in, steering lock, selector lever not in N or not in P, battery locked, motor. A tap opens the refused starts in the [journal](#journal). |

### Trip and its date

Energy, distance and average consumption all count from the last reset of the trip in the car. The app cannot reset it, it only reads.

- `??/??/????` means that the app does not know the day of the reset, because the car does not provide it. This is normal after the installation.
- To get the date, reset the trip in the car while the app is connected and the key is on. The question marks change to the current date. It also works if the app connects within the first 750 m after the reset.
- The app keeps the date until the next reset. If it misses that one and connects later, the question marks come back.
- After a long trip the average consumption hardly changes. After a reset it moves quickly at first.

## General

<img src="images/general.png" alt="Page General while charging" width="300">

| Value | Meaning |
|---|---|
| Range, odometer | as the dashboard shows them |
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
| Service (car) | distance and months until the next service, as the instrument cluster reports them. The car asks for the service when the first of the two is reached. It has no colour, because it is not confirmed yet whether 0 months means "due" or "not known". |
| My service date, Inspection | only if you have entered them in the [settings](settings.md#service-and-inspection-dates). Orange with the time left when the reminder starts, red when the date or the odometer is passed. |

The colours are limits of the app, not warnings of the car.

**Reminder:** if one of your dates is near, a line below the pages tells it. It comes once a day, only while the car stands, and stays until you tap OK. The colour on the page General remains.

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
| JV | "judgement voltage", only shown while the highest cell is below 3.71 V, so with a rather empty battery. The app calculates it: Avg. − 1.5 × (Max. − Avg.). A lowest cell below it is clearly weaker than the others. Only useful at a steady load: the average comes from another request than the highest and lowest cell, and does not fit to them while the power changes. |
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
| Battery Swaps | counter of the car minus 1, as it includes the first battery. Not checked at a car with a swapped battery. |
| LBC, SW, Ed, Cal | part number and software of the battery controller |
| Capacity Meter | the 12 bars of the capacity, calculated by the app |
| Alarms | insulation failure or battery failure, only visible if there is one |

## Journal

<img src="images/journal.png" alt="Page Journal with the last charges, the consumption and the refused starts" width="300">

The car keeps these lists itself, also while the app is not connected. The app reads them after connecting and then every ten minutes, the refused starts every minute. In the high speed mode it does not read them. The newest entry is at the top. The car stores no date.

**Last 10 charges**

| Value | Meaning |
|---|---|
| km | odometer at the charge. The vehicle controller stores its own counter, which can differ from the dashboard, at one car by 42 km. The app subtracts the present difference, so the value can be wrong by 1 km. Before the app has read both counters once, it is the one of the vehicle controller. |
| Type | slow, quick, or swap of the battery |
| h:min | duration |
| SoC | state of charge at the end. This is what the values of one car suggest, the source does not say it. |
| Bat. | battery temperature |
| End | Normal, Unplugged, Power cut or Failure, the last two in red. "Normal" does not mean that the battery was full. |

**Consumption between charges**

Each line is about everything that was driven between a charge and the one before, not about a single trip.

| Value | Meaning |
|---|---|
| up to km, km | odometer at the end as in the first table, and the distance |
| Battery | energy from the high voltage battery in kWh |
| Motor, Heat, 12 V | energy for the inverter, the heating and the DC/DC converter. Together they can be more than the energy from the battery. The reason is not known, it may be the regeneration. |
| /100km | average consumption in the [selected unit](settings.md#behaviour-and-display), from 5 km |

All of them are calculated from counters in the car. The counters start again when the trip is reset, then the energies of this line are `-`. After a reset shortly after a charge the app may not notice it, and the energies are too low.

**Last 5 refused starts**

The reasons are the same as in the bottom line of [Driving](#driving). The car stores neither date nor odometer for them.

## Cells

<img src="images/cells.png" alt="Voltages of the 96 cells, cell 23 is low" width="700">

Every bar is the voltage of one of the 96 cells. The scale adapts to the highest and the lowest cell.

| Colour | Meaning |
|---|---|
| Blue | normal |
| Green | the battery controller is balancing the cell (shunt active) |
| Red | low: 30 mV or more below the average of all cells, or below 3.0 V. These limits are a choice of the app. |

The line "Low cells" names the numbers of the red ones. Under load the voltages differ more, so compare them while the car is parked. The app reads the bars only once a minute, but the values above them more often, so the two can differ.

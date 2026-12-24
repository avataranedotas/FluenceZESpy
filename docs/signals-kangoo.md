# Kangoo ZE signals

Signals the app reads from a Renault Kangoo ZE (X61) with the 22 kWh AESC battery.
They were checked with a phase 1 car, phase 2 is not checked.
The app is read-only: it listens to broadcast frames and sends only the read services
`21` (ReadDataByLocalIdentifier) and `22` (ReadDataByIdentifier). It opens no diagnostic session,
requests no security access and writes nothing.

## Sources

| Mark | Source | Used for |
|---|---|---|
| X | Other sources | names, position, scaling (preferred) |
| F | Fluence ZE Spy 1.0.8 (this code base) | broadcast frames |
| Z | [CanZE](https://github.com/fesch/CanZE), ZOE definitions | broadcast frames, for comparison (other car) |
| O | [OVMS](https://github.com/openvehicles/Open-Vehicle-Monitoring-System-3), module for the ZOE and the Kangoo | planned signals only, for example the doors in frame `60D` |

The requests and frames were checked with a logged
drive at a car on 2026-12-23, except for those marked "not checked" and the points below.

## Conventions

- "Byte" counts the bytes of the reassembled UDS response from 1. Byte 1 is the response service
  (`61` or `62`), so data starts at byte 3 (service 21) or byte 4 (service 22).
- "Bit" counts from the most significant bit of the byte (0 = MSB, 7 = LSB).
- Values are big-endian and unsigned unless marked "signed".
- "Min" is the minimum response length in bytes. "Index" is the position in
  `MainActivity.valoresmemorizados`; the poll task publishes it with 100 added.
- A response counts only if its service and identifier match the request. Negative responses
  (`7F ..`) must never be decoded as values.

## ECUs

| ECU | Request id | Response id | Role |
|---|---|---|---|
| LBC | 79B | 7BB | battery controller |
| EVC | 7E4 | 7EC | vehicle controller |
| PEB | 75A | 77E | inverter and DC/DC converter |

## LBC (battery)

| Request | Min | Signal | Byte | Bits | Scaling | Unit | Index | Sources |
|---|---|---|---|---|---|---|---|---|
| 2101 | 53 | Electric current of battery | 9 | 32 signed | /1000 | A | 13 (sign inverted) | X F |
| | | Input possible power (after restriction) | 25 | 16 | /100 | kW | 10 | X F |
| | | Output possible power (after restriction) | 27 | 16 | /100 | kW | 11 | X F |
| | | Sum of all cell voltages | 29 | 16 | /100 | V | 12 | X F |
| | | 12 V battery voltage | 31 | 16 | /1000 | V | 14 | X F |
| | | Internal resistance | 35 | 16 | 1 | mOhm | 23 | X F |
| | | SOC | 39 | 32 signed | /10000 | % | 15 | X F |
| | | Present full capacity | 43 | 32 signed | /10000 | Ah | 16 | X F |
| | | Acceptable max charge power | 49 | 16 | /10 | kW | 25 | X F |
| 2103 | 35 | Estimated heat of over-current detection | 7 | 16 signed | /10 | degC | 40 | X F |
| | | Maximum cell voltage | 13 | 16 | /1000 | V | 36 | X F |
| | | Minimum cell voltage | 15 | 16 | /1000 | V | 37 | X F |
| 2104 | 16 | Battery temperature 1 | 5 | 8 signed | 1 | degC | 1 | X F |
| | | Battery temperature 2 | 8 | 8 signed | 1 | degC | 2 | X F |
| | | Battery temperature 3 | 11 | 8 signed | 1 | degC | 3 | X F |
| | | Battery temperature 4 | 14 | 8 signed | 1 | degC | 4 | X F |
| | | Minimum battery temperature | 15 | 8 signed | 1 | degC | 17 | X F |
| 2107 | 26 | Bypass switch 0..23 status, 4 cells each | 3..26 | 4..7 | 1 = active | - | cell shunts | X F |
| 2141 | 126 | Cell voltage 0..61 | 3 + 2n | 16 | /1000 | V | cell voltages | X F |
| 2142 | 74 | Cell voltage 62..95 | 3 + 2(n-62) | 16 | /1000 | V | cell voltages | X F |
| 2161 | 24 | Degradation internal resistance coefficient | 3 | 16 | /100 | % | 92 | X F |
| | | Degradation capacity coefficient | 5 | 16 | /100 | % | 91 | X F |
| | | Battery state of health | 11 | 8 | *0.5 | % | 18 | X F |
| | | Battery mileage | 12 | 32 signed | 1 | km | 129 | X F |
| | | Energy since beginning of battery life | 16 | 32 signed | 1 | kWh | 20 | X F |
| | | Degradation coefficient for meter | 20 | 16 | /100 | % | 116 | X F |
| | | KCAPL to be updated | 22 | 16 | /100 | % | 117 | X F |
| | | KCAPM / KCAPL initial value set done flags | 24 | 0 / 1 | 1 = done | - | 131 | X |
| 2166 | 10 | Quick charge counter | 3 | 16 | 1 | - | 26 | X F |
| | | Normal charge counter | 5 | 16 | 1 | - | 29 | X F |
| | | Full charge counter | 7 | 16 | 1 | - | 30 | X F |
| | | Partial charge counter | 9 | 16 | 1 | - | 39 | X F |
| 2180 | 26 | Part number, lower part | 3 | 5 chars | ASCII | - | 107, 108 | X F |
| | | Diagnostic identification code | 8 | 8 | 1 | - | 109 | X F |
| | | Supplier number | 9 | 3 chars | ASCII | - | 110 | X F |
| | | Hardware number, lower part | 12 | 5 chars | ASCII | - | 111, 112 | X F |
| | | Software number | 17 | 16 | 1 | - | 113 | X F |
| | | Edition number | 19 | 16 | 1 | - | 114 | X F |
| | | Calibration number | 21 | 16 | 1 | - | 115 | X F |

## EVC (vehicle)

| Request | Min | Signal | Byte | Bits | Scaling | Unit | Index | Sources |
|---|---|---|---|---|---|---|---|---|
| 22200E | 4 | Key state | 4 | bit 7 | 1 = key on | - | 125 | X |
| 222006 | 6 | Total vehicle distance, see D1 | 4 | 24 | 1 | km | 19 | X |
| 222050 | 5 | Displayed vehicle speed | 4 | 16 | /100 | km/h | 123 | X |
| 222C2C | 4 | Kick down state | 4 | bit 7 | 1 = kick down | - | 127 | X |
| 223452 | 4 | Eco mode request sent on the CAN | 4 | bit 7 | 1 = requested | - | 126 | X |
| 22204C | 4 | Cruise control and speed limiter: state (0 = off, 1 = limiter active, 2 = limiter waiting, 3 = limiter failure, 4 = cruise control active, 5 = cruise control waiting, 6 = cruise control failure, 7 = not present) | 4 | bits 5..7 | 1 | - | 130 | X |
| 222035 | 4 | Cruise control and speed limiter: speed set by the driver | 4 | 8 | 1 | km/h | 128 | X |
| 22332C | 4 | Reason for a refused start (0 = none, 1 = plug, 2 = steering lock, 3 = lever not in N, 4 = lever not in P, 5 = battery lock, 6 = motor) | 4 | bits 5..7 | 1 | - | 132 | X |
| 223307 | 4 | Heat water temperature | 4 | 8 | -40 | degC | 51 | X |
| 22330C | 4 | HV network insulation level (0 = no failure, 1, 2 = failure level, 3 = unavailable) | 4 | bits 6..7 | 1 | - | 93 | X F |
| 223347 | 4 | CTP (heater) power consumed | 4 | 8 | *25 | W | 103 | X F |
| 22336C | 5 | Quick drop operating counter | 4 | 16 | 1 | - | 98 | X F |
| 2233B1 | 4 | External temperature | 4 | 8 | -40 | degC | 65 | X F |
| 2233DC | 6 | Energy consumed | 4 | 24 | /1000 | kWh | 59 | X F |
| 2233DD | 6 | Trip energy consumed (since reset) | 4 | 24 | /1000 | kWh | 106 | X F |
| 2233DE | 7 | Trip distance (since reset) | 4 | 32 signed | /10000 | km | 122 | X |
| 2233EE | 5 | Insulation resistance | 4 | 16 | *100 | Ohm | 38 | X F |
| 2181 | 21 | Vehicle identification number | 3..19 | 17 chars | ASCII | - | 79..83 | X F |

## PEB (inverter, DC/DC)

| Request | Min | Signal | Byte | Bits | Scaling | Unit | Index | Sources |
|---|---|---|---|---|---|---|---|---|
| 22300E | 5 | DC high voltage | 4 | 16 signed | /32 | V | 99 | X F |
| 223013 | 5 | DC/DC current output | 4 | 16 signed | /64 | A | 84 | X F |
| 223018 | 5 | DC/DC temperature | 4 | 16 signed | /64 | degC | 60 | X F |
| 22301C | 4 | Inverter activation | 4 | bit 7 | 1 = on | - | 194 | X |
| 22301D | 5 | Power train current | 4 | 16 signed | /16 | A | 67 | X F |
| 22302B | 5 | Inverter temperature | 4 | 16 signed | /64 | degC | 61 | X F |
| 22302C | 5 | Stator temperature | 4 | 16 signed | /64 | degC | 97 | X F |

## Broadcast frames

The sources marked X do not cover these. Bits count from the start of the frame, 0 = MSB.

| Frame | Signal | Bits | Scaling | Invalid | Index | Sources |
|---|---|---|---|---|---|---|
| 1F8 | Motor speed | 40..50 | *10 rpm | - | 78 | Z |
| 42E | EVSE pilot current | 38..43 | 1 A | - | 6 | F Z |
| 42E | HV battery status | 18..19 | see `Page0` | - | 87 | F |
| 427 | Available energy | 48..57 | /10 kWh | 0, > 300 | 31 | F Z |
| 654 | Dashboard SOC | 25..31 | 1 % | 127 | 32 | F |
| 654 | Time to full charge | 32..41 | 1 min | 0 and > 900 = not charging, published | 34 | F Z |
| 654 | Range | 42..51 | 1 km | 1023 | 33 | F Z |
| 654 | Average consumption | 52..61 | /10 kWh/100 km | 1023, >= 900 | 35 | F Z |
| 1FD | DC/DC converter load | 0..7 | /2.55 % | 255 | 85 | F Z |

The app treats the CAN bus as active if it receives `1F8` or, failing that, `42E`.
The car counts as charging while the time to full charge is between 1 and 900 minutes.

## Discrepancies and open points

- **D1, odometer:** the app takes the mileage of the vehicle from the EVC, `222006`. This is a counter of its
  own: at the car it was 42 or 43 km higher than the dashboard.
  The PEB has the same value in `223008`: the source defines 24 bits from byte 4, but all 32 bits
  are the km. Both were equal in all recorded drives. The battery mileage of `2161` is a counter of its
  own, it was 5 km lower. A replaced battery usually starts at 0 km, so it is only shown as the mileage
  of the battery and never used for the vehicle.
- **D2, `223008` exists twice:** on the EVC the same identifier is "HV PEB voltage measure". Always
  look at the ECU as well as the identifier.
- **D3, flags:** the sources define only the lowest one or two bits of `22200E`, `22301C` and `22330C`,
  which is what this app uses.
- **D4, unsigned temperatures:** Fluence ZE Spy reads `223018` and `22302B`
  unsigned, which gives about 1000 degC below freezing. The sources marked X define them as signed.
- **D5, SOC and capacity:** Fluence ZE Spy reads only the lowest 20 of the 32 bits. This gives the
  same result for all valid values.
- **D6, `2103` byte 7:** the source calls it "estimated heat of over-current detection". Fluence ZE Spy
  shows it as the battery temperature. The app keeps doing so, next to the four sensors of `2104`.
- **D7, `42E` state of charge:** Fluence ZE Spy takes the SOC from `42E` bits 0..12 (/47.5). This app
  uses the SOC of `2101`.
- **D8, trip distance `2233DE`:** the source scales it by 0.0001 km, but the related counters `2233DF`
  and `2233E1` by 0.0002 km. At the car
  0.0001 km gave 2.40 km, while the speed added up to about 2.6 km. 0.0002 km would be twice as far.
- **D9, eco mode:** the EVC also has `223452` ("Eco mode request to be sent on the CAN for CLIM and MMC"),
  `223447` (memorized) and `223427` (the button). The app shows `223452`. It reads `223446` only while the
  traffic is logged, for comparison. Confirmed at the car: both follow the button. During a kick down
  `223446` goes to 0 and returns afterwards, while `223452` stays at 1. So `223446` shows whether eco
  mode is effective, `223452` whether it is selected.
- **D10, kick down:** `222C2C` is only set while the pedal is pressed beyond the resistance. The pedal
  position `22202E` (16 bits from byte 4, step 0.00125) is read while the traffic is logged, for
  comparison. Confirmed at the car: `222C2C` was set eight times for 2 to 8 seconds each, always while
  accelerating hard. The pedal was read during five of them: four times at 1000 (raw), its highest value,
  and once at 928, just before the end.
- **D11, energy counters:** `2161` byte 16 rose by 1 on that drive of 2.4 km and about 0.7 kWh, so 1 kWh per
  step is right, although the total looks high. `2233DC` stops at 9999000 Wh, so the consumption since new
  is too low after that.
- **D12, cruise control and speed limiter:** the source names `222035` after the cruise control only. Its
  internal name covers both, so the app also shows it for the speed limiter. Confirmed at the car for the
  cruise control: state 4 while it was active, 5 while it waited, and the set speed. `222035` is 255 if no
  speed is set. After the key was off for less than three minutes it still returned the old speed with
  state 5, and 255 after a longer time. The car does not use the old speed any more, so the app shows it only
  after the cruise control or the speed limiter was active since the key was switched on. **The speed of the
  speed limiter is still to be checked at the car.**
- **D13, refused start:** confirmed at the car for 1 (plug) and 4 (lever not in P), and the app showed
  the reason. `22332C` returned to 0 with the key still on, after the driver had removed the cause (12 and 18
  seconds later). How long it stays otherwise is not known. The app shows it only while the key is on and the
  car is not ready to drive. The history `223375` has one byte for each of its five entries. It is only read
  while the traffic is logged. Which end is the newest is not known yet, as the two reasons alternated.
  "Verrloglocked" is taken for the steering lock.

## Not used on the Kangoo

Fluence ZE Spy also read the frames `29A`, `212`, `391`, `5D7`, `5DA`, `5EE`, `42A`, `6F8` and the climate
ECU (`744`/`764`). There is no evidence that the Kangoo
provides them, so they were removed.

The EVC also has values for battery fans (`2233FE`, `22341E`, `22341F`). The 22 kWh battery has
no active cooling, so this app does not query them.

## Calculated by the app

`DriveStatistics` derives these from the values above. They are not read from the car:

- **Average speed:** trip distance since the key was switched on, divided by the time including stops.
- **Highest power and regeneration:** of the power train since the key was switched on.
- **Speed of the cruise control:** whether it was used since the key was switched on (D12).
- **Start of the trip:** when the app saw the trip distance below 0.75 km, otherwise unknown.

## 33 kWh battery (not supported yet)

The newer Kangoo ZE 33 has another battery controller with other response layouts (for example
`2101` and `2104`). Voltage and current may be read there from the EVC, not checked at a car: `223203` (/2 V),
`223204` (/4 A, offset -8191.875) and `223042` (/2 A, offset -16383.75). Support can be
added if there is interest and someone with such a car helps with testing.

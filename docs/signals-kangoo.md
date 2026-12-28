# Kangoo ZE signals

Signals the app reads from a Renault Kangoo ZE (X61) with the 22 kWh AESC battery.
They were checked with a phase 1 car (before the facelift of 2013), not with phase 2.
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
| BCM | 745 | 765 | body controller, only read while the traffic is logged, see D17 |
| USM | 74D | 76D | fuse and relay box, not read, see D17 |
| TDB | 743 | 763 | instrument cluster, see D1 and D16 |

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
| 222050 | 5 | Displayed vehicle speed | 4 | 16 | /100 | km/h | 123 | X |
| 222C2C | 4 | Kick down state | 4 | bit 7 | 1 = kick down | - | 127 | X |
| 22202E | 5 | Accelerator pedal position, see D10 | 4 | 16 | /10 | % | 133 | X |
| 22200F | 4 | Brake pedal (1 = not pressed, 2 = pressed, 4 = confirmed pressed), see D18 | 4 | bits 4..7 | 1 | - | 134 | X |
| 223452 | 4 | Eco mode request sent on the CAN | 4 | bit 7 | 1 = requested | - | 126 | X |
| 22204C | 4 | Cruise control and speed limiter: state (0 = off, 1 = limiter active, 2 = limiter waiting, 3 = limiter failure, 4 = cruise control active, 5 = cruise control waiting, 6 = cruise control failure, 7 = not present) | 4 | bits 5..7 | 1 | - | 130 | X |
| 222035 | 4 | Cruise control and speed limiter: speed set by the driver | 4 | 8 | 1 | km/h | 128 | X |
| 22332C | 4 | Reason for a refused start (0 = none, 1 = plug, 2 = steering lock, 3 = lever not in N, 4 = lever not in P, 5 = battery lock, 6 = motor) | 4 | bits 5..7 | 1 | - | 132 | X |
| 223307 | 4 | Heat water temperature (raw 0 = shown as unknown) | 4 | 8 | -40 | degC | 51 | X |
| 22330C | 4 | HV network insulation level (0 = no failure, 1, 2 = failure level, 3 = unavailable) | 4 | bits 6..7 | 1 | - | 93 | X F |
| 223347 | 4 | CTP (heater) power consumed | 4 | 8 | *25 | W | 103 | X F |
| 22336C | 5 | Quick drop operating counter, see D20 | 4 | 16 | 1 | - | 98 | X F |
| 2233B1 | 4 | External temperature (raw 0 = shown as unknown, seen once after the key was switched) | 4 | 8 | -40 | degC | 65 | X F |
| 2233DC | 6 | Energy consumed | 4 | 24 | /1000 | kWh | 59 | X F |
| 2233DD | 6 | Trip energy consumed (since reset) | 4 | 24 | /1000 | kWh | 106 | X F |
| 2233DE | 7 | Trip distance (since reset) | 4 | 32 signed | /10000 | km | 122 | X |
| 2233EE | 5 | Insulation resistance | 4 | 16 | *100 | Ohm | 38 | X F |
| 222006 | 6 | Counter of the EVC, only to convert the odometers of the journal, see D1 | 4 | 24 | 1 | km | 196 | X |
| 223375 | 8 | Reasons for the last five refused starts, the newest last, see D13 | 4..8 | bits 5..7 of each | as 22332C | - | journal | X |
| 2233D4 to 2233D9, 223411 to 223414, 223416 | 13 to 33 | The last ten charges and the energy totals at them, see D19 | 4.. | 10 values | see D19 | - | journal | X |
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

## TDB (instrument cluster)

| Request | Min | Signal | Byte | Bits | Scaling | Unit | Index | Sources |
|---|---|---|---|---|---|---|---|---|
| 2118 | 5 | General odometer, see D1 | 3 | 24 | 1 | km | 19 | X |
| 2119 | 4 | Distance until the next service, see D16 | 3 | 16 | 1 | km | 135 | X |
| 211A | 3 | Time until the next service, see D16 | 3 | 8 | 1 | month | 136 | X |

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
| 1FD | DC/DC converter load | 0..7 | /2.55 % | 255 | 85 | F |

The app treats the CAN bus as active if it receives `1F8` or, failing that, `42E`.

The debug version goes on if neither of them comes: if there is any other traffic, it asks EVC, LBC and PEB.
An answer, also a negative one, shows that the car is awake. It does not ask on a silent bus and not in a car
that has sent one of the two frames since the connection was started, because requests could keep a car awake.
Checked at a parked car that sends neither `1F8`, `42E` nor `427`: the
icon turned green and the requests for the pages were answered. The values of these three frames stay
unknown there: motor speed, HV battery status, EVSE pilot current and available energy. Why the car does not send
them is not known. **Not checked** is whether such a car still falls asleep while the app is connected.

### Addresses for the scan of the ECUs

`EcuScan` asks these addresses for `2180`. Checked at a phase 1 car: LBC, LBC2, EVC, PEB, BCB, BCM, TDB and DCM answer. USM, ABS, EPS and airbag
are there too, but refuse `2180`. The others did not answer, so their addresses are not checked.
Only the EVC answers to the broadcast address `7DF`. The frame `715` also passes the filter `7xx`, but it
is not an answer: cars send it regularly on their own.

| ECU | Request / response |
|---|---|
| LBC, LBC2 | 79B / 7BB, 796 / 7B6 |
| EVC, PEB, BCB (charger) | 7E4 / 7EC, 75A / 77E, 792 / 793 |
| BCM, USM, TDB (meter cluster) | 745 / 765, 74D / 76D, 743 / 763 |
| ABS, EPS, HVAC, airbag | 740 / 760, 742 / 762, 744 / 764, 752 / 772 |
| DCM (telematics), C-Box | 7CA / 7DA, 780 / 7A0 |
| Sliding doors left, right | 759 / 779, 709 / 729 |
| ECM, transmission (combustion engine) | 7E0 / 7E8, 7E1 / 7E9 |
| only expected in phase 2: VCCU, TPMS, parking sonar | 719 / 739, 758 / 778, 74E / 76E |
| battery of another car, not of the X61 (`229005`) | 18DADBF1 / 18DAF1DB |

Audio, navigation and multimedia are on another CAN bus and can not be reached.
The car counts as charging while the time to full charge is between 1 and 900 minutes.

## Discrepancies and open points

- **D1, odometer:** the app takes the mileage of the vehicle from the instrument cluster, `2118`. Confirmed at the
  car: it was the one of the dashboard. If the cluster does not answer, there is no odometer.
  The EVC has a counter of its own, `222006` (24 bits from byte 4, km). It was 42 or 43 km higher in all logs of
  three days, also during a drive of 24 km, so it is not shown. The lists of the journal
  (D19) come from the EVC and use its counter. The app reads `2118` every ten seconds and `222006`
  once per minute, directly after it, and subtracts the difference from the odometers of the journal. It keeps the
  difference until it changes by more than
  1 km, as the two do not count at the same moment. So these odometers can be wrong by 1 km. As long as the
  difference is unknown, they are the ones of the EVC. **Not checked** is whether the difference was the same at
  older charges. The PEB has the value of the EVC in `223008`: the source defines 24 bits from byte 4, but all 32 bits
  are the km. Both were equal in all recorded drives. The battery mileage of `2161` is a counter of its
  own, it was 5 km lower. A replaced battery usually starts at 0 km, so it is only shown as the mileage
  of the battery and never used for the vehicle.
- **D2, `223008` exists twice:** on the EVC the same identifier is "HV PEB voltage measure". Always
  look at the ECU as well as the identifier.
- **D3, flags:** the sources define only the lowest one or two bits of `22200E`, `22301C` and `22330C`,
  which is what this app uses.
- **D4, unsigned temperatures:** Fluence ZE Spy reads `223018` and `22302B`
  unsigned, which gives about 1000 degC below freezing. The sources define them as signed.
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
  position `22202E` (16 bits from byte 4) has the step 0.00125 in the source. The app shows it in % of
  1000, the highest value seen at the car. A higher value counts as unknown. Confirmed at the car: `222C2C` was set eight times for 2 to 8 seconds each, always while
  accelerating hard. The pedal was read during five of them: four times at 1000 (raw), its highest value,
  and once at 928, just before the end.
- **D11, energy counters:** `2161` byte 16 rose by 1 on a drive of 2.4 km and about 0.7 kWh, so 1 kWh per
  step is right, although the total looks high. `2233DC` stops at 9999000 Wh, so the consumption since new
  is too low after that.
- **D12, cruise control and speed limiter:** the source names `222035` after the cruise control only. Its
  internal name covers both, so the app also shows it for the speed limiter. Confirmed at the car for the
  cruise control: state 4 while it was active, 5 while it waited, and the set speed. `222035` is 255 if no
  speed is set. After the key was off for less than three minutes it still returned the old speed with
  state 5, and 255 after a longer time. The car does not use the old speed any more, so the app shows it only
  after the cruise control or the speed limiter was active since the key was switched on. The speed of the
  speed limiter is confirmed at the car as well: the app showed the right one while the state was 1.
- **D13, refused start:** confirmed at the car for 1 (plug) and 4 (lever not in P), and the app showed
  the reason. `22332C` returned to 0 with the key still on, after the driver had removed the cause (12 and 18
  seconds later). How long it stays otherwise is not known. The app shows it only while the key is on and the
  car is not ready to drive. The history `223375` has one byte for each of its five entries (lowest 3
  bits) and is shown in the journal. The newest one is the last byte: in logs of one car a new refusal moved the
  others one place to the front.
  "Verrloglocked" is taken for the steering lock.

- **D14, values of the broadcast frames:** their meaning comes from other cars (sources F and Z). Checked with
  the dashboard and logs of 2026-12-25: the time to full charge in `654` was the one of the dashboard
  while charging, the dashboard SOC fits to the needle. The average consumption belongs to the trip: it is
  `2233DD` / `2233DE`, and both start again at a reset of the trip. The EVC describes similar values, which are
  only read while the traffic is logged, once per minute, and are not shown. Compared on a drive of 2026-12-27, a few
  seconds apart: the range was the same, the motor speed fits and is negative in reverse, the load of the DC/DC
  converter fits roughly. The mean consumption is another one than in `654`: the available energy divided by it gives
  the range.

  | Request | Min | Signal | Byte | Bits | Scaling | Unit | Compare with |
  |---|---|---|---|---|---|---|---|
  | 223045 | 5 | Electrical motor speed | 4 | 16 | *10 - 327675 | rpm | 1F8 |
  | 223451 | 5 | Estimated range sent to the dashboard | 4 | 16 | 1 | km | 654 |
  | 223459 | 5 | Mean consumption, used for the range | 4 | 16 | *0.0000195313 | kWh/km | 654 |
  | 223028 | 4 | DC/DC converter load | 4 | 8 | *0.390625 | % | 1FD |

- **D15, HV battery status in `42E`:** the app shows a failure for 2, as Fluence ZE Spy does. In the logs it was
  1 most of the time, and 3 while charging with a pilot current of 32 A. The meaning of the values is not known.

- **D16, instrument cluster:** the source has values for the maintenance message,
  the odometer of the dashboard (see D1), lights and the driver door. It also covers cars with an engine, so
  it speaks of an oil change, and it marks these requests as not available without a diagnostic session. The
  app never starts one. It shows the odometer, `2118`, and the remaining distance and time until the service, `2119` and
  `211A`, which it reads every 10 min. The others are only read while the traffic is logged, once per
  minute (`2110` every 10 s). If there is no answer to one of them, it leaves out the cluster until the next minute. At the
  car the cluster answered all of them without a session. Confirmed on a drive: the low beam and the high beam.
  `2119` went down by 1 with each km, so it is the remaining distance. `211A`
  was always 0 months. It is not known whether that means "due" or "not known", so the app shows the number without a
  colour. The highest number of both is taken as "no value", which is not checked either.
  **The meaning of the others is not checked.**

  | Request | Min | Signal | Byte | Bits | Scaling | Unit |
  |---|---|---|---|---|---|---|
  | 2119 | 4 | Oil change autonomy, remaining | 3 | 16 | 1 | km |
  | 211A | 3 | Oil change autonomy, remaining or interval not known | 3 | 8 | 1 | month |
  | 211C | 4 | Distance since the oil change warning | 3 | 16 | 1 | km |
  | 2113 | 17 | SERVICE lamp: warning threshold of the oil change reached | 8 | bit 2 | 1 = yes | - |
  | 2111 | 52 | Oil change interval | 19 | 8 | *1000 | km |
  | | | Oil change interval | 20 | 8 | 1 | month |
  | | | Warning before the oil change | 21 | 8 | *100 | km |
  | 2110 | 19 | Driver door | 6 | bit 6 | 1 = open | - |
  | | | Low beam, high beam, only one of them at a time | 7 | bits 6, 7 | 1 = on | - |

- **D17, lights, brake, indicators and doors:** the EVC, LBC and PEB do not have them, but two other ECUs do,
  the BCM and the USM. Only the BCM is read, and only while the traffic is logged, every
  10 s, not in the high speed mode, and nothing is shown. If it does not answer, the app leaves it
  out until the next minute. The app never starts a diagnostic session. At the car, while charging, the BCM answered without one. The USM
  refused `2104` every time (`7F2180`, not in this session), so the app no longer asks for it. **The doors were confirmed at one car:** each of the five was
  opened and closed in a known order, and `2110` and `22FD02` showed the same door, 1 = open. The meaning of the other
  bits is not checked, except where D18 says so. Every 10 s is too rare to see each flash of an indicator.

  | ECU | Request | Min | Signal | Byte | Bits |
  |---|---|---|---|---|---|
  | USM | 2104 | 12 | Position lights, low beam, high beam, front fog lights | 4 | bits 0 to 3 |
  | BCM | 2110 | 57 | Hazard switch, driver door, passenger door | 3 | bits 1, 6, 7 |
  | | | | Rear right door, rear left door, back door | 4 | bits 0 to 2 |
  | | | | Reverse gear | 9 | bit 6 |
  | | | | Daytime running light, hazard indicator | 10 | bits 4, 7 |
  | | | | Brake switch | 26 | bit 2 |
  | | | | Indicators left, right | 28 | bits 5, 6 |
  | BCM | 22FD02 | 4 | Doors: back, rear right, rear left, front right, front left, 1 = open | 4 | bits 3 to 7 |

- **D18, brake pedal and parking brake:** the EVC combines the two switches of the brake pedal in `22200F` (byte 4,
  bits 4 to 7: 1 not pressed, 2 pressed, 4 confirmed pressed). The app reads it as often as the accelerator, and shows 2
  and 4 as pressed. Confirmed on two drives: it changed together with its two switches and fitted the brake switch of the
  BCM (D17). With both pedals pressed it said pressed, while the accelerator went on. Without the key it is not shown,
  because it said 2 while charging, when the brake switch of the BCM was off.
  The switches are also there one by one, `222025` and `222026` (byte 4, bits 6 and 7: 1 not pressed, 2 pressed).
  There is no position of the pedal: the ratio `223464` (byte 4, step 0.01) was 0 in all answers, also while braking.
  The parking brake is in `22222B` (byte 4, bit 7: 1 = detected) and in the cluster, `2110` (byte 3, bit 0: 1 = on).
  At the standing car both reported it. These four of the EVC are read every 5 s, only while the traffic is logged.

- **D19, last ten charges:** the EVC keeps lists of ten values, here with the meaning of the last one. The
  page "Journal" shows them, except for `2233D3` and `223415`, which are read once per connection while the
  traffic is logged. The others are read together in the second pass after connecting and then every ten minutes, so that they are about the same charges. If one of them gets no answer, the app keeps the lists from before and reads all of them again.
  The car answered all of them. The odometers show that the newest charge is the last value.
  - The state of charge seems to be the one at the end: after a charge of more than half an hour the next one at
    the same odometer had the same value. The source does not say it.
  - End 0 (nominal) does not mean full, it also came after a few minutes.
  - The energies are running totals that started again within the lists, probably with a reset of the trip. The app
    only shows the difference of two charges if no total went back and the consumption is plausible (from 5 km: 5 to
    99.9 kWh/100 km). It cannot notice every reset. The total of the battery can go back by 0.01 kWh without a drive.
  - Not checked: the types 1 to 3 and the ends 1 and 3, as these values never came.

  | Request | Min | Signal | Bits per value | Scaling | Unit |
  |---|---|---|---|---|---|
  | 2233D3 | 13 | Charging spot present | 1 | 1 = yes | - |
  | 2233D4 | 33 | Total distance at the charge | 24 | 1 | km |
  | 2233D5 | 13 | End: 0 nominal, 1 unplugged, 2 power cut, 3 failure | 2 | 1 | - |
  | 2233D6 | 13 | Type: 0 slow, 1 quick, 2 quick drop, 3 unknown | 2 | 1 | - |
  | 2233D7 | 23 | State of charge | 16 | *0.2 | % |
  | 2233D8 | 13 | Battery temperature | 8 | -40 | °C |
  | 2233D9 | 23 | Duration | 16 | 1 | min |
  | 223411 | 33 | Consumption journal: distance | 24 | 1 | km |
  | 223412 | 23 | Consumption journal: HV battery output energy | 16 | *0.01 | kWh |
  | 223413 | 23 | Consumption journal: inverter energy | 16 | *0.01 | kWh |
  | 223414 | 23 | Consumption journal: energy for the thermal comfort | 16 | *0.01 | kWh |
  | 223415 | 23 | Consumption journal: state of charge | 16 | *0.02 | % |
  | 223416 | 23 | Consumption journal: DC/DC converter energy | 16 | *0.01 | kWh |

- **D20, battery swaps:** `22336C` was 1 in all logs of a car whose battery was never swapped. The EVC
  also keeps two lists about the last ten swaps. Read at the same car on 2026-12-27, only the last value of the first list
  was set, the number of one battery, and all distances were 0. So the counter includes the first battery, and the app
  shows it minus 1, but never less than 0. The value 16383 stands for none, as in Fluence ZE Spy.
  **Not checked: whether the counter goes up with a swap.** The lists are read once per connection while the traffic is
  logged, and are not shown.

  | Request | Min | Signal | Bits per value | Scaling | Unit |
  |---|---|---|---|---|---|
  | 22343D | 43 | Numbers of the batteries of the last ten quick drops | 32 | 1 | - |
  | 223449 | 43 | Total vehicle distance at the last ten quick drops | 32 | *0.01 | km |

## Not used on the Kangoo

Fluence ZE Spy also read the frames `29A`, `212`, `391`, `5D7`, `5DA`, `5EE`, `42A`, `6F8` and the climate
ECU (`744`/`764`). There is no evidence that the Kangoo
provides them, so they were removed.

The EVC also has values for battery fans (`2233FE`, `22341E`, `22341F`). The 22 kWh battery has
no active cooling, so this app does not query them.

## Calculated by the app

`DriveStatistics` and `KangooValues` derive these from the values above. They are not read from the car:

- **Average speed:** trip distance since the key was switched on, divided by the time including stops.
- **Highest power and regeneration:** of the power train since the key was switched on.
- **Coasting:** at 5 km/h or more, brake not pressed and at most 1 kW in either direction at the power train. The limits
  are a choice of this app. In a recorded drive the power crossed zero at about 5 to 10 % of the accelerator. Without a
  pedal the car regenerated.
- **Speed of the cruise control:** whether it was used since the key was switched on (D12).
- **Start of the trip:** when the app saw the trip distance below 0.75 km, otherwise unknown.

## 33 kWh battery (not supported yet)

The newer Kangoo ZE 33 has another battery controller with other response layouts (for example
`2101` and `2104`). Voltage and current may be read there from the EVC, not checked at a car: `223203` (/2 V),
`223204` (/4 A, offset -8191.875) and `223042` (/2 A, offset -16383.75). Support can be
added if there is interest and someone with such a car helps with testing.

# Physical ramp node (ESP32)

An ESP32 drives a rack-and-pinion ramp (a continuous-rotation SG90 servo and two limit switches,
"stowed" and "deployed"). It only talks to the Node-RED gateway, on its own topics
(`boards/ramp-esp32-01/...`). When the source switch of the dashboard (*Ramps* group) selects
**Physical board**, the gateway hands it the maneuver commands of the driver's HMI or of the lab test
mode and forwards its telemetry and state to the HMI; with **Simulator** selected the board is cut off.
The MQTT contract is in `contracts/mqtt.md` ("Driver's ramp node").

## Hardware

| Part | Wiring |
| --- | --- |
| SG90 360° servo | Signal (orange) to D25 · red to +5 V of an external supply · brown to common GND |
| Stowed limit switch | COM to GND · NO to D32 |
| Deployed limit switch | COM to GND · NO to D33 |

- The servo is **not** powered from the ESP32: a 5 V supply of 2 A or more, its GND joined to a
  GND of the board, and a 470–1000 µF capacitor next to the servo.
- Blue LED: two short flashes every 2 s = setup portal open, fast blink = no Wi-Fi, slow blink =
  no MQTT, steady = connected.

## Connect it to a network (no flashing)

The Wi-Fi network and the broker are set from a phone or a laptop, not in the code (a
step-by-step version for testers is in `docs/ramp-board-guide.md`):

1. Power the board. With no network saved, or if it cannot reach the saved one in four attempts (about 40 s), it
   opens the Wi-Fi network **`AccessBus-Ramp`** (open, no password) and the LED flashes twice
   every 2 s.
2. Join `AccessBus-Ramp`. The setup page opens by itself; if it does not, browse to
   `http://192.168.4.1`.
3. **Configure WiFi**: pick the network (2.4 GHz, WPA2 with a password; not eduroam), type its
   password and the **MQTT broker**: the IP address of the computer that runs the laboratory,
   `192.168.137.1` on the Windows mobile hotspot. The port is 1883. The MQTT user and password
   are only for a broker that asks for them (`deploy/public`); leave them empty for the
   laboratory. An empty password keeps the saved one. **Save**.
4. The board joins the network and connects to the broker: the LED stays on and the dashboard
   (*Ramps* group) shows the physical board online. Select **Physical board** there to connect it
   to the driver's HMI.

The values stay in flash, across power cuts and new firmware. To change them, hold **BOOT** for
3 s until the LED stays on and release it: the board restarts into the portal, with the saved
broker filled in. If the saved network disappears for 2 min, the board restarts and, if it still
cannot find it, opens the portal again. The portal closes after 3 min with nobody joined, and the
board tries the saved network again.

## Code

Six files, about 450 lines:

- `config.h`: identity, pins, calibration and timing.
- `Ramp.h` / `Ramp.cpp`: the ramp. The limit switches, not the servo, decide where a maneuver
  ends. A maneuver longer than `MANEUVER_TIMEOUT_MS`, or both switches closed at once, cut the
  servo and leave the ramp in `FAULT`. Nothing moves at boot.
- `WifiSetup.h` / `WifiSetup.cpp`: the setup portal and the saved network and broker.
- `app.cpp`: MQTT, the contract messages and the loop.

Libraries: **WiFiManager** (the setup portal), **AsyncMqttClient** (asynchronous: connecting or reconnecting never blocks the loop, so
the limit switches are always watched), **ESP32Servo**, **Bounce2** (debounce) and **ArduinoJson**.
Commands arrive in the network task and reach the loop through a queue; only the loop touches the
ramp.

## Build and flash

```bash
cd firmware
pio run -t upload
```

PlatformIO installs the libraries of `platformio.ini`. Built with `espressif32` 6.13.0
(Arduino-ESP32 2.0.17): 14 % of RAM and 71 % of flash. The folder also opens as a sketch in the
Arduino IDE (`ramp_node/ramp_node.ino`, board "ESP32 Dev Module").

If the upload stays at `Connecting.....`, hold BOOT. Opening the serial monitor resets the board.

## Calibration

The values measured on the bench are in `config.h`: `DEPLOY_US = 1560`, `STOW_US = 1440` and
`MANEUVER_TIMEOUT_MS = 6000` (1.5 times the maneuver). The closer to 1500 µs, the slower. To
calibrate again, change them and flash.

## MQTT

| Topic | Direction | QoS / retain | Content |
| --- | --- | --- | --- |
| `boards/ramp-esp32-01/telemetry` | node → gateway | 0 / no | Telemetry sample, every 5 s and on every limit switch change |
| `boards/ramp-esp32-01/commands` | gateway → node | 1 / no | `{"schemaVersion":3,"commandId":"…","action":"DEPLOY"\|"STOW"\|"STOP"}` |
| `boards/ramp-esp32-01/status` | node → gateway | 1 / yes | `online` on connect and Will `offline`, with the `sessionId` of the boot |
| `boards/ramp-esp32-01/ramps/ramp-phys-01` | node → gateway | 0 / no | `position`, `motion`, `fault`, `lastCommandId` and `lastResult` |

With the board selected, the gateway republishes them unchanged on the topics of the HMI
(`telemetry/vehicles/BUS-DEMO-01/ramp`, `devices/ramp-esp32-01/status` and
`devices/ramp-esp32-01/ramps/ramp-phys-01`) and hands it the commands of
`commands/vehicles/BUS-DEMO-01/ramp`. A board flashed before this change still uses those topics
directly: flash it again.

- `sessionId` is a new UUID on every boot; `sequence` starts at 1 and grows with every sample.
- A repeated command (same `commandId`, the last eight) is ignored, because QoS 1 may deliver it
  twice. So is a command without `schemaVersion` 3 or `commandId`.

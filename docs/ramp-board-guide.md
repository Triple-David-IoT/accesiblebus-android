# Physical ramp board: quick guide

The ramp mock-up is driven by an ESP32 board that is already flashed. **No software has to be
installed and nothing has to be flashed**: the board is connected to a Wi-Fi network from a phone,
through a setup page that the board itself serves.

## 1. What you need

- The ramp mock-up (ESP32 board, servo and two limit switches) with its USB cable and the 5 V
  supply of the servo.
- The laboratory running on the computer (API, Mosquitto and Node-RED; see the main `README.md`).
- A **2.4 GHz Wi-Fi network with a password (WPA2)** that both the board and the computer can
  join. The ESP32 cannot join 5 GHz networks or networks with a user name, such as eduroam.

**Recommended network: the Windows mobile hotspot of the computer** (Settings → Network &
internet → Mobile hotspot, band **2.4 GHz**). The computer is then always `192.168.137.1`, which
is the broker address the board and the Android application use by default.

If the laboratory runs in a VirtualBox VM with NAT, MQTT port 1883 must be forwarded from the
computer to the VM (the MDP VM already has that rule), and Windows must allow VirtualBox incoming
connections (accept the firewall prompt, or allow VirtualBox on private networks).

## 2. Connect the board (first time)

1. Plug in the 5 V supply of the servo and the USB cable of the board (to the computer or to any
   USB charger). Nothing moves at power-up.
2. With no network saved, or if it cannot reach the saved one in about 40 s, the board opens its
   own Wi-Fi network **`AccessBus-Ramp`** (open, no password). The blue LED flashes **twice every
   2 seconds**.
3. On a phone or laptop, join `AccessBus-Ramp`. The setup page opens by itself; if it does not,
   open `http://192.168.4.1` in the browser.
4. Tap **Configure WiFi** and fill in:
    - the network (choose it from the list) and its password;
    - **MQTT broker**: the IP address of the computer that runs the laboratory, `192.168.137.1`
      on the Windows mobile hotspot;
    - **MQTT port**: `1883`;
    - **MQTT user** and **MQTT password**: only if the broker asks for them (the public server
      gives them to you); leave them empty for the laboratory. An empty password keeps the
      saved one.
5. Tap **Save**. The board leaves `AccessBus-Ramp`, joins the network and connects to the broker.
   When the blue LED stays **steady on**, it is ready.

The settings are kept in the board's memory: the next time it is powered it connects on its own.

## 3. Blue LED

| LED | Meaning |
| --- | --- |
| Two short flashes every 2 s | Setup page open: join `AccessBus-Ramp` |
| Fast blink | No Wi-Fi: the network is out of range or switched off |
| Slow blink (once a second) | Wi-Fi joined, but the broker cannot be reached |
| Steady on | Connected to the broker and ready |

## 4. Check that it works

- **Node-RED dashboard** (`http://<computer>:1880/dashboard`, *Ramps* group): *Physical board
  (ESP32)* shows `online` and the age of its last sample. Press **Physical board** under *Source of
  the driver's ramp*: from then on the HMI and the lab test mode drive the board, and the simulator
  is cut off. To move it without the driver's application, tick **Lab test mode** and use
  **Deploy**, **Stow** and **Stop**. **Simulator** cuts the board off again (and stops it).
- **Driver HMI** (Android application, *Driver* profile): with **Physical board** selected, the
  ramp card shows *Physical sensor* and the **Deploy ramp**, **Stow ramp** and **Stop ramp**
  buttons move the mock-up.
- **From a terminal** where Mosquitto runs:
  `mosquitto_sub -h localhost -t 'boards/ramp-esp32-01/#' -v`
  shows `online` and a telemetry sample every 5 s.

## 5. Change the network or the broker

Hold the **BOOT** button of the board for **3 seconds**, until the blue LED stays on, and release
it. The board restarts with the setup page open (`AccessBus-Ramp`), with the saved broker already
filled in. Repeat section 2 from step 3.

## 6. Troubleshooting

| Symptom | What to do |
| --- | --- |
| `AccessBus-Ramp` does not appear | Hold BOOT for 3 s and release it. The setup page closes after 3 minutes with nobody joined; the board then retries the saved network and reopens the page if it still fails. |
| Fast blink after saving | Wrong password, a 5 GHz network or one with a user name. Set the hotspot band to 2.4 GHz and configure it again (section 5). |
| Slow blink | Check the broker address (the computer's IP on that network), the MQTT user and password if the broker asks for them, that Mosquitto is running, the port forwarding of the VM and the Windows firewall. |
| The ramp does not move | Check the 5 V supply of the servo. A maneuver that does not reach its limit switch in 6 s stops and reports `FAULT`; send **Stow** or **Stop** to clear it. |
| The network was switched off | Nothing to do: the board reconnects when it is back, or reopens the setup page after 2 minutes without it. |

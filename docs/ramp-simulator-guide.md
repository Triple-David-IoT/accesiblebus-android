# The ramp simulator: user guide

AccessBus does not need any hardware. The ramp of the bus that the driver operates from the
application is played by a **simulator inside Node-RED**. It behaves like the ESP32 ramp board
built for the project: same messages, same timing, same faults. The application cannot tell them
apart, except for the label *Simulated sample* on its ramp card.

This guide explains how to use the simulator, what the driver's HMI shows in each case, and how it
works inside. You only need:

- the dashboard of Node-RED in a browser: `http://localhost:1880/dashboard` in the virtual
  machine, or in Windows with the port forwarding of `TESTING.md` (section 3.3);
- the Android application in the **Driver** profile, connected to the same laboratory
  (an Android emulator works as well as a phone).

Contents:

1. [Where it is](#1-where-it-is)
2. [The control panel](#2-the-control-panel)
3. [What the driver sees](#3-what-the-driver-sees)
4. [Guided tour: six things to try](#4-guided-tour-six-things-to-try)
5. [How it works inside](#5-how-it-works-inside)
6. [Settings](#6-settings)
7. [Troubleshooting](#7-troubleshooting)

## 1. Where it is

- **Dashboard:** page *Simulators*, group **Ramps**, under the two rows `BUS-DEMO-01` and
  `BUS-DEMO-02`. Everything below *Source of the driver's ramp* belongs to the simulator.
- **Node-RED editor** (`http://localhost:1880`; password protected on a public server): tab
  **Driver's ramp: board or simulator**. You do not need the editor to use the simulator.

The simulator starts by itself with Node-RED, already selected and with the ramp stowed. There is
nothing to switch on.

## 2. The control panel

![Ramps group of the dashboard](img/ramp-sim-dashboard.png)

| Part of the panel | What it means |
| --- | --- |
| **Source of the driver's ramp**: **Simulator** / **Physical board** | Who plays the driver's ramp. The green button is the one in use. **Leave it on Simulator.** *Physical board* is only for the ESP32 board; without it, the HMI shows *No live data*. |
| **Ramp seen by the HMI** | Exactly what the application receives: `online` or `offline`, position (`STOWED`, `DEPLOYED`, `INTERMEDIATE`, `CONFLICT`, `NO DATA`) and motion (`IDLE`, `DEPLOYING`, `STOWING`, `FAULT`). |
| **Last result** | Answer to the last command: `STARTED`, `ALREADY_THERE` (it was already there), `STOPPED` or `REJECTED_CONTRADICTION` (both limit switches ON, the command is refused). |
| **Physical board (ESP32)** | Last report of the board, if any. While the simulator is selected it says *(cut off)*: nothing from the board reaches the application. |
| **Simulator** | The simulated ramp itself: position, motion and active fault, or *powered off*. |
| **Driver HMI** | `online` while the Driver screen of the application is open. |
| **Simulator faults** | Buttons that break the simulated ramp on purpose (section 4). A fault that is on turns red. |
| **Lab test mode** with **Deploy**, **Stow**, **Stop** | Moves the ramp from the dashboard, to try it without a phone. It only works while the driver's HMI is **offline**: the driver always has the control. |

Every button of the panel shows a short explanation when the mouse stays over it.

## 3. What the driver sees

The Driver screen of the application has two ramp lines. They are different things:

- The **Ramp card** (title *Ramp*, label *Simulated sample* at the right) is the driver's ramp:
  the one this guide is about. Its buttons **Deploy ramp** and **Stow ramp** command the
  simulator, and it shows the position, the two limit switches and any fault.
- The **grey line above it** (*Ramp: stowed · Flow active · Simulated sample*) is a data-flow check
  of the fleet: it follows the rows `BUS-DEMO-01` of the dashboard, which the buttons of the
  *Operation* group drive. It does **not** follow the driver's ramp, so it may say *stowed* while
  the card says *Deployed*. That is expected.

The six states of the card, as the application shows them:

![Ramp card of the driver's HMI in six states](img/ramp-sim-hmi-states.png)

| Card | When | Buttons |
| --- | --- | --- |
| **Stowed** · *Stowed limit ON · Deployed limit OFF* | Ramp folded, at rest. | **Deploy ramp** |
| **Deploying…** / **Stowing…** · *both limits OFF* | Maneuver under way (4 s). | **Stop ramp** (red) |
| **Deployed** · *Stowed limit OFF · Deployed limit ON* | Ramp out, at rest. | **Stow ramp** |
| Red title and *Fault: TIMEOUT. Check the ramp area before retrying.* | The ramp did not reach its limit switch in 6 s. | Both, to retry |
| **Sensor conflict** · *Both limit switches ON. Controls locked.* | Both limit switches report at once: a broken sensor. | None |
| **No live data** · *No recent data from the ramp node. Controls locked.* | No sample for more than 15 s: the ramp is off or unreachable. | None |

## 4. Guided tour: six things to try

Open the dashboard and the Driver screen side by side. Each step starts from a stowed ramp with no
fault (**Clear faults** brings it back to that state).

### 4.1 A normal maneuver

1. In the application, press **Deploy ramp**.
2. The card says **Deploying…**, both limits OFF, and a red **Stop ramp** button appears. The
   dashboard shows `online · INTERMEDIATE · DEPLOYING` and *Last result* `STARTED`.
3. After 4 s the card says **Deployed**, *Deployed limit ON*. The dashboard shows
   `DEPLOYED · IDLE`.
4. Press **Stow ramp**: the same in reverse.

### 4.2 Stop half-way

1. Press **Deploy ramp** and, within 4 s, **Stop ramp**.
2. The ramp stays between both limits (card **Between limits**, dashboard `INTERMEDIATE · IDLE`,
   *Last result* `STOPPED`). **Deploy ramp** or **Stow ramp** finish the maneuver.

### 4.3 A jammed ramp (TIMEOUT)

1. In the dashboard, press **Jammed ramp** (it turns red).
2. In the application, press **Deploy ramp**. The card says **Deploying…** but the ramp does not
   move: the stowed limit stays ON.
3. After 6 s the card turns red: *Fault: TIMEOUT. Check the ramp area before retrying.* The
   dashboard shows `FAULT · TIMEOUT`.
4. Press **Clear faults**. The jam goes away and so does the fault: the card is **Stowed** again.
   (Without **Clear faults**, the fault stays until the driver retries, as with the real board.)

### 4.4 A stuck limit switch (sensor conflict)

1. Press **Deployed switch stuck** (it turns red).
2. At once the card says **Sensor conflict**: both limit switches ON, buttons locked. The
   dashboard shows position `CONFLICT`.
3. The HMI does not let the driver move a ramp whose sensors contradict each other. (A command that
   arrives anyway is answered with `REJECTED_CONTRADICTION`.)
4. Press **Clear faults**.

### 4.5 The ramp node switches off

1. Press **Switch off**. The dashboard shows `offline · NO DATA` and *Simulator* `powered off`.
2. The card keeps the last data for a moment and, after 15 s without samples, says
   **No live data**, with its buttons locked.
3. Press **Switch on** (the same button). The node comes back with a new session, as after a
   reboot, and the card shows the ramp again within a second.

### 4.6 Try it without a phone

1. Close the application (swipe it away from the recent applications). *Driver HMI* says
   `offline` at once. Going back from the Driver screen is not enough: the application stays
   connected while it runs.
2. Tick **Lab test mode**. **Deploy**, **Stow** and **Stop** become available when they make sense
   (no *Deploy* on a deployed ramp, nothing while it moves except *Stop*).
3. When the driver's HMI comes back online, the test mode switches itself off.

## 5. How it works inside

The application talks to the ramp through MQTT only. It sends commands to
`commands/vehicles/BUS-DEMO-01/ramp` and listens to the ramp node `ramp-esp32-01` / `ramp-phys-01`
on `devices/ramp-esp32-01/...` and `telemetry/vehicles/BUS-DEMO-01/ramp`
(see `contracts/mqtt.md`). In Node-RED, a **gateway** owns those topics and connects them to one of
two sources:

```
                        +------------------ Node-RED: "Driver's ramp: board or simulator" ----+
 driver's HMI           |                                                                      |
 (Android app)  <-MQTT->|  gateway  --[Simulator]-->  simulated ramp node (tick every 0.2 s)   |
                        |  (source  --[Physical board]-->  boards/ramp-esp32-01/... (ESP32)    |
                        |   switch)                                                            |
                        |     |                                                                |
                        |     +--> control panel of the dashboard                              |
                        +----------------------------------------------------------------------+
```

- The **source that is not selected is cut off**: it receives no command, and nothing it publishes
  reaches the application. When the source changes, the old one receives a `STOP`, so that no
  maneuver goes on unattended, and the application gets the status of the new one at once.
- The **simulated ramp node** follows the firmware of the ESP32 (`firmware/ramp_node`):

| Rule | Value |
| --- | --- |
| Time from one limit switch to the other | 4 s |
| A maneuver that does not reach its limit switch | `FAULT` `TIMEOUT` after 6 s |
| Telemetry (limit switches) | every 5 s, and at once on every change |
| Repeated command (same `commandId`, QoS 1) | ignored (last 8 remembered) |
| Command with another `schemaVersion` | ignored |
| `DEPLOY` on a deployed ramp / `STOW` on a stowed one | `ALREADY_THERE` |
| Any command with both limit switches ON | `REJECTED_CONTRADICTION` |
| Status | retained, `online`/`offline`; a new `sessionId` after every power on |

- The HMI applies its own safety rules on top: no sample for 15 s locks the controls, and so does a
  sensor conflict.

The editor tab also has one inject node per control (*source: simulator*, *simulator: jam on/off*,
…), which do the same as the panel buttons.

## 6. Settings

| Setting | Where | Effect |
| --- | --- | --- |
| `RAMP_SOURCE` | Environment of the `nodered` service (`docker-compose.yml`, or `.env`) | Source after a restart of Node-RED: `SIMULATED` (default) or `PHYSICAL`. While Node-RED runs, the panel switch decides. |

Nothing else needs to be configured: the simulator uses the broker of the Node-RED flows.

## 7. Troubleshooting

| Symptom | What to do |
| --- | --- |
| The card says *No live data* and the dashboard *Simulator* says `powered off` | Press **Switch on**. |
| The card says *No live data* and **Physical board** is green | Press **Simulator**. |
| The card stays in **Sensor conflict** or with a red fault | Press **Clear faults**. |
| The card says **No data** · *No sample from the ramp node yet* and the panel shows nothing | Node-RED is not running or not connected to the broker: check `docker compose ps`. |
| The card says **No data** but the panel shows the ramp `online` | The application is connected to another server: check *Preferences → Connection*, then close and open the application. |
| **Deploy**/**Stow** of the lab test mode stay grey | The driver's HMI is online (close it), the test mode is not ticked, or the ramp is moving. |
| The grey line of the HMI disagrees with the card | Expected: see section 3. |

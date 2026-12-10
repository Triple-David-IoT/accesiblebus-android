# Testing AccessBus: step-by-step guide

This guide explains how to try AccessBus from scratch, with no software assumed beyond the MDP
virtual machine. The whole backend runs in the virtual machine (one script, about 10 minutes),
with no passwords, and the Android application connects to it from a phone on the hotspot of the
computer or from the Android emulator on the same computer. The only thing to configure in the
application is the IP address of the computer, and only if it is not the default one.

## 1. What you are going to run

![Components and messages](docs/img/architecture.svg)

| Component | What it does |
| --- | --- |
| **Android application** | One APK with two profiles. The **passenger** asks for the boarding ramp at a stop; the **driver** (HMI) accepts or rejects the request and moves the ramp. |
| **API** (FastAPI and PostgreSQL) | Keeps the requests and the demo trip, and publishes every change as an MQTT event. |
| **Mosquitto** | MQTT broker: events, HMI receipts and presence, ramp commands and telemetry. |
| **Node-RED** | Simulated ramps, the simulator of the driver's ramp, and a dashboard to watch the whole system. |
| **Ramp board** (ESP32, optional) | A ramp mock-up with a servo and two limit switches, driven over MQTT. Without it, the simulator of Node-RED plays the driver's ramp. |

## 2. What you need

- A computer with VirtualBox and the MDP virtual machine (Ubuntu 22.04), with internet access.
  The steps for the network assume Windows; section 3.4 covers other systems.
- The AccessBus APK we sent you, on **an Android phone** (Android 7.0 or later) or on **the Android
  emulator** of Android Studio on the same computer. With one device you switch between the
  passenger and driver profiles; with two, each keeps one.
- **Optional:** the ramp board, its USB cable and the 5 V supply of the servo
  (`docs/ramp-board-guide.md`).

## 3. The local laboratory in the MDP virtual machine

### 3.1 Network topology

![Local laboratory: network topology](docs/img/topology-local.svg)

The backend runs in Docker inside the virtual machine. The virtual machine uses the **VirtualBox
NAT** network: it can reach the internet, but nothing outside the computer can reach it, and its
address (`10.0.2.15`) only exists inside VirtualBox. So:

1. The phones and the ramp board join the **mobile hotspot of the computer**. On that network the
   computer is always `192.168.137.1`, the address the application and the board use by default.
   The Android emulator needs no hotspot: it sees the computer as `10.0.2.2`.
2. The **Windows firewall** lets the connections in on ports 8000, 1880 and 1883.
3. **VirtualBox port forwarding** passes them on to the virtual machine.
4. **Docker** passes them on to the container that serves each port.

| Port | Service | Used by |
| ---: | --- | --- |
| 8000 | API (REST; documentation at `/docs`) | Android application |
| 1883 | Mosquitto (MQTT) | Android application, ramp board, `mosquitto_sub` |
| 1880 | Node-RED (dashboard at `/dashboard`, editor at `/`) | Browser |
| 5432 | PostgreSQL | Only the API: published on `127.0.0.1` of the virtual machine |

### 3.2 Install and start the laboratory in the virtual machine

In the virtual machine, open a **Terminal** and run:

```bash
wget -qO setup-ubuntu.sh https://raw.githubusercontent.com/Triple-David-IoT/accesiblebus-android/develop/scripts/setup-ubuntu.sh
bash setup-ubuntu.sh
```

It asks for your password (the one of the virtual machine user) once, and takes about 10 minutes
the first time. The script (`scripts/setup-ubuntu.sh`):

1. Checks that the system is Ubuntu 22.04 or later.
2. Installs Docker, Docker Compose, Git, curl and the MQTT command-line clients (`mosquitto_sub`).
3. **Stops and disables the Mosquitto of the virtual machine**, which uses port 1883, the port of
   the laboratory broker. It does the same with any other service on ports 1880, 8000 or 5432, and
   prints how to enable them again.
4. Clones the repository into `~/accesiblebus-android`.
5. Builds and starts the four services, and waits until the API, Node-RED and Mosquitto answer.
6. Shows the addresses to use and, under the VirtualBox NAT network, the port forwarding commands.

When it ends you see:

```text
==> The AccessBus laboratory is running
    In this virtual machine:
      API (Swagger)        http://localhost:8000/docs
      Node-RED dashboard   http://localhost:1880/dashboard
      ...
```

Open `http://localhost:1880/dashboard` in the browser of the virtual machine to check it. The
services start again on their own every time the virtual machine starts. Running the script again
updates the repository and restarts them, keeping the data.

### 3.3 Forward the ports from the computer to the virtual machine

The MDP virtual machine already forwards port 1883. Add 8000 and 1880. This works with the
virtual machine running.

**With the VirtualBox window:** select the virtual machine → **Settings** → **Network** →
**Adapter 1** (attached to NAT) → **Advanced** → **Port Forwarding**. Add one row per port with
**+**, leaving both IP columns empty:

| Name | Protocol | Host IP | Host Port | Guest IP | Guest Port |
| --- | --- | --- | ---: | --- | ---: |
| accessbus-api | TCP | | 8000 | | 8000 |
| accessbus-nodered | TCP | | 1880 | | 1880 |
| accessbus-mqtt | TCP | | 1883 | | 1883 |

Skip the last row if port 1883 is already in the list.

**Or from PowerShell on Windows:**

```powershell
$vbox = "C:\Program Files\Oracle\VirtualBox\VBoxManage.exe"
& $vbox list runningvms                      # name of the virtual machine, in quotes
$vm = "MDP"                                  # write that name here
& $vbox controlvm $vm natpf1 "accessbus-api,tcp,,8000,,8000"
& $vbox controlvm $vm natpf1 "accessbus-nodered,tcp,,1880,,1880"
& $vbox controlvm $vm natpf1 "accessbus-mqtt,tcp,,1883,,1883"
```

The last command fails with *"A NAT rule … already exists"* if 1883 was already forwarded: that is
fine. Check it from the browser of Windows: `http://localhost:1880/dashboard` must open the
dashboard.

### 3.4 Windows mobile hotspot and firewall

1. **Hotspot.** Settings → Network & internet → **Mobile hotspot**. Set **Band: 2.4 GHz** (the
   ESP32 cannot join 5 GHz networks), note the network name and password (**Edit**), and switch
   it on. Windows needs to be connected to the internet (Wi-Fi or Ethernet) to share it.
2. **Firewall.** Open **PowerShell as administrator** and allow the three ports:

    ```powershell
    New-NetFirewallRule -DisplayName "AccessBus laboratory" -Direction Inbound -Protocol TCP -LocalPort 8000,1880,1883 -Action Allow
    ```

    If Windows shows a firewall prompt for VirtualBox, allow it too.

3. Join the hotspot with the phone, open its browser and go to `http://192.168.137.1:8000/health`.
   It must show `{"status":"ok","schemaVersion":1}`.

**Only with the Android emulator:** skip this section; the emulator reaches the computer at
`10.0.2.2` without the hotspot or the firewall rule.

**Without Windows, or without the hotspot:** use any 2.4 GHz Wi-Fi network with a password that
the computer, the phones and the board can all join, and the IP address of the computer on that
network instead of `192.168.137.1` in sections 3.5 and 3.6. Networks with a user name, such as
eduroam, do not work for the board, and some institutional networks block traffic between
devices.

### 3.5 Android application

1. **Install the APK.** On a phone, copy it and open it (allow installing apps from that source if
   Android asks). On the emulator, drag the file onto its window. Or, with `adb`:
   `adb install AccessBus.apk`.
2. **Phone on the hotspot of the computer:** nothing to configure. The APK already points to
   `192.168.137.1` (the **Laboratory** connection).
3. **Any other address**, such as the Android emulator or another network: open the application →
   **Select your profile** → any profile → the gear icon (**Preferences**) → **Connection** →
   **Course**, and type only the IP address of the computer in **API URL**:
    - `10.0.2.2` on the Android emulator;
    - the IP address of the computer on another network.

    Leave **Broker host** empty and **Port** at `1883`: the application completes the address
    (`http://10.0.2.2:8000/`) and uses the same IP for the broker. A full URL, or a broker on
    another host, also works. Press **Save preferences**, then **close the application completely
    and open it again**: the connection is only read at start-up.

To go back to the hotspot, choose **Laboratory** in the same place, save and restart.

### 3.6 Ramp board (optional)

Full guide: `docs/ramp-board-guide.md`. In short:

1. Plug in the 5 V supply of the servo and the USB cable of the board.
2. With no network saved, the board opens its own Wi-Fi network **`AccessBus-Ramp`** (blue LED:
   two flashes every 2 s). Join it with the phone; the setup page opens by itself (or open
   `http://192.168.4.1`).
3. **Configure WiFi** → choose the hotspot of the computer and type its password. **MQTT broker:**
   `192.168.137.1`, **MQTT port:** `1883`, **MQTT user** and **password:** empty.
4. **Save.** When the blue LED stays **steady on**, the board is connected to the broker.
5. In the dashboard (*Ramps* group), press **Physical board** under *Source of the driver's ramp*.
   Until then the board is cut off and the simulator plays the ramp.

To change the network or the broker later, hold the **BOOT** button of the board for 3 seconds
and release it: the setup page opens again.

### 3.7 Check that everything works

| Where | What | Expected |
| --- | --- | --- |
| Virtual machine | `cd ~/accesiblebus-android && sudo docker compose ps` | Four services *Up* |
| Browser of Windows | `http://localhost:1880/dashboard` | The dashboard, with the *Ramps*, *HMI presence* and *Requests* groups |
| Browser of the phone | `http://192.168.137.1:8000/health` (`http://10.0.2.2:8000/health` on the emulator) | `{"status":"ok","schemaVersion":1}` |
| Application, *Driver* | The HMI header | **Connection: live** |
| Board | Blue LED | Steady on; *Physical board (ESP32)* in the dashboard shows `online` |
| Virtual machine | `mosquitto_sub -h localhost -t '#' -v` | The MQTT traffic (Ctrl+C to leave) |

Then follow the demonstration in section 4.

### 3.8 Stop, restart and uninstall

From `~/accesiblebus-android` in the virtual machine:

| Action | Command |
| --- | --- |
| New demo trip (also a button in the dashboard) | `bash scripts/reset.sh` |
| Logs | `sudo docker compose logs -f` (Ctrl+C to leave) |
| Stop the services (the data is kept) | `sudo docker compose down` |
| Start them again | `bash ~/setup-ubuntu.sh`, or `sudo docker compose up -d` |
| Delete them with all their data | `sudo docker compose down -v` |
| Get the Mosquitto of the virtual machine back | After stopping the services: `sudo systemctl enable --now mosquitto` |

## 4. A complete demonstration

With the dashboard open in a browser, and two devices (or one, switching profiles):

1. **Driver phone:** **Driver**. The HMI of bus `BUS-DEMO-01` opens with **Connection: live**,
   *No pending requests* and the ramp card.
2. **Passenger phone:** **Passenger** → pick a stop in the list or the map → **Request assistance
   here** → **Confirm assistance**. The tracking screen shows *Registered, awaiting response*.
3. **Driver phone:** the request appears at once, and the passenger's tracking changes to
   *Received by the bus terminal*. Press **Accept**.
4. **Passenger phone:** *Accepted by the driver*.
5. **Driver phone:** the ramp card shows *Simulated sample*: the simulator of Node-RED plays the
   ramp. **Deploy ramp** moves it for 4 s until its deployed limit switch, and **Stow ramp** brings
   it back; the card and *Ramp seen by the HMI* in the dashboard follow the maneuver. To see the
   faults, press **Jammed ramp** in the dashboard (*Simulator faults*) and deploy again: after 6 s
   the card reports `TIMEOUT`; **Clear faults** removes it. `docs/ramp-simulator-guide.md` walks
   through every state of the simulator and what the card shows. With the ramp board connected
   and **Physical board** selected in the dashboard, the card shows *Physical sensor* and the same
   buttons move the mock-up.
6. **Driver phone:** **Complete** closes the assistance, and the passenger sees *Completed*.
7. **Dashboard:** the *Requests*, *HMI presence* and *Ramps* groups follow every step. **Reset demo
   (new trip)** starts again with a new trip.

`README.md` (sections 6 and 7) describes every screen and the dashboard.

## 5. Troubleshooting

| Symptom | What to do |
| --- | --- |
| The script stops with *port … is used by the program …* | Close that program, or stop it with the `kill` command it prints, and run the script again. |
| The script stops at the Docker installation with a lock message | Ubuntu is installing updates. Wait a few minutes and run it again. |
| `http://localhost:1880` works in the virtual machine but not in Windows | The port forwarding of section 3.3 is missing. |
| It works in Windows but not on the phone | The phone is not on the hotspot, or the firewall rule of section 3.4 is missing. Try `http://192.168.137.1:8000/health` on the phone. |
| The application shows *Connection: no live notices* | Wrong broker address or port, or the application was not restarted after changing the connection. |
| The application loads no stops | Wrong API URL. The IP of the computer is enough; after saving, *Preferences* shows the full address (`http://IP:8000/`). |
| *Not a valid address* under a field | It is not an IP address, a host name or a URL: for example, it has spaces or a port with letters. |
| Nothing connects on the Android emulator | Use `10.0.2.2`, not `localhost` nor `192.168.137.1`, and check that `http://localhost:1880/dashboard` opens in Windows (section 3.3). |
| Board: fast blink | It cannot join the Wi-Fi: wrong password, or a 5 GHz network. |
| Board: slow blink | Wi-Fi joined, but no broker: wrong address, port, user or password. |
| *Ramp: no data from the ramp node* in the HMI | With **Simulator** selected in the dashboard, check that Node-RED runs and that the simulator is not switched off (*Simulator faults*). With **Physical board**, check its blue LED (steady on) and its broker settings. |
| Anything else | `sudo docker compose logs -f` in the virtual machine, or write to us. |

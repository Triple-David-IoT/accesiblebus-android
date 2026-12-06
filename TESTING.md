# Testing AccessBus: step-by-step guide

This guide explains how to try AccessBus from scratch, with no software assumed beyond the MDP
virtual machine. There are two ways to do it, and the same Android application and ramp board
work with both:

| | **Option A: local laboratory** | **Option B: our server on AWS** |
| --- | --- | --- |
| Where the backend runs | In the MDP virtual machine, on your computer | On a server on the internet that we keep running |
| What you install | One script in the virtual machine (about 10 minutes) | Nothing |
| Network for the phone and the board | The Windows mobile hotspot of your computer | Any network with internet access |
| Passwords | None (anonymous broker) | The broker and the Node-RED editor ask for them |
| Sections | 3 | 4 |

Option B is the quickest way to see everything working. Option A shows the whole system running
on your own machine.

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

- **Option A:** a computer with VirtualBox and the MDP virtual machine (Ubuntu 22.04), with
  internet access. The steps for the network assume Windows; section 3.4 covers other systems.
- **One or two Android phones** (Android 7.0 or later) with the AccessBus APK we sent you. With one
  phone you switch between the passenger and driver profiles; with two, each phone keeps one.
- **Optional:** the ramp board, its USB cable and the 5 V supply of the servo
  (`docs/ramp-board-guide.md`).

## 3. Option A: local laboratory in the MDP virtual machine

### 3.1 Network topology

![Local laboratory: network topology](docs/img/topology-local.svg)

The backend runs in Docker inside the virtual machine. The virtual machine uses the **VirtualBox
NAT** network: it can reach the internet, but nothing outside the computer can reach it, and its
address (`10.0.2.15`) only exists inside VirtualBox. So:

1. The phones and the ramp board join the **mobile hotspot of the computer**. On that network the
   computer is always `192.168.137.1`, the address the application and the board use.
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

**Without Windows, or without the hotspot:** use any 2.4 GHz Wi-Fi network with a password that
the computer, the phones and the board can all join, and the IP address of the computer on that
network instead of `192.168.137.1` in sections 3.5 and 3.6. Networks with a user name, such as
eduroam, do not work for the board, and some institutional networks block traffic between
devices.

### 3.5 Android application

1. Copy the APK to the phone and open it to install it (allow installing apps from that source if
   Android asks). Or, with the phone connected over USB: `adb install AccessBus.apk`.
2. The APK we sent you points to our server (option B). To use the local laboratory, open the
   application → **Select your profile** → any profile → the gear icon (**Preferences**) →
   **Connection** → **Course**, and fill in:
    - **API URL:** `http://192.168.137.1:8000/`
    - **Broker host:** `192.168.137.1`
    - **Port:** `1883`
3. Press **Save preferences**, then **close the application completely and open it again**: the
   connection is only read at start-up.

The application keeps the broker password of option B and sends it; the local broker is anonymous
and ignores it. If you build the APK yourself from the repository (`README.md`, section 5), its
**Laboratory** profile already points to `192.168.137.1` and you can skip step 2.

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
| Browser of the phone | `http://192.168.137.1:8000/health` | `{"status":"ok","schemaVersion":1}` |
| Application, *Driver* | The HMI header | **Connection: live** |
| Board | Blue LED | Steady on; *Physical board (ESP32)* in the dashboard shows `online` |
| Virtual machine | `mosquitto_sub -h localhost -t '#' -v` | The MQTT traffic (Ctrl+C to leave) |

Then follow the demonstration in section 6.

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

## 4. Option B: our server on AWS

### 4.1 Network topology

![Server on AWS: network topology](docs/img/topology-aws.svg)

The same four services run on a virtual machine on AWS, with a fixed public address that we sent
you; this guide calls it `<server>`. Only ports 8000, 1883 and 1880 are open. Because the server is
on the internet, two things ask for a password:

- **The MQTT broker.** Each client has its own user and can only publish and read its own topics:

  | User | Client | Password |
  | --- | --- | --- |
  | `app` | Android application | Already inside the APK we sent you |
  | `ramp` | Ramp board | In the sheet we sent you |
  | `monitor` | `mosquitto_sub`, to watch the traffic (read only) | In the sheet we sent you |

- **The Node-RED editor** (`http://<server>:1880`), user `admin`. The **dashboard**
  (`http://<server>:1880/dashboard`) is open.

The data is a fictitious demo scenario, the same as in the local laboratory.

### 4.2 Android application

1. Install the APK as in section 3.5, step 1.
2. Open it and choose a profile. It already connects to the server: the **Laboratory** connection
   profile holds its address and the `app` user.
3. If you used option A on that phone before, go to **Preferences** → **Connection** →
   **Laboratory**, press **Save preferences** and restart the application.

### 4.3 Ramp board (optional)

As in section 3.6, with these changes:

- **Wi-Fi:** any 2.4 GHz network with internet access and a password: your home router, or the
  hotspot of a phone set to 2.4 GHz.
- **MQTT broker:** `<server>`, **MQTT port:** `1883`.
- **MQTT user:** `ramp`, **MQTT password:** the one in the sheet.

If the board was set up for option A, hold **BOOT** for 3 seconds to open its setup page again.
The page keeps the saved password if you leave that field empty.

### 4.4 Check that everything works

| Where | What | Expected |
| --- | --- | --- |
| Any browser | `http://<server>:8000/health` | `{"status":"ok","schemaVersion":1}` |
| Any browser | `http://<server>:1880/dashboard` | The dashboard |
| Application, *Driver* | The HMI header | **Connection: live** |
| Board | Blue LED | Steady on |
| A terminal with `mosquitto_sub` | `mosquitto_sub -h <server> -u monitor -P '<password>' -t '#' -v` | The MQTT traffic |

## 5. Switching between both options

Only the addresses change; the APK and the firmware of the board are the same.

| | Option A: local | Option B: AWS |
| --- | --- | --- |
| Application → Preferences → Connection | **Course**: `http://192.168.137.1:8000/`, `192.168.137.1`, `1883` | **Laboratory** (as delivered) |
| Board → setup page (hold BOOT 3 s) | Hotspot of the computer, broker `192.168.137.1`, user empty | Any network with internet, broker `<server>`, user `ramp` |
| Dashboard | `http://localhost:1880/dashboard` | `http://<server>:1880/dashboard` |

After changing the connection of the application, close it and open it again.

## 6. A complete demonstration

With the dashboard open in a browser, and two phones (or one, switching profiles):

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

## 7. Troubleshooting

| Symptom | What to do |
| --- | --- |
| The script stops with *port … is used by the program …* | Close that program, or stop it with the `kill` command it prints, and run the script again. |
| The script stops at the Docker installation with a lock message | Ubuntu is installing updates. Wait a few minutes and run it again. |
| `http://localhost:1880` works in the virtual machine but not in Windows | The port forwarding of section 3.3 is missing. |
| It works in Windows but not on the phone | The phone is not on the hotspot, or the firewall rule of section 3.4 is missing. Try `http://192.168.137.1:8000/health` on the phone. |
| The application shows *Connection: no live notices* | Wrong broker address or port, or the application was not restarted after changing the connection. |
| The application loads no stops | Wrong API URL: it must end in `:8000/`. |
| Board: fast blink | It cannot join the Wi-Fi: wrong password, or a 5 GHz network. |
| Board: slow blink | Wi-Fi joined, but no broker: wrong address, port, user or password. |
| *Ramp: no data from the ramp node* in the HMI | With **Simulator** selected in the dashboard, check that Node-RED runs and that the simulator is not switched off (*Simulator faults*). With **Physical board**, check its blue LED (steady on) and its broker settings. |
| Anything else | `sudo docker compose logs -f` in the virtual machine, or write to us. |

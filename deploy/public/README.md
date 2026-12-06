# Public deployment

The laboratory of the main `README.md` on a server reachable from the internet, so the Android
application and the physical ramp board can be used from any network. On top of
`docker-compose.yml`, `compose.public.yml` changes two things:

- **Mosquitto asks for a password.** It has two listeners. Port 1883 of the container stays inside
  the Compose network, anonymous, for the API and Node-RED, as in the laboratory. Port 1884 is
  published as port 1883 of the server: it asks for a user and a password (`passwd`) and lets
  each user publish and read only its own topics (`acl`).
- **The Node-RED editor asks for a password** (`nodered-settings.js`). The dashboard
  (`/dashboard`) stays open.

| User | Client | Topics |
| --- | --- | --- |
| `app` | Android application (passenger and driver HMI) | Its events, the ramp topics, presence, receipts and ramp commands |
| `ramp` | Physical ramp board | Only its own topics (`boards/ramp-esp32-01/...`): the HMI reaches it only through the Node-RED gateway |
| `monitor` | `mosquitto_sub`, to watch the traffic | Reads everything, publishes nothing |

## Set up

On an Ubuntu server with Docker and Docker Compose, with ports 8000, 1883 and 1880 open:

```bash
git clone https://github.com/Triple-David-IoT/accesiblebus-android.git
cd accesiblebus-android
cp .env.example .env    # change POSTGRES_PASSWORD
```

1. **Node-RED editor password.** Add its bcrypt hash to `.env`, in single quotes so that Compose
   does not read the `$` signs:

   ```bash
   docker compose build nodered
   read -rsp "Editor password: " PW; echo
   HASH=$(printf '%s' "$PW" | docker run --rm -i --entrypoint node accessbus-nodered \
     -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(require("/usr/src/node-red/node_modules/bcryptjs").hashSync(s,10)))')
   echo "NODE_RED_ADMIN_HASH='$HASH'" >> .env
   ```

2. **Broker users.** One line per user, `user password`, into `deploy/public/passwd`, which Git
   ignores:

   ```bash
   touch deploy/public/passwd
   printf 'app %s\nramp %s\nmonitor %s\n' "$APP_PW" "$RAMP_PW" "$MONITOR_PW" |
     docker run --rm -i -v "$PWD/deploy/public:/w" eclipse-mosquitto:2.1.2-alpine sh -c \
     'while read u p; do mosquitto_passwd -b /w/passwd "$u" "$p"; done; chown 1883:1883 /w/passwd; chmod 600 /w/passwd'
   ```

3. **Start:**

   ```bash
   docker compose -f docker-compose.yml -f deploy/public/compose.public.yml up -d --build
   ```

   The containers restart with the server. To update: `git pull` and the same command.

## Clients

- **Android application:** build it with the server and the `app` user as defaults. Keep the
  password out of the repository, for example in `~/.gradle/gradle.properties`
  (`mqttPassword=...`):

  ```bash
  ./gradlew assembleDebug -PapiBaseUrl=http://SERVER:8000/ -PmqttBroker=tcp://SERVER:1883 -PmqttUsername=app
  ```

  The same APK also works with the laboratory broker, which ignores the credentials. A
  connection saved in Preferences takes precedence over the build defaults.
- **Ramp board:** in its setup page (`docs/ramp-board-guide.md`), broker `SERVER`, port 1883,
  user `ramp` and its password.
- **Watch the traffic:** `mosquitto_sub -h SERVER -u monitor -P ... -t '#' -v`.

The API (port 8000) has no transport encryption and uses the demo tokens, and the dashboard is
open: this is a demonstration with fictitious data, not a production service.

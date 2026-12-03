#include "WifiSetup.h"

#include <Preferences.h>
#include <Ticker.h>
#include <WiFi.h>
#include <WiFiManager.h>

#include "config.h"

namespace {
Ticker blinker;

// LED while the portal is open: two short flashes every two seconds.
void portalBlink() {
  static uint8_t step = 0;
  digitalWrite(LED_PIN, step == 0 || step == 3 ? HIGH : LOW);
  step = (step + 1) % 20;
}

// Why the network refused or dropped the board: 15 = wrong Wi-Fi password, 201 = network not
// found.
void onDisconnected(arduino_event_id_t, arduino_event_info_t info) {
  Serial.printf("[wifi] disconnected, reason %u\n", info.wifi_sta_disconnected.reason);
}

void onPortalOpen(WiFiManager*) {
  Serial.printf("[wifi] setup portal open: join \"%s\" and browse to http://192.168.4.1\n",
                PORTAL_SSID);
  blinker.attach_ms(100, portalBlink);
}
}  // namespace

Broker connectWifi() {
  Broker broker;
  Preferences prefs;
  prefs.begin("ramp", false);
  // isKey() first: reading a key that was never saved logs an error.
  strlcpy(broker.host, prefs.isKey("host") ? prefs.getString("host").c_str() : MQTT_HOST_DEFAULT,
          sizeof(broker.host));
  broker.port = prefs.isKey("port") ? prefs.getUShort("port") : MQTT_PORT_DEFAULT;
  strlcpy(broker.user, prefs.isKey("user") ? prefs.getString("user").c_str() : "",
          sizeof(broker.user));
  strlcpy(broker.password, prefs.isKey("password") ? prefs.getString("password").c_str() : "",
          sizeof(broker.password));
  const bool forced = prefs.isKey("portal");
  if (forced) prefs.remove("portal");

  char port[6];
  snprintf(port, sizeof(port), "%u", broker.port);
  WiFiManagerParameter note(
      "<p>MQTT broker: the IP address of the computer that runs the laboratory "
      "(<b>" MQTT_HOST_DEFAULT "</b> on the Windows mobile hotspot).</p>");
  // Phone keyboards capitalize the first letter of a text field: not in these.
  const char* plain = "autocapitalize='none' autocorrect='off' spellcheck='false'";
  WiFiManagerParameter hostField("host", "MQTT broker", broker.host, sizeof(broker.host) - 1,
                                 plain);
  WiFiManagerParameter portField("port", "MQTT port", port, 5, "type='number'");
  WiFiManagerParameter credentialsNote(
      "<p>MQTT user and password: only for a broker that asks for them; empty for the "
      "laboratory. Leave the password empty to keep the saved one.</p>");
  WiFiManagerParameter userField("user", "MQTT user", broker.user, sizeof(broker.user) - 1,
                                 plain);
  WiFiManagerParameter passwordField("password", "MQTT password", "",
                                     sizeof(broker.password) - 1, "type='password'");

  WiFiManager wm;
  wm.setDebugOutput(false);
  wm.setHostname(DEVICE_ID);
  wm.setTitle("AccessBus ramp");
  std::vector<const char*> menu{"wifi", "info", "restart"};
  wm.setMenu(menu);
  wm.addParameter(&note);
  wm.addParameter(&hostField);
  wm.addParameter(&portField);
  wm.addParameter(&credentialsNote);
  wm.addParameter(&userField);
  wm.addParameter(&passwordField);
  // Several attempts: after a quick restart, a router with management frame protection
  // refuses the first one while it still holds the old association.
  wm.setConnectTimeout(WIFI_CONNECT_TIMEOUT_S);
  wm.setConnectRetries(WIFI_CONNECT_ATTEMPTS);
  wm.setConfigPortalTimeout(PORTAL_TIMEOUT_S);
  wm.setAPCallback(onPortalOpen);

  WiFi.mode(WIFI_STA);
  WiFi.onEvent(onDisconnected, ARDUINO_EVENT_WIFI_STA_DISCONNECTED);
  Serial.printf("[wifi] saved network \"%s\"\n", wm.getWiFiSSID(true).c_str());
  const bool ok = forced ? wm.startConfigPortal(PORTAL_SSID) : wm.autoConnect(PORTAL_SSID);
  blinker.detach();
  if (!ok) {
    // Nobody saved a network before the timeout: start again, which retries the saved
    // network first (it may only have been switched off) and reopens the portal if not.
    Serial.println("[wifi] no network, restarting");
    ESP.restart();
  }

  // The fields keep the saved values unless someone changed them in the portal.
  const uint16_t newPort = (uint16_t)atoi(portField.getValue());
  if (*hostField.getValue() && strcmp(hostField.getValue(), broker.host)) {
    strlcpy(broker.host, hostField.getValue(), sizeof(broker.host));
    prefs.putString("host", broker.host);
  }
  if (newPort && newPort != broker.port) {
    broker.port = newPort;
    prefs.putUShort("port", broker.port);
  }
  // An empty user clears the credentials; an empty password keeps the saved one, so the
  // page never has to show it.
  if (strcmp(userField.getValue(), broker.user)) {
    strlcpy(broker.user, userField.getValue(), sizeof(broker.user));
    prefs.putString("user", broker.user);
  }
  if (!*broker.user) {
    broker.password[0] = 0;
    if (prefs.isKey("password")) prefs.remove("password");
  } else if (*passwordField.getValue()) {
    strlcpy(broker.password, passwordField.getValue(), sizeof(broker.password));
    prefs.putString("password", broker.password);
  }
  prefs.end();

  Serial.printf("[wifi] connected to \"%s\" as %s; broker %s:%u, %s\n", WiFi.SSID().c_str(),
                WiFi.localIP().toString().c_str(), broker.host, broker.port,
                *broker.user ? broker.user : "no credentials");
  return broker;
}

void restartIntoPortal() {
  Preferences prefs;
  prefs.begin("ramp", false);
  prefs.putBool("portal", true);
  prefs.end();
  Serial.println("[wifi] BOOT held: restarting into the setup portal");
  delay(100);
  ESP.restart();
  for (;;) {}
}

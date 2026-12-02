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
  const bool forced = prefs.isKey("portal");
  if (forced) prefs.remove("portal");

  char port[6];
  snprintf(port, sizeof(port), "%u", broker.port);
  WiFiManagerParameter note(
      "<p>MQTT broker: the IP address of the computer that runs the laboratory "
      "(<b>" MQTT_HOST_DEFAULT "</b> on the Windows mobile hotspot).</p>");
  WiFiManagerParameter hostField("host", "MQTT broker", broker.host, sizeof(broker.host) - 1);
  WiFiManagerParameter portField("port", "MQTT port", port, 5, "type='number'");

  WiFiManager wm;
  wm.setDebugOutput(false);
  wm.setHostname(DEVICE_ID);
  wm.setTitle("AccessBus ramp");
  std::vector<const char*> menu{"wifi", "info", "restart"};
  wm.setMenu(menu);
  wm.addParameter(&note);
  wm.addParameter(&hostField);
  wm.addParameter(&portField);
  // Several attempts: after a quick restart, a router with management frame protection
  // refuses the first one while it still holds the old association.
  wm.setConnectTimeout(WIFI_CONNECT_TIMEOUT_S);
  wm.setConnectRetries(WIFI_CONNECT_ATTEMPTS);
  wm.setConfigPortalTimeout(PORTAL_TIMEOUT_S);
  wm.setAPCallback(onPortalOpen);

  WiFi.mode(WIFI_STA);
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
  prefs.end();

  Serial.printf("[wifi] connected to \"%s\" as %s; broker %s:%u\n", WiFi.SSID().c_str(),
                WiFi.localIP().toString().c_str(), broker.host, broker.port);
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

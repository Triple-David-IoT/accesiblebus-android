// Wi-Fi and broker setup without reflashing. The node opens its own access point with a
// setup page (captive portal) when it has no network saved, when it cannot reach the saved
// one, or when BOOT is held for a few seconds. The page saves the Wi-Fi network, the broker
// address and its optional user and password in flash, so they survive power cuts and new
// firmware.
#pragma once
#include <Arduino.h>

struct Broker {
  char host[41];
  uint16_t port;
  char user[33];       // empty: connect without credentials (the laboratory broker)
  char password[65];
};

// Joins the saved network, or opens the setup portal until someone fills it in.
// Blocks; it is called from setup(), before the ramp can move.
Broker connectWifi();

// Restarts the node straight into the setup portal; the saved network is kept until
// a new one is saved.
[[noreturn]] void restartIntoPortal();

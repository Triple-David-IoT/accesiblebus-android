// Build-time configuration of the physical ramp node (one ESP32, one ramp).
#pragma once
#include <Arduino.h>

#define DEVICE_ID "ramp-esp32-01"   // MQTT clientId and devices/{DEVICE_ID}/...
#define NODE_ID "ramp-phys-01"
#define VEHICLE_ID "BUS-DEMO-01"
#define SOURCE_MODE "PHYSICAL"      // the Node-RED simulator uses "SIMULATED"
#define SCHEMA_VERSION 3

// ESP32 DevKit V1. Limit switches: COM to GND, NO to the pin, so pressed = LOW.
constexpr uint8_t SERVO_PIN = 25;
constexpr uint8_t STOWED_PIN = 32;
constexpr uint8_t DEPLOYED_PIN = 33;
constexpr uint8_t LED_PIN = 2;      // blue LED of the board
constexpr uint8_t BOOT_PIN = 0;     // BOOT button of the board: pressed = LOW

// Continuous-rotation SG90: about 1500 us stands still; each side turns one way.
// Values measured on the bench.
constexpr uint16_t DEPLOY_US = 1560;
constexpr uint16_t STOW_US = 1440;
constexpr uint32_t MANEUVER_TIMEOUT_MS = 6000;   // 1.5 x the measured maneuver

constexpr uint32_t DEBOUNCE_MS = 25;
constexpr uint32_t TELEMETRY_PERIOD_MS = 5000;   // every 5 s and on every switch change
constexpr uint16_t MQTT_KEEPALIVE_S = 15;
constexpr uint32_t MQTT_RETRY_MS = 3000;
constexpr uint32_t WIFI_RETRY_MS = 15000;

// Wi-Fi setup (WifiSetup.h). The node opens the access point PORTAL_SSID with a setup page
// when it has no network saved or cannot reach it, and when BOOT is held BOOT_HOLD_MS.
#define PORTAL_SSID "AccessBus-Ramp"
#define MQTT_HOST_DEFAULT "192.168.137.1"   // the computer on the Windows mobile hotspot
constexpr uint16_t MQTT_PORT_DEFAULT = 1883;
constexpr uint16_t WIFI_CONNECT_TIMEOUT_S = 10;    // per attempt
constexpr uint8_t WIFI_CONNECT_ATTEMPTS = 4;       // before opening the portal
constexpr uint16_t PORTAL_TIMEOUT_S = 180;       // without anyone joined; then it restarts
constexpr uint32_t BOOT_HOLD_MS = 3000;
constexpr uint32_t WIFI_LOST_RESTART_MS = 120000; // restart (and maybe reopen the portal)

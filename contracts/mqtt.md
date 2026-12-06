# MQTT contract

Broker: Mosquitto on the local lab network, anonymous. A public deployment (`deploy/public`) asks the application (user `app`) and the physical ramp board (user `ramp`) for a password and limits each one to its topics; the API and Node-RED keep an internal anonymous listener. Protocol: MQTT 3.1.1, clean session. After a reconnect, clients subscribe again and recover business state with `GET /sync` (`contracts/openapi.yaml`).
Fixed client IDs: `api-outbox`, `api-receipts`, `app-passenger-1`, `hmi-demo-01`, `nodered`, `ramp-esp32-01` (physical ramp node).
Demo identities: subject `passenger-1`, vehicle `BUS-DEMO-01`, terminal `hmi-demo-01`.
Every message carries `"schemaVersion": 3`. Dates are ISO 8601 UTC. One example per message is in `contracts/samples/`.

## Topics

| Topic | Publisher -> consumer | QoS | Retain |
| --- | --- | --- | --- |
| `telemetry/vehicles/{vehicleId}/ramp` | Node-RED: the ramp simulators of the ingest, and the driver's ramp node through the gateway -> Node-RED ingest, HMI and dashboard | 0 | no |
| `vehicles/{vehicleId}/ramp/state` | Node-RED -> HMI and dashboard | 0 | yes |
| `commands/vehicles/{vehicleId}/ramp` | HMI or laboratory panel -> Node-RED gateway | 1 | no |
| `devices/{deviceId}/status` | Node-RED gateway (the selected source) -> dashboard | 1 | yes |
| `devices/{deviceId}/ramps/{nodeId}` | Node-RED gateway (the selected source) -> HMI and dashboard | 0 | no |
| `boards/{deviceId}/telemetry` | Physical ramp board -> Node-RED gateway | 0 | no |
| `boards/{deviceId}/status` | Physical ramp board -> Node-RED gateway | 1 | yes |
| `boards/{deviceId}/ramps/{nodeId}` | Physical ramp board -> Node-RED gateway | 0 | no |
| `boards/{deviceId}/commands` | Node-RED gateway -> physical ramp board | 1 | no |
| `users/{subject}/events` | API outbox -> passenger | 1 | no |
| `vehicles/{vehicleId}/events` | API outbox -> HMI and dashboard | 1 | no |
| `terminals/{terminalId}/receipts` | HMI -> API receipts subscriber | 1 | no |
| `vehicles/{vehicleId}/presence` | HMI -> dashboard and laboratory panel | 1 | yes |

## Rules

- QoS 1 can repeat messages. Consumers deduplicate by `eventId`.
- A retained message is the last known reference, never proof that the data is current.
- A receipt means "received by the terminal". It does not mean read or accepted.
- Topics are a convention, not isolation (local network, fictitious data).
- With MQTT 3.1.1 the Will payload must be bytes: with a String, MQTTastic sets the MQTT 5 payload format indicator.
- After every reconnect the HMI publishes its retained `online` presence again, because the broker publishes the Will `offline` when the old connection drops.

## Outbox events (`users/...` and `vehicles/...`)

The whole message is what `outbox_event.payload` stores, and the publisher sends it unchanged. `eventId` equals the column `event_id` (UUID).
Envelope: `schemaVersion`, `eventId`, `eventType`, `tripId`, `payload`. `requestId` and `version` appear only in `request.*` events, as in the SQL schema.

| `eventType` | `payload` |
| --- | --- |
| `request.created`, `request.accepted`, `request.rejected`, `request.cancelled`, `request.completed`, `request.expired` | `AssistanceRequest` of the REST contract after the change. `request.expired` carries `closeReason` `STOP_PASSED` or `TRIP_ENDED` |
| `request.receipt_recorded` | `{"received": true}`. Owner and vehicle topics, so the HMI also learns that its receipt was recorded. `version` is the current one, not incremented |
| `trip.progressed`, `trip.ended` | `Trip` of the REST contract |

Samples: `event_request_created.json`, `event_request_accepted.json`, `event_receipt_recorded.json`, `event_trip_progressed.json`, `event_trip_ended.json`.

## HMI receipt (`terminals/{terminalId}/receipts`)

`eventId` is the `createdEventId` of the `request.created` event being acknowledged. The API checks that `requestId` belongs to that event (enforced by the composite foreign key in `terminal_receipt`) and that the terminal is the one assigned to the vehicle, and ignores anything else.
Sample: `receipt.json`.

## Ramp telemetry (`telemetry/vehicles/{vehicleId}/ramp`)

`sourceMode`: `SIMULATED` (a Node-RED simulator) or `PHYSICAL` (the ESP32 board with two limit switches). The message is otherwise identical.
A sample is published every 5 s and on every change of a limit switch. `sessionId` is a new UUID at every boot of the node and `sequence` starts at 1.
Sample: `telemetry.json`.

## Driver's ramp node

An extension of the laboratory: the ramp model is not part of the assistance flow and does not change any request.

The driver's HMI moves one ramp node, `ramp-esp32-01` / `ramp-phys-01` of `BUS-DEMO-01`, on the topics `commands/vehicles/{vehicleId}/ramp`, `devices/{deviceId}/status`, `devices/{deviceId}/ramps/{nodeId}` and `telemetry/vehicles/{vehicleId}/ramp`. Two sources can play that node:

- **The ramp simulator** of Node-RED (tab *Driver's ramp: board or simulator*). It behaves as the firmware: a maneuver takes 4 s from one limit switch to the other, and the dashboard can jam the ramp (`FAULT` `TIMEOUT` after 6 s), stick the deployed switch closed (`CONTRADICTION`) and switch the node off and on (`offline`, then a new session). Its telemetry carries `sourceMode` `SIMULATED`.
- **The physical ramp board.** An ESP32 drives a rack-and-pinion actuator (continuous-rotation servo) and reads the `stowed` and `deployed` limit switches. The switches, not the servo, decide where a maneuver stops; the node cuts the servo and reports `FAULT` if a maneuver lasts longer than its timeout or both switches close at once. Nothing moves at boot. It only uses its own topics, `boards/{deviceId}/...`, with the same messages.

### Source switch (Node-RED gateway)

The gateway of Node-RED connects the HMI topics to one source, chosen in the dashboard (*Ramps* group, **Simulator** or **Physical board**). The other source is cut off: nothing it publishes reaches the HMI and no command reaches it. When the switch changes, the source being cut off receives a `STOP`, the HMI receives the retained status and the last actuator state of the new source, and the simulator publishes a sample at once (the board, within 5 s). The environment variable `RAMP_SOURCE` of Node-RED (`SIMULATED` by default, or `PHYSICAL`) is the source after a restart. In the public deployment the ACL enforces the cut as well: the application can neither read nor write `boards/...`, and the board user only reaches its own topics.

### Commands (`commands/vehicles/{vehicleId}/ramp`)

`{"schemaVersion":3,"commandId":"<UUID>","action":"DEPLOY" | "STOW" | "STOP"}`, QoS 1, never retained (a retained command would run again on every reconnect). The gateway hands it unchanged to the selected source (`boards/{deviceId}/commands` for the board).
The node ignores a `commandId` it has already seen, and messages with another `schemaVersion` or without `commandId`. `DEPLOY` on a deployed ramp and `STOW` on a stowed one answer `ALREADY_THERE` without moving.
Commands come from the driver's HMI (or the lab test mode of the dashboard), never from the passenger app.
Sample: `ramp_command.json`.

### Node status (`devices/{deviceId}/status`)

Retained `online` after every connection, with the `sessionId` of the current boot, its `sourceMode` and the nodes it hosts; the Will is the retained `offline` of the same session. The board publishes it on `boards/{deviceId}/status` and the gateway republishes the one of the selected source.
Samples: `ramp_device_online.json`, `ramp_device_offline.json`.

### Actuator state (`devices/{deviceId}/ramps/{nodeId}`)

Published on every change of `motion`, `fault` or the last command result. Diagnostics only: the position for business decisions is the projection.
`motion`: `IDLE`, `DEPLOYING`, `STOWING`, `DRIVING` (calibration) or `FAULT`. `fault`: `NONE`, `TIMEOUT` or `CONTRADICTION`.
`lastResult`: `NONE`, `STARTED`, `ALREADY_THERE`, `STOPPED`, `REJECTED_CONTRADICTION` or `CONFIGURED`.
Sample: `ramp_actuator.json`.

## Ramp projection (`vehicles/{vehicleId}/ramp/state`)

Published by the Node-RED ingest for its simulated nodes (`ramp-node-01`, `ramp-node-02`). The telemetry of the driver's ramp node (`ramp-phys-01`, board or simulator) is ignored, so it never changes the projection; the HMI shows it from its own topics.
Adds `projectionRunId`, `projectionSequence`, `sourceSequence`, `position` and `quality`.
`position`: `STOWED`, `DEPLOYED`, `INTERMEDIATE` or `UNKNOWN`. `quality`: `VALID`, `INVALID` or `STALE`.
Sample: `projection.json`.

## HMI presence (`vehicles/{vehicleId}/presence`)

`online` is published retained with the connection time. The Will `offline` is a fixed message with no date, so the dashboard stores the reception time.
Samples: `presence_online.json`, `presence_offline.json`.

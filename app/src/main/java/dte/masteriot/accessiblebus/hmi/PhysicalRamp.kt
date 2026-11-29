package dte.masteriot.accessiblebus.hmi

import dte.masteriot.accessiblebus.core.text.UiText
import dte.masteriot.accessiblebus.core.text.uiText
import dte.masteriot.accessiblebus.R
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/*
 * Physical ramp node (ESP32) driven from the HMI (contracts/mqtt.md: commands, node status and
 * actuator state). HmiScreen shows HmiViewModel.ramp in its ramp card and sends HmiViewModel.ramp(action).
 *
 * The position comes straight from the node's telemetry, with no session or sequence validation:
 * the Node-RED projection only covers the simulated ramps.
 */

/** Last limit-switch sample. [receivedAtMs] is a monotonic clock reading. */
data class RampReading(
    val stowed: Boolean,
    val deployed: Boolean,
    val sourceMode: String,
    val receivedAtMs: Long,
)

/** Actuator state reported by the node on devices/{deviceId}/ramps/{nodeId}. */
data class RampActuator(val motion: String, val fault: String, val lastResult: String)

enum class RampAction { DEPLOY, STOW, STOP }

/** How the ramp card colours its title. The words carry the meaning; the colour only backs them. */
enum class RampTone { NORMAL, MOVING, ALERT }

/**
 * Everything the ramp card shows. The screen only draws these fields: it never decides from the
 * text, a timer or the position whether a button is enabled.
 *
 * [text] is the one-line summary (logs and accessibility). [title] is the state in a few words,
 * [detail] the two limit switches, [source] where the sample comes from, and [alarm] what is wrong
 * and why the controls are locked, or null when nothing is.
 */
data class RampView(
    val text: UiText,
    val title: UiText = uiText(R.string.ramp_no_data),
    val detail: UiText = uiText(R.string.ramp_no_sample_yet),
    val source: UiText = UiText.Raw(""),
    val alarm: UiText? = null,
    val tone: RampTone = RampTone.NORMAL,
    val canDeploy: Boolean = false,
    val canStow: Boolean = false,
    val canStop: Boolean = false,
)

object PhysicalRamp {
    const val STALE_AFTER_MS = 15_000L
    private const val SCHEMA_VERSION = 3

    /**
     * Accepts only the samples of [nodeId]: the Node-RED simulator publishes on the same topic
     * (ramp-node-01) and its samples must not mix with the physical node's.
     */
    fun parseTelemetry(json: String, vehicleId: String, nodeId: String, nowMs: Long): RampReading? {
        val o = parse(json) ?: return null
        if (o.int("schemaVersion") != SCHEMA_VERSION) return null
        if (o.string("vehicleId") != vehicleId || o.string("nodeId") != nodeId) return null
        val stowed = o.bool("stowedLimit") ?: return null
        val deployed = o.bool("deployedLimit") ?: return null
        return RampReading(stowed, deployed, o.string("sourceMode") ?: "UNKNOWN", nowMs)
    }

    fun parseActuator(json: String): RampActuator? {
        val o = parse(json) ?: return null
        if (o.int("schemaVersion") != SCHEMA_VERSION) return null
        return RampActuator(
            motion = o.string("motion") ?: return null,
            fault = o.string("fault") ?: "NONE",
            lastResult = o.string("lastResult") ?: "NONE",
        )
    }

    fun commandPayload(action: RampAction, commandId: String): String =
        """{"schemaVersion":$SCHEMA_VERSION,"commandId":"$commandId","action":"${action.name}"}"""

    fun describe(reading: RampReading?, actuator: RampActuator?, nowMs: Long): RampView {
        if (reading == null) return RampView(uiText(R.string.ramp_summary_no_node))
        val source = uiText(if (reading.sourceMode == "PHYSICAL") R.string.ramp_source_physical else R.string.ramp_source_simulated)
        val ageS = (nowMs - reading.receivedAtMs) / 1000
        if (nowMs - reading.receivedAtMs > STALE_AFTER_MS) {
            return RampView(
                text = uiText(R.string.ramp_summary_stale_format, ageS.toInt()),
                title = uiText(R.string.ramp_no_live_data),
                detail = uiText(R.string.ramp_last_sample_format, ageS.toInt()),
                source = source,
                alarm = uiText(R.string.ramp_alarm_stale),
                tone = RampTone.ALERT,
            )
        }
        val motion = actuator?.motion
        val moving = motion == "DEPLOYING" || motion == "STOWING"
        val contradictory = reading.stowed && reading.deployed
        val position = uiText(
            when {
                contradictory -> R.string.ramp_pos_contradictory
                motion == "DEPLOYING" -> R.string.ramp_pos_deploying
                motion == "STOWING" -> R.string.ramp_pos_stowing
                reading.stowed -> R.string.ramp_pos_stowed
                reading.deployed -> R.string.ramp_pos_deployed
                else -> R.string.ramp_pos_intermediate
            }
        )
        val fault = actuator?.fault?.takeIf { it != "NONE" && actuator.motion == "FAULT" }
        val text = if (fault != null) uiText(R.string.ramp_summary_fault_format, position, fault, source)
        else uiText(R.string.ramp_summary_format, position, source)
        val title = uiText(
            when {
                contradictory -> R.string.ramp_title_conflict
                motion == "DEPLOYING" -> R.string.ramp_title_deploying
                motion == "STOWING" -> R.string.ramp_title_stowing
                reading.stowed -> R.string.ramp_title_stowed
                reading.deployed -> R.string.ramp_title_deployed
                else -> R.string.ramp_title_between
            }
        )
        val alarm = when {
            contradictory -> uiText(R.string.ramp_alarm_both)
            fault != null -> uiText(R.string.ramp_alarm_fault_format, fault)
            else -> null
        }
        return RampView(
            text = text,
            title = title,
            detail = uiText(R.string.ramp_limits_format, onOff(reading.stowed), onOff(reading.deployed)),
            source = source,
            alarm = alarm,
            tone = when {
                alarm != null -> RampTone.ALERT
                moving -> RampTone.MOVING
                else -> RampTone.NORMAL
            },
            canDeploy = !moving && !contradictory && !reading.deployed,
            canStow = !moving && !contradictory && !reading.stowed,
            canStop = moving,
        )
    }

    private fun onOff(on: Boolean) = uiText(if (on) R.string.limit_on else R.string.limit_off)

    private fun parse(json: String): JsonObject? =
        runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull()

    private fun JsonObject.string(key: String) = this[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
    private fun JsonObject.bool(key: String) = this[key]?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() }
    private fun JsonObject.int(key: String) = this[key]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
}

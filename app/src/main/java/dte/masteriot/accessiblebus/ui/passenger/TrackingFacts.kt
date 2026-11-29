
package dte.masteriot.accessiblebus.ui.passenger

import dte.masteriot.accessiblebus.core.text.UiText
import dte.masteriot.accessiblebus.core.text.uiText
import dte.masteriot.accessiblebus.R
import dte.masteriot.accessiblebus.core.net.AssistanceRequest
import dte.masteriot.accessiblebus.core.net.RequestState
import dte.masteriot.accessiblebus.core.net.Snapshot
import dte.masteriot.accessiblebus.core.net.TripState
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * One of the four facts of a request. [done] is false while the fact has not happened yet.
 */
data class Fact(val title: UiText, val text: UiText, val done: Boolean)

/**
 * Four separate facts: the request was registered, the bus
 * terminal received it, the driver decided, and the request was closed. Receipt never means
 * that a person read it; a decision is never inferred from the receipt, and no text promises more
 * than the system knows.
 */
fun trackingFacts(request: AssistanceRequest): List<Fact> {
    val state = request.state

    // From PENDING the only way to ACCEPTED is accept, and every change adds 1 to the version,
    // so a request that expired with version 3 or more had been accepted before.
    val acceptedBefore = state == RequestState.ACCEPTED || state == RequestState.COMPLETED ||
            ((state == RequestState.EXPIRED || state == RequestState.CANCELLED) && request.version >= 3)

    val registered = Fact(
        uiText(R.string.fact_registered),
        uiText(R.string.fact_registered_at_format, time(request.createdAt)),
        done = true
    )

    val received = if (request.received) {
        Fact(
            uiText(R.string.fact_received),
            uiText(R.string.fact_received_yes),
            true
        )
    } else {
        Fact(
            uiText(R.string.fact_received),
            uiText(R.string.fact_received_no),
            false
        )
    }

    val decision = when {
        state == RequestState.REJECTED ->
            Fact(uiText(R.string.fact_decision), uiText(R.string.fact_decision_rejected), true)

        acceptedBefore ->
            Fact(uiText(R.string.fact_decision), uiText(R.string.fact_decision_accepted), true)

        state == RequestState.PENDING ->
            Fact(uiText(R.string.fact_decision), uiText(R.string.fact_decision_waiting), false)

        else ->
            Fact(uiText(R.string.fact_decision), uiText(R.string.fact_decision_none), false)
    }

    val closure = when (state) {
        RequestState.PENDING, RequestState.ACCEPTED ->
            Fact(uiText(R.string.fact_closure), uiText(R.string.fact_closure_open), false)

        RequestState.COMPLETED ->
            Fact(uiText(R.string.fact_closure), uiText(R.string.fact_closure_completed), true)

        RequestState.CANCELLED ->
            Fact(uiText(R.string.fact_closure), uiText(R.string.fact_closure_cancelled), true)

        RequestState.REJECTED ->
            Fact(
                uiText(R.string.fact_closure),
                uiText(R.string.fact_closure_reason_format, closeLabel(request.closeReason) ?: uiText(R.string.fact_closure_not_specified)),
                true
            )

        RequestState.EXPIRED ->
            Fact(
                uiText(R.string.fact_closure),
                when (request.closeReason) {
                    "STOP_PASSED" ->
                        uiText(R.string.fact_closure_stop_passed)

                    "TRIP_ENDED" ->
                        uiText(R.string.fact_closure_trip_ended)

                    else ->
                        uiText(R.string.fact_closure_closed)
                },
                true
            )
    }

    return listOf(registered, received, decision, closure)
}

/**
 * True when the trip of this request is over: it ended, or the demo moved to a new trip.
 */
fun tripFinished(snapshot: Snapshot, request: AssistanceRequest): Boolean {
    val trip = snapshot.trip
    return request.closeReason == "TRIP_ENDED" ||
            (trip != null && trip.id == request.tripId && trip.state == TripState.ENDED) ||
            (trip != null && trip.id != request.tripId)
}

/**
 * Converts "2026-11-08T12:16:39.134962Z" to local time, e.g. "13:16".
 */
private fun time(iso: String): String = runCatching {
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(parser.parse(iso.take(19))!!)
}.getOrDefault(iso)

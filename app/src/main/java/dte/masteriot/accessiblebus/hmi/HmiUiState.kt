package dte.masteriot.accessiblebus.hmi

import dte.masteriot.accessiblebus.core.text.UiText
import dte.masteriot.accessiblebus.core.text.uiText
import dte.masteriot.accessiblebus.R
import dte.masteriot.accessiblebus.core.net.AssistanceRequest
import dte.masteriot.accessiblebus.core.net.RequestState
import dte.masteriot.accessiblebus.core.net.Snapshot
import dte.masteriot.accessiblebus.core.net.TripState

data class HmiUiState(
    val vehicleId: String = "—",
    val tripLabel: UiText = uiText(R.string.no_trip),
    val pending: List<AssistanceRequest> = emptyList(),
    val inProgress: List<AssistanceRequest> = emptyList(),
    val connectionText: UiText = uiText(R.string.connection_sample),
    val error: UiText? = null,
    val tripActive: Boolean = false,
    val canAdvance: Boolean = false
)

fun Snapshot.toHmiUiState(): HmiUiState {
    val current = trip
    val ofTrip = requests.filter { it.tripId == current?.id }
    return HmiUiState(
        vehicleId = current?.vehicleId ?: "—",
        tripLabel = when (current?.state) {
            TripState.ACTIVE -> uiText(R.string.trip_active_format, nextStopText(current.lastPassedSequence))
            TripState.ENDED -> uiText(R.string.trip_ended)
            null -> uiText(R.string.no_trip)
        },
        pending = ofTrip.filter { it.state == RequestState.PENDING }.sortedBy { it.sequence },
        inProgress = ofTrip.filter { it.state == RequestState.ACCEPTED }.sortedBy { it.sequence },
        tripActive = current?.state == TripState.ACTIVE,
        canAdvance = current?.state == TripState.ACTIVE && current.lastPassedSequence < stopVisits.size
    )
}

/** Where the bus goes next, so the driver sees each "Stop passed" land: "next stop 459 (2 of 4)". */
private fun Snapshot.nextStopText(lastPassed: Int): UiText {
    val visits = stopVisits.filter { it.tripId == trip?.id }.sortedBy { it.sequence }
    val next = visits.firstOrNull { it.sequence > lastPassed }
    return if (next == null) uiText(R.string.trip_all_stops_passed_format, visits.size)
    else uiText(R.string.trip_next_stop_format, next.physicalStopCode, next.sequence, visits.size)
}


package dte.masteriot.accessiblebus.ui.passenger

import dte.masteriot.accessiblebus.core.text.UiText
import dte.masteriot.accessiblebus.core.text.uiText
import dte.masteriot.accessiblebus.R
import dte.masteriot.accessiblebus.core.text.resolve
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import dte.masteriot.accessiblebus.core.data.CommandState
import dte.masteriot.accessiblebus.core.net.RequestState

/**
 * Local state of one command: sending, no answer with a retry button, or refused.
 */
@Composable
fun CommandStatus(state: CommandState?, onRetry: () -> Unit, onDismiss: () -> Unit) {
    if (state == null) return

    Column(Modifier.semantics {
        liveRegion = LiveRegionMode.Polite
    }) {
        when (state) {
            CommandState.Sending ->
                Text(stringResource(R.string.sending), style = MaterialTheme.typography.bodyLarge)

            is CommandState.Unconfirmed -> {
                Text(
                    stringResource(R.string.sending_pending),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(state.message, style = MaterialTheme.typography.bodySmall)
                Button(onClick = onRetry) {
                    Text(stringResource(R.string.retry))
                }
            }

            is CommandState.Refused -> {
                Text(
                    refusal(state.code).resolve(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
                OutlinedButton(onClick = onDismiss) {
                    Text(stringResource(R.string.understood))
                }
            }
        }
    }
}

fun refusal(code: String): UiText = when (code) {
    "VERSION_CONFLICT" -> uiText(R.string.refusal_version_conflict)
    "INVALID_TRANSITION" -> uiText(R.string.refusal_invalid_transition)
    "ACTIVE_REQUEST_EXISTS" -> uiText(R.string.refusal_active_request)
    "VISIT_ALREADY_PASSED" -> uiText(R.string.refusal_visit_passed)
    "TRIP_NOT_ACTIVE" -> uiText(R.string.refusal_trip_not_active)
    "IDEMPOTENCY_CONFLICT" -> uiText(R.string.refusal_idempotency)
    else -> uiText(R.string.refusal_other_format, code)
}

fun stateLabel(state: RequestState): UiText = uiText(
    when (state) {
        RequestState.PENDING -> R.string.state_pending
        RequestState.ACCEPTED -> R.string.state_accepted
        RequestState.REJECTED -> R.string.state_rejected
        RequestState.CANCELLED -> R.string.state_cancelled
        RequestState.COMPLETED -> R.string.state_completed
        RequestState.EXPIRED -> R.string.state_expired
    }
)

fun closeLabel(reason: String?): UiText? = when (reason) {
    null -> null
    "RAMP_UNAVAILABLE" -> uiText(R.string.close_ramp_unavailable)
    "UNSAFE_STOP" -> uiText(R.string.close_unsafe_stop)
    "STOP_PASSED" -> uiText(R.string.close_stop_passed)
    "TRIP_ENDED" -> uiText(R.string.close_trip_ended)
    else -> uiText(R.string.close_other)
}

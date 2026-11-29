
package dte.masteriot.accessiblebus.ui.passenger

import dte.masteriot.accessiblebus.core.text.resolve
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dte.masteriot.accessiblebus.core.data.CommandIds
import dte.masteriot.accessiblebus.core.data.CommandState
import dte.masteriot.accessiblebus.R

/**
 * Confirm the stop, the trip and the assistance request.
 * One column in portrait and two panels in landscape, with the normal font size and no scroll.
 *
 * The command runs in the ViewModel and its key is saved before sending, so turning the phone
 * while it is on its way never sends it twice. When the answer arrives, Tracking opens once.
 */
@Composable
fun ConfirmScreen(
    stopVisitId: String,
    onTracking: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: PassengerViewModel = viewModel(factory = PassengerViewModel.Factory),
) {
    val snapshot by viewModel.snapshot.collectAsState()
    val commands by viewModel.commands.collectAsState()
    val created by viewModel.created.collectAsState()
    val stops by viewModel.stops.collectAsState()

    LaunchedEffect(created) {
        created?.let {
            viewModel.createdShown()
            onTracking(it)
        }
    }

    val visit = snapshot.stopVisits.find { it.id == stopVisitId }
    val stop = visit?.let { findStop(stops, it.physicalStopCode) }
    val status = visit?.let {
        visitStatus(snapshot, it.physicalStopCode)
    } ?: VisitStatus.NoVisit

    val commandId = CommandIds.create(stopVisitId)
    val command = commands[commandId]
    val landscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val details: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.confirm_assistance),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )

            Text(
                text = stop?.name ?: stringResource(R.string.stop_format, visit?.physicalStopCode ?: stringResource(R.string.stop_unknown)),
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = stringResource(
                    R.string.crtm_code_format,
                    visit?.physicalStopCode ?: "-"
                ) + (stop?.let { " · EMT ${it.emtStopCode}" } ?: ""),
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = stringResource(
                    R.string.confirm_trip_line_format,
                    visit?.sequence?.toString() ?: "-",
                    snapshot.stopVisits.size
                ),
                style = MaterialTheme.typography.bodyLarge
            )

            Text(
                text = stringResource(R.string.assistance_boarding_ramp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }

    val actions: @Composable ColumnScope.() -> Unit = {
        when (status) {
            is VisitStatus.Available -> Button(
                onClick = { viewModel.create(stopVisitId) },
                enabled = command != CommandState.Sending,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.request_assistance))
            }

            is VisitStatus.Open -> {
                Text(
                    statusText(status).resolve(),
                    style = MaterialTheme.typography.bodyLarge
                )

                Button(
                    onClick = { onTracking(status.request.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                ) {
                    Text(stringResource(R.string.view_tracking))
                }
            }

            else -> Text(
                statusText(status).resolve(),
                style = MaterialTheme.typography.bodyLarge
            )
        }

        CommandStatus(
            command,
            onRetry = { viewModel.create(stopVisitId) },
            onDismiss = { viewModel.dismiss(commandId) }
        )

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.back))
        }
    }

    val screen = Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .padding(16.dp)

    if (landscape) {
        Row(
            screen,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = details
            )

            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(
                    12.dp,
                    androidx.compose.ui.Alignment.CenterVertically
                ),
                content = actions
            )
        }
    } else {
        Column(
            screen,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            details()
            actions()
        }
    }
}

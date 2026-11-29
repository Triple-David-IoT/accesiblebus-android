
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import dte.masteriot.accessiblebus.R

/**
 * Displays a stop's CRTM name and code, the EMT number shown
 * on the stop sign, and its visit status in the laboratory trip.
 *
 * Assistance can only be requested while the bus has not passed.
 */
@Composable
fun StopDetailScreen(
    stopCode: String,
    onConfirm: (String) -> Unit,
    onTracking: (String) -> Unit,
    onBack: () -> Unit,
    onPreferences: () -> Unit = {},
    viewModel: PassengerViewModel = viewModel(
        factory = PassengerViewModel.Factory
    ),
) {
    val stops by viewModel.stops.collectAsState()
    val snapshot by viewModel.snapshot.collectAsState()

    LaunchedEffect(Unit) {
        if (findStop(stops, stopCode) == null) {
            viewModel.loadStops()
        }
    }

    val stop = findStop(stops, stopCode)
    val status = visitStatus(snapshot, stopCode)

    val landscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val details: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stop?.name ?: stringResource(R.string.stop_format, stopCode),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics {
                    heading()
                }
            )

            Text(
                stringResource(R.string.crtm_code_format, stopCode),
                style = MaterialTheme.typography.titleMedium
            )

            stop?.let {
                Text(
                    stringResource(R.string.emt_stop_format, it.emtStopCode),
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            Text(
                stringResource(R.string.route_line_27),
                style = MaterialTheme.typography.bodyLarge
            )

            val visit = when (status) {
                is VisitStatus.Available -> status.visit
                is VisitStatus.Open -> status.visit
                is VisitStatus.Passed -> status.visit
                is VisitStatus.Ended -> status.visit
                VisitStatus.NoVisit -> null
            }

            visit?.let {
                Text(
                    stringResource(
                        R.string.laboratory_trip_stop_format,
                        it.sequence,
                        snapshot.stopVisits.size
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Text(
                statusText(status).resolve(),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }

    val actions: @Composable ColumnScope.() -> Unit = {
        when (status) {
            is VisitStatus.Available -> {
                Button(
                    onClick = {
                        onConfirm(status.visit.id)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                ) {
                    Text(stringResource(R.string.request_assistance_here))
                }
            }

            is VisitStatus.Open -> {
                Button(
                    onClick = {
                        onTracking(status.request.id)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                ) {
                    Text(stringResource(R.string.view_tracking))
                }
            }

            else -> {
                Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                ) {
                    Text(stringResource(R.string.request_assistance_here))
                }
            }
        }

        OutlinedButton(
            onClick = viewModel::refresh,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.refresh))
        }

        OutlinedButton(
            onClick = onPreferences,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(stringResource(R.string.preferences))
        }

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
            modifier = screen,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = details
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = actions
            )
        }
    } else {
        Column(
            modifier = screen.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            details()
            actions()
        }
    }
}

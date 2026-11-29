
package dte.masteriot.accessiblebus.ui.hmi

import dte.masteriot.accessiblebus.core.text.resolve
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dte.masteriot.accessiblebus.core.net.AssistanceRequest
import dte.masteriot.accessiblebus.core.net.RejectReason
import dte.masteriot.accessiblebus.R
import dte.masteriot.accessiblebus.hmi.HmiViewModel

@Composable
fun HmiScreen(
    viewModel: HmiViewModel = viewModel(),
    onPreferences: () -> Unit
) {
    val ui by viewModel.state.collectAsState()
    val ramp by viewModel.ramp.collectAsState()
    val rampFlow by viewModel.rampFlow.collectAsState()

    val landscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var rejectingId by remember { mutableStateOf<String?>(null) }

    rejectingId?.let { id ->
        AlertDialog(
            onDismissRequest = { rejectingId = null },
            title = { Text(stringResource(R.string.reject_request)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RejectReason.entries.forEach { reason ->
                        OutlinedButton(
                            onClick = {
                                viewModel.reject(id, reason)
                                rejectingId = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                        ) {
                            Text(stringResource(reasonLabel(reason)))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { rejectingId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    var confirmEnd by remember { mutableStateOf(false) }

    if (confirmEnd) {
        val open = ui.pending + ui.inProgress

        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text(stringResource(R.string.end_trip_question)) },
            text = {
                Text(
                    if (open.isEmpty()) {
                        stringResource(R.string.no_open_assistances)
                    } else {
                        stringResource(R.string.assistances_will_close) + "\n" +
                                open.map {
                                    stringResource(R.string.end_trip_item_format, it.physicalStopCode, it.state.name)
                                }.joinToString("\n")
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.endTrip()
                        confirmEnd = false
                    },
                    modifier = Modifier.heightIn(min = 56.dp)
                ) {
                    Text(stringResource(R.string.end_trip))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmEnd = false },
                    modifier = Modifier.heightIn(min = 56.dp)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .statusBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {},
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            stringResource(R.string.lab_badge),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text(
                            stringResource(R.string.vehicle_format, ui.vehicleId),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.semantics { heading() }
                        )

                        Text(
                            ui.tripLabel.resolve(),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    IconButton(
                        onClick = onPreferences,
                        modifier = Modifier.sizeIn(
                            minWidth = 64.dp,
                            minHeight = 64.dp
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.open_preferences),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            item {
                StatusStrip(rampFlow.text.resolve())
            }

            item {
                RampCard(ramp, onAction = viewModel::ramp)
            }

            item {
                StatusStrip(ui.connectionText.resolve())
            }

            item {
                if (landscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = viewModel::refresh,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                        ) {
                            Text(stringResource(R.string.refresh))
                        }

                        OutlinedButton(
                            onClick = viewModel::advance,
                            enabled = ui.canAdvance,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                        ) {
                            Text(stringResource(R.string.stop_passed))
                        }

                        OutlinedButton(
                            onClick = { confirmEnd = true },
                            enabled = ui.tripActive,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                        ) {
                            Text(stringResource(R.string.end_trip))
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = viewModel::refresh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                        ) {
                            Text(stringResource(R.string.refresh))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                    Button(
                        onClick = viewModel::advance,
                        enabled = ui.canAdvance,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                    ) {
                        Text(stringResource(R.string.stop_passed))
                    }

                    OutlinedButton(
                        onClick = { confirmEnd = true },
                        enabled = ui.tripActive,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                    ) {
                        Text(stringResource(R.string.end_trip))
                    }
                        }
                    }
                }
            }

            ui.error?.let { msg ->
                item {
                    StatusStrip(msg.resolve())
                }
            }

            item {
                    SectionTitle(stringResource(R.string.pending_format, ui.pending.size))
            }

            if (ui.pending.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.no_pending_requests),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            items(ui.pending, key = { it.id }) { request ->
                RequestRow(request) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.accept(request.id) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                        ) {
                        Text(stringResource(R.string.accept))
                        }

                        OutlinedButton(
                            onClick = { rejectingId = request.id },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                        ) {
                            Text(stringResource(R.string.reject))
                        }
                    }
                }
            }

            item {
                SectionTitle(stringResource(R.string.in_progress_format, ui.inProgress.size))
            }

            if (ui.inProgress.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.no_ongoing_assistance),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            items(ui.inProgress, key = { it.id }) { request ->
                RequestRow(request) {
                    Button(
                        onClick = { viewModel.complete(request.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                    ) {
                        Text(stringResource(R.string.complete))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { heading() }
    )

@Composable
private fun StatusStrip(text: String) =
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
            }
    ) {
        Text(
            text,
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyLarge
        )
    }

@Composable
private fun RequestRow(
    r: AssistanceRequest,
    actions: @Composable () -> Unit = {}
) =
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {}
            ) {
                Text(
                    stringResource(R.string.request_stop_visit_format, r.physicalStopCode, r.sequence),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    stringResource(
                        if (r.received) R.string.received_by_terminal else R.string.not_confirmed_by_terminal
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    stringResource(R.string.request_status_format, r.state.name),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            actions()
        }
    }

private fun reasonLabel(reason: RejectReason): Int =
    when (reason) {
        RejectReason.RAMP_UNAVAILABLE -> R.string.reject_reason_ramp_unavailable
        RejectReason.UNSAFE_STOP -> R.string.reject_reason_unsafe_stop
        RejectReason.OTHER -> R.string.reject_reason_other
    }

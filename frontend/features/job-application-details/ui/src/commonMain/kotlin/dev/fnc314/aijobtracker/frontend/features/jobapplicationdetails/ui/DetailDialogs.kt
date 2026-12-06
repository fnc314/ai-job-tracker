package dev.fnc314.aijobtracker.frontend.features.jobapplicationdetails.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEvent
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerEventType
import dev.fnc314.aijobtracker.frontend.core.data.model.TrackerStatus
import dev.fnc314.aijobtracker.frontend.core.designsystem.componentSizes
import dev.fnc314.aijobtracker.frontend.core.designsystem.spacing
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.Res
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_action_cancel
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_action_close
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_action_record
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_action_update
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_actor
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_confidence
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_detail_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_email_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_na
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_note_label
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_note_placeholder
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_payload_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_source
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_timestamp
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_transition_initial
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_transition_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_transition_unchanged
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_transition_value
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_type_cd
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_event_type_label
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_fit_max
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_fit_min
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_fit_score_label
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_fit_slider_cd
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_fit_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_md_content_title
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_md_kind
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_md_path
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_status_cd
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_status_label
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_status_note_label
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_status_note_placeholder
import dev.fnc314.aijobtracker.frontend.features_job_application_details_ui.generated.resources.dialog_status_title
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpdateStatusDialog(
    currentStatus: TrackerStatus?,
    onConfirm: (TrackerStatus, String?, String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
): Unit {
    var selectedStatus by remember { mutableStateOf(currentStatus ?: TrackerStatus.SUBMITTED) }
    var note by remember { mutableStateOf("") }

    val selectStatusCd: String = stringResource(Res.string.dialog_status_cd)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.dialog_status_title)) },
        text = {
            Column(
                modifier = modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.subMedium),
            ) {
                // Status dropdown
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                ) {
                    OutlinedTextField(
                        value = selectedStatus.displayName(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(Res.string.dialog_status_label)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true)
                            .semantics { contentDescription = selectStatusCd },
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        TrackerStatus.entries.filter { it != TrackerStatus.UNSPECIFIED }.forEach { status ->
                            DropdownMenuItem(
                                text = { Text(status.localizedDisplayName()) },
                                onClick = {
                                    selectedStatus = status
                                    expanded = false
                                },
                            )
                        }
                    }
                }

                // Note field
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(Res.string.dialog_status_note_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(Res.string.dialog_status_note_placeholder)) },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val noteValue = note.ifBlank { null }
                    onConfirm(selectedStatus, null, noteValue)
                },
            ) {
                Text(stringResource(Res.string.dialog_action_update))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.dialog_action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecordEventDialog(
    onConfirm: (TrackerEventType, String?, Instant?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
): Unit {
    var selectedType by remember { mutableStateOf(TrackerEventType.APPLY) }
    var note by remember { mutableStateOf("") }
    var scheduledDateTime by remember { mutableStateOf("") }
    val selectEventCd: String = stringResource(Res.string.dialog_event_type_cd)

    val showScheduledAt = selectedType == TrackerEventType.SCHEDULE_INTERVIEW ||
        selectedType == TrackerEventType.VISIT_ONSITE

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.dialog_event_title)) },
        text = {
            Column(
                modifier = modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.subMedium),
            ) {
                // Event type dropdown
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                ) {
                    OutlinedTextField(
                        value = selectedType.displayName(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(Res.string.dialog_event_type_label)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true)
                            .semantics { contentDescription = selectEventCd },
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        TrackerEventType.entries.filter { it != TrackerEventType.UNSPECIFIED }.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.displayName()) },
                                onClick = {
                                    selectedType = type
                                    expanded = false
                                },
                            )
                        }
                    }
                }

                // Note field
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(Res.string.dialog_event_note_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(Res.string.dialog_event_note_placeholder)) },
                )

                // Scheduled date-time field (only for interview/onsite events)
                if (showScheduledAt) {
                    OutlinedTextField(
                        value = scheduledDateTime,
                        onValueChange = { scheduledDateTime = it },
                        label = { Text("Scheduled Date & Time") },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("e.g. 2026-11-15T14:00:00Z") },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val noteValue = note.ifBlank { null }
                    val scheduledAtValue = if (showScheduledAt && scheduledDateTime.isNotBlank()) {
                        runCatching { Instant.parse(scheduledDateTime) }.getOrNull()
                    } else {
                        null
                    }
                    onConfirm(selectedType, noteValue, scheduledAtValue)
                },
            ) {
                Text(stringResource(Res.string.dialog_action_record))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.dialog_action_cancel))
            }
        },
    )
}

@Composable
internal fun EventDetailDialog(
    event: TrackerEvent,
    onDismiss: () -> Unit,
): Unit {
    val naText: String = stringResource(Res.string.dialog_event_na)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(Res.string.dialog_event_detail_title, event.type.displayName()),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.subMedium),
            ) {
                // Event Metadata Card
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(MaterialTheme.spacing.medium),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)
                    ) {
                        Text(
                            text = stringResource(Res.string.dialog_event_timestamp, event.createdAt.takeUnless { it == Instant.DISTANT_PAST }?.toString() ?: naText),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(Res.string.dialog_event_actor, event.actor),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(Res.string.dialog_event_source, event.derivedFrom),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(Res.string.dialog_event_confidence, event.confidence.toString()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                // Status transition if applicable
                if (event.statusFrom != null || event.statusTo != null) {
                    val initialText: String = stringResource(Res.string.dialog_event_transition_initial)
                    val unchangedText: String = stringResource(Res.string.dialog_event_transition_unchanged)
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(MaterialTheme.spacing.subMedium)) {
                            Text(
                                text = stringResource(Res.string.dialog_event_transition_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
                            Text(
                                text = stringResource(
                                    Res.string.dialog_event_transition_value,
                                    event.statusFrom?.displayName() ?: initialText,
                                    event.statusTo?.displayName() ?: unchangedText,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                // Linked email ID
                event.emailMessageId?.let { emailId ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(MaterialTheme.spacing.subMedium)) {
                            Text(
                                text = stringResource(Res.string.dialog_event_email_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.height(MaterialTheme.spacing.micro))
                            Text(
                                text = emailId,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }

                // Note
                event.note?.let { note ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        tonalElevation = MaterialTheme.componentSizes.hairline,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(MaterialTheme.spacing.subMedium)) {
                            Text(
                                text = stringResource(Res.string.dialog_event_payload_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.height(MaterialTheme.spacing.extraSmall))
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(Res.string.dialog_action_close))
            }
        },
    )
}

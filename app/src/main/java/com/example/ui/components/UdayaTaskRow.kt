package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TaskPriority
import com.example.ui.theme.UdayaThemeExtras

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UdayaTaskRow(
    title: String,
    isCompleted: Boolean,
    priority: TaskPriority,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    isSkipped: Boolean = false,
    skipReason: String? = null,
    isArchived: Boolean = false,
    notes: String? = null,
    timeLabel: String? = null,
    durationMinutes: Int? = null,
    categoryLabel: String? = null,
    isRecurring: Boolean = false,
    showDragHandle: Boolean = false,
    onDragStart: (() -> Unit)? = null,
    onDragDelta: ((Float) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onSkip: (() -> Unit)? = null,
    onUnskip: (() -> Unit)? = null,
    onArchive: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val extended = UdayaThemeExtras.colors
    val priorityColor = when (priority) {
        TaskPriority.HIGH -> MaterialTheme.colorScheme.error
        TaskPriority.MEDIUM -> MaterialTheme.colorScheme.secondary
        TaskPriority.LOW -> extended.success
    }
    val checkBg by animateColorAsState(
        targetValue = when {
            isCompleted -> extended.success
            isSkipped -> MaterialTheme.colorScheme.secondaryContainer
            else -> Color.Transparent
        },
        label = "task_check_bg"
    )
    val checkBorder by animateColorAsState(
        targetValue = when {
            isCompleted -> extended.success
            isSkipped -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.outline
        },
        label = "task_check_border"
    )

    var menuExpanded by remember { mutableStateOf(false) }

    UdayaCard(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isCompleted || isSkipped || isArchived) 0.78f else 1f),
        onClick = onClick ?: if (!isArchived) onToggle else null,
        containerColor = if (isSkipped) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDragHandle && onDragDelta != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { onDragStart?.invoke() },
                                onDragEnd = { onDragEnd?.invoke() },
                                onDragCancel = { onDragEnd?.invoke() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onDragDelta(dragAmount.y)
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = stringResource(R.string.cd_drag_reorder),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(
                onClick = if (isSkipped && onUnskip != null) onUnskip else onToggle,
                enabled = !isArchived,
                modifier = Modifier.testTag("task_toggle_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(checkBg)
                        .border(width = 1.75.dp, color = checkBorder, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isCompleted -> Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.cd_toggle_task),
                            tint = extended.onSuccess,
                            modifier = Modifier.size(15.dp)
                        )
                        isSkipped -> Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.status_skipped),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(priorityColor)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (isCompleted || isSkipped) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (isCompleted || isSkipped) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!notes.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isSkipped && !skipReason.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.skip_reason_prefix, skipReason),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val hasMeta = !timeLabel.isNullOrBlank() ||
                    (durationMinutes != null && durationMinutes > 0) ||
                    !categoryLabel.isNullOrBlank() ||
                    isRecurring || isSkipped || isArchived

                if (hasMeta) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!timeLabel.isNullOrBlank()) {
                            MetaBadge(
                                text = timeLabel,
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                        }
                        if (durationMinutes != null && durationMinutes > 0) {
                            MetaBadge(text = stringResource(R.string.duration_minutes_short, durationMinutes))
                        }
                        if (!categoryLabel.isNullOrBlank()) {
                            MetaBadge(text = categoryLabel)
                        }
                        if (isSkipped) {
                            Surface(
                                shape = MaterialTheme.shapes.extraSmall,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.status_skipped),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (isArchived) {
                            MetaBadge(text = stringResource(R.string.task_archived_badge))
                        }
                        if (isRecurring) {
                            Icon(
                                imageVector = Icons.Outlined.Repeat,
                                contentDescription = stringResource(R.string.field_recurrence),
                                modifier = Modifier
                                    .size(14.dp)
                                    .align(Alignment.CenterVertically),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            val hasActions = onEdit != null || onSkip != null || onUnskip != null ||
                onArchive != null || onRestore != null || onDelete != null
            if (hasActions) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("task_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (onEdit != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_edit)) },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                }
                            )
                        }
                        if (isSkipped && onUnskip != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_unskip)) },
                                leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onUnskip()
                                }
                            )
                        } else if (!isArchived && !isCompleted && onSkip != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_skip_task)) },
                                leadingIcon = { Icon(Icons.Outlined.SkipNext, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onSkip()
                                }
                            )
                        }
                        if (!isArchived && onArchive != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_archive)) },
                                leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onArchive()
                                }
                            )
                        }
                        if (isArchived && onRestore != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_restore)) },
                                leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onRestore()
                                }
                            )
                        }
                        if (onDelete != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.action_delete),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaBadge(
    text: String,
    icon: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            icon?.invoke()
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

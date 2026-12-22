package com.example.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.DailyReflectionEntity
import com.example.ui.components.UdayaButton
import com.example.ui.components.UdayaButtonVariant
import com.example.ui.components.UdayaCard
import com.example.ui.theme.UdayaThemeExtras
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReflectionSheet(
    initialDate: LocalDate,
    today: LocalDate,
    reflections: List<DailyReflectionEntity>,
    onSaveReflection: (
        date: LocalDate,
        mood: Int,
        energy: Int,
        gratitude: String,
        highlights: String,
        tomorrowFocus: String,
        dailyWins: String,
        tomorrowTop3: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var currentDate by remember { mutableStateOf(initialDate.coerceAtMost(today)) }
    val existing = remember(reflections, currentDate) {
        reflections.firstOrNull { it.date == currentDate }
    }

    var mood by remember { mutableIntStateOf(3) }
    var energy by remember { mutableIntStateOf(3) }
    var journalText by remember { mutableStateOf("") }
    var gratitudeText by remember { mutableStateOf("") }
    var winDraft by remember { mutableStateOf("") }
    val winsList = remember { mutableStateListOf<String>() }
    var priorityDraft by remember { mutableStateOf("") }
    val top3List = remember { mutableStateListOf<String>() }

    LaunchedEffect(currentDate, existing?.id, existing?.updatedAt) {
        mood = existing?.mood ?: 3
        energy = existing?.energy ?: 3
        journalText = existing?.highlightsText.orEmpty()
        gratitudeText = existing?.gratitudeText.orEmpty()
        winsList.clear()
        existing?.dailyWinsText
            ?.lines()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.let { winsList.addAll(it) }
        top3List.clear()
        val savedTop3 = existing?.tomorrowTop3Text
            ?.lines()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (savedTop3.isNotEmpty()) {
            top3List.addAll(savedTop3.take(3))
        } else if (!existing?.tomorrowFocusText.isNullOrBlank()) {
            top3List.add(existing!!.tomorrowFocusText.trim())
        }
        winDraft = ""
        priorityDraft = ""
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault()) }
    val canGoNext = currentDate.isBefore(today)
    val extended = UdayaThemeExtras.colors
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
    )

    val moodLabels = listOf(
        1 to R.string.reflection_mood_1,
        2 to R.string.reflection_mood_2,
        3 to R.string.reflection_mood_3,
        4 to R.string.reflection_mood_4,
        5 to R.string.reflection_mood_5
    )
    val energyLabels = listOf(
        1 to R.string.reflection_energy_1,
        2 to R.string.reflection_energy_2,
        3 to R.string.reflection_energy_3,
        4 to R.string.reflection_energy_4,
        5 to R.string.reflection_energy_5
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.reflection_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Date browser row
            UdayaCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { currentDate = currentDate.minusDays(1) },
                        modifier = Modifier.testTag("reflection_prev_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.reflection_prev_day)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = currentDate.format(dateFormatter),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (existing == null && currentDate.isBefore(today)) {
                            Text(
                                text = stringResource(R.string.reflection_empty_past),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (existing != null) {
                            Text(
                                text = stringResource(R.string.reflection_saved_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.success
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (canGoNext) currentDate = currentDate.plusDays(1) },
                        enabled = canGoNext,
                        modifier = Modifier.testTag("reflection_next_day")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.reflection_next_day)
                        )
                    }
                }
            }

            // Card 1: Mood & Energy Check-in
            UdayaCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.field_mood),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        moodLabels.forEach { (value, labelRes) ->
                            FilterChip(
                                selected = mood == value,
                                onClick = { mood = value },
                                label = { Text(stringResource(labelRes)) },
                                colors = chipColors,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("reflection_mood_$value")
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.field_energy),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        energyLabels.forEach { (value, labelRes) ->
                            FilterChip(
                                selected = energy == value,
                                onClick = { energy = value },
                                label = { Text(stringResource(labelRes)) },
                                colors = chipColors,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("reflection_energy_$value")
                            )
                        }
                    }
                }
            }

            // Card 2: Optional Journal & Gratitude
            UdayaCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.reflection_journal_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedTextField(
                        value = journalText,
                        onValueChange = { journalText = it },
                        placeholder = { Text(stringResource(R.string.reflection_journal_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gratitudeText,
                        onValueChange = { gratitudeText = it },
                        label = { Text(stringResource(R.string.field_gratitude)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Card 3: Daily Wins (add one at a time)
            UdayaCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.reflection_wins_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (winsList.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            winsList.forEachIndexed { index, win ->
                                InputChip(
                                    selected = true,
                                    onClick = { winsList.removeAt(index) },
                                    label = { Text(win) },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = extended.successContainer,
                                        selectedLabelColor = extended.onSuccessContainer,
                                        selectedTrailingIconColor = extended.onSuccessContainer
                                    ),
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_delete_item),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = winDraft,
                            onValueChange = { winDraft = it },
                            placeholder = { Text(stringResource(R.string.reflection_win_hint)) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val clean = winDraft.trim()
                                if (clean.isNotEmpty()) {
                                    winsList.add(clean)
                                    winDraft = ""
                                }
                            },
                            modifier = Modifier.testTag("reflection_add_win_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.action_add),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Card 4: Tomorrow's Top 3 (optional add-one-at-a-time rows with count)
            UdayaCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Flag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.reflection_top3_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.reflection_top3_count, top3List.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    top3List.forEachIndexed { index, item ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${index + 1}.",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { top3List.removeAt(index) },
                                    modifier = Modifier.testTag("reflection_remove_priority_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_delete_item),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (top3List.size < 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = priorityDraft,
                                onValueChange = { priorityDraft = it },
                                placeholder = { Text(stringResource(R.string.reflection_add_priority_hint)) },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reflection_priority_input")
                            )
                            IconButton(
                                onClick = {
                                    val clean = priorityDraft.trim()
                                    if (clean.isNotEmpty() && top3List.size < 3) {
                                        top3List.add(clean)
                                        priorityDraft = ""
                                    }
                                },
                                modifier = Modifier.testTag("reflection_add_priority_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.action_add),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UdayaButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    variant = UdayaButtonVariant.OUTLINED,
                    modifier = Modifier.weight(1f)
                )
                UdayaButton(
                    text = stringResource(R.string.action_save),
                    onClick = {
                        val allWins = buildList {
                            addAll(winsList)
                            winDraft.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                        }.joinToString("\n")
                        val allPriorities = buildList {
                            addAll(top3List)
                            val draft = priorityDraft.trim()
                            if (draft.isNotEmpty() && size < 3) add(draft)
                        }
                        onSaveReflection(
                            currentDate,
                            mood,
                            energy,
                            gratitudeText,
                            journalText,
                            allPriorities.firstOrNull().orEmpty(),
                            allWins,
                            allPriorities.joinToString("\n")
                        )
                        onDismiss()
                    },
                    variant = UdayaButtonVariant.PRIMARY,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reflection_save_button")
                )
            }
        }
    }
}

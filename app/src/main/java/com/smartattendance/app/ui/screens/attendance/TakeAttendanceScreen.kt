package com.smartattendance.app.ui.screens.attendance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartattendance.app.core.DateUtils
import com.smartattendance.app.data.local.db.entity.StudentEntity
import com.smartattendance.app.domain.model.AttendanceStatus
import com.smartattendance.app.ui.components.AnimatedCounter
import com.smartattendance.app.ui.components.AnimatedFeedbackBanner
import com.smartattendance.app.ui.components.AppTopBar
import com.smartattendance.app.ui.components.CompactSearchBar
import com.smartattendance.app.ui.components.pressScale
import com.smartattendance.app.ui.screens.export.ExportOptionsDialog
import com.smartattendance.app.ui.theme.BlueLight
import com.smartattendance.app.ui.theme.BluePrimary
import com.smartattendance.app.ui.theme.StatusAbsent
import com.smartattendance.app.ui.theme.StatusAbsentBg
import com.smartattendance.app.ui.theme.StatusLeave
import com.smartattendance.app.ui.theme.StatusLeaveBg
import com.smartattendance.app.ui.theme.StatusPresent
import com.smartattendance.app.ui.theme.StatusPresentBg

@Composable
fun TakeAttendanceScreen(
    onBack: () -> Unit,
    onSavedDone: () -> Unit,
    viewModel: TakeAttendanceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var showExportDialog by remember { mutableStateOf(false) }
    var showTopicInput by remember { mutableStateOf(false) }

    LaunchedEffect(state.scrollToStudentId) {
        val targetId = state.scrollToStudentId ?: return@LaunchedEffect
        val idx = state.filteredStudents.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            listState.animateScrollToItem(idx)
        }
        viewModel.clearScrollTarget()
    }

    if (state.showSummaryDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissSummaryDialog() },
            title = { Text("Confirm Attendance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Total Students: ${state.totalCount}")
                    Text("Present (P): ${state.presentCount}", color = StatusPresent, fontWeight = FontWeight.SemiBold)
                    Text("Absent (A): ${state.absentCount}", color = StatusAbsent, fontWeight = FontWeight.SemiBold)
                    Text("Leave (L): ${state.leaveCount}", color = StatusLeave, fontWeight = FontWeight.SemiBold)
                    if (state.topic.isNotBlank()) {
                        Text("Topic: ${state.topic}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmSave() },
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                ) {
                    Text("Save Attendance")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissSummaryDialog() }) {
                    Text("Review")
                }
            }
        )
    }

    if (state.savedSessionId != null) {
        if (showExportDialog) {
            ExportOptionsDialog(
                sessionId = state.savedSessionId,
                subjectId = viewModel.subjectIdValue,
                onDismiss = {
                    showExportDialog = false
                    onSavedDone()
                }
            )
        } else {
            AlertDialog(
                onDismissRequest = onSavedDone,
                title = { Text("Attendance Saved") },
                text = { Text("Attendance saved. Export or share it now?") },
                confirmButton = {
                    Button(
                        onClick = { showExportDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                    ) { Text("Export / Share") }
                },
                dismissButton = {
                    TextButton(onClick = onSavedDone) { Text("Done") }
                }
            )
        }
    }

    val headerSubtitle = remember(state.header, state.date, state.lectureNumber, state.loadedFromDraft) {
        state.header?.let { h ->
            val sec = if (h.section.isBlank()) "" else " (${h.section})"
            "${h.subjectName} • ${h.programName} Sem ${h.semesterNumber}$sec • L#${state.lectureNumber}" +
                (if (state.loadedFromDraft) " • Draft" else "")
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (state.isEditingExisting) "Edit Attendance" else "Take Attendance",
                subtitle = headerSubtitle,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showTopicInput = !showTopicInput }) {
                        Icon(Icons.Outlined.EditNote, contentDescription = "Lecture Topic", tint = Color.White)
                    }
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = state.canUndo
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = "Undo",
                            tint = if (state.canUndo) Color.White else Color.White.copy(alpha = 0.4f)
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Smooth Marking Progress Bar
            val progressTarget = if (state.totalCount > 0) {
                (state.totalCount - state.unmarkedCount).toFloat() / state.totalCount.toFloat()
            } else 0f
            val animatedProgress by animateFloatAsState(
                targetValue = progressTarget,
                animationSpec = tween(220),
                label = "markingProgress"
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = StatusPresent,
                trackColor = BlueLight
            )

            // Compact Metadata Strip
            state.header?.let { h ->
                Surface(color = BlueLight.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${h.teacherName} • ${DateUtils.formatDisplayDate(state.date)}" +
                            (if (state.topic.isNotBlank() && !showTopicInput) " • Topic: ${state.topic}" else ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = BluePrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = showTopicInput,
                enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
            ) {
                OutlinedTextField(
                    value = state.topic,
                    onValueChange = viewModel::updateTopic,
                    label = { Text("Lecture Topic / Notes (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            // Interactive Counts & Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CountFilterChip(
                    label = "All",
                    count = state.totalCount,
                    color = BluePrimary,
                    selected = state.statusFilter == AttendanceFilter.ALL,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                CountFilterChip(
                    label = "P",
                    count = state.presentCount,
                    color = StatusPresent,
                    selected = state.statusFilter == AttendanceFilter.PRESENT,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.PRESENT) },
                    modifier = Modifier.weight(1f)
                )
                CountFilterChip(
                    label = "A",
                    count = state.absentCount,
                    color = StatusAbsent,
                    selected = state.statusFilter == AttendanceFilter.ABSENT,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.ABSENT) },
                    modifier = Modifier.weight(1f)
                )
                CountFilterChip(
                    label = "L",
                    count = state.leaveCount,
                    color = StatusLeave,
                    selected = state.statusFilter == AttendanceFilter.LEAVE,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.LEAVE) },
                    modifier = Modifier.weight(1f)
                )
                CountFilterChip(
                    label = "Left",
                    count = state.unmarkedCount,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = state.statusFilter == AttendanceFilter.UNMARKED,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.UNMARKED) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Sleek Search & Bulk Action Row
            CompactSearchBar(
                query = state.searchQuery,
                onQueryChange = viewModel::updateSearchQuery,
                placeholder = "Search roll number or student name",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { viewModel.markAllPresent() },
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("All P", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { viewModel.markAllAbsent() },
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Text("All A", style = MaterialTheme.typography.labelMedium, color = StatusAbsent)
                }
                OutlinedButton(
                    onClick = { viewModel.clearAllMarks() },
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                }
                val saveInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = { viewModel.requestSave() },
                    interactionSource = saveInteraction,
                    modifier = Modifier
                        .pressScale(saveInteraction, 0.97f)
                        .weight(1f)
                        .height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Text(
                        text = "Save (${state.totalCount - state.unmarkedCount}/${state.totalCount})",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }

            AnimatedFeedbackBanner(
                message = state.errorMessage,
                isError = true,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )

            // Smooth Flat-Bordered Student List (zero elevation jank)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = state.filteredStudents,
                    key = { it.id },
                    contentType = { "student_mark_row" }
                ) { student ->
                    val status = state.marks[student.id]
                    val showUnmarkedHighlight = state.highlightUnmarked && status == null
                    StudentMarkingRow(
                        student = student,
                        status = status,
                        showUnmarkedHighlight = showUnmarkedHighlight,
                        onMark = { newStatus -> viewModel.markStudent(student.id, newStatus) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentMarkingRow(
    student: StudentEntity,
    status: AttendanceStatus?,
    showUnmarkedHighlight: Boolean,
    onMark: (AttendanceStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            showUnmarkedHighlight -> StatusAbsent
            status == AttendanceStatus.PRESENT -> StatusPresent.copy(alpha = 0.28f)
            status == AttendanceStatus.ABSENT -> StatusAbsent.copy(alpha = 0.28f)
            status == AttendanceStatus.LEAVE -> StatusLeave.copy(alpha = 0.28f)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        },
        animationSpec = tween(160),
        label = "rowBorder"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (showUnmarkedHighlight) 1.4.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.rollNumber,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = BluePrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                StatusToggleButton(
                    label = "P",
                    selected = status == AttendanceStatus.PRESENT,
                    activeColor = StatusPresent,
                    activeBg = StatusPresentBg,
                    onClick = { onMark(AttendanceStatus.PRESENT) }
                )
                StatusToggleButton(
                    label = "A",
                    selected = status == AttendanceStatus.ABSENT,
                    activeColor = StatusAbsent,
                    activeBg = StatusAbsentBg,
                    onClick = { onMark(AttendanceStatus.ABSENT) }
                )
                StatusToggleButton(
                    label = "L",
                    selected = status == AttendanceStatus.LEAVE,
                    activeColor = StatusLeave,
                    activeBg = StatusLeaveBg,
                    onClick = { onMark(AttendanceStatus.LEAVE) }
                )
            }
        }
    }
}

@Composable
private fun CountFilterChip(
    label: String,
    count: Int,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        animationSpec = tween(160),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        animationSpec = tween(160),
        label = "chipBorder"
    )

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.3.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedCounter(
                count = count,
                style = MaterialTheme.typography.labelLarge,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusToggleButton(
    label: String,
    selected: Boolean,
    activeColor: Color,
    activeBg: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) activeColor else activeBg.copy(alpha = 0.55f),
        animationSpec = tween(140),
        label = "toggleBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else activeColor,
        animationSpec = tween(140),
        label = "toggleFg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) activeColor else activeColor.copy(alpha = 0.3f),
        animationSpec = tween(140),
        label = "toggleBorder"
    )

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier
            .pressScale(interaction, 0.90f)
            .size(width = 38.dp, height = 34.dp),
        shape = RoundedCornerShape(9.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

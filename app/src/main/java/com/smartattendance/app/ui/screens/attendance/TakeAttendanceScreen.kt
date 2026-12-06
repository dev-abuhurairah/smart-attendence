package com.smartattendance.app.ui.screens.attendance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartattendance.app.core.DateUtils
import com.smartattendance.app.domain.model.AttendanceStatus
import com.smartattendance.app.ui.components.AnimatedCounter
import com.smartattendance.app.ui.components.AnimatedFeedbackBanner
import com.smartattendance.app.ui.components.AppTopBar
import com.smartattendance.app.ui.components.CompactSearchBar
import com.smartattendance.app.ui.screens.export.ExportOptionsDialog
import com.smartattendance.app.ui.theme.AppSemanticColors
import com.smartattendance.app.ui.theme.AppTheme
import com.smartattendance.app.ui.theme.BluePrimary

@Composable
fun TakeAttendanceScreen(
    onBack: () -> Unit,
    onSavedDone: () -> Unit,
    viewModel: TakeAttendanceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = AppTheme.colors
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
                    Text("Present (P): ${state.presentCount}", color = colors.present, fontWeight = FontWeight.SemiBold)
                    Text("Absent (A): ${state.absentCount}", color = colors.absent, fontWeight = FontWeight.SemiBold)
                    Text("Leave (L): ${state.leaveCount}", color = colors.leave, fontWeight = FontWeight.SemiBold)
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
        },
        bottomBar = {
            if (!state.isLoading) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Marked ${state.totalCount - state.unmarkedCount} of ${state.totalCount}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (state.unmarkedCount == 0) "Ready to save" else "${state.unmarkedCount} remaining",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.unmarkedCount == 0) colors.present else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { viewModel.requestSave() },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BluePrimary,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Attendance", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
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
                animationSpec = tween(180),
                label = "markingProgress"
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = colors.present,
                trackColor = colors.primaryTint
            )

            // Compact Metadata & Bulk Pills Row
            state.header?.let { h ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.primaryTint.copy(alpha = 0.65f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${h.teacherName} • ${DateUtils.formatDisplayDate(state.date)}" +
                            (if (state.topic.isNotBlank() && !showTopicInput) " • ${state.topic}" else ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            AnimatedVisibility(
                visible = showTopicInput,
                enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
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

            // Interactive Filter & Count Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CountFilterChip(
                    label = "All",
                    count = state.totalCount,
                    color = colors.primaryText,
                    selected = state.statusFilter == AttendanceFilter.ALL,
                    borderColor = colors.borderSubtle,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.ALL) },
                    modifier = Modifier.weight(1f)
                )
                CountFilterChip(
                    label = "P",
                    count = state.presentCount,
                    color = colors.present,
                    selected = state.statusFilter == AttendanceFilter.PRESENT,
                    borderColor = colors.borderSubtle,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.PRESENT) },
                    modifier = Modifier.weight(1f)
                )
                CountFilterChip(
                    label = "A",
                    count = state.absentCount,
                    color = colors.absent,
                    selected = state.statusFilter == AttendanceFilter.ABSENT,
                    borderColor = colors.borderSubtle,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.ABSENT) },
                    modifier = Modifier.weight(1f)
                )
                CountFilterChip(
                    label = "L",
                    count = state.leaveCount,
                    color = colors.leave,
                    selected = state.statusFilter == AttendanceFilter.LEAVE,
                    borderColor = colors.borderSubtle,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.LEAVE) },
                    modifier = Modifier.weight(1f)
                )
                CountFilterChip(
                    label = "Left",
                    count = state.unmarkedCount,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = state.statusFilter == AttendanceFilter.UNMARKED,
                    borderColor = colors.borderSubtle,
                    onClick = { viewModel.updateStatusFilter(AttendanceFilter.UNMARKED) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Search + Quick Bulk Pills on One Clean Line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactSearchBar(
                    query = state.searchQuery,
                    onQueryChange = viewModel::updateSearchQuery,
                    placeholder = "Search roll or name",
                    modifier = Modifier.weight(1f)
                )
                QuickBulkPill(
                    label = "All P",
                    icon = Icons.Outlined.DoneAll,
                    fg = colors.present,
                    bg = colors.presentBg,
                    onClick = viewModel::markAllPresent
                )
                QuickBulkPill(
                    label = "All A",
                    icon = null,
                    fg = colors.absent,
                    bg = colors.absentBg,
                    onClick = viewModel::markAllAbsent
                )
                QuickBulkPill(
                    label = "Clear",
                    icon = Icons.Outlined.Close,
                    fg = MaterialTheme.colorScheme.onSurfaceVariant,
                    bg = colors.mutedSurface,
                    onClick = viewModel::clearAllMarks
                )
            }

            AnimatedFeedbackBanner(
                message = state.errorMessage,
                isError = true,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )

            // High-Performance Student List (1-row recomposition, zero scroll allocs)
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
                    val highlight = state.highlightUnmarked && status == null
                    StudentMarkingRow(
                        studentId = student.id,
                        rollNumber = student.rollNumber,
                        studentName = student.name,
                        status = status,
                        highlightUnmarked = highlight,
                        colors = colors,
                        onMark = viewModel::markStudent
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentMarkingRow(
    studentId: Long,
    rollNumber: String,
    studentName: String,
    status: AttendanceStatus?,
    highlightUnmarked: Boolean,
    colors: AppSemanticColors,
    onMark: (Long, AttendanceStatus) -> Unit
) {
    val borderColor = when {
        highlightUnmarked -> colors.absent
        status == AttendanceStatus.PRESENT -> colors.present.copy(alpha = 0.25f)
        status == AttendanceStatus.ABSENT -> colors.absent.copy(alpha = 0.25f)
        status == AttendanceStatus.LEAVE -> colors.leave.copy(alpha = 0.25f)
        else -> colors.borderSubtle
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (highlightUnmarked) 1.4.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rollNumber,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = colors.primaryText,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = studentName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                StatusToggleButton(
                    label = "P",
                    selected = status == AttendanceStatus.PRESENT,
                    activeColor = colors.present,
                    activeBg = colors.presentBg,
                    onClick = { onMark(studentId, AttendanceStatus.PRESENT) }
                )
                StatusToggleButton(
                    label = "A",
                    selected = status == AttendanceStatus.ABSENT,
                    activeColor = colors.absent,
                    activeBg = colors.absentBg,
                    onClick = { onMark(studentId, AttendanceStatus.ABSENT) }
                )
                StatusToggleButton(
                    label = "L",
                    selected = status == AttendanceStatus.LEAVE,
                    activeColor = colors.leave,
                    activeBg = colors.leaveBg,
                    onClick = { onMark(studentId, AttendanceStatus.LEAVE) }
                )
            }
        }
    }
}

@Composable
private fun QuickBulkPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    fg: Color,
    bg: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(42.dp),
        shape = RoundedCornerShape(11.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CountFilterChip(
    label: String,
    count: Int,
    color: Color,
    selected: Boolean,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 1.3.dp else 1.dp, if (selected) color else borderColor)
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
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = Modifier
            .size(width = 38.dp, height = 34.dp)
            .clip(shape)
            .background(if (selected) activeColor else activeBg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else activeColor
        )
    }
}

package com.smartattendance.app.ui.screens.attendance

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.smartattendance.app.domain.model.AttendanceStatus
import com.smartattendance.app.ui.screens.export.ExportOptionsDialog
import com.smartattendance.app.ui.theme.BlueLight
import com.smartattendance.app.ui.theme.BluePrimary
import com.smartattendance.app.ui.theme.StatusAbsent
import com.smartattendance.app.ui.theme.StatusAbsentBg
import com.smartattendance.app.ui.theme.StatusLeave
import com.smartattendance.app.ui.theme.StatusLeaveBg
import com.smartattendance.app.ui.theme.StatusPresent
import com.smartattendance.app.ui.theme.StatusPresentBg

@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (state.isEditingExisting) "Edit Attendance" else "Take Attendance",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BluePrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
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
            // Compact Session Header
            state.header?.let { h ->
                Surface(color = BlueLight, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        val sec = if (h.section.isBlank()) "" else " (${h.section})"
                        Text(
                            text = "${h.subjectName} • ${h.programName} Sem ${h.semesterNumber}$sec",
                            style = MaterialTheme.typography.labelLarge,
                            color = BluePrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${h.teacherName} • ${DateUtils.formatDisplayDate(state.date)} • L#${state.lectureNumber}" +
                                (if (state.loadedFromDraft) " (Draft)" else "") +
                                (if (state.topic.isNotBlank() && !showTopicInput) " • ${state.topic}" else ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (showTopicInput) {
                OutlinedTextField(
                    value = state.topic,
                    onValueChange = viewModel::updateTopic,
                    label = { Text("Lecture Topic / Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            // Interactive Counts & Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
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

            // Compact Search + Bulk Actions + Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::updateSearchQuery,
                    placeholder = { Text("Search roll / name", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = if (state.searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.markAllPresent() },
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("All P", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { viewModel.markAllAbsent() },
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Text("All A", style = MaterialTheme.typography.labelMedium, color = StatusAbsent)
                }
                OutlinedButton(
                    onClick = { viewModel.clearAllMarks() },
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = { viewModel.requestSave() },
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BluePrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Text("Save (${state.totalCount - state.unmarkedCount}/${state.totalCount})", style = MaterialTheme.typography.labelMedium)
                }
            }

            state.errorMessage?.let { msg ->
                Surface(
                    color = StatusAbsentBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = msg,
                        color = StatusAbsent,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Compact Dense Student List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(state.filteredStudents, key = { it.id }) { student ->
                    val status = state.marks[student.id]
                    val showUnmarkedHighlight = state.highlightUnmarked && status == null
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = if (showUnmarkedHighlight) BorderStroke(1.3.dp, StatusAbsent) else null,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.rollNumber,
                                    style = MaterialTheme.typography.labelMedium,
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
                            Spacer(modifier = Modifier.width(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                StatusToggleButton(
                                    label = "P",
                                    selected = status == AttendanceStatus.PRESENT,
                                    activeColor = StatusPresent,
                                    activeBg = StatusPresentBg,
                                    onClick = { viewModel.markStudent(student.id, AttendanceStatus.PRESENT) }
                                )
                                StatusToggleButton(
                                    label = "A",
                                    selected = status == AttendanceStatus.ABSENT,
                                    activeColor = StatusAbsent,
                                    activeBg = StatusAbsentBg,
                                    onClick = { viewModel.markStudent(student.id, AttendanceStatus.ABSENT) }
                                )
                                StatusToggleButton(
                                    label = "L",
                                    selected = status == AttendanceStatus.LEAVE,
                                    activeColor = StatusLeave,
                                    activeBg = StatusLeaveBg,
                                    onClick = { viewModel.markStudent(student.id, AttendanceStatus.LEAVE) }
                                )
                            }
                        }
                    }
                }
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
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = if (selected) BorderStroke(1.2.dp, color) else null
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = color,
                fontWeight = FontWeight.Bold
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
    Surface(
        onClick = onClick,
        modifier = Modifier.size(width = 38.dp, height = 34.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) activeColor else activeBg.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, if (selected) activeColor else activeColor.copy(alpha = 0.35f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else activeColor
            )
        }
    }
}

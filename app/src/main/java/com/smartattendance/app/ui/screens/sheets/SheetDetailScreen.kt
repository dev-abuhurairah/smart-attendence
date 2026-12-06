package com.smartattendance.app.ui.screens.sheets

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.input.KeyboardType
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetDetailScreen(
    onBack: () -> Unit,
    onEditSheet: (subjectId: Long, date: String, lectureNumber: Int) -> Unit,
    viewModel: SheetDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showExportInfo by remember { mutableStateOf(false) }
    var showEditMetaDialog by remember { mutableStateOf(false) }
    var showAddStudentDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) onBack()
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Attendance Sheet?") },
            text = { Text("This permanently deletes this lecture's attendance sheet. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteSheet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showExportInfo) {
        state.summary?.let { s ->
            ExportOptionsDialog(
                sessionId = s.sessionId,
                subjectId = s.subjectId,
                onDismiss = { showExportInfo = false }
            )
        }
    }

    if (showEditMetaDialog) {
        state.summary?.let { s ->
            var date by remember(s) { mutableStateOf(s.date) }
            var lectureText by remember(s) { mutableStateOf(s.lectureNumber.toString()) }
            var teacher by remember(s) { mutableStateOf(s.teacherNameSnapshot) }
            var topic by remember(s) { mutableStateOf(s.topic) }
            var showDatePicker by remember { mutableStateOf(false) }

            if (showDatePicker) {
                val todayMillis = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                val initialMillis = runCatching {
                    LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                }.getOrDefault(todayMillis)
                val pickerState = rememberDatePickerState(
                    initialSelectedDateMillis = initialMillis,
                    selectableDates = object : SelectableDates {
                        override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
                    }
                )
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        TextButton(onClick = {
                            pickerState.selectedDateMillis?.let { millis ->
                                date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                            }
                            showDatePicker = false
                        }) { Text("OK") }
                    },
                    dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
                ) { DatePicker(state = pickerState) }
            }

            AlertDialog(
                onDismissRequest = { showEditMetaDialog = false },
                title = { Text("Edit Sheet Details") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Date: ${DateUtils.formatDisplayDate(date)}")
                        }
                        OutlinedTextField(
                            value = lectureText,
                            onValueChange = { lectureText = it.filter(Char::isDigit) },
                            label = { Text("Lecture #") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = teacher,
                            onValueChange = { teacher = it },
                            label = { Text("Teacher Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it },
                            label = { Text("Lecture Topic / Notes (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    val lecNum = lectureText.toIntOrNull() ?: 0
                    Button(
                        enabled = lecNum > 0 && teacher.isNotBlank(),
                        onClick = {
                            viewModel.updateSessionMetadata(date, lecNum, teacher, topic)
                            showEditMetaDialog = false
                        }
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showEditMetaDialog = false }) { Text("Cancel") }
                }
            )
        }
    }

    if (showAddStudentDialog) {
        AlertDialog(
            onDismissRequest = { showAddStudentDialog = false },
            title = { Text("Add Missing Students") },
            text = {
                if (state.missingStudents.isEmpty()) {
                    Text("All active students in this semester are already marked in this sheet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.missingStudents, key = { it.id }) { st ->
                            Card(shape = RoundedCornerShape(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(st.rollNumber, style = MaterialTheme.typography.labelMedium, color = BluePrimary, fontWeight = FontWeight.Bold)
                                        Text(st.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        InlinePill("P", false, StatusPresent, StatusPresentBg) {
                                            viewModel.updateRecordStatus(st.id, AttendanceStatus.PRESENT)
                                        }
                                        InlinePill("A", false, StatusAbsent, StatusAbsentBg) {
                                            viewModel.updateRecordStatus(st.id, AttendanceStatus.ABSENT)
                                        }
                                        InlinePill("L", false, StatusLeave, StatusLeaveBg) {
                                            viewModel.updateRecordStatus(st.id, AttendanceStatus.LEAVE)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddStudentDialog = false }) { Text("Close") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sheet Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    state.summary?.let { s ->
                        IconButton(onClick = {
                            viewModel.loadMissingStudents()
                            showAddStudentDialog = true
                        }) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = "Add Missing Student", tint = Color.White)
                        }
                        IconButton(onClick = { showEditMetaDialog = true }) {
                            Icon(Icons.Outlined.EditNote, contentDescription = "Edit Sheet Details", tint = Color.White)
                        }
                        IconButton(onClick = { onEditSheet(s.subjectId, s.date, s.lectureNumber) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Full Marking Screen", tint = Color.White)
                        }
                        IconButton(onClick = { showExportInfo = true }) {
                            Icon(Icons.Outlined.IosShare, contentDescription = "Export/Share", tint = Color.White)
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = Color.White)
                        }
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

        val summary = state.summary
        if (summary == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Attendance sheet not found.")
            }
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Surface(color = BlueLight, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    val sec = if (summary.section.isBlank()) "" else " (${summary.section})"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${summary.subjectName} — L#${summary.lectureNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            color = BluePrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "P:${summary.presentCount} A:${summary.absentCount} L:${summary.leaveCount}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = BluePrimary
                        )
                    }
                    Text(
                        "${summary.programName} • Sem ${summary.semesterNumber}$sec • ${summary.teacherNameSnapshot}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "${DateUtils.formatDisplayDate(summary.date)} • Edited ${DateUtils.formatDateTime(summary.updatedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (summary.topic.isNotBlank()) {
                        Text(
                            "Topic: ${summary.topic}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BluePrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            state.errorMessage?.let { msg ->
                Surface(color = StatusAbsentBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, color = StatusAbsent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.clearFeedback() }) { Text("OK") }
                    }
                }
            }
            state.statusMessage?.let { msg ->
                Surface(color = StatusPresentBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, color = StatusPresent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.clearFeedback() }) { Text("OK") }
                    }
                }
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = { Text("Search student (tap P/A/L to quick-edit)", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (state.searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                } else null,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(state.records, key = { it.studentId }) { rec ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.rollNumber,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BluePrimary
                                )
                                Text(
                                    text = rec.studentName + if (rec.isArchived) " (Archived)" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                InlinePill(
                                    label = "P",
                                    selected = rec.status == AttendanceStatus.PRESENT,
                                    fg = StatusPresent,
                                    bg = StatusPresentBg
                                ) { viewModel.updateRecordStatus(rec.studentId, AttendanceStatus.PRESENT) }
                                InlinePill(
                                    label = "A",
                                    selected = rec.status == AttendanceStatus.ABSENT,
                                    fg = StatusAbsent,
                                    bg = StatusAbsentBg
                                ) { viewModel.updateRecordStatus(rec.studentId, AttendanceStatus.ABSENT) }
                                InlinePill(
                                    label = "L",
                                    selected = rec.status == AttendanceStatus.LEAVE,
                                    fg = StatusLeave,
                                    bg = StatusLeaveBg
                                ) { viewModel.updateRecordStatus(rec.studentId, AttendanceStatus.LEAVE) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlinePill(
    label: String,
    selected: Boolean,
    fg: Color,
    bg: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(width = 34.dp, height = 30.dp),
        shape = RoundedCornerShape(7.dp),
        color = if (selected) fg else bg.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, if (selected) fg else fg.copy(alpha = 0.35f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else fg
            )
        }
    }
}

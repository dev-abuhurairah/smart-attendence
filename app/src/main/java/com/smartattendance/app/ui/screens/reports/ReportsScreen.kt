package com.smartattendance.app.ui.screens.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartattendance.app.core.DateUtils
import com.smartattendance.app.data.local.db.entity.ExportHistoryEntity
import com.smartattendance.app.data.repository.ReportQuery
import com.smartattendance.app.data.repository.ReportType
import com.smartattendance.app.data.repository.StudentDrillDown
import com.smartattendance.app.domain.model.AttendanceStatus
import com.smartattendance.app.export.ExportFormat
import com.smartattendance.app.ui.components.AnimatedFeedbackBanner
import com.smartattendance.app.ui.components.AppTopBar
import com.smartattendance.app.ui.components.CompactSearchBar
import com.smartattendance.app.ui.theme.AppTheme
import com.smartattendance.app.ui.theme.BlueLight
import com.smartattendance.app.ui.theme.BluePrimary
import com.smartattendance.app.ui.theme.StatusAbsent
import com.smartattendance.app.ui.theme.StatusAbsentBg
import com.smartattendance.app.ui.theme.StatusLeave
import com.smartattendance.app.ui.theme.StatusLeaveBg
import com.smartattendance.app.ui.theme.StatusPresent
import com.smartattendance.app.ui.theme.StatusPresentBg
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    onBack: () -> Unit,
    viewModel: ReportsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showExportMenu by remember { mutableStateOf(false) }
    var pendingRemoveEntry by remember { mutableStateOf<ExportHistoryEntity?>(null) }

    val createXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.XLSX.mimeType)
    ) { uri -> if (uri != null) viewModel.onSafTargetSelected(uri) else viewModel.clearPendingSaf() }

    val createPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFormat.PDF.mimeType)
    ) { uri -> if (uri != null) viewModel.onSafTargetSelected(uri) else viewModel.clearPendingSaf() }

    val openTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) viewModel.onSafTargetSelected(uri) else viewModel.clearPendingSaf() }

    LaunchedEffect(state.pendingSafBundle) {
        val bundle = state.pendingSafBundle ?: return@LaunchedEffect
        when (bundle.format) {
            ExportFormat.XLSX -> createXlsxLauncher.launch(bundle.suggestedName)
            ExportFormat.PDF -> createPdfLauncher.launch(bundle.suggestedName)
            ExportFormat.PNG -> openTreeLauncher.launch(null)
        }
    }

    state.studentDrillDown?.let { detail ->
        StudentDrillDownDialog(
            detail = detail,
            onDismiss = { viewModel.closeStudentDrillDown() }
        )
    }

    if (showExportMenu) {
        AlertDialog(
            onDismissRequest = { showExportMenu = false },
            title = { Text("Export Report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        Button(
                            onClick = {
                                showExportMenu = false
                                viewModel.exportCurrentReport(fmt)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                        ) {
                            Text("Export as ${fmt.label}")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportMenu = false }) { Text("Cancel") }
            }
        )
    }

    pendingRemoveEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingRemoveEntry = null },
            title = { Text("Remove from History?") },
            text = { Text("Remove '${entry.fileName}' from the list? Your attendance data will NOT be deleted.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeHistoryEntry(entry.id)
                        pendingRemoveEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent)
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveEntry = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Reports & Exports",
                onBack = onBack,
                actions = {
                    if (selectedTab == 0 && state.summary?.rows?.any { it.isLowAttendance } == true) {
                        IconButton(onClick = { viewModel.shareLowAttendanceList(context) }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share Low % List", tint = Color.White)
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Analytics") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Exports (${state.exportHistory.size})") })
            }

            AnimatedFeedbackBanner(
                message = state.errorMessage,
                isError = true,
                onDismiss = { viewModel.clearMessages() },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            AnimatedFeedbackBanner(
                message = state.statusMessage,
                isError = false,
                onDismiss = { viewModel.clearMessages() },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )

            if (state.isExporting) {
                Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(tween(180)).togetherWith(fadeOut(tween(140)))
                },
                label = "reportsTab",
                modifier = Modifier.weight(1f)
            ) { tab ->
                if (tab == 0) {
                    AnalyticsTab(
                        state = state,
                        onQueryChange = viewModel::updateQuery,
                        onExportClick = { showExportMenu = true },
                        onStudentClick = { studentId -> viewModel.openStudentDrillDown(studentId) }
                    )
                } else {
                    ExportHistoryTab(
                        items = state.exportHistory,
                        onOpen = { viewModel.openExportedFile(context, it) },
                        onShare = { viewModel.shareExportedFile(context, it) },
                        onRecreate = { viewModel.recreateHistoryEntry(it) },
                        onRemove = { pendingRemoveEntry = it }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnalyticsTab(
    state: ReportsUiState,
    onQueryChange: ((ReportQuery) -> ReportQuery) -> Unit,
    onExportClick: () -> Unit,
    onStudentClick: (Long) -> Unit
) {
    val summary = state.summary
    val colors = AppTheme.colors
    var pickingDaily by remember { mutableStateOf(false) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }
    var showScopeFilters by rememberSaveable { mutableStateOf(false) }
    val activeFilterCount = listOf(
        state.query.programName,
        state.query.semesterLabel,
        state.query.subjectName
    ).count { it != null }

    if (pickingDaily || pickingStart || pickingEnd) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = {
                pickingDaily = false
                pickingStart = false
                pickingEnd = false
            },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val iso = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        onQueryChange { q ->
                            when {
                                pickingDaily -> q.copy(dailyDate = iso)
                                pickingStart -> q.copy(startDate = iso)
                                else -> q.copy(endDate = iso)
                            }
                        }
                    }
                    pickingDaily = false
                    pickingStart = false
                    pickingEnd = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pickingDaily = false
                    pickingStart = false
                    pickingEnd = false
                }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReportType.entries.forEach { type ->
                    FilterChip(
                        selected = state.query.type == type,
                        onClick = { onQueryChange { it.copy(type = type) } },
                        label = { Text(type.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        if (state.query.type == ReportType.DAILY) {
            item {
                OutlinedButton(
                    onClick = { pickingDaily = true },
                    modifier = Modifier.fillMaxWidth().height(38.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Date: ${DateUtils.formatDisplayDate(state.query.dailyDate)}", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else if (state.query.type == ReportType.CUSTOM_RANGE) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { pickingStart = true },
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("From: ${state.query.startDate}", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { pickingEnd = true },
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("To: ${state.query.endDate}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item(contentType = "search_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactSearchBar(
                    query = state.query.searchQuery,
                    onQueryChange = { q -> onQueryChange { it.copy(searchQuery = q) } },
                    placeholder = "Search name, roll, subject",
                    modifier = Modifier.weight(1f)
                )
                if (summary != null && summary.availablePrograms.isNotEmpty()) {
                    FilterChip(
                        selected = showScopeFilters || activeFilterCount > 0,
                        onClick = { showScopeFilters = !showScopeFilters },
                        leadingIcon = {
                            Icon(Icons.Outlined.FilterList, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(
                                if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
                FilterChip(
                    selected = state.query.lowAttendanceOnly,
                    onClick = { onQueryChange { it.copy(lowAttendanceOnly = !it.lowAttendanceOnly) } },
                    label = { Text("Low", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        if (summary != null) {
            item(contentType = "scope_filters") {
                AnimatedVisibility(
                    visible = showScopeFilters,
                    enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (summary.availablePrograms.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = state.query.programName == null,
                                    onClick = { onQueryChange { it.copy(programName = null, semesterLabel = null, subjectName = null) } },
                                    label = { Text("All Programs", style = MaterialTheme.typography.labelSmall) }
                                )
                                summary.availablePrograms.forEach { prog ->
                                    FilterChip(
                                        selected = state.query.programName == prog,
                                        onClick = {
                                            onQueryChange {
                                                val next = if (it.programName == prog) null else prog
                                                it.copy(programName = next, semesterLabel = null, subjectName = null)
                                            }
                                        },
                                        label = { Text(prog, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        if (summary.availableSemesters.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = state.query.semesterLabel == null,
                                    onClick = { onQueryChange { it.copy(semesterLabel = null, subjectName = null) } },
                                    label = { Text("All Semesters", style = MaterialTheme.typography.labelSmall) }
                                )
                                summary.availableSemesters.forEach { sem ->
                                    FilterChip(
                                        selected = state.query.semesterLabel == sem,
                                        onClick = {
                                            onQueryChange {
                                                val next = if (it.semesterLabel == sem) null else sem
                                                it.copy(semesterLabel = next, subjectName = null)
                                            }
                                        },
                                        label = { Text(sem, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        if (summary.availableSubjects.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = state.query.subjectName == null,
                                    onClick = { onQueryChange { it.copy(subjectName = null) } },
                                    label = { Text("All Subjects", style = MaterialTheme.typography.labelSmall) }
                                )
                                summary.availableSubjects.forEach { sub ->
                                    FilterChip(
                                        selected = state.query.subjectName == sub,
                                        onClick = {
                                            onQueryChange {
                                                it.copy(subjectName = if (it.subjectName == sub) null else sub)
                                            }
                                        },
                                        label = { Text(sub, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(color = colors.primaryTint, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "P=${summary.totalPresent}  A=${summary.totalAbsent}  L=${summary.totalLeave}  •  ${summary.overallPercentageLabel}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.primaryText
                            )
                            Text(
                                text = "${summary.activeRuleLabel} • Low < ${summary.threshold}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onExportClick,
                            modifier = Modifier.height(34.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BluePrimary)
                        ) {
                            Text("Export", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (summary.rows.isEmpty()) {
                item(contentType = "empty_report") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No Saved Attendance", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "No saved attendance matches this report filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = summary.rows,
                    key = { "${it.primaryLabel}_${it.secondaryLabel}_${it.studentId ?: 0L}" },
                    contentType = { "report_row" }
                ) { row ->
                    val clickableModifier = if (row.studentId != null) {
                        Modifier.clickable { onStudentClick(row.studentId) }
                    } else {
                        Modifier
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(clickableModifier),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (row.isLowAttendance) colors.absent.copy(alpha = 0.65f)
                            else colors.borderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    row.primaryLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${row.secondaryLabel} • P:${row.presentCount} A:${row.absentCount} L:${row.leaveCount}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = if (row.isLowAttendance) colors.absentBg else colors.presentBg,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = row.percentageLabel,
                                    color = if (row.isLowAttendance) colors.absent else colors.present,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
private fun StudentDrillDownDialog(
    detail: StudentDrillDown,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("${detail.rollNumber} — ${detail.studentName}", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${detail.programAndSemester} • Overall ${detail.overallPercentageLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (detail.isLowAttendance) StatusAbsent else StatusPresent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Text("Subject Breakdown", style = MaterialTheme.typography.labelLarge, color = BluePrimary)
                }
                items(detail.subjects) { sub ->
                    Surface(
                        color = if (sub.isLowAttendance) StatusAbsentBg else BlueLight.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sub.subjectName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("P:${sub.presentCount} A:${sub.absentCount} L:${sub.leaveCount}", style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                sub.percentageLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (sub.isLowAttendance) StatusAbsent else StatusPresent
                            )
                        }
                    }
                }
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Lecture Timeline (${detail.timeline.size})", style = MaterialTheme.typography.labelLarge, color = BluePrimary)
                }
                items(detail.timeline) { entry ->
                    val (fg, bg) = when (entry.status) {
                        AttendanceStatus.PRESENT -> StatusPresent to StatusPresentBg
                        AttendanceStatus.ABSENT -> StatusAbsent to StatusAbsentBg
                        AttendanceStatus.LEAVE -> StatusLeave to StatusLeaveBg
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${DateUtils.formatDisplayDate(entry.date)} (L${entry.lectureNumber}) • ${entry.subjectName}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            val topicPart = if (entry.topic.isBlank()) "" else " • ${entry.topic}"
                            Text(
                                "${entry.teacherName}$topicPart",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                entry.status.code,
                                color = fg,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun ExportHistoryTab(
    items: List<ExportHistoryItemUi>,
    onOpen: (ExportHistoryEntity) -> Unit,
    onShare: (ExportHistoryEntity) -> Unit,
    onRecreate: (ExportHistoryEntity) -> Unit,
    onRemove: (ExportHistoryEntity) -> Unit
) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No Exported Files Yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Files you export as Excel, PDF, or PNG will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items, key = { it.entity.id }, contentType = { "export_history_row" }) { item ->
            val e = item.entity
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, AppTheme.colors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.fileName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${e.format} • ${e.mode} • ${e.programName} (${e.semesterLabel})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                DateUtils.formatDateTime(e.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!item.isAccessible) {
                            Surface(color = StatusAbsentBg, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "Missing",
                                    color = StatusAbsent,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (item.isAccessible) {
                            OutlinedButton(
                                onClick = { onOpen(e) },
                                modifier = Modifier.height(34.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open", style = MaterialTheme.typography.labelMedium)
                            }
                            if (!e.isTreeUri) {
                                OutlinedButton(
                                    onClick = { onShare(e) },
                                    modifier = Modifier.height(34.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp)
                                ) {
                                    Icon(Icons.Outlined.IosShare, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Share", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        } else {
                            Button(
                                onClick = { onRecreate(e) },
                                modifier = Modifier.height(34.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusLeave)
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Recreate", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        IconButton(onClick = { onRemove(e) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove from list", tint = StatusAbsent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

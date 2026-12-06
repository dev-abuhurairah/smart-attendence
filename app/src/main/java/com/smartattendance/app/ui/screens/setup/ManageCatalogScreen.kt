package com.smartattendance.app.ui.screens.setup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartattendance.app.data.local.db.entity.ProgramEntity
import com.smartattendance.app.data.local.db.entity.SemesterEntity
import com.smartattendance.app.data.local.db.entity.StudentEntity
import com.smartattendance.app.data.local.db.entity.SubjectEntity
import com.smartattendance.app.data.local.db.entity.TeacherEntity
import com.smartattendance.app.ui.theme.BluePrimary
import com.smartattendance.app.ui.theme.StatusAbsent
import com.smartattendance.app.ui.theme.StatusAbsentBg
import com.smartattendance.app.ui.theme.StatusPresent
import com.smartattendance.app.ui.theme.StatusPresentBg

private val catalogTabs = listOf("Programs", "Semesters", "Students", "Teachers", "Subjects")

private sealed interface PendingDelete {
    data class Program(val id: Long, val label: String) : PendingDelete
    data class Semester(val id: Long, val label: String, val step: Int = 1) : PendingDelete
    data class Student(val id: Long, val label: String, val step: Int = 1) : PendingDelete
    data class Teacher(val id: Long, val label: String) : PendingDelete
    data class Subject(val id: Long, val label: String, val step: Int = 1) : PendingDelete
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageCatalogScreen(
    onBack: () -> Unit,
    viewModel: ManageCatalogViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showArchived by rememberSaveable { mutableStateOf(true) }
    var filterSemesterId by rememberSaveable { mutableLongStateOf(0L) }

    var pendingDelete by remember { mutableStateOf<PendingDelete?>(null) }

    // Program add/edit
    var showProgramDialog by remember { mutableStateOf(false) }
    var editingProgram by remember { mutableStateOf<ProgramEntity?>(null) }

    // Semester add/edit
    var showSemesterDialog by remember { mutableStateOf(false) }
    var editingSemester by remember { mutableStateOf<SemesterEntity?>(null) }

    // Student add/edit + bulk paste/import
    var showStudentDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var showBulkStudentsDialog by remember { mutableStateOf(false) }

    // Teacher add/edit
    var showTeacherDialog by remember { mutableStateOf(false) }
    var editingTeacher by remember { mutableStateOf<TeacherEntity?>(null) }

    // Subject add/edit
    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }

    val importStudentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val targetSem = if (filterSemesterId != 0L) filterSemesterId else state.semesters.firstOrNull()?.id
            if (targetSem != null) {
                viewModel.importStudentsFromFile(context, targetSem, uri)
            }
        }
    }

    fun semesterLabel(sem: SemesterEntity): String {
        val prog = state.programs.find { it.id == sem.programId }?.name ?: "Program"
        val sec = if (sem.section.isBlank()) "" else " (${sem.section})"
        return "$prog — Sem ${sem.semesterNumber}$sec • ${sem.session}"
    }

    // Delete Confirmation Dialogs
    pendingDelete?.let { target ->
        val isSecondWarning = when (target) {
            is PendingDelete.Semester -> target.step == 2
            is PendingDelete.Student -> target.step == 2
            is PendingDelete.Subject -> target.step == 2
            else -> false
        }
        val label = when (target) {
            is PendingDelete.Program -> target.label
            is PendingDelete.Semester -> target.label
            is PendingDelete.Student -> target.label
            is PendingDelete.Teacher -> target.label
            is PendingDelete.Subject -> target.label
        }

        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(if (isSecondWarning) "Permanent Delete Warning" else "Confirm Remove") },
            text = {
                Text(
                    if (isSecondWarning) {
                        "Permanently delete '$label' and its linked attendance records? This cannot be undone."
                    } else {
                        "Remove '$label'? Items with attendance history are safely archived unless you choose Permanent Delete."
                    }
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSecondWarning) StatusAbsent else BluePrimary
                    ),
                    onClick = {
                        when (target) {
                            is PendingDelete.Program -> viewModel.deleteProgram(target.id)
                            is PendingDelete.Teacher -> viewModel.deleteTeacher(target.id)
                            is PendingDelete.Semester -> viewModel.deleteSemester(target.id, forcePermanent = target.step == 2)
                            is PendingDelete.Student -> viewModel.deleteStudent(target.id, forcePermanent = target.step == 2)
                            is PendingDelete.Subject -> viewModel.deleteSubject(target.id, forcePermanent = target.step == 2)
                        }
                        pendingDelete = null
                    }
                ) { Text(if (isSecondWarning) "Delete Permanently" else "Archive / Remove") }
            },
            dismissButton = {
                Row {
                    if (!isSecondWarning && (target is PendingDelete.Student || target is PendingDelete.Subject)) {
                        TextButton(onClick = {
                            pendingDelete = when (target) {
                                is PendingDelete.Student -> target.copy(step = 2)
                                is PendingDelete.Subject -> target.copy(step = 2)
                                else -> null
                            }
                        }) { Text("Permanent Delete", color = StatusAbsent) }
                    }
                    TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
                }
            }
        )
    }

    if (showProgramDialog) {
        var name by remember(editingProgram) { mutableStateOf(editingProgram?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showProgramDialog = false },
            title = { Text(if (editingProgram == null) "Add Program" else "Edit Program") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Program Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addOrUpdateProgram(editingProgram, name)
                    showProgramDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showProgramDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSemesterDialog) {
        val programs = state.programs
        var selectedProgramId by remember(editingSemester, programs) {
            mutableLongStateOf(editingSemester?.programId ?: programs.firstOrNull()?.id ?: 0L)
        }
        var semNum by remember(editingSemester) { mutableStateOf(editingSemester?.semesterNumber?.toString() ?: "1") }
        var section by remember(editingSemester) { mutableStateOf(editingSemester?.section.orEmpty()) }
        var session by remember(editingSemester) { mutableStateOf(editingSemester?.session.orEmpty()) }
        var progExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showSemesterDialog = false },
            title = { Text(if (editingSemester == null) "Add Semester" else "Edit Semester") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = progExpanded,
                        onExpandedChange = { progExpanded = !progExpanded }
                    ) {
                        val progName = programs.find { it.id == selectedProgramId }?.name ?: "Select Program"
                        OutlinedTextField(
                            value = progName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Program") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = progExpanded) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = progExpanded, onDismissRequest = { progExpanded = false }) {
                            programs.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p.name) },
                                    onClick = {
                                        selectedProgramId = p.id
                                        progExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = semNum,
                            onValueChange = { semNum = it.filter(Char::isDigit) },
                            label = { Text("Sem #") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = section,
                            onValueChange = { section = it },
                            label = { Text("Section") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = session,
                        onValueChange = { session = it },
                        label = { Text("Session (e.g. 2024-2028)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val parsedSem = semNum.toIntOrNull() ?: 0
                Button(
                    enabled = selectedProgramId != 0L && parsedSem > 0 && session.isNotBlank(),
                    onClick = {
                        viewModel.addOrUpdateSemester(editingSemester, selectedProgramId, parsedSem, section, session)
                        showSemesterDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSemesterDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showStudentDialog) {
        val semesters = state.semesters
        var selectedSemId by remember(editingStudent, semesters, filterSemesterId) {
            mutableLongStateOf(
                editingStudent?.semesterId
                    ?: filterSemesterId.takeIf { it != 0L }
                    ?: semesters.firstOrNull()?.id
                    ?: 0L
            )
        }
        var roll by remember(editingStudent) { mutableStateOf(editingStudent?.rollNumber.orEmpty()) }
        var name by remember(editingStudent) { mutableStateOf(editingStudent?.name.orEmpty()) }
        var semExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showStudentDialog = false },
            title = { Text(if (editingStudent == null) "Add Student" else "Edit Student") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = semExpanded,
                        onExpandedChange = { semExpanded = !semExpanded }
                    ) {
                        val label = semesters.find { it.id == selectedSemId }?.let(::semesterLabel) ?: "Select Semester"
                        OutlinedTextField(
                            value = label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Semester") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = semExpanded) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = semExpanded, onDismissRequest = { semExpanded = false }) {
                            semesters.forEach { sem ->
                                DropdownMenuItem(
                                    text = { Text(semesterLabel(sem)) },
                                    onClick = {
                                        selectedSemId = sem.id
                                        semExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = roll,
                        onValueChange = { roll = it },
                        label = { Text("Roll Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Student Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedSemId != 0L && roll.isNotBlank() && name.isNotBlank(),
                    onClick = {
                        viewModel.addOrUpdateStudent(editingStudent, selectedSemId, roll, name)
                        showStudentDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showStudentDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showBulkStudentsDialog) {
        val semesters = state.semesters
        var selectedSemId by remember(semesters, filterSemesterId) {
            mutableLongStateOf(filterSemesterId.takeIf { it != 0L } ?: semesters.firstOrNull()?.id ?: 0L)
        }
        var rawText by remember { mutableStateOf("") }
        var semExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showBulkStudentsDialog = false },
            title = { Text("Bulk Add / Import Students") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = semExpanded,
                        onExpandedChange = { semExpanded = !semExpanded }
                    ) {
                        val label = semesters.find { it.id == selectedSemId }?.let(::semesterLabel) ?: "Select Semester"
                        OutlinedTextField(
                            value = label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Target Semester") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = semExpanded) },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = semExpanded, onDismissRequest = { semExpanded = false }) {
                            semesters.forEach { sem ->
                                DropdownMenuItem(
                                    text = { Text(semesterLabel(sem)) },
                                    onClick = {
                                        selectedSemId = sem.id
                                        semExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        enabled = selectedSemId != 0L,
                        onClick = {
                            filterSemesterId = selectedSemId
                            showBulkStudentsDialog = false
                            importStudentsLauncher.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import .xlsx or .csv File")
                    }
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("Or Paste Lines (Roll, Name)") },
                        placeholder = { Text("CS-01, Ayesha Khan\nCS-02, Bilal Ahmed") },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedSemId != 0L && rawText.isNotBlank(),
                    onClick = {
                        viewModel.bulkPasteStudents(selectedSemId, rawText)
                        showBulkStudentsDialog = false
                    }
                ) { Text("Add Lines") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkStudentsDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showTeacherDialog) {
        var name by remember(editingTeacher) { mutableStateOf(editingTeacher?.name.orEmpty()) }
        var phone by remember(editingTeacher) { mutableStateOf(editingTeacher?.phone.orEmpty()) }
        var email by remember(editingTeacher) { mutableStateOf(editingTeacher?.email.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showTeacherDialog = false },
            title = { Text(if (editingTeacher == null) "Add Teacher" else "Edit Teacher") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (optional)") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        viewModel.saveTeacher(editingTeacher, name, phone, email)
                        showTeacherDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showTeacherDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSubjectDialog) {
        val semesters = state.semesters
        val teachers = state.teachers
        var selectedSemId by remember(editingSubject, semesters, filterSemesterId) {
            mutableLongStateOf(
                editingSubject?.semesterId
                    ?: filterSemesterId.takeIf { it != 0L }
                    ?: semesters.firstOrNull()?.id
                    ?: 0L
            )
        }
        var selectedTeacherId by remember(editingSubject, teachers) {
            mutableLongStateOf(editingSubject?.teacherId ?: teachers.firstOrNull()?.id ?: 0L)
        }
        var subName by remember(editingSubject) { mutableStateOf(editingSubject?.name.orEmpty()) }
        var subCode by remember(editingSubject) { mutableStateOf(editingSubject?.code.orEmpty()) }
        var semExpanded by remember { mutableStateOf(false) }
        var teacherExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showSubjectDialog = false },
            title = { Text(if (editingSubject == null) "Add Subject" else "Edit Subject") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(expanded = semExpanded, onExpandedChange = { semExpanded = !semExpanded }) {
                        val label = semesters.find { it.id == selectedSemId }?.let(::semesterLabel) ?: "Select Semester"
                        OutlinedTextField(
                            value = label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Semester") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = semExpanded) },
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = semExpanded, onDismissRequest = { semExpanded = false }) {
                            semesters.forEach { sem ->
                                DropdownMenuItem(
                                    text = { Text(semesterLabel(sem)) },
                                    onClick = {
                                        selectedSemId = sem.id
                                        semExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(expanded = teacherExpanded, onExpandedChange = { teacherExpanded = !teacherExpanded }) {
                        val label = teachers.find { it.id == selectedTeacherId }?.name ?: "Select Teacher"
                        OutlinedTextField(
                            value = label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Assigned Teacher") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = teacherExpanded) },
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = teacherExpanded, onDismissRequest = { teacherExpanded = false }) {
                            teachers.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t.name) },
                                    onClick = {
                                        selectedTeacherId = t.id
                                        teacherExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = subName,
                        onValueChange = { subName = it },
                        label = { Text("Subject Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subCode,
                        onValueChange = { subCode = it },
                        label = { Text("Subject Code (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedSemId != 0L && selectedTeacherId != 0L && subName.isNotBlank(),
                    onClick = {
                        viewModel.saveSubject(editingSubject, selectedSemId, selectedTeacherId, subName, subCode)
                        showSubjectDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSubjectDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit & Manage Data") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (selectedTab == 2) {
                        IconButton(onClick = { showBulkStudentsDialog = true }) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = "Bulk Import Students", tint = Color.White)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BluePrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> {
                            editingProgram = null
                            showProgramDialog = true
                        }
                        1 -> {
                            editingSemester = null
                            showSemesterDialog = true
                        }
                        2 -> {
                            editingStudent = null
                            showStudentDialog = true
                        }
                        3 -> {
                            editingTeacher = null
                            showTeacherDialog = true
                        }
                        4 -> {
                            editingSubject = null
                            showSubjectDialog = true
                        }
                    }
                },
                containerColor = BluePrimary,
                contentColor = Color.White
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
                catalogTabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, style = MaterialTheme.typography.labelLarge) }
                    )
                }
            }

            // Compact Search & Archived Filter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search ${catalogTabs[selectedTab].lowercase()}", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = showArchived,
                    onClick = { showArchived = !showArchived },
                    label = { Text("Archived", style = MaterialTheme.typography.labelSmall) }
                )
            }

            if ((selectedTab == 2 || selectedTab == 4) && state.semesters.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filterSemesterId == 0L,
                        onClick = { filterSemesterId = 0L },
                        label = { Text("All Semesters", style = MaterialTheme.typography.labelSmall) }
                    )
                    state.semesters.forEach { sem ->
                        FilterChip(
                            selected = filterSemesterId == sem.id,
                            onClick = { filterSemesterId = if (filterSemesterId == sem.id) 0L else sem.id },
                            label = { Text(semesterLabel(sem), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            state.errorMessage?.let { msg ->
                Surface(color = StatusAbsentBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, color = StatusAbsent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.clearFeedback() }) { Text("OK") }
                    }
                }
            }

            state.statusMessage?.let { msg ->
                Surface(color = StatusPresentBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, color = StatusPresent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.clearFeedback() }) { Text("OK") }
                    }
                }
            }

            val q = searchQuery.trim()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 76.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        val filtered = state.programs.filter {
                            (showArchived || !it.isArchived) && (q.isEmpty() || it.name.contains(q, ignoreCase = true))
                        }
                        items(filtered, key = { it.id }) { p ->
                            CatalogItemCard(
                                title = p.name,
                                subtitle = if (p.isArchived) "Archived" else "Active",
                                isArchived = p.isArchived,
                                onEdit = {
                                    editingProgram = p
                                    showProgramDialog = true
                                },
                                onToggleArchive = { viewModel.setProgramArchived(p.id, !p.isArchived) },
                                onDelete = { pendingDelete = PendingDelete.Program(p.id, p.name) }
                            )
                        }
                    }
                    1 -> {
                        val filtered = state.semesters.filter { sem ->
                            val label = semesterLabel(sem)
                            (showArchived || !sem.isArchived) && (q.isEmpty() || label.contains(q, ignoreCase = true))
                        }
                        items(filtered, key = { it.id }) { sem ->
                            val label = semesterLabel(sem)
                            CatalogItemCard(
                                title = label,
                                subtitle = if (sem.isArchived) "Archived" else "Active",
                                isArchived = sem.isArchived,
                                onEdit = {
                                    editingSemester = sem
                                    showSemesterDialog = true
                                },
                                onToggleArchive = { viewModel.setSemesterArchived(sem.id, !sem.isArchived) },
                                onDelete = { pendingDelete = PendingDelete.Semester(sem.id, label) }
                            )
                        }
                    }
                    2 -> {
                        val filtered = state.students.filter { st ->
                            (showArchived || !st.isArchived) &&
                                (filterSemesterId == 0L || st.semesterId == filterSemesterId) &&
                                (q.isEmpty() || st.rollNumber.contains(q, ignoreCase = true) || st.name.contains(q, ignoreCase = true))
                        }
                        items(filtered, key = { it.id }) { st ->
                            val semLbl = state.semesters.find { it.id == st.semesterId }?.let { "Sem ${it.semesterNumber}" } ?: ""
                            CatalogItemCard(
                                title = "${st.rollNumber} — ${st.name}",
                                subtitle = listOfNotNull(semLbl.ifBlank { null }, if (st.isArchived) "Archived" else "Active").joinToString(" • "),
                                isArchived = st.isArchived,
                                onEdit = {
                                    editingStudent = st
                                    showStudentDialog = true
                                },
                                onToggleArchive = { viewModel.setStudentArchived(st.id, !st.isArchived) },
                                onDelete = { pendingDelete = PendingDelete.Student(st.id, "${st.rollNumber} ${st.name}") }
                            )
                        }
                    }
                    3 -> {
                        val filtered = state.teachers.filter { t ->
                            (showArchived || !t.isArchived) &&
                                (q.isEmpty() || t.name.contains(q, ignoreCase = true) || (t.phone?.contains(q, ignoreCase = true) == true))
                        }
                        items(filtered, key = { it.id }) { t ->
                            val contact = listOfNotNull(t.phone, t.email).joinToString(" • ").ifEmpty { "No contact info" }
                            CatalogItemCard(
                                title = t.name,
                                subtitle = if (t.isArchived) "Archived • $contact" else contact,
                                isArchived = t.isArchived,
                                onEdit = {
                                    editingTeacher = t
                                    showTeacherDialog = true
                                },
                                onToggleArchive = { viewModel.setTeacherArchived(t.id, !t.isArchived) },
                                onDelete = { pendingDelete = PendingDelete.Teacher(t.id, t.name) }
                            )
                        }
                    }
                    4 -> {
                        val filtered = state.subjects.filter { sub ->
                            (showArchived || !sub.isArchived) &&
                                (filterSemesterId == 0L || sub.semesterId == filterSemesterId) &&
                                (q.isEmpty() || sub.name.contains(q, ignoreCase = true) || (sub.code?.contains(q, ignoreCase = true) == true))
                        }
                        items(filtered, key = { it.id }) { sub ->
                            val tName = state.teachers.find { it.id == sub.teacherId }?.name ?: "Unknown"
                            val semLbl = state.semesters.find { it.id == sub.semesterId }?.let { "Sem ${it.semesterNumber}" } ?: ""
                            val title = if (sub.code.isNullOrBlank()) sub.name else "${sub.code} — ${sub.name}"
                            CatalogItemCard(
                                title = title,
                                subtitle = "$semLbl • $tName" + if (sub.isArchived) " (Archived)" else "",
                                isArchived = sub.isArchived,
                                onEdit = {
                                    editingSubject = sub
                                    showSubjectDialog = true
                                },
                                onToggleArchive = { viewModel.setSubjectArchived(sub.id, !sub.isArchived) },
                                onDelete = { pendingDelete = PendingDelete.Subject(sub.id, title) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogItemCard(
    title: String,
    subtitle: String,
    isArchived: Boolean,
    onEdit: (() -> Unit)?,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onEdit != null) {
                IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onToggleArchive, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    contentDescription = if (isArchived) "Restore" else "Archive",
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Delete, contentDescription = "Remove", tint = StatusAbsent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

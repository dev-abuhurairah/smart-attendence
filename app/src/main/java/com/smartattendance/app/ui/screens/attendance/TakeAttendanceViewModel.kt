package com.smartattendance.app.ui.screens.attendance

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartattendance.app.data.local.db.dao.SessionHeaderTuple
import com.smartattendance.app.data.local.db.entity.StudentEntity
import com.smartattendance.app.data.repository.AttendanceRepository
import com.smartattendance.app.domain.model.AttendanceStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AttendanceFilter(val label: String) {
    ALL("Total"),
    PRESENT("P"),
    ABSENT("A"),
    LEAVE("L"),
    UNMARKED("Left")
}

@Immutable
data class TakeAttendanceUiState(
    val isLoading: Boolean = true,
    val header: SessionHeaderTuple? = null,
    val date: String = "",
    val lectureNumber: Int = 1,
    val topic: String = "",
    val students: List<StudentEntity> = emptyList(),
    val marks: Map<Long, AttendanceStatus> = emptyMap(),
    val searchQuery: String = "",
    val statusFilter: AttendanceFilter = AttendanceFilter.ALL,
    val canUndo: Boolean = false,
    val isEditingExisting: Boolean = false,
    val loadedFromDraft: Boolean = false,
    val highlightUnmarked: Boolean = false,
    val scrollToStudentId: Long? = null,
    val showSummaryDialog: Boolean = false,
    val savedSessionId: Long? = null,
    val errorMessage: String? = null,
    val filteredStudents: List<StudentEntity> = emptyList(),
    val totalCount: Int = 0,
    val presentCount: Int = 0,
    val absentCount: Int = 0,
    val leaveCount: Int = 0,
    val unmarkedCount: Int = 0
) {
    fun withComputedData(): TakeAttendanceUiState {
        var p = 0
        var a = 0
        var l = 0
        var u = 0
        for (s in students) {
            when (marks[s.id]) {
                AttendanceStatus.PRESENT -> p++
                AttendanceStatus.ABSENT -> a++
                AttendanceStatus.LEAVE -> l++
                null -> u++
            }
        }
        val q = searchQuery.trim()
        val filtered = if (q.isEmpty() && statusFilter == AttendanceFilter.ALL) {
            students
        } else {
            students.filter { st ->
                val matchesQuery = q.isEmpty() ||
                    st.name.contains(q, ignoreCase = true) ||
                    st.rollNumber.contains(q, ignoreCase = true)
                val status = marks[st.id]
                val matchesStatus = when (statusFilter) {
                    AttendanceFilter.ALL -> true
                    AttendanceFilter.PRESENT -> status == AttendanceStatus.PRESENT
                    AttendanceFilter.ABSENT -> status == AttendanceStatus.ABSENT
                    AttendanceFilter.LEAVE -> status == AttendanceStatus.LEAVE
                    AttendanceFilter.UNMARKED -> status == null
                }
                matchesQuery && matchesStatus
            }
        }
        return this.copy(
            filteredStudents = filtered,
            totalCount = students.size,
            presentCount = p,
            absentCount = a,
            leaveCount = l,
            unmarkedCount = u
        )
    }
}

@HiltViewModel
class TakeAttendanceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: AttendanceRepository
) : ViewModel() {

    private val subjectId: Long = savedStateHandle["subjectId"] ?: 0L
    val subjectIdValue: Long get() = subjectId
    private val date: String = savedStateHandle["date"] ?: ""
    private val lectureNumber: Int = savedStateHandle["lectureNumber"] ?: 1

    private val undoStack = ArrayDeque<Map<Long, AttendanceStatus>>()
    private var draftJob: Job? = null

    private val _uiState = MutableStateFlow(
        TakeAttendanceUiState(date = date, lectureNumber = lectureNumber).withComputedData()
    )
    val uiState: StateFlow<TakeAttendanceUiState> = _uiState.asStateFlow()

    init {
        loadContext()
    }

    private fun loadContext() {
        viewModelScope.launch {
            repo.loadMarkingContext(subjectId, date, lectureNumber).fold(
                onSuccess = { ctx ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            header = ctx.header,
                            students = ctx.students,
                            marks = ctx.initialMarks,
                            topic = ctx.initialTopic,
                            isEditingExisting = ctx.isEditingExisting,
                            loadedFromDraft = ctx.loadedFromDraft
                        ).withComputedData()
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Failed to load students."
                        )
                    }
                }
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query).withComputedData() }
    }

    fun updateStatusFilter(filter: AttendanceFilter) {
        _uiState.update {
            val next = if (it.statusFilter == filter) AttendanceFilter.ALL else filter
            it.copy(statusFilter = next).withComputedData()
        }
    }

    fun updateTopic(topic: String) {
        _uiState.update { it.copy(topic = topic) }
        autoSaveDraft(_uiState.value.marks, topic)
    }

    fun markStudent(studentId: Long, status: AttendanceStatus) {
        val current = _uiState.value.marks
        if (current[studentId] == status) return

        undoStack.addLast(current)
        if (undoStack.size > 50) undoStack.removeFirst()

        val updated = current + (studentId to status)
        _uiState.update {
            it.copy(
                marks = updated,
                canUndo = undoStack.isNotEmpty(),
                errorMessage = null
            ).withComputedData()
        }
        autoSaveDraft(updated, _uiState.value.topic)
    }

    fun markAllPresent() = applyBulkStatus(AttendanceStatus.PRESENT)

    fun markAllAbsent() = applyBulkStatus(AttendanceStatus.ABSENT)

    fun clearAllMarks() {
        val current = _uiState.value.marks
        if (current.isEmpty()) return
        undoStack.addLast(current)
        if (undoStack.size > 50) undoStack.removeFirst()
        _uiState.update {
            it.copy(
                marks = emptyMap(),
                canUndo = undoStack.isNotEmpty(),
                errorMessage = null
            ).withComputedData()
        }
        autoSaveDraft(emptyMap(), _uiState.value.topic)
    }

    private fun applyBulkStatus(status: AttendanceStatus) {
        val current = _uiState.value.marks
        val students = _uiState.value.students
        if (students.isEmpty()) return

        undoStack.addLast(current)
        if (undoStack.size > 50) undoStack.removeFirst()

        val updated = students.associate { it.id to status }
        _uiState.update {
            it.copy(
                marks = updated,
                canUndo = undoStack.isNotEmpty(),
                highlightUnmarked = false,
                errorMessage = null
            ).withComputedData()
        }
        autoSaveDraft(updated, _uiState.value.topic)
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        _uiState.update {
            it.copy(
                marks = previous,
                canUndo = undoStack.isNotEmpty(),
                errorMessage = null
            ).withComputedData()
        }
        autoSaveDraft(previous, _uiState.value.topic)
    }

    private fun autoSaveDraft(marks: Map<Long, AttendanceStatus>, topic: String) {
        if (_uiState.value.isEditingExisting) return
        draftJob?.cancel()
        draftJob = viewModelScope.launch(Dispatchers.IO) {
            delay(300)
            repo.saveDraft(subjectId, date, lectureNumber, marks, topic)
        }
    }

    fun requestSave() {
        val state = _uiState.value
        val firstUnmarked = state.students.firstOrNull { state.marks[it.id] == null }
        if (firstUnmarked != null) {
            _uiState.update {
                it.copy(
                    searchQuery = "",
                    statusFilter = AttendanceFilter.ALL,
                    highlightUnmarked = true,
                    scrollToStudentId = firstUnmarked.id,
                    errorMessage = "${state.unmarkedCount} student(s) still unmarked. Jumped to ${firstUnmarked.rollNumber}."
                ).withComputedData()
            }
            return
        }
        _uiState.update { it.copy(showSummaryDialog = true, errorMessage = null) }
    }

    fun clearScrollTarget() {
        _uiState.update { it.copy(scrollToStudentId = null) }
    }

    fun dismissSummaryDialog() {
        _uiState.update { it.copy(showSummaryDialog = false) }
    }

    fun confirmSave() {
        val state = _uiState.value
        val teacherName = state.header?.teacherName ?: return
        viewModelScope.launch {
            repo.saveAttendanceSession(
                subjectId = subjectId,
                date = date,
                lectureNumber = lectureNumber,
                teacherNameSnapshot = teacherName,
                marks = state.marks,
                topic = state.topic
            ).fold(
                onSuccess = { sessionId ->
                    _uiState.update {
                        it.copy(
                            showSummaryDialog = false,
                            savedSessionId = sessionId
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            showSummaryDialog = false,
                            errorMessage = err.message ?: "Failed to save attendance."
                        )
                    }
                }
            )
        }
    }
}

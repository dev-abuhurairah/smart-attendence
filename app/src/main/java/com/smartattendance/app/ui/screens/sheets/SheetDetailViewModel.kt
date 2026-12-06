package com.smartattendance.app.ui.screens.sheets

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartattendance.app.data.local.db.dao.SavedSheetSummaryTuple
import com.smartattendance.app.data.local.db.dao.SheetRecordTuple
import com.smartattendance.app.data.local.db.entity.StudentEntity
import com.smartattendance.app.data.repository.SheetsRepository
import com.smartattendance.app.domain.model.AttendanceStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SheetDetailUiState(
    val summary: SavedSheetSummaryTuple? = null,
    val records: List<SheetRecordTuple> = emptyList(),
    val missingStudents: List<StudentEntity> = emptyList(),
    val searchQuery: String = "",
    val isDeleted: Boolean = false,
    val isLoading: Boolean = true,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class SheetDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: SheetsRepository
) : ViewModel() {

    private val sessionId: Long = savedStateHandle["sessionId"] ?: 0L
    private val deletedFlag = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val missingStudents = MutableStateFlow<List<StudentEntity>>(emptyList())
    private val feedback = MutableStateFlow<Pair<String?, String?>>(null to null)

    val uiState: StateFlow<SheetDetailUiState> = combine(
        repo.observeSheetSummary(sessionId),
        repo.observeSheetRecordsSorted(sessionId),
        missingStudents,
        searchQuery,
        deletedFlag,
        feedback
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val summary = arr[0] as SavedSheetSummaryTuple?
        @Suppress("UNCHECKED_CAST")
        val allRecords = arr[1] as List<SheetRecordTuple>
        @Suppress("UNCHECKED_CAST")
        val missing = arr[2] as List<StudentEntity>
        val query = arr[3] as String
        val deleted = arr[4] as Boolean
        @Suppress("UNCHECKED_CAST")
        val msg = arr[5] as Pair<String?, String?>

        val q = query.trim()
        val filtered = if (q.isEmpty()) {
            allRecords
        } else {
            allRecords.filter {
                it.rollNumber.contains(q, ignoreCase = true) || it.studentName.contains(q, ignoreCase = true)
            }
        }
        SheetDetailUiState(
            summary = summary,
            records = filtered,
            missingStudents = missing,
            searchQuery = query,
            isDeleted = deleted,
            isLoading = false,
            statusMessage = msg.first,
            errorMessage = msg.second
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SheetDetailUiState())

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun updateRecordStatus(studentId: Long, status: AttendanceStatus) {
        viewModelScope.launch {
            repo.updateSingleRecord(sessionId, studentId, status).fold(
                onSuccess = {
                    loadMissingStudents()
                },
                onFailure = { err ->
                    feedback.update { null to (err.message ?: "Failed to update student status.") }
                }
            )
        }
    }

    fun updateSessionMetadata(
        newDate: String,
        newLectureNumber: Int,
        newTeacherName: String,
        newTopic: String
    ) {
        viewModelScope.launch {
            repo.updateSessionMetadata(sessionId, newDate, newLectureNumber, newTeacherName, newTopic).fold(
                onSuccess = {
                    feedback.update { "Sheet details updated." to null }
                },
                onFailure = { err ->
                    feedback.update { null to (err.message ?: "Failed to update sheet details.") }
                }
            )
        }
    }

    fun loadMissingStudents() {
        viewModelScope.launch {
            missingStudents.value = repo.getMissingActiveStudents(sessionId)
        }
    }

    fun clearFeedback() {
        feedback.value = null to null
    }

    fun deleteSheet() {
        viewModelScope.launch {
            repo.deleteSession(sessionId)
            deletedFlag.value = true
        }
    }
}

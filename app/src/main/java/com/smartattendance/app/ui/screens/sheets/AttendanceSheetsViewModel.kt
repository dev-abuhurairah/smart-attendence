package com.smartattendance.app.ui.screens.sheets

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartattendance.app.data.local.db.dao.SavedSheetSummaryTuple
import com.smartattendance.app.data.repository.SheetsFilter
import com.smartattendance.app.data.repository.SheetsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@Immutable
data class SheetsFilterOptions(
    val programs: List<String> = emptyList(),
    val semesters: List<Int> = emptyList(),
    val sections: List<String> = emptyList(),
    val subjects: List<String> = emptyList(),
    val teachers: List<String> = emptyList()
)

@Immutable
data class AttendanceSheetsUiState(
    val groupedSheets: Map<String, List<SavedSheetSummaryTuple>> = emptyMap(),
    val filter: SheetsFilter = SheetsFilter(),
    val options: SheetsFilterOptions = SheetsFilterOptions(),
    val totalCount: Int = 0,
    val isLoading: Boolean = true
)

@HiltViewModel
class AttendanceSheetsViewModel @Inject constructor(
    repo: SheetsRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(SheetsFilter())

    private val sheetsWithOptions = repo.observeAllSheets()
        .map { allSheets ->
            val programs = LinkedHashSet<String>()
            val semesters = LinkedHashSet<Int>()
            val sections = LinkedHashSet<String>()
            val subjects = LinkedHashSet<String>()
            val teachers = LinkedHashSet<String>()
            for (sheet in allSheets) {
                programs.add(sheet.programName)
                semesters.add(sheet.semesterNumber)
                if (sheet.section.isNotBlank()) sections.add(sheet.section)
                subjects.add(sheet.subjectName)
                teachers.add(sheet.teacherNameSnapshot)
            }
            allSheets to SheetsFilterOptions(
                programs = programs.sorted(),
                semesters = semesters.sorted(),
                sections = sections.sorted(),
                subjects = subjects.sorted(),
                teachers = teachers.sorted()
            )
        }
        .flowOn(Dispatchers.Default)

    val uiState: StateFlow<AttendanceSheetsUiState> = combine(
        sheetsWithOptions,
        _filter
    ) { (allSheets, options), filter ->
        val filtered = if (!filter.isActive) allSheets else allSheets.filter { filter.matches(it) }
        val grouped = filtered.groupBy { it.date }
        AttendanceSheetsUiState(
            groupedSheets = grouped,
            filter = filter,
            options = options,
            totalCount = filtered.size,
            isLoading = false
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AttendanceSheetsUiState())

    fun updateSearchQuery(query: String) {
        _filter.update { it.copy(searchQuery = query) }
    }

    fun updateFilter(transform: (SheetsFilter) -> SheetsFilter) {
        _filter.update(transform)
    }

    fun clearFilters() {
        _filter.value = SheetsFilter()
    }
}

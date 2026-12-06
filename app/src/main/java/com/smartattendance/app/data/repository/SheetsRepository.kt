package com.smartattendance.app.data.repository

import androidx.room.withTransaction
import com.smartattendance.app.core.DateUtils
import com.smartattendance.app.core.NaturalRollComparator
import com.smartattendance.app.data.local.db.SmartAttendanceDatabase
import com.smartattendance.app.data.local.db.dao.AttendanceDao
import com.smartattendance.app.data.local.db.dao.SavedSheetSummaryTuple
import com.smartattendance.app.data.local.db.dao.SheetRecordTuple
import com.smartattendance.app.data.local.db.dao.StudentDao
import com.smartattendance.app.data.local.db.dao.SubjectDao
import com.smartattendance.app.data.local.db.entity.AttendanceRecordEntity
import com.smartattendance.app.data.local.db.entity.StudentEntity
import com.smartattendance.app.domain.model.AttendanceStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class SheetsFilter(
    val searchQuery: String = "",
    val programName: String? = null,
    val semesterNumber: Int? = null,
    val section: String? = null,
    val subjectName: String? = null,
    val teacherName: String? = null,
    val startDate: String? = null,
    val endDate: String? = null
) {
    val isActive: Boolean
        get() = searchQuery.isNotBlank() ||
            programName != null ||
            semesterNumber != null ||
            section != null ||
            subjectName != null ||
            teacherName != null ||
            startDate != null ||
            endDate != null

    fun matches(sheet: SavedSheetSummaryTuple): Boolean {
        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            val matchesQuery = sheet.subjectName.contains(q, ignoreCase = true) ||
                (sheet.subjectCode?.contains(q, ignoreCase = true) == true) ||
                sheet.teacherNameSnapshot.contains(q, ignoreCase = true) ||
                sheet.programName.contains(q, ignoreCase = true) ||
                sheet.topic.contains(q, ignoreCase = true) ||
                sheet.date.contains(q, ignoreCase = true)
            if (!matchesQuery) return false
        }
        if (programName != null && sheet.programName != programName) return false
        if (semesterNumber != null && sheet.semesterNumber != semesterNumber) return false
        if (section != null && sheet.section != section) return false
        if (subjectName != null && sheet.subjectName != subjectName) return false
        if (teacherName != null && sheet.teacherNameSnapshot != teacherName) return false
        if (startDate != null && sheet.date < startDate) return false
        if (endDate != null && sheet.date > endDate) return false
        return true
    }
}

@Singleton
class SheetsRepository @Inject constructor(
    private val db: SmartAttendanceDatabase,
    private val attendanceDao: AttendanceDao,
    private val subjectDao: SubjectDao,
    private val studentDao: StudentDao
) {
    fun observeAllSheets(): Flow<List<SavedSheetSummaryTuple>> =
        attendanceDao.observeAllSavedSheets()

    fun observeSheetSummary(sessionId: Long): Flow<SavedSheetSummaryTuple?> =
        attendanceDao.observeSheetSummary(sessionId)

    fun observeSheetRecordsSorted(sessionId: Long): Flow<List<SheetRecordTuple>> =
        attendanceDao.observeSheetRecords(sessionId).map { list ->
            list.sortedWith { a, b -> NaturalRollComparator.compare(a.rollNumber, b.rollNumber) }
        }.flowOn(Dispatchers.Default)

    suspend fun updateSingleRecord(
        sessionId: Long,
        studentId: Long,
        status: AttendanceStatus
    ): Result<Unit> = runCatching {
        db.withTransaction {
            val existing = attendanceDao.findRecord(sessionId, studentId)
            if (existing != null) {
                attendanceDao.upsertRecord(existing.copy(status = status))
            } else {
                attendanceDao.upsertRecord(
                    AttendanceRecordEntity(
                        sessionId = sessionId,
                        studentId = studentId,
                        status = status
                    )
                )
            }
            attendanceDao.updateSessionTimestamp(sessionId, System.currentTimeMillis())
        }
    }

    suspend fun updateSessionMetadata(
        sessionId: Long,
        newDate: String,
        newLectureNumber: Int,
        newTeacherName: String,
        newTopic: String
    ): Result<Unit> = runCatching {
        require(!DateUtils.isFutureIsoDate(newDate)) { "Future dates are not allowed." }
        require(newLectureNumber > 0) { "Lecture number must be at least 1." }
        val cleanTeacher = newTeacherName.trim()
        require(cleanTeacher.isNotEmpty()) { "Teacher name is required." }

        val current = attendanceDao.getSessionById(sessionId)
            ?: throw IllegalStateException("Attendance sheet not found.")
        val duplicate = attendanceDao.findSession(current.subjectId, newDate, newLectureNumber)
        if (duplicate != null && duplicate.id != sessionId) {
            throw IllegalStateException("Another sheet already exists for $newDate Lecture #$newLectureNumber.")
        }
        attendanceDao.updateSession(
            current.copy(
                date = newDate,
                lectureNumber = newLectureNumber,
                teacherNameSnapshot = cleanTeacher,
                topic = newTopic.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getMissingActiveStudents(sessionId: Long): List<StudentEntity> {
        val session = attendanceDao.getSessionById(sessionId) ?: return emptyList()
        val subject = subjectDao.getById(session.subjectId) ?: return emptyList()
        val recordedIds = attendanceDao.getRecordsForSession(sessionId).map { it.studentId }.toSet()
        return studentDao.getActiveBySemester(subject.semesterId)
            .filter { it.id !in recordedIds }
            .sortedWith { a, b -> NaturalRollComparator.compare(a.rollNumber, b.rollNumber) }
    }

    suspend fun deleteSession(sessionId: Long) {
        attendanceDao.deleteSessionById(sessionId)
    }
}

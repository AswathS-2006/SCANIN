package com.example.data

import kotlinx.coroutines.flow.Flow

interface AttendanceDataSource {
    fun observeUserProfile(userId: String): Flow<UserProfile?>

    suspend fun saveUserProfile(
        name: String,
        email: String,
        studentId: String,
        role: UserRole,
        isExisting: Boolean
    ): Result<Unit>

    suspend fun switchRole(newRole: UserRole): Result<Unit>

    fun observeClasses(teacherId: String): Flow<List<ClassRoom>>

    suspend fun createClass(
        className: String,
        subjectName: String,
        subjectCode: String
    ): Result<String>

    suspend fun deleteClass(classId: String): Result<Unit>

    fun observeSessions(teacherId: String): Flow<List<AttendanceSession>>

    suspend fun createSession(
        classRoom: ClassRoom,
        durationMinutes: Int
    ): Result<Pair<AttendanceSession, QrPayload>>

    suspend fun endSession(sessionId: String): Result<Unit>

    fun observeStudentAttendance(studentUid: String): Flow<List<AttendanceRecord>>

    fun observeTeacherAttendance(teacherId: String): Flow<List<AttendanceRecord>>

    suspend fun submitAttendance(
        studentProfile: UserProfile,
        qrPayload: QrPayload
    ): Result<AttendanceRecord>
}

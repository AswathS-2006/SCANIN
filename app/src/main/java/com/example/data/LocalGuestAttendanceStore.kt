package com.example.data

import com.example.util.QRCodeUtils
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.Date
import java.util.UUID

/**
 * Purely in-memory local store used for Guest Mode.
 * Never touches Firebase Auth or Firestore and never triggers unauthenticated listeners.
 */
class LocalGuestAttendanceStore(
    private val guestUid: String = GUEST_UID,
    guestEmail: String = "guest@local.demo",
    guestName: String = "Guest User"
) : AttendanceDataSource {

    private val profileFlow = MutableStateFlow<UserProfile?>(
        UserProfile(
            id = guestUid,
            userId = guestUid,
            name = guestName,
            email = guestEmail,
            studentId = "GUEST-01",
            role = UserRole.TEACHER.value,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
    )
    private val classesFlow = MutableStateFlow<List<ClassRoom>>(emptyList())
    private val sessionsFlow = MutableStateFlow<List<AttendanceSession>>(emptyList())
    private val attendanceFlow = MutableStateFlow<List<AttendanceRecord>>(emptyList())

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = profileFlow

    override suspend fun saveUserProfile(
        name: String,
        email: String,
        studentId: String,
        role: UserRole,
        isExisting: Boolean
    ): Result<Unit> {
        val cleanName = name.trim()
        if (cleanName.length !in 2..100) {
            return Result.failure(IllegalArgumentException("Name must be between 2 and 100 characters."))
        }
        val current = profileFlow.value
        val now = Timestamp.now()
        profileFlow.value = UserProfile(
            id = guestUid,
            userId = guestUid,
            name = cleanName,
            email = current?.email ?: email,
            studentId = studentId.trim().take(40),
            role = role.value,
            createdAt = current?.createdAt ?: now,
            updatedAt = now
        )
        return Result.success(Unit)
    }

    override suspend fun switchRole(newRole: UserRole): Result<Unit> {
        val current = profileFlow.value ?: return Result.failure(IllegalStateException("Guest profile missing."))
        profileFlow.value = current.copy(role = newRole.value, updatedAt = Timestamp.now())
        return Result.success(Unit)
    }

    override fun observeClasses(teacherId: String): Flow<List<ClassRoom>> =
        classesFlow.map { list -> list.filter { it.teacherId == teacherId } }

    override suspend fun createClass(
        className: String,
        subjectName: String,
        subjectCode: String
    ): Result<String> {
        val cleanClass = className.trim()
        val cleanSubject = subjectName.trim()
        if (cleanClass.length !in 2..100) {
            return Result.failure(IllegalArgumentException("Class name must be between 2 and 100 characters."))
        }
        if (cleanSubject.length !in 2..120) {
            return Result.failure(IllegalArgumentException("Subject name must be between 2 and 120 characters."))
        }
        val newId = "guest_cls_${UUID.randomUUID().toString().take(8)}"
        val now = Timestamp.now()
        val item = ClassRoom(
            id = newId,
            className = cleanClass,
            subjectName = cleanSubject,
            subjectCode = subjectCode.trim().take(40),
            teacherId = guestUid,
            createdAt = now,
            updatedAt = now
        )
        classesFlow.value = listOf(item) + classesFlow.value
        return Result.success(newId)
    }

    override suspend fun deleteClass(classId: String): Result<Unit> {
        classesFlow.value = classesFlow.value.filterNot { it.id == classId }
        return Result.success(Unit)
    }

    override fun observeSessions(teacherId: String): Flow<List<AttendanceSession>> =
        sessionsFlow.map { list -> list.filter { it.teacherId == teacherId } }

    override suspend fun createSession(
        classRoom: ClassRoom,
        durationMinutes: Int
    ): Result<Pair<AttendanceSession, QrPayload>> {
        if (classRoom.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Please select a valid class."))
        }
        if (durationMinutes !in 1..60) {
            return Result.failure(IllegalArgumentException("Duration must be between 1 and 60 minutes."))
        }
        val sessionId = "guest_sess_${UUID.randomUUID().toString().take(8)}"
        val rawToken = QRCodeUtils.generateSecureToken()
        val tokenHash = QRCodeUtils.sha256Hex(rawToken)
        val now = Date()
        val expiresAt = Timestamp(Date(now.time + durationMinutes * 60_000L))

        val session = AttendanceSession(
            id = sessionId,
            classId = classRoom.id,
            className = classRoom.className,
            subjectName = classRoom.subjectName,
            teacherId = guestUid,
            tokenHash = tokenHash,
            durationMinutes = durationMinutes.toLong(),
            active = true,
            expiresAt = expiresAt,
            createdAt = Timestamp(now)
        )
        sessionsFlow.value = listOf(session) + sessionsFlow.value

        val qrPayload = QrPayload(
            sessionId = sessionId,
            token = rawToken,
            classId = classRoom.id,
            className = classRoom.className,
            subjectName = classRoom.subjectName,
            teacherId = guestUid
        )
        return Result.success(session to qrPayload)
    }

    override suspend fun endSession(sessionId: String): Result<Unit> {
        sessionsFlow.value = sessionsFlow.value.map { session ->
            if (session.id == sessionId) session.copy(active = false) else session
        }
        return Result.success(Unit)
    }

    override fun observeStudentAttendance(studentUid: String): Flow<List<AttendanceRecord>> =
        attendanceFlow.map { list -> list.filter { it.studentUid == studentUid } }

    override fun observeTeacherAttendance(teacherId: String): Flow<List<AttendanceRecord>> =
        attendanceFlow.map { list -> list.filter { it.teacherId == teacherId } }

    override suspend fun submitAttendance(
        studentProfile: UserProfile,
        qrPayload: QrPayload
    ): Result<AttendanceRecord> {
        val attendanceId = "${qrPayload.sessionId}_${guestUid}"
        if (attendanceFlow.value.any { it.id == attendanceId }) {
            return Result.failure(IllegalStateException("Attendance already recorded for this session."))
        }
        val session = sessionsFlow.value.firstOrNull { it.id == qrPayload.sessionId }
            ?: return Result.failure(IllegalStateException("Session not found in this guest workspace. Generate a QR code in Teacher mode first."))
        if (!session.active) {
            return Result.failure(IllegalStateException("This QR session has already been ended."))
        }
        val expiryMs = session.expiresAt?.toDate()?.time ?: 0L
        if (System.currentTimeMillis() > expiryMs) {
            return Result.failure(IllegalStateException("This QR session has expired."))
        }
        val tokenHash = QRCodeUtils.sha256Hex(qrPayload.token)
        if (tokenHash != session.tokenHash) {
            return Result.failure(IllegalStateException("Invalid QR security token."))
        }

        val record = AttendanceRecord(
            id = attendanceId,
            studentUid = guestUid,
            studentId = studentProfile.studentId.trim().take(40),
            studentName = studentProfile.name.trim().ifBlank { "Guest Student" }.take(100),
            classId = session.classId,
            className = session.className,
            subjectName = session.subjectName,
            teacherId = session.teacherId,
            sessionId = session.id,
            tokenHash = tokenHash,
            status = "present",
            attendanceTime = Timestamp.now()
        )
        attendanceFlow.value = listOf(record) + attendanceFlow.value
        return Result.success(record)
    }

    companion object {
        const val GUEST_UID = "local_guest_user"
    }
}

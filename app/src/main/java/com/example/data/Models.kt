package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val value: String, val label: String) {
    STUDENT("student", "Student"),
    TEACHER("teacher", "Teacher");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: STUDENT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val studentId: String = "",
    val role: String = UserRole.STUDENT.value,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedRole: UserRole
        get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class ClassRoom(
    @DocumentId val id: String = "",
    val className: String = "",
    val subjectName: String = "",
    val subjectCode: String = "",
    val teacherId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceSession(
    @DocumentId val id: String = "",
    val classId: String = "",
    val className: String = "",
    val subjectName: String = "",
    val teacherId: String = "",
    val tokenHash: String = "",
    val durationMinutes: Long = 5L,
    val active: Boolean = false,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val studentUid: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val classId: String = "",
    val className: String = "",
    val subjectName: String = "",
    val teacherId: String = "",
    val sessionId: String = "",
    val tokenHash: String = "",
    val status: String = "present",
    @ServerTimestamp val attendanceTime: Timestamp? = null
)

data class QrPayload(
    val sessionId: String,
    val token: String,
    val classId: String,
    val className: String,
    val subjectName: String,
    val teacherId: String
)

data class ConfirmationResult(
    val verified: Boolean,
    val title: String,
    val message: String,
    val subjectName: String = "",
    val className: String = "",
    val timestampLabel: String = ""
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

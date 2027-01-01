package com.example.data

import com.example.util.QRCodeUtils
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class SmartAttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : AttendanceDataSource {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    override suspend fun saveUserProfile(
        name: String,
        email: String,
        studentId: String,
        role: UserRole,
        isExisting: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanEmail = email.trim()
            val cleanId = studentId.trim().take(40)
            require(cleanName.length in 2..100) { "Name must be between 2 and 100 characters." }
            require(cleanEmail.length in 5..160) { "A valid Google email address is required." }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            if (isExisting) {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "studentId" to cleanId,
                        "role" to role.value,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "email" to cleanEmail,
                        "studentId" to cleanId,
                        "role" to role.value,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun switchRole(newRole: UserRole): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "role" to newRole.value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override fun observeClasses(teacherId: String): Flow<List<ClassRoom>> = flow {
        require(teacherId.isNotBlank()) { "Teacher ID must not be blank" }
        val query = db.collection("classes").whereEqualTo("teacherId", teacherId)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ClassRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == teacherId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "classes")
                    }
                    throw error
                }
        )
    }

    override suspend fun createClass(
        className: String,
        subjectName: String,
        subjectCode: String
    ): Result<String> {
        var docPath = "classes"
        return try {
            val uid = requireUserId()
            val cleanClass = className.trim()
            val cleanSubject = subjectName.trim()
            val cleanCode = subjectCode.trim().take(40)
            require(cleanClass.length in 2..100) { "Class name must be between 2 and 100 characters." }
            require(cleanSubject.length in 2..120) { "Subject name must be between 2 and 120 characters." }

            val docRef = db.collection("classes").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "className" to cleanClass,
                "subjectName" to cleanSubject,
                "teacherId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanCode.isNotEmpty()) {
                payload["subjectCode"] = cleanCode
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteClass(classId: String): Result<Unit> {
        val docPath = "classes/$classId"
        return try {
            requireUserId()
            require(classId.isNotBlank()) { "Class ID must not be blank" }
            db.collection("classes").document(classId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override fun observeSessions(teacherId: String): Flow<List<AttendanceSession>> = flow {
        require(teacherId.isNotBlank()) { "Teacher ID must not be blank" }
        val query = db.collection("sessions").whereEqualTo("teacherId", teacherId)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AttendanceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == teacherId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "sessions")
                    }
                    throw error
                }
        )
    }

    override suspend fun createSession(
        classRoom: ClassRoom,
        durationMinutes: Int
    ): Result<Pair<AttendanceSession, QrPayload>> {
        var docPath = "sessions"
        return try {
            val uid = requireUserId()
            require(classRoom.id.isNotBlank()) { "Please select a valid class." }
            require(durationMinutes in 1..60) { "Duration must be between 1 and 60 minutes." }

            val rawToken = QRCodeUtils.generateSecureToken()
            val tokenHash = QRCodeUtils.sha256Hex(rawToken)
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + durationMinutes * 60_000L))

            val docRef = db.collection("sessions").document()
            docPath = docRef.path
            val payload = mapOf(
                "classId" to classRoom.id,
                "className" to classRoom.className,
                "subjectName" to classRoom.subjectName,
                "teacherId" to uid,
                "tokenHash" to tokenHash,
                "durationMinutes" to durationMinutes,
                "active" to true,
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            val session = AttendanceSession(
                id = docRef.id,
                classId = classRoom.id,
                className = classRoom.className,
                subjectName = classRoom.subjectName,
                teacherId = uid,
                tokenHash = tokenHash,
                durationMinutes = durationMinutes.toLong(),
                active = true,
                expiresAt = expiresAt
            )
            val qrPayload = QrPayload(
                sessionId = docRef.id,
                token = rawToken,
                classId = classRoom.id,
                className = classRoom.className,
                subjectName = classRoom.subjectName,
                teacherId = uid
            )
            Result.success(session to qrPayload)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun endSession(sessionId: String): Result<Unit> {
        val docPath = "sessions/$sessionId"
        return try {
            requireUserId()
            require(sessionId.isNotBlank()) { "Session ID must not be blank" }
            db.collection("sessions").document(sessionId)
                .update(mapOf("active" to false))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override fun observeStudentAttendance(studentUid: String): Flow<List<AttendanceRecord>> = flow {
        require(studentUid.isNotBlank()) { "Student UID must not be blank" }
        val query = db.collection("attendance").whereEqualTo("studentUid", studentUid)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.attendanceTime ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == studentUid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "attendance")
                    }
                    throw error
                }
        )
    }

    override fun observeTeacherAttendance(teacherId: String): Flow<List<AttendanceRecord>> = flow {
        require(teacherId.isNotBlank()) { "Teacher ID must not be blank" }
        val query = db.collection("attendance").whereEqualTo("teacherId", teacherId)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.attendanceTime ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == teacherId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "attendance")
                    }
                    throw error
                }
        )
    }

    override suspend fun submitAttendance(
        studentProfile: UserProfile,
        qrPayload: QrPayload
    ): Result<AttendanceRecord> {
        var docPath = "attendance"
        return try {
            val uid = requireUserId()
            val attendanceId = "${qrPayload.sessionId}_${uid}"
            docPath = "attendance/$attendanceId"
            val tokenHash = QRCodeUtils.sha256Hex(qrPayload.token)
            val studentName = studentProfile.name.trim().ifBlank { "Student" }.take(100)
            val studentId = studentProfile.studentId.trim().take(40)

            val payload = mapOf(
                "studentUid" to uid,
                "studentId" to studentId,
                "studentName" to studentName,
                "classId" to qrPayload.classId,
                "className" to qrPayload.className,
                "subjectName" to qrPayload.subjectName,
                "teacherId" to qrPayload.teacherId,
                "sessionId" to qrPayload.sessionId,
                "tokenHash" to tokenHash,
                "status" to "present",
                "attendanceTime" to FieldValue.serverTimestamp()
            )
            db.collection("attendance").document(attendanceId).set(payload).await()

            Result.success(
                AttendanceRecord(
                    id = attendanceId,
                    studentUid = uid,
                    studentId = studentId,
                    studentName = studentName,
                    classId = qrPayload.classId,
                    className = qrPayload.className,
                    subjectName = qrPayload.subjectName,
                    teacherId = qrPayload.teacherId,
                    sessionId = qrPayload.sessionId,
                    tokenHash = tokenHash,
                    status = "present",
                    attendanceTime = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private fun extractFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}

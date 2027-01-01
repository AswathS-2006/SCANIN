package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceDataSource
import com.example.data.AttendanceRecord
import com.example.data.AttendanceSession
import com.example.data.ClassRoom
import com.example.data.ConfirmationResult
import com.example.data.QrPayload
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.util.QRCodeUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ActiveQrSessionState(
    val session: AttendanceSession,
    val qrPayload: QrPayload,
    val qrJson: String,
    val remainingSeconds: Long,
    val totalSeconds: Long,
    val isEnded: Boolean = false
) {
    val isExpired: Boolean get() = remainingSeconds <= 0L
    val isLive: Boolean get() = !isEnded && !isExpired
}

class SmartAttendanceViewModel(
    private val repository: AttendanceDataSource,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    val isGuestMode: Boolean = false
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = extractFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val classesState: StateFlow<UiState<List<ClassRoom>>> = repository.observeClasses(currentUserId)
        .map<List<ClassRoom>, UiState<List<ClassRoom>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = extractFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing classes", root)
            emit(UiState.Error(root.message ?: "Failed to load classes."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val sessionsState: StateFlow<UiState<List<AttendanceSession>>> = repository.observeSessions(currentUserId)
        .map<List<AttendanceSession>, UiState<List<AttendanceSession>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = extractFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing sessions", root)
            emit(UiState.Error(root.message ?: "Failed to load sessions."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val studentAttendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeStudentAttendance(currentUserId)
            .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = extractFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error observing student attendance", root)
                emit(UiState.Error(root.message ?: "Failed to load attendance history."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val teacherAttendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeTeacherAttendance(currentUserId)
            .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = extractFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error observing teacher attendance", root)
                emit(UiState.Error(root.message ?: "Failed to load class attendance reports."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _activeQrState = MutableStateFlow<ActiveQrSessionState?>(null)
    val activeQrState: StateFlow<ActiveQrSessionState?> = _activeQrState.asStateFlow()

    private val _confirmationResult = MutableStateFlow<ConfirmationResult?>(null)
    val confirmationResult: StateFlow<ConfirmationResult?> = _confirmationResult.asStateFlow()

    private val _selectedClassIdForQr = MutableStateFlow<String?>(null)
    val selectedClassIdForQr: StateFlow<String?> = _selectedClassIdForQr.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var countdownJob: Job? = null

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun clearConfirmation() {
        _confirmationResult.value = null
    }

    fun preselectClassForQr(classId: String) {
        _selectedClassIdForQr.value = classId
    }

    fun saveProfile(
        name: String,
        studentId: String,
        role: UserRole,
        isExisting: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveUserProfile(
                name = name,
                email = userEmail,
                studentId = studentId,
                role = role,
                isExisting = isExisting
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = if (isExisting) "Profile updated" else "Welcome to Smart Attendance!"
                onDone()
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to save profile."
            }
        }
    }

    fun switchRole(newRole: UserRole) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.switchRole(newRole)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Switched to ${newRole.label} mode"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Could not switch role."
            }
        }
    }

    fun createClass(
        className: String,
        subjectName: String,
        subjectCode: String,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createClass(className, subjectName, subjectCode)
            _isBusy.value = false
            result.onSuccess { newId ->
                _selectedClassIdForQr.value = newId
                _snackbarMessage.value = "Class added successfully"
                onCreated()
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Could not create class."
            }
        }
    }

    fun deleteClass(classRoom: ClassRoom) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteClass(classRoom.id)
            _isBusy.value = false
            result.onSuccess {
                if (_selectedClassIdForQr.value == classRoom.id) {
                    _selectedClassIdForQr.value = null
                }
                _snackbarMessage.value = "Removed ${classRoom.subjectName}"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Could not delete class."
            }
        }
    }

    fun startQrSession(classRoom: ClassRoom, durationMinutes: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createSession(classRoom, durationMinutes)
            _isBusy.value = false
            result.onSuccess { (session, qrPayload) ->
                val json = QRCodeUtils.buildQrPayloadJson(qrPayload)
                val totalSeconds = durationMinutes * 60L
                _activeQrState.value = ActiveQrSessionState(
                    session = session,
                    qrPayload = qrPayload,
                    qrJson = json,
                    remainingSeconds = totalSeconds,
                    totalSeconds = totalSeconds,
                    isEnded = false
                )
                startCountdown(session.expiresAt?.toDate()?.time ?: (System.currentTimeMillis() + totalSeconds * 1000L))
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to start QR session."
            }
        }
    }

    private fun startCountdown(expiryMillis: Long) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (true) {
                val remaining = ((expiryMillis - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                val current = _activeQrState.value ?: break
                _activeQrState.value = current.copy(remainingSeconds = remaining)
                if (remaining <= 0L || current.isEnded) break
                delay(1000L)
            }
        }
    }

    fun endActiveSession() {
        val current = _activeQrState.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.endSession(current.session.id)
            _isBusy.value = false
            result.onSuccess {
                countdownJob?.cancel()
                _activeQrState.value = current.copy(isEnded = true, remainingSeconds = 0L)
                _snackbarMessage.value = "Attendance session ended"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to end session."
            }
        }
    }

    fun endSessionById(sessionId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.endSession(sessionId)
            _isBusy.value = false
            result.onSuccess {
                if (_activeQrState.value?.session?.id == sessionId) {
                    countdownJob?.cancel()
                    _activeQrState.value = _activeQrState.value?.copy(isEnded = true, remainingSeconds = 0L)
                }
                _snackbarMessage.value = "Session ended"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to end session."
            }
        }
    }

    fun processScannedQr(
        rawContent: String,
        studentProfile: UserProfile,
        onFinished: () -> Unit
    ) {
        val parsed = QRCodeUtils.parseQrPayload(rawContent)
        if (parsed == null) {
            _confirmationResult.value = ConfirmationResult(
                verified = false,
                title = "Invalid QR Code",
                message = "This code is not a valid Smart Attendance QR session."
            )
            onFinished()
            return
        }

        // Fast client-side duplicate hint before round-trip
        val existingList = (studentAttendanceState.value as? UiState.Success)?.data.orEmpty()
        if (existingList.any { it.sessionId == parsed.sessionId }) {
            _confirmationResult.value = ConfirmationResult(
                verified = false,
                title = "Already Marked",
                message = "Your attendance for ${parsed.subjectName} has already been recorded for this session.",
                subjectName = parsed.subjectName,
                className = parsed.className
            )
            onFinished()
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.submitAttendance(studentProfile, parsed)
            _isBusy.value = false
            val formatter = SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.getDefault())
            result.onSuccess { record ->
                _confirmationResult.value = ConfirmationResult(
                    verified = true,
                    title = "Attendance Verified",
                    message = "You are marked Present for ${record.subjectName}.",
                    subjectName = record.subjectName,
                    className = record.className,
                    timestampLabel = formatter.format(record.attendanceTime?.toDate() ?: Date())
                )
            }.onFailure { err ->
                val isPermissionDenied = err is FirebaseFirestoreException &&
                    err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                _confirmationResult.value = ConfirmationResult(
                    verified = false,
                    title = "Attendance Rejected",
                    message = if (isPermissionDenied) {
                        "This QR session is expired, ended, invalid, or already recorded for your account."
                    } else {
                        err.message ?: "Unable to verify attendance. Check your internet connection."
                    },
                    subjectName = parsed.subjectName,
                    className = parsed.className
                )
            }
            onFinished()
        }
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }

    private fun extractFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "SmartAttendanceVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}

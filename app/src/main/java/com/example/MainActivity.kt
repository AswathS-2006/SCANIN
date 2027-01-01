package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LocalGuestAttendanceStore
import com.example.data.SmartAttendanceRepository
import com.example.ui.SmartAttendanceAppShell
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.SmartAttendanceTheme
import com.example.ui.viewmodel.SmartAttendanceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartAttendanceTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                val viewModel: SmartAttendanceViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            SmartAttendanceViewModel(
                                repository = SmartAttendanceRepository(db),
                                currentUserId = user.uid,
                                userEmail = user.email.orEmpty(),
                                userDisplayName = user.displayName.orEmpty(),
                                isGuestMode = false
                            )
                        }
                    }
                )
                SmartAttendanceAppShell(
                    viewModel = viewModel,
                    onSignedOut = { currentUser = null }
                )
            }
        }

        isGuestMode -> {
            val guestSessionKey = "local_guest_session"
            key(guestSessionKey) {
                val viewModel: SmartAttendanceViewModel = viewModel(
                    key = guestSessionKey,
                    factory = viewModelFactory {
                        initializer {
                            SmartAttendanceViewModel(
                                repository = LocalGuestAttendanceStore(),
                                currentUserId = LocalGuestAttendanceStore.GUEST_UID,
                                userEmail = "guest@local.demo",
                                userDisplayName = "Guest User",
                                isGuestMode = true
                            )
                        }
                    }
                )
                SmartAttendanceAppShell(
                    viewModel = viewModel,
                    onSignedOut = { isGuestMode = false }
                )
            }
        }

        else -> {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onContinueAsGuest = { isGuestMode = true }
            )
        }
    }
}

package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.OfficeAudioManager
import com.example.data.AppPreferences
import com.example.data.MasterPrintersRepository
import com.example.data.PreferencesManager
import com.example.ui.AppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.MasterPrintersTheme
import com.example.viewmodel.AppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val audioManager by lazy { OfficeAudioManager() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefsManager = PreferencesManager(applicationContext)

        setContent {
            val prefs by prefsManager.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = AppPreferences()
            )
            val scope = rememberCoroutineScope()

            LaunchedEffect(prefs.bgMusicEnabled) {
                audioManager.setMusicEnabled(prefs.bgMusicEnabled)
            }
            LaunchedEffect(prefs.clickSfxEnabled) {
                audioManager.setClickSfxEnabled(prefs.clickSfxEnabled)
            }

            MasterPrintersTheme(darkTheme = prefs.darkMode) {
                AppContent(
                    prefs = prefs,
                    audioManager = audioManager,
                    onToggleDarkMode = { enabled ->
                        scope.launch { prefsManager.setDarkMode(enabled) }
                    },
                    onToggleBgMusic = { enabled ->
                        scope.launch { prefsManager.setBgMusicEnabled(enabled) }
                    },
                    onToggleClickSfx = { enabled ->
                        scope.launch { prefsManager.setClickSfxEnabled(enabled) }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        audioManager.release()
    }
}

@Composable
private fun AppContent(
    prefs: AppPreferences,
    audioManager: OfficeAudioManager,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleBgMusic: (Boolean) -> Unit,
    onToggleClickSfx: (Boolean) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            val appViewModel: AppViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        AppViewModel(
                            repository = MasterPrintersRepository(db),
                            currentUserId = uid
                        )
                    }
                }
            )
            AppShell(
                viewModel = appViewModel,
                prefs = prefs,
                audioManager = audioManager,
                onToggleDarkMode = onToggleDarkMode,
                onToggleBgMusic = onToggleBgMusic,
                onToggleClickSfx = onToggleClickSfx
            )
        }
    }
}

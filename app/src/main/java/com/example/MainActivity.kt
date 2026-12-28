package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.AuthScreen
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.MainAppShell
import com.example.ui.theme.ChhavigramTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private const val LOCAL_USER_ID = "local_chhavigram_user"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChhavigramRoot()
        }
    }
}

@Composable
private fun ChhavigramRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themePreferences = remember(context) { ThemePreferences(context.applicationContext) }
    val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)

    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val isFirebaseConfigured = remember(context) {
        FirebaseApp.getApps(context.applicationContext).isNotEmpty()
    }

    ChhavigramTheme(darkTheme = isDarkTheme) {
        if (!isFirebaseConfigured) {
            // Launch directly into full interactive local mode instead of blocking on a missing-config screen.
            var localEntered by remember { mutableStateOf(true) }
            if (localEntered) {
                key(LOCAL_USER_ID) {
                    MainAppShell(
                        currentUserId = LOCAL_USER_ID,
                        themeMode = themeMode,
                        isDarkTheme = isDarkTheme,
                        onThemeModeChange = { newMode ->
                            scope.launch { themePreferences.setThemeMode(newMode) }
                        },
                        onSignOutComplete = { localEntered = false },
                        isLocalMode = true
                    )
                }
            } else {
                AuthScreen(
                    onAuthSuccess = { localEntered = true },
                    isFirebaseConfigured = false,
                    onLocalModeContinue = { localEntered = true }
                )
            }
            return@ChhavigramTheme
        }

        var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

        DisposableEffect(Unit) {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }

        val user = currentUser
        if (user == null) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                MainAppShell(
                    currentUserId = uid,
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onThemeModeChange = { newMode ->
                        scope.launch { themePreferences.setThemeMode(newMode) }
                    },
                    onSignOutComplete = { currentUser = null },
                    isLocalMode = false
                )
            }
        }
    }
}

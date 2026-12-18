package com.kartikey.ares.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kartikey.ares.AresViewModel
import com.kartikey.ares.AuthState
import com.kartikey.ares.Screen
import com.kartikey.ares.data.history
import kotlinx.coroutines.launch

@Composable
fun AresApp(vm: AresViewModel = viewModel()) {
    val auth by vm.authState.collectAsStateWithLifecycle()
    val state by vm.ui.collectAsStateWithLifecycle()
    val log by vm.log.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LifecycleResumeEffect(Unit) {
        vm.refreshToday()
        onPauseOrDispose { }
    }

    val accent by animateColorAsState(AresColors.accentFor(state.selectedDay), label = "accent")
    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFromFile(uri)
    }

    Scaffold(
        containerColor = AresColors.Background,
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0.dp),
    ) { scaffoldPadding ->
        // Lists scroll under the system bars, so pad their content rather than the screen.
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        val direction = LocalLayoutDirection.current
        val padding = PaddingValues(
            start = insets.calculateStartPadding(direction) + 13.dp,
            end = insets.calculateEndPadding(direction) + 13.dp,
            top = insets.calculateTopPadding() + 20.dp,
            bottom = insets.calculateBottomPadding() + scaffoldPadding.calculateBottomPadding() + 35.dp,
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 620.dp)) {
                when (val a = auth) {
                    AuthState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AresColors.Brand)
                    }
                    AuthState.NotConfigured, AuthState.SignedOut -> SignInScreen(
                        configured = a == AuthState.SignedOut,
                        busy = state.signingIn,
                        error = state.signInError,
                        contentPadding = padding,
                        onSignIn = { scope.launch { vm.signIn(context as Activity) } },
                    )
                    is AuthState.SignedIn -> when (state.screen) {
                        Screen.Workout -> WorkoutScreen(
                            state = state,
                            log = log.orEmpty(),
                            accent = accent,
                            contentPadding = padding,
                            onShowHistory = vm::showHistory,
                            onChangeWeek = vm::changeWeek,
                            onSelectDay = vm::selectDay,
                            onSwipeDay = vm::swipeDay,
                            onToggleSet = { exercise, set ->
                                if (vm.toggleSet(exercise, set)) context.setTickVibration()
                            },
                        )
                        Screen.History -> {
                            BackHandler(onBack = vm::showWorkout)
                            HistoryScreen(
                                days = log?.history(),
                                accent = accent,
                                accountLabel = listOfNotNull(a.name, a.email).joinToString(" · ").ifEmpty { "Signed in" },
                                contentPadding = padding,
                                onBack = vm::showWorkout,
                                onImport = { pickBackup.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                onSignOut = vm::signOut,
                            )
                        }
                    }
                }
            }
        }
    }
}

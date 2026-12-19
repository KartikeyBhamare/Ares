package com.kartikey.ares.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importFromFile(uri)
    }

    Scaffold(
        containerColor = AresColors.Background,
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0.dp),
    ) { scaffoldPadding ->
        // Screens scroll under the system bars, so they pad their content by these instead.
        val system = WindowInsets.safeDrawing.asPaddingValues()
        val direction = LocalLayoutDirection.current
        val insets = PaddingValues(
            start = system.calculateStartPadding(direction),
            end = system.calculateEndPadding(direction),
            top = system.calculateTopPadding(),
            bottom = system.calculateBottomPadding() + scaffoldPadding.calculateBottomPadding(),
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 620.dp)) {
                when (val a = auth) {
                    AuthState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AresColors.Brand)
                    }
                    AuthState.SignedOut -> SignInScreen(
                        busy = state.signingIn,
                        error = state.signInError,
                        insets = insets,
                        onSignIn = { scope.launch { vm.signIn(context as Activity) } },
                    )
                    AuthState.Local, is AuthState.SignedIn -> when (state.screen) {
                        Screen.Workout -> WorkoutScreen(state = state, log = log.orEmpty(), insets = insets, actions = vm)
                        Screen.History -> {
                            BackHandler(onBack = vm::showWorkout)
                            HistoryScreen(
                                days = log?.history(),
                                accent = AresColors.accentFor(state.selectedDate.dayOfWeek),
                                account = if (a is AuthState.SignedIn) {
                                    Account.Google(listOfNotNull(a.name, a.email).joinToString(" · ").ifEmpty { "Signed in" })
                                } else {
                                    Account.ThisPhone
                                },
                                insets = insets,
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

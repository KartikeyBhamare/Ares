package com.kartikey.ares.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kartikey.ares.AresViewModel
import com.kartikey.ares.AuthState
import com.kartikey.ares.Screen
import com.kartikey.ares.data.WeeklyPlan
import kotlinx.coroutines.launch

/** Height of the bottom tab bar, above the system navigation bar. */
private val TabBarHeight = 64.dp

@Composable
fun AresApp(vm: AresViewModel = viewModel()) {
    val auth by vm.authState.collectAsStateWithLifecycle()
    val state by vm.ui.collectAsStateWithLifecycle()
    val log by vm.log.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LifecycleResumeEffect(Unit) {
        vm.refreshToday()
        onPauseOrDispose { }
    }

    Scaffold(containerColor = AresColors.Background, contentWindowInsets = WindowInsets(0.dp)) { _ ->
        // Screens scroll under the system bars, so they pad their content by these instead.
        val system = WindowInsets.safeDrawing.asPaddingValues()
        val direction = LocalLayoutDirection.current
        val systemBottom = system.calculateBottomPadding()
        fun insets(extraBottom: Dp) = PaddingValues(
            start = system.calculateStartPadding(direction),
            end = system.calculateEndPadding(direction),
            top = system.calculateTopPadding(),
            bottom = systemBottom + extraBottom,
        )
        val signedIn = auth == AuthState.Local || auth is AuthState.SignedIn
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 620.dp)) {
                when (val a = auth) {
                    AuthState.Loading -> Box(Modifier.fillMaxSize())
                    AuthState.SignedOut -> SignInScreen(
                        busy = state.signingIn,
                        error = state.signInError,
                        insets = insets(0.dp),
                        onSignIn = { scope.launch { vm.signIn(context as Activity) } },
                    )
                    // Still loading after the launch screen's time limit (a slow connection): show
                    // the bare background rather than an empty day that then fills in.
                    AuthState.Local, is AuthState.SignedIn -> if (plan == null || log == null) {
                        Box(Modifier.fillMaxSize())
                    } else Crossfade(state.screen, label = "tab") { screen ->
                        when (screen) {
                            Screen.Workout -> WorkoutScreen(state = state, log = log.orEmpty(), plan = plan ?: WeeklyPlan(), insets = insets(TabBarHeight), actions = vm)
                            Screen.Progress -> {
                                BackHandler { vm.show(Screen.Workout) }
                                ProgressScreen(log = log, plan = plan ?: WeeklyPlan(), today = state.today, insets = insets(TabBarHeight))
                            }
                            Screen.Settings -> {
                                BackHandler { vm.show(Screen.Workout) }
                                SettingsScreen(
                                    log = log,
                                    plan = plan ?: WeeklyPlan(),
                                    account = if (a is AuthState.SignedIn) {
                                        Account.Google(listOfNotNull(a.name, a.email).joinToString(" · ").ifEmpty { "Signed in" }, a.photoUrl)
                                    } else {
                                        Account.ThisPhone
                                    },
                                    insets = insets(TabBarHeight),
                                    onBuildPlan = vm::openPlanBuilder,
                                    onDeleteHistory = vm::deleteHistory,
                                    onSignOut = vm::signOut,
                                )
                            }
                        }
                    }
                }
            }
            if (signedIn) {
                TabBar(
                    current = state.screen,
                    onSelect = vm::show,
                    bottomInset = systemBottom,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            AresSnackbarHost(
                snackbar,
                Modifier.align(Alignment.BottomCenter).padding(bottom = systemBottom + if (signedIn) TabBarHeight + 8.dp else 8.dp),
            )
            CelebrationOverlay(state.celebration, vm::dismissCelebration)
            state.planBuilder?.let { builder ->
                PlanBuilderSheet(
                    state = builder,
                    replacing = plan?.isEmpty == false,
                    onTextChange = vm::updatePlanText,
                    onAskedClaude = vm::askedClaude,
                    onClaudeMissing = vm::claudeMissing,
                    onClaudeReply = vm::useClaudeReply,
                    onEditText = vm::editPlanText,
                    onUse = vm::useBuiltPlan,
                    onClose = vm::closePlanBuilder,
                )
            }
        }
    }
}

@Composable
fun TabBar(current: Screen, onSelect: (Screen) -> Unit, bottomInset: Dp, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(AresColors.Background)) {
        HorizontalDivider(color = AresColors.Line, thickness = 1.dp)
        Row(Modifier.fillMaxWidth().height(TabBarHeight).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab(AresIcons.Dumbbell, "Workout", current == Screen.Workout, Modifier.weight(1f)) { onSelect(Screen.Workout) }
            Tab(AresIcons.Progress, "Progress", current == Screen.Progress, Modifier.weight(1f)) { onSelect(Screen.Progress) }
            Tab(AresIcons.Settings, "Settings", current == Screen.Settings, Modifier.weight(1f)) { onSelect(Screen.Settings) }
        }
        Box(Modifier.height(bottomInset))
    }
}

@Composable
private fun Tab(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint by animateColorAsState(if (selected) AresColors.Volt else AresColors.Faint, label = "tab")
    val pill by animateColorAsState(if (selected) AresColors.Volt.copy(alpha = 0.14f) else AresColors.Background.copy(alpha = 0f), label = "pill")
    val tap = rememberHaptic()
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Tab) {
                if (!selected) tap()
                onClick()
            }
            .semantics { this.selected = selected }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.clip(RoundedCornerShape(99.dp)).background(pill).padding(horizontal = 18.dp, vertical = 4.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(label, style = AresType.Small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = tint, modifier = Modifier.padding(top = 3.dp))
    }
}

package com.example.smartcctv.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.smartcctv.app.ui.navigation.AvekshaBottomNav
import com.example.smartcctv.app.ui.navigation.BottomTab
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.viewmodel.*
import com.example.smartcctv.app.util.BiometricHelper
import com.example.smartcctv.app.util.BiometricPreference
import com.example.smartcctv.app.util.ConnectionPreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    authViewModel: AuthViewModel,
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    onNavigateToCamera: (String) -> Unit = {},
    onNavigateToViewerStream: (String) -> Unit = {},
    startTab: BottomTab = BottomTab.Home,
    initialRoomCode: String? = null
) {
    val navController = rememberNavController()

    val homeViewModel: HomeViewModel = viewModel()
    val alertsViewModel: AlertsViewModel = viewModel()
    val ownRoomCode by homeViewModel.roomCode.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: BottomTab.Home.route

    val fullScreenRoutes = listOf(
        "recordings",
        "settings",
        "about",
        "profile",
        "privacy_policy",
        "terms_of_service"
    )
    val showBottomNav = fullScreenRoutes.none { currentRoute.startsWith(it) }
    val c = AvekshaTheme.colors

    Scaffold(
        containerColor = c.background,
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomNav,
                enter = slideInVertically(tween(300)) { it } + fadeIn(tween(300)),
                exit = slideOutVertically(tween(250)) { it } + fadeOut(tween(250))
            ) {
                AvekshaBottomNav(
                    currentRoute = currentRoute,
                    onTabSelected = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(BottomTab.Home.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        // Use 0 bottom padding — nav floats over content
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = BottomTab.Home.route
            ) {
                composable(BottomTab.Home.route) {
                    val context = LocalContext.current
                    
                    // Auto-reconnect logic
                    LaunchedEffect(Unit) {
                        val auto = ConnectionPreference.autoReconnect(context).first()
                        if (!auto) return@LaunchedEffect

                        val code = ConnectionPreference.lastRoomCode(context).first()
                        if (code.isEmpty()) return@LaunchedEffect
                        if (code.uppercase() == ownRoomCode.uppercase()) return@LaunchedEffect

                        val time = ConnectionPreference.lastConnectedTime(context).first()
                        val thirtyMins = 30 * 60 * 1000L
                        if (System.currentTimeMillis() - time < thirtyMins) {
                            onNavigateToViewerStream(code)
                        }
                    }

                    val lastRoomCode by homeViewModel.lastRoomCode.collectAsStateWithLifecycle()

                    HomeScreen(
                        userEmail = authViewModel.currentUserEmail,
                        onNavigateToCamera = { roomCode -> 
                            onNavigateToCamera(roomCode)
                        },
                        onNavigateToViewer = { 
                            navController.navigate("viewer_input") {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToViewerStream = { code -> 
                            onNavigateToViewerStream(code)
                        },
                        onSignOut = { authViewModel.signOut(context) },
                        onSeeAllActivity = {
                            navController.navigate(BottomTab.Activity.route) {
                                popUpTo(BottomTab.Home.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        viewModel = homeViewModel,
                        alertsViewModel = alertsViewModel,
                        onCopyCode = {},
                        onReconnectToLast = {
                            if (lastRoomCode.isNotEmpty() &&
                                lastRoomCode.uppercase() != ownRoomCode.uppercase()) {
                                onNavigateToViewerStream(lastRoomCode)
                            }
                        }
                    )
                }

                composable(BottomTab.Activity.route) {
                    ActivityScreen(
                        viewModel = alertsViewModel,
                        onAlertTap = { alert ->
                            navController.navigate("alert_detail/${alert.id}")
                        }
                    )
                }

                composable("alert_detail/{alertId}") { backStack ->
                    val alertId = backStack.arguments?.getString("alertId") ?: ""
                    val alerts by alertsViewModel.alerts.collectAsStateWithLifecycle()
                    val alert = alerts.find { it.id == alertId }

                    AlertDetailScreen(
                        alert = alert,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(BottomTab.More.route) {
                    val context = LocalContext.current
                    MoreScreen(
                        userEmail = authViewModel.currentUserEmail,
                        onNavigateToProfile = { 
                            navController.navigate("profile") { launchSingleTop = true }
                        },
                        onNavigateToRecordings = { 
                            navController.navigate("recordings") { launchSingleTop = true }
                        },
                        onNavigateToSettings = { 
                            navController.navigate("settings") { launchSingleTop = true }
                        },
                        onNavigateToAbout = { 
                            navController.navigate("about") { launchSingleTop = true }
                        },
                        onSignOut = { authViewModel.signOut(context) }
                    )
                }

                composable("viewer_input") {
                    val viewerConnVM: ViewerConnectionViewModel = viewModel()
                    val validatedRoom by viewerConnVM.validatedRoom.collectAsStateWithLifecycle()
                    var hasNavigated by remember { mutableStateOf(false) }

                    LaunchedEffect(Unit) {
                        viewerConnVM.resetState()
                        hasNavigated = false
                    }

                    LaunchedEffect(validatedRoom) {
                        if (validatedRoom != null && !hasNavigated) {
                            hasNavigated = true
                            onNavigateToViewerStream(validatedRoom!!)
                            viewerConnVM.resetState()
                        }
                    }

                    ViewerInputScreen(
                        onJoinRoom = { code -> viewerConnVM.connectToRoom(code) },
                        onBack = { navController.popBackStack() },
                        isLoading = viewerConnVM.isLoading.collectAsStateWithLifecycle().value,
                        error = viewerConnVM.error.collectAsStateWithLifecycle().value,
                        onClearError = { viewerConnVM.clearError() }
                    )
                }

                composable("settings",
                    enterTransition = {
                        slideInVertically(tween(350)) { it / 6 } +
                                fadeIn(tween(350))
                    },
                    exitTransition = {
                        slideOutVertically(tween(250)) { it / 8 } +
                                fadeOut(tween(250))
                    },
                    popExitTransition = {
                        slideOutVertically(tween(280)) { it / 6 } +
                                fadeOut(tween(280))
                    }
                ) {
                    val settingsVM: SettingsViewModel = viewModel()
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()

                    val isBiometricEnabled by BiometricPreference
                        .isBiometricEnabled(context)
                        .collectAsStateWithLifecycle(initialValue = false)

                    val biometricHelper = remember { BiometricHelper(context) }
                    val deviceSupports = remember { biometricHelper.isAvailable() }

                    SettingsScreen(
                        viewModel = settingsVM,
                        authViewModel = authViewModel,
                        themeMode = themeMode,
                        onThemeChange = onThemeChange,
                        onLogout = { authViewModel.signOut(context) },
                        onBack = { navController.popBackStack() },
                        isBiometricEnabled = isBiometricEnabled,
                        onBiometricToggle = { enabled ->
                            scope.launch {
                                BiometricPreference.setBiometricEnabled(context, enabled)
                            }
                        },
                        deviceSupportsBiometric = deviceSupports
                    )
                }

                composable("recordings",
                    enterTransition = {
                        slideInVertically(tween(350)) { it / 6 } +
                                fadeIn(tween(350))
                    },
                    exitTransition = {
                        slideOutVertically(tween(250)) { it / 8 } +
                                fadeOut(tween(250))
                    },
                    popExitTransition = {
                        slideOutVertically(tween(280)) { it / 6 } +
                                fadeOut(tween(280))
                    }
                ) {
                    val recordingsVM: RecordingsViewModel = viewModel()
                    RecordingsScreen(
                        onBack = { navController.popBackStack() },
                        viewModel = recordingsVM
                    )
                }

                composable("about",
                    enterTransition = {
                        slideInVertically(tween(350)) { it / 6 } +
                                fadeIn(tween(350))
                    },
                    exitTransition = {
                        slideOutVertically(tween(250)) { it / 8 } +
                                fadeOut(tween(250))
                    },
                    popExitTransition = {
                        slideOutVertically(tween(280)) { it / 6 } +
                                fadeOut(tween(280))
                    }
                ) {
                    AboutScreen(
                        onBack = { navController.popBackStack() },
                        onPrivacyPolicy = { navController.navigate("privacy_policy") },
                        onTerms = { navController.navigate("terms_of_service") }
                    )
                }

                composable(
                    "privacy_policy",
                    enterTransition = {
                        slideInHorizontally(tween(300)) { it } +
                                fadeIn(tween(300))
                    },
                    exitTransition = {
                        slideOutHorizontally(tween(250)) { it } +
                                fadeOut(tween(250))
                    }
                ) {
                    PrivacyPolicyScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    "terms_of_service",
                    enterTransition = {
                        slideInHorizontally(tween(300)) { it } +
                                fadeIn(tween(300))
                    },
                    exitTransition = {
                        slideOutHorizontally(tween(250)) { it } +
                                fadeOut(tween(250))
                    }
                ) {
                    TermsOfServiceScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable("profile",
                    enterTransition = {
                        slideInVertically(tween(350)) { it / 6 } +
                                fadeIn(tween(350))
                    },
                    exitTransition = {
                        slideOutVertically(tween(250)) { it / 8 } +
                                fadeOut(tween(250))
                    },
                    popExitTransition = {
                        slideOutVertically(tween(280)) { it / 6 } +
                                fadeOut(tween(280))
                    }
                ) {
                    ProfileScreen(
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

package com.example.smartcctv.app.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import com.example.smartcctv.app.ui.screens.*
import com.example.smartcctv.app.ui.viewmodel.AuthViewModel
import com.example.smartcctv.app.ui.viewmodel.StreamViewModel
import com.example.smartcctv.app.ui.viewmodel.CameraViewModel
import com.example.smartcctv.app.util.BiometricHelper
import com.example.smartcctv.app.util.BiometricPreference
import com.google.firebase.auth.FirebaseAuth

@Composable
fun AppNavigation(
  themeMode: Int, // 0=system, 1=light, 2=dark
  onThemeChange: (Int) -> Unit,
  initialNavigateTo: String? = null,
  initialRoomCode: String? = null,
  onNavigated: () -> Unit = {}
) {
  val navController = rememberNavController()
  val authViewModel: AuthViewModel = viewModel()

  val signedOut by authViewModel.signedOut.collectAsStateWithLifecycle()
  LaunchedEffect(signedOut) {
    if (signedOut) {
      navController.navigate("login") {
        popUpTo(0) { inclusive = true }
      }
      authViewModel.consumeSignedOut()
    }
  }

  NavHost(
    navController = navController,
    startDestination = "splash"
  ) {
    
    // SPLASH — always first
    composable("splash",
      enterTransition = { fadeIn(tween(0)) },
      exitTransition = { fadeOut(tween(400)) }
    ) {
      SplashScreen(
        onNavigationReady = { destination ->
          navController.navigate(destination) {
            popUpTo("splash") { inclusive = true }
          }
        }
      )
    }

    // LOGIN
    composable(
      route = "login",
      enterTransition = {
        slideInHorizontally(tween(300)) { it } +
        fadeIn(tween(300))
      },
      exitTransition = {
        fadeOut(tween(200))
      }
    ) {
      val context = LocalContext.current
      
      // CRITICAL FIX: get the activity correctly
      // Do not cast inside a lambda or callback
      // Cast here at composable level where it is safe
      val activity = remember(context) {
        var ctx = context
        while (ctx is android.content.ContextWrapper) {
          if (ctx is androidx.fragment.app.FragmentActivity) return@remember ctx
          ctx = ctx.baseContext
        }
        null // returns null if not found
      }
      
      // Log for debugging
      LaunchedEffect(activity) {
        if (activity == null) {
          android.util.Log.e("AVEKSHA_AUTH",
            "CRITICAL: Could not find FragmentActivity. " +
            "Biometric will not work.")
        } else {
          android.util.Log.d("AVEKSHA_AUTH",
            "FragmentActivity found: " +
            activity.javaClass.simpleName)
        }
      }

      val email by authViewModel.email
        .collectAsStateWithLifecycle()
      val password by authViewModel.password
        .collectAsStateWithLifecycle()
      val authState by authViewModel.authState
        .collectAsStateWithLifecycle()
      val errorMessage by authViewModel.errorMessage
        .collectAsStateWithLifecycle()
      val biometricError by authViewModel.biometricError
        .collectAsStateWithLifecycle()
      val biometricFailed by authViewModel.biometricFailed
        .collectAsStateWithLifecycle()

      // Read preferences
      val hasLoggedInBefore by BiometricPreference
        .hasLoggedInBefore(context)
        .collectAsStateWithLifecycle(initialValue = false)
      val isBiometricEnabled by BiometricPreference
        .isBiometricEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false)

      val biometricHelper = remember {
        BiometricHelper(context)
      }

      // Google Sign-In launcher
      val googleSignInLauncher = rememberLauncherForActivityResult(
          ActivityResultContracts.StartActivityForResult()
      ) { result ->
          authViewModel.handleGoogleSignInResult(context, result.data)
      }

      // Determine if biometric option should show
      val showBiometric = remember(
        hasLoggedInBefore,
        isBiometricEnabled,
        activity
      ) {
        hasLoggedInBefore &&
        isBiometricEnabled &&
        activity != null &&
        biometricHelper.isAvailable()
          .also { available ->
            android.util.Log.d("AVEKSHA_AUTH",
              "Biometric available: $available, " +
              "hasLoggedIn: $hasLoggedInBefore, " +
              "enabled: $isBiometricEnabled")
          }
      }

      // Navigate on success
      LaunchedEffect(authState) {
        if (authState is AuthViewModel.AuthState.Success) {
          navController.navigate("main") {
            popUpTo("login") { inclusive = true }
          }
        }
      }

      LaunchedEffect(Unit) {
        android.util.Log.d("AVEKSHA_AUTH",
          biometricHelper.debugStatus())
      }

      LoginScreen(
        email = email,
        password = password,
        onEmailChange = authViewModel::onEmailChange,
        onPasswordChange = authViewModel::onPasswordChange,
        onSignIn = {
          authViewModel.signIn(context)
        },
        onGoogleSignIn = {
          val client = authViewModel.getGoogleSignInClient(context)
          // Sign out first to force account picker
          client.signOut().addOnCompleteListener {
            googleSignInLauncher.launch(client.signInIntent)
          }
        },
        onNavigateToRegister = {
          navController.navigate("register")
        },
        isLoading = authState is
          AuthViewModel.AuthState.Loading,
        errorMessage = errorMessage,
        onErrorShown = authViewModel::clearError,
        showBiometricOption = showBiometric,
        biometricError = biometricError,
        biometricFailed = biometricFailed,
        onBiometricErrorDismissed =
          authViewModel::clearBiometricState,
        onBiometricLogin = {
          android.util.Log.d("AVEKSHA_AUTH",
            "Biometric button tapped")
          
          if (activity == null) {
            android.util.Log.e("AVEKSHA_AUTH",
              "Cannot show biometric — no activity")
            authViewModel.setBiometricError(
              "Authentication unavailable on this device")
            return@LoginScreen
          }

          // Clear previous state
          authViewModel.clearBiometricState()

          biometricHelper.showPrompt(
            activity = activity,
            onSuccess = {
              android.util.Log.d("AVEKSHA_AUTH",
                "Biometric success")
              val uid = FirebaseAuth
                .getInstance()
                .currentUser?.uid
              if (uid != null) {
                authViewModel.setBiometricSuccess(uid)
              } else {
                authViewModel.setBiometricError(
                  "Session expired. Sign in with " +
                  "email and password.")
              }
            },
            onError = { code, message ->
              android.util.Log.d("AVEKSHA_AUTH",
                "Biometric error $code: $message")
              when (code) {
                androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON -> {
                  // User tapped "Use password instead"
                  // Do nothing — they stay on login screen
                }
                androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED,
                androidx.biometric.BiometricPrompt.ERROR_CANCELED -> {
                  // User dismissed — do nothing
                }
                androidx.biometric.BiometricPrompt.ERROR_LOCKOUT -> {
                  authViewModel.setBiometricError(
                    "Too many attempts. Try again later.")
                }
                androidx.biometric.BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                  authViewModel.setBiometricError(
                    "Biometric locked. Use PIN or password.")
                }
                else -> {
                  authViewModel.setBiometricError(message)
                }
              }
            },
            onFail = {
              android.util.Log.d("AVEKSHA_AUTH",
                "Biometric failed — bad fingerprint")
              authViewModel.setBiometricFailed()
            }
          )
        }
      )
    }

    // REGISTER
    composable("register",
      enterTransition = { 
        slideInHorizontally(tween(300)) { it }
      },
      exitTransition = { 
        slideOutHorizontally(tween(250)) { it }
      }
    ) {
      val context = LocalContext.current
      val email by authViewModel.email
        .collectAsStateWithLifecycle()
      val password by authViewModel.password
        .collectAsStateWithLifecycle()
      val state by authViewModel.authState
        .collectAsStateWithLifecycle()
      val error by authViewModel.errorMessage
        .collectAsStateWithLifecycle()

      LaunchedEffect(state) {
        if (state is AuthViewModel.AuthState.Success) {
          navController.navigate("main") {
            popUpTo("login") { inclusive = true }
          }
        }
      }

      RegisterScreen(
        email = email,
        password = password,
        onEmailChange = authViewModel::onEmailChange,
        onPasswordChange =
          authViewModel::onPasswordChange,
        onRegister = { name, confirm ->
          authViewModel.register(context, name, confirm)
        },
        onNavigateToLogin = {
          navController.popBackStack()
        },
        isLoading = state is
          AuthViewModel.AuthState.Loading,
        errorMessage = error,
        onErrorShown = authViewModel::clearError
      )
    }

    // MAIN APP
    composable(
      route = "main?roomCode={roomCode}",
      arguments = listOf(navArgument("roomCode") { 
        type = NavType.StringType
        nullable = true
        defaultValue = null
      }),
      enterTransition = { fadeIn(tween(400)) },
      exitTransition = { fadeOut(tween(200)) }
    ) { backStackEntry ->
      val roomCode = backStackEntry.arguments?.getString("roomCode")
      // Handle sign out → back to login
      val state by authViewModel.authState
        .collectAsStateWithLifecycle()
      LaunchedEffect(state) {
        if (state is AuthViewModel.AuthState.Idle &&
          navController.currentDestination
            ?.route?.startsWith("main") == true) {
          // This should only trigger if the actual Auth state becomes Idle (signed out)
          // Ensure StreamViewModel doesn't affect AuthViewModel
          android.util.Log.d("AVEKSHA_NAV", "Auth state is Idle — navigating to login")
          navController.navigate("login") {
            popUpTo(0) { inclusive = true }
          }
        }
      }

      MainScreen(
        authViewModel = authViewModel,
        themeMode = themeMode,
        onThemeChange = onThemeChange,
        initialRoomCode = roomCode,
        onNavigateToCamera = { code: String ->
          navController.navigate("camera/$code") {
            launchSingleTop = true
          }
        },
        onNavigateToViewerStream = { code: String ->
          navController.navigate("viewer/$code") {
            launchSingleTop = true
          }
        }
      )
    }

    // CAMERA
    composable(
      route = "camera/{roomCode}",
      arguments = listOf(navArgument("roomCode") { type = NavType.StringType }),
      enterTransition = {
        slideInVertically(tween(400)) { it } + fadeIn(tween(400))
      },
      exitTransition = {
        fadeOut(tween(300))
      }
    ) { backStackEntry ->
      val roomCode = backStackEntry.arguments?.getString("roomCode") ?: ""
      val cameraViewModel: CameraViewModel = viewModel(backStackEntry)

      LaunchedEffect(roomCode) {
        cameraViewModel.initStreaming(roomCode)
      }

      CameraScreen(
        roomCode = roomCode,
        viewModel = cameraViewModel,
        onBack = {
          cameraViewModel.stopEverything()
          navController.popBackStack()
        }
      )
    }

    // VIEWER
    composable(
      route = "viewer/{roomCode}",
      arguments = listOf(navArgument("roomCode") { type = NavType.StringType }),
      enterTransition = {
        slideInVertically(tween(400)) { it } + fadeIn(tween(400))
      },
      exitTransition = {
        fadeOut(tween(300))
      }
    ) { backStackEntry ->
      val roomCode = backStackEntry.arguments?.getString("roomCode") ?: ""
      val streamViewModel: StreamViewModel = viewModel(backStackEntry)

      ViewerScreen(
        roomCode = roomCode,
        viewModel = streamViewModel,
        onBack = {
          // Explicitly navigate to "main" and clear backstack to prevent app exit
          navController.navigate("main") {
            popUpTo(0) { inclusive = true }
          }
          // Cleanup AFTER initiating navigation
          streamViewModel.endSession()
        }
      )
    }
  }
}

package com.example.smartcctv.app.ui.navigation

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object Register : Screen("register")
    data object ModeSelection : Screen("mode_selection")
    data object CameraHome : Screen("camera_home")
    data object CameraStream : Screen("camera_stream/{roomCode}") {
        fun createRoute(roomCode: String) = "camera_stream/$roomCode"
    }
    data object ViewerHome : Screen("viewer_home")
    data object ViewerStream : Screen("viewer_stream/{roomCode}") {
        fun createRoute(roomCode: String) = "viewer_stream/$roomCode"
    }
    data object Recordings : Screen("recordings")
    data object Settings : Screen("settings")
}

# Aveksha App ProGuard Rules

-keep class io.socket.** { *; }
-keep class okhttp3.** { *; }
-keep class org.webrtc.** { *; }
-keep class com.google.firebase.** { *; }

-dontwarn io.socket.**
-dontwarn okhttp3.**
-dontwarn org.webrtc.**

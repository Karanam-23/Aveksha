package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.components.LegalSection
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val c = AvekshaTheme.colors

    Scaffold(
        containerColor = c.background
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 52.dp,
                bottom = 48.dp
            )
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = c.textPrimary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Privacy Policy",
                        style = AvekshaType.title2.copy(
                            color = c.textPrimary
                        )
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Last updated: June 2026",
                    style = AvekshaType.caption1.copy(
                        color = c.textTertiary
                    )
                )
                Spacer(Modifier.height(24.dp))
            }

            // Introduction
            item {
                LegalSection(
                    title = "Introduction",
                    body = "Aveksha (\"we\", \"our\", or \"us\") " +
                            "is committed to protecting your privacy. " +
                            "This Privacy Policy explains how we " +
                            "collect, use, and safeguard your " +
                            "information when you use the Aveksha " +
                            "surveillance application. By using the " +
                            "app, you agree to the practices described " +
                            "in this policy.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Information We Collect",
                    body = "We collect the following types of " +
                            "information:\n\n" +
                            "• Account Information: When you register, " +
                            "we collect your email address and display " +
                            "name to create and manage your account.\n\n" +
                            "• Camera Data: Video frames captured by " +
                            "your device camera are transmitted in " +
                            "real-time to your authorized viewer device " +
                            "only. We do not store live video streams " +
                            "on our servers.\n\n" +
                            "• Motion Event Data: When motion or a " +
                            "person is detected, a snapshot image and " +
                            "metadata (timestamp, confidence score, " +
                            "room code) are saved to your private " +
                            "Firestore database.\n\n" +
                            "• Device Tokens: We collect your device's " +
                            "FCM (Firebase Cloud Messaging) token to " +
                            "deliver push notifications to your viewer " +
                            "device. This token is stored temporarily " +
                            "and cleared when you disconnect.\n\n" +
                            "• Usage Data: Basic app usage information " +
                            "such as connection timestamps and room " +
                            "codes are stored to provide the service.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "How We Use Your Information",
                    body = "We use collected information to:\n\n" +
                            "• Provide real-time camera surveillance " +
                            "between your devices\n\n" +
                            "• Send motion and person detection " +
                            "notifications to your viewer device\n\n" +
                            "• Maintain your account and room " +
                            "configuration\n\n" +
                            "• Improve app performance and reliability\n\n" +
                            "We do not sell, trade, or share your " +
                            "personal information with third parties " +
                            "for marketing purposes.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Data Storage and Security",
                    body = "Your data is stored using Google " +
                            "Firebase services, which are governed by " +
                            "Google's security practices. Video streams " +
                            "are transmitted peer-to-peer using WebRTC " +
                            "and are not stored on any server. Motion " +
                            "snapshot images are stored in your private " +
                            "Firestore database, accessible only to " +
                            "your authenticated account. All " +
                            "connections are encrypted using " +
                            "industry-standard protocols.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Camera and Microphone Access",
                    body = "Aveksha requires access to your " +
                            "device camera to function as a surveillance " +
                            "camera. Microphone access is used for the " +
                            "push-to-talk feature only, which requires " +
                            "active user input. We do not record or " +
                            "store audio. You can revoke these " +
                            "permissions at any time through your " +
                            "device settings, though this will " +
                            "affect app functionality.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Data Retention",
                    body = "Motion event snapshots are retained " +
                            "until you manually delete them from the " +
                            "Recordings section. Account data is " +
                            "retained until you delete your account. " +
                            "Device FCM tokens are cleared when you " +
                            "sign out or disconnect from a session.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Third-Party Services",
                    body = "Aveksha uses the following " +
                            "third-party services:\n\n" +
                            "• Google Firebase (Authentication, " +
                            "Firestore, Cloud Messaging)\n\n" +
                            "• Google WebRTC (peer-to-peer video)\n\n" +
                            "• Render (signaling server hosting)\n\n" +
                            "Each of these services has its own " +
                            "privacy policy and data practices.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Children's Privacy",
                    body = "Aveksha is not intended for use by " +
                            "children under the age of 13. We do not " +
                            "knowingly collect personal information " +
                            "from children. If you believe a child " +
                            "has provided us with personal information, " +
                            "please contact us.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Your Rights",
                    body = "You have the right to:\n\n" +
                            "• Access the personal data we hold " +
                            "about you\n\n" +
                            "• Request deletion of your account " +
                            "and associated data\n\n" +
                            "• Revoke camera and microphone " +
                            "permissions at any time\n\n" +
                            "• Delete motion recordings at any time " +
                            "from within the app",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Changes to This Policy",
                    body = "We may update this Privacy Policy " +
                            "from time to time. Changes will be " +
                            "reflected in the app with an updated " +
                            "date. Continued use of the app after " +
                            "changes constitutes acceptance of " +
                            "the updated policy.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Contact Us",
                    body = "If you have questions about this " +
                            "Privacy Policy or your data, contact " +
                            "us at:\n\nsupport@aveksha.app",
                    colors = c
                )
            }
        }
    }
}

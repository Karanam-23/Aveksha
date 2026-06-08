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
fun TermsOfServiceScreen(onBack: () -> Unit) {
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
                        "Terms of Service",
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

            item {
                LegalSection(
                    title = "Acceptance of Terms",
                    body = "By downloading, installing, or using " +
                            "the Aveksha application, you agree to be " +
                            "bound by these Terms of Service. If you " +
                            "do not agree to these terms, do not use " +
                            "the application.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Description of Service",
                    body = "Aveksha is a mobile surveillance " +
                            "application that allows users to use " +
                            "Android devices as security cameras and " +
                            "remotely monitor them from other devices. " +
                            "The service includes real-time video " +
                            "streaming, motion detection, person " +
                            "detection alerts, and push notifications.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Permitted Use",
                    body = "You may use Aveksha only for lawful " +
                            "purposes and in accordance with these " +
                            "terms. You agree to use the app:\n\n" +
                            "• Only to monitor properties or spaces " +
                            "you own or have explicit authorization " +
                            "to monitor\n\n" +
                            "• In compliance with all applicable " +
                            "local, state, and national laws regarding " +
                            "surveillance and privacy\n\n" +
                            "• Only with the knowledge and consent " +
                            "of individuals being monitored where " +
                            "required by law",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Prohibited Use",
                    body = "You must not use Aveksha to:\n\n" +
                            "• Monitor individuals without their " +
                            "knowledge or consent where consent " +
                            "is legally required\n\n" +
                            "• Conduct surveillance in private spaces " +
                            "such as bathrooms, changing rooms, or " +
                            "bedrooms without authorization\n\n" +
                            "• Harass, stalk, or threaten individuals\n\n" +
                            "• Violate any applicable surveillance, " +
                            "wiretapping, or privacy laws\n\n" +
                            "• Attempt to gain unauthorized access " +
                            "to other users' camera streams\n\n" +
                            "• Reverse engineer, modify, or " +
                            "distribute the application",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "User Accounts",
                    body = "You are responsible for maintaining " +
                            "the confidentiality of your account " +
                            "credentials and room codes. You are " +
                            "responsible for all activity that occurs " +
                            "under your account. Notify us immediately " +
                            "of any unauthorized use of your account. " +
                            "We reserve the right to suspend or " +
                            "terminate accounts that violate these terms.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Room Codes and Access",
                    body = "Your room code grants access to " +
                            "your camera stream. You are solely " +
                            "responsible for keeping your room code " +
                            "confidential. Do not share your room " +
                            "code with individuals you do not " +
                            "authorize to view your camera. We are " +
                            "not responsible for unauthorized access " +
                            "resulting from shared room codes.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Disclaimer of Warranties",
                    body = "Aveksha is provided on an \"as is\" " +
                            "and \"as available\" basis without any " +
                            "warranties of any kind, either express " +
                            "or implied. We do not warrant that the " +
                            "service will be uninterrupted, error-free, " +
                            "or completely secure. We do not guarantee " +
                            "that motion detection or person detection " +
                            "will catch all events. The app should " +
                            "not be relied upon as the sole security " +
                            "measure for any property.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Limitation of Liability",
                    body = "To the maximum extent permitted by " +
                            "law, Aveksha and its developers shall " +
                            "not be liable for any indirect, " +
                            "incidental, special, or consequential " +
                            "damages arising from your use of the " +
                            "app. This includes but is not limited " +
                            "to damages arising from missed " +
                            "detections, connection failures, or " +
                            "unauthorized access to your stream.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Legal Compliance",
                    body = "Surveillance laws vary by location. " +
                            "It is your sole responsibility to ensure " +
                            "your use of Aveksha complies with all " +
                            "applicable laws in your jurisdiction. " +
                            "In many regions, you are required to " +
                            "inform individuals that they are being " +
                            "recorded. Aveksha accepts no liability " +
                            "for your failure to comply with " +
                            "applicable laws.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Termination",
                    body = "We reserve the right to terminate " +
                            "or suspend your access to Aveksha at " +
                            "any time, with or without notice, for " +
                            "conduct that we believe violates these " +
                            "Terms of Service or is harmful to other " +
                            "users, us, or third parties.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Changes to Terms",
                    body = "We reserve the right to modify " +
                            "these Terms of Service at any time. " +
                            "Updated terms will be reflected in " +
                            "the app with a revised date. Continued " +
                            "use of the app after changes constitutes " +
                            "acceptance of the new terms.",
                    colors = c
                )
            }

            item {
                LegalSection(
                    title = "Contact",
                    body = "For questions about these Terms " +
                            "of Service, contact us at:\n\n" +
                            "support@aveksha.app",
                    colors = c
                )
            }
        }
    }
}

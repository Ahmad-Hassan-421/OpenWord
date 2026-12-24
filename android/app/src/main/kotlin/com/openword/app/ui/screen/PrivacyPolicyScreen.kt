package com.openword.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openword.app.ui.theme.LocalOpenWordColors


private data class PolicySection(
    val title: String,
    val body: String,
)

private val privacySections = listOf(
    PolicySection(
        title = "1. Account & Learning Data (Neon PostgreSQL)",
        body = "When you create an OpenWord account, we store your email address, BCrypt-hashed password, display name, unique @username, timezone, enrolled languages, level progress, daily streaks, and Privacy Policy consent timestamp in our encrypted Neon PostgreSQL database.",
    ),
    PolicySection(
        title = "2. Profile Pictures (Neon Object Storage)",
        body = "If you upload a custom profile picture, the cropped image is stored in OpenWord's S3-compatible Neon Object Storage bucket. When you replace or remove your photo, or permanently delete your account, the previous image object is deleted from storage.",
    ),
    PolicySection(
        title = "3. Leagues & Community",
        body = "Other learners can see your username, display name, profile picture, XP, streak, league, achievements, avatars, and the languages and levels you learn. Posts and likes in the Community tab are public to everyone who uses the app. You can delete your posts at any time. Your email address is never shown. Lessons come from our own server and are not sent to any AI service.",
    ),
    PolicySection(
        title = "4. Transactional Emails & Notifications (Brevo & FCM)",
        body = "We use Brevo exclusively for transactional emails: welcome onboarding, 6-digit password reset verification codes, difficulty change approvals, and optional daily streak reminders. If push notifications are enabled, Firebase Cloud Messaging delivers study reminders to your device token.",
    ),
    PolicySection(
        title = "5. Your Rights: Privacy Support, Deactivation & Permanent Deletion",
        body = "You may contact us via Settings, Contact us for data inquiries, temporarily deactivate your account (Soft Delete — hides your profile and pauses login until restored by an admin), or permanently wipe your account (Hard Delete — removes all database rows and deletes your stored avatar).",
    ),
)

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
) {
    val colors = LocalOpenWordColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.clickable(onClick = onBack),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.cyan)
            Text("Back", color = colors.cyan, style = MaterialTheme.typography.labelLarge)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = colors.cyan)
            Column {
                Text(
                    text = "OpenWord Privacy Policy",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Version 1.1 • December 2026",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.amber,
                )
            }
        }

        privacySections.forEach { section ->
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                border = BorderStroke(1.dp, colors.glassStroke),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.cyan,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = section.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

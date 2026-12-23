package com.openword.app.ui.screen

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openword.app.R
import com.openword.app.core.config.AppConfig
import com.openword.app.core.model.AppUpdateInfoDto
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.util.MarkdownFormatter
import com.openword.app.core.util.VersionComparator
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.components.OpenWordAlertDialog
import com.openword.app.ui.components.OpenWordTextField
import com.openword.app.ui.components.PasswordStrengthMeter
import com.openword.app.ui.components.evaluatePasswordStrength
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun SettingsScreen(
    user: UserSummary,
    enrollments: List<EnrollmentDto>,
    soundEnabled: Boolean,
    isSavingAccount: Boolean,
    accountMessage: String?,
    accountError: String?,
    appUpdateInfo: AppUpdateInfoDto?,
    isCheckingUpdate: Boolean,
    isDownloadingUpdate: Boolean,
    downloadProgress: Float?,
    updateStatusMessage: String?,
    updateSignatureConflictMessage: String? = null,
    onDismissUpdateSignatureConflict: () -> Unit = {},
    onAddLanguageClick: () -> Unit,
    onSwitchLanguage: (EnrollmentDto) -> Unit,
    onOpenDifficultyRequest: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onUpdateTimezone: (String) -> Unit,
    onChangePassword: (current: String, newPw: String) -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadInstallUpdate: (url: String, fileName: String?) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenFaq: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenContact: () -> Unit,
    onSoftDeleteAccount: () -> Unit,
    onHardDeleteAccount: (password: String, confirmationText: String) -> Unit,
    onReplaySplash: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current

    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showTimezoneDialog by remember { mutableStateOf(false) }
    var showSoftDeleteDialog by remember { mutableStateOf(false) }
    var showHardDeleteDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ErrorBanner(accountError)

        if (!accountMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.emerald.copy(alpha = 0.14f))
                    .padding(12.dp),
            ) {
                Text(text = accountMessage, color = colors.emerald, style = MaterialTheme.typography.bodyMedium)
            }
        }

        // My Languages Section
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, colors.glassStroke),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = colors.cyan)
                        Text(
                            text = "My Languages (${enrollments.size}/10)",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedButton(
                        onClick = onAddLanguageClick,
                        border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        modifier = Modifier
                            .wrapContentWidth(unbounded = false)
                            .widthIn(min = 76.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add", tint = colors.cyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Add",
                            color = colors.cyan,
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                }

                enrollments.forEach { enrollment ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (enrollment.isActive) colors.bgInteractive else colors.bgPrimary)
                            .clickable { onSwitchLanguage(enrollment) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${enrollment.languageName} (${enrollment.nativeName})",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (enrollment.isActive) colors.cyan else colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Difficulty: ${enrollment.difficulty.replaceFirstChar { it.uppercase() }} • Level ${enrollment.currentChapterNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (enrollment.isActive) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = colors.emerald)
                        }
                    }
                }

                // Dedicated Difficulty Change Request Button
                Button(
                    onClick = onOpenDifficultyRequest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.amber,
                        contentColor = colors.bgPrimary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Request Difficulty Change", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // In-App Updates Section (GitHub Actions Releases)
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.openword_logo),
                        contentDescription = "OpenWord App Icon",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Column {
                        Text(
                            text = "App updates",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "Installed: v${AppConfig.versionName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.cyan,
                        )
                    }
                }

                if (!updateStatusMessage.isNullOrBlank()) {
                    Text(
                        text = updateStatusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }

                val hasNewerUpdate = appUpdateInfo != null &&
                    appUpdateInfo.hasRelease &&
                    VersionComparator.isRemoteNewer(appUpdateInfo.latestVersion, AppConfig.versionName)

                if (appUpdateInfo != null && appUpdateInfo.hasRelease && !hasNewerUpdate) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.emerald.copy(alpha = 0.14f))
                            .border(1.dp, colors.emerald.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Up to date",
                            tint = colors.emerald,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "You're on the latest version (v${VersionComparator.normalize(AppConfig.versionName)})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.emerald,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (hasNewerUpdate && appUpdateInfo != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.bgInteractive)
                            .padding(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = VersionComparator.formatReleaseHeading(
                                    appUpdateInfo.releaseTitle,
                                    appUpdateInfo.latestVersion,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.amber,
                            )
                            Text(
                                text = MarkdownFormatter.toAnnotatedString(appUpdateInfo.releaseNotes, codeColor = colors.cyan),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }

                    val apkUrl = appUpdateInfo.apkDownloadUrl
                    if (!apkUrl.isNullOrBlank()) {
                        Button(
                            onClick = { onDownloadInstallUpdate(apkUrl, appUpdateInfo.apkFileName) },
                            enabled = !isDownloadingUpdate,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = colors.bgPrimary,
                            ),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (isDownloadingUpdate) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = colors.bgPrimary, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Downloading ${((downloadProgress ?: 0f) * 100).toInt()}%", softWrap = false, maxLines = 1)
                            } else {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download & Install Update", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else if (appUpdateInfo.releasePageUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(appUpdateInfo.releasePageUrl)))
                            },
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, colors.cyan),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Open the download page", color = colors.cyan, softWrap = false, maxLines = 1)
                        }
                    }
                }

                OutlinedButton(
                    onClick = onCheckUpdates,
                    enabled = !isCheckingUpdate,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, colors.glassStroke),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = colors.cyan, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking for updates…", color = colors.cyan, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Check for App Updates", color = colors.cyan, softWrap = false, maxLines = 1)
                    }
                }
            }
        }

        // Preferences & Account Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, colors.glassStroke),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Preferences & Account",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Lesson Audio & TTS", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text("Enable spoken prompts & SFX during exercises", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    }
                    Switch(
                        checked = soundEnabled,
                        onCheckedChange = onToggleSound,
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.bgPrimary, checkedTrackColor = colors.cyan),
                    )
                }

                SettingsActionRow(
                    icon = { Icon(Icons.Rounded.Public, contentDescription = null, tint = colors.cyan) },
                    title = "Timezone (Streak Clock)",
                    subtitle = user.timezone,
                    onClick = { showTimezoneDialog = true },
                )

                SettingsActionRow(
                    icon = { Icon(Icons.Rounded.LockReset, contentDescription = null, tint = colors.amber) },
                    title = "Change Password",
                    subtitle = "Update your OpenWord password",
                    onClick = { showChangePasswordDialog = true },
                )

                SettingsActionRow(
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.violet) },
                    title = "Replay 3D Splash Screen",
                    subtitle = "Watch the OpenWord 3D emblem intro again",
                    onClick = onReplaySplash,
                )

                Button(
                    onClick = onLogout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.coral.copy(alpha = 0.18f),
                        contentColor = colors.coral,
                    ),
                    border = BorderStroke(1.dp, colors.coral.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Log Out", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
                }
            }
        }

        // Help & Legal Section
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, colors.glassStroke),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Help & Legal",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                SettingsActionRow(
                    icon = { Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = colors.amber) },
                    title = "FAQs",
                    subtitle = "Streaks, 5+1 grammar, unlimited tries & AI cooldowns",
                    onClick = onOpenFaq,
                )
                SettingsActionRow(
                    icon = { Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = colors.cyan) },
                    title = "Contact Us",
                    subtitle = "Send a support message or copy support email",
                    onClick = onOpenContact,
                )
                SettingsActionRow(
                    icon = { Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = colors.emerald) },
                    title = "Privacy Policy",
                    subtitle = "How OpenWord stores and protects your data",
                    onClick = onOpenPrivacyPolicy,
                )
                SettingsActionRow(
                    icon = { Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.violet) },
                    title = "About OpenWord",
                    subtitle = "Version ${AppConfig.versionName} • 10 Languages",
                    onClick = onOpenAbout,
                )
            }
        }

        // Account Danger Zone (Soft Delete & Hard Delete)
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, colors.coral.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Account Danger Zone",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.coral,
                )
                Text(
                    text = "Deactivate hides your account until restored by an admin. Permanent deletion erases all progress and stored avatar immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                OutlinedButton(
                    onClick = { showSoftDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.PauseCircleOutline, contentDescription = null, tint = colors.amber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Deactivate Account (Soft Delete)", color = colors.amber, fontWeight = FontWeight.SemiBold, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { showHardDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.coral,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Account Permanently", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    if (!updateSignatureConflictMessage.isNullOrBlank()) {
        OpenWordAlertDialog(
            title = "Switch to Signed Release",
            message = updateSignatureConflictMessage,
            confirmText = "Open App Info",
            dismissText = "Close",
            icon = Icons.Rounded.SystemUpdate,
            onConfirm = {
                onDismissUpdateSignatureConflict()
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                }
            },
            onDismiss = onDismissUpdateSignatureConflict,
            extraContent = if (!appUpdateInfo?.releasePageUrl.isNullOrBlank()) {
                {
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(appUpdateInfo!!.releasePageUrl)),
                            )
                        },
                        border = BorderStroke(1.dp, colors.cyan),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Open the download page", color = colors.cyan, softWrap = false, maxLines = 1)
                    }
                }
            } else {
                null
            },
        )
    }

    if (showSoftDeleteDialog) {
        OpenWordAlertDialog(
            title = "Deactivate Account?",
            message = "Your profile will be hidden and active sessions logged out until an admin restores your account.",
            confirmText = "Deactivate",
            dismissText = "Cancel",
            icon = Icons.Rounded.PauseCircleOutline,
            isDestructive = true,
            isLoading = isSavingAccount,
            onConfirm = {
                showSoftDeleteDialog = false
                onSoftDeleteAccount()
            },
            onDismiss = { showSoftDeleteDialog = false },
        )
    }

    if (showHardDeleteDialog) {
        var confirmText by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var showPw by remember { mutableStateOf(false) }

        OpenWordAlertDialog(
            title = "Delete Account Permanently?",
            message = "This permanently deletes your OpenWord account, all enrolled language progress, and your avatar. Type DELETE and enter your password to confirm.",
            confirmText = "Permanently Delete",
            dismissText = "Cancel",
            icon = Icons.Rounded.DeleteForever,
            isDestructive = true,
            isLoading = isSavingAccount,
            confirmEnabled = confirmText.trim() == "DELETE" && password.isNotBlank(),
            onConfirm = {
                showHardDeleteDialog = false
                onHardDeleteAccount(password, confirmText)
            },
            onDismiss = { showHardDeleteDialog = false },
            extraContent = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OpenWordTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        label = "Type DELETE to confirm",
                        placeholder = "DELETE",
                    )
                    OpenWordTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Current Password",
                        isPassword = true,
                        passwordVisible = showPw,
                        onTogglePassword = { showPw = !showPw },
                        keyboardType = KeyboardType.Password,
                    )
                }
            },
        )
    }

    if (showChangePasswordDialog) {
        var currentPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        var showPw by remember { mutableStateOf(false) }
        val strength = evaluatePasswordStrength(newPw)

        OpenWordAlertDialog(
            title = "Change Password",
            confirmText = "Update",
            dismissText = "Cancel",
            icon = Icons.Rounded.LockReset,
            isLoading = isSavingAccount,
            confirmEnabled = currentPw.isNotBlank() && strength.isValid,
            onConfirm = {
                onChangePassword(currentPw, newPw)
                showChangePasswordDialog = false
            },
            onDismiss = { showChangePasswordDialog = false },
            extraContent = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OpenWordTextField(
                        value = currentPw,
                        onValueChange = { currentPw = it },
                        label = "Current Password",
                        isPassword = true,
                        passwordVisible = showPw,
                        onTogglePassword = { showPw = !showPw },
                        keyboardType = KeyboardType.Password,
                    )
                    OpenWordTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = "New Password",
                        isPassword = true,
                        passwordVisible = showPw,
                        onTogglePassword = { showPw = !showPw },
                        keyboardType = KeyboardType.Password,
                    )
                    PasswordStrengthMeter(newPw)
                }
            },
        )
    }

    if (showTimezoneDialog) {
        val commonTimezones = listOf(
            "UTC",
            "Asia/Karachi",
            "America/New_York",
            "America/Los_Angeles",
            "Europe/London",
            "Europe/Berlin",
            "Asia/Tokyo",
            "Asia/Seoul",
            "Asia/Shanghai",
            "America/Sao_Paulo",
        )
        OpenWordAlertDialog(
            title = "Select Timezone",
            confirmText = "Close",
            dismissText = null,
            icon = Icons.Rounded.Public,
            onConfirm = { showTimezoneDialog = false },
            onDismiss = { showTimezoneDialog = false },
            extraContent = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    commonTimezones.forEach { tz ->
                        val selected = tz == user.timezone
                        Text(
                            text = tz,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) colors.cyan else colors.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.bgInteractive else Color.Transparent)
                                .clickable {
                                    onUpdateTimezone(tz)
                                    showTimezoneDialog = false
                                }
                                .padding(10.dp),
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgInteractive)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon()
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(20.dp))
    }
}

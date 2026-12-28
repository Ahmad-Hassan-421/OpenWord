package com.openword.app.ui.screen

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.openword.app.core.config.AppConfig
import com.openword.app.core.model.ActiveSessionDto
import com.openword.app.core.model.AppUpdateInfoDto
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.NotificationPreferencesDto
import com.openword.app.core.model.NotificationsPageDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.storage.ThemePreference
import com.openword.app.core.util.MarkdownFormatter
import com.openword.app.core.util.VersionComparator
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.components.AtlasSays
import com.openword.app.ui.components.FillBar
import com.openword.app.ui.components.MenuRow
import com.openword.app.ui.components.OpenWordAlertDialog
import com.openword.app.ui.components.OpenWordTextField
import com.openword.app.ui.components.PasswordStrengthMeter
import com.openword.app.ui.components.SectionHeading
import com.openword.app.ui.components.SecureScreenEffect
import com.openword.app.ui.components.SoftCard
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.bouncyClick
import com.openword.app.ui.components.evaluatePasswordStrength
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun SettingsScreen(
    user: UserSummary,
    enrollments: List<EnrollmentDto>,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean = true,
    themePreference: ThemePreference = ThemePreference.DARK,
    notificationPreferences: NotificationPreferencesDto = NotificationPreferencesDto(),
    notificationsPage: NotificationsPageDto = NotificationsPageDto(),
    activeSessions: List<ActiveSessionDto> = emptyList(),
    isExportingData: Boolean = false,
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
    onClearMessages: () -> Unit,
    onAddLanguageClick: () -> Unit,
    onSwitchLanguage: (EnrollmentDto) -> Unit,
    onOpenDifficultyRequest: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit = {},
    onChangeTheme: (ThemePreference) -> Unit = {},
    onLoadNotificationPrefs: () -> Unit = {},
    onSaveNotificationPrefs: (NotificationPreferencesDto) -> Unit = {},
    onLoadNotifications: () -> Unit = {},
    onMarkAllNotificationsRead: () -> Unit = {},
    onLoadActiveSessions: () -> Unit = {},
    onRevokeSession: (String) -> Unit = {},
    onExportData: (password: String, onExported: (String) -> Unit) -> Unit = { _, _ -> },
    onUpdateTimezone: (String) -> Unit,
    onChangePassword: (current: String, newPw: String) -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadInstallUpdate: (url: String, fileName: String?) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenFaq: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenContact: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSoftDeleteAccount: () -> Unit,
    onHardDeleteAccount: (password: String, confirmationText: String) -> Unit,
    onReplaySplash: () -> Unit,
    onLogout: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current

    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showTimezoneDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showNotifPrefsDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showSessionsDialog by remember { mutableStateOf(false) }
    var showDataExportDialog by remember { mutableStateOf(false) }
    var showSoftDeleteDialog by remember { mutableStateOf(false) }
    var showHardDeleteDialog by remember { mutableStateOf(false) }
    var areLanguagesOpen by rememberSaveable { mutableStateOf(false) }
    var isLeavingOpen by rememberSaveable { mutableStateOf(false) }
    AccountToasts(accountMessage, accountError, onClearMessages)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val newer = appUpdateInfo?.takeIf {
            it.hasRelease && VersionComparator.isRemoteNewer(it.latestVersion, AppConfig.versionName)
        }
        if (newer != null) {
            UpdateCard(newer, isDownloadingUpdate, downloadProgress, updateStatusMessage, onDownloadInstallUpdate) {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(newer.releasePageUrl)))
            }
        }

        SettingsGroup("Learning", 0) {
            val active = enrollments.find { it.isActive }
            MenuRow(
                icon = Icons.Rounded.Language,
                color = colors.cyan,
                title = "My languages",
                subtitle = active?.let { "Learning ${it.languageName}, ${enrollments.size} in total" },
                onClick = { areLanguagesOpen = !areLanguagesOpen },
                trailing = { OpenArrow(areLanguagesOpen) },
            )
            AnimatedVisibility(areLanguagesOpen) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    enrollments.forEach { LanguageChoice(it) { onSwitchLanguage(it) } }
                    TactileButton(
                        text = "Add a language",
                        icon = Icons.Rounded.Add,
                        color = colors.bgInteractive,
                        contentColor = colors.cyan,
                        onClick = onAddLanguageClick,
                    )
                }
            }
            MenuRow(
                Icons.Rounded.Tune,
                colors.amber,
                "Change difficulty",
                "Too easy or too hard? Ask for another one.",
                onOpenDifficultyRequest,
            )
            MenuRow(
                icon = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                color = colors.emerald,
                title = "Sounds and voice",
                subtitle = if (soundEnabled) "On" else "Off",
                onClick = { onToggleSound(!soundEnabled) },
                trailing = {
                    Switch(
                        checked = soundEnabled,
                        onCheckedChange = onToggleSound,
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.bgPrimary, checkedTrackColor = colors.emerald),
                    )
                },
            )
            MenuRow(
                icon = Icons.Rounded.DarkMode,
                color = colors.indigoBright,
                title = "Appearance",
                subtitle = "${themePreference.label} theme",
                onClick = { showThemeDialog = true },
            )
            MenuRow(
                icon = Icons.Rounded.Vibration,
                color = colors.violet,
                title = "Haptic feedback",
                subtitle = if (hapticsEnabled) "On" else "Off",
                onClick = { onToggleHaptics(!hapticsEnabled) },
                trailing = {
                    Switch(
                        checked = hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.bgPrimary, checkedTrackColor = colors.violet),
                    )
                },
            )
            MenuRow(Icons.Rounded.Public, colors.violet, "Time zone", "${user.timezone}. Your streak's day ends at midnight there.", {
                showTimezoneDialog = true
            })
        }

        SettingsGroup("Account", 1) {
            if (user.isAdmin) {
                MenuRow(Icons.Rounded.AdminPanelSettings, colors.coral, "Admin", "Requests and archived accounts", onOpenAdmin)
            }
            MenuRow(
                icon = Icons.Rounded.Notifications,
                color = colors.emerald,
                title = "Notifications & preferences",
                subtitle = if (notificationsPage.unreadCount > 0) "${notificationsPage.unreadCount} unread" else "Reminders and updates",
                onClick = {
                    onLoadNotificationPrefs()
                    onLoadNotifications()
                    showNotificationsDialog = true
                },
            )
            MenuRow(
                icon = Icons.Rounded.Devices,
                color = colors.cyan,
                title = "Active devices",
                subtitle = "Manage signed-in sessions",
                onClick = {
                    onLoadActiveSessions()
                    showSessionsDialog = true
                },
            )
            MenuRow(
                icon = Icons.Rounded.Download,
                color = colors.indigoBright,
                title = "Download my data",
                subtitle = "Export a JSON copy of your account",
                onClick = { showDataExportDialog = true },
            )
            MenuRow(Icons.Rounded.LockReset, colors.amber, "Change password", null, { showChangePasswordDialog = true })
            MenuRow(
                icon = Icons.Rounded.SystemUpdate,
                color = colors.cyan,
                title = "App updates",
                subtitle = when {
                    isCheckingUpdate -> "Checking…"
                    newer != null -> "Version ${VersionComparator.normalize(newer.latestVersion)} is ready"
                    !updateStatusMessage.isNullOrBlank() -> updateStatusMessage
                    appUpdateInfo?.hasRelease == true -> "Version ${AppConfig.versionName} is the newest"
                    else -> "Version ${AppConfig.versionName}. Tap to check."
                },
                onClick = { if (!isCheckingUpdate) onCheckUpdates() },
                trailing = {
                    if (isCheckingUpdate) CircularProgressIndicator(Modifier.size(20.dp), color = colors.cyan, strokeWidth = 2.dp)
                },
            )
            MenuRow(Icons.AutoMirrored.Rounded.Logout, colors.coral, "Log out", "@${user.username}", onLogout)
        }

        SettingsGroup("Help", 2) {
            MenuRow(Icons.AutoMirrored.Rounded.HelpOutline, colors.amber, "Questions and answers", null, onOpenFaq)
            MenuRow(Icons.Rounded.SupportAgent, colors.cyan, "Contact us", null, onOpenContact)
            MenuRow(Icons.Rounded.PrivacyTip, colors.emerald, "Privacy policy", null, onOpenPrivacyPolicy)
            MenuRow(Icons.Rounded.Info, colors.violet, "About OpenWord", null, onOpenAbout)
            MenuRow(Icons.Rounded.AutoAwesome, colors.indigoBright, "Watch the intro again", null, onReplaySplash)
        }

        SettingsGroup("Leaving", 3) {
            MenuRow(
                icon = Icons.Rounded.PauseCircleOutline,
                color = colors.textMuted,
                title = "Pause or delete my account",
                subtitle = null,
                onClick = { isLeavingOpen = !isLeavingOpen },
                trailing = { OpenArrow(isLeavingOpen) },
            )
            AnimatedVisibility(isLeavingOpen) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "A paused account is hidden until an admin brings it back. A deleted one is gone for good, with all progress.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    TactileButton(
                        text = "Pause account",
                        color = colors.bgInteractive,
                        contentColor = colors.amber,
                        onClick = { showSoftDeleteDialog = true },
                    )
                    TactileButton(
                        text = "Delete account",
                        icon = Icons.Rounded.DeleteForever,
                        color = colors.coral,
                        contentColor = Color.White,
                        onClick = { showHardDeleteDialog = true },
                    )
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
        SecureScreenEffect()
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
        SecureScreenEffect()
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

    if (showThemeDialog) {
        OpenWordAlertDialog(
            title = "Appearance",
            confirmText = "Close",
            dismissText = null,
            icon = Icons.Rounded.DarkMode,
            onConfirm = { showThemeDialog = false },
            onDismiss = { showThemeDialog = false },
            extraContent = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemePreference.entries.forEach { option ->
                        val selected = option == themePreference
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) colors.cyan else colors.textPrimary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.bgInteractive else Color.Transparent)
                                .clickable {
                                    onChangeTheme(option)
                                    showThemeDialog = false
                                }
                                .padding(12.dp),
                        )
                    }
                }
            },
        )
    }

    if (showNotificationsDialog) {
        OpenWordAlertDialog(
            title = "Notifications",
            confirmText = "Preferences",
            dismissText = "Close",
            icon = Icons.Rounded.Notifications,
            onConfirm = {
                showNotificationsDialog = false
                showNotifPrefsDialog = true
            },
            onDismiss = { showNotificationsDialog = false },
            extraContent = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (notificationsPage.unreadCount > 0) {
                        Text(
                            text = "Mark all read",
                            color = colors.cyan,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clickable { onMarkAllNotificationsRead() },
                        )
                    }
                    if (notificationsPage.items.isEmpty()) {
                        Text(
                            text = "You're all caught up! Streak reminders and updates will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    } else {
                        notificationsPage.items.take(10).forEach { notif ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.bgInteractive)
                                    .padding(10.dp),
                            ) {
                                Text(
                                    notif.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (notif.isUnread) colors.cyan else colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(notif.body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                        }
                    }
                }
            },
        )
    }

    if (showNotifPrefsDialog) {
        var prefs by remember(notificationPreferences) { mutableStateOf(notificationPreferences) }
        OpenWordAlertDialog(
            title = "Notification preferences",
            confirmText = "Save",
            dismissText = "Cancel",
            icon = Icons.Rounded.Notifications,
            onConfirm = {
                onSaveNotificationPrefs(prefs)
                showNotifPrefsDialog = false
            },
            onDismiss = { showNotifPrefsDialog = false },
            extraContent = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Streak reminder emails", color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.streakEmails, onCheckedChange = { prefs = prefs.copy(streakEmails = it) })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Streak push notifications", color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.streakPushes, onCheckedChange = { prefs = prefs.copy(streakPushes = it) })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Community & league pushes", color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.communityPushes, onCheckedChange = { prefs = prefs.copy(communityPushes = it) })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Product updates (email)", color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.productEmails, onCheckedChange = { prefs = prefs.copy(productEmails = it) })
                    }
                    Text(
                        "Security alerts (password reset, lockouts) are always enabled.",
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
        )
    }

    if (showSessionsDialog) {
        OpenWordAlertDialog(
            title = "Active devices",
            confirmText = "Close",
            dismissText = null,
            icon = Icons.Rounded.Devices,
            onConfirm = { showSessionsDialog = false },
            onDismiss = { showSessionsDialog = false },
            extraContent = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (activeSessions.isEmpty()) {
                        Text("No active device sessions loaded yet.", color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        activeSessions.forEach { session ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.bgInteractive)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        session.deviceLabel + if (session.isCurrent) " (This device)" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        session.lastActiveAt.take(16).replace('T', ' '),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted,
                                    )
                                }
                                if (!session.isCurrent) {
                                    Text(
                                        "Sign out",
                                        color = colors.coral,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.clickable { onRevokeSession(session.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            },
        )
    }

    if (showDataExportDialog) {
        SecureScreenEffect()
        var password by remember { mutableStateOf("") }
        var showPw by remember { mutableStateOf(false) }
        OpenWordAlertDialog(
            title = "Download my data",
            message = "Enter your password to export a machine-readable JSON copy of your OpenWord profile, enrollments, achievements, avatars, posts, and preferences.",
            confirmText = "Export JSON",
            dismissText = "Cancel",
            icon = Icons.Rounded.Download,
            isLoading = isExportingData,
            confirmEnabled = password.isNotBlank(),
            onConfirm = {
                onExportData(password) { json ->
                    showDataExportDialog = false
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "OpenWord Personal Data Export")
                        putExtra(Intent.EXTRA_TEXT, json)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Save or share your data export"))
                    }
                }
            },
            onDismiss = { showDataExportDialog = false },
            extraContent = {
                OpenWordTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Current Password",
                    isPassword = true,
                    passwordVisible = showPw,
                    onTogglePassword = { showPw = !showPw },
                    keyboardType = KeyboardType.Password,
                )
            },
        )
    }

    if (showTimezoneDialog) {
        val commonTimezones = listOf(
            user.timezone,
            java.util.TimeZone.getDefault().id,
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
        ).distinct()
        OpenWordAlertDialog(
            title = "Your time zone",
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
private fun SettingsGroup(title: String, index: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.appear(index), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading(title, Modifier.padding(top = 4.dp))
        SoftCard(content = content)
    }
}

@Composable
private fun OpenArrow(isOpen: Boolean) {
    val turn by animateFloatAsState(if (isOpen) 180f else 0f, spring(0.5f, 400f), label = "arrow")
    Icon(
        Icons.Rounded.ExpandMore,
        contentDescription = if (isOpen) "Close" else "Open",
        tint = LocalOpenWordColors.current.textMuted,
        modifier = Modifier.graphicsLayer { rotationZ = turn },
    )
}

@Composable
private fun LanguageChoice(enrollment: EnrollmentDto, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyClick(onClick = onClick)
            .background(if (enrollment.isActive) colors.cyan.copy(alpha = 0.14f) else colors.bgInteractive, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = enrollment.languageName,
                style = MaterialTheme.typography.titleMedium,
                color = if (enrollment.isActive) colors.cyan else colors.textPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${enrollment.difficulty.replaceFirstChar { it.uppercase() }}, level ${enrollment.currentChapterNumber}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        if (enrollment.isActive) Icon(Icons.Rounded.CheckCircle, contentDescription = "Learning now", tint = colors.cyan)
    }
}

/** Offers the newer version at the very top, with what is new in it. */
@Composable
private fun UpdateCard(
    update: AppUpdateInfoDto,
    isDownloading: Boolean,
    progress: Float?,
    statusMessage: String?,
    onInstall: (url: String, fileName: String?) -> Unit,
    onOpenPage: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    var areNotesOpen by rememberSaveable { mutableStateOf(false) }
    SoftCard(Modifier.appear(), borderColor = colors.emerald) {
        AtlasSays(AtlasMood.CHEER, "Version ${VersionComparator.normalize(update.latestVersion)} is ready for you!", height = 96.dp)
        if (!statusMessage.isNullOrBlank()) {
            Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        AnimatedVisibility(areNotesOpen) {
            Text(
                text = MarkdownFormatter.toAnnotatedString(update.releaseNotes, codeColor = colors.cyan),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        val apkUrl = update.apkDownloadUrl
        when {
            isDownloading -> {
                FillBar(progress ?: 0f, colors.emerald, Modifier.fillMaxWidth(), height = 14.dp)
                Text("Downloading ${((progress ?: 0f) * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = colors.emerald)
            }
            !apkUrl.isNullOrBlank() -> TactileButton(
                text = "Update now",
                icon = Icons.Rounded.Download,
                color = colors.emerald,
                onClick = { onInstall(apkUrl, update.apkFileName) },
            )
            update.releasePageUrl.isNotBlank() -> TactileButton("Open the download page", onOpenPage, color = colors.emerald)
        }
        Text(
            text = if (areNotesOpen) "Hide what's new" else "See what's new",
            style = MaterialTheme.typography.labelLarge,
            color = colors.cyan,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .bouncyClick { areNotesOpen = !areNotesOpen }
                .padding(vertical = 8.dp),
        )
    }
}

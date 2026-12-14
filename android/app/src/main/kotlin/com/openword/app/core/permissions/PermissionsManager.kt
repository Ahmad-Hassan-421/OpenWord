package com.openword.app.core.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.openword.app.ui.components.OpenWordAlertDialog

object PermissionsManager {
    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasMicrophonePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun galleryFallbackPermission(): String? {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> Manifest.permission.READ_MEDIA_IMAGES
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2 -> Manifest.permission.READ_EXTERNAL_STORAGE
            else -> null
        }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun shouldShowRationale(context: Context, permission: String): Boolean {
        val activity = context as? Activity ?: return false
        return ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    }
}

@Composable
fun NotificationPermissionPrompt(
    visible: Boolean,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    var showSettingsRedirect by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onDone()
        } else {
            val canAskAgain = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                PermissionsManager.shouldShowRationale(context, Manifest.permission.POST_NOTIFICATIONS)
            if (!canAskAgain) {
                showSettingsRedirect = true
            } else {
                onDone()
            }
        }
    }

    if (visible && !showSettingsRedirect) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || PermissionsManager.hasNotificationPermission(context)) {
            onDone()
        } else {
            OpenWordAlertDialog(
                title = "Stay on Track with Streak Reminders",
                message = "Allow OpenWord notifications so we can gently remind you before midnight if your daily streak is at risk.",
                confirmText = "Allow Notifications",
                dismissText = "Not Now",
                icon = Icons.Rounded.NotificationsActive,
                onConfirm = {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                onDismiss = onDone,
            )
        }
    }

    if (showSettingsRedirect) {
        PermanentlyDeniedPermissionDialog(
            permissionName = "Notifications",
            reason = "Notifications are disabled in system settings. Enable them anytime to receive streak reminders.",
            icon = Icons.Rounded.NotificationsActive,
            onDismiss = {
                showSettingsRedirect = false
                onDone()
            },
        )
    }
}

@Composable
fun PermanentlyDeniedPermissionDialog(
    permissionName: String,
    reason: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.Mic,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    OpenWordAlertDialog(
        title = "$permissionName Permission Needed",
        message = reason,
        confirmText = "Open App Settings",
        dismissText = "Cancel",
        icon = icon,
        onConfirm = {
            PermissionsManager.openAppSettings(context)
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}

@Composable
fun rememberGalleryPermissionHandler(
    onLaunchPicker: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    var showDeniedDialog by remember { mutableStateOf(false) }

    val fallbackPerm = PermissionsManager.galleryFallbackPermission()
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onLaunchPicker()
        } else if (fallbackPerm != null && !PermissionsManager.shouldShowRationale(context, fallbackPerm)) {
            showDeniedDialog = true
        }
    }

    if (showDeniedDialog) {
        PermanentlyDeniedPermissionDialog(
            permissionName = "Photos",
            reason = "Please allow photo access in Android Settings to choose a profile picture.",
            icon = Icons.Rounded.PhotoLibrary,
            onDismiss = { showDeniedDialog = false },
        )
    }

    return {
        // Android Photo Picker (PickVisualMedia) needs no runtime permission on Android 11+,
        // and we gracefully launch directly with fallback permission check if required.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R || fallbackPerm == null ||
            ContextCompat.checkSelfPermission(context, fallbackPerm) == PackageManager.PERMISSION_GRANTED
        ) {
            onLaunchPicker()
        } else {
            permLauncher.launch(fallbackPerm)
        }
    }
}

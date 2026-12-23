package com.openword.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.AppUpdateInfoDto
import com.openword.app.core.util.MarkdownFormatter
import com.openword.app.core.util.VersionComparator
import com.openword.app.ui.theme.LocalOpenWordColors

/** Offers a new version, and shows how far its download is. */
@Composable
fun AppUpdateDialog(
    info: AppUpdateInfoDto,
    isDownloading: Boolean,
    downloadProgress: Float?,
    statusMessage: String?,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    OpenWordAlertDialog(
        title = "Version ${VersionComparator.normalize(info.latestVersion)} is here",
        confirmText = if (isDownloading) "Downloading" else "Update now",
        dismissText = "Later",
        icon = Icons.Rounded.SystemUpdate,
        isLoading = isDownloading,
        onConfirm = onUpdate,
        onDismiss = onLater,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = MarkdownFormatter.toAnnotatedString(info.releaseNotes, codeColor = colors.cyan),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState()),
            )
            if (isDownloading) FillBar(downloadProgress ?: 0f, colors.emerald, Modifier.fillMaxWidth())
            if (!statusMessage.isNullOrBlank()) {
                Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            }
        }
    }
}

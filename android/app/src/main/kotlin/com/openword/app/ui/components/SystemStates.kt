package com.openword.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openword.app.ui.theme.LocalOpenWordColors

/** Persistent top connectivity indicator shown when offline (SDPRG 02.16). */
@Composable
fun OfflineBanner(
    isOffline: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    AnimatedVisibility(
        visible = isOffline,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.amber.copy(alpha = 0.94f))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = colors.bgPrimary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "You're offline. Saved lessons still work.",
                style = MaterialTheme.typography.labelLarge,
                color = colors.bgPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Branded scroll-to-top FAB for long feeds/lists (SDPRG 02.08). */
@Composable
fun ScrollToTopFab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = colors.bgElevated,
            contentColor = colors.cyan,
            modifier = Modifier.semantics { contentDescription = "Scroll to top" },
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Scroll to top")
        }
    }
}

/** Branded dropdown selector matching OpenWord design tokens (SDPRG 02.06). */
@Composable
fun <T> AppDropdown(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Choose...",
) {
    val colors = LocalOpenWordColors.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (label.isNotBlank()) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.bgInteractive)
                    .clickable { expanded = true }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = selected?.let(optionLabel) ?: placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (selected != null) colors.textPrimary else colors.textMuted,
                )
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Open options", tint = colors.textSecondary)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.bgElevated,
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option), color = colors.textPrimary) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

/** Full-screen branded maintenance mode screen (SDPRG 02.15). */
@Composable
fun MaintenanceScreen(
    message: String,
    onRetry: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    BrandedFullScreenNotice(
        icon = Icons.Rounded.Build,
        title = "Quick Maintenance",
        message = message.ifBlank { "OpenWord is being updated. Please try again in a few minutes." },
        accent = colors.amber,
        actionLabel = "Try Again",
        onAction = onRetry,
    )
}

/** Full-screen blocking update prompt when app version < minSupportedVersion (SDPRG 02.15, 08.23). */
@Composable
fun ForceUpdateScreen(
    minVersion: String,
    onOpenDownload: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    BrandedFullScreenNotice(
        icon = Icons.Rounded.SystemUpdate,
        title = "Update Required",
        message = "Please update OpenWord to version $minVersion or newer to keep learning safely.",
        accent = colors.cyan,
        actionLabel = "Download Update",
        onAction = onOpenDownload,
    )
}

/** Full-screen fallback for unknown routes or invalid deep links (SDPRG 02.15). */
@Composable
fun NotFoundRouteScreen(onGoHome: () -> Unit) {
    val colors = LocalOpenWordColors.current
    BrandedFullScreenNotice(
        icon = Icons.Rounded.ErrorOutline,
        title = "Page Not Found",
        message = "We couldn't open that screen. Let's take you back home.",
        accent = colors.coral,
        actionLabel = "Go Home",
        onAction = onGoHome,
    )
}

@Composable
private fun BrandedFullScreenNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    accent: androidx.compose.ui.graphics.Color,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(48.dp))
                Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary, textAlign = TextAlign.Center)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, textAlign = TextAlign.Center)
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = colors.bgPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(actionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

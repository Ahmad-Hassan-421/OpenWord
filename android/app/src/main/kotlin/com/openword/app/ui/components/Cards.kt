package com.openword.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openword.app.ui.theme.LocalOpenWordColors

private val CardShape = RoundedCornerShape(20.dp)

/** The plain box that content sits in. With [onClick] it can be pressed as a whole. */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LocalOpenWordColors.current.glassStroke,
    padding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalOpenWordColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.bouncyClick(onClick = onClick) else Modifier)
            .background(colors.bgElevated, CardShape)
            .border(1.5.dp, borderColor, CardShape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** A heading with an optional link on the right. */
@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier, linkText: String? = null, onLink: () -> Unit = {}) {
    val colors = LocalOpenWordColors.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f),
        )
        if (linkText != null) {
            Text(
                text = linkText,
                style = MaterialTheme.typography.labelLarge,
                color = colors.cyan,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .bouncyClick(onClick = onLink)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
fun IconTile(icon: ImageVector, color: Color, size: Dp = 42.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .background(color.copy(alpha = 0.18f), RoundedCornerShape(size * 0.32f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.55f)) }
}

/** One line of a menu: a coloured icon, what it is, and an arrow or something else on the right. */
@Composable
fun MenuRow(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = LocalOpenWordColors.current.textMuted,
        )
    },
) {
    val colors = LocalOpenWordColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClick(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(icon, color)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}

/** The title of a screen that was opened from another one. */
@Composable
fun BackBar(title: String, onBack: () -> Unit) {
    val colors = LocalOpenWordColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bgElevated)
            .statusBarsPadding()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .bouncyClick(label = "Back", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
    }
}

/** A choice that stays marked, for filters and categories. */
@Composable
fun ChoiceChip(text: String, isSelected: Boolean, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (isSelected) colors.bgPrimary else colors.textSecondary,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = modifier
            .bouncyClick(onClick = onClick)
            .background(if (isSelected) color else colors.bgInteractive, CircleShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

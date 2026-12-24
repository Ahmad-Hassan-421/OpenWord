package com.openword.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openword.app.R
import com.openword.app.core.config.AppConfig
import com.openword.app.ui.components.MenuRow
import com.openword.app.ui.components.SoftCard
import com.openword.app.ui.theme.LocalOpenWordColors



private val supportedLanguageNames = listOf(
    "English",
    "Spanish (Español)",
    "French (Français)",
    "Japanese (日本語)",
    "German (Deutsch)",
    "Korean (한국어)",
    "Italian (Italiano)",
    "Mandarin Chinese (中文)",
    "Portuguese (Português)",
    "Urdu (اردو • RTL)",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.clickable(onClick = onBack),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.cyan)
            Text("Back", color = colors.cyan, style = MaterialTheme.typography.labelLarge)
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, colors.glassStroke),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.openword_logo),
                    contentDescription = "OpenWord Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(22.dp)),
                )
                Text(
                    text = AppConfig.APP_NAME,
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = "v${AppConfig.versionName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.cyan,
                )
                Text(
                    text = "Learn a few words, then use them in real sentences. Listen, read and speak as often as you like, free and without limits.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }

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
                    text = "Our 10 languages",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.amber,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    supportedLanguageNames.forEach { lang ->
                        Text(
                            text = lang,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.bgInteractive)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        SoftCard {
            Text("Thank you", style = MaterialTheme.typography.titleLarge, color = colors.amber)
            Text(
                text = "The lessons stand on the work of volunteers. We shortened, selected and arranged it for this course.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            MenuRow(
                icon = Icons.Rounded.ChatBubbleOutline,
                color = colors.cyan,
                title = "Tatoeba",
                subtitle = "Example sentences and translations from tatoeba.org, licence CC BY 2.0 FR",
                onClick = { uriHandler.openUri("https://creativecommons.org/licenses/by/2.0/fr/") },
            )
            MenuRow(
                icon = Icons.Rounded.AutoStories,
                color = colors.emerald,
                title = "Wiktionary",
                subtitle = "Word meanings and forms from wiktionary.org by way of kaikki.org, licence CC BY-SA 4.0",
                onClick = { uriHandler.openUri("https://creativecommons.org/licenses/by-sa/4.0/") },
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

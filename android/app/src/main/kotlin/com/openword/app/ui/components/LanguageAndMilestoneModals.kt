package com.openword.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.LanguageDto
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun MilestoneCompletionDialog(
    reachedLevel: Int,
    languageName: String,
    isExtending: Boolean,
    onExtend100: () -> Unit,
    onDecline: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    AlertDialog(
        onDismissRequest = { if (!isExtending) onDecline() },
        containerColor = colors.bgElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = "Milestone",
                tint = colors.amber,
                modifier = Modifier.size(44.dp),
            )
        },
        title = {
            Text(
                text = "Level $reachedLevel Mastered!",
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Congratulations! You completed all $reachedLevel Levels of $languageName. Do you want to continue learning more?",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Gemini AI can generate 100 brand-new escalating Levels (${reachedLevel + 1}–${reachedLevel + 100}) while preserving the 5+1 Grammar Mastery loop.",
                    color = colors.cyan,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onExtend100,
                enabled = !isExtending,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.emerald,
                    contentColor = colors.bgPrimary,
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (isExtending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = colors.bgPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Generating 100 Levels...", softWrap = false, maxLines = 1)
                } else {
                    Text(
                        text = "Yes, Generate 100 More Levels",
                        fontWeight = FontWeight.Bold,
                        softWrap = false,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDecline,
                enabled = !isExtending,
                border = BorderStroke(1.dp, colors.glassStroke),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "No, I'm Done for Now",
                    color = colors.textSecondary,
                    softWrap = false,
                    maxLines = 1,
                )
            }
        },
    )
}

@Composable
fun LearnNewLanguagePromptDialog(
    onAcceptNewLanguage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.bgElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = "New Language",
                tint = colors.cyan,
                modifier = Modifier.size(40.dp),
            )
        },
        title = {
            Text(
                text = "Would you like to learn a new language?",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = "You can start another language from our Top 10 catalog with its own independent 500-level roadmap while keeping all your current progress intact.",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onAcceptNewLanguage,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.cyan,
                    contentColor = colors.bgPrimary,
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Yes, Pick a Language",
                    fontWeight = FontWeight.Bold,
                    softWrap = false,
                    maxLines = 1,
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, colors.glassStroke),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("Not Now", color = colors.textSecondary, softWrap = false, maxLines = 1)
            }
        },
    )
}

@Composable
fun AddLanguageDialog(
    languages: List<LanguageDto>,
    existingEnrollments: List<EnrollmentDto>,
    isSubmitting: Boolean,
    onEnroll: (languageCode: String, difficulty: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val enrolledCodes = remember(existingEnrollments) { existingEnrollments.map { it.languageCode }.toSet() }
    val availableLanguages = remember(languages, enrolledCodes) {
        languages.filter { it.code !in enrolledCodes }
    }
    var selectedCode by remember(availableLanguages) {
        mutableStateOf(availableLanguages.firstOrNull()?.code.orEmpty())
    }
    var selectedDifficulty by remember { mutableStateOf("beginner") }

    Dialog(onDismissRequest = { if (!isSubmitting) onDismiss() }) {
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, colors.glassStroke),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Add Language",
                        tint = colors.cyan,
                    )
                    Text(
                        text = "Add a New Language",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                }

                if (availableLanguages.isEmpty()) {
                    Text(
                        text = "You are already enrolled in all 10 OpenWord languages! Switch between them anytime using the top language selector.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.emerald,
                    )
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.indigo, contentColor = Color.White),
                    ) {
                        Text("Got It")
                    }
                } else {
                    Text(
                        text = "Select Language (${availableLanguages.size} remaining)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.cyan,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableLanguages.forEach { lang ->
                            val selected = lang.code == selectedCode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) colors.bgInteractive else colors.bgPrimary)
                                    .clickable { selectedCode = lang.code }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${lang.name} • ${lang.nativeName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) colors.cyan else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (lang.isRtl) {
                                        Text(
                                            text = "Full RTL Script Support",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.amber,
                                        )
                                    }
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = colors.cyan,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Starting Difficulty",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.amber,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("beginner", "intermediate", "advanced", "fluent").chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { tier ->
                                    val sel = selectedDifficulty == tier
                                    Text(
                                        text = tier.replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (sel) colors.bgPrimary else colors.textSecondary,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        softWrap = false,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (sel) colors.amber else colors.bgInteractive)
                                            .clickable { selectedDifficulty = tier }
                                            .padding(vertical = 10.dp, horizontal = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isSubmitting,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, colors.glassStroke),
                        ) {
                            Text("Cancel", color = colors.textSecondary, softWrap = false, maxLines = 1)
                        }
                        Button(
                            onClick = { onEnroll(selectedCode, selectedDifficulty) },
                            enabled = !isSubmitting && selectedCode.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1.4f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = colors.bgPrimary,
                            ),
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = colors.bgPrimary,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text("Start 500 Levels", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

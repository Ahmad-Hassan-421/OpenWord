package com.openword.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.openword.app.core.model.DifficultyChangeRequestDto
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun DifficultyRequestScreen(
    enrollments: List<EnrollmentDto>,
    activeEnrollment: EnrollmentDto?,
    myRequests: List<DifficultyChangeRequestDto>,
    isSubmitting: Boolean,
    successMessage: String?,
    errorMessage: String?,
    onLoadRequests: () -> Unit,
    onSubmitRequest: (enrollmentId: String, requestedDifficulty: String, reason: String?) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalOpenWordColors.current

    LaunchedEffect(Unit) {
        onLoadRequests()
    }

    var selectedEnrollmentId by remember(activeEnrollment?.id, enrollments) {
        mutableStateOf(activeEnrollment?.id ?: enrollments.firstOrNull()?.id.orEmpty())
    }
    val selectedEnrollment = enrollments.firstOrNull { it.id == selectedEnrollmentId } ?: activeEnrollment

    var requestedDifficulty by remember(selectedEnrollment?.difficulty) {
        val current = selectedEnrollment?.difficulty ?: "beginner"
        val fallback = listOf("beginner", "intermediate", "advanced", "fluent").firstOrNull { it != current } ?: "intermediate"
        mutableStateOf(fallback)
    }
    var reason by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.clickable { onBack() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.cyan)
            Text("Back to Settings", color = colors.cyan, style = MaterialTheme.typography.labelLarge)
        }

        Text(
            text = "Request Difficulty Change",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
        )

        ErrorBanner(errorMessage)

        if (!successMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.emerald.copy(alpha = 0.14f))
                    .border(1.dp, colors.emerald.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
            ) {
                Text(text = successMessage, color = colors.emerald, style = MaterialTheme.typography.bodyMedium)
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "1. Select Enrolled Language",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.cyan,
                )

                enrollments.forEach { e ->
                    val sel = e.id == selectedEnrollmentId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) colors.bgInteractive else colors.bgPrimary)
                            .border(1.dp, if (sel) colors.cyan else colors.glassStroke, RoundedCornerShape(12.dp))
                            .clickable { selectedEnrollmentId = e.id }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${e.languageName} (Level ${e.currentChapterNumber})",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = e.difficulty.replaceFirstChar { it.uppercase() },
                            color = colors.amber,
                            style = MaterialTheme.typography.labelLarge,
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                }

                Text(
                    text = "2. Choose Target Difficulty Tier",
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
                                val isCurrent = selectedEnrollment?.difficulty == tier
                                val sel = requestedDifficulty == tier
                                Text(
                                    text = tier.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = when {
                                        isCurrent -> colors.textMuted
                                        sel -> colors.bgPrimary
                                        else -> colors.textPrimary
                                    },
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    softWrap = false,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isCurrent -> colors.bgPrimary
                                                sel -> colors.amber
                                                else -> colors.bgInteractive
                                            },
                                        )
                                        .clickable(enabled = !isCurrent) { requestedDifficulty = tier }
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (Optional)") },
                    placeholder = { Text("e.g. Lessons feel too easy/hard for me") },
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.bgInteractive,
                        unfocusedContainerColor = colors.bgInteractive,
                        focusedBorderColor = colors.cyan,
                        unfocusedBorderColor = colors.glassStroke,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = {
                        if (selectedEnrollment != null) {
                            onSubmitRequest(selectedEnrollment.id, requestedDifficulty, reason.trim().ifBlank { null })
                        }
                    },
                    enabled = !isSubmitting && selectedEnrollment != null && selectedEnrollment.difficulty != requestedDifficulty,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.indigo,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.cyan, strokeWidth = 2.dp)
                    } else {
                        Text("Submit Difficulty Request", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Request History
        Text(
            text = "Your Request History",
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
        )

        if (myRequests.isEmpty()) {
            Text(
                text = "No difficulty change requests submitted yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        } else {
            myRequests.forEach { req ->
                val statusColor = when (req.status) {
                    "approved" -> colors.emerald
                    "rejected" -> colors.coral
                    else -> colors.amber
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${req.languageName} • Level ${req.currentChapterAtRequest}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = req.status.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                                softWrap = false,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = "${req.currentDifficulty.replaceFirstChar { it.uppercase() }} → ${req.requestedDifficulty.replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.cyan,
                        )
                        if (!req.reason.isNullOrBlank()) {
                            Text(
                                text = "Reason: ${req.reason}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                        if (!req.adminNote.isNullOrBlank()) {
                            Text(
                                text = "Admin Note: ${req.adminNote}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = statusColor,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

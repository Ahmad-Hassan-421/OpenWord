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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.DifficultyChangeRequestDto
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun AdminPanelScreen(
    requests: List<DifficultyChangeRequestDto>,
    isLoading: Boolean,
    successMessage: String?,
    errorMessage: String?,
    onLoadRequests: (statusFilter: String) -> Unit,
    onApprove: (id: String, note: String?, currentFilter: String) -> Unit,
    onReject: (id: String, note: String?, currentFilter: String) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    var statusFilter by remember { mutableStateOf("pending") }
    var decisionTarget by remember { mutableStateOf<Pair<DifficultyChangeRequestDto, Boolean>?>(null) }

    LaunchedEffect(statusFilter) {
        onLoadRequests(statusFilter)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AdminPanelSettings,
                contentDescription = "Admin Panel",
                tint = colors.amber,
                modifier = Modifier.size(30.dp),
            )
            Column {
                Text(
                    text = "Admin Difficulty Queue",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Approvals trigger forward-only roadmap updates & email/push alerts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }

        // Filter Chips
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("pending" to "Pending", "all" to "All Requests").forEach { (key, label) ->
                val sel = statusFilter == key
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) colors.indigo else colors.bgElevated)
                        .border(1.dp, if (sel) colors.cyan else colors.glassStroke, RoundedCornerShape(10.dp))
                        .clickable { statusFilter = key }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (sel) Color.White else colors.textSecondary,
                    )
                }
            }
        }

        ErrorBanner(errorMessage)

        if (!successMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.emerald.copy(alpha = 0.14f))
                    .padding(12.dp),
            ) {
                Text(text = successMessage, color = colors.emerald, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.cyan)
            }
        } else if (requests.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                border = BorderStroke(1.dp, colors.glassStroke),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No ${if (statusFilter == "pending") "pending " else ""}difficulty change requests right now.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            requests.forEach { item ->
                val statusColor = when (item.status) {
                    "approved" -> colors.emerald
                    "rejected" -> colors.coral
                    else -> colors.amber
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "${item.userDisplayName} (@${item.userUsername})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = item.userEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }
                            Text(
                                text = item.status.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Text(
                            text = "${item.languageName} • Level ${item.currentChapterAtRequest}: ${item.currentDifficulty.uppercase()} → ${item.requestedDifficulty.uppercase()}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.cyan,
                            fontWeight = FontWeight.SemiBold,
                        )

                        if (!item.reason.isNullOrBlank()) {
                            Text(
                                text = "Reason: ${item.reason}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }

                        if (!item.adminNote.isNullOrBlank()) {
                            Text(
                                text = "Admin Note: ${item.adminNote}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = statusColor,
                            )
                        }

                        if (item.status == "pending") {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { decisionTarget = item to false },
                                    border = BorderStroke(1.dp, colors.coral),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.coral, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reject", color = colors.coral)
                                }

                                Button(
                                    onClick = { decisionTarget = item to true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.emerald,
                                        contentColor = colors.bgPrimary,
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Approve", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingDecision = decisionTarget
    if (pendingDecision != null) {
        val (item, isApprove) = pendingDecision
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { decisionTarget = null },
            containerColor = colors.bgElevated,
            title = {
                Text(
                    text = if (isApprove) "Approve Difficulty Change?" else "Reject Difficulty Request?",
                    color = colors.textPrimary,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isApprove) {
                            "This updates ${item.userDisplayName}'s ${item.languageName} plan to ${item.requestedDifficulty.uppercase()} strictly from Level ${item.currentChapterAtRequest} forward (preserving completed levels)."
                        } else {
                            "Optionally include feedback explaining why this request was declined."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Admin Note (Optional)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.bgInteractive,
                            unfocusedContainerColor = colors.bgInteractive,
                            focusedBorderColor = colors.cyan,
                            unfocusedBorderColor = colors.glassStroke,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanNote = note.trim().ifBlank { null }
                        if (isApprove) {
                            onApprove(item.id, cleanNote, statusFilter)
                        } else {
                            onReject(item.id, cleanNote, statusFilter)
                        }
                        decisionTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isApprove) colors.emerald else colors.coral,
                        contentColor = colors.bgPrimary,
                    ),
                ) {
                    Text(if (isApprove) "Confirm Approve" else "Confirm Reject", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { decisionTarget = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            },
        )
    }
}

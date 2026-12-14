package com.openword.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.ArchivedUserDto
import com.openword.app.core.model.DifficultyChangeRequestDto
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.components.ListRowSkeleton
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.OpenWordAlertDialog
import com.openword.app.ui.components.OpenWordAvatar
import com.openword.app.ui.components.OpenWordEmptyState
import com.openword.app.ui.theme.LocalOpenWordColors

private sealed interface AdminRow {
    data class RequestItem(val item: DifficultyChangeRequestDto) : AdminRow
    data class ArchivedUsersHeader(val count: Int) : AdminRow
    data class ArchivedUserItem(val user: ArchivedUserDto) : AdminRow
    data object ArchivedUsersEmpty : AdminRow
}

@Composable
fun AdminPanelScreen(
    requests: List<DifficultyChangeRequestDto>,
    archivedUsers: List<ArchivedUserDto>,
    lastArchivedRequestId: String?,
    isLoading: Boolean,
    hasMore: Boolean = false,
    successMessage: String?,
    errorMessage: String?,
    onLoadRequests: (statusFilter: String) -> Unit,
    onLoadMoreRequests: (statusFilter: String) -> Unit = {},
    onLoadArchivedUsers: () -> Unit,
    onApprove: (id: String, note: String?, currentFilter: String) -> Unit,
    onReject: (id: String, note: String?, currentFilter: String) -> Unit,
    onArchiveRequest: (id: String, currentFilter: String) -> Unit,
    onRestoreRequest: (id: String, currentFilter: String) -> Unit,
    onPurgeRequest: (id: String, currentFilter: String) -> Unit,
    onRestoreUser: (userId: String) -> Unit,
    onPurgeUser: (userId: String) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val toast = LocalToastController.current
    val listState = rememberLazyListState()
    var statusFilter by remember { mutableStateOf("pending") }
    var decisionTarget by remember { mutableStateOf<Pair<DifficultyChangeRequestDto, Boolean>?>(null) }

    LaunchedEffect(statusFilter) {
        onLoadRequests(statusFilter)
        if (statusFilter == "archived") {
            onLoadArchivedUsers()
        }
    }

    LaunchedEffect(successMessage, lastArchivedRequestId) {
        if (!successMessage.isNullOrBlank()) {
            if (!lastArchivedRequestId.isNullOrBlank()) {
                toast.showInfo(
                    message = successMessage,
                    actionLabel = "UNDO",
                    onAction = { onRestoreRequest(lastArchivedRequestId, statusFilter) },
                )
            } else {
                toast.showSuccess(successMessage)
            }
        }
    }

    val flatRows = remember(requests, archivedUsers, statusFilter) {
        buildList {
            requests.forEach { add(AdminRow.RequestItem(it)) }
            if (statusFilter == "archived") {
                add(AdminRow.ArchivedUsersHeader(archivedUsers.size))
                if (archivedUsers.isEmpty()) {
                    add(AdminRow.ArchivedUsersEmpty)
                } else {
                    archivedUsers.forEach { add(AdminRow.ArchivedUserItem(it)) }
                }
            }
        }
    }

    val shouldLoadMore by remember(flatRows.size, hasMore, isLoading) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            hasMore && !isLoading && requests.isNotEmpty() && lastVisible >= flatRows.size - 2
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadMoreRequests(statusFilter)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "admin_header", contentType = "header") {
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
                        text = "Admin Control Queue",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Forward-only difficulty approvals, archives & account recovery",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        item(key = "admin_filter_chips", contentType = "chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "pending" to "Pending",
                    "all" to "All",
                    "archived" to "Archived / Restore",
                ).forEach { (key, label) ->
                    val sel = statusFilter == key
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) colors.indigo else colors.bgElevated)
                            .border(1.dp, if (sel) colors.cyan else colors.glassStroke, RoundedCornerShape(10.dp))
                            .clickable { statusFilter = key }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sel) Color.White else colors.textSecondary,
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            item(key = "admin_error_banner", contentType = "error") {
                ErrorBanner(errorMessage)
            }
        }

        if (isLoading && requests.isEmpty()) {
            item(key = "admin_skeleton", contentType = "skeleton") {
                ListRowSkeleton(count = 4)
            }
        } else {
            if (requests.isEmpty() && statusFilter != "archived") {
                item(key = "admin_empty_requests", contentType = "empty") {
                    OpenWordEmptyState(
                        title = "Queue Clear",
                        subtitle = "No $statusFilter difficulty change requests.",
                        icon = Icons.Rounded.Inbox,
                    )
                }
            } else {
                if (requests.isEmpty() && statusFilter == "archived") {
                    item(key = "admin_empty_archived_reqs", contentType = "empty") {
                        Text(
                            text = "No archived difficulty requests.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
                items(
                    items = flatRows,
                    key = { row ->
                        when (row) {
                            is AdminRow.RequestItem -> "req_${row.item.id}"
                            is AdminRow.ArchivedUsersHeader -> "arch_hdr"
                            is AdminRow.ArchivedUserItem -> "usr_${row.user.id}"
                            AdminRow.ArchivedUsersEmpty -> "arch_empty"
                        }
                    },
                    contentType = { row ->
                        when (row) {
                            is AdminRow.RequestItem -> "request_item"
                            is AdminRow.ArchivedUsersHeader -> "archived_header"
                            is AdminRow.ArchivedUserItem -> "archived_user"
                            AdminRow.ArchivedUsersEmpty -> "archived_empty"
                        }
                    },
                ) { row ->
                    when (row) {
                        is AdminRow.RequestItem -> {
                            val item = row.item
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
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            OpenWordAvatar(
                                                avatarUrl = item.userAvatarUrl,
                                                contentDescription = "User Avatar",
                                                size = 36.dp,
                                                borderWidth = 1.dp,
                                                borderColor = colors.cyan.copy(alpha = 0.5f),
                                            )
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = "${item.userDisplayName} (@${item.userUsername})",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = item.userEmail,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.status.uppercase(),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = statusColor,
                                            fontWeight = FontWeight.Bold,
                                            softWrap = false,
                                            maxLines = 1,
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

                                    if (statusFilter == "archived") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            OutlinedButton(
                                                onClick = { onRestoreRequest(item.id, statusFilter) },
                                                border = BorderStroke(1.dp, colors.emerald),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, tint = colors.emerald, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Restore", color = colors.emerald, softWrap = false, maxLines = 1)
                                            }
                                            Button(
                                                onClick = { onPurgeRequest(item.id, statusFilter) },
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.coral, contentColor = Color.White),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Purge", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
                                            }
                                        }
                                    } else {
                                        if (item.status == "pending") {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                OutlinedButton(
                                                    onClick = { decisionTarget = item to false },
                                                    border = BorderStroke(1.dp, colors.coral),
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.coral, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Reject", color = colors.coral, softWrap = false, maxLines = 1)
                                                }

                                                Button(
                                                    onClick = { decisionTarget = item to true },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = colors.emerald,
                                                        contentColor = colors.bgPrimary,
                                                    ),
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Approve", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
                                                }
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { onArchiveRequest(item.id, statusFilter) },
                                            border = BorderStroke(1.dp, colors.glassStroke),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Icon(Icons.Rounded.Archive, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Soft-Archive Request", color = colors.textSecondary, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        is AdminRow.ArchivedUsersHeader -> {
                            Text(
                                text = "Deactivated Accounts (${row.count})",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.amber,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }

                        AdminRow.ArchivedUsersEmpty -> {
                            Text(
                                text = "No deactivated user accounts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }

                        is AdminRow.ArchivedUserItem -> {
                            val u = row.user
                            Card(
                                colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                                border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${u.displayName} (@${u.username})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "${u.email} • ${u.totalXp} XP • ${u.currentStreak}d streak",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { onRestoreUser(u.id) },
                                            border = BorderStroke(1.dp, colors.emerald),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("Restore User", color = colors.emerald, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Button(
                                            onClick = { onPurgeUser(u.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.coral, contentColor = Color.White),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("Purge Permanently", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (hasMore) {
                item(key = "admin_pagination_footer", contentType = "loader") {
                    if (isLoading) {
                        ListRowSkeleton(count = 2)
                    } else {
                        OutlinedButton(
                            onClick = { onLoadMoreRequests(statusFilter) },
                            border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Load More Requests", color = colors.cyan)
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
        OpenWordAlertDialog(
            title = if (isApprove) "Approve Difficulty Change?" else "Reject Difficulty Request?",
            message = if (isApprove) {
                "Updates ${item.userDisplayName}'s ${item.languageName} plan to ${item.requestedDifficulty.uppercase()} strictly from Level ${item.currentChapterAtRequest} forward (preserving completed levels)."
            } else {
                "Optionally include feedback explaining why this request was declined."
            },
            confirmText = if (isApprove) "Confirm Approve" else "Confirm Reject",
            dismissText = "Cancel",
            icon = if (isApprove) Icons.Rounded.Check else Icons.Rounded.Close,
            isDestructive = !isApprove,
            onConfirm = {
                val cleanNote = note.trim().ifBlank { null }
                if (isApprove) {
                    onApprove(item.id, cleanNote, statusFilter)
                } else {
                    onReject(item.id, cleanNote, statusFilter)
                }
                decisionTarget = null
            },
            onDismiss = { decisionTarget = null },
            extraContent = {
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
            },
        )
    }
}

package com.openword.app.ui.screen

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.EnrollmentDto
import com.openword.app.core.model.UserSummary
import com.openword.app.core.permissions.rememberGalleryPermissionHandler
import com.openword.app.core.util.ClipboardHelper
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.OpenWordAlertDialog
import com.openword.app.ui.components.OpenWordAvatar
import com.openword.app.ui.components.OpenWordTextField
import com.openword.app.ui.components.ProfileSkeleton
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun ProfileScreen(
    user: UserSummary,
    enrollments: List<EnrollmentDto>,
    isSaving: Boolean,
    isUploadingAvatar: Boolean = false,
    isExportingData: Boolean = false,
    exportedDataJson: String? = null,
    successMessage: String?,
    errorMessage: String?,
    onSaveProfile: (displayName: String, avatarUrl: String?, resetAvatar: Boolean) -> Unit,
    onUploadCroppedAvatar: (ByteArray, onUploaded: () -> Unit) -> Unit = { _, _ -> },
    onResetAvatar: () -> Unit = {},
    onSwitchLanguage: (EnrollmentDto) -> Unit,
    onOpenMistakes: () -> Unit = {},
    onExportData: () -> Unit = {},
    onClearExportedData: () -> Unit = {},
    onCropActiveChanged: (Boolean) -> Unit = {},
    onClearMessages: () -> Unit = {},
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val toast = LocalToastController.current

    if (user.id.isBlank()) {
        ProfileSkeleton(modifier = Modifier.background(colors.bgPrimary))
        return
    }

    var displayName by remember(user.displayName) { mutableStateOf(user.displayName) }
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    var copiedHandle by remember { mutableStateOf(false) }

    LaunchedEffect(cropUri) {
        onCropActiveChanged(cropUri != null)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onClearMessages()
            cropUri = uri
        }
    }
    val requestPhotoPick = rememberGalleryPermissionHandler {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val pendingCrop = cropUri
    if (pendingCrop != null) {
        ImageCropperScreen(
            imageUri = pendingCrop,
            isUploading = isUploadingAvatar,
            errorMessage = errorMessage,
            onSaveCroppedJpeg = { bytes ->
                onClearMessages()
                onUploadCroppedAvatar(bytes) {
                    cropUri = null
                    toast.showSuccess("Profile picture updated")
                }
            },
            onCancel = {
                onClearMessages()
                cropUri = null
            },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ErrorBanner(errorMessage)

        if (!successMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.emerald.copy(alpha = 0.14f))
                    .border(1.dp, colors.emerald.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Text(text = successMessage, color = colors.emerald, style = MaterialTheme.typography.bodyMedium)
            }
        }

        // Identity Card
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, colors.glassStroke),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clickable {
                            requestPhotoPick()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    OpenWordAvatar(
                        avatarUrl = user.avatarUrl,
                        contentDescription = "Profile Picture",
                        size = 96.dp,
                        borderWidth = 2.dp,
                        borderColor = colors.cyan,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { requestPhotoPick() },
                        enabled = !isUploadingAvatar,
                        border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.wrapContentWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = "Upload",
                            tint = colors.cyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Change Photo", color = colors.cyan, softWrap = false, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onResetAvatar,
                        enabled = !isUploadingAvatar && !user.avatarUrl.isNullOrBlank(),
                        border = BorderStroke(1.dp, colors.glassStroke),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.wrapContentWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Default",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Default", color = colors.textSecondary, softWrap = false, maxLines = 1)
                    }
                }

                // Unique @username + copy
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.bgInteractive)
                        .border(1.dp, colors.glassStroke, RoundedCornerShape(999.dp))
                        .clickable {
                            ClipboardHelper.copy(
                                context = context,
                                label = "OpenWord Username",
                                text = "@${user.username}",
                                toastController = toast,
                                feedbackMessage = "Copied @${user.username}",
                            )
                            copiedHandle = true
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "@${user.username}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.cyan,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy Username",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    if (copiedHandle) {
                        Text(
                            text = "Copied",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.emerald,
                        )
                    }
                }

                OpenWordTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = "Display Name",
                    placeholder = "Your name",
                )

                Button(
                    onClick = {
                        onSaveProfile(displayName, null, false)
                    },
                    enabled = !isSaving && displayName.trim().length >= 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.indigo,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.cyan, strokeWidth = 2.dp)
                    } else {
                        Text("Save Profile Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Streak & XP Stats Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProfileStatTile(
                icon = {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = colors.amber)
                },
                value = "${user.currentStreak}d",
                label = "Current Streak",
                accent = colors.amber,
                modifier = Modifier.weight(1f),
            )
            ProfileStatTile(
                icon = {
                    Icon(Icons.Rounded.MilitaryTech, contentDescription = null, tint = colors.emerald)
                },
                value = "${user.longestStreak}d",
                label = "Best Streak",
                accent = colors.emerald,
                modifier = Modifier.weight(1f),
            )
            ProfileStatTile(
                icon = {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.cyan)
                },
                value = "${user.totalXp}",
                label = "Total XP",
                accent = colors.cyan,
                modifier = Modifier.weight(1f),
            )
        }

        // Perfect Lesson Streak & Best Answer Streak Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ProfileStatTile(
                icon = {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = colors.emerald)
                },
                value = "${user.currentPerfectStreak}",
                label = "Perfect Streak (Best ${user.bestPerfectStreak})",
                accent = colors.emerald,
                modifier = Modifier.weight(1f),
            )
            ProfileStatTile(
                icon = {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = colors.amber)
                },
                value = "${user.bestAnswerStreak}x",
                label = "Best Answer Streak",
                accent = colors.amber,
                modifier = Modifier.weight(1f),
            )
        }

        // Review Mistakes & Data Portability
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onOpenMistakes,
                border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = colors.amber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Mistakes Log", color = colors.amber, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
                onClick = onExportData,
                enabled = !isExportingData,
                border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (isExportingData) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = colors.cyan, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export Data", color = colors.cyan, softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Enrolled Languages Progress
        Text(
            text = "Your Languages (${enrollments.size}/10)",
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
        )

        enrollments.forEach { enrollment ->
            val ratio = (enrollment.currentChapterNumber.toFloat() / enrollment.totalChaptersUnlocked.coerceAtLeast(1)).coerceIn(0f, 1f)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSwitchLanguage(enrollment) },
                colors = CardDefaults.cardColors(
                    containerColor = if (enrollment.isActive) colors.bgInteractive else colors.bgElevated,
                ),
                border = BorderStroke(
                    1.dp,
                    if (enrollment.isActive) colors.cyan else colors.glassStroke,
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${enrollment.languageName} • ${enrollment.nativeName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${enrollment.difficulty.replaceFirstChar { it.uppercase() }} Tier • ${enrollment.languageXp} XP",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "Level ${enrollment.currentChapterNumber} / ${enrollment.totalChaptersUnlocked}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.cyan,
                            fontWeight = FontWeight.Bold,
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = colors.cyan,
                        trackColor = colors.bgPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (!exportedDataJson.isNullOrBlank()) {
        OpenWordAlertDialog(
            title = "Your OpenWord Data Export",
            message = "JSON snapshot of your profile, enrolled languages, XP, and streaks.",
            confirmText = "Copy JSON",
            dismissText = "Close",
            icon = Icons.Rounded.Download,
            onConfirm = {
                ClipboardHelper.copy(
                    context = context,
                    label = "OpenWord Export JSON",
                    text = exportedDataJson,
                    toastController = toast,
                    feedbackMessage = "Account data JSON copied to clipboard",
                )
            },
            onDismiss = onClearExportedData,
            extraContent = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.bgPrimary)
                            .border(1.dp, colors.glassStroke, RoundedCornerShape(12.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                    ) {
                        Text(
                            text = exportedDataJson,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = colors.cyan,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, "OpenWord Data Export (@${user.username})")
                                putExtra(Intent.EXTRA_TEXT, exportedDataJson)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Save or Share OpenWord Data"))
                        },
                        border = BorderStroke(1.dp, colors.indigo),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share / Save via Android Sheet", color = colors.textPrimary)
                    }
                }
            },
        )
    }
}

@Composable
private fun ProfileStatTile(
    icon: @Composable () -> Unit,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
        border = BorderStroke(1.dp, colors.glassStroke),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            icon()
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.ExtraBold,
                softWrap = false,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

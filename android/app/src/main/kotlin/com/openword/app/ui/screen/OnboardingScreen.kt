package com.openword.app.ui.screen

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openword.app.R
import com.openword.app.core.model.LanguageDto
import com.openword.app.core.permissions.rememberGalleryPermissionHandler
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.components.AtlasSays
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.components.OpenWordTextField
import com.openword.app.ui.theme.LocalOpenWordColors
import com.openword.app.ui.viewmodel.UsernameCheckState



private data class DifficultyOption(
    val id: String,
    val title: String,
    val cefrRange: String,
    val description: String,
)

private val difficultyOptions = listOf(
    DifficultyOption(
        id = "beginner",
        title = "Beginner",
        cefrRange = "From zero",
        description = "Start with the most useful words and your first short sentences.",
    ),
    DifficultyOption(
        id = "intermediate",
        title = "Intermediate",
        cefrRange = "I know the basics",
        description = "Skip the first steps and go on with everyday conversations.",
    ),
    DifficultyOption(
        id = "advanced",
        title = "Advanced",
        cefrRange = "I can hold a conversation",
        description = "Longer sentences, rarer words and finer grammar.",
    ),
    DifficultyOption(
        id = "fluent",
        title = "Fluent",
        cefrRange = "I speak it well",
        description = "The hardest part of the course, to polish what you know.",
    ),
)

@Composable
fun OnboardingScreen(
    initialDisplayName: String,
    languages: List<LanguageDto>,
    usernameCheck: UsernameCheckState,
    isLoading: Boolean,
    errorMessage: String?,
    onLoadLanguages: () -> Unit,
    onCheckUsername: (String) -> Unit,
    onComplete: (
        displayName: String,
        username: String,
        avatarDataUrl: String?,
        languageCode: String,
        difficulty: String,
        pendingAvatarBytes: ByteArray?,
    ) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        onLoadLanguages()
    }

    var step by remember { mutableIntStateOf(1) }
    var displayName by remember { mutableStateOf(initialDisplayName.takeIf { it != "Learner" }.orEmpty()) }
    var username by remember { mutableStateOf("") }
    var croppedAvatarBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var selectedLangCode by remember { mutableStateOf("es") }
    var selectedDifficulty by remember { mutableStateOf("beginner") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            pendingCropUri = uri
        }
    }
    val requestPhotoPick = rememberGalleryPermissionHandler {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val cropTarget = pendingCropUri
    if (cropTarget != null) {
        ImageCropperScreen(
            imageUri = cropTarget,
            onSaveCroppedJpeg = { bytes ->
                croppedAvatarBytes = bytes
                pendingCropUri = null
            },
            onCancel = { pendingCropUri = null },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF141B3B), colors.bgPrimary, colors.bgPrimary),
                ),
            )
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Step Progress Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (step > 1) {
                Row(
                    modifier = Modifier.clickable { step -= 1 },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.cyan,
                    )
                    Text("Back", color = colors.cyan, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Spacer(modifier = Modifier.size(24.dp))
            }
            Text(
                text = "Step $step of 3",
                style = MaterialTheme.typography.labelLarge,
                color = colors.amber,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (1..3).forEach { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (idx <= step) colors.cyan else colors.bgInteractive),
                )
            }
        }

        AtlasSays(
            mood = if (step == 1) AtlasMood.WELCOME else AtlasMood.CHEER,
            text = when (step) {
                1 -> "Welcome aboard! What should I call you?"
                2 -> "Where shall we travel first?"
                else -> "Great choice! Where do we begin?"
            },
        )

        ErrorBanner(errorMessage)

        when (step) {
            1 -> {
                Text(
                    text = "Who are you?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Pick a name and a username of your own. You can earn avatars later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )

                // Optional Avatar Picker
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(colors.bgInteractive)
                            .border(2.dp, colors.cyan.copy(alpha = 0.6f), CircleShape)
                            .clickable { requestPhotoPick() },
                        contentAlignment = Alignment.Center,
                    ) {
                        val previewBmp = remember(croppedAvatarBytes) {
                            croppedAvatarBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
                        }
                        if (previewBmp != null) {
                            Image(
                                bitmap = previewBmp,
                                contentDescription = "Selected Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.ic_default_avatar),
                                contentDescription = "Default Avatar",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.clickable { requestPhotoPick() },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = "Choose Photo",
                            tint = colors.cyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (croppedAvatarBytes == null) "Add Profile Photo (Optional)" else "Change Photo",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.cyan,
                        )
                    }
                }

                OpenWordTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = "Display Name",
                    placeholder = "e.g. Alex",
                    supportingText = "Shown in your top bar and profile",
                )

                OpenWordTextField(
                    value = username,
                    onValueChange = { raw ->
                        val cleaned = raw.lowercase().filter { it.isLetterOrDigit() || it == '_' }.take(24)
                        username = cleaned
                        onCheckUsername(cleaned)
                    },
                    label = "Unique Username",
                    placeholder = "e.g. alex_learns",
                    isError = usernameCheck.available == false,
                    supportingText = usernameCheck.message ?: "3–24 chars: letters, numbers, underscores",
                    trailingContent = {
                        when {
                            usernameCheck.isChecking -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = colors.cyan,
                                    strokeWidth = 2.dp,
                                )
                            }
                            usernameCheck.available == true -> {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Available",
                                    tint = colors.emerald,
                                )
                            }
                            usernameCheck.available == false -> {
                                Icon(
                                    imageVector = Icons.Rounded.Error,
                                    contentDescription = "Unavailable",
                                    tint = colors.coral,
                                )
                            }
                        }
                    },
                )

                val step1Valid = displayName.trim().length >= 2 && usernameCheck.available == true
                Button(
                    onClick = { step = 2 },
                    enabled = step1Valid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.indigo,
                        contentColor = Color.White,
                        disabledContainerColor = colors.bgInteractive,
                        disabledContentColor = colors.textMuted,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Continue", fontWeight = FontWeight.Bold)
                }
            }

            2 -> {
                Text(
                    text = "What do you want to speak?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = "You can add more languages whenever you like.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    languages.forEach { lang ->
                        val selected = lang.code == selectedLangCode
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedLangCode = lang.code },
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) colors.bgInteractive else colors.bgElevated,
                            ),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) colors.cyan else colors.glassStroke,
                            ),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = lang.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textPrimary,
                                        )
                                        Text(
                                            text = lang.nativeName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.cyan,
                                        )
                                        if (lang.isRtl) {
                                            Text(
                                                text = "RTL",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.amber,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(colors.amber.copy(alpha = 0.16f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = lang.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                    )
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
                }

                Button(
                    onClick = { step = 3 },
                    enabled = languages.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.indigo,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Continue", fontWeight = FontWeight.Bold)
                }
            }

            else -> {
                Text(
                    text = "How well do you know it?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = "This decides where your path starts. New to the language? Take Beginner.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    difficultyOptions.forEach { opt ->
                        val selected = opt.id == selectedDifficulty
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDifficulty = opt.id },
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) colors.bgInteractive else colors.bgElevated,
                            ),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) colors.amber else colors.glassStroke,
                            ),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = opt.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = opt.cefrRange,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) colors.amber else colors.cyan,
                                    )
                                }
                                Text(
                                    text = opt.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onComplete(
                            displayName,
                            username,
                            null,
                            selectedLangCode,
                            selectedDifficulty,
                            croppedAvatarBytes,
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emerald,
                        contentColor = colors.bgPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = colors.bgPrimary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = "Start learning",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

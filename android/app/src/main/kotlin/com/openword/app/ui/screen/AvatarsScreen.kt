package com.openword.app.ui.screen

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openword.app.core.model.AvatarCollectionDto
import com.openword.app.core.model.AvatarProgressDto
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.art.BuiltInAvatar
import com.openword.app.ui.art.avatarImage
import com.openword.app.ui.components.AtlasSays
import com.openword.app.ui.components.BackBar
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.MenuRow
import com.openword.app.ui.components.PuzzleBoard
import com.openword.app.ui.components.SectionHeading
import com.openword.app.ui.components.SoftCard
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.bouncyClick
import com.openword.app.ui.components.color
import com.openword.app.ui.theme.LocalOpenWordColors

private val LEAGUE_NAMES = mapOf(17 to "Silver", 18 to "Gold", 33 to "Sapphire", 34 to "Ruby", 35 to "Emerald", 36 to "Diamond")

/** Everything a profile picture can be: collected avatars, a self-made one, or a photo. */
@Composable
fun AvatarsScreen(
    currentUrl: String?,
    collection: AvatarCollectionDto?,
    isUploading: Boolean,
    uploadError: String?,
    onLoad: () -> Unit,
    onUse: (Int) -> Unit,
    onCreate: () -> Unit,
    onUploadPhoto: (ByteArray, onUploaded: () -> Unit) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val toast = LocalToastController.current
    var photo by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { photo = it ?: photo }
    LaunchedEffect(Unit) { onLoad() }

    photo?.let { uri ->
        BackHandler { photo = null }
        ImageCropperScreen(
            imageUri = uri,
            isUploading = isUploading,
            errorMessage = uploadError,
            onSaveCroppedJpeg = { bytes -> onUploadPhoto(bytes) { photo = null } },
            onCancel = { photo = null },
        )
        return
    }

    val inUse = (currentUrl?.let(BuiltInAvatar::of) as? BuiltInAvatar.Collected)?.id
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.bgPrimary),
    ) {
        BackBar("My avatars", onBack)
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.navigationBarsPadding(),
        ) {
            val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
            item(key = "own", span = full) {
                SoftCard {
                    MenuRow(Icons.Rounded.Brush, colors.cyan, "Create your own", "Choose the face, hair, clothes and more", onCreate)
                    MenuRow(
                        Icons.Rounded.AddAPhoto,
                        colors.violet,
                        "Use a photo",
                        "Everyone can see your profile picture",
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                }
            }
            val puzzle = collection?.avatars?.find { it.id == collection.currentPuzzleId }
            if (collection != null && puzzle != null) {
                item(key = "puzzle", span = full) {
                    SoftCard(borderColor = puzzle.rarity.color.copy(alpha = 0.6f)) {
                        Text(
                            "Your puzzle: ${puzzle.name}",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        PuzzleBoard(puzzle.id, puzzle.pieces, Modifier.padding(horizontal = 36.dp))
                        AtlasSays(
                            AtlasMood.HELLO,
                            "Every new lesson brings a piece. ${collection.piecesPerAvatar - puzzle.pieces} to go!",
                            height = 90.dp,
                        )
                    }
                }
            }
            if (collection != null) {
                item(key = "heading", span = full) {
                    SectionHeading("Collection ${collection.avatars.count { it.isUnlocked }}/${collection.avatars.size}")
                }
                val sorted = collection.avatars.sortedWith(
                    compareByDescending<AvatarProgressDto> { it.isUnlocked }.thenByDescending { it.pieces }.thenBy { it.id },
                )
                itemsIndexed(sorted, key = { _, avatar -> avatar.id }) { index, avatar ->
                    AvatarTile(avatar, collection.piecesPerAvatar, isInUse = avatar.id == inUse, Modifier.appear(index % 9)) {
                        if (avatar.isUnlocked) onUse(avatar.id) else toast.showInfo(howToGet(avatar))
                    }
                }
            }
        }
    }
}

private fun howToGet(avatar: AvatarProgressDto): String = when (avatar.unlock) {
    "league" -> "Reach the ${LEAGUE_NAMES[avatar.id] ?: "next"} League to get ${avatar.name}."
    "streak" -> "Learn ${avatar.goal ?: 7} days in a row to get ${avatar.name}."
    else -> "Finish lessons to find the pieces of ${avatar.name}."
}

@Composable
private fun AvatarTile(avatar: AvatarProgressDto, piecesPerAvatar: Int, isInUse: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier.bouncyClick(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            Image(
                painterResource(avatarImage(avatar.id)),
                contentDescription = avatar.name,
                colorFilter = if (avatar.isUnlocked) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
                alpha = if (avatar.isUnlocked) 1f else 0.3f,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(colors.bgInteractive)
                    .border(
                        width = if (isInUse) 4.dp else 2.dp,
                        color = when {
                            isInUse -> colors.emerald
                            avatar.isUnlocked -> avatar.rarity.color
                            else -> colors.glassStroke
                        },
                        shape = shape,
                    ),
            )
            if (!avatar.isUnlocked) {
                Icon(Icons.Rounded.Lock, "Locked", tint = colors.textSecondary, modifier = Modifier.align(Alignment.Center).size(28.dp))
            }
            if (isInUse) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    "In use",
                    tint = colors.emerald,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(28.dp)
                        .background(Color.White, CircleShape),
                )
            }
        }
        Text(
            text = avatar.name,
            style = MaterialTheme.typography.labelMedium,
            color = if (avatar.isUnlocked) colors.textPrimary else colors.textMuted,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = when {
                avatar.isUnlocked -> avatar.rarity.label
                avatar.unlock == "league" -> "${LEAGUE_NAMES[avatar.id] ?: ""} League"
                avatar.unlock == "streak" -> "${avatar.goal}-day streak"
                else -> "${avatar.pieces}/$piecesPerAvatar pieces"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (avatar.isUnlocked) avatar.rarity.color else colors.textMuted,
            maxLines = 1,
        )
    }
}

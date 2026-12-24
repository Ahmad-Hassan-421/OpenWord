package com.openword.app.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Face6
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openword.app.core.audio.Sound
import com.openword.app.ui.art.AvatarLook
import com.openword.app.ui.art.AvatarPart
import com.openword.app.ui.art.AvatarPicture
import com.openword.app.ui.art.BuiltInAvatar
import com.openword.app.ui.components.TactileSurface
import com.openword.app.ui.components.bouncyClick
import com.openword.app.ui.components.edge
import com.openword.app.ui.theme.LocalOpenWordColors

/** One icon of the editor. It can offer shapes and the colours that go with them. */
private enum class Category(val label: String, val icon: ImageVector, val isSuit: Boolean, vararg val parts: AvatarPart) {
    CLOTHES("Clothes", Icons.Rounded.Checkroom, true, AvatarPart.CLOTHES, AvatarPart.CLOTHES_COLOR),
    HAT("Hat", Icons.Rounded.WorkspacePremium, true, AvatarPart.HAT),
    GLASSES("Glasses", Icons.Rounded.Visibility, true, AvatarPart.GLASSES),
    BACKGROUND("Background", Icons.Rounded.Wallpaper, true, AvatarPart.BACKGROUND),
    SKIN("Skin tone", Icons.Rounded.Palette, false, AvatarPart.SKIN),
    BODY("Body", Icons.Rounded.Accessibility, false, AvatarPart.BODY),
    FACE("Face", Icons.Rounded.SentimentSatisfied, false, AvatarPart.EYES, AvatarPart.MOUTH),
    HAIR("Hair", Icons.Rounded.ContentCut, false, AvatarPart.HAIR, AvatarPart.HAIR_COLOR),
    FACIAL_HAIR("Facial hair", Icons.Rounded.Face6, false, AvatarPart.FACIAL_HAIR),
}

/** How far a small preview zooms in on what it shows, and where that is. */
private fun focusOf(part: AvatarPart): Pair<Float, TransformOrigin> = when (part) {
    AvatarPart.EYES -> 2.1f to TransformOrigin(0.5f, 0.48f)
    AvatarPart.MOUTH -> 2.4f to TransformOrigin(0.5f, 0.66f)
    AvatarPart.FACIAL_HAIR -> 1.9f to TransformOrigin(0.5f, 0.68f)
    AvatarPart.GLASSES -> 1.8f to TransformOrigin(0.5f, 0.47f)
    AvatarPart.CLOTHES, AvatarPart.BODY -> 1.5f to TransformOrigin(0.5f, 1f)
    AvatarPart.HAT -> 1.25f to TransformOrigin(0.5f, 0.12f)
    else -> 1.1f to TransformOrigin(0.5f, 0.35f)
}

@Composable
fun AvatarEditorScreen(currentUrl: String?, isSaving: Boolean, onSave: (code: String) -> Unit, onClose: () -> Unit) {
    val colors = LocalOpenWordColors.current
    var code by rememberSaveable {
        mutableStateOf((currentUrl?.let(BuiltInAvatar::of) as? BuiltInAvatar.Custom)?.look?.code ?: AvatarLook.DEFAULT.code)
    }
    val look = remember(code) { AvatarLook.parse(code) ?: AvatarLook.DEFAULT }
    var isSuitTab by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf(Category.SKIN) }
    val hop = remember { Animatable(1f) }
    LaunchedEffect(code) {
        hop.snapTo(0.93f)
        hop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 320f))
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Box(
                Modifier
                    .size(56.dp)
                    .bouncyClick(label = "Close", onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Close without saving", tint = colors.textSecondary, modifier = Modifier.size(30.dp)) }
            Text(
                "Create Avatar",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.align(Alignment.Center),
            )
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp)) {
                if (isSaving) {
                    CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), color = colors.cyan, strokeWidth = 3.dp)
                } else {
                    Text(
                        "DONE",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.cyan,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .bouncyClick { onSave(code) }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.36f)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            AvatarPicture(
                look,
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = hop.value
                        scaleY = 2f - hop.value
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(36.dp)),
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(48.dp)
                    .bouncyClick(sound = Sound.POP, label = "Surprise me") { code = AvatarLook.random().code }
                    .background(colors.violet, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Casino, "Surprise me", tint = Color.White) }
        }
        Row(Modifier.padding(top = 10.dp)) {
            EditorTab("SUITS", isSuitTab) {
                isSuitTab = true
                category = Category.CLOTHES
            }
            EditorTab("AVATAR", !isSuitTab) {
                isSuitTab = false
                category = Category.SKIN
            }
        }
        HorizontalDivider(color = colors.glassStroke)
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Category.entries.filter { it.isSuit == isSuitTab }.forEach { item ->
                val isActive = item == category
                Box(
                    Modifier
                        .size(54.dp)
                        .bouncyClick(label = item.label) { category = item }
                        .semantics { selected = isActive }
                        .background(if (isActive) colors.cyan.copy(alpha = 0.2f) else Color.Transparent, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(item.icon, item.label, tint = if (isActive) colors.cyan else colors.textMuted, modifier = Modifier.size(32.dp))
                }
            }
        }
        HorizontalDivider(color = colors.glassStroke)
        AnimatedContent(
            targetState = category,
            transitionSpec = { (slideInHorizontally { it / 6 } + fadeIn()) togetherWith fadeOut() },
            label = "category",
            modifier = Modifier.weight(1f),
        ) { shown -> Options(shown, look) { code = it.code } }
    }
}

@Composable
private fun Options(category: Category, look: AvatarLook, onChange: (AvatarLook) -> Unit) {
    val colors = LocalOpenWordColors.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(5),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        category.parts.forEach { part ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(part.label, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
            }
            items((0 until part.options).toList(), key = { "${part.name}$it" }) { option ->
                Swatch(part, option, look) { onChange(look.with(part, option)) }
            }
        }
    }
}

@Composable
private fun Swatch(part: AvatarPart, option: Int, look: AvatarLook, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val isSelected = look[part] == option
    val color = part.palette?.get(option)
    TactileSurface(
        onClick = onClick,
        color = color ?: colors.bgInteractive,
        edgeColor = if (isSelected) colors.cyan else (color ?: colors.bgInteractive).edge(),
        borderColor = if (isSelected) colors.cyan else colors.glassStroke,
        borderWidth = if (isSelected) 4.dp else 1.5.dp,
        shape = RoundedCornerShape(16.dp),
        depth = 4.dp,
        sound = Sound.POP,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.95f)
            .semantics {
                contentDescription = "${part.label} ${option + 1}"
                selected = isSelected
            },
    ) {
        if (color == null) {
            val (zoom, origin) = focusOf(part)
            AvatarPicture(
                look.with(part, option),
                Modifier
                    .fillMaxSize()
                    .padding(if (isSelected) 4.dp else 2.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        transformOrigin = origin
                    },
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.EditorTab(text: String, isActive: Boolean, onClick: () -> Unit) {
    val colors = LocalOpenWordColors.current
    Column(
        Modifier
            .weight(1f)
            .bouncyClick(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = if (isActive) colors.cyan else colors.textMuted,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        Box(
            Modifier
                .fillMaxWidth(0.8f)
                .height(4.dp)
                .background(if (isActive) colors.cyan else Color.Transparent, RoundedCornerShape(50)),
        )
    }
}

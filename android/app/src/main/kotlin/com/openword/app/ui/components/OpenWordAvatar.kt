package com.openword.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.openword.app.ui.art.AvatarPicture
import com.openword.app.ui.art.BuiltInAvatar
import com.openword.app.ui.art.avatarImage
import com.openword.app.ui.theme.LocalOpenWordColors

/** A profile picture: a collected avatar, one the learner put together, or a photo. */
@Composable
fun OpenWordAvatar(
    avatarUrl: String?,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier,
    borderWidth: Dp = 1.dp,
    borderColor: Color? = null,
) {
    val colors = LocalOpenWordColors.current
    val url = avatarUrl?.trim().orEmpty()
    val builtIn = remember(url) { BuiltInAvatar.of(url) }
    val border = if (borderWidth > 0.dp) {
        Modifier.border(borderWidth, borderColor ?: colors.cyan.copy(alpha = 0.5f), CircleShape)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.bgInteractive)
            .then(border),
        contentAlignment = Alignment.Center,
    ) {
        when {
            builtIn is BuiltInAvatar.Custom -> AvatarPicture(
                look = builtIn.look,
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { this.contentDescription = contentDescription },
            )
            builtIn is BuiltInAvatar.Collected || url.isEmpty() -> Image(
                painter = painterResource(avatarImage((builtIn as? BuiltInAvatar.Collected)?.id ?: 1)),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            else -> {
                val context = LocalContext.current
                AsyncImage(
                    model = remember(url, context) {
                        ImageRequest.Builder(context).data(url).crossfade(true).memoryCacheKey(url).diskCacheKey(url).build()
                    },
                    contentDescription = contentDescription,
                    placeholder = painterResource(avatarImage(1)),
                    error = painterResource(avatarImage(1)),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

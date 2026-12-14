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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.openword.app.R
import com.openword.app.ui.theme.LocalOpenWordColors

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
    val context = LocalContext.current
    val cleanUrl = remember(avatarUrl) {
        avatarUrl?.trim()?.takeIf { it.isNotBlank() }
    }
    val strokeColor = borderColor ?: colors.cyan.copy(alpha = 0.5f)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.bgInteractive)
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(borderWidth, strokeColor, CircleShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (cleanUrl != null) {
            val request = remember(cleanUrl, context) {
                ImageRequest.Builder(context)
                    .data(cleanUrl)
                    .crossfade(true)
                    .memoryCacheKey(cleanUrl)
                    .diskCacheKey(cleanUrl)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                placeholder = painterResource(id = R.drawable.ic_default_avatar),
                error = painterResource(id = R.drawable.ic_default_avatar),
                fallback = painterResource(id = R.drawable.ic_default_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.ic_default_avatar),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

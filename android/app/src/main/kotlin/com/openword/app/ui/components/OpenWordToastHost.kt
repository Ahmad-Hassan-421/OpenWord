package com.openword.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.delay

enum class ToastVariant {
    SUCCESS,
    ERROR,
    WARNING,
    INFO,
}

data class OpenWordToastMessage(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val variant: ToastVariant = ToastVariant.INFO,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val durationMs: Long = 3200L,
)

@Stable
class OpenWordToastController {
    var currentToast by mutableStateOf<OpenWordToastMessage?>(null)
        private set

    fun show(toast: OpenWordToastMessage) {
        currentToast = toast
    }

    fun showSuccess(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        show(OpenWordToastMessage(message = message, variant = ToastVariant.SUCCESS, actionLabel = actionLabel, onAction = onAction))
    }

    fun showError(message: String) {
        show(OpenWordToastMessage(message = message, variant = ToastVariant.ERROR, durationMs = 4200L))
    }

    fun showWarning(message: String) {
        show(OpenWordToastMessage(message = message, variant = ToastVariant.WARNING))
    }

    fun showInfo(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        show(OpenWordToastMessage(message = message, variant = ToastVariant.INFO, actionLabel = actionLabel, onAction = onAction))
    }

    fun dismiss() {
        currentToast = null
    }
}

val LocalToastController = staticCompositionLocalOf { OpenWordToastController() }

@Composable
fun OpenWordToastHost(
    controller: OpenWordToastController,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOpenWordColors.current
    val toast = controller.currentToast

    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(toast.durationMs)
            if (controller.currentToast?.id == toast.id) {
                controller.dismiss()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = toast != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            if (toast != null) {
                val (accent, icon) = when (toast.variant) {
                    ToastVariant.SUCCESS -> colors.emerald to Icons.Rounded.CheckCircle
                    ToastVariant.ERROR -> colors.coral to Icons.Rounded.Error
                    ToastVariant.WARNING -> colors.amber to Icons.Rounded.Warning
                    ToastVariant.INFO -> colors.cyan to Icons.Rounded.Info
                }

                Surface(
                    color = colors.bgElevated.copy(alpha = 0.97f),
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.75f)),
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(toast.id) {
                            detectVerticalDragGestures { _, dragAmount ->
                                if (dragAmount < -12f) controller.dismiss()
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .background(accent.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = toast.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (!toast.actionLabel.isNullOrBlank() && toast.onAction != null) {
                            Text(
                                text = toast.actionLabel.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.ExtraBold,
                                softWrap = false,
                                maxLines = 1,
                                modifier = Modifier
                                    .clickable {
                                        toast.onAction.invoke()
                                        controller.dismiss()
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

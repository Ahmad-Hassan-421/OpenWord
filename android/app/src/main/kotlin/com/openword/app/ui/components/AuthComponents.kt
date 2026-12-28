package com.openword.app.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Patterns
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openword.app.ui.art.AtlasMascot
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.theme.LocalOpenWordColors
import java.io.ByteArrayOutputStream

@Composable
fun AuthBrandHeader(
    title: String,
    subtitle: String,
    mood: AtlasMood = AtlasMood.HELLO,
) {
    val colors = LocalOpenWordColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        AtlasMascot(mood, 170.dp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** What is wrong with an email address, or null. */
fun emailProblem(email: String): String? = when {
    email.isBlank() -> "Enter your email address."
    '@' !in email -> "An email address needs an @ sign."
    !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "This email address isn't complete, for example you@gmail.com."
    else -> null
}

@Composable
fun GlassAuthCard(
    content: @Composable () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.bgElevated.copy(alpha = 0.96f)),
        border = BorderStroke(1.dp, colors.glassStroke),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            content()
        }
    }
}

@Composable
fun OpenWordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    isError: Boolean = false,
    supportingText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val colors = LocalOpenWordColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = if (placeholder.isNotBlank()) {
                { Text(placeholder, color = colors.textMuted) }
            } else {
                null
            },
            singleLine = true,
            isError = isError,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (isPassword && !passwordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            trailingIcon = {
                when {
                    isPassword && onTogglePassword != null -> {
                        IconButton(onClick = onTogglePassword) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = colors.textSecondary,
                            )
                        }
                    }
                    trailingContent != null -> trailingContent()
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.bgInteractive,
                unfocusedContainerColor = colors.bgInteractive,
                focusedBorderColor = colors.cyan,
                unfocusedBorderColor = colors.glassStroke,
                errorBorderColor = colors.coral,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedLabelColor = colors.cyan,
                unfocusedLabelColor = colors.textSecondary,
                cursorColor = colors.cyan,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) colors.coral else colors.textSecondary,
            )
        }
    }
}

data class PasswordStrength(
    val score: Int, // 0..4
    val label: String,
    val isValid: Boolean,
)

fun evaluatePasswordStrength(password: String): PasswordStrength {
    var score = 0
    if (password.length >= 8) score++
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
    if (password.any { it.isDigit() }) score++
    if (password.any { !it.isLetterOrDigit() }) score++

    val valid = password.length >= 8 &&
        password.any { it.isUpperCase() } &&
        password.any { it.isLowerCase() } &&
        password.any { it.isDigit() } &&
        password.any { !it.isLetterOrDigit() }

    val label = when {
        password.isEmpty() -> "Enter a strong password (8+ chars, upper/lower, number, symbol)"
        valid -> "Strong password"
        score >= 3 -> "Almost there — add any missing character rule"
        score == 2 -> "Fair — needs more variety"
        else -> "Weak password"
    }
    return PasswordStrength(score = score, label = label, isValid = valid)
}

private val PASSWORD_RULES = listOf<Triple<String, String, (String) -> Boolean>>(
    Triple("8+ chars", "8 characters") { it.length >= 8 },
    Triple("A–Z", "a capital letter") { password -> password.any { it.isUpperCase() } },
    Triple("a–z", "a small letter") { password -> password.any { it.isLowerCase() } },
    Triple("0–9", "a number") { password -> password.any { it.isDigit() } },
    Triple("Symbol", "a symbol like ! or #") { password -> password.any { !it.isLetterOrDigit() } },
)

/** Names everything a password still misses, or null when it is strong enough. */
fun passwordProblem(password: String): String? {
    if (password.isEmpty()) return "Choose a password."
    val missing = PASSWORD_RULES.filterNot { (_, _, isMet) -> isMet(password) }.map { it.second }
    if (missing.isEmpty()) return null
    val list = if (missing.size == 1) missing[0] else missing.dropLast(1).joinToString(", ") + " and " + missing.last()
    return "This password isn't strong enough. It still needs $list."
}

/** Compact pill rules: gray by default, green when met, red when submitted while unmet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PasswordStrengthMeter(
    password: String,
    showMissing: Boolean = false,
) {
    val colors = LocalOpenWordColors.current
    val met = PASSWORD_RULES.count { (_, _, isMet) -> isMet(password) }
    val allMet = met == PASSWORD_RULES.size
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FillBar(
            fraction = met.toFloat() / PASSWORD_RULES.size,
            color = when {
                allMet -> colors.emerald
                showMissing && !allMet -> colors.coral
                met in 3..4 -> colors.amber
                met > 0 -> colors.cyan
                else -> colors.textMuted.copy(alpha = 0.35f)
            },
            modifier = Modifier.fillMaxWidth(),
            height = 6.dp,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PASSWORD_RULES.forEach { (shortLabel, _, isMet) ->
                val isDone = isMet(password)
                val targetColor = when {
                    isDone -> colors.emerald
                    showMissing -> colors.coral
                    else -> colors.textMuted
                }
                val tint by animateColorAsState(targetColor, label = "pw_pill_color")
                val bg by animateColorAsState(
                    when {
                        isDone -> colors.emerald.copy(alpha = 0.16f)
                        showMissing -> colors.coral.copy(alpha = 0.16f)
                        else -> colors.bgInteractive
                    },
                    label = "pw_pill_bg",
                )
                val border by animateColorAsState(
                    when {
                        isDone -> colors.emerald.copy(alpha = 0.7f)
                        showMissing -> colors.coral.copy(alpha = 0.75f)
                        else -> colors.glassStroke
                    },
                    label = "pw_pill_border",
                )
                val scale by animateFloatAsState(
                    targetValue = if (isDone) 1.04f else 1f,
                    animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
                    label = "pw_pill_scale",
                )
                Box(
                    modifier = Modifier
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(RoundedCornerShape(999.dp))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        fontWeight = if (isDone || showMissing) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun SegmentedOtpInput(
    otp: String,
    onOtpChange: (String) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    BasicTextField(
        value = otp,
        onValueChange = { next ->
            val digits = next.filter { it.isDigit() }.take(6)
            onOtpChange(digits)
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        cursorBrush = SolidColor(colors.cyan),
        textStyle = TextStyle(color = Color.Transparent),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                repeat(6) { index ->
                    val char = otp.getOrNull(index)?.toString().orEmpty()
                    val isFocused = otp.length == index || (otp.length == 6 && index == 5)
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.bgInteractive)
                            .border(
                                width = if (isFocused) 2.dp else 1.dp,
                                color = when {
                                    char.isNotEmpty() -> colors.cyan
                                    isFocused -> colors.amber
                                    else -> colors.glassStroke
                                },
                                shape = RoundedCornerShape(12.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = char,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                    }
                }
            }
        },
    )
}

@Composable
fun ErrorBanner(message: String?) {
    if (message.isNullOrBlank()) return
    val colors = LocalOpenWordColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.coral.copy(alpha = 0.14f))
            .border(1.dp, colors.coral.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.coral,
        )
    }
}

@Composable
fun AuthScreenBackdrop(content: @Composable () -> Unit) {
    val colors = LocalOpenWordColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF131B3A),
                        colors.bgPrimary,
                        colors.bgPrimary,
                    ),
                ),
            ),
    ) {
        content()
    }
}

fun encodeImageUriToDataUrl(context: Context, uri: Uri): String? {
    return runCatching {
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null

        val maxDim = 256
        val ratio = minOf(
            maxDim.toFloat() / rawBitmap.width.coerceAtLeast(1),
            maxDim.toFloat() / rawBitmap.height.coerceAtLeast(1),
            1f,
        )
        val targetW = (rawBitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (rawBitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true)

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        "data:image/jpeg;base64,$b64"
    }.getOrNull()
}

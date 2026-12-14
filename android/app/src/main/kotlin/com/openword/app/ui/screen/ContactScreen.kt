package com.openword.app.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.openword.app.core.util.ClipboardHelper
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.components.LocalToastController
import com.openword.app.ui.components.OpenWordTextField
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun ContactScreen(
    defaultName: String,
    defaultEmail: String,
    supportEmail: String,
    isSubmitting: Boolean,
    successMessage: String?,
    errorMessage: String?,
    onLoadSupportInfo: () -> Unit,
    onSubmit: (name: String, email: String, subject: String, message: String) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val toast = LocalToastController.current

    LaunchedEffect(Unit) {
        onLoadSupportInfo()
    }

    var name by remember(defaultName) { mutableStateOf(defaultName.takeIf { it != "Learner" }.orEmpty()) }
    var email by remember(defaultEmail) { mutableStateOf(defaultEmail) }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var copiedEmail by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.clickable(onClick = onBack),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.cyan)
            Text("Back", color = colors.cyan, style = MaterialTheme.typography.labelLarge)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = colors.cyan)
            Column {
                Text(
                    text = "Contact OpenWord Support",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Questions, feedback, or account restoration",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }

        if (supportEmail.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.bgElevated)
                    .border(1.dp, colors.glassStroke, RoundedCornerShape(14.dp))
                    .clickable {
                        ClipboardHelper.copy(
                            context = context,
                            label = "OpenWord Support Email",
                            text = supportEmail,
                            toastController = toast,
                            feedbackMessage = "Support email copied",
                        )
                        copiedEmail = true
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, tint = colors.amber)
                    Column {
                        Text("Support Email", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Text(supportEmail, style = MaterialTheme.typography.titleMedium, color = colors.cyan)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    if (copiedEmail) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copied", style = MaterialTheme.typography.labelSmall, color = colors.emerald)
                    }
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
                    .border(1.dp, colors.emerald.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
            ) {
                Text(text = successMessage, color = colors.emerald, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
            border = BorderStroke(1.dp, colors.glassStroke),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OpenWordTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Your Name",
                    placeholder = "Alex",
                )
                OpenWordTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "Your Email",
                    placeholder = "you@gmail.com",
                    keyboardType = KeyboardType.Email,
                )
                OpenWordTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = "Subject",
                    placeholder = "Question about Level progress",
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message (min 10 chars)") },
                    minLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.bgInteractive,
                        unfocusedContainerColor = colors.bgInteractive,
                        focusedBorderColor = colors.cyan,
                        unfocusedBorderColor = colors.glassStroke,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                val valid = name.trim().length >= 2 &&
                    email.contains("@") &&
                    subject.trim().length >= 3 &&
                    message.trim().length >= 10

                Button(
                    onClick = { onSubmit(name, email, subject, message) },
                    enabled = !isSubmitting && valid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.indigo,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.cyan, strokeWidth = 2.dp)
                    } else {
                        Text("Send Message", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

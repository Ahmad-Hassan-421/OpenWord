package com.openword.app.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.components.AuthBrandHeader
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.components.GlassAuthCard
import com.openword.app.ui.components.OpenWordTextField
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.emailProblem
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun LoginScreen(
    isLoading: Boolean,
    errorMessage: String?,
    errorCode: String?,
    onLogin: (email: String, password: String) -> Unit,
    onNavigateToSignUp: () -> Unit,
    onNavigateToForgotPassword: () -> Unit,
    onClearError: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var wasSent by remember { mutableStateOf(false) }
    // Problems found here come first, then what the server said about each field.
    val emailError = emailProblem(email).takeIf { wasSent }
        ?: errorMessage.takeIf { errorCode in setOf("missing_email", "invalid_email", "email_not_found") }
    val passwordError = "Enter your password.".takeIf { wasSent && password.isEmpty() }
        ?: errorMessage.takeIf { errorCode in setOf("missing_password", "wrong_password", "invalid_credentials") }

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
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AuthBrandHeader(
            title = "Welcome back!",
            subtitle = "Atlas kept your place. Sign in to go on.",
            mood = if (emailError != null || passwordError != null) AtlasMood.THINK else AtlasMood.HELLO,
        )

        Spacer(modifier = Modifier.height(24.dp))

        GlassAuthCard {
            if (emailError == null && passwordError == null) ErrorBanner(errorMessage)

            OpenWordTextField(
                value = email,
                onValueChange = {
                    email = it
                    if (errorMessage != null) onClearError()
                },
                label = "Email",
                placeholder = "you@gmail.com",
                keyboardType = KeyboardType.Email,
                isError = emailError != null,
                supportingText = emailError,
            )

            OpenWordTextField(
                value = password,
                onValueChange = {
                    password = it
                    if (errorMessage != null) onClearError()
                },
                label = "Password",
                isPassword = true,
                passwordVisible = passwordVisible,
                onTogglePassword = { passwordVisible = !passwordVisible },
                keyboardType = KeyboardType.Password,
                isError = passwordError != null,
                supportingText = passwordError,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = "Forgot Password?",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.cyan,
                    modifier = Modifier.clickable { onNavigateToForgotPassword() },
                )
            }

            TactileButton(
                text = "Sign in",
                isLoading = isLoading,
                onClick = {
                    wasSent = true
                    if (emailProblem(email) == null && password.isNotEmpty()) onLogin(email, password)
                },
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "New to OpenWord?",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Text(
                text = "Create Account",
                style = MaterialTheme.typography.labelLarge,
                color = colors.amber,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onNavigateToSignUp() },
            )
        }
    }
}

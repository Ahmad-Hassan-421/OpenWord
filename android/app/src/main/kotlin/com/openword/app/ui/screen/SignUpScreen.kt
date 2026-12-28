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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import com.openword.app.ui.components.PasswordStrengthMeter
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.emailProblem
import com.openword.app.ui.components.passwordProblem
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun SignUpScreen(
    isLoading: Boolean,
    errorMessage: String?,
    errorCode: String?,
    onSignUp: (email: String, password: String, privacyPolicyAccepted: Boolean) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onClearError: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var privacyAccepted by remember { mutableStateOf(false) }

    var wasSent by remember { mutableStateOf(false) }
    // Problems found here come first, then what the server said about each field.
    val emailError = emailProblem(email).takeIf { wasSent }
        ?: errorMessage.takeIf { errorCode in setOf("missing_email", "invalid_email", "email_exists") }
    val passwordError = passwordProblem(password).takeIf { wasSent }
        ?: errorMessage.takeIf { errorCode == "weak_password" }
    val confirmError = when {
        confirmPassword.isEmpty() -> "Type the password again.".takeIf { wasSent }
        password != confirmPassword -> "The two passwords aren't the same."
        else -> null
    }
    val privacyError = "Please agree to the privacy policy first.".takeIf { wasSent && !privacyAccepted }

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
            title = "Hi, I'm Atlas!",
            subtitle = "Create your account and let's explore a new language.",
            mood = if (wasSent && (emailError != null || passwordError != null)) AtlasMood.THINK else AtlasMood.WELCOME,
        )

        Spacer(modifier = Modifier.height(22.dp))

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
                isError = passwordError != null && !wasSent,
                supportingText = errorMessage.takeIf { errorCode == "weak_password" },
            )

            PasswordStrengthMeter(password = password, showMissing = wasSent)

            OpenWordTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = "Confirm Password",
                isPassword = true,
                passwordVisible = passwordVisible,
                onTogglePassword = { passwordVisible = !passwordVisible },
                keyboardType = KeyboardType.Password,
                isError = confirmError != null,
                supportingText = confirmError,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = privacyAccepted,
                    onCheckedChange = { privacyAccepted = it },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colors.cyan,
                        uncheckedColor = colors.textSecondary,
                        checkmarkColor = colors.bgPrimary,
                    ),
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "I have read and agree to the privacy policy.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
            Text(
                text = "Read the privacy policy",
                style = MaterialTheme.typography.labelLarge,
                color = colors.cyan,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(start = 48.dp)
                    .clickable { onOpenPrivacyPolicy() },
            )

            privacyError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.coral) }

            TactileButton(
                text = "Create account",
                isLoading = isLoading,
                onClick = {
                    wasSent = true
                    val isReady = emailProblem(email) == null && passwordProblem(password) == null &&
                        password == confirmPassword && privacyAccepted
                    if (isReady) onSignUp(email, password, true)
                },
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Already have an account?",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Text(
                text = "Sign In",
                style = MaterialTheme.typography.labelLarge,
                color = colors.cyan,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onNavigateToLogin() },
            )
        }
    }
}

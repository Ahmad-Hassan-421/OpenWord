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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.openword.app.ui.components.AuthBrandHeader
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.components.GlassAuthCard
import com.openword.app.ui.components.OpenWordTextField
import com.openword.app.ui.components.PasswordStrengthMeter
import com.openword.app.ui.components.evaluatePasswordStrength
import com.openword.app.ui.theme.LocalOpenWordColors

@Composable
fun SignUpScreen(
    isLoading: Boolean,
    errorMessage: String?,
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

    val strength = evaluatePasswordStrength(password)
    val emailValid = android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val passwordsMatch = confirmPassword.isNotEmpty() && password == confirmPassword
    val canSubmit = !isLoading && emailValid && strength.isValid && passwordsMatch && privacyAccepted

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
            title = "Create Your OpenWord Account",
            subtitle = "Master up to 10 languages with AI-guided fluency",
        )

        Spacer(modifier = Modifier.height(22.dp))

        GlassAuthCard {
            ErrorBanner(errorMessage)

            OpenWordTextField(
                value = email,
                onValueChange = {
                    email = it
                    if (errorMessage != null) onClearError()
                },
                label = "Email",
                placeholder = "you@gmail.com",
                keyboardType = KeyboardType.Email,
                isError = email.isNotBlank() && !emailValid,
                supportingText = if (email.isNotBlank() && !emailValid) "Enter a valid email address" else null,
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
            )

            PasswordStrengthMeter(password = password)

            OpenWordTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = "Confirm Password",
                isPassword = true,
                passwordVisible = passwordVisible,
                onTogglePassword = { passwordVisible = !passwordVisible },
                keyboardType = KeyboardType.Password,
                isError = confirmPassword.isNotBlank() && !passwordsMatch,
                supportingText = if (confirmPassword.isNotBlank() && !passwordsMatch) "Passwords do not match" else null,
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
                        text = "I have read and agree to the OpenWord ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
            Text(
                text = "Read OpenWord Privacy Policy →",
                style = MaterialTheme.typography.labelLarge,
                color = colors.cyan,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(start = 48.dp)
                    .clickable { onOpenPrivacyPolicy() },
            )

            Button(
                onClick = { onSignUp(email, password, privacyAccepted) },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.cyan,
                    contentColor = colors.bgPrimary,
                    disabledContainerColor = colors.bgInteractive,
                    disabledContentColor = colors.textMuted,
                ),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colors.bgPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = "Create Account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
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

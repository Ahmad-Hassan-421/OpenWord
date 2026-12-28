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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openword.app.ui.components.AuthBrandHeader
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.components.GlassAuthCard
import com.openword.app.ui.components.OpenWordTextField
import com.openword.app.ui.components.PasswordStrengthMeter
import com.openword.app.ui.components.SecureScreenEffect
import com.openword.app.ui.components.SegmentedOtpInput
import com.openword.app.ui.components.evaluatePasswordStrength
import com.openword.app.ui.theme.LocalOpenWordColors
import com.openword.app.ui.viewmodel.ForgotPasswordState

@Composable
fun ForgotPasswordScreen(
    state: ForgotPasswordState,
    onRequestOtp: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onResetPassword: (String) -> Unit,
    onBackToLogin: () -> Unit,
) {
    SecureScreenEffect()
    val colors = LocalOpenWordColors.current
    var emailInput by remember { mutableStateOf(state.email) }
    var otpInput by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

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
            .padding(horizontal = 22.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onBackToLogin() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = colors.cyan,
            )
            Text(
                text = "Back to Login",
                style = MaterialTheme.typography.labelLarge,
                color = colors.cyan,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        AuthBrandHeader(
            title = "Reset Your Password",
            subtitle = when (state.step) {
                1 -> "We'll email a 6-digit verification code via Brevo"
                2 -> "Enter the 6-digit code sent to ${state.email}"
                3 -> "Set a strong new password for your account"
                else -> "Password updated successfully"
            },
        )

        Spacer(modifier = Modifier.height(22.dp))

        GlassAuthCard {
            ErrorBanner(state.error)

            if (!state.infoMessage.isNullOrBlank() && state.step != 4) {
                Text(
                    text = state.infoMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.cyan,
                )
            }

            when (state.step) {
                1 -> {
                    OpenWordTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = "Account Email",
                        placeholder = "you@gmail.com",
                        keyboardType = KeyboardType.Email,
                    )
                    Button(
                        onClick = { onRequestOtp(emailInput) },
                        enabled = !state.isLoading && emailInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.indigo,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.cyan, strokeWidth = 2.dp)
                        } else {
                            Text("Send 6-Digit Code", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                2 -> {
                    SegmentedOtpInput(
                        otp = otpInput,
                        onOtpChange = { otpInput = it },
                    )
                    Button(
                        onClick = { onVerifyOtp(otpInput) },
                        enabled = !state.isLoading && otpInput.length == 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.cyan,
                            contentColor = colors.bgPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.bgPrimary, strokeWidth = 2.dp)
                        } else {
                            Text("Verify Code", fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = "Resend Code",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.amber,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clickable { onRequestOtp(state.email) },
                    )
                }

                3 -> {
                    val strength = evaluatePasswordStrength(newPassword)
                    val match = confirmPassword.isNotEmpty() && newPassword == confirmPassword
                    OpenWordTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = "New Password",
                        isPassword = true,
                        passwordVisible = passwordVisible,
                        onTogglePassword = { passwordVisible = !passwordVisible },
                        keyboardType = KeyboardType.Password,
                    )
                    PasswordStrengthMeter(password = newPassword)
                    OpenWordTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = "Confirm New Password",
                        isPassword = true,
                        passwordVisible = passwordVisible,
                        onTogglePassword = { passwordVisible = !passwordVisible },
                        keyboardType = KeyboardType.Password,
                        isError = confirmPassword.isNotBlank() && !match,
                        supportingText = if (confirmPassword.isNotBlank() && !match) "Passwords do not match" else null,
                    )
                    Button(
                        onClick = { onResetPassword(newPassword) },
                        enabled = !state.isLoading && strength.isValid && match,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.emerald,
                            contentColor = colors.bgPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.bgPrimary, strokeWidth = 2.dp)
                        } else {
                            Text("Update Password", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Success",
                            tint = colors.emerald,
                            modifier = Modifier.size(56.dp),
                        )
                        Text(
                            text = state.infoMessage ?: "Password reset complete!",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onBackToLogin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.indigo,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Return to Sign In", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

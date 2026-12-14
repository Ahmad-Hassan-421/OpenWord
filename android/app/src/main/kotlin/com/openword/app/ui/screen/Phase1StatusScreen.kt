package com.openword.app.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openword.app.R
import com.openword.app.core.config.AppConfig
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Composable
fun Phase1StatusScreen() {
    val colors = LocalOpenWordColors.current
    val scope = rememberCoroutineScope()
    var healthState by remember { mutableStateOf("Tap below to test Ktor /health") }
    var isChecking by remember { mutableStateOf(false) }

    val okHttp = remember {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    Scaffold(
        containerColor = colors.bgPrimary,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Full uncropped OpenWord logo
            Image(
                painter = painterResource(id = R.drawable.openword_logo),
                contentDescription = "OpenWord Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(24.dp)),
            )

            Text(
                text = AppConfig.APP_NAME,
                style = MaterialTheme.typography.displayLarge,
                color = colors.textPrimary,
            )

            Text(
                text = "Phase 1 Foundation Ready • 10 Languages • Neon + Ktor",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                border = BorderStroke(1.dp, colors.glassStroke),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Backend Endpoint",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.cyan,
                    )
                    Text(
                        text = AppConfig.apiBaseUrl,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = healthState,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                    Button(
                        onClick = {
                            if (isChecking) return@Button
                            isChecking = true
                            healthState = "Connecting to ${AppConfig.apiBaseUrl}/health..."
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val req = Request.Builder()
                                            .url("${AppConfig.apiBaseUrl}/health")
                                            .get()
                                            .build()
                                        okHttp.newCall(req).execute().use { resp ->
                                            "HTTP ${resp.code}: ${resp.body?.string().orEmpty()}"
                                        }
                                    }.getOrElse { ex ->
                                        "Connection failed: ${ex.message ?: "Unknown error"}"
                                    }
                                }
                                healthState = result
                                isChecking = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.indigo,
                            contentColor = colors.textPrimary,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = if (isChecking) "Checking..." else "Verify Backend /health",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.bgElevated),
                border = BorderStroke(1.dp, colors.glassStroke),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "OpenWord Accent Spectrum & Default Avatar",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.amber,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_default_avatar),
                            contentDescription = "Default User Avatar",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(48.dp),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            colors.indigo,
                                            colors.cyan,
                                            colors.emerald,
                                            colors.amber,
                                            colors.coral,
                                        ),
                                    ),
                                ),
                        )
                    }
                }
            }
        }
    }
}

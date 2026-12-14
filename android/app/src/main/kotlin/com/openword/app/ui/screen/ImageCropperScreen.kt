package com.openword.app.ui.screen

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.openword.app.ui.components.ErrorBanner
import com.openword.app.ui.theme.LocalOpenWordColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

@Composable
fun ImageCropperScreen(
    imageUri: Uri,
    isUploading: Boolean = false,
    errorMessage: String? = null,
    onSaveCroppedJpeg: (ByteArray) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(imageUri) { mutableStateOf<String?>(null) }
    var rotationDegrees by remember(imageUri) { mutableIntStateOf(0) }
    var zoom by remember(imageUri) { mutableFloatStateOf(1f) }
    var panOffset by remember(imageUri) { mutableStateOf(Offset.Zero) }
    var isProcessingCrop by remember { mutableStateOf(false) }

    LaunchedEffect(imageUri) {
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(imageUri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sample = 1
                while (maxDim / sample > 2048) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = context.contentResolver.openInputStream(imageUri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: error("Could not decode selected image")

                val orientation = runCatching {
                    context.contentResolver.openInputStream(imageUri)?.use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL,
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                applyExifOrientation(decoded, orientation)
            }.onSuccess { bmp ->
                sourceBitmap = bmp
            }.onFailure { ex ->
                loadError = ex.message ?: "Failed to load image"
            }
        }
    }

    val rotatedBitmap = remember(sourceBitmap, rotationDegrees) {
        val base = sourceBitmap ?: return@remember null
        if (rotationDegrees % 360 == 0) {
            base
        } else {
            val m = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(base, 0, 0, base.width, base.height, m, true)
        }
    }

    val displayImageBitmap = remember(rotatedBitmap) { rotatedBitmap?.asImageBitmap() }

    var latestCropDiameter by remember { mutableFloatStateOf(500f) }
    var latestBaseScale by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060811))
            .systemBarsPadding(),
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !isUploading && !isProcessingCrop,
                border = BorderStroke(1.dp, colors.glassStroke),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cancel", color = colors.textSecondary, softWrap = false, maxLines = 1)
            }

            Text(
                text = "Crop Profile Photo",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                ErrorBanner(errorMessage)
            }
        }

        // Interactive Crop Stage (clean unobstructed circle stage above controls)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            val stageW = with(density) { maxWidth.toPx() }
            val stageH = with(density) { maxHeight.toPx() }
            val cropDiameter = (minOf(stageW, stageH) * 0.80f).coerceAtLeast(120f)
            val cropRadius = cropDiameter / 2f

            if (loadError != null) {
                Text(
                    text = loadError ?: "Unable to load photo",
                    color = colors.coral,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(24.dp),
                )
            } else if (displayImageBitmap == null || rotatedBitmap == null) {
                CircularProgressIndicator(color = colors.cyan)
            } else {
                val rotW = rotatedBitmap.width.toFloat()
                val rotH = rotatedBitmap.height.toFloat()
                val baseScale = maxOf(cropDiameter / rotW, cropDiameter / rotH)
                latestCropDiameter = cropDiameter
                latestBaseScale = baseScale

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(rotatedBitmap, cropRadius) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                val scaledW = rotW * baseScale * nextZoom
                                val scaledH = rotH * baseScale * nextZoom
                                val maxPanX = ((scaledW - cropDiameter) / 2f).coerceAtLeast(0f) + cropRadius * 0.25f
                                val maxPanY = ((scaledH - cropDiameter) / 2f).coerceAtLeast(0f) + cropRadius * 0.25f
                                val rawPan = panOffset + pan
                                zoom = nextZoom
                                panOffset = Offset(
                                    x = rawPan.x.coerceIn(-maxPanX, maxPanX),
                                    y = rawPan.y.coerceIn(-maxPanY, maxPanY),
                                )
                            }
                        },
                ) {
                    val stageCenter = Offset(size.width / 2f, size.height / 2f)
                    val totalScale = baseScale * zoom
                    val drawW = (rotW * totalScale).roundToInt().coerceAtLeast(1)
                    val drawH = (rotH * totalScale).roundToInt().coerceAtLeast(1)

                    // 1. Render target Bitmap FIRST so center crop circle is 100% visible
                    withTransform({
                        translate(stageCenter.x + panOffset.x, stageCenter.y + panOffset.y)
                    }) {
                        drawImage(
                            image = displayImageBitmap,
                            dstOffset = IntOffset(-drawW / 2, -drawH / 2),
                            dstSize = IntSize(drawW, drawH),
                        )
                    }

                    // 2. Render dimmed outer scrim strictly OUTSIDE the circle using ClipOp.Difference
                    //    (avoids BlendMode.Clear blacking out the underlying bitmap layer on Android GPUs)
                    val circlePath = Path().apply {
                        addOval(Rect(center = stageCenter, radius = cropRadius))
                    }
                    clipPath(circlePath, clipOp = ClipOp.Difference) {
                        drawRect(color = Color.Black.copy(alpha = 0.65f))
                    }

                    // 3. Rule-of-thirds + subtle crosshair clipped strictly INSIDE the circle
                    clipPath(circlePath, clipOp = ClipOp.Intersect) {
                        val gridThird = cropDiameter / 3f
                        val left = stageCenter.x - cropRadius
                        val top = stageCenter.y - cropRadius
                        val gridColor = Color.White.copy(alpha = 0.28f)
                        for (i in 1..2) {
                            val xLine = left + gridThird * i
                            val yLine = top + gridThird * i
                            drawLine(
                                color = gridColor,
                                start = Offset(xLine, top),
                                end = Offset(xLine, top + cropDiameter),
                                strokeWidth = 1.dp.toPx(),
                            )
                            drawLine(
                                color = gridColor,
                                start = Offset(left, yLine),
                                end = Offset(left + cropDiameter, yLine),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                        val crossHalf = 12.dp.toPx()
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(stageCenter.x - crossHalf, stageCenter.y),
                            end = Offset(stageCenter.x + crossHalf, stageCenter.y),
                            strokeWidth = 1.2.dp.toPx(),
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(stageCenter.x, stageCenter.y - crossHalf),
                            end = Offset(stageCenter.x, stageCenter.y + crossHalf),
                            strokeWidth = 1.2.dp.toPx(),
                        )
                    }

                    // 4. Crisp outer white halo + inner cyan crop border
                    drawCircle(
                        color = Color.White.copy(alpha = 0.45f),
                        radius = cropRadius + 1.5.dp.toPx(),
                        center = stageCenter,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = colors.cyan,
                        radius = cropRadius,
                        center = stageCenter,
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }
            }
        }

        // Bottom Controls Panel (placed outside BoxWithConstraints so circle is never obscured)
        if (loadError == null && rotatedBitmap != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bgElevated)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Pinch to zoom (${"%.1f".format(zoom)}x) & drag to center your photo",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            rotationDegrees = (rotationDegrees + 90) % 360
                            panOffset = Offset.Zero
                        },
                        enabled = !isUploading && !isProcessingCrop,
                        border = BorderStroke(1.dp, colors.glassStroke),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate 90", tint = colors.cyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rotate 90°", color = colors.textPrimary, softWrap = false, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            rotationDegrees = 0
                            zoom = 1f
                            panOffset = Offset.Zero
                        },
                        enabled = !isUploading && !isProcessingCrop,
                        border = BorderStroke(1.dp, colors.glassStroke),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset", color = colors.textSecondary, softWrap = false, maxLines = 1)
                    }
                }

                Button(
                    onClick = {
                        if (isProcessingCrop || isUploading) return@Button
                        isProcessingCrop = true
                        val bmpToCrop = rotatedBitmap
                        val capturedZoom = zoom
                        val capturedPan = panOffset
                        val capturedDiameter = latestCropDiameter
                        val capturedBaseScale = latestBaseScale
                        scope.launch {
                            val jpegBytes = withContext(Dispatchers.Default) {
                                renderCroppedSquareJpeg(
                                    bitmap = bmpToCrop,
                                    cropDiameter = capturedDiameter,
                                    baseScale = capturedBaseScale,
                                    zoom = capturedZoom,
                                    panOffset = capturedPan,
                                )
                            }
                            isProcessingCrop = false
                            onSaveCroppedJpeg(jpegBytes)
                        }
                    },
                    enabled = !isUploading && !isProcessingCrop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.emerald,
                        contentColor = colors.bgPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    if (isUploading || isProcessingCrop) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.bgPrimary, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isUploading) "Uploading Photo..." else "Cropping...",
                            fontWeight = FontWeight.Bold,
                            softWrap = false,
                            maxLines = 1,
                        )
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Photo", fontWeight = FontWeight.Bold, softWrap = false, maxLines = 1)
                    }
                }
            }
        }
    }
}

private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val m = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            m.postRotate(90f)
            m.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            m.postRotate(270f)
            m.postScale(-1f, 1f)
        }
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
}

private fun renderCroppedSquareJpeg(
    bitmap: Bitmap,
    cropDiameter: Float,
    baseScale: Float,
    zoom: Float,
    panOffset: Offset,
): ByteArray {
    val outSize = 512
    val outBitmap = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(outBitmap)
    canvas.drawColor(android.graphics.Color.rgb(11, 14, 26))

    val outFactor = outSize.toFloat() / cropDiameter.coerceAtLeast(1f)
    val matrix = Matrix().apply {
        postTranslate(-bitmap.width / 2f, -bitmap.height / 2f)
        postScale(baseScale * zoom, baseScale * zoom)
        postTranslate(panOffset.x, panOffset.y)
        postScale(outFactor, outFactor)
        postTranslate(outSize / 2f, outSize / 2f)
    }

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(bitmap, matrix, paint)

    return ByteArrayOutputStream().use { out ->
        outBitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        outBitmap.recycle()
        out.toByteArray()
    }
}

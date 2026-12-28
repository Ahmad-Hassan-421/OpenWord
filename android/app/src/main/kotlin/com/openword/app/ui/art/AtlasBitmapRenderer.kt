package com.openword.app.ui.art

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader

/**
 * Renders the new Robot Atlas mascot to an Android [Bitmap] for use in
 * App Widgets (RemoteViews) and rich Notifications (BigPicture / LargeIcon).
 */
object AtlasBitmapRenderer {
    fun render(mood: AtlasMood = AtlasMood.IDLE, sizePx: Int = 256): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = sizePx / 240f
        canvas.save()
        canvas.scale(scale, scale)

        val accent = when (mood) {
            AtlasMood.MAD -> Color.rgb(255, 176, 32)
            AtlasMood.ANGRY -> Color.rgb(255, 75, 58)
            AtlasMood.SLEEP -> Color.argb(180, 44, 230, 255)
            else -> Color.rgb(44, 230, 255)
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Subtle aura glow behind Atlas
        paint.color = Color.argb(46, Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawCircle(120f, 118f, 92f, paint)

        // Hoodie shoulders & torso
        paint.shader = LinearGradient(0f, 148f, 0f, 232f, Color.rgb(40, 58, 90), Color.rgb(15, 25, 43), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(66f, 148f, 174f, 236f), 28f, 28f, paint)
        paint.shader = null

        // Kangaroo pocket + drawstrings
        paint.color = Color.rgb(15, 25, 43)
        canvas.drawRoundRect(RectF(86f, 192f, 154f, 224f), 10f, 10f, paint)
        paint.color = Color.rgb(240, 245, 255)
        paint.strokeWidth = 3f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(108f, 156f, 106f, 184f, paint)
        canvas.drawLine(132f, 156f, 134f, 184f, paint)
        paint.color = accent
        canvas.drawCircle(106f, 185f, 3.5f, paint)
        canvas.drawCircle(134f, 185f, 3.5f, paint)

        // Headphone band
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 14f
        paint.color = Color.rgb(15, 25, 43)
        canvas.drawArc(RectF(48f, 24f, 192f, 148f), 186f, 168f, false, paint)
        paint.strokeWidth = 3f
        paint.color = accent
        canvas.drawArc(RectF(54f, 30f, 186f, 140f), 196f, 148f, false, paint)
        paint.style = Paint.Style.FILL

        // Ear cups
        paint.color = Color.rgb(24, 38, 64)
        canvas.drawRoundRect(RectF(36f, 66f, 62f, 124f), 12f, 12f, paint)
        canvas.drawRoundRect(RectF(178f, 66f, 204f, 124f), 12f, 12f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = accent
        canvas.drawRoundRect(RectF(40f, 72f, 58f, 118f), 9f, 9f, paint)
        canvas.drawRoundRect(RectF(182f, 72f, 200f, 118f), 9f, 9f, paint)
        paint.style = Paint.Style.FILL

        // White helmet
        paint.shader = LinearGradient(0f, 40f, 0f, 152f, Color.rgb(247, 250, 255), Color.rgb(186, 200, 220), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(58f, 42f, 182f, 148f), 46f, 46f, paint)
        paint.shader = null

        // Dark visor screen
        paint.shader = LinearGradient(0f, 58f, 0f, 134f, Color.rgb(16, 36, 60), Color.rgb(7, 17, 31), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(72f, 60f, 168f, 132f), 28f, 28f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawRoundRect(RectF(72f, 60f, 168f, 132f), 28f, 28f, paint)
        paint.style = Paint.Style.FILL

        // Eyes & Mouth by mood
        paint.color = accent
        when (mood) {
            AtlasMood.MAD, AtlasMood.ANGRY -> {
                canvas.drawRoundRect(RectF(90f, 84f, 108f, 102f), 6f, 6f, paint)
                canvas.drawRoundRect(RectF(132f, 84f, 150f, 102f), 6f, 6f, paint)
                paint.color = Color.rgb(7, 17, 31)
                paint.strokeWidth = 9f
                val slant = if (mood == AtlasMood.ANGRY) 10f else 6f
                canvas.drawLine(86f, 80f, 111f, 80f + slant, paint)
                canvas.drawLine(154f, 80f, 129f, 80f + slant, paint)
                paint.color = accent
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 4f
                if (mood == AtlasMood.ANGRY) {
                    val zig = Path().apply {
                        moveTo(104f, 118f); lineTo(112f, 111f); lineTo(120f, 118f)
                        lineTo(128f, 111f); lineTo(136f, 118f)
                    }
                    canvas.drawPath(zig, paint)
                } else {
                    canvas.drawLine(108f, 118f, 132f, 114f, paint)
                }
            }
            AtlasMood.SAD -> {
                canvas.drawRoundRect(RectF(92f, 86f, 106f, 100f), 6f, 6f, paint)
                canvas.drawRoundRect(RectF(134f, 86f, 148f, 100f), 6f, 6f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 4f
                canvas.drawArc(RectF(106f, 110f, 134f, 124f), 200f, 140f, false, paint)
            }
            AtlasMood.CELEBRATE, AtlasMood.CHEER, AtlasMood.HELLO, AtlasMood.WELCOME, AtlasMood.EXCITED -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 5f
                canvas.drawArc(RectF(88f, 84f, 110f, 104f), 195f, 150f, false, paint)
                canvas.drawArc(RectF(130f, 84f, 152f, 104f), 195f, 150f, false, paint)
                paint.style = Paint.Style.FILL
                canvas.drawArc(RectF(106f, 106f, 134f, 122f), 0f, 180f, true, paint)
            }
            else -> {
                canvas.drawRoundRect(RectF(91f, 84f, 107f, 104f), 7f, 7f, paint)
                canvas.drawRoundRect(RectF(133f, 84f, 149f, 104f), 7f, 7f, paint)
                paint.color = Color.WHITE
                canvas.drawCircle(96f, 90f, 2.6f, paint)
                canvas.drawCircle(138f, 90f, 2.6f, paint)
                paint.color = accent
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 4f
                canvas.drawArc(RectF(106f, 104f, 134f, 120f), 15f, 150f, false, paint)
            }
        }

        // Steam puffs when mad or angry
        if (mood == AtlasMood.MAD || mood == AtlasMood.ANGRY) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent))
            canvas.drawCircle(198f, 36f, 10f, paint)
            canvas.drawCircle(210f, 22f, 7f, paint)
            if (mood == AtlasMood.ANGRY) {
                canvas.drawCircle(42f, 36f, 10f, paint)
                canvas.drawCircle(30f, 22f, 7f, paint)
            }
        }

        canvas.restore()
        return bitmap
    }
}

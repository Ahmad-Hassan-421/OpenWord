package com.openword.app.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Robot Atlas palette — matching the character model sheet
private val SHELL_TOP = Color(0xFFF7FAFF)
private val SHELL_MID = Color(0xFFE5ECF6)
private val SHELL_SHADOW = Color(0xFFBAC8DC)
private val VISOR_DARK = Color(0xFF07111F)
private val VISOR_MID = Color(0xFF10243C)
private val HOODIE_TOP = Color(0xFF283A5A)
private val HOODIE_MID = Color(0xFF182640)
private val HOODIE_DEEP = Color(0xFF0F192B)
private val PACK_COLOR = Color(0xFFDDE6F3)
private val PACK_SHADOW = Color(0xFF9EB0C8)
private val GLOW_CYAN = Color(0xFF2CE6FF)
private val GLOW_CYAN_SOFT = Color(0xFF7DF1FF)
private val GLOW_AMBER = Color(0xFFFFB020)
private val GLOW_RED = Color(0xFFFF4B3A)
private val GLOW_GOLD = Color(0xFFFFD864)
private val SHOE_BLUE = Color(0xFF1898D5)

private const val WIDTH = 240f
private const val HEIGHT = 300f

private enum class VisorEyes { OPEN, HAPPY, CLOSED, THINK, SAD, MAD, ANGRY, EXCITED }
private enum class VisorMouth { SMILE, OPEN, FLAT, SAD, SMALL, TALK, MAD, ANGRY }
private enum class HandPose { POCKET, FIST, OPEN, THUMB_UP }

private data class RobotRig(
    val leftArm: Float = 8f,
    val leftElbow: Float = -24f,
    val rightArm: Float = 8f,
    val rightElbow: Float = -24f,
    val leftLeg: Float = 0f,
    val rightLeg: Float = 0f,
    val headTilt: Float = 0f,
    val lookX: Float = 0f,
    val lookY: Float = 0f,
    val bounce: Float = 0f,
    val mouthOpen: Float = 0f,
    val handsInPocket: Float = 1f,
) {
    fun toArray() = floatArrayOf(
        leftArm, leftElbow, rightArm, rightElbow,
        leftLeg, rightLeg, headTilt, lookX, lookY,
        bounce, mouthOpen, handsInPocket,
    )
}

private fun rigFrom(v: FloatArray) = RobotRig(
    v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11],
)

/** What Robot Atlas is doing. Every mood has smooth procedural animation and spring transitions. */
enum class AtlasMood {
    IDLE,
    HELLO,
    WELCOME,
    CELEBRATE,
    THINK,
    LISTEN,
    CHEER,
    SAD,
    SLEEP,
    TALK,
    MAD,
    ANGRY,
    EXCITED,
    STRIDE,
    PROUD;

    internal val rig: FloatArray
        get() = when (this) {
            // Default on Home: relaxed cool stance with BOTH hands tucked in hoodie pocket.
            IDLE -> RobotRig(leftArm = 10f, leftElbow = -26f, rightArm = 10f, rightElbow = -26f, handsInPocket = 1f)
            HELLO -> RobotRig(leftArm = 10f, leftElbow = -24f, rightArm = 118f, rightElbow = 32f, headTilt = -4f, lookX = 1.5f, mouthOpen = 0.7f, handsInPocket = 0f)
            WELCOME -> RobotRig(leftArm = 62f, leftElbow = 20f, rightArm = 62f, rightElbow = 20f, mouthOpen = 0.85f, handsInPocket = 0f)
            CELEBRATE -> RobotRig(leftArm = 102f, leftElbow = 28f, rightArm = 102f, rightElbow = 28f, leftLeg = 18f, rightLeg = -10f, headTilt = 4f, mouthOpen = 1f, handsInPocket = 0f)
            THINK -> RobotRig(leftArm = 12f, leftElbow = -24f, rightArm = -6f, rightElbow = -132f, headTilt = 7f, lookX = 3.5f, lookY = -3f, handsInPocket = 0f)
            LISTEN -> RobotRig(leftArm = 104f, leftElbow = 124f, rightArm = 104f, rightElbow = 124f, headTilt = -5f, mouthOpen = 0.35f, handsInPocket = 0f)
            CHEER -> RobotRig(leftArm = 58f, leftElbow = 40f, rightArm = 10f, rightElbow = -24f, headTilt = -3f, mouthOpen = 0.75f, handsInPocket = 0f)
            SAD -> RobotRig(leftArm = 4f, leftElbow = -6f, rightArm = 4f, rightElbow = -6f, headTilt = 7f, lookY = 4f, handsInPocket = 0f)
            SLEEP -> RobotRig(leftArm = 8f, leftElbow = -20f, rightArm = 8f, rightElbow = -20f, headTilt = 10f, handsInPocket = 1f)
            TALK -> RobotRig(leftArm = 12f, leftElbow = -26f, rightArm = 48f, rightElbow = 48f, headTilt = -3f, mouthOpen = 0.5f, handsInPocket = 0f)
            MAD -> RobotRig(leftArm = 26f, leftElbow = -38f, rightArm = 26f, rightElbow = -38f, headTilt = -2f, lookY = 1f, handsInPocket = 0f)
            ANGRY -> RobotRig(leftArm = 42f, leftElbow = -46f, rightArm = 42f, rightElbow = -46f, headTilt = 2f, mouthOpen = 0.6f, handsInPocket = 0f)
            EXCITED -> RobotRig(leftArm = 92f, leftElbow = 32f, rightArm = 92f, rightElbow = 32f, headTilt = 3f, mouthOpen = 1f, handsInPocket = 0f)
            STRIDE -> RobotRig(leftArm = 28f, leftElbow = 12f, rightArm = -22f, rightElbow = 14f, leftLeg = -22f, rightLeg = 22f, headTilt = -2f, handsInPocket = 0f)
            PROUD -> RobotRig(leftArm = 30f, leftElbow = -40f, rightArm = 30f, rightElbow = -40f, headTilt = -3f, mouthOpen = 0.4f, handsInPocket = 0f)
        }.toArray()
}

/** Robot Atlas mascot with glowing visor, headphones, hoodie (hands in pockets by default), and smooth animations. */
@Composable
fun AtlasMascot(mood: AtlasMood, height: Dp, modifier: Modifier = Modifier) {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1e9f }
    }
    var from by remember { mutableStateOf(mood.rig) }
    var to by remember { mutableStateOf(mood.rig) }
    val blend = remember { Animatable(1f) }
    LaunchedEffect(mood) {
        val now = blend.value
        from = FloatArray(from.size) { from[it] + (to[it] - from[it]) * now }
        to = mood.rig
        blend.snapTo(0f)
        blend.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))
    }
    Canvas(
        modifier = modifier
            .height(height)
            .aspectRatio(WIDTH / HEIGHT)
            .clearAndSetSemantics {},
    ) {
        val t = blend.value
        val rig = rigFrom(FloatArray(from.size) { from[it] + (to[it] - from[it]) * t })
        withTransform({ scale(size.width / WIDTH, size.height / HEIGHT, Offset.Zero) }) {
            RobotAtlasPainter(this, seconds.floatValue).draw(mood, rig)
        }
    }
}

private class RobotAtlasPainter(private val scope: DrawScope, private val time: Float) {
    private val cx = 120f

    fun draw(mood: AtlasMood, baseRig: RobotRig) {
        var rig = baseRig
        var lift = 0f
        var bodyShakeX = 0f
        var squash = 1f + 0.016f * sin(time * 2.2f)
        var headBob = 2.2f * sin(time * 2.2f)

        val accentColor = when (mood) {
            AtlasMood.MAD -> GLOW_AMBER
            AtlasMood.ANGRY -> GLOW_RED
            AtlasMood.CELEBRATE, AtlasMood.EXCITED -> GLOW_CYAN_SOFT
            AtlasMood.SLEEP -> GLOW_CYAN.copy(alpha = 0.45f)
            else -> GLOW_CYAN
        }

        when (mood) {
            AtlasMood.IDLE -> {
                rig = rig.copy(
                    lookX = 2.2f * sin(time * 0.9f),
                    lookY = 0.8f * sin(time * 1.4f),
                    headTilt = 2.2f * sin(time * 1.1f),
                )
            }
            AtlasMood.HELLO -> {
                rig = rig.copy(rightElbow = rig.rightElbow + 22f * sin(time * 8.5f))
                lift = 3f * abs(sin(time * 3.5f))
            }
            AtlasMood.WELCOME -> {
                val w = 8f * sin(time * 4.5f)
                rig = rig.copy(leftElbow = rig.leftElbow + w, rightElbow = rig.rightElbow + w)
                lift = 4f * abs(sin(time * 3.2f))
            }
            AtlasMood.CELEBRATE -> {
                val jump = abs(sin(time * 4.8f))
                lift = 24f * jump
                squash = 1f + 0.06f * (jump - 0.4f)
                rig = rig.copy(
                    leftLeg = rig.leftLeg * jump,
                    rightLeg = rig.rightLeg * jump,
                    headTilt = 5f * sin(time * 4.8f),
                )
            }
            AtlasMood.EXCITED -> {
                val hop = abs(sin(time * 6.2f))
                lift = 14f * hop
                squash = 1f + 0.05f * (hop - 0.3f)
                rig = rig.copy(
                    leftElbow = rig.leftElbow + 14f * sin(time * 9f),
                    rightElbow = rig.rightElbow + 14f * sin(time * 9f + 0.8f),
                )
            }
            AtlasMood.LISTEN -> {
                rig = rig.copy(headTilt = 6f * sin(time * 2.8f))
                lift = 3f * abs(sin(time * 2.8f))
            }
            AtlasMood.CHEER -> {
                lift = 5f * abs(sin(time * 3.8f))
                rig = rig.copy(leftArm = rig.leftArm + 5f * sin(time * 6f))
            }
            AtlasMood.TALK -> {
                rig = rig.copy(
                    mouthOpen = 0.2f + 0.65f * abs(sin(time * 7.5f) * cos(time * 2.1f)),
                    rightElbow = rig.rightElbow + 12f * sin(time * 3.2f),
                )
            }
            AtlasMood.STRIDE -> {
                val stride = sin(time * 5.2f)
                lift = 5f * abs(stride)
                rig = rig.copy(
                    leftLeg = stride * 24f,
                    rightLeg = -stride * 24f,
                    leftArm = stride * 22f,
                    rightArm = -stride * 22f,
                )
            }
            AtlasMood.MAD -> {
                bodyShakeX = 1.6f * sin(time * 20f)
                rig = rig.copy(headTilt = -2f + 1.5f * sin(time * 4f))
            }
            AtlasMood.ANGRY -> {
                bodyShakeX = 3.2f * sin(time * 28f)
                lift = 3f * abs(sin(time * 7f))
                rig = rig.copy(headTilt = 3f * sin(time * 14f))
            }
            AtlasMood.SLEEP -> {
                squash = 1f + 0.025f * sin(time * 1.4f)
                headBob = 3.5f * sin(time * 1.4f)
            }
            AtlasMood.SAD -> {
                headBob = 2f * sin(time * 1.3f)
            }
            AtlasMood.THINK, AtlasMood.PROUD -> Unit
        }

        val sinceBlink = time % 3.8f
        val blink = if (sinceBlink < 0.16f) abs(sinceBlink - 0.08f) / 0.08f else 1f

        // Ground glow platform shadow
        val shadowScale = (1f - lift / 90f).coerceIn(0.6f, 1f)
        scope.drawOval(
            color = accentColor.copy(alpha = 0.20f * shadowScale),
            topLeft = Offset(cx - 56f * shadowScale, 280f),
            size = Size(112f * shadowScale, 16f * shadowScale),
        )
        scope.drawOval(
            color = Color(0x66000000),
            topLeft = Offset(cx - 42f * shadowScale, 283f),
            size = Size(84f * shadowScale, 10f * shadowScale),
        )

        if (mood == AtlasMood.CELEBRATE || mood == AtlasMood.EXCITED) drawSparkles(accentColor)
        if (mood == AtlasMood.LISTEN) drawSoundWaves(accentColor)

        scope.withTransform({
            translate(bodyShakeX, -lift)
            scale(2f - squash, squash, Offset(cx, 286f))
        }) {
            drawBackpack(accentColor)
            drawLegs(rig.leftLeg, rig.rightLeg, accentColor)
            if (rig.handsInPocket < 0.5f) {
                drawArmsBehindOrFront(mood, rig, accentColor, isInPocket = false)
            }
            drawHoodieTorso(accentColor, handsInPocket = rig.handsInPocket >= 0.5f)
            if (rig.handsInPocket >= 0.5f) {
                drawArmsBehindOrFront(mood, rig, accentColor, isInPocket = true)
            }
            scope.withTransform({
                translate(0f, headBob)
                rotate(rig.headTilt, Offset(cx, 146f))
            }) {
                drawHeadAndHeadphones(mood, rig, blink, accentColor)
            }
            if (mood == AtlasMood.THINK) drawThoughtBubble(accentColor)
            if (mood == AtlasMood.SLEEP) drawSleepZzz(accentColor)
            if (mood == AtlasMood.MAD || mood == AtlasMood.ANGRY) drawSteamPuffs(mood == AtlasMood.ANGRY, accentColor)
        }
    }

    private fun drawBackpack(accent: Color) {
        scope.drawRoundRect(
            brush = Brush.verticalGradient(listOf(PACK_COLOR, PACK_SHADOW), 152f, 224f),
            topLeft = Offset(72f, 152f),
            size = Size(96f, 68f),
            cornerRadius = CornerRadius(18f, 18f),
        )
        scope.drawCircle(accent.copy(alpha = 0.7f), 3.5f, Offset(84f, 178f))
        scope.drawCircle(accent.copy(alpha = 0.7f), 3.5f, Offset(156f, 178f))
    }

    private fun drawLegs(leftLeg: Float, rightLeg: Float, accent: Color) {
        drawOneLeg(104f, leftLeg, accent)
        drawOneLeg(136f, rightLeg, accent)
    }

    private fun drawOneLeg(x: Float, angle: Float, accent: Color) {
        scope.withTransform({ rotate(angle, Offset(x, 228f)) }) {
            // Pant leg
            scope.drawRoundRect(
                brush = Brush.verticalGradient(listOf(HOODIE_MID, HOODIE_DEEP), 224f, 266f),
                topLeft = Offset(x - 13f, 224f),
                size = Size(26f, 44f),
                cornerRadius = CornerRadius(10f, 10f),
            )
            // Cyan cuff
            scope.drawRoundRect(
                color = accent.copy(alpha = 0.85f),
                topLeft = Offset(x - 12f, 260f),
                size = Size(24f, 5f),
                cornerRadius = CornerRadius(3f, 3f),
            )
            // Chunky robot sneaker
            scope.drawRoundRect(
                brush = Brush.verticalGradient(listOf(SHELL_TOP, SHELL_SHADOW), 263f, 286f),
                topLeft = Offset(x - 15f, 263f),
                size = Size(30f, 22f),
                cornerRadius = CornerRadius(10f, 10f),
            )
            // Sneaker sole + blue stripe
            scope.drawRoundRect(
                color = SHOE_BLUE,
                topLeft = Offset(x - 15f, 276f),
                size = Size(30f, 6f),
                cornerRadius = CornerRadius(4f, 4f),
            )
            scope.drawRoundRect(
                color = SHELL_TOP,
                topLeft = Offset(x - 16f, 281f),
                size = Size(32f, 5f),
                cornerRadius = CornerRadius(3f, 3f),
            )
        }
    }

    private fun drawHoodieTorso(accent: Color, handsInPocket: Boolean) {
        // Main navy hoodie body
        val torso = Path().apply {
            moveTo(82f, 154f)
            cubicTo(70f, 174f, 70f, 208f, 77f, 232f)
            cubicTo(98f, 240f, 142f, 240f, 163f, 232f)
            cubicTo(170f, 208f, 170f, 174f, 158f, 154f)
            close()
        }
        scope.drawPath(torso, Brush.verticalGradient(listOf(HOODIE_TOP, HOODIE_MID, HOODIE_DEEP), 152f, 238f))

        // Ribbed cyan-accent hem
        scope.drawRoundRect(
            color = HOODIE_DEEP,
            topLeft = Offset(78f, 225f),
            size = Size(84f, 11f),
            cornerRadius = CornerRadius(5f, 5f),
        )
        scope.drawLine(accent.copy(alpha = 0.7f), Offset(82f, 228f), Offset(158f, 228f), 2f, StrokeCap.Round)

        // Kangaroo front pocket
        val pocket = Path().apply {
            moveTo(92f, 198f)
            lineTo(148f, 198f)
            lineTo(154f, 222f)
            lineTo(86f, 222f)
            close()
        }
        scope.drawPath(pocket, HOODIE_DEEP.copy(alpha = 0.65f))
        scope.drawPath(pocket, accent.copy(alpha = if (handsInPocket) 0.5f else 0.25f), style = Stroke(1.8f, join = StrokeJoin.Round))

        // Subtle bulge inside pocket when hands are tucked in!
        if (handsInPocket) {
            scope.drawOval(
                color = HOODIE_TOP.copy(alpha = 0.45f),
                topLeft = Offset(94f, 204f),
                size = Size(20f, 13f),
            )
            scope.drawOval(
                color = HOODIE_TOP.copy(alpha = 0.45f),
                topLeft = Offset(126f, 204f),
                size = Size(20f, 13f),
            )
        }

        // Hood collar + cyan trim
        scope.drawRoundRect(
            color = HOODIE_DEEP,
            topLeft = Offset(86f, 148f),
            size = Size(68f, 16f),
            cornerRadius = CornerRadius(9f, 9f),
        )
        scope.drawLine(accent.copy(alpha = 0.85f), Offset(92f, 161f), Offset(148f, 161f), 2f, StrokeCap.Round)

        // Glowing hoodie drawstrings
        scope.drawLine(SHELL_TOP.copy(alpha = 0.9f), Offset(109f, 162f), Offset(107f, 188f), 3f, StrokeCap.Round)
        scope.drawLine(SHELL_TOP.copy(alpha = 0.9f), Offset(131f, 162f), Offset(133f, 188f), 3f, StrokeCap.Round)
        scope.drawCircle(accent, 3f, Offset(107f, 189f))
        scope.drawCircle(accent, 3f, Offset(133f, 189f))
    }

    private fun drawArmsBehindOrFront(mood: AtlasMood, rig: RobotRig, accent: Color, isInPocket: Boolean) {
        if (isInPocket) {
            // Left sleeve curves smoothly into the front hoodie pocket
            drawPocketSleeve(isLeft = true, accent = accent)
            drawPocketSleeve(isLeft = false, accent = accent)
            return
        }
        val leftHand = when (mood) {
            AtlasMood.CHEER -> HandPose.THUMB_UP
            AtlasMood.WELCOME, AtlasMood.CELEBRATE, AtlasMood.EXCITED -> HandPose.OPEN
            else -> HandPose.FIST
        }
        val rightHand = when (mood) {
            AtlasMood.HELLO, AtlasMood.WELCOME, AtlasMood.CELEBRATE, AtlasMood.EXCITED, AtlasMood.TALK -> HandPose.OPEN
            else -> HandPose.FIST
        }
        drawArm(isLeft = true, shoulderDeg = rig.leftArm, elbowDeg = rig.leftElbow, pose = leftHand, accent = accent)
        drawArm(isLeft = false, shoulderDeg = rig.rightArm, elbowDeg = rig.rightElbow, pose = rightHand, accent = accent)
    }

    private fun drawPocketSleeve(isLeft: Boolean, accent: Color) {
        val dir = if (isLeft) -1f else 1f
        val sx = cx + dir * 42f
        val ex = cx + dir * 47f
        val px = cx + dir * 24f
        val sleeve = Path().apply {
            moveTo(sx, 164f)
            quadraticTo(ex, 194f, px, 209f)
        }
        scope.drawPath(sleeve, HOODIE_DEEP, style = Stroke(24f, cap = StrokeCap.Round))
        scope.drawPath(sleeve, HOODIE_MID, style = Stroke(19f, cap = StrokeCap.Round))
        // Subtle cyan trim line along sleeve cuff entering pocket
        scope.drawCircle(accent.copy(alpha = 0.7f), 2.5f, Offset(px + dir * 4f, 205f))
    }

    private fun drawArm(isLeft: Boolean, shoulderDeg: Float, elbowDeg: Float, pose: HandPose, accent: Color) {
        val side = if (isLeft) -1f else 1f
        val sx = cx + side * 42f
        val sy = 166f
        scope.withTransform({ rotate(side * shoulderDeg, Offset(sx, sy)) }) {
            // Upper sleeve
            scope.drawLine(HOODIE_DEEP, Offset(sx, sy), Offset(sx + side * 6f, sy + 28f), 23f, StrokeCap.Round)
            scope.drawLine(HOODIE_MID, Offset(sx, sy), Offset(sx + side * 6f, sy + 28f), 19f, StrokeCap.Round)

            val ex = sx + side * 6f
            val ey = sy + 28f
            scope.withTransform({ rotate(side * elbowDeg, Offset(ex, ey)) }) {
                // Forearm sleeve
                scope.drawLine(HOODIE_DEEP, Offset(ex, ey), Offset(ex + side * 3f, ey + 24f), 21f, StrokeCap.Round)
                scope.drawLine(HOODIE_MID, Offset(ex, ey), Offset(ex + side * 3f, ey + 24f), 17f, StrokeCap.Round)
                // Cyan wrist cuff
                scope.drawCircle(accent, 9f, Offset(ex + side * 3f, ey + 24f))
                // White robotic hand
                val hx = ex + side * 3f
                val hy = ey + 34f
                scope.drawCircle(SHELL_TOP, 10.5f, Offset(hx, hy))
                scope.drawCircle(SHELL_SHADOW, 10.5f, Offset(hx, hy), style = Stroke(1.6f))
                when (pose) {
                    HandPose.OPEN -> scope.drawCircle(accent.copy(alpha = 0.9f), 4f, Offset(hx, hy))
                    HandPose.THUMB_UP -> {
                        scope.drawLine(SHELL_TOP, Offset(hx, hy - 3f), Offset(hx - side * 12f, hy - 14f), 7f, StrokeCap.Round)
                        scope.drawCircle(accent, 2.5f, Offset(hx, hy))
                    }
                    HandPose.FIST, HandPose.POCKET -> {
                        scope.drawLine(SHELL_SHADOW, Offset(hx - 4f, hy + 2f), Offset(hx + 4f, hy + 2f), 1.6f, StrokeCap.Round)
                    }
                }
            }
        }
    }

    private fun drawHeadAndHeadphones(mood: AtlasMood, rig: RobotRig, blink: Float, accent: Color) {
        // Headband arching smoothly over helmet
        scope.drawArc(
            color = HOODIE_DEEP,
            startAngle = 188f,
            sweepAngle = 164f,
            useCenter = false,
            topLeft = Offset(50f, 34f),
            size = Size(140f, 128f),
            style = Stroke(16f, cap = StrokeCap.Round),
        )
        scope.drawArc(
            color = accent,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(56f, 40f),
            size = Size(128f, 118f),
            style = Stroke(3f, cap = StrokeCap.Round),
        )

        // Left & right glowing ear-cups
        drawEarCup(52f, 95f, accent)
        drawEarCup(188f, 95f, accent)

        // Smooth white robot helmet shell
        scope.drawRoundRect(
            brush = Brush.verticalGradient(listOf(SHELL_TOP, SHELL_MID, SHELL_SHADOW), 42f, 152f),
            topLeft = Offset(58f, 46f),
            size = Size(124f, 104f),
            cornerRadius = CornerRadius(48f, 48f),
        )
        // Soft top specular highlight
        scope.drawOval(
            color = Color.White.copy(alpha = 0.65f),
            topLeft = Offset(86f, 54f),
            size = Size(68f, 14f),
        )

        // Dark glossy visor face screen
        scope.drawRoundRect(
            brush = Brush.verticalGradient(listOf(VISOR_MID, VISOR_DARK), 62f, 140f),
            topLeft = Offset(72f, 64f),
            size = Size(96f, 72f),
            cornerRadius = CornerRadius(30f, 30f),
        )
        scope.drawRoundRect(
            color = accent.copy(alpha = 0.45f),
            topLeft = Offset(72f, 64f),
            size = Size(96f, 72f),
            cornerRadius = CornerRadius(30f, 30f),
            style = Stroke(2f),
        )
        // Visor glass reflection arc
        scope.drawArc(
            color = Color.White.copy(alpha = 0.14f),
            startAngle = 200f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(80f, 70f),
            size = Size(52f, 24f),
            style = Stroke(4f, cap = StrokeCap.Round),
        )

        // Eyes & Mouth on visor
        val eyeStyle = when (mood) {
            AtlasMood.CELEBRATE, AtlasMood.CHEER, AtlasMood.HELLO, AtlasMood.WELCOME -> VisorEyes.HAPPY
            AtlasMood.EXCITED -> VisorEyes.EXCITED
            AtlasMood.SLEEP -> VisorEyes.CLOSED
            AtlasMood.THINK -> VisorEyes.THINK
            AtlasMood.SAD -> VisorEyes.SAD
            AtlasMood.MAD -> VisorEyes.MAD
            AtlasMood.ANGRY -> VisorEyes.ANGRY
            else -> VisorEyes.OPEN
        }
        val mouthStyle = when (mood) {
            AtlasMood.IDLE, AtlasMood.LISTEN, AtlasMood.PROUD -> VisorMouth.SMILE
            AtlasMood.THINK -> VisorMouth.FLAT
            AtlasMood.SAD -> VisorMouth.SAD
            AtlasMood.SLEEP -> VisorMouth.SMALL
            AtlasMood.TALK -> VisorMouth.TALK
            AtlasMood.MAD -> VisorMouth.MAD
            AtlasMood.ANGRY -> VisorMouth.ANGRY
            else -> VisorMouth.OPEN
        }

        drawVisorFace(eyeStyle, mouthStyle, blink, rig.lookX, rig.lookY, rig.mouthOpen, accent)
    }

    private fun drawEarCup(x: Float, y: Float, accent: Color) {
        scope.drawRoundRect(
            brush = Brush.verticalGradient(listOf(HOODIE_TOP, HOODIE_DEEP), y - 28f, y + 28f),
            topLeft = Offset(x - 13f, y - 28f),
            size = Size(26f, 56f),
            cornerRadius = CornerRadius(12f, 12f),
        )
        scope.drawRoundRect(
            color = accent.copy(alpha = 0.85f),
            topLeft = Offset(x - 9f, y - 21f),
            size = Size(18f, 42f),
            cornerRadius = CornerRadius(9f, 9f),
            style = Stroke(2.4f),
        )
        // Mini animated waveform bar on ear-cup
        val pulse = 4f + 5f * abs(sin(time * 4.5f))
        scope.drawLine(accent, Offset(x, y - pulse), Offset(x, y + pulse), 2.5f, StrokeCap.Round)
    }

    private fun drawVisorFace(
        eyes: VisorEyes,
        mouth: VisorMouth,
        blink: Float,
        lx: Float,
        ly: Float,
        mouthOpen: Float,
        accent: Color,
    ) {
        val leftX = 99f + lx
        val rightX = 141f + lx
        val eyeY = 96f + ly

        when {
            eyes == VisorEyes.CLOSED -> {
                scope.drawLine(accent, Offset(leftX - 8f, eyeY + 2f), Offset(leftX + 8f, eyeY + 2f), 4f, StrokeCap.Round)
                scope.drawLine(accent, Offset(rightX - 8f, eyeY + 2f), Offset(rightX + 8f, eyeY + 2f), 4f, StrokeCap.Round)
            }
            eyes == VisorEyes.HAPPY -> {
                scope.drawArc(accent, 195f, 150f, false, Offset(leftX - 10f, eyeY - 7f), Size(20f, 18f), style = Stroke(4.5f, cap = StrokeCap.Round))
                scope.drawArc(accent, 195f, 150f, false, Offset(rightX - 10f, eyeY - 7f), Size(20f, 18f), style = Stroke(4.5f, cap = StrokeCap.Round))
            }
            eyes == VisorEyes.EXCITED -> {
                drawStar(leftX, eyeY, 9.5f, accent)
                drawStar(rightX, eyeY, 9.5f, accent)
            }
            eyes == VisorEyes.MAD || eyes == VisorEyes.ANGRY -> {
                val slant = if (eyes == VisorEyes.ANGRY) 9f else 6f
                scope.drawRoundRect(accent, Offset(leftX - 8f, eyeY - 6f), Size(16f, 14f), CornerRadius(6f, 6f))
                scope.drawRoundRect(accent, Offset(rightX - 8f, eyeY - 6f), Size(16f, 14f), CornerRadius(6f, 6f))
                // Slanted visor brow mask creating fierce angry eyes
                scope.drawLine(VISOR_DARK, Offset(leftX - 11f, eyeY - 10f), Offset(leftX + 10f, eyeY - 10f + slant), 8f, StrokeCap.Round)
                scope.drawLine(VISOR_DARK, Offset(rightX + 11f, eyeY - 10f), Offset(rightX - 10f, eyeY - 10f + slant), 8f, StrokeCap.Round)
            }
            eyes == VisorEyes.SAD -> {
                scope.drawRoundRect(accent, Offset(leftX - 7f, eyeY - 4f), Size(14f, 13f), CornerRadius(6f, 6f))
                scope.drawRoundRect(accent, Offset(rightX - 7f, eyeY - 4f), Size(14f, 13f), CornerRadius(6f, 6f))
                scope.drawLine(VISOR_DARK, Offset(leftX + 10f, eyeY - 8f), Offset(leftX - 10f, eyeY - 2f), 6f, StrokeCap.Round)
                scope.drawLine(VISOR_DARK, Offset(rightX - 10f, eyeY - 8f), Offset(rightX + 10f, eyeY - 2f), 6f, StrokeCap.Round)
            }
            else -> {
                val h = (17f * blink).coerceAtLeast(3f)
                // Soft glow halo
                scope.drawCircle(accent.copy(alpha = 0.25f), 13f, Offset(leftX, eyeY))
                scope.drawCircle(accent.copy(alpha = 0.25f), 13f, Offset(rightX, eyeY))
                scope.drawRoundRect(accent, Offset(leftX - 8f, eyeY - h / 2f), Size(16f, h), CornerRadius(7f, 7f))
                scope.drawRoundRect(accent, Offset(rightX - 8f, eyeY - h / 2f), Size(16f, h), CornerRadius(7f, 7f))
                if (h > 8f) {
                    scope.drawCircle(Color.White.copy(alpha = 0.85f), 2.5f, Offset(leftX - 2.5f, eyeY - 3.5f))
                    scope.drawCircle(Color.White.copy(alpha = 0.85f), 2.5f, Offset(rightX - 2.5f, eyeY - 3.5f))
                }
            }
        }

        // Visor Mouth
        val mouthY = 118f
        when (mouth) {
            VisorMouth.SMILE -> scope.drawArc(accent, 15f, 150f, false, Offset(cx - 13f, mouthY - 10f), Size(26f, 16f), style = Stroke(3.6f, cap = StrokeCap.Round))
            VisorMouth.OPEN -> {
                val h = 11f + 4f * mouthOpen
                scope.drawArc(accent, 0f, 180f, true, Offset(cx - 13f, mouthY - 7f), Size(26f, h))
            }
            VisorMouth.TALK -> {
                val h = (4f + 12f * mouthOpen)
                scope.drawRoundRect(accent, Offset(cx - 12f, mouthY - h / 2f), Size(24f, h), CornerRadius(6f, 6f))
            }
            VisorMouth.FLAT -> scope.drawLine(accent, Offset(cx - 9f, mouthY), Offset(cx + 9f, mouthY), 3.4f, StrokeCap.Round)
            VisorMouth.SAD -> scope.drawArc(accent, 200f, 140f, false, Offset(cx - 12f, mouthY - 2f), Size(24f, 14f), style = Stroke(3.4f, cap = StrokeCap.Round))
            VisorMouth.SMALL -> scope.drawCircle(accent, 3.8f, Offset(cx, mouthY))
            VisorMouth.MAD -> scope.drawLine(accent, Offset(cx - 11f, mouthY + 2f), Offset(cx + 11f, mouthY - 2f), 3.6f, StrokeCap.Round)
            VisorMouth.ANGRY -> {
                val zig = Path().apply {
                    moveTo(cx - 14f, mouthY + 2f)
                    lineTo(cx - 7f, mouthY - 4f)
                    lineTo(cx, mouthY + 3f)
                    lineTo(cx + 7f, mouthY - 4f)
                    lineTo(cx + 14f, mouthY + 2f)
                }
                scope.drawPath(zig, accent, style = Stroke(3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }

    private fun drawSoundWaves(accent: Color) {
        for (i in 0 until 2) {
            val phase = (time * 1.4f + i * 0.5f) % 1f
            val alpha = (1f - phase) * 0.7f
            val offset = 10f + phase * 22f
            scope.drawArc(accent.copy(alpha = alpha), 150f, 60f, false, Offset(44f - offset, 66f - offset / 2f), Size(32f, 58f + offset), style = Stroke(3f, cap = StrokeCap.Round))
            scope.drawArc(accent.copy(alpha = alpha), -30f, 60f, false, Offset(164f + offset, 66f - offset / 2f), Size(32f, 58f + offset), style = Stroke(3f, cap = StrokeCap.Round))
        }
    }

    private fun drawSparkles(accent: Color) {
        for (i in 0 until 6) {
            val angle = i * (PI.toFloat() / 3f) + time * 0.9f
            val dist = 94f + 8f * sin(time * 3.2f + i)
            val r = 4f + 3f * abs(sin(time * 4f + i))
            drawStar(cx + dist * cos(angle), 126f + dist * 0.85f * sin(angle), r, if (i % 2 == 0) GLOW_GOLD else accent)
        }
    }

    private fun drawThoughtBubble(accent: Color) {
        val pulse = 1f + 0.05f * sin(time * 3.2f)
        scope.drawCircle(accent.copy(alpha = 0.8f), 4f, Offset(178f, 62f))
        scope.drawCircle(accent.copy(alpha = 0.9f), 6f, Offset(188f, 48f))
        scope.drawCircle(HOODIE_TOP, 18f * pulse, Offset(208f, 28f))
        scope.drawCircle(accent, 18f * pulse, Offset(208f, 28f), style = Stroke(2.2f))
        scope.drawArc(Color.White, 210f, 210f, false, Offset(202f, 18f), Size(12f, 11f), style = Stroke(2.8f, cap = StrokeCap.Round))
        scope.drawCircle(Color.White, 2f, Offset(208f, 36f))
    }

    private fun drawSleepZzz(accent: Color) {
        for (i in 0 until 3) {
            val age = (time * 0.42f + i / 3f) % 1f
            val zx = 172f + age * 36f
            val zy = 58f - age * 46f
            val sz = 5f + age * 6f
            val alpha = sin(age * PI.toFloat()).coerceIn(0f, 1f)
            val p = Path().apply {
                moveTo(zx - sz, zy - sz)
                lineTo(zx + sz, zy - sz)
                lineTo(zx - sz, zy + sz)
                lineTo(zx + sz, zy + sz)
            }
            scope.drawPath(p, accent.copy(alpha = alpha), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    private fun drawSteamPuffs(intense: Boolean, accent: Color) {
        val count = if (intense) 4 else 2
        for (i in 0 until count) {
            val age = (time * (if (intense) 1.6f else 0.9f) + i / count.toFloat()) % 1f
            val side = if (i % 2 == 0) -1f else 1f
            val px = cx + side * (56f + age * 28f)
            val py = 66f - age * 36f
            scope.drawCircle(accent.copy(alpha = (1f - age) * 0.7f), 6f + age * 9f, Offset(px, py))
        }
    }

    private fun drawStar(x: Float, y: Float, r: Float, color: Color) {
        val p = Path().apply {
            moveTo(x, y - r)
            lineTo(x + r * 0.35f, y - r * 0.35f)
            lineTo(x + r, y)
            lineTo(x + r * 0.35f, y + r * 0.35f)
            lineTo(x, y + r)
            lineTo(x - r * 0.35f, y + r * 0.35f)
            lineTo(x - r, y)
            lineTo(x - r * 0.35f, y - r * 0.35f)
            close()
        }
        scope.drawPath(p, color)
    }
}

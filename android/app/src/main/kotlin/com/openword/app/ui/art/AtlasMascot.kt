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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val AMBER = Color(0xFFF59E0B)
private val AMBER2 = Color(0xFFFFB938)
private val AMBER3 = Color(0xFFD97F06)
private val CREAM = Color(0xFFFFF2D9)
private val NAVY = Color(0xFF17264D)
private val NAVY2 = Color(0xFF0F1A38)
private val NAVY3 = Color(0xFF22376B)
private val CYAN = Color(0xFF00E5FF)
private val GREEN = Color(0xFF10805F)
private val GREEN2 = Color(0xFF0B5F49)
private val GOLD = Color(0xFFD4AF37)
private val GOLD2 = Color(0xFFFFD766)
private val BROWN = Color(0xFF6B3F22)
private val BROWN2 = Color(0xFF4F2D17)
private val INK = Color(0xFF2A1609)
private val WHITE = Color.White

private const val WIDTH = 240f
private const val HEIGHT = 300f

private enum class Eyes { OPEN, HAPPY, CLOSED }
private enum class Mouth { SMILE, OPEN, FLAT, SAD, SMALL }
private enum class Paw { FIST, THUMB_UP, OPEN }

/** Joint angles in degrees. Arms turn away from the body, legs forward. */
private data class Rig(
    val leftArm: Float = 14f,
    val leftElbow: Float = 10f,
    val rightArm: Float = 14f,
    val rightElbow: Float = 10f,
    val leftLeg: Float = 0f,
    val leftKnee: Float = 0f,
    val rightLeg: Float = 0f,
    val headTilt: Float = 0f,
    val lookX: Float = 0f,
    val lookY: Float = 0f,
    val ears: Float = 0f,
    val brows: Float = 0f,
    val laugh: Float = 0f,
) {
    fun toArray() = floatArrayOf(
        leftArm, leftElbow, rightArm, rightElbow, leftLeg, leftKnee, rightLeg, headTilt, lookX, lookY, ears, brows, laugh,
    )
}

private fun rigOf(values: FloatArray) = Rig(
    values[0], values[1], values[2], values[3], values[4], values[5], values[6],
    values[7], values[8], values[9], values[10], values[11], values[12],
)

/** What Atlas is doing. Each mood has its own movement on top of the pose. */
enum class AtlasMood {
    IDLE, HELLO, WELCOME, CELEBRATE, THINK, LISTEN, CHEER, SAD, SLEEP, TALK;

    internal val rig: FloatArray
        get() = when (this) {
            IDLE -> Rig()
            HELLO -> Rig(36f, -104f, 118f, 44f, 2f, 0f, 2f, -4f, 1f, 0f, -3f, -4f, 0.7f)
            WELCOME -> Rig(66f, 22f, 66f, 22f, 2f, 0f, 2f, 0f, 0f, 0f, -3f, -5f, 0.8f)
            CELEBRATE -> Rig(98f, 34f, 98f, 34f, 34f, -46f, 8f, 5f, 0f, 0f, -6f, -6f, 1f)
            THINK -> Rig(8f, -92f, -8f, -140f, 0f, 0f, 0f, 7f, 3f, -4.5f, -4f, 8f)
            LISTEN -> Rig(headTilt = -5f, ears = -10f, brows = -3f)
            CHEER -> Rig(34f, 66f, 18f, -60f, 0f, 0f, 0f, -4f, 0f, 0f, -3f, -5f, 0.8f)
            SAD -> Rig(8f, -8f, 8f, -8f, 0f, 0f, 0f, 6f, 0f, 4f, -34f, 18f)
            SLEEP -> Rig(10f, -10f, 10f, -10f, 0f, 0f, 0f, 10f, 0f, 0f, -20f)
            TALK -> Rig(24f, -60f, 40f, 58f, 0f, 0f, 0f, -3f, 0f, 0f, -2f, -4f, 0.4f)
        }.toArray()
}

/** Atlas the Night Explorer, drawn and animated by code. He is decoration, so screen readers skip him. */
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
        blend.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
    }
    Canvas(
        modifier = modifier
            .height(height)
            .aspectRatio(WIDTH / HEIGHT)
            .clearAndSetSemantics {},
    ) {
        val amount = blend.value
        val rig = rigOf(FloatArray(from.size) { from[it] + (to[it] - from[it]) * amount })
        withTransform({ scale(size.width / WIDTH, size.height / HEIGHT, Offset.Zero) }) {
            AtlasPainter(this, seconds.floatValue).draw(mood, rig)
        }
    }
}

private class AtlasPainter(scope: DrawScope, private val time: Float) : VectorArt(scope, axis = 120f) {

    fun draw(mood: AtlasMood, pose: Rig) {
        var rig = pose
        var lift = 0f
        var squash = 1f + 0.012f * sin(time * 2.1f)
        var tailTurn = 6f * sin(time * 2.2f)
        when (mood) {
            AtlasMood.HELLO -> rig = rig.copy(rightElbow = rig.rightElbow + 20f * sin(time * 9f))
            AtlasMood.WELCOME -> {
                val wave = 8f * sin(time * 5f)
                rig = rig.copy(leftElbow = rig.leftElbow + wave, rightElbow = rig.rightElbow + wave)
            }
            AtlasMood.CELEBRATE -> {
                val jump = abs(sin(time * 4.6f))
                lift = 26f * jump
                squash = 1f + 0.05f * (jump - 0.4f)
                rig = rig.copy(
                    leftLeg = rig.leftLeg * jump,
                    leftKnee = rig.leftKnee * jump,
                    headTilt = 5f * sin(time * 4.6f),
                )
                tailTurn = 14f * sin(time * 9f)
            }
            AtlasMood.LISTEN -> {
                rig = rig.copy(headTilt = 6f * sin(time * 3.4f))
                lift = 3f * abs(sin(time * 3.4f))
            }
            AtlasMood.CHEER -> {
                lift = 5f * abs(sin(time * 4f))
                rig = rig.copy(leftArm = rig.leftArm + 5f * sin(time * 8f))
                tailTurn = 10f * sin(time * 7f)
            }
            AtlasMood.TALK -> rig = rig.copy(
                laugh = 0.15f + 0.6f * abs(sin(time * 7f) * cos(time * 2.3f)),
                rightElbow = rig.rightElbow + 12f * sin(time * 3f),
            )
            AtlasMood.SAD -> tailTurn = -14f + 2f * sin(time)
            AtlasMood.SLEEP -> squash = 1f + 0.025f * sin(time * 1.5f)
            AtlasMood.IDLE, AtlasMood.THINK -> Unit
        }
        val sinceBlink = time % 3.7f
        val blink = if (sinceBlink < 0.16f) abs(sinceBlink - 0.08f) / 0.08f else 1f

        oval(120f, 291f, 46f * (1 - lift / 70f), 6f * (1 - lift / 70f), Color(0x55000000))
        if (mood == AtlasMood.CELEBRATE) sparkles()
        move(0f, -lift) {
            group(120f, 290f, if (mood == AtlasMood.CELEBRATE) 4f else 0f, 2f - squash, squash) {
                figure(mood, rig, tailTurn, blink)
            }
        }
    }

    private fun figure(mood: AtlasMood, rig: Rig, tailTurn: Float, blink: Float) {
        val sway = 2f * sin(time * 2.1f)
        val leftPaw = when (mood) {
            AtlasMood.CHEER -> Paw.THUMB_UP
            AtlasMood.WELCOME -> Paw.OPEN
            else -> Paw.FIST
        }
        val rightPaw = when (mood) {
            AtlasMood.HELLO, AtlasMood.WELCOME, AtlasMood.TALK -> Paw.OPEN
            else -> Paw.FIST
        }
        val leftArm = {
            arm(rig.leftArm + sway, rig.leftElbow, leftPaw) {
                if (mood == AtlasMood.HELLO) compass()
                if (mood == AtlasMood.CELEBRATE) {
                    glow(90f, 230f, 28f, Color(0x88FFD766))
                    group(90f, 230f, 8f * sin(time * 5f), 1f, 1f) { star(90f, 230f, 16f, Color(0xFFFFC82E)) }
                }
            }
        }
        val rightArm = {
            arm(rig.rightArm + sway, rig.rightElbow, rightPaw) { if (mood == AtlasMood.CELEBRATE) flame() }
        }
        val isLeftInFront = mood == AtlasMood.HELLO || mood == AtlasMood.THINK || mood == AtlasMood.TALK
        val isThinking = mood == AtlasMood.THINK

        tail(tailTurn)
        pack()
        leg(rig.leftLeg, rig.leftKnee)
        mirrored { leg(rig.rightLeg, 0f) }
        if (!isLeftInFront) leftArm()
        if (!isThinking) mirrored(rightArm)
        torso()
        if (isLeftInFront) leftArm()
        group(120f, 150f, rig.headTilt, 1f, 1f) {
            head(mood, rig, blink)
            if (mood == AtlasMood.LISTEN) phones()
        }
        if (isThinking) {
            move(0f, -8f) { mirrored(rightArm) }
            move(-6f, 4f) { cloud() }
        }
        if (mood == AtlasMood.SLEEP) snore()
    }

    private fun head(mood: AtlasMood, rig: Rig, blink: Float) {
        val eyes = when (mood) {
            AtlasMood.CELEBRATE, AtlasMood.CHEER -> Eyes.HAPPY
            AtlasMood.LISTEN, AtlasMood.SLEEP -> Eyes.CLOSED
            else -> Eyes.OPEN
        }
        val mouth = when (mood) {
            AtlasMood.IDLE, AtlasMood.LISTEN -> Mouth.SMILE
            AtlasMood.THINK -> Mouth.FLAT
            AtlasMood.SAD -> Mouth.SAD
            AtlasMood.SLEEP -> Mouth.SMALL
            else -> Mouth.OPEN
        }
        ear(rig.ears + 2f * sin(time * 1.7f))
        mirrored { ear(rig.ears + 2f * sin(time * 1.7f + 0.6f)) }
        shade(
            "M120 42 C150 40 172 58 176 84 C184 96 194 104 198 112 C188 118 184 122 176 128 C162 146 138 155 120 155 " +
                "C102 155 78 146 64 128 C56 122 52 118 42 112 C46 104 56 96 64 84 C68 58 90 40 120 42 Z",
            AMBER2, AMBER, 42f, 130f,
        )
        fill(
            "M42 112 C58 110 70 112 78 120 C90 130 108 122 112 108 C115 100 125 100 128 108 C132 122 150 130 162 120 " +
                "C170 112 182 110 198 112 C188 118 184 122 176 128 C162 146 138 155 120 155 C102 155 78 146 64 128 " +
                "C56 122 52 118 42 112 Z",
            CREAM,
        )
        line("M70 134 C84 147 102 153 120 153 C138 153 156 147 170 134", Color(0xFFE8CFA3), 2f)
        fill("M106 44 C108 34 114 30 121 24 C120 32 125 32 132 28 C130 36 134 38 138 44 C128 48 114 48 106 44 Z", AMBER2)
        both { oval(76f, 122f, 8f, 4.6f, Color(0x66FF8A5C)) }
        brows(rig.brows)
        eyes(eyes.ordinal, blink, rig.lookX, rig.lookY)
        mouth(mouth.ordinal, rig.laugh)
        fill("M111 114 C113 109 127 109 129 114 C129 119 123 123 120 123 C117 123 111 119 111 114 Z", INK)
        oval(117f, 113f, 2.6f, 1.5f, Color(0x99FFFFFF))
    }

    private fun arm(shoulder: Float, elbow: Float, paw: Paw, held: () -> Unit) {
        group(90f, 164f, shoulder, 1f, 1f) {
            group(90f, 190f, elbow, 1f, 1f) {
                held()
                line("M90 190 L90 208", NAVY2, 19f)
                line("M90 190 L90 207", NAVY, 16.5f)
                line("M83 204 Q90 207 97 204", CYAN, 2.4f)
                when (paw) {
                    Paw.THUMB_UP -> {
                        oval(90f, 219f, 9.5f, 9f, BROWN)
                        line("M84 217 Q77 217 70 213", BROWN, 7f)
                        line("M85 216 L85 224 M90 217 L90 225 M95 216 L95 223", BROWN2, 1.3f)
                    }
                    Paw.OPEN -> {
                        oval(90f, 217f, 9.5f, 9f, BROWN)
                        line("M84 222 L80 231 M90 223 L90 234 M96 222 L100 231 M82 215 L75 217", BROWN, 6.4f)
                        oval(90f, 217f, 4.6f, 4f, Color(0xFF8A5636))
                    }
                    Paw.FIST -> {
                        oval(90f, 217f, 9f, 10f, BROWN)
                        line("M86 221 L86 226 M91 222 L91 227", BROWN2, 1.4f)
                    }
                }
            }
            line("M90 165 L90 190", NAVY2, 21f)
            line("M90 165 L90 189", NAVY, 18.5f)
            line("M82.5 171 Q80.5 181 83 190", CYAN, 1.8f)
        }
    }

    private fun sparkles() {
        for (i in 0 until 6) {
            val angle = i * 1.05f + time * 0.8f
            val distance = 102f + 6f * sin(time * 3f + i)
            star(
                x = 120f + distance * cos(angle),
                y = 130f + distance * 0.95f * sin(angle),
                r = 3f + 2f * abs(sin(time * 4f + i)),
                c = if (i % 2 == 0) GOLD2 else CYAN,
            )
        }
    }

    private fun snore() {
        for (i in 0 until 3) {
            val age = (time * 0.4f + i / 3f) % 1f
            move(170f + age * 34f, 56f - age * 50f) {
                group(0f, 0f, -8f, 0.5f + age * 0.6f, 0.5f + age * 0.6f) {
                    line("M-7 -7 L7 -7 L-7 7 L7 7", Color(0xFF5CD6FF).copy(alpha = sin(age * 3.14f).coerceIn(0f, 1f)), 3.2f)
                }
            }
        }
    }

    private fun leg(r: Float, k: Float) {
        group(106f, 226f, r, 1f, 1f) {
            group(106f, 250f, k, 1f, 1f) {
                line("M106 250 L106 268", NAVY2, 20f)
                line("M106 250 L106 267", NAVY, 17.5f)
                line("M98 268 Q106 272 114 268", CYAN, 2.2f)
                fill("M96 272 C94 284 92 290 100 290 L113 290 C119 290 117 280 115 272 Z", BROWN)
                line("M101 284 L101 289 M107 284 L107 289", BROWN2, 1.3f)
            }
            line("M106 226 L106 250", NAVY2, 22f)
            line("M106 227 L106 249", NAVY, 19.5f)
            line("M98.5 236 Q97 246 100 254", CYAN, 1.7f)
        }
    }

    private fun star(x: Float, y: Float, r: Float, c: Color) {
        move(x, y) {
            group(0f, 0f, 0f, r / 10f, r / 10f) {
                fill("M0 -11 L3 -3.6 L11 -3.4 L4.8 1.6 L7 9.5 L0 5 L-7 9.5 L-4.8 1.6 L-11 -3.4 L-3 -3.6 Z", c)
            }
        }
    }

    private fun crest(x: Float, y: Float, r: Float) {
        move(x, y) {
            group(0f, 0f, 0f, r / 10f, r / 10f) {
                glow(0f, 0f, 17f, Color(0x55FFD766))
                fill("M0 -10 L2.4 -2.4 L10 0 L2.4 2.4 L0 10 L-2.4 2.4 L-10 0 L-2.4 -2.4 Z", GOLD2)
                group(0f, 0f, 45f, 0.62f, 0.62f) {
                    fill("M0 -10 L2.4 -2.4 L10 0 L2.4 2.4 L0 10 L-2.4 2.4 L-10 0 L-2.4 -2.4 Z", GOLD)
                }
                oval(0f, 0f, 1.8f, 1.8f, WHITE)
            }
        }
    }

    private fun compass() {
        glow(90f, 226f, 24f, Color(0x66FFD766))
        oval(90f, 226f, 15f, 15f, GOLD)
        oval(90f, 226f, 11.5f, 11.5f, Color(0xFFFFF7E0))
        oval(90f, 209.5f, 3.4f, 3.4f, GOLD)
        group(90f, 226f, time * 40f, 1f, 1f) {
            fill("M90 217 L93 226 L87 226 Z", Color(0xFFE5484D))
            fill("M90 235 L93 226 L87 226 Z", Color(0xFF4DA3FF))
        }
        oval(90f, 226f, 1.6f, 1.6f, INK)
    }

    private fun flame() {
        val f = 1f + 0.08f * sin(time * 11f)
        glow(90f, 232f, 26f, Color(0x77FF8A1F))
        group(90f, 242f, 3f * sin(time * 7f), 1f, f) {
            fill("M90 210 C100 222 106 228 104 237 C102 246 78 246 76 237 C75 230 82 228 83 220 C87 222 89 217 90 210 Z", Color(0xFFFF7A1A))
            fill("M91 223 C97 230 99 234 97 239 C95 244 84 244 83 239 C82 234 88 232 91 223 Z", Color(0xFFFFD23F))
        }
    }

    private fun tail(w: Float) {
        group(138f, 222f, w, 1f, 1f) {
            shade("M134 226 C150 248 176 252 194 240 C216 226 222 198 206 176 C205 190 198 196 186 198 C164 202 146 206 134 214 Z", AMBER2, AMBER3, 176f, 250f)
            fill("M206 176 C222 198 216 226 194 240 C196 230 192 226 199 217 C190 216 193 206 200 202 C198 198 205 190 206 176 Z", CREAM)
            line("M150 226 C166 236 180 236 192 226", Color(0x88D97F06), 2.4f)
        }
    }

    private fun pack() {
        shade("M74 160 C66 166 64 206 70 214 L100 214 L100 156 Z", Color(0xFF14936C), GREEN2, 156f, 214f)
        shade("M166 160 C174 166 176 206 170 214 L140 214 L140 156 Z", Color(0xFF14936C), GREEN2, 156f, 214f)
    }

    private fun torso() {
        shade("M88 156 C80 170 79 200 84 226 C96 236 144 236 156 226 C161 200 160 170 152 156 C140 150 100 150 88 156 Z", NAVY3, NAVY2, 150f, 234f)
        line("M120 156 L120 226", CYAN, 2.2f)
        line("M92 178 Q98 190 94 206", CYAN, 1.6f)
        line("M148 178 Q142 190 146 206", CYAN, 1.6f)
        fill("M83 214 C100 221 140 221 157 214 L156 224 C140 231 100 231 84 224 Z", Color(0xFF3B4A78))
        fill("M112 217 L128 217 L128 229 L112 229 Z", Color(0xFF8D9BC4))
        fill("M115.5 220 L124.5 220 L124.5 226 L115.5 226 Z", Color(0xFF4B5A88))
        fill("M92 154 C88 172 88 190 90 210 L98 211 C96 190 97 170 101 153 Z", GREEN)
        fill("M148 154 C152 172 152 190 150 210 L142 211 C144 190 143 170 139 153 Z", GREEN)
        crest(133f, 178f, 8f)
        fill("M98 152 C108 162 132 162 142 152 L142 158 C132 168 108 168 98 158 Z", NAVY2)
        line("M100 157 C110 166 130 166 140 157", CYAN, 1.6f)
    }

    private fun ear(r: Float) {
        group(82f, 72f, r, 1f, 1f) {
            shade("M64 92 C46 66 32 34 34 10 C35 2 42 1 48 6 C72 20 94 42 102 60 Z", AMBER3, AMBER, 4f, 70f)
            shade("M70 80 C54 58 43 36 42 18 C42 13 46 13 50 16 C68 28 84 44 92 60 Z", CREAM, Color(0xFFE9B98A), 14f, 80f)
            line("M58 34 L68 48 M54 44 L66 60", Color(0x66FFFFFF), 2.2f)
        }
    }

    private fun eyes(kind: Int, blink: Float, lx: Float, ly: Float) {
        both { side ->
            if (kind == 1) {
                line("M82 108 Q93 94 104 108", INK, 4.6f)
                return@both
            }
            if (kind == 2 || blink < 0.15f) {
                line("M83 106 Q93 113 103 106", INK, 4.2f)
                return@both
            }
            group(93f, 106f, 0f, 1f, blink) {
                oval(93f, 106f, 12.6f, 14.6f, INK)
                oval(93f, 107f, 10.6f, 12.6f, Color(0xFF4A2712))
                move(lx * side, ly) {
                    oval(93f, 106f, 7f, 8.8f, Color(0xFF170A03))
                }
                oval(93f, 114f, 6.4f, 3.6f, Color(0x99A4622C))
                oval(93f - 3.6f * side, 100.5f, 4.2f, 4.8f, WHITE)
                oval(97.5f, 112f, 1.9f, 2.2f, Color(0xCCFFFFFF))
            }
        }
    }

    private fun brows(b: Float) {
        both {
            group(95f, 86f, b, 1f, 1f) {
                fill("M86 86 C88 81 100 79 104 83 C104 87 92 90 88 89 C86 89 85 88 86 86 Z", CREAM)
            }
        }
    }

    private fun mouth(k: Int, o: Float) {
        if (k == 1) {
            val h = 9f + 7f * o
            group(120f, 130f, 0f, 1f, h / 16f) {
                fill("M105 129 Q120 134 135 129 Q133 148 120 148 Q107 148 105 129 Z", Color(0xFF7A1F1A))
                fill("M111 141 Q120 135 129 141 Q126 148 120 148 Q114 148 111 141 Z", Color(0xFFFF7B7B))
            }
            line("M103 128 Q120 136 137 128", INK, 2.4f)
        } else if (k == 2) {
            line("M113 133 Q120 132 127 133", INK, 2.6f)
        } else if (k == 3) {
            line("M111 137 Q120 129 129 137", INK, 2.6f)
        } else if (k == 4) {
            oval(120f, 135f, 4.6f, 5.6f, Color(0xFF7A1F1A))
        } else line("M107 129 Q113.5 137 120 130 Q126.5 137 133 129", INK, 2.7f)
    }

    private fun phones() {
        line("M56 92 C54 24 186 24 184 92", Color(0xFF1B2C5C), 8f)
        line("M56 88 C56 28 184 28 184 88", CYAN, 2f)
        both {
            fill("M48 86 C48 80 62 80 62 86 L62 116 C62 122 48 122 48 116 Z", Color(0xFF1B2C5C))
            line("M50 90 L50 112", CYAN, 2.6f)
        }
    }

    private fun cloud() {
        val k = 1f + 0.03f * sin(time * 3f)
        oval(182f, 58f, 3.5f, 3.5f, Color(0xFF5CD6FF))
        oval(190f, 46f, 5f, 5f, Color(0xFF5CD6FF))
        group(212f, 26f, 0f, k, k) {
            glow(212f, 26f, 34f, Color(0x4400E5FF))
            fill("M194 36 C184 34 186 20 196 20 C198 8 216 6 220 14 C232 10 240 24 232 31 C232 42 216 44 211 38 C206 44 194 42 194 36 Z", Color(0xFF123A63))
            line("M194 36 C184 34 186 20 196 20 C198 8 216 6 220 14 C232 10 240 24 232 31 C232 42 216 44 211 38 C206 44 194 42 194 36 Z", Color(0xFF5CD6FF), 2.2f)
            line("M207 21 C207 14 219 14 218 22 C217 26 212 25 212 30", WHITE, 3f)
            oval(212f, 35f, 1.9f, 1.9f, WHITE)
        }
    }
}

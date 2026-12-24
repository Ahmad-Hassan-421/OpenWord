package com.openword.app.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.cos
import kotlin.math.sin

private val SKINS = longArrayOf(
    0xFF5B2F27, 0xFF7A4636, 0xFF8E4A22, 0xFF99533F, 0xFF99602F,
    0xFFA9694A, 0xFFBB7240, 0xFFCB7A5E, 0xFFE08E70, 0xFFE8A067,
    0xFFF2A07C, 0xFFFBB49A, 0xFFFBC5B4, 0xFFFDCB9F, 0xFFFCE1D3,
).map(::Color)

private val HAIR_COLORS = longArrayOf(
    0xFF1D1A22, 0xFF3B2A26, 0xFF5C3A24, 0xFF8A5226, 0xFFB5732E,
    0xFFE0A94A, 0xFFF2D27C, 0xFFC9472E, 0xFF8D8F9C, 0xFFE9ECF2,
    0xFF2C6BE0, 0xFF8B5CF6, 0xFFEC5AA0, 0xFF17B890, 0xFF00C2DE,
).map(::Color)

private val CLOTHES_COLORS = longArrayOf(
    0xFF1CC5DC, 0xFF2F6FED, 0xFF8B5CF6, 0xFFEC5AA0, 0xFFF44D3A,
    0xFFFF8A34, 0xFFFBB03B, 0xFF22C55E, 0xFF0F8F74, 0xFF22305E,
    0xFF4B5568, 0xFFF1F5F9, 0xFF8A5A3B, 0xFF111827, 0xFFB8E04A,
).map(::Color)

private val BACKGROUNDS = longArrayOf(
    0xFF1C2340, 0xFF2F6FED, 0xFF1CC5DC, 0xFF8B5CF6, 0xFFEC5AA0,
    0xFFF44D3A, 0xFFFF8A34, 0xFFFBB03B, 0xFF22C55E, 0xFF0F8F74,
    0xFFCBD5E1, 0xFFF8E9D2, 0xFF0B132B, 0xFF5CD6FF, 0xFFC4B5FD,
).map(::Color)

/** The twelve choices of an avatar, in the order in which the code of a saved avatar lists them. */
enum class AvatarPart(val label: String, val options: Int, val palette: List<Color>? = null) {
    SKIN("Skin tone", 15, SKINS),
    BODY("Body", 4),
    EYES("Eyes", 10),
    MOUTH("Mouth", 8),
    HAIR("Hair", 15),
    HAIR_COLOR("Hair color", 15, HAIR_COLORS),
    GLASSES("Glasses", 7),
    FACIAL_HAIR("Facial hair", 6),
    HAT("Hat", 10),
    CLOTHES("Clothes", 10),
    CLOTHES_COLOR("Clothes color", 15, CLOTHES_COLORS),
    BACKGROUND("Background", 15, BACKGROUNDS),
}

/** An avatar that the learner put together. The server stores its [code]. */
data class AvatarLook(private val choices: List<Int>) {
    operator fun get(part: AvatarPart): Int = choices[part.ordinal]

    fun with(part: AvatarPart, option: Int) =
        AvatarLook(choices.mapIndexed { index, old -> if (index == part.ordinal) option else old })

    val code: String get() = choices.joinToString("-")

    companion object {
        val DEFAULT = AvatarLook(listOf(9, 0, 0, 0, 1, 1, 0, 0, 0, 5, 1, 2))

        fun random() = AvatarLook(AvatarPart.entries.map { (0 until it.options).random() })

        /** Null when [code] is not one of ours. A choice from a newer app falls back to the first option. */
        fun parse(code: String): AvatarLook? {
            val numbers = code.split('-').map { it.toIntOrNull() ?: return null }
            if (numbers.size != AvatarPart.entries.size) return null
            return AvatarLook(AvatarPart.entries.map { part -> numbers[part.ordinal].takeIf { it in 0 until part.options } ?: 0 })
        }
    }
}

@Composable
fun AvatarPicture(look: AvatarLook, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1f).clipToBounds()) {
        withTransform({ scale(size.width / 200f, size.height / 200f, Offset.Zero) }) { AvatarPainter(this).draw(look) }
    }
}

private val WHITE = Color.White
private val AMBER = Color(0xFFF59E0B)
private val AMBER3 = Color(0xFFD97F06)
private val CREAM = Color(0xFFFFF2D9)
private val NAVY2 = Color(0xFF0F1A38)
private val CYAN = Color(0xFF00E5FF)
private val GOLD = Color(0xFFD4AF37)
private val GOLD2 = Color(0xFFFFD766)
private val BODY_WIDTH = floatArrayOf(0f, -8f, 8f, 4f)
private const val HEAD = "M60 76 C60 46 78 34 100 34 C122 34 140 46 140 76 L140 98 C140 124 122 140 100 140 C78 140 60 124 60 98 Z"

/** Hairstyles with a highlight, hats that hide the top of the hair, and long hair that shows below a hat. */
private val SHINY = setOf(1, 2, 3, 4, 5, 9, 10, 14)
private val COVERING_HATS = setOf(1, 2, 3, 6, 7, 9)
private val LONG_HAIR = setOf(2, 3, 5, 9, 13, 14)

private class AvatarPainter(scope: DrawScope) : VectorArt(scope, axis = 100f) {

    fun draw(look: AvatarLook) {
        val skin = SKINS[look[AvatarPart.SKIN]]
        val hairColor = HAIR_COLORS[look[AvatarPart.HAIR_COLOR]]
        val clothesColor = CLOTHES_COLORS[look[AvatarPart.CLOTHES_COLOR]]
        val background = BACKGROUNDS[look[AvatarPart.BACKGROUND]]
        val hair = look[AvatarPart.HAIR]
        val hat = look[AvatarPart.HAT]
        val isHairCovered = hat in COVERING_HATS

        background(background)
        if (!(isHairCovered && hair == 4)) backHair(hair, hairColor)
        clothes(look[AvatarPart.CLOTHES], clothesColor, look[AvatarPart.BODY], skin)
        both {
            oval(58f, 92f, 9f, 11f, skin)
            oval(58f, 92f, 4.6f, 6.4f, dark(skin, 0.16f))
        }
        fill(HEAD, skin)
        clip(HEAD) { oval(100f, 150f, 34f, 18f, dark(skin, 0.08f)) }
        both { oval(71f, 106f, 7f, 4.4f, Color(0x2EF0436A)) }
        facialHair(look[AvatarPart.FACIAL_HAIR], hairColor)
        brows(dark(hairColor, 0.1f))
        face(look[AvatarPart.EYES], skin)
        fill("M95 99 Q100 95 105 99 Q106 106 100 107 Q94 106 95 99 Z", dark(skin, 0.2f))
        mouth(look[AvatarPart.MOUTH])
        if (!isHairCovered) {
            frontHair(hair, hairColor)
        } else if (hair in LONG_HAIR) {
            both { fill("M57 62 L64 62 L62 96 C58 92 55 80 57 62 Z", hairColor) }
        }
        glasses(look[AvatarPart.GLASSES])
        hat(hat, if (clothesColor == background) lite(clothesColor, 0.2f) else clothesColor)
    }

    private fun dark(color: Color, amount: Float) = color.darker(amount)

    private fun lite(color: Color, amount: Float) = color.lighter(amount)

    private fun background(color: Color) {
        scope.drawRect(color)
        oval(100f, 110f, 84f, 84f, lite(color, 0.12f))
        oval(150f, 38f, 10f, 10f, lite(color, 0.2f))
        oval(34f, 54f, 6f, 6f, lite(color, 0.2f))
        oval(172f, 96f, 4f, 4f, lite(color, 0.2f))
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
                fill("M0 -10 L2.4 -2.4 L10 0 L2.4 2.4 L0 10 L-2.4 2.4 L-10 0 L-2.4 -2.4 Z", GOLD2)
                oval(0f, 0f, 1.8f, 1.8f, WHITE)
            }
        }
    }

    private fun backHair(k: Int, c: Color) {
        val d = dark(c, 0.22f)
        if (k == 2 || k == 14) fill("M48 78 C44 40 74 20 100 20 C126 20 156 40 152 78 L156 142 C150 158 132 158 128 146 L72 146 C68 158 50 158 44 142 Z", d)
        if (k == 3) fill("M52 78 C50 44 76 24 100 24 C124 24 150 44 148 78 L150 116 C148 128 134 130 130 122 L70 122 C66 130 52 128 50 116 Z", d)
        if (k == 4) {
            oval(100f, 18f, 18f, 16f, d)
        }
        if (k == 5) {
            both {
                oval(42f, 84f, 17f, 24f, d)
            }
        }
        if (k == 6) {
            oval(100f, 34f, 34f, 34f, d)
            oval(66f, 42f, 28f, 28f, d)
            oval(134f, 42f, 28f, 28f, d)
            oval(50f, 70f, 26f, 26f, d)
            oval(150f, 70f, 26f, 26f, d)
            oval(48f, 98f, 20f, 20f, d)
            oval(152f, 98f, 20f, 20f, d)
        }
        if (k == 9) fill("M128 40 C166 34 172 70 160 104 C156 116 146 112 148 100 C152 78 146 64 130 62 Z", d)
        if (k == 13) both {
            for (i in 0 until 5) {
                oval(50f - i * 1.2f, 88f + i * 14f, 9f, 8.5f, if (i % 2 == 1) d else c)
            }
        }
    }

    private fun frontHair(k: Int, c: Color) {
        val h = lite(c, 0.14f)
        if (k == 1) fill("M58 80 C54 44 78 26 102 26 C128 26 146 46 142 80 C138 66 134 60 128 56 C112 62 84 62 72 56 C64 62 62 70 58 80 Z", c)
        if (k == 2 || k == 9 || k == 13) fill("M56 88 C50 46 74 24 102 24 C130 24 150 46 144 88 C140 68 128 56 112 48 C98 62 72 64 56 88 Z", c)
        if (k == 3) fill("M56 92 C50 46 74 24 100 24 C126 24 150 46 144 92 L140 66 C120 70 80 70 60 66 Z", c)
        if (k == 4 || k == 5) fill("M57 82 C52 46 76 25 100 25 C124 25 148 46 143 82 C136 58 120 52 100 52 C80 52 64 58 57 82 Z", c)
        if (k == 6) {
            oval(76f, 40f, 17f, 17f, c)
            oval(100f, 34f, 18f, 18f, c)
            oval(124f, 40f, 17f, 17f, c)
            oval(62f, 56f, 13f, 13f, c)
            oval(138f, 56f, 13f, 13f, c)
        }
        if (k == 7) fill("M58 78 C48 58 56 44 64 42 C62 30 78 24 84 28 C92 16 108 18 112 26 C124 18 138 28 136 40 C148 46 150 62 142 78 C138 62 130 58 124 62 C118 52 108 56 104 60 C96 52 86 54 82 62 C72 56 62 62 58 78 Z", c)
        if (k == 8) fill("M92 40 C88 20 92 6 104 2 C102 10 116 6 122 14 C116 18 118 34 110 44 Z M76 48 C72 26 84 14 92 12 C88 24 100 30 100 44 Z M114 46 C112 32 124 24 134 26 C126 32 132 44 124 52 Z", c)
        if (k == 10) fill("M58 74 C54 44 78 28 100 28 C122 28 146 44 142 74 C140 60 132 50 120 48 L80 48 C68 50 60 60 58 74 Z", c)
        if (k == 11) {
            fill("M56 80 C48 40 82 16 118 24 C146 30 150 58 142 80 C140 66 134 60 126 58 C104 66 82 58 74 48 C70 60 60 64 56 80 Z", c)
            line("M80 34 C96 28 112 30 124 38", h, 3f)
        }
        if (k == 12) {
            both {
                for (i in 0 until 4) {
                    oval(62f + i * 4f - (i % 2) * 2f, 66f - i * 9f, 9.5f, 9f, if (i % 2 == 1) h else c)
                }
            }
            oval(100f, 34f, 14f, 10f, c)
        }
        if (k == 14) fill("M54 96 C48 46 74 24 100 24 C126 24 152 46 146 96 C142 82 140 74 138 68 L128 72 L122 62 L112 72 L102 62 L92 72 L82 62 L74 72 L62 68 C60 76 58 84 54 96 Z", c)
        if (k in SHINY) line("M78 40 C88 33 104 32 114 35", h, 3.4f)
    }

    private fun face(k: Int, s: Color) {
        val ink = Color(0xFF2A1A17)
        both {
            if (k == 0) {
                oval(82f, 88f, 10f, 12f, WHITE)
                oval(84f, 90f, 5.4f, 7f, ink)
                oval(82.4f, 86.6f, 2f, 2.2f, WHITE)
            }
            if (k == 1) {
                line("M73 91 Q82 80 91 91", ink, 4.4f)
            }
            if (k == 2) {
                oval(82f, 88f, 6f, 8f, ink)
                oval(80f, 85f, 2f, 2.3f, WHITE)
            }
            if (k == 3) {
                oval(82f, 88f, 10.5f, 12.5f, WHITE)
                oval(84f, 89f, 7.4f, 9f, Color(0xFF2C8BD6))
                oval(84f, 89f, 3.8f, 5f, ink)
                oval(81f, 85f, 2.4f, 2.6f, WHITE)
            }
            if (k == 4) {
                oval(82f, 88f, 10f, 12f, WHITE)
                oval(84f, 92f, 5.4f, 6.4f, ink)
                fill("M71 90 C70 74 94 74 93 90 C86 84 78 84 71 90 Z", s)
            }
            if (k == 5) {
                oval(82f, 88f, 10f, 12f, WHITE)
                oval(84f, 90f, 5.4f, 7f, ink)
                line("M73 82 L68 77 M77 77 L74 71 M84 75 L84 69", ink, 2.6f)
            }
            if (k == 6) {
                star(82f, 88f, 11f, Color(0xFFFFC82E))
            }
            if (k == 7) {
                fill("M82 99 C68 90 70 78 77 78 C80 78 82 81 82 83 C82 81 84 78 87 78 C94 78 96 90 82 99 Z", Color(0xFFF0436A))
            }
            if (k == 8) {
                line("M74 88 L90 88", ink, 4.4f)
            }
            if (k == 9) {
                oval(82f, 88f, 10f, 12f, WHITE)
                oval(84f, 90f, 5.4f, 7f, Color(0xFF17905F))
                oval(84f, 90f, 2.4f, 3.6f, ink)
                oval(81.6f, 86f, 2f, 2f, WHITE)
            }
        }
    }

    private fun brows(c: Color) {
        both {
            line("M73 71 Q82 66 91 70", c, 3.6f)
        }
    }

    private fun mouth(k: Int) {
        val ink = Color(0xFF4A1712)
        if (k == 0) line("M86 116 Q100 128 114 116", ink, 3.8f)
        if (k == 1) {
            fill("M84 113 Q100 118 116 113 Q114 132 100 132 Q86 132 84 113 Z", ink)
            fill("M88 115 Q100 119 112 115 L111 119 Q100 122 89 119 Z", WHITE)
            fill("M91 126 Q100 121 109 126 Q105 132 100 132 Q95 132 91 126 Z", Color(0xFFFF7B7B))
        }
        if (k == 2) line("M90 120 L110 120", ink, 3.8f)
        if (k == 3) line("M90 118 Q104 126 113 113", ink, 3.8f)
        if (k == 4) {
            oval(100f, 120f, 6f, 7f, ink)
        }
        if (k == 5) {
            line("M86 115 Q100 125 114 115", ink, 3.8f)
            fill("M101 120.5 L112 117 C114 128 104 130 101 120.5 Z", Color(0xFFFF7B7B))
        }
        if (k == 6) {
            fill("M85 114 Q100 119 115 114 Q112 128 100 128 Q88 128 85 114 Z", WHITE)
            line("M85 114 Q100 119 115 114 Q112 128 100 128 Q88 128 85 114 Z M100 117 L100 128", ink, 2.4f)
        }
        if (k == 7) fill("M88 117 Q95 112 100 115 Q105 112 112 117 Q106 126 100 126 Q94 126 88 117 Z", Color(0xFFD6365B))
    }

    private fun facialHair(k: Int, c: Color) {
        if (k == 1) fill("M82 112 C88 104 96 104 100 108 C104 104 112 104 118 112 C110 114 104 113 100 111 C96 113 90 114 82 112 Z", c)
        if (k == 2) fill("M60 92 C62 104 72 108 82 108 C92 104 108 104 118 108 C128 108 138 104 140 92 L140 104 C140 132 120 148 100 148 C80 148 60 132 60 104 Z M84 114 C88 128 112 128 116 114 C106 110 94 110 84 114 Z", c)
        if (k == 3) fill("M90 128 C94 124 106 124 110 128 L108 142 C104 146 96 146 92 142 Z", c)
        if (k == 4) {
            fill("M100 108 C92 100 78 104 70 98 C72 112 90 116 100 110 C110 116 128 112 130 98 C122 104 108 100 100 108 Z", c)
        }
        if (k == 5) {
            val soft = c.copy(alpha = 0.67f)
            for (i in 0 until 22) {
                val a = 0.35f + i * 0.115f
                oval(100f + 33f * cos(a), 104f + 30f * sin(a), 1.3f, 1.3f, soft)
            }
            for (i in 0 until 8) {
                oval(86f + i * 4f, 109f + (i % 2) * 2f, 1.2f, 1.2f, soft)
            }
        }
    }

    private fun glasses(k: Int) {
        if (k == 1) {
            line("M94 88 Q100 83 106 88 M68 86 L58 82 M132 86 L142 82", Color(0xFF22262F), 3.6f)
            both {
                oval(81f, 89f, 14.5f, 14.5f, Color(0x2EFFFFFF))
                line("M81 74.5 A14.5 14.5 0 1 0 81.1 74.5", Color(0xFF22262F), 3.6f)
            }
        }
        if (k == 2) {
            line("M94 86 L106 86 M66 84 L58 81 M134 84 L142 81", Color(0xFFC2342B), 4f)
            both {
                fill("M66 78 L96 78 L94 100 L69 100 Z", Color(0x2EFFFFFF))
                line("M66 78 L96 78 L94 100 L69 100 Z", Color(0xFFC2342B), 4f)
            }
        }
        if (k == 3) {
            line("M94 82 L106 82 M66 82 L58 80 M134 82 L142 80", Color(0xFF14161C), 4.4f)
            both {
                fill("M64 78 L97 78 C98 98 90 104 80 104 C68 104 64 94 64 78 Z", Color(0xFF14161C))
                line("M71 84 L78 84", Color(0x77FFFFFF), 3f)
            }
        }
        if (k == 4) {
            fill("M56 76 C70 70 130 70 144 76 L142 100 C134 108 112 108 106 98 L94 98 C88 108 66 108 58 100 Z", Color(0xFF17306B))
            fill("M62 80 C74 75 126 75 138 80 L136 97 C128 102 114 102 109 92 L91 92 C86 102 72 102 64 97 Z", Color(0xAAFF9A5A))
            fill("M62 80 C74 75 126 75 138 80 L137 87 L63 87 Z", Color(0xAAFF6FA0))
        }
        if (k == 5) {
            line("M94 86 Q100 82 106 86 M65 84 L58 81 M135 84 L142 81", GOLD, 3f)
            both {
                fill("M81 76 L95 88 L81 102 L67 88 Z", Color(0x665CD6FF))
                line("M81 76 L95 88 L81 102 L67 88 Z", GOLD, 3f)
            }
        }
        if (k == 6) {
            both {
                star(81f, 89f, 19f, Color(0xFFEC5AA0))
            }
            both {
                star(81f, 89f, 12f, Color(0xFF3A1430))
            }
            line("M94 86 L106 86", Color(0xFFEC5AA0), 4f)
        }
    }

    private fun hat(k: Int, c: Color) {
        val d = dark(c, 0.24f)
        val l = lite(c, 0.25f)
        if (k == 1) {
            oval(100f, 12f, 11f, 11f, l)
            fill("M52 62 C50 26 76 14 100 14 C124 14 150 26 148 62 Z", c)
            fill("M46 56 C60 46 140 46 154 56 L154 70 C140 62 60 62 46 70 Z", d)
            star(100f, 34f, 10f, l)
        }
        if (k == 2) {
            fill("M54 60 C54 26 78 16 100 16 C122 16 146 26 146 60 Z", c)
            fill("M54 58 C80 48 130 48 172 66 C166 74 150 70 140 66 C112 60 84 60 54 66 Z", d)
            oval(100f, 17f, 5f, 4f, d)
        }
        if (k == 3) {
            fill("M60 52 C62 20 80 16 100 20 C120 16 138 20 140 52 Z", c)
            fill("M60 44 L140 44 L141 54 L59 54 Z", d)
            fill("M28 60 C52 46 148 46 172 60 C150 72 50 72 28 60 Z", c)
        }
        if (k == 4) {
            fill("M62 50 L58 14 L78 32 L100 6 L122 32 L142 14 L138 50 Z", GOLD2)
            fill("M62 44 L138 44 L138 56 L62 56 Z", GOLD)
            oval(100f, 50f, 4.5f, 4.5f, Color(0xFFE5484D))
            oval(80f, 50f, 3.4f, 3.4f, Color(0xFF4DA3FF))
            oval(120f, 50f, 3.4f, 3.4f, Color(0xFF4DA3FF))
        }
        if (k == 5) {
            line("M56 80 C52 12 148 12 144 80", d, 9f)
            both {
                fill("M44 74 C44 66 62 66 62 74 L62 106 C62 114 44 114 44 106 Z", c)
                line("M48 80 L48 100", l, 3f)
            }
        }
        if (k == 6) {
            fill("M44 62 L100 -4 L156 62 C130 52 70 52 44 62 Z", c)
            fill("M40 60 C70 48 130 48 160 60 L160 70 C130 58 70 58 40 70 Z", d)
            star(84f, 38f, 6f, GOLD2)
            star(112f, 28f, 5f, GOLD2)
            star(116f, 48f, 4f, GOLD2)
        }
        if (k == 7) {
            fill("M100 14 L164 32 L100 52 L36 32 Z", c)
            fill("M66 42 L100 52 L134 42 L134 58 C116 66 84 66 66 58 Z", d)
            line("M100 32 L150 38 L150 58", GOLD2, 2.6f)
            oval(150f, 62f, 4f, 6f, GOLD2)
        }
        if (k == 8) {
            both {
                group(70f, 40f, -14f, 1f, 1f) {
                    fill("M58 46 C48 8 62 -6 72 2 C82 12 82 34 80 44 Z", AMBER)
                    fill("M64 40 C58 16 64 6 70 10 C76 18 76 32 75 40 Z", CREAM)
                }
            }
            line("M62 56 C74 36 126 36 138 56", AMBER3, 6f)
        }
        if (k == 9) {
            fill("M52 66 C48 24 78 12 100 12 C122 12 152 24 148 66 C120 56 80 56 52 66 Z", c)
            fill("M48 60 C78 50 122 50 152 60 L152 70 C122 60 78 60 48 70 Z", d)
            oval(100f, 34f, 15f, 15f, Color(0xFFFFF7CC))
            oval(100f, 34f, 10f, 10f, WHITE)
        }
    }

    private fun clothes(k: Int, c: Color, b: Int, skin: Color) {
        val d = dark(c, 0.2f)
        val l = lite(c, 0.22f)
        val w = BODY_WIDTH[b]
        fill("M84 126 L116 126 L118 156 L82 156 Z", dark(skin, 0.14f))
        group(100f, 200f, 0f, 1f + w / 70f, 1f) {
            if (k == 3) {
                fill("M34 210 C34 170 56 158 80 152 C84 166 116 166 120 152 C144 158 166 170 166 210 Z", skin)
            }
            val shirt = if (k == 3)"M64 158 L78 153 C82 172 118 172 122 153 L136 158 L142 210 L58 210 Z" else "M30 210 C30 170 54 156 80 150 C86 164 114 164 120 150 C146 156 170 170 170 210 Z"
            fill(shirt, c)
            if (k == 0) line("M80 150 C86 166 114 166 120 150", d, 4.5f)
            if (k == 1) {
                fill("M70 154 C62 142 74 134 84 138 C90 148 110 148 116 138 C126 134 138 142 130 154 C118 172 82 172 70 154 Z", d)
                line("M88 164 L86 182 M112 164 L114 182", l, 3.4f)
                fill("M74 200 C86 192 114 192 126 200 L128 210 L72 210 Z", d)
            }
            if (k == 2) {
                fill("M80 150 L100 176 L120 150 L128 154 L112 210 L88 210 L72 154 Z", WHITE)
                fill("M96 172 L104 172 L107 200 L100 208 L93 200 Z", Color(0xFFE5484D))
                line("M76 152 L94 182 L88 210 M124 152 L106 182 L112 210", d, 4f)
            }
            if (k == 3) line("M78 153 C82 172 118 172 122 153", d, 4f)
            if (k == 4) {
                for (i in 0 until 3) {
                    move(0f, i * 12f) {
                        line("M33 178 C70 168 130 168 167 178", l, 5f)
                    }
                }
                line("M80 150 C86 166 114 166 120 150", d, 4.5f)
            }
            if (k == 5) {
                fill("M76 146 C82 160 118 160 124 146 L126 158 C116 172 84 172 74 158 Z", NAVY2)
                line("M100 168 L100 210", CYAN, 2.6f)
                line("M74 158 C84 172 116 172 126 158", CYAN, 2f)
                line("M50 176 Q56 192 52 210 M150 176 Q144 192 148 210", CYAN, 2.2f)
                crest(124f, 184f, 9f)
            }
            if (k == 6) {
                fill("M62 156 L78 151 L84 180 L116 180 L122 151 L138 156 L138 210 L62 210 Z", d)
                fill("M84 180 L116 180 L116 196 L84 196 Z", l)
                oval(78f, 182f, 3.4f, 3.4f, GOLD2)
                oval(122f, 182f, 3.4f, 3.4f, GOLD2)
            }
            if (k == 7) {
                fill("M66 150 C70 130 130 130 134 150 C138 166 62 166 66 150 Z", l)
                line("M70 146 C84 156 116 156 130 146", d, 2.6f)
                fill("M112 158 L130 154 L136 192 L120 196 Z", l)
                line("M120 190 L122 198 M128 188 L130 196", d, 2.4f)
            }
            if (k == 8) {
                fill("M80 150 L100 168 L74 176 L66 155 Z", l)
                fill("M120 150 L100 168 L126 176 L134 155 Z", l)
                line("M100 170 L100 210", d, 2.6f)
                oval(106f, 182f, 2.2f, 2.2f, WHITE)
                oval(106f, 198f, 2.2f, 2.2f, WHITE)
            }
            if (k == 9)star(100f, 186f, 14f, GOLD2)
        }
    }
}

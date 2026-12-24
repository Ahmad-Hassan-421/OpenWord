package com.openword.app.ui.art

import androidx.annotation.DrawableRes
import com.openword.app.R

private val AVATAR_IMAGES = intArrayOf(
    R.drawable.avatar_01,
    R.drawable.avatar_02,
    R.drawable.avatar_03,
    R.drawable.avatar_04,
    R.drawable.avatar_05,
    R.drawable.avatar_06,
    R.drawable.avatar_07,
    R.drawable.avatar_08,
    R.drawable.avatar_09,
    R.drawable.avatar_10,
    R.drawable.avatar_11,
    R.drawable.avatar_12,
    R.drawable.avatar_13,
    R.drawable.avatar_14,
    R.drawable.avatar_15,
    R.drawable.avatar_16,
    R.drawable.avatar_17,
    R.drawable.avatar_18,
    R.drawable.avatar_19,
    R.drawable.avatar_20,
    R.drawable.avatar_21,
    R.drawable.avatar_22,
    R.drawable.avatar_23,
    R.drawable.avatar_24,
    R.drawable.avatar_25,
    R.drawable.avatar_26,
    R.drawable.avatar_27,
    R.drawable.avatar_28,
    R.drawable.avatar_29,
    R.drawable.avatar_30,
    R.drawable.avatar_31,
    R.drawable.avatar_32,
    R.drawable.avatar_33,
    R.drawable.avatar_34,
    R.drawable.avatar_35,
    R.drawable.avatar_36,
    R.drawable.avatar_37,
    R.drawable.avatar_38,
    R.drawable.avatar_39,
    R.drawable.avatar_40,
    R.drawable.avatar_41,
    R.drawable.avatar_42,
    R.drawable.avatar_43,
    R.drawable.avatar_44,
    R.drawable.avatar_45,
)

/** The picture of a collectable avatar. Ids start at 1. An id from a newer app shows the first one. */
@DrawableRes
fun avatarImage(id: Int): Int = AVATAR_IMAGES.getOrElse(id - 1) { AVATAR_IMAGES[0] }

/** What an avatar address stands for. The app draws both kinds itself, without loading anything. */
sealed interface BuiltInAvatar {
    data class Collected(val id: Int) : BuiltInAvatar
    data class Custom(val look: AvatarLook) : BuiltInAvatar

    companion object {
        private val COLLECTED = Regex("/avatars/(\\d{1,2})\\.webp$")
        private val CUSTOM = Regex("/avatars/custom/([\\d-]+)\\.webp$")

        /** Null for a photo that the learner uploaded. */
        fun of(url: String): BuiltInAvatar? {
            COLLECTED.find(url)?.let { return Collected(it.groupValues[1].toInt()) }
            return CUSTOM.find(url)?.let { AvatarLook.parse(it.groupValues[1]) }?.let(::Custom)
        }
    }
}

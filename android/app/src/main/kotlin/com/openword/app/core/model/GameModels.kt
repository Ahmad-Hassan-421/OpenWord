package com.openword.app.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Rarity(val label: String) {
    @SerialName("common") COMMON("Common"),
    @SerialName("uncommon") UNCOMMON("Uncommon"),
    @SerialName("rare") RARE("Rare"),
    @SerialName("epic") EPIC("Epic"),
    @SerialName("legendary") LEGENDARY("Legendary"),
}

@Serializable
data class PuzzleGainDto(
    val avatarId: Int,
    val name: String = "",
    val piecesBefore: Int = 0,
    val pieces: Int = 0,
    val isComplete: Boolean = false,
)

@Serializable
data class AvatarCardDto(
    val id: Int,
    val name: String = "",
    val rarity: Rarity = Rarity.COMMON,
    val unlock: String = "puzzle",
)

@Serializable
data class AchievementCardDto(
    val code: String,
    val title: String,
    val description: String = "",
    val rarity: Rarity = Rarity.COMMON,
)

@Serializable
data class GiftDto(
    val id: String,
    val title: String = "Gift",
    val reason: String = "",
)

/** What a finished lesson brought besides XP. */
@Serializable
data class LessonRewardsDto(
    val puzzle: PuzzleGainDto? = null,
    val newAvatars: List<AvatarCardDto> = emptyList(),
    val achievements: List<AchievementCardDto> = emptyList(),
    val gifts: List<GiftDto> = emptyList(),
)

@Serializable
data class OpenedGiftDto(
    val kind: String = "xp",
    val amount: Int = 0,
    val puzzle: PuzzleGainDto? = null,
    val newAvatars: List<AvatarCardDto> = emptyList(),
    val achievements: List<AchievementCardDto> = emptyList(),
)

@Serializable
data class AvatarProgressDto(
    val id: Int,
    val name: String = "",
    val rarity: Rarity = Rarity.COMMON,
    val unlock: String = "puzzle",
    val goal: Int? = null,
    val pieces: Int = 0,
    val isUnlocked: Boolean = false,
)

@Serializable
data class AvatarCollectionDto(
    val piecesPerAvatar: Int = 9,
    val currentPuzzleId: Int? = null,
    val avatars: List<AvatarProgressDto> = emptyList(),
)

@Serializable
data class SetAvatarRequestDto(val avatarId: Int? = null, val custom: String? = null)

@Serializable
data class AchievementDto(
    val code: String,
    val title: String,
    val description: String = "",
    val rarity: Rarity = Rarity.COMMON,
    val goal: Int = 1,
    val progress: Int = 0,
    val unlockedAt: String? = null,
    val ownedByPercent: Float = 0f,
) {
    val isUnlocked: Boolean get() = unlockedAt != null
}

@Serializable
data class LeagueInfoDto(
    val tier: Int,
    val name: String,
    val minXp: Int = 0,
    val giftAvatarId: Int? = null,
)

@Serializable
data class LeagueMemberDto(
    val rank: Int,
    val username: String,
    val displayName: String = "",
    val avatarUrl: String? = null,
    val xp: Int = 0,
    val streak: Int = 0,
    val languageCode: String? = null,
    val languageName: String? = null,
    val difficulty: String? = null,
    val chapterNumber: Int? = null,
    val isMe: Boolean = false,
)

@Serializable
data class LeagueResultDto(
    val outcome: String,
    val rank: Int = 0,
    val xp: Int = 0,
    val fromTier: Int = 0,
    val toTier: Int = 0,
    val fromName: String = "",
    val toName: String = "",
    val minXp: Int = 0,
    val giftAvatarId: Int? = null,
)

@Serializable
data class LeagueDto(
    val tier: Int = 0,
    val name: String = "Bronze",
    val bestTier: Int = 0,
    val leagues: List<LeagueInfoDto> = emptyList(),
    val groupSize: Int = 15,
    val promotedPlaces: Int = 4,
    val minXp: Int = 0,
    val isTopLeague: Boolean = false,
    val endsAt: String = "",
    val members: List<LeagueMemberDto> = emptyList(),
    val lastResult: LeagueResultDto? = null,
)

@Serializable
data class PlayerLanguageDto(
    val code: String,
    val name: String,
    val difficulty: String = "beginner",
    val chapterNumber: Int = 1,
    val xp: Int = 0,
)

@Serializable
data class PlayerDto(
    val username: String,
    val displayName: String = "",
    val avatarUrl: String? = null,
    val totalXp: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lessonsCompleted: Int = 0,
    val leagueTier: Int = 0,
    val leagueName: String = "Bronze",
    val bestLeagueTier: Int = 0,
    val joinedAt: String = "",
    val achievements: List<AchievementCardDto> = emptyList(),
    val languages: List<PlayerLanguageDto> = emptyList(),
    val avatarIds: List<Int> = emptyList(),
)

@Serializable
data class PostAttachmentDto(
    val kind: String,
    val value: String = "",
    val title: String = "",
    val subtitle: String = "",
    val rarity: Rarity? = null,
)

@Serializable
data class PostDto(
    val id: String,
    val body: String = "",
    val attachment: PostAttachmentDto? = null,
    val likeCount: Int = 0,
    val isLiked: Boolean = false,
    val isMine: Boolean = false,
    val createdAt: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarUrl: String? = null,
    val leagueTier: Int = 0,
    val leagueName: String = "",
    val streak: Int = 0,
)

@Serializable
data class PostsPageDto(val posts: List<PostDto> = emptyList(), val nextBefore: String? = null)

@Serializable
data class CreatePostRequestDto(
    val body: String,
    val attachmentKind: String? = null,
    val attachmentValue: String? = null,
)

@Serializable
data class CreatedPostDto(val post: PostDto, val achievements: List<AchievementCardDto> = emptyList())

@Serializable
data class LikeResultDto(val isLiked: Boolean = false, val likeCount: Int = 0)

@Serializable
data class ReportPostRequestDto(val reason: String)

@Serializable
data class LessonPackDto(val lessons: List<LessonDetailDto> = emptyList())

package com.openword.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openword.app.core.model.AchievementCardDto
import com.openword.app.core.model.AchievementDto
import com.openword.app.core.model.AuthResponseDto
import com.openword.app.core.model.AvatarCardDto
import com.openword.app.core.model.AvatarCollectionDto
import com.openword.app.core.model.CreatePostRequestDto
import com.openword.app.core.model.GiftDto
import com.openword.app.core.model.LeagueDto
import com.openword.app.core.model.OpenedGiftDto
import com.openword.app.core.model.PlayerDto
import com.openword.app.core.model.PostDto
import com.openword.app.core.model.ReportPostRequestDto
import com.openword.app.core.model.SetAvatarRequestDto
import com.openword.app.core.network.ApiClient
import com.openword.app.core.network.OpenWordApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GameUiState(
    val avatars: AvatarCollectionDto? = null,
    val achievements: List<AchievementDto>? = null,
    val gifts: List<GiftDto> = emptyList(),
    val league: LeagueDto? = null,
    val leagueError: String? = null,
    val posts: List<PostDto>? = null,
    val nextPostsBefore: String? = null,
    val isLoadingPosts: Boolean = false,
    val postsError: String? = null,
    val isPosting: Boolean = false,
    val isSavingAvatar: Boolean = false,
    val player: PlayerDto? = null,
    val openedGift: OpenedGiftDto? = null,
    val isOpeningGift: Boolean = false,
    /** Achievements and avatars that wait for their celebration. */
    val celebrations: List<Celebration> = emptyList(),
    /** The post being written. Null when the composer is closed. */
    val draft: PostDraft? = null,
    val message: String? = null,
    val error: String? = null,
)

/** Something the learner earned and can put into a post. */
data class Attachment(val kind: String, val value: String, val title: String)

data class PostDraft(val attachment: Attachment? = null)

sealed interface Celebration {
    data class Achievement(val card: AchievementCardDto) : Celebration
    data class Avatar(val card: AvatarCardDto) : Celebration
}

/** Avatars, gifts, achievements, leagues and the community. */
class GameViewModel(
    private val api: OpenWordApi,
    private val onAccountChanged: (AuthResponseDto) -> Unit,
    private val refreshAccount: () -> Unit,
) : ViewModel() {
    private val state = MutableStateFlow(GameUiState())
    val uiState = state.asStateFlow()

    private fun run(onError: (GameUiState, String) -> GameUiState = { it, text -> it.copy(error = text) }, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (stopped: CancellationException) {
                throw stopped
            } catch (problem: Exception) {
                val text = ApiClient.extractErrorMessage(problem)
                state.update { onError(it, text) }
            }
        }
    }

    /** Forgets everything of the learner who signed out. */
    fun reset() = state.update { GameUiState() }

    fun clearMessages() = state.update { it.copy(message = null, error = null) }

    fun loadCollection() {
        run { state.update { it.copy(avatars = api.getAvatars()) } }
        loadGifts()
    }

    fun loadGifts() = run({ it, _ -> it }) {
        val gifts = api.getGifts()
        state.update { it.copy(gifts = gifts) }
    }

    fun loadAchievements() = run {
        val achievements = api.getAchievements()
        state.update { it.copy(achievements = achievements) }
    }

    fun useAvatar(avatarId: Int? = null, custom: String? = null, onDone: () -> Unit = {}) {
        if (state.value.isSavingAvatar) return
        state.update { it.copy(isSavingAvatar = true) }
        run({ it, text -> it.copy(isSavingAvatar = false, error = text) }) {
            onAccountChanged(api.setAvatar(SetAvatarRequestDto(avatarId, custom)))
            state.update { it.copy(isSavingAvatar = false, message = "This is your new profile picture!") }
            onDone()
        }
    }

    fun openGift(gift: GiftDto) {
        if (state.value.isOpeningGift) return
        state.update { it.copy(isOpeningGift = true) }
        run({ it, text -> it.copy(isOpeningGift = false, error = text) }) {
            val opened = api.openGift(gift.id)
            state.update {
                it.copy(isOpeningGift = false, openedGift = opened, gifts = it.gifts.filterNot { other -> other.id == gift.id })
            }
            refreshAccount()
            loadCollection()
        }
    }

    fun closeGift() {
        val opened = state.value.openedGift ?: return
        state.update { it.copy(openedGift = null) }
        celebrate(opened.newAvatars, opened.achievements)
    }

    fun celebrate(avatars: List<AvatarCardDto>, achievements: List<AchievementCardDto>) {
        val added = avatars.map(Celebration::Avatar) + achievements.map(Celebration::Achievement)
        state.update { it.copy(celebrations = it.celebrations + added) }
    }

    fun nextCelebration() = state.update { it.copy(celebrations = it.celebrations.drop(1)) }

    fun loadLeague() = run({ it, text -> it.copy(leagueError = text) }) {
        val league = api.getLeague()
        state.update { it.copy(league = league, leagueError = null) }
    }

    fun closeLeagueResult() {
        state.update { it.copy(league = it.league?.copy(lastResult = null)) }
        run({ it, _ -> it }) { api.markLeagueResultSeen() }
        loadCollection()
    }

    fun openPlayer(username: String) = run {
        val player = api.getPlayer(username)
        state.update { it.copy(player = player) }
    }

    fun closePlayer() = state.update { it.copy(player = null) }

    fun loadPosts() {
        if (state.value.isLoadingPosts) return
        state.update { it.copy(isLoadingPosts = true, postsError = null) }
        run({ it, text -> it.copy(isLoadingPosts = false, postsError = text) }) {
            val page = api.getPosts()
            state.update { it.copy(isLoadingPosts = false, posts = page.posts, nextPostsBefore = page.nextBefore) }
        }
    }

    fun loadMorePosts() {
        val before = state.value.nextPostsBefore ?: return
        if (state.value.isLoadingPosts) return
        state.update { it.copy(isLoadingPosts = true) }
        run({ it, text -> it.copy(isLoadingPosts = false, error = text) }) {
            val page = api.getPosts(before)
            state.update {
                it.copy(
                    isLoadingPosts = false,
                    posts = (it.posts.orEmpty() + page.posts).distinctBy(PostDto::id),
                    nextPostsBefore = page.nextBefore,
                )
            }
        }
    }

    fun startPost(attachment: Attachment? = null) = state.update { it.copy(draft = PostDraft(attachment)) }

    fun closeDraft() = state.update { it.copy(draft = null) }

    fun createPost(body: String, attachment: Attachment?) {
        if (state.value.isPosting) return
        state.update { it.copy(isPosting = true) }
        run({ it, text -> it.copy(isPosting = false, error = text) }) {
            val created = api.createPost(CreatePostRequestDto(body.trim(), attachment?.kind, attachment?.value))
            state.update { it.copy(isPosting = false, draft = null, message = "Your post is live!", posts = listOf(created.post) + it.posts.orEmpty()) }
            celebrate(emptyList(), created.achievements)
        }
    }

    private fun changePost(id: String, change: (PostDto) -> PostDto) =
        state.update { it.copy(posts = it.posts?.map { post -> if (post.id == id) change(post) else post }) }

    /** Shows the like at once and takes it back when the server did not accept it. */
    fun toggleLike(post: PostDto) {
        val liked = !post.isLiked
        changePost(post.id) { it.copy(isLiked = liked, likeCount = (it.likeCount + if (liked) 1 else -1).coerceAtLeast(0)) }
        run({ it, text ->
            it.copy(
                error = text,
                posts = it.posts?.map { p -> if (p.id == post.id) p.copy(isLiked = post.isLiked, likeCount = post.likeCount) else p },
            )
        }) {
            val result = if (liked) api.likePost(post.id) else api.unlikePost(post.id)
            changePost(post.id) { it.copy(isLiked = result.isLiked, likeCount = result.likeCount) }
        }
    }

    fun deletePost(post: PostDto) = run {
        api.deletePost(post.id)
        state.update { it.copy(posts = it.posts?.filterNot { other -> other.id == post.id }, message = "Your post is deleted.") }
    }

    fun reportPost(post: PostDto, reason: String) = run {
        api.reportPost(post.id, ReportPostRequestDto(reason))
        state.update {
            it.copy(posts = it.posts?.filterNot { other -> other.id == post.id }, message = "Thanks. We hid this post and will check it.")
        }
    }

    fun blockLearner(username: String) = run {
        api.blockLearner(username)
        state.update {
            it.copy(
                posts = it.posts?.filterNot { other -> other.username == username },
                message = "You won't see posts from @$username any more.",
            )
        }
    }
}

package com.openword.app.ui.screen

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openword.app.core.audio.LocalSounds
import com.openword.app.core.audio.Sound
import com.openword.app.core.model.PostAttachmentDto
import com.openword.app.core.model.PostDto
import com.openword.app.core.model.Rarity
import com.openword.app.core.model.UserSummary
import com.openword.app.ui.art.AtlasMood
import com.openword.app.ui.art.avatarImage
import com.openword.app.ui.components.AchievementBadge
import com.openword.app.ui.components.AtlasMessage
import com.openword.app.ui.components.ChoiceChip
import com.openword.app.ui.components.IconTile
import com.openword.app.ui.components.LeagueBadge
import com.openword.app.ui.components.ListRowSkeleton
import com.openword.app.ui.components.OpenWordAvatar
import com.openword.app.ui.components.RarityChip
import com.openword.app.ui.components.SoftCard
import com.openword.app.ui.components.TactileButton
import com.openword.app.ui.components.appear
import com.openword.app.ui.components.bouncyClick
import com.openword.app.ui.components.color
import com.openword.app.ui.components.leagueColor
import com.openword.app.ui.theme.LocalOpenWordColors
import com.openword.app.ui.viewmodel.Attachment
import com.openword.app.ui.viewmodel.GameUiState
import com.openword.app.ui.viewmodel.PostDraft
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

private const val MAX_POST_LENGTH = 280

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    user: UserSummary,
    state: GameUiState,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onWrite: () -> Unit,
    onInvite: () -> Unit,
    onLike: (PostDto) -> Unit,
    onDelete: (PostDto) -> Unit,
    onReport: (PostDto, reason: String) -> Unit,
    onBlock: (username: String) -> Unit,
    onOpenPlayer: (String) -> Unit,
) {
    val colors = LocalOpenWordColors.current
    val list = rememberLazyListState()
    LaunchedEffect(Unit) { onRefresh() }
    val isNearEnd by remember {
        derivedStateOf { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= list.layoutInfo.totalItemsCount - 4 }
    }
    LaunchedEffect(isNearEnd, state.posts?.size) { if (isNearEnd) onLoadMore() }

    val posts = state.posts
    PullToRefreshBox(
        isRefreshing = state.isLoadingPosts && posts != null,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPrimary),
    ) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "write") {
                SoftCard(onClick = onWrite) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OpenWordAvatar(user.avatarUrl, contentDescription = "", size = 44.dp)
                        Text(
                            "Share something with all learners…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            item(key = "invite") {
                TactileButton("Invite a friend", onInvite, color = colors.bgInteractive, contentColor = colors.emerald)
            }
            when {
                posts == null && state.postsError != null -> item(key = "error") {
                    AtlasMessage(AtlasMood.SAD, "The posts didn't load", state.postsError, actionLabel = "Try again", onAction = onRefresh)
                }
                posts == null -> item(key = "loading") { ListRowSkeleton(count = 5) }
                posts.isEmpty() -> item(key = "empty") {
                    AtlasMessage(
                        mood = AtlasMood.HELLO,
                        title = "Be the first to post",
                        text = "Say hello, or show an achievement that you are proud of.",
                        actionLabel = "Write a post",
                        onAction = onWrite,
                    )
                }
                else -> items(posts, key = { it.id }) { post ->
                    PostCard(
                        post = post,
                        canDelete = post.isMine || user.isAdmin,
                        modifier = Modifier.animateItem(),
                        onLike = { onLike(post) },
                        onDelete = { onDelete(post) },
                        onReport = { onReport(post, it) },
                        onBlock = { onBlock(post.username) },
                        onOpenPlayer = { onOpenPlayer(post.username) },
                    )
                }
            }
        }
    }
}

private fun timeSince(createdAt: String): String {
    val age = runCatching { Duration.between(Instant.parse(createdAt), Instant.now()) }.getOrNull() ?: return ""
    return when {
        age.toMinutes() < 1 -> "just now"
        age.toHours() < 1 -> "${age.toMinutes()} min"
        age.toDays() < 1 -> "${age.toHours()} h"
        else -> "${age.toDays()} d"
    }
}

@Composable
private fun PostCard(
    post: PostDto,
    canDelete: Boolean,
    modifier: Modifier,
    onLike: () -> Unit,
    onDelete: () -> Unit,
    onReport: (String) -> Unit,
    onBlock: () -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    SoftCard(modifier.appear()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .bouncyClick(label = "Open profile", onClick = onOpenPlayer),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OpenWordAvatar(post.avatarUrl, "", 48.dp, borderWidth = 2.dp, borderColor = leagueColor(post.leagueTier))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            post.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        LeagueBadge(post.leagueTier, 20.dp)
                        if (post.streak > 0) {
                            Icon(Icons.Rounded.LocalFireDepartment, "Streak", tint = colors.amber, modifier = Modifier.size(16.dp))
                            Text("${post.streak}", style = MaterialTheme.typography.labelMedium, color = colors.amber)
                        }
                    }
                    Text(
                        "@${post.username} · ${timeSince(post.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            PostMenu(post, canDelete, onDelete, onReport, onBlock)
        }
        if (post.body.isNotBlank()) {
            Text(post.body, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
        }
        post.attachment?.let { AttachmentCard(it) }
        LikeButton(post, onLike)
    }
}

@Composable
private fun PostMenu(post: PostDto, canDelete: Boolean, onDelete: () -> Unit, onReport: (String) -> Unit, onBlock: () -> Unit) {
    val colors = LocalOpenWordColors.current
    var isOpen by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier
                .size(44.dp)
                .bouncyClick(label = "More") { isOpen = true },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = colors.textMuted) }
        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }, containerColor = colors.bgInteractive) {
            @Composable
            fun Entry(text: String, onClick: () -> Unit) = DropdownMenuItem(
                text = { Text(text, color = colors.textPrimary) },
                onClick = {
                    isOpen = false
                    onClick()
                },
            )
            if (canDelete) Entry("Delete this post", onDelete)
            if (!post.isMine) {
                Entry("Report: spam") { onReport("spam") }
                Entry("Report: insulting") { onReport("abuse") }
                Entry("Report: not suitable") { onReport("inappropriate") }
                Entry("Hide everything from @${post.username}", onBlock)
            }
        }
    }
}

@Composable
private fun LikeButton(post: PostDto, onLike: () -> Unit) {
    val colors = LocalOpenWordColors.current
    val sounds = LocalSounds.current
    val scope = rememberCoroutineScope()
    val beat = remember { Animatable(1f) }
    val tint by animateColorAsState(if (post.isLiked) colors.coral else colors.textSecondary, label = "like")
    Row(
        modifier = Modifier
            .bouncyClick(sound = null, label = if (post.isLiked) "Take back like" else "Like") {
                if (!post.isLiked) {
                    sounds?.play(Sound.LIKE)
                    scope.launch {
                        beat.snapTo(1.7f)
                        beat.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = 350f))
                    }
                }
                onLike()
            }
            .background(colors.bgInteractive, CircleShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            if (post.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = beat.value
                    scaleY = beat.value
                },
        )
        Text("${post.likeCount}", style = MaterialTheme.typography.titleMedium, color = tint, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AttachmentPicture(kind: String, value: String, rarity: Rarity, size: Dp) {
    val colors = LocalOpenWordColors.current
    when (kind) {
        "achievement" -> AchievementBadge(value, rarity, size)
        "league" -> LeagueBadge(value.toIntOrNull() ?: 0, size)
        "avatar" -> Image(
            painterResource(avatarImage(value.toIntOrNull() ?: 1)),
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size / 4))
                .border(2.dp, rarity.color, RoundedCornerShape(size / 4)),
        )
        else -> IconTile(Icons.Rounded.LocalFireDepartment, colors.amber, size)
    }
}

@Composable
private fun AttachmentCard(attachment: PostAttachmentDto) {
    val colors = LocalOpenWordColors.current
    val rarity = attachment.rarity ?: Rarity.COMMON
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rarity.color.copy(alpha = 0.12f), shape)
            .border(1.5.dp, rarity.color.copy(alpha = 0.55f), shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AttachmentPicture(attachment.kind, attachment.value, rarity, 72.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                attachment.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(attachment.subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            if (attachment.kind == "achievement" || attachment.kind == "avatar") RarityChip(rarity)
        }
    }
}

/** Where a post is written. Anything the learner has earned can be added to it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostComposer(
    draft: PostDraft,
    user: UserSummary,
    state: GameUiState,
    onLoadEarned: () -> Unit,
    onPost: (String, Attachment?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalOpenWordColors.current
    var text by rememberSaveable { mutableStateOf("") }
    var attachment by remember(draft) { mutableStateOf(draft.attachment) }
    LaunchedEffect(Unit) { onLoadEarned() }
    val earned = remember(state.achievements, state.avatars, state.league, user) {
        buildList {
            state.league?.let { add(Attachment("league", "${it.tier}", "${it.name} League") to Rarity.RARE) }
            if (user.currentStreak > 0) {
                add(Attachment("streak", "${user.currentStreak}", "${user.currentStreak}-day streak") to Rarity.UNCOMMON)
            }
            state.achievements.orEmpty().filter { it.isUnlocked }.sortedByDescending { it.rarity }.forEach {
                add(Attachment("achievement", it.code, it.title) to it.rarity)
            }
            state.avatars?.avatars.orEmpty().filter { it.isUnlocked }.sortedByDescending { it.rarity }.forEach {
                add(Attachment("avatar", "${it.id}", it.name) to it.rarity)
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.bgElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("New post", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, fontWeight = FontWeight.ExtraBold)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(MAX_POST_LENGTH) },
                placeholder = { Text("What do you want to tell everyone?", color = colors.textMuted) },
                supportingText = { Text("${text.length}/$MAX_POST_LENGTH · Everyone who uses OpenWord can read this.", color = colors.textMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.bgInteractive,
                    unfocusedContainerColor = colors.bgInteractive,
                    focusedBorderColor = colors.emerald,
                    unfocusedBorderColor = colors.glassStroke,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    cursorColor = colors.emerald,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp),
            )
            Text("Show off", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, fontWeight = FontWeight.Bold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip("Nothing", attachment == null, colors.emerald) { attachment = null }
                val chosen = attachment
                if (chosen != null && earned.none { it.first == chosen }) ChoiceChip(chosen.title, true, colors.emerald) {}
                earned.forEach { (item, rarity) ->
                    ChoiceChip(item.title, item == attachment, rarity.color) { attachment = item }
                }
            }
            attachment?.let { chosen ->
                val rarity = earned.find { it.first == chosen }?.second ?: Rarity.COMMON
                Box(Modifier.align(Alignment.CenterHorizontally)) { AttachmentPicture(chosen.kind, chosen.value, rarity, 110.dp) }
            }
            state.error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.coral) }
            TactileButton(
                text = "Post",
                onClick = { onPost(text, attachment) },
                enabled = text.isNotBlank() || attachment != null,
                isLoading = state.isPosting,
                color = colors.emerald,
            )
        }
    }
}

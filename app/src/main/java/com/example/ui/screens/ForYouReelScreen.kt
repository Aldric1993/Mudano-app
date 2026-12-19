package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.DramaCatalog
import com.example.data.model.AudioTrack
import com.example.data.model.DramaEpisode
import com.example.data.model.DramaSeries
import com.example.data.model.EarningsRules
import com.example.data.model.SubtitleLanguage
import android.net.Uri
import android.widget.VideoView
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.MeloUiState
import com.example.ui.components.AudioSubtitleSheet
import com.example.ui.components.CommentsSheet
import com.example.ui.components.EpisodePickerSheet
import com.example.ui.theme.AmberGold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ForYouReelScreen(
    uiState: MeloUiState,
    onActiveEpisodeChanged: (String) -> Unit,
    onSaveProgress: (DramaEpisode, Float) -> Unit,
    onWatchTick: (Int, Boolean) -> Unit,
    onToggleSaveSeries: (DramaSeries) -> Unit,
    onToggleLike: (DramaEpisode) -> Unit,
    onDoubleTapLike: (DramaEpisode) -> Unit,
    onToggleOffline: (DramaEpisode) -> Unit,
    onPostComment: (String, String) -> Unit,
    onDeleteComment: (Long) -> Unit,
    onSubtitleChange: (SubtitleLanguage) -> Unit,
    onAudioChange: (AudioTrack) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onShareEpisode: (DramaSeries, DramaEpisode) -> Unit,
    onOpenSeriesDetail: (DramaSeries) -> Unit,
    onOpenRewards: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val episodes = remember(uiState.isReelSeriesOnly, uiState.activeReelEpisodeId, uiState.allEpisodes.size) {
        uiState.reelFeedEpisodes()
    }
    val initialPage = remember(episodes, uiState.activeReelEpisodeId) {
        episodes.indexOfFirst { it.id == uiState.activeReelEpisodeId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { episodes.size })
    val scope = rememberCoroutineScope()

    var showCommentsFor by remember { mutableStateOf<DramaEpisode?>(null) }
    var showEpisodesFor by remember { mutableStateOf<DramaSeries?>(null) }
    var showAudioSheet by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage, episodes) {
        episodes.getOrNull(pagerState.currentPage)?.let { ep ->
            onActiveEpisodeChanged(ep.id)
        }
    }

    // Coin ring accumulator shared smoothly across swipes while watching!
    var coinCycleSeconds by remember { mutableIntStateOf(0) }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val episode = episodes[page]
            val series = uiState.allSeries.firstOrNull { it.id == episode.seriesId } ?: return@VerticalPager
            val isCurrentPage = pagerState.currentPage == page
            val epState = uiState.episodeStates[episode.id]
            val isLiked = epState?.isLiked == true
            val isOffline = epState?.isOfflineSaved == true
            val isSaved = uiState.seriesStates[series.id]?.isSaved == true
            val commentCount = uiState.commentsByEpisode[episode.id]?.size ?: 0

            ReelEpisodeStage(
                series = series,
                episode = episode,
                isActive = isCurrentPage,
                subtitleLanguage = uiState.preferences.subtitleLanguage,
                showCaptions = uiState.preferences.showCaptions,
                playbackSpeed = uiState.preferences.playbackSpeed,
                autoPlayNext = uiState.preferences.autoPlayNext,
                isLiked = isLiked,
                isSaved = isSaved,
                isOffline = isOffline,
                commentCount = commentCount,
                coinRingProgress = coinCycleSeconds.toFloat() / EarningsRules.WATCH_CYCLE_SECONDS.toFloat(),
                onSaveProgress = { prog -> onSaveProgress(episode, prog) },
                onSecondWatched = {
                    coinCycleSeconds += 1
                    val completed = coinCycleSeconds >= EarningsRules.WATCH_CYCLE_SECONDS
                    if (completed) coinCycleSeconds = 0
                    onWatchTick(1, completed)
                },
                onEpisodeEnded = {
                    if (uiState.preferences.autoPlayNext && page < episodes.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(page + 1) }
                    }
                },
                onToggleLike = { onToggleLike(episode) },
                onDoubleTapLike = { onDoubleTapLike(episode) },
                onToggleSave = { onToggleSaveSeries(series) },
                onToggleOffline = { onToggleOffline(episode) },
                onOpenComments = { showCommentsFor = episode },
                onOpenEpisodes = { showEpisodesFor = series },
                onOpenAudioSheet = { showAudioSheet = true },
                onShare = { onShareEpisode(series, episode) },
                onOpenSeriesDetail = { onOpenSeriesDetail(series) },
                onOpenRewards = onOpenRewards,
            )
        }
    }

    showCommentsFor?.let { ep ->
        CommentsSheet(
            episode = ep,
            comments = uiState.commentsByEpisode[ep.id].orEmpty(),
            onDismiss = { showCommentsFor = null },
            onPostComment = { text -> onPostComment(ep.id, text) },
            onDeleteComment = onDeleteComment,
        )
    }

    showEpisodesFor?.let { series ->
        EpisodePickerSheet(
            series = series,
            activeEpisodeId = uiState.activeReelEpisodeId,
            episodeStates = uiState.episodeStates,
            onDismiss = { showEpisodesFor = null },
            onSelectEpisode = { chosen ->
                val targetIndex = episodes.indexOfFirst { it.id == chosen.id }
                if (targetIndex >= 0) {
                    scope.launch { pagerState.animateScrollToPage(targetIndex) }
                }
            },
        )
    }

    if (showAudioSheet) {
        AudioSubtitleSheet(
            subtitleLanguage = uiState.preferences.subtitleLanguage,
            audioTrack = uiState.preferences.audioTrack,
            playbackSpeed = uiState.preferences.playbackSpeed,
            onSubtitleChange = onSubtitleChange,
            onAudioChange = onAudioChange,
            onSpeedChange = onSpeedChange,
            onDismiss = { showAudioSheet = false },
        )
    }
}

@Composable
private fun ReelEpisodeStage(
    series: DramaSeries,
    episode: DramaEpisode,
    isActive: Boolean,
    subtitleLanguage: SubtitleLanguage,
    showCaptions: Boolean,
    playbackSpeed: Float,
    autoPlayNext: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isOffline: Boolean,
    commentCount: Int,
    coinRingProgress: Float,
    onSaveProgress: (Float) -> Unit,
    onSecondWatched: () -> Unit,
    onEpisodeEnded: () -> Unit,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleOffline: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenEpisodes: () -> Unit,
    onOpenAudioSheet: () -> Unit,
    onShare: () -> Unit,
    onOpenSeriesDetail: () -> Unit,
    onOpenRewards: () -> Unit,
) {
    var isPlaying by remember(episode.id) { mutableStateOf(true) }
    var progress by remember(episode.id) { mutableFloatStateOf(0f) }
    var showHeartBurst by remember { mutableStateOf(false) }

    val motion = rememberInfiniteTransition(label = "kenBurns")
    val zoom by motion.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "zoom",
    )

    // Playback clock + watch-to-earn coin tick
    LaunchedEffect(isActive, isPlaying, playbackSpeed) {
        if (!isActive || !isPlaying) return@LaunchedEffect
        var elapsedMs = 0L
        while (isActive && isPlaying) {
            delay(250L)
            val deltaFraction = (0.25f * playbackSpeed) / episode.durationSec.toFloat()
            progress = (progress + deltaFraction).coerceIn(0f, 1f)
            elapsedMs += 250L
            if (elapsedMs >= 1000L) {
                elapsedMs = 0L
                onSecondWatched()
                onSaveProgress(progress)
            }
            if (progress >= 1f) {
                onSaveProgress(1f)
                if (autoPlayNext) {
                    onEpisodeEnded()
                } else {
                    isPlaying = false
                }
                break
            }
        }
    }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650L)
            showHeartBurst = false
        }
    }

    val activeCaption = remember(episode, progress, subtitleLanguage) {
        if (subtitleLanguage == SubtitleLanguage.OFF) null
        else episode.captions.lastOrNull { progress >= it.startFraction }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(episode.id) {
                detectTapGestures(
                    onTap = { isPlaying = !isPlaying },
                    onDoubleTap = {
                        onDoubleTapLike()
                        showHeartBurst = true
                    },
                )
            },
    ) {
        // Real HTTPS MP4 playback for partner/studio uploaded dramas (falls back to poster on error)
        var videoFailed by remember(episode.id, episode.videoUrl) { mutableStateOf(false) }
        if (episode.videoUrl.startsWith("https://") && !videoFailed && isActive) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.parse(episode.videoUrl))
                        setOnPreparedListener { mp ->
                            mp.isLooping = !autoPlayNext
                            if (isPlaying) start()
                        }
                        setOnCompletionListener { onEpisodeEnded() }
                        setOnErrorListener { _, _, _ ->
                            videoFailed = true
                            true
                        }
                    }
                },
                update = { vv ->
                    if (isPlaying) {
                        if (!vv.isPlaying) runCatching { vv.start() }
                    } else {
                        if (vv.isPlaying) runCatching { vv.pause() }
                    }
                },
                onRelease = { vv ->
                    runCatching { vv.stopPlayback() }
                },
            )
        } else {
            // Atmospheric poster backdrop with subtle Ken-Burns motion
            Image(
                painter = painterResource(id = series.posterResId),
                contentDescription = "${series.title} episode visual",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = if (isPlaying && isActive) zoom else 1.03f
                        scaleY = if (isPlaying && isActive) zoom else 1.03f
                    },
            )
        }

        // Moody tint overlay for cinematic contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.55f),
                        0.30f to Color(episode.tintHex).copy(alpha = 0.22f),
                        0.68f to Color.Black.copy(alpha = 0.28f),
                        1.0f to Color.Black.copy(alpha = 0.92f),
                    ),
                ),
        )

        // Top overlay strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.52f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            ) {
                Text(
                    text = "Storyboard Reel · ${series.audioBadge}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            // Floating Audio / Subtitle quick pill
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenAudioSheet)
                    .testTag("reel_sub_pill"),
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.58f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Subtitles,
                        contentDescription = "Subtitles",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${subtitleLanguage.code} · ${playbackSpeed}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
        }

        // Melolo-style floating watch-to-earn coin ring on top-left
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 58.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenRewards)
                .testTag("reel_coin_ring"),
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.62f),
        ) {
            Box(
                modifier = Modifier.size(56.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.22f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = AmberGold,
                        startAngle = -90f,
                        sweepAngle = 360f * coinRingProgress.coerceIn(0.03f, 1f),
                        useCenter = false,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.MonetizationOn,
                        contentDescription = "Watch-to-earn coins",
                        tint = AmberGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "+${EarningsRules.WATCH_CYCLE_COINS}",
                        color = AmberGold,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Center pause indicator
        AnimatedVisibility(
            visible = !isPlaying,
            enter = fadeIn() + scaleIn(spring()),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }
        }

        // Double-tap heart burst
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn(spring()) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(104.dp),
            )
        }

        // Bottom info, live subtitles & right action rail
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, bottom = 18.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showCaptions && activeCaption != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = activeCaption.speaker,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = activeCaption.textFor(subtitleLanguage),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.clickable(onClick = onOpenSeriesDetail),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = series.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Text(
                                text = "EP ${episode.episodeNumber}/${series.episodes.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = episode.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = AmberGold,
                    )
                    Text(
                        text = episode.hookLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(2.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.25f),
                )
            }

            // Right-side social action rail
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReelRailButton(
                    icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = formatCompact(episode.baseLikes + if (isLiked) 1 else 0),
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else Color.White,
                    onClick = onToggleLike,
                    testTag = "reel_like_${episode.id}",
                )
                ReelRailButton(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    label = "$commentCount",
                    tint = Color.White,
                    onClick = onOpenComments,
                    testTag = "reel_comment_${episode.id}",
                )
                ReelRailButton(
                    icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (isSaved) "Saved" else "List",
                    tint = if (isSaved) AmberGold else Color.White,
                    onClick = onToggleSave,
                    testTag = "reel_save_${episode.id}",
                )
                ReelRailButton(
                    icon = Icons.Rounded.ViewList,
                    label = "Eps",
                    tint = Color.White,
                    onClick = onOpenEpisodes,
                    testTag = "reel_episodes_${episode.id}",
                )
                ReelRailButton(
                    icon = if (isOffline) Icons.Rounded.DownloadDone else Icons.Outlined.DownloadForOffline,
                    label = if (isOffline) "Queued" else "Offline",
                    tint = if (isOffline) AmberGold else Color.White,
                    onClick = onToggleOffline,
                    testTag = "reel_offline_${episode.id}",
                )
                ReelRailButton(
                    icon = Icons.Rounded.Share,
                    label = "Share",
                    tint = Color.White,
                    onClick = onShare,
                    testTag = "reel_share_${episode.id}",
                )
            }
        }
    }
}

@Composable
private fun ReelRailButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
        )
    }
}

private fun formatCompact(num: Int): String = when {
    num >= 1000 -> String.format("%.1fK", num / 1000f)
    else -> "$num"
}

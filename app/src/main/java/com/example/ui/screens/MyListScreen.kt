package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DramaEpisode
import com.example.data.model.DramaSeries
import com.example.data.model.MyListFilter
import com.example.ui.MeloUiState
import com.example.ui.components.DramaPosterCard
import com.example.ui.theme.AmberGold

@Composable
fun MyListScreen(
    uiState: MeloUiState,
    onSelectFilter: (MyListFilter) -> Unit,
    onOpenSeries: (DramaSeries) -> Unit,
    onPlaySeries: (DramaSeries) -> Unit,
    onPlayEpisode: (DramaEpisode) -> Unit,
    onToggleSave: (DramaSeries) -> Unit,
    onToggleLike: (DramaEpisode) -> Unit,
    onToggleOffline: (DramaEpisode) -> Unit,
    onBrowseDramas: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "My List",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MyListFilter.entries.forEachIndexed { index, filter ->
                        SegmentedButton(
                            selected = uiState.myListFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            shape = SegmentedButtonDefaults.itemShape(index, MyListFilter.entries.size),
                        ) {
                            Text(filter.label, maxLines = 1)
                        }
                    }
                }
            }
        }

        when (uiState.myListFilter) {
            MyListFilter.SAVED -> {
                val saved = uiState.savedSeries()
                if (saved.isEmpty()) {
                    item {
                        LibraryEmptyState(
                            title = "No saved dramas yet",
                            subtitle = "Bookmark any short drama to keep it ready here.",
                            onBrowse = onBrowseDramas,
                        )
                    }
                } else {
                    items(saved.chunked(2)) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowItems.forEach { series ->
                                DramaPosterCard(
                                    series = series,
                                    isSaved = true,
                                    progress = uiState.seriesStates[series.id]?.lastProgress ?: 0f,
                                    onClick = { onOpenSeries(series) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            MyListFilter.HISTORY -> {
                val history = uiState.continueWatchingSeries()
                if (history.isEmpty()) {
                    item {
                        LibraryEmptyState(
                            title = "No watch history yet",
                            subtitle = "Start watching an episode in For You and it will appear here.",
                            onBrowse = onBrowseDramas,
                        )
                    }
                } else {
                    items(history, key = { "hist_${it.first.id}" }) { (series, state) ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onPlaySeries(series) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = series.posterResId),
                                    contentDescription = series.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 56.dp, height = 76.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(series.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "Last watched: Ep ${state.lastEpisodeNumber} · ${(state.lastProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    LinearProgressIndicator(
                                        progress = { state.lastProgress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(4.dp),
                                    )
                                }
                                IconButton(onClick = { onPlaySeries(series) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            MyListFilter.LIKED -> {
                val liked = uiState.likedEpisodes()
                if (liked.isEmpty()) {
                    item {
                        LibraryEmptyState(
                            title = "No liked episodes yet",
                            subtitle = "Double-tap or tap the heart icon while watching reels.",
                            onBrowse = onBrowseDramas,
                        )
                    }
                } else {
                    items(liked, key = { "liked_${it.second.id}" }) { (series, ep) ->
                        SavedEpisodeRow(
                            series = series,
                            episode = ep,
                            badgeText = "Liked",
                            onPlay = { onPlayEpisode(ep) },
                            onRemove = { onToggleLike(ep) },
                        )
                    }
                }
            }

            MyListFilter.OFFLINE -> {
                val offline = uiState.offlineEpisodes()
                if (offline.isEmpty()) {
                    item {
                        LibraryEmptyState(
                            title = "Offline queue is empty",
                            subtitle = "Tap Offline on any episode to bookmark it here.",
                            onBrowse = onBrowseDramas,
                        )
                    }
                } else {
                    items(offline, key = { "off_${it.second.id}" }) { (series, ep) ->
                        SavedEpisodeRow(
                            series = series,
                            episode = ep,
                            badgeText = "Offline Queue",
                            onPlay = { onPlayEpisode(ep) },
                            onRemove = { onToggleOffline(ep) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedEpisodeRow(
    series: DramaSeries,
    episode: DramaEpisode,
    badgeText: String,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(id = series.posterResId),
                contentDescription = series.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 52.dp, height = 70.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(series.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Ep ${episode.episodeNumber}: ${episode.title}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.DownloadDone, null, tint = AmberGold, modifier = Modifier.size(13.dp))
                    Text(badgeText, style = MaterialTheme.typography.labelSmall, color = AmberGold)
                }
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LibraryEmptyState(
    title: String,
    subtitle: String,
    onBrowse: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.BookmarkBorder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Button(onClick = onBrowse, shape = RoundedCornerShape(12.dp)) {
                Text(stringResource(R.string.action_browse_dramas))
            }
        }
    }
}

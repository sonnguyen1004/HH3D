package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.EpisodeItem
import com.example.data.model.EpisodeLabels
import com.example.data.model.EpisodeOrderHelper
import com.example.data.model.MovieCard
import com.example.data.model.MovieDetail
import com.example.data.model.UiState
import com.example.data.model.WatchHistoryEntity
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.HalimMovieCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.BgObsidian
import com.example.ui.theme.CrimsonHot
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSub
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MonoMetricStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MovieDetailScreen(
    detailState: UiState<MovieDetail>,
    isBookmarked: Boolean,
    historyItem: WatchHistoryEntity?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onChangeSource: () -> Unit,
    onToggleBookmark: (MovieDetail) -> Unit,
    onPlayEpisode: (MovieDetail, EpisodeItem, Int) -> Unit,
    onGenreClick: (String) -> Unit,
    onOpenRelated: (MovieCard) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgObsidian)
    ) {
        when (detailState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                    }
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = AmberPrimary)
                        Text(
                            "Đang phân tích thông tin phim...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is UiState.Error -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                        }
                        Text("Chi tiết phim", style = MaterialTheme.typography.titleLarge)
                    }
                    ErrorStateCard(
                        message = detailState.message,
                        hint = detailState.causeHint,
                        onRetry = onRetry,
                        onChangeSource = onChangeSource
                    )
                }
            }

            is UiState.Success -> {
                val movie = detailState.data
                var selectedServerIdx by remember(movie.slug) { mutableIntStateOf(0) }
                var selectedChunkIdx by remember(movie.slug, selectedServerIdx) { mutableIntStateOf(0) }
                var episodeSearch by remember { mutableStateOf("") }
                var synopsisExpanded by remember { mutableStateOf(false) }

                val currentServer = movie.servers.getOrNull(selectedServerIdx) ?: movie.servers.firstOrNull()
                val allEpisodes = remember(currentServer) {
                    EpisodeOrderHelper.newestFirst(currentServer?.episodes.orEmpty())
                }
                val resumeEpisode = remember(historyItem, allEpisodes) {
                    historyItem?.let { h ->
                        allEpisodes.firstOrNull { it.slug == h.episodeSlug }
                            ?: allEpisodes.firstOrNull { it.episodeNumber == h.episodeIndex && h.episodeIndex > 0 }
                    }
                }
                val primaryEpisode = resumeEpisode ?: allEpisodes.firstOrNull()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    // Backdrop Hero + Poster Overlay
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(290.dp)
                        ) {
                            AsyncImage(
                                model = movie.bannerUrl.ifBlank { movie.posterUrl },
                                contentDescription = movie.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to BgObsidian.copy(alpha = 0.35f),
                                            0.55f to BgObsidian.copy(alpha = 0.72f),
                                            1.0f to BgObsidian
                                        )
                                    )
                            )

                            // Top navigation bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = GlassSurface,
                                    border = BorderStroke(1.dp, GlassBorder)
                                ) {
                                    IconButton(
                                        onClick = onBack,
                                        modifier = Modifier.testTag("detail_back_button")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Quay lại",
                                            tint = Color.White
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = GlassSurface,
                                    border = BorderStroke(1.dp, GlassBorder)
                                ) {
                                    IconButton(
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "${movie.title}\n${movie.detailUrl}")
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ phim"))
                                        },
                                        modifier = Modifier.testTag("detail_share_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Share,
                                            contentDescription = "Chia sẻ phim",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            // Poster & main meta anchored at bottom
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(114.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                                ) {
                                    AsyncImage(
                                        model = movie.posterUrl,
                                        contentDescription = movie.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusBadge(
                                            text = movie.qualityBadge.ifBlank { "HD" },
                                            containerColor = CrimsonHot,
                                            contentColor = Color.White
                                        )
                                        StatusBadge(
                                            text = movie.audioType.ifBlank { "Vietsub" },
                                            containerColor = EmeraldContainer,
                                            contentColor = EmeraldSub
                                        )
                                    }
                                    Text(
                                        text = movie.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (movie.originalTitle.isNotBlank()) {
                                        Text(
                                            text = movie.originalTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (movie.rating.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.Star,
                                                    contentDescription = null,
                                                    tint = AmberPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(movie.rating, style = MonoMetricStyle, color = AmberPrimary)
                                            }
                                        }
                                        if (movie.year.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.CalendarToday,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    movie.year,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (movie.duration.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.Schedule,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    movie.duration.take(14),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Action Buttons
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    primaryEpisode?.let { onPlayEpisode(movie, it, selectedServerIdx) }
                                },
                                enabled = primaryEpisode != null,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.6f)
                                    .height(50.dp)
                                    .testTag("detail_watch_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (resumeEpisode != null) "Xem tiếp ${EpisodeLabels.display(resumeEpisode.label)}"
                                    else if (primaryEpisode != null) "Xem ${EpisodeLabels.display(primaryEpisode.label)}"
                                    else "Chưa có tập",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = { onToggleBookmark(movie) },
                                border = BorderStroke(
                                    1.dp,
                                    if (isBookmarked) AmberPrimary else GlassBorder
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("detail_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = null,
                                    tint = if (isBookmarked) AmberPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBookmarked) "Đã lưu" else "Theo dõi",
                                    color = if (isBookmarked) AmberPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Genres
                    if (movie.genres.isNotEmpty()) {
                        item {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                movie.genres.forEach { genre ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onGenreClick(genre.slug) },
                                        label = { Text(genre.name) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    }

                    // Synopsis
                    if (movie.synopsis.isNotBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .animateContentSize()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Nội dung phim",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AmberPrimary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = movie.synopsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = if (synopsisExpanded) Int.MAX_VALUE else 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (movie.synopsis.length > 180) {
                                        TextButton(
                                            onClick = { synopsisExpanded = !synopsisExpanded },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text(
                                                if (synopsisExpanded) "Thu gọn" else "Xem thêm",
                                                color = AmberPrimary
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }

                    // Server selector + episode grid
                    if (movie.servers.isNotEmpty()) {
                        item {
                            SectionHeader(title = "Chọn Server & Tập phim")
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                itemsIndexed(movie.servers) { idx, server ->
                                    val selected = idx == selectedServerIdx
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedServerIdx = idx
                                            selectedChunkIdx = 0
                                        },
                                        label = { Text("${server.serverName} (${server.episodes.size})") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberPrimary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("detail_server_$idx")
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        // Episode quick search + chunks (1-50, 51-100...)
                        if (allEpisodes.size > 20) {
                            item {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = episodeSearch,
                                        onValueChange = { episodeSearch = it },
                                        placeholder = { Text("Tìm nhanh số tập (vd: 120)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("detail_episode_search")
                                    )
                                    val chunks = allEpisodes.chunked(50)
                                    if (episodeSearch.isBlank() && chunks.size > 1) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            itemsIndexed(chunks) { idx, chunk ->
                                                val rangeLabel = "${chunk.first().label} - ${chunk.last().label}"
                                                FilterChip(
                                                    selected = idx == selectedChunkIdx,
                                                    onClick = { selectedChunkIdx = idx },
                                                    label = { Text(rangeLabel, maxLines = 1) }
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }

                        val displayedEpisodes = when {
                            episodeSearch.isNotBlank() -> allEpisodes.filter {
                                it.label.contains(episodeSearch.trim(), ignoreCase = true)
                            }
                            allEpisodes.size > 50 -> allEpisodes.chunked(50).getOrNull(selectedChunkIdx).orEmpty()
                            else -> allEpisodes
                        }

                        val epRows = displayedEpisodes.chunked(4)
                        items(epRows.size) { rowIdx ->
                            val row = epRows[rowIdx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { ep ->
                                    val isCurrent = historyItem?.episodeSlug == ep.slug
                                    Surface(
                                        onClick = { onPlayEpisode(movie, ep, selectedServerIdx) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isCurrent) AmberPrimary.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isCurrent) AmberPrimary else GlassBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("episode_btn_${ep.slug}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = ep.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isCurrent) AmberPrimary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                        }
                                    }
                                }
                                repeat(4 - row.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Related movies
                    if (movie.relatedMovies.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(22.dp))
                            SectionHeader(title = "Phim cùng thể loại")
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(movie.relatedMovies.distinctBy { it.slug }, key = { "rel_${it.slug}" }) { rel ->
                                    HalimMovieCard(
                                        movie = rel,
                                        onClick = { onOpenRelated(rel) },
                                        modifier = Modifier.width(138.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

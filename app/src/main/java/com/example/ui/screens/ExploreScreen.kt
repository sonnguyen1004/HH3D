package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.MovieCard
import com.example.data.model.RankPeriod
import com.example.data.model.UiState
import com.example.data.scraper.LoadMoreState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.HalimMovieCard
import com.example.ui.components.PosterSkeletonGrid
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.RankBronze
import com.example.ui.theme.RankGold
import com.example.ui.theme.RankSilver

@Composable
fun ExploreScreen(
    searchQuery: String,
    selectedStatusSlug: String,
    selectedGenreSlug: String?,
    recentSearches: List<String>,
    moviesState: UiState<List<MovieCard>>,
    loadMoreState: LoadMoreState,
    onLoadMore: () -> Unit,
    rankPeriod: RankPeriod,
    rankingsState: UiState<List<MovieCard>>,
    onSearchChange: (String) -> Unit,
    onSelectStatus: (String) -> Unit,
    onSelectGenre: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onClearRecentSearches: () -> Unit,
    onSelectRankPeriod: (RankPeriod) -> Unit,
    onRetryExplore: () -> Unit,
    onChangeSource: () -> Unit,
    onOpenMovie: (MovieCard) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Khám phá, 1 = Bảng xếp hạng

    Column(modifier = modifier.fillMaxSize()) {
        // Glass search header
        Surface(
            color = GlassSurface,
            border = BorderStroke(0.5.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        activeSubTab = 0
                        onSearchChange(it)
                    },
                    placeholder = { Text("Tìm tên phim", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = AmberPrimary) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.testTag("explore_clear_search")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Xóa từ khóa")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberPrimary,
                        unfocusedBorderColor = GlassBorder,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input")
                )

                // Sub-tabs: Khám phá | Bảng xếp hạng
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Khám phá & Thể loại", "Bảng xếp hạng").forEachIndexed { idx, label ->
                        val selected = activeSubTab == idx
                        FilterChip(
                            selected = selected,
                            onClick = { activeSubTab = idx },
                            label = { Text(label, maxLines = 1) },
                            leadingIcon = if (idx == 1) {
                                {
                                    Icon(
                                        Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("explore_subtab_$idx")
                        )
                    }
                }
            }
        }

        if (activeSubTab == 0) {
            ExploreCatalogBody(
                searchQuery = searchQuery,
                selectedStatusSlug = selectedStatusSlug,
                selectedGenreSlug = selectedGenreSlug,
                recentSearches = recentSearches,
                moviesState = moviesState,
                loadMoreState = loadMoreState,
                onLoadMore = onLoadMore,
                onSearchChange = onSearchChange,
                onSelectStatus = onSelectStatus,
                onSelectGenre = onSelectGenre,
                onClearFilters = onClearFilters,
                onClearRecentSearches = onClearRecentSearches,
                onRetry = onRetryExplore,
                onChangeSource = onChangeSource,
                onOpenMovie = onOpenMovie
            )
        } else {
            RankingsBentoBody(
                rankPeriod = rankPeriod,
                rankingsState = rankingsState,
                onSelectPeriod = onSelectRankPeriod,
                onRetry = { onSelectRankPeriod(rankPeriod) },
                onChangeSource = onChangeSource,
                onOpenMovie = onOpenMovie
            )
        }
    }
}

@Composable
private fun ExploreCatalogBody(
    searchQuery: String,
    selectedStatusSlug: String,
    selectedGenreSlug: String?,
    recentSearches: List<String>,
    moviesState: UiState<List<MovieCard>>,
    loadMoreState: LoadMoreState,
    onLoadMore: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectStatus: (String) -> Unit,
    onSelectGenre: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onClearRecentSearches: () -> Unit,
    onRetry: () -> Unit,
    onChangeSource: () -> Unit,
    onOpenMovie: (MovieCard) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        LazyColumn(
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Recent search history chips
            if (recentSearches.isNotEmpty() && searchQuery.isBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tìm gần đây",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = onClearRecentSearches) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Xóa")
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(recentSearches) { keyword ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onSearchChange(keyword) },
                                    label = { Text(keyword, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            }

            // Status filter row
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(Hh3dCatalogDefaults.statusFilters) { status ->
                        val selected = selectedStatusSlug == status.slug && selectedGenreSlug == null
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectStatus(status.slug) },
                            label = { Text(status.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary.copy(alpha = 0.22f),
                                selectedLabelColor = AmberPrimary
                            ),
                            modifier = Modifier.testTag("filter_status_${status.slug}")
                        )
                    }
                }
            }

            // Genre filter row
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(Hh3dCatalogDefaults.defaultGenres) { genre ->
                        val selected = selectedGenreSlug == genre.slug
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectGenre(genre.slug) },
                            label = { Text(genre.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("filter_genre_${genre.slug}")
                        )
                    }
                }
            }

            when (moviesState) {
                is UiState.Loading -> {
                    item { PosterSkeletonGrid(columns = columns, rows = 3) }
                }

                is UiState.Error -> {
                    item {
                        ErrorStateCard(
                            message = moviesState.message,
                            hint = moviesState.causeHint,
                            onRetry = onRetry,
                            onChangeSource = onChangeSource
                        )
                    }
                }

                is UiState.Success -> {
                    val list = moviesState.data
                    if (list.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "Không tìm thấy phim phù hợp",
                                subtitle = "Thử nhập từ khóa khác hoặc xóa bớt bộ lọc đang chọn.",
                                actionLabel = "Xóa bộ lọc",
                                onActionClick = onClearFilters
                            )
                        }
                    } else {
                        val rows = list.chunked(columns)
                        items(rows.size) { rowIndex ->
                            val rowItems = rows[rowIndex]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowItems.forEach { movie ->
                                    HalimMovieCard(
                                        movie = movie,
                                        onClick = { onOpenMovie(movie) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(columns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            // Ask for more before the reader reaches the last row.
                            if (rowIndex >= rows.size - 3) {
                                LaunchedEffect(list.size, loadMoreState) {
                                    if (loadMoreState == LoadMoreState.IDLE) onLoadMore()
                                }
                            }
                        }
                        item(key = "load_more") { LoadMoreFooter(loadMoreState, list.size, onLoadMore) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadMoreFooter(state: LoadMoreState, count: Int, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        when (state) {
            LoadMoreState.FAILED -> TextButton(
                onClick = onRetry,
                modifier = Modifier.testTag("explore_load_more_retry")
            ) { Text("Không tải thêm được. Chạm để thử lại") }

            LoadMoreState.END -> Text(
                text = "Đã hiện hết $count phim",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            else -> CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = AmberPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun RankingsBentoBody(
    rankPeriod: RankPeriod,
    rankingsState: UiState<List<MovieCard>>,
    onSelectPeriod: (RankPeriod) -> Unit,
    onRetry: () -> Unit,
    onChangeSource: () -> Unit,
    onOpenMovie: (MovieCard) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RankPeriod.entries.forEach { period ->
                    val selected = period == rankPeriod
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPeriod(period) },
                        label = { Text(period.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberPrimary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("rank_period_${period.slug}")
                    )
                }
            }
        }

        when (rankingsState) {
            is UiState.Loading -> {
                item { PosterSkeletonGrid(columns = 2, rows = 3) }
            }

            is UiState.Error -> {
                item {
                    ErrorStateCard(
                        message = rankingsState.message,
                        hint = "Thử đổi tên miền nguồn hoặc tải lại.",
                        onRetry = onRetry,
                        onChangeSource = onChangeSource
                    )
                }
            }

            is UiState.Success -> {
                val items = rankingsState.data
                if (items.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "Chưa có dữ liệu bảng xếp hạng",
                            subtitle = "Nhấn thử lại để đồng bộ lượt xem mới nhất từ nguồn.",
                            actionLabel = "Tải lại",
                            onActionClick = onRetry
                        )
                    }
                } else {
                    // Bento Hero Card #1
                    val top1 = items.first()
                    item {
                        Surface(
                            onClick = { onOpenMovie(top1) },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.5.dp, RankGold.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .testTag("rank_hero_1")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = top1.posterUrl,
                                    contentDescription = top1.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))
                                            )
                                        )
                                )
                                StatusBadge(
                                    text = "TOP #1",
                                    containerColor = RankGold,
                                    contentColor = Color(0xFF1A1000),
                                    icon = Icons.Rounded.EmojiEvents,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(12.dp)
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = top1.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = listOf(top1.latestEpisodeLabel, top1.viewCountLabel)
                                        .filter { it.isNotBlank() }.joinToString(" • ")
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = RankGold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bento Pair #2 & #3
                    val pair = items.drop(1).take(2)
                    if (pair.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEachIndexed { i, movie ->
                                    val badgeColor = if (i == 0) RankSilver else RankBronze
                                    Surface(
                                        onClick = { onOpenMovie(movie) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(3f / 4f)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            AsyncImage(
                                                model = movie.posterUrl,
                                                contentDescription = movie.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                                                        )
                                                    )
                                            )
                                            StatusBadge(
                                                text = "#${i + 2}",
                                                containerColor = badgeColor,
                                                contentColor = Color(0xFF0F172A),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(8.dp)
                                            )
                                            Text(
                                                text = movie.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(10.dp)
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    // Rows #4 - #10
                    val rest = items.drop(3)
                    items(rest.size) { idx ->
                        val movie = rest[idx]
                        Surface(
                            onClick = { onOpenMovie(movie) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .border(1.dp, GlassBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 4}",
                                        style = MonoMetricStyle,
                                        color = AmberPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                AsyncImage(
                                    model = movie.posterUrl,
                                    contentDescription = movie.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(48.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = movie.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOf(movie.latestEpisodeLabel, movie.viewCountLabel, movie.audioType)
                                            .filter { it.isNotBlank() }.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

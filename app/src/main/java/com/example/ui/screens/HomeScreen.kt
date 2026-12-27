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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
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
import com.example.data.model.BookmarkEntity
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.HomeFeed
import com.example.data.model.MovieCard
import com.example.data.model.UiState
import com.example.data.model.WatchHistoryEntity
import com.example.data.update.PlayUpdateState
import com.example.data.web.WebAccountSession
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.HalimMovieCard
import com.example.ui.components.Hh3dBrandMark
import com.example.ui.components.PosterSkeletonGrid
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CrimsonHot
import com.example.ui.theme.EmeraldSub
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    homeState: UiState<HomeFeed>,
    activeDomain: String,
    isResolvingDomain: Boolean,
    history: List<WatchHistoryEntity>,
    bookmarks: List<BookmarkEntity>,
    isLoadingMore: Boolean,
    incognitoMode: Boolean,
    onToggleIncognito: () -> Unit,
    onOpenAccount: () -> Unit,
    onRefresh: () -> Unit,
    onAutoResolveDomain: () -> Unit,
    onOpenDomainSheet: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMovie: (MovieCard) -> Unit,
    onContinueHistory: (WatchHistoryEntity) -> Unit,
    onToggleBookmark: (MovieCard) -> Unit,
    onSeeAllStatus: (String) -> Unit,
    onLoadMore: () -> Unit,
    webSession: WebAccountSession = WebAccountSession(),
    playUpdateState: PlayUpdateState = PlayUpdateState.Idle,
    onStartPlayUpdate: () -> Unit = {},
    onCompletePlayUpdate: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hostLabel = activeDomain.removePrefix("https://").removePrefix("http://").trimEnd('/')
    val bookmarkedSlugs = bookmarks.map { it.slug }.toSet()

    Column(modifier = modifier.fillMaxSize()) {
        // Glass sticky top app bar matching hoathinh3d.si identity
        Surface(
            color = GlassSurface,
            border = BorderStroke(0.5.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Hh3dBrandMark()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = onOpenDomainSheet,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier
                            .testTag("home_domain_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isResolvingDomain) Icons.Rounded.Sync else Icons.Rounded.Language,
                                contentDescription = "Chọn tên miền",
                                tint = if (isResolvingDomain) AmberPrimary else EmeraldSub,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = hostLabel.take(18),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Tìm kiếm phim",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = onToggleIncognito,
                        modifier = Modifier.testTag("home_incognito_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (incognitoMode) AmberPrimary.copy(alpha = 0.22f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = if (incognitoMode) 1.dp else 0.dp,
                                    color = if (incognitoMode) AmberPrimary else Color.Transparent,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = if (incognitoMode) "Tắt chế độ xem ẩn danh" else "Bật chế độ xem ẩn danh",
                                tint = if (incognitoMode) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenAccount,
                        modifier = Modifier.testTag("home_account_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val effectivePhoto = if (webSession.isConnected) webSession.avatarUrl else ""
                            val effectiveName = if (webSession.isConnected) webSession.username else ""

                            if (effectivePhoto.isNotBlank()) {
                                AsyncImage(
                                    model = effectivePhoto,
                                    contentDescription = "Quản lý tài khoản",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, EmeraldSub, CircleShape)
                                )
                            } else if (webSession.isConnected) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldSub.copy(alpha = 0.2f))
                                        .border(1.dp, EmeraldSub, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = effectiveName.firstOrNull()?.uppercase() ?: "U",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldSub,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = "Đăng nhập tài khoản",
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (incognitoMode) {
            Surface(
                onClick = onToggleIncognito,
                color = AmberPrimary.copy(alpha = 0.14f),
                border = BorderStroke(0.5.dp, AmberPrimary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_incognito_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Đang bật Ẩn danh • Lịch sử chỉ lưu trên máy",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Tắt",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val gridColumns = when {
                maxWidth >= 900.dp -> 4
                maxWidth >= 600.dp -> 3
                else -> 2
            }

            PullToRefreshBox(
                isRefreshing = homeState is UiState.Loading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                when (homeState) {
                    is UiState.Loading -> {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                )
                            }
                            item { PosterSkeletonGrid(columns = gridColumns, rows = 3) }
                        }
                    }

                    is UiState.Error -> {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
                        ) {
                            item {
                                ErrorStateCard(
                                    message = homeState.message,
                                    hint = homeState.causeHint,
                                    onRetry = onRefresh,
                                    onAutoResolveDomain = onAutoResolveDomain
                                )
                            }
                            if (history.isNotEmpty()) {
                                item {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    SectionHeader(title = "Tiếp tục xem gần đây")
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(history.take(8), key = { it.slug }) { item ->
                                            ContinueWatchingCard(
                                                item = item,
                                                onClick = { onContinueHistory(item) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val feed = homeState.data
                        val latestRows = feed.latestUpdates.chunked(gridColumns)

                        LazyColumn(
                            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            if (playUpdateState is PlayUpdateState.Available || playUpdateState is PlayUpdateState.ReadyToInstall) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (playUpdateState is PlayUpdateState.ReadyToInstall) {
                                                        "Bản cập nhật mới đã tải xong"
                                                    } else {
                                                        "Đã có bản HH3D mới trên Google Play"
                                                    },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = AmberPrimary
                                                )
                                                Text(
                                                    text = if (playUpdateState is PlayUpdateState.ReadyToInstall) {
                                                        "Khởi động lại để áp dụng phiên bản mới."
                                                    } else {
                                                        "Cập nhật ngay mà không mất lịch sử."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Button(
                                                onClick = {
                                                    if (playUpdateState is PlayUpdateState.ReadyToInstall) {
                                                        onCompletePlayUpdate()
                                                    } else {
                                                        onStartPlayUpdate()
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("home_play_update_button")
                                            ) {
                                                Text(
                                                    text = if (playUpdateState is PlayUpdateState.ReadyToInstall) "Cài đặt" else "Cập nhật",
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 1. Featured Banner Carousel
                            if (feed.bannerMovies.isNotEmpty()) {
                                item {
                                    FeaturedBannerCarousel(
                                        movies = feed.bannerMovies.take(6),
                                        bookmarkedSlugs = bookmarkedSlugs,
                                        onPlayClick = onOpenMovie,
                                        onBookmarkClick = onToggleBookmark
                                    )
                                }
                            }

                            // 2. Continue Watching (cloud-synced or local incognito)
                            if (history.isNotEmpty()) {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SectionHeader(
                                            title = if (incognitoMode) "Tiếp tục xem (Ẩn danh trên máy)" else "Tiếp tục xem"
                                        )
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(history.take(10), key = { it.slug }) { item ->
                                                ContinueWatchingCard(
                                                    item = item,
                                                    onClick = { onContinueHistory(item) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Mới cập nhật header + responsive grid
                            item {
                                SectionHeader(
                                    title = "Mới cập nhật",
                                    actionLabel = "Xem thêm",
                                    onActionClick = { onSeeAllStatus("all") }
                                )
                            }

                            items(latestRows.size) { rowIdx ->
                                val rowItems = latestRows[rowIdx]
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
                                    repeat(gridColumns - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }

                            // Load more pagination button
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    OutlinedButton(
                                        onClick = onLoadMore,
                                        enabled = !isLoadingMore,
                                        border = BorderStroke(1.dp, GlassBorder),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("home_load_more_button")
                                    ) {
                                        if (isLoadingMore) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = AmberPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Đang tải thêm...")
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Tải thêm phim mới")
                                        }
                                    }
                                }
                            }

                            // 4. Đang chiếu horizontal carousel
                            if (feed.ongoingMovies.isNotEmpty()) {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        SectionHeader(
                                            title = "Đang chiếu",
                                            actionLabel = "Tất cả",
                                            onActionClick = { onSeeAllStatus("phim-dang-chieu") }
                                        )
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(feed.ongoingMovies.distinctBy { it.slug }, key = { "on_${it.slug}" }) { movie ->
                                                HalimMovieCard(
                                                    movie = movie,
                                                    onClick = { onOpenMovie(movie) },
                                                    modifier = Modifier.width(142.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 5. Hoàn thành horizontal carousel
                            if (feed.completedMovies.isNotEmpty()) {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        SectionHeader(
                                            title = "Trọn bộ / Hoàn thành",
                                            actionLabel = "Tất cả",
                                            onActionClick = { onSeeAllStatus("phim-hoan-thanh") }
                                        )
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(feed.completedMovies.distinctBy { it.slug }, key = { "done_${it.slug}" }) { movie ->
                                                HalimMovieCard(
                                                    movie = movie,
                                                    onClick = { onOpenMovie(movie) },
                                                    modifier = Modifier.width(142.dp)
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
        }
    }
}

@Composable
private fun FeaturedBannerCarousel(
    movies: List<MovieCard>,
    bookmarkedSlugs: Set<String>,
    onPlayClick: (MovieCard) -> Unit,
    onBookmarkClick: (MovieCard) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { movies.size })
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp
        ) { page ->
            val movie = movies[page]
            val isSaved = bookmarkedSlugs.contains(Hh3dCatalogDefaults.sanitizeId(movie.slug))
            Surface(
                onClick = { onPlayClick(movie) },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .testTag("banner_slide_${movie.slug}")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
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
                                    0.0f to Color.Black.copy(alpha = 0.15f),
                                    0.5f to Color.Black.copy(alpha = 0.45f),
                                    1.0f to Color.Black.copy(alpha = 0.92f)
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusBadge(
                            text = movie.qualityBadge.ifBlank { "4K" },
                            containerColor = CrimsonHot,
                            contentColor = Color.White
                        )
                        if (movie.latestEpisodeLabel.isNotBlank()) {
                            StatusBadge(
                                text = movie.latestEpisodeLabel,
                                containerColor = AmberPrimary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = movie.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (movie.originalTitle.isNotBlank()) {
                            Text(
                                text = movie.originalTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onPlayClick(movie) },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("banner_watch_${movie.slug}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Xem ngay", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onBookmarkClick(movie) },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("banner_bookmark_${movie.slug}")
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = null,
                                    tint = if (isSaved) AmberPrimary else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSaved) "Đã lưu" else "Theo dõi",
                                    color = if (isSaved) AmberPrimary else Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Indicator dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(movies.size) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(5.dp)
                        .width(if (selected) 20.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (selected) AmberPrimary else Color.White.copy(alpha = 0.25f))
                )
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BookmarkEntity
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.MovieCard
import com.example.data.model.ScheduleDay
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.PosterSkeletonGrid
import com.example.ui.components.ScheduleRowCard
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface

private data class ScheduleContent(
    val day: ScheduleDay,
    val state: UiState<Map<ScheduleDay, List<MovieCard>>>,
    val savedSlugs: Set<String>,
    val followedOnly: Boolean
)

@Composable
fun ScheduleScreen(
    selectedDay: ScheduleDay,
    scheduleState: UiState<Map<ScheduleDay, List<MovieCard>>>,
    bookmarks: List<BookmarkEntity>,
    onSelectDay: (ScheduleDay) -> Unit,
    onRefresh: () -> Unit,
    onChangeSource: () -> Unit,
    onOpenMovie: (MovieCard) -> Unit,
    onToggleBookmark: (MovieCard) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = ScheduleDay.today()
    val bookmarkedSlugs = bookmarks.map { it.slug }.toSet()
    var followedOnly by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + 7-day tabs
        Surface(
            color = GlassSurface,
            border = BorderStroke(0.5.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Lịch Chiếu Phim",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Cập nhật tập mới hàng tuần từ Chủ Nhật đến Thứ Bảy",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("schedule_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Làm mới lịch chiếu",
                            tint = AmberPrimary
                        )
                    }
                }

                FilterChip(
                    selected = followedOnly,
                    onClick = { followedOnly = !followedOnly },
                    label = { Text("Chỉ phim đang theo dõi") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("schedule_followed_filter")
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ScheduleDay.entries) { day ->
                        val isSelected = day == selectedDay
                        val isToday = day == today
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) AmberPrimary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) AmberPrimary else GlassBorder
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectDay(day) }
                                .testTag("schedule_day_tab_${day.key}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = day.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isToday) "Hôm nay" else day.label.substringAfter(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    } else if (isToday) {
                                        AmberPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = ScheduleContent(selectedDay, scheduleState, bookmarkedSlugs, followedOnly),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "scheduleDayContent"
        ) { (day, state, savedSlugs, onlySaved) ->
            when (state) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.padding(top = 16.dp)) {
                        PosterSkeletonGrid(columns = 2, rows = 3)
                    }
                }

                is UiState.Error -> {
                    LazyColumn(contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp)) {
                        item {
                            ErrorStateCard(
                                message = state.message,
                                hint = state.causeHint,
                                onRetry = onRefresh,
                                onChangeSource = onChangeSource
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val dayMovies = state.data[day].orEmpty().filter {
                        !onlySaved || Hh3dCatalogDefaults.sanitizeId(it.slug) in savedSlugs
                    }
                    if (day !in state.data) {
                        EmptyStateView(
                            title = "Chưa tải được lịch ${day.label}",
                            subtitle = "Trang nguồn không trả lời cho ngày này. Hãy thử tải lại.",
                            actionLabel = "Tải lại lịch chiếu",
                            onActionClick = onRefresh
                        )
                    } else if (dayMovies.isEmpty() && onlySaved) {
                        EmptyStateView(
                            title = "${day.label} không có phim bạn theo dõi",
                            subtitle = "Chọn ngày khác hoặc xem toàn bộ lịch chiếu.",
                            actionLabel = "Hiện tất cả phim",
                            onActionClick = { followedOnly = false }
                        )
                    } else if (dayMovies.isEmpty()) {
                        EmptyStateView(
                            title = "Chưa có lịch chiếu ${day.label}",
                            subtitle = "Trang nguồn chưa đăng lịch cho ngày này hoặc bạn có thể làm mới lại.",
                            actionLabel = "Tải lại lịch chiếu",
                            onActionClick = onRefresh
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height(16.dp)
                                            .background(AmberPrimary, RoundedCornerShape(4.dp))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${day.label} • ${dayMovies.size} bộ phim",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            items(dayMovies, key = { "${day.key}_${it.slug}" }) { movie ->
                                ScheduleRowCard(
                                    movie = movie,
                                    isBookmarked = savedSlugs.contains(Hh3dCatalogDefaults.sanitizeId(movie.slug)),
                                    onClick = { onOpenMovie(movie) },
                                    onToggleBookmark = { onToggleBookmark(movie) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

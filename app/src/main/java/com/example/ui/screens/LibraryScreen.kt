package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.model.BookmarkEntity
import com.example.data.model.DomainCheckResult
import com.example.data.model.DomainMirrorEntity
import com.example.data.model.EpisodeLabels
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.Library
import com.example.data.model.LibrarySort
import com.example.data.model.MovieCard
import com.example.data.model.PlayerMode
import com.example.data.model.UiState
import com.example.data.model.UserPreferencesEntity
import com.example.data.model.WatchHistoryEntity
import com.example.data.update.PlayUpdateState
import com.example.data.web.WebAccountSession
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSub
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MonoMetricStyle

@Composable
fun LibraryScreen(
    bookmarksState: UiState<List<BookmarkEntity>>,
    historyState: UiState<List<WatchHistoryEntity>>,
    latestEpisodes: Map<String, String>,
    alertsEnabled: Boolean,
    alertsAllowed: Boolean,
    onSwitchAlerts: (Boolean) -> Unit,
    onOpenAlertSettings: () -> Unit,
    domainsState: UiState<List<DomainMirrorEntity>>,
    preferences: UserPreferencesEntity,
    activeDomain: String,
    domainHealthMap: Map<String, DomainCheckResult>,
    incognitoMode: Boolean,
    localHistoryCount: Int,
    onOpenMovie: (MovieCard) -> Unit,
    onContinueHistory: (WatchHistoryEntity) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    onChangeSource: () -> Unit,
    onCheckDomain: (String) -> Unit,
    onSwitchDomain: (String) -> Unit,
    onDeleteDomain: (String) -> Unit,
    onUpdatePreferences: ((UserPreferencesEntity) -> UserPreferencesEntity) -> Unit,
    onToggleIncognito: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onExploreNow: () -> Unit,
    onRetrySync: () -> Unit = {},
    webSession: WebAccountSession = WebAccountSession(),
    onOpenWebAuth: () -> Unit = {},
    onLogoutAccount: () -> Unit = {},
    playUpdateState: PlayUpdateState = PlayUpdateState.Idle,
    onCheckPlayUpdate: () -> Unit = {},
    onStartPlayUpdate: () -> Unit = {},
    onCompletePlayUpdate: () -> Unit = {},
    onOpenPlayLibrary: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchText by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.NEW_EPISODES) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Theo dõi, 1 = Lịch sử, 2 = Nguồn & Cài đặt
    var confirmClearHistory by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = GlassSurface,
            border = BorderStroke(0.5.dp, GlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tủ Phim & Cài Đặt",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (webSession.isConnected && !incognitoMode) {
                            IconButton(
                                onClick = onRetrySync,
                                modifier = Modifier.testTag("library_sync_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Làm mới đồng bộ",
                                    tint = EmeraldSub,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        StorageModeChip(
                            incognitoMode = incognitoMode,
                            isWebConnected = webSession.isConnected,
                            onClick = { onToggleIncognito(!incognitoMode) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(0, "Theo dõi", Icons.Rounded.Bookmark),
                        Triple(1, "Lịch sử", Icons.Rounded.History),
                        Triple(2, "Cài đặt", Icons.Rounded.Settings)
                    ).forEach { (idx, label, icon) ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { Text(label, maxLines = 1) },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("library_tab_$idx")
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                val bookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()
                if (bookmarksState is UiState.Loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AmberPrimary)
                    }
                } else if (bookmarksState is UiState.Error) {
                    SyncErrorBanner(
                        title = "Không đồng bộ được danh sách theo dõi",
                        message = bookmarksState.message,
                        onRetry = onRetrySync,
                        modifier = Modifier.padding(16.dp)
                    )
                } else if (bookmarks.isEmpty()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (!webSession.isConnected) {
                            WebSyncPromptBanner(
                                message = "Đăng nhập bằng Google / tài khoản hoathinh3d.si để đồng bộ phim theo dõi từ web.",
                                onConnectWeb = onOpenWebAuth,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        EmptyStateView(
                            title = "Chưa có phim đang theo dõi",
                            subtitle = if (webSession.isConnected) {
                                "Nhấn Theo dõi ở bất kỳ bộ phim nào để đồng bộ 2 chiều lên hoathinh3d.si."
                            } else {
                                "Nhấn Theo dõi ở bất kỳ bộ phim nào để lưu riêng trên thiết bị này."
                            },
                            actionLabel = "Khám phá phim ngay",
                            onActionClick = onExploreNow
                        )
                    }
                } else {
                    val history = (historyState as? UiState.Success)?.data.orEmpty()
                    val followed = remember(bookmarks, history, latestEpisodes) {
                        Library.followed(bookmarks, history, latestEpisodes)
                    }
                    val shown = remember(followed, searchText, sort) { Library.arrange(followed, searchText, sort) }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            LibrarySearchField(
                                value = searchText,
                                placeholder = "Tìm trong ${bookmarks.size} phim",
                                onValueChange = { searchText = it }
                            )
                        }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(LibrarySort.entries) { option ->
                                    FilterChip(
                                        selected = sort == option,
                                        onClick = { sort = option },
                                        label = { Text(option.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberPrimary.copy(alpha = 0.22f),
                                            selectedLabelColor = AmberPrimary
                                        ),
                                        modifier = Modifier.testTag("library_sort_${option.name}")
                                    )
                                }
                            }
                        }
                        if (shown.isEmpty()) item { NothingFoundText(searchText) }
                        if (!webSession.isConnected) {
                            item {
                                WebSyncPromptBanner(
                                    message = "Đăng nhập tài khoản hoathinh3d.si để lấy danh sách phim đang theo dõi trên web.",
                                    onConnectWeb = onOpenWebAuth
                                )
                            }
                        }
                        items(shown, key = { it.bookmark.slug }) { movie ->
                            val bm = movie.bookmark
                            Surface(
                                onClick = {
                                    onOpenMovie(
                                        MovieCard(
                                            slug = bm.slug,
                                            title = bm.title,
                                            posterUrl = bm.posterUrl,
                                            detailUrl = bm.detailUrl,
                                            latestEpisodeLabel = movie.latestEpisode,
                                            audioType = bm.audioType
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = bm.posterUrl,
                                        contentDescription = bm.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(62.dp)
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = bm.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (movie.newEpisodes > 0) {
                                                StatusBadge(
                                                    "${movie.newEpisodes} tập mới",
                                                    AmberPrimary,
                                                    MaterialTheme.colorScheme.onPrimary
                                                )
                                            }
                                            if (movie.latestEpisode.isNotBlank()) {
                                                StatusBadge(
                                                    EpisodeLabels.display(movie.latestEpisode),
                                                    AmberPrimary.copy(0.2f),
                                                    AmberPrimary
                                                )
                                            }
                                            StatusBadge(bm.audioType.ifBlank { "Vietsub" }, EmeraldContainer, EmeraldSub)
                                        }
                                        movie.lastWatched?.let {
                                            Text(
                                                text = "Đã xem đến ${EpisodeLabels.display(it.episodeLabel)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onRemoveBookmark(bm.slug) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Bỏ theo dõi",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val history = (historyState as? UiState.Success)?.data.orEmpty()
                if (historyState is UiState.Loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AmberPrimary)
                    }
                } else if (historyState is UiState.Error) {
                    SyncErrorBanner(
                        title = "Không đồng bộ được lịch sử xem",
                        message = historyState.message,
                        onRetry = onRetrySync,
                        modifier = Modifier.padding(16.dp)
                    )
                } else if (history.isEmpty()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        IncognitoModeBanner(
                            incognitoMode = incognitoMode,
                            onToggleIncognito = onToggleIncognito,
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        if (!webSession.isConnected && !incognitoMode) {
                            WebSyncPromptBanner(
                                message = "Đăng nhập Google / tài khoản hoathinh3d.si để đồng bộ toàn bộ lịch sử xem trên web.",
                                onConnectWeb = onOpenWebAuth,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }
                        EmptyStateView(
                            title = if (incognitoMode) "Chưa có lịch sử ẩn danh" else "Lịch sử xem đang trống",
                            subtitle = when {
                                incognitoMode -> "Các tập phim bạn xem khi bật Ẩn danh sẽ chỉ lưu riêng trên máy này, không gửi lên web."
                                webSession.isConnected -> "Tiến độ tập đang xem dở sẽ được đồng bộ trực tiếp 2 chiều với hoathinh3d.si."
                                else -> "Tiến độ tập đang xem dở sẽ tự động lưu riêng trên thiết bị này."
                            },
                            actionLabel = "Khám phá phim ngay",
                            onActionClick = onExploreNow
                        )
                    }
                } else {
                    val shown = history.filter { Library.matches(it.title, searchText) }
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            LibrarySearchField(
                                value = searchText,
                                placeholder = "Tìm trong lịch sử xem",
                                onValueChange = { searchText = it }
                            )
                        }
                        if (shown.isEmpty()) item { NothingFoundText(searchText) }
                        item {
                            IncognitoModeBanner(
                                incognitoMode = incognitoMode,
                                onToggleIncognito = onToggleIncognito,
                                onExportBackup = onExportBackup,
                                onImportBackup = onImportBackup
                            )
                        }
                        if (!webSession.isConnected && !incognitoMode) {
                            item {
                                WebSyncPromptBanner(
                                    message = "Muốn lấy lịch sử đã xem trên web? Đăng nhập tài khoản hoathinh3d.si ngay.",
                                    onConnectWeb = onOpenWebAuth
                                )
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${history.size} bộ phim đã xem",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(onClick = { confirmClearHistory = true }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Xóa tất cả")
                                }
                            }
                        }
                        items(shown, key = { it.slug }) { h ->
                            Surface(
                                onClick = { onContinueHistory(h) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = h.posterUrl,
                                        contentDescription = h.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(86.dp)
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(
                                            text = h.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val pct = (h.progressFraction * 100).toInt()
                                        Text(
                                            text = if (h.durationMs > 0L && pct > 0) {
                                                "${EpisodeLabels.display(h.episodeLabel)} • $pct%"
                                            } else {
                                                EpisodeLabels.display(h.episodeLabel)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AmberPrimary
                                        )
                                        if (h.durationMs > 0L) {
                                            LinearProgressIndicator(
                                                progress = { h.progressFraction.coerceAtLeast(0.05f) },
                                                color = AmberPrimary,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onRemoveHistory(h.slug) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Xóa lịch sử",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                val domains = (domainsState as? UiState.Success)?.data.orEmpty()
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Unified Account Card (Google / hoathinh3d.si)
                    item {
                        WebAccountSyncCard(
                            webSession = webSession,
                            incognitoMode = incognitoMode,
                            onOpenWebAuth = onOpenWebAuth,
                            onRefreshSync = onRetrySync,
                            onLogoutAccount = onLogoutAccount
                        )
                    }

                    // 2. Incognito Mode & Local History Backup Card
                    item {
                        IncognitoAndBackupCard(
                            incognitoMode = incognitoMode,
                            localHistoryCount = localHistoryCount,
                            onToggleIncognito = onToggleIncognito,
                            onExportBackup = onExportBackup,
                            onImportBackup = onImportBackup
                        )
                    }

                    // New-episode notifications
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingSwitchRow(
                                    title = "Thông báo tập mới",
                                    subtitle = "Kiểm tra phim đang theo dõi khoảng 3 giờ một lần khi có mạng",
                                    checked = alertsEnabled,
                                    onCheckedChange = onSwitchAlerts
                                )
                                if (alertsEnabled && !alertsAllowed) {
                                    Text(
                                        "Điện thoại đang chặn thông báo của HH3D nên bạn sẽ không nhận được.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    OutlinedButton(
                                        onClick = onOpenAlertSettings,
                                        border = BorderStroke(1.dp, GlassBorder),
                                        modifier = Modifier.testTag("alerts_open_settings")
                                    ) { Text("Mở cài đặt thông báo") }
                                }
                            }
                        }
                    }

                    // 3. Google Play Personal Library & In-App Update Card
                    item {
                        PlayLibraryUpdateCard(
                            playUpdateState = playUpdateState,
                            onCheckPlayUpdate = onCheckPlayUpdate,
                            onStartPlayUpdate = onStartPlayUpdate,
                            onCompletePlayUpdate = onCompletePlayUpdate,
                            onOpenPlayLibrary = onOpenPlayLibrary
                        )
                    }

                    // Source: always entered by hand
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Nguồn phim", style = MaterialTheme.typography.titleMedium)
                                Text(activeDomain, style = MonoMetricStyle, color = EmeraldSub)
                                Text(
                                    "Khi trang đổi tên miền, hãy nhập địa chỉ mới. Theo dõi và lịch sử trên máy vẫn giữ nguyên.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onChangeSource,
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_change_source_button")
                                ) {
                                    Text("Đổi nguồn", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item {
                        Text("Nguồn đã dùng", style = MaterialTheme.typography.titleMedium)
                    }

                    items(domains, key = { it.id.ifBlank { it.baseUrl } }) { dom ->
                        val isActive = Hh3dCatalogDefaults.normalizeOrigin(dom.baseUrl) ==
                            Hh3dCatalogDefaults.normalizeOrigin(activeDomain)
                        val health = domainHealthMap[dom.baseUrl]
                            ?: domainHealthMap[Hh3dCatalogDefaults.normalizeOrigin(dom.baseUrl)]
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isActive) AmberPrimary else GlassBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Language,
                                        contentDescription = null,
                                        tint = if (isActive) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dom.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(dom.baseUrl, style = MonoMetricStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Normal)
                                    }
                                    IconButton(onClick = { onCheckDomain(dom.baseUrl) }) {
                                        Icon(Icons.Rounded.NetworkCheck, contentDescription = "Kiểm tra kết nối", tint = EmeraldSub)
                                    }
                                    if (!isActive) {
                                        IconButton(onClick = { onDeleteDomain(dom.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa tên miền")
                                        }
                                    }
                                }
                                if (health != null) {
                                    Text(
                                        text = health.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (health.reachable) EmeraldSub else MaterialTheme.colorScheme.error
                                    )
                                }
                                if (!isActive) {
                                    OutlinedButton(
                                        onClick = { onSwitchDomain(dom.baseUrl) },
                                        border = BorderStroke(1.dp, GlassBorder),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Dùng tên miền này")
                                    }
                                }
                            }
                        }
                    }

                    // Player & Ad-Block Settings
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, GlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldSub)
                                    Text("Trình phát & Chặn quảng cáo", style = MaterialTheme.typography.titleMedium)
                                }

                                SettingSwitchRow(
                                    title = "Chặn quảng cáo & pop-up WebView",
                                    subtitle = "Chặn cửa sổ mới, catfish và chuyển hướng lạ",
                                    checked = preferences.adBlockEnabled,
                                    onCheckedChange = { checked ->
                                        onUpdatePreferences { it.copy(adBlockEnabled = checked) }
                                    }
                                )
                                SettingSwitchRow(
                                    title = "Tự chuyển tập tiếp theo",
                                    subtitle = "Tự phát tập kế khi kết thúc video",
                                    checked = preferences.autoNextEpisode,
                                    onCheckedChange = { checked ->
                                        onUpdatePreferences { it.copy(autoNextEpisode = checked) }
                                    }
                                )

                                Text("Chế độ phát mặc định", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PlayerMode.entries.forEach { mode ->
                                        val selected = PlayerMode.fromRaw(preferences.playerMode) == mode
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onUpdatePreferences { it.copy(playerMode = mode.name) } },
                                            label = { Text(mode.label, maxLines = 1) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = AmberPrimary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                            )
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

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Xóa toàn bộ lịch sử?") },
            text = {
                Text(
                    when {
                        incognitoMode -> "Thao tác này chỉ xóa toàn bộ lịch sử ẩn danh đang lưu trên thiết bị này, không ảnh hưởng lịch sử tài khoản web."
                        webSession.isConnected -> "Thao tác này sẽ xóa toàn bộ lịch sử xem trực tiếp trên tài khoản hoathinh3d.si."
                        else -> "Thao tác này sẽ xóa toàn bộ tiến độ xem đang lưu trên thiết bị này."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearHistory = false
                        onClearAllHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Xóa hết")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = AmberPrimary)
        )
    }
}

@Composable
private fun StorageModeChip(
    incognitoMode: Boolean,
    isWebConnected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = when {
        incognitoMode -> AmberPrimary.copy(alpha = 0.2f)
        isWebConnected -> EmeraldContainer
        else -> AmberPrimary.copy(alpha = 0.16f)
    }
    val fgColor = when {
        incognitoMode -> AmberPrimary
        isWebConnected -> EmeraldSub
        else -> AmberPrimary
    }
    val icon = when {
        incognitoMode -> Icons.Rounded.VisibilityOff
        isWebConnected -> Icons.Rounded.Language
        else -> Icons.Rounded.PhoneAndroid
    }
    val label = when {
        incognitoMode -> "Ẩn danh"
        isWebConnected -> "Web 2 chiều"
        else -> "Trên máy"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.45f)),
        modifier = Modifier.testTag("library_storage_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun IncognitoModeBanner(
    incognitoMode: Boolean,
    onToggleIncognito: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (incognitoMode) AmberPrimary.copy(alpha = 0.65f) else GlassBorder
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = if (incognitoMode) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (incognitoMode) "Đang bật Chế độ xem ẩn danh" else "Chế độ xem ẩn danh",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (incognitoMode) AmberPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (incognitoMode) {
                            "Chỉ lưu lịch sử trên máy, không gửi lên web"
                        } else {
                            "Bật để xem và lưu riêng trên máy này"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = incognitoMode,
                    onCheckedChange = onToggleIncognito,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = AmberPrimary
                    ),
                    modifier = Modifier.testTag("library_history_incognito_switch")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportBackup,
                    border = BorderStroke(1.dp, GlassBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("library_history_export_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Xuất sao lưu", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    border = BorderStroke(1.dp, GlassBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("library_history_import_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nhập file", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun WebSyncPromptBanner(
    message: String,
    onConnectWeb: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, EmeraldSub.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = EmeraldSub,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onConnectWeb,
                modifier = Modifier.testTag("banner_connect_web_button")
            ) {
                Text("Đăng nhập", color = EmeraldSub, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun WebAccountSyncCard(
    webSession: WebAccountSession,
    incognitoMode: Boolean,
    onOpenWebAuth: () -> Unit,
    onRefreshSync: () -> Unit,
    onLogoutAccount: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (webSession.isConnected) EmeraldSub.copy(alpha = 0.6f) else AmberPrimary.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (webSession.isConnected && webSession.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = webSession.avatarUrl,
                        contentDescription = webSession.username,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (webSession.isConnected) EmeraldContainer else AmberPrimary.copy(0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (webSession.isConnected) Icons.Rounded.Language else Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = if (webSession.isConnected) EmeraldSub else AmberPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (webSession.isConnected) {
                            webSession.username.ifBlank { "Tài khoản hoathinh3d.si" }
                        } else {
                            "Tài khoản HH3D (Google / Web)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (webSession.isConnected) {
                            if (incognitoMode) {
                                "Đã đăng nhập • Đang tạm dừng đẩy lịch sử vì bật Ẩn danh"
                            } else {
                                "Đang đồng bộ 2 chiều lịch sử & theo dõi với hoathinh3d.si"
                            }
                        } else {
                            "Đăng nhập bằng Google (chung với hoathinh3d.si) hoặc mật khẩu web"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (webSession.isConnected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefreshSync,
                        border = BorderStroke(1.dp, EmeraldSub.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("library_web_refresh_button")
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = EmeraldSub, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đồng bộ 2 chiều", color = EmeraldSub, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onLogoutAccount,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("library_web_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Đăng xuất", maxLines = 1)
                    }
                }
            } else {
                Button(
                    onClick = onOpenWebAuth,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("library_connect_web_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Đăng nhập bằng Google / Web", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun IncognitoAndBackupCard(
    incognitoMode: Boolean,
    localHistoryCount: Int,
    onToggleIncognito: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (incognitoMode) AmberPrimary.copy(alpha = 0.65f) else GlassBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = if (incognitoMode) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Chế độ xem ẩn danh",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (incognitoMode) AmberPrimary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (incognitoMode) {
                            "Đang lưu lịch sử riêng trên máy ($localHistoryCount phim), không gửi lên web."
                        } else {
                            "Bật để chuyển sang lưu lịch sử riêng trên máy mà không cần đăng xuất."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = incognitoMode,
                    onCheckedChange = onToggleIncognito,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = AmberPrimary
                    ),
                    modifier = Modifier.testTag("library_settings_incognito_switch")
                )
            }
            Text(
                text = "Lịch sử trên máy đã bật Android Auto Backup và hỗ trợ Xuất/Nhập file JSON để giữ nguyên khi cập nhật hoặc đổi máy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportBackup,
                    border = BorderStroke(1.dp, GlassBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("library_settings_export_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Xuất file (.json)", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    border = BorderStroke(1.dp, GlassBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("library_settings_import_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nhập khôi phục", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PlayLibraryUpdateCard(
    playUpdateState: PlayUpdateState,
    onCheckPlayUpdate: () -> Unit,
    onStartPlayUpdate: () -> Unit,
    onCompletePlayUpdate: () -> Unit,
    onOpenPlayLibrary: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = AmberPrimary)
                    Text(
                        text = "Cập nhật qua Google Play",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                val badge = when (playUpdateState) {
                    is PlayUpdateState.Checking -> "Đang kiểm tra"
                    is PlayUpdateState.Available -> "Bản #${playUpdateState.availableVersionCode}"
                    is PlayUpdateState.Downloading -> "Đang tải"
                    is PlayUpdateState.ReadyToInstall -> "Sẵn sàng cài"
                    is PlayUpdateState.UpToDate -> "Mới nhất"
                    else -> "v${BuildConfig.VERSION_NAME}"
                }
                StatusBadge(badge, AmberPrimary.copy(0.16f), AmberPrimary)
            }
            Text(
                text = when (playUpdateState) {
                    is PlayUpdateState.Unavailable -> playUpdateState.reason
                    else -> "Phiên bản hiện tại v${BuildConfig.VERSION_NAME} (mã ${BuildConfig.VERSION_CODE}). Kiểm tra bản mới hoặc mở trong Google Play Personal Library."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (playUpdateState) {
                    is PlayUpdateState.Available -> {
                        Button(
                            onClick = onStartPlayUpdate,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("library_play_start_update")
                        ) {
                            Text("Cập nhật ngay", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    is PlayUpdateState.ReadyToInstall -> {
                        Button(
                            onClick = onCompletePlayUpdate,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSub),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("library_play_install_update")
                        ) {
                            Text("Khởi động lại cài", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    else -> {
                        OutlinedButton(
                            onClick = onCheckPlayUpdate,
                            enabled = playUpdateState !is PlayUpdateState.Checking && playUpdateState !is PlayUpdateState.Downloading,
                            border = BorderStroke(1.dp, GlassBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("library_play_check_update")
                        ) {
                            Text("Kiểm tra bản mới", maxLines = 1)
                        }
                    }
                }
                OutlinedButton(
                    onClick = onOpenPlayLibrary,
                    border = BorderStroke(1.dp, GlassBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("library_open_play_library")
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play Library", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SyncErrorBanner(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Lỗi đồng bộ",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("library_sync_retry_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Thử đồng bộ lại", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LibrarySearchField(value: String, placeholder: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = AmberPrimary) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Xóa từ khóa")
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_search_input")
    )
}

@Composable
private fun NothingFoundText(query: String) {
    Text(
        text = "Không có phim nào khớp \"${query.trim()}\".",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 12.dp)
    )
}

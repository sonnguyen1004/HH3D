package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.Hh3dHybridUserDataSource
import com.example.data.alerts.NewEpisodeAlerts
import com.example.data.alerts.NewEpisodeNotifier
import com.example.data.firebase.signOutUser
import com.example.data.local.LocalBackupManager
import com.example.data.local.LocalRoomDataSource
import com.example.data.model.EpisodeItem
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.MovieDetail
import com.example.data.model.PlayerMode
import com.example.data.model.UiState
import com.example.data.model.WatchHistoryEntity
import com.example.data.preferences.LocalPrefsStore
import com.example.data.scraper.Hh3dNetworkClient
import com.example.data.scraper.Hh3dRepository
import com.example.data.update.PlayUpdateHelper
import com.example.data.web.Hh3dWebSessionStore
import com.example.data.web.Hh3dWebSyncClient
import com.example.data.web.SavedLoginStore
import com.example.data.model.SourceAddress
import com.example.ui.components.ChangeSourceDialog
import com.example.ui.components.ReloginDialog
import com.example.ui.components.AccountManagementSheet
import com.example.ui.components.Hh3dWebAuthSheet
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MovieDetailScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.BgObsidian
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.Hh3dTheme
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SurfaceLow
import com.example.ui.viewmodel.DetailPlayerViewModel
import com.example.ui.viewmodel.MainAppViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    /** Page of the Phim a tapped notification asks for, until it has been opened. */
    private val requestedMovie = MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NewEpisodeNotifier.movieUrlOf(intent)?.let { requestedMovie.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) requestedMovie.value = NewEpisodeNotifier.movieUrlOf(intent)
        enableEdgeToEdge()
        setContent {
            Hh3dTheme {
                Hh3dMainApp(requestedMovie)
            }
        }
    }
}

private data class BottomNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val mainTabs = listOf(
    BottomNavTab("Trang chủ", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomNavTab("Lịch chiếu", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_schedule"),
    BottomNavTab("Khám phá", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_explore"),
    BottomNavTab("Tủ phim", Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_library")
)

private data class PlayerSession(
    val movie: MovieDetail,
    val episode: EpisodeItem,
    val initialSeekMs: Long
)

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
    }
    context.startActivity(intent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Hh3dMainApp(requestedMovie: MutableStateFlow<String?>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val prefsStore = remember(context) { LocalPrefsStore(context) }
    val webSessionStore = remember(context) { Hh3dWebSessionStore(context) }
    val networkClient = remember { Hh3dNetworkClient() }
    val webSyncClient = remember(networkClient, prefsStore, webSessionStore) {
        Hh3dWebSyncClient(networkClient, prefsStore, webSessionStore)
    }
    val savedLoginStore = remember(context) { SavedLoginStore(context.applicationContext) }
    val hh3dRepo = remember(networkClient, prefsStore, webSyncClient) {
        Hh3dRepository(networkClient, prefsStore) { slug, postId ->
            webSyncClient.cachePostId(slug, postId)
        }
    }
    val localRoomSource = remember(context, prefsStore) {
        LocalRoomDataSource(context, prefsStore)
    }
    val hybridDataSource = remember(localRoomSource, webSessionStore, webSyncClient, prefsStore) {
        Hh3dHybridUserDataSource(localRoomSource, webSessionStore, webSyncClient, prefsStore)
    }

    val mainVm: MainAppViewModel = viewModel(
        key = "main_unified",
        factory = viewModelFactory {
            initializer {
                MainAppViewModel(
                    userRepo = hybridDataSource,
                    hh3dRepo = hh3dRepo,
                    prefsStore = prefsStore,
                    webSessionStore = webSessionStore,
                    webSyncClient = webSyncClient,
                    localRoomSource = localRoomSource,
                    savedLoginStore = savedLoginStore,
                    newEpisodeAlerts = NewEpisodeAlerts(context.applicationContext, prefsStore)
                )
            }
        }
    )
    val detailVm: DetailPlayerViewModel = viewModel(
        key = "detail_unified",
        factory = viewModelFactory {
            initializer { DetailPlayerViewModel(hybridDataSource, hh3dRepo) }
        }
    )

    val playUpdateHelper = remember(context) { PlayUpdateHelper(context) }
    val playUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            playUpdateHelper.checkForUpdates(silent = true)
        }
    }
    DisposableEffect(playUpdateHelper) {
        playUpdateHelper.registerListener()
        onDispose { playUpdateHelper.unregisterListener() }
    }
    LaunchedEffect(playUpdateHelper) {
        playUpdateHelper.checkForUpdates(silent = true)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val (json, count) = mainVm.buildBackupJson()
                val writeRes = LocalBackupManager.writeToUri(context, uri, json)
                mainVm.notifyBackupExportResult(writeRes.map { count })
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                LocalBackupManager.readFromUri(context, uri)
                    .onSuccess { raw -> mainVm.importBackupJson(raw) }
                    .onFailure { err ->
                        mainVm.notifyBackupExportResult(Result.failure(err))
                    }
            }
        }
    }

    val triggerExportBackup: () -> Unit = {
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        exportBackupLauncher.launch("hh3d_lich_su_$dateStamp.json")
    }
    val triggerImportBackup: () -> Unit = {
        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(mainVm) {
        mainVm.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(detailVm) {
        detailVm.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableIntStateOf(0) }
    // Keeps each tab's scroll position and choices while another screen is on top.
    val tabStates = rememberSaveableStateHolder()
    var activeDetailUrl by remember { mutableStateOf<String?>(null) }
    var playerSession by remember { mutableStateOf<PlayerSession?>(null) }
    var showDomainSheet by remember { mutableStateOf(false) }
    var showChangeSource by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showWebAuthSheet by remember { mutableStateOf(false) }

    val movieToOpen by requestedMovie.collectAsStateWithLifecycle()
    LaunchedEffect(movieToOpen) {
        val url = movieToOpen ?: return@LaunchedEffect
        playerSession = null
        activeDetailUrl = url
        detailVm.loadMovieDetail(url, forceRefresh = true)
        requestedMovie.value = null
    }

    val notifier = remember(context) { NewEpisodeNotifier(context.applicationContext) }
    var alertsAllowed by remember { mutableStateOf(notifier.isAllowed()) }
    LifecycleResumeEffect(notifier) {
        alertsAllowed = notifier.isAllowed()
        onPauseOrDispose { }
    }
    val alertPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> mainVm.setNewEpisodeAlerts(true, allowedByPhone = granted) }
    val switchAlerts: (Boolean) -> Unit = { enabled ->
        if (enabled && !alertsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            alertPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            mainVm.setNewEpisodeAlerts(enabled)
        }
    }
    val alertsEnabled by mainVm.newEpisodeAlertsEnabled.collectAsStateWithLifecycle()

    val logoutUnifiedAccount: () -> Unit = {
        mainVm.logoutWebAccount()
        signOutUser(credentialManager, scope)
    }

    val bookmarksState by mainVm.bookmarksState.collectAsStateWithLifecycle()
    val historyState by mainVm.historyState.collectAsStateWithLifecycle()
    val domainsState by mainVm.domainsState.collectAsStateWithLifecycle()
    val preferences by mainVm.preferencesState.collectAsStateWithLifecycle()
    val activeDomain by mainVm.activeDomain.collectAsStateWithLifecycle()
    val domainHealthMap by mainVm.domainHealthMap.collectAsStateWithLifecycle()
    val sourceChange by mainVm.sourceChange.collectAsStateWithLifecycle()
    val reloginPrompt by mainVm.reloginPrompt.collectAsStateWithLifecycle()
    val incognitoMode by mainVm.incognitoModeState.collectAsStateWithLifecycle()
    val localHistoryCount by mainVm.localHistoryCount.collectAsStateWithLifecycle()
    val webSession by mainVm.webSessionState.collectAsStateWithLifecycle()
    val isWebAuthLoading by mainVm.isWebAuthLoading.collectAsStateWithLifecycle()
    val webAuthError by mainVm.webAuthError.collectAsStateWithLifecycle()
    val playUpdateState by playUpdateHelper.state.collectAsStateWithLifecycle()

    val homeState by mainVm.homeState.collectAsStateWithLifecycle()
    val isLoadingMoreHome by mainVm.isLoadingMoreHome.collectAsStateWithLifecycle()
    val selectedDay by mainVm.selectedDay.collectAsStateWithLifecycle()
    val scheduleState by mainVm.scheduleState.collectAsStateWithLifecycle()
    val searchQuery by mainVm.searchQuery.collectAsStateWithLifecycle()
    val selectedStatusSlug by mainVm.selectedStatusSlug.collectAsStateWithLifecycle()
    val selectedGenreSlug by mainVm.selectedGenreSlug.collectAsStateWithLifecycle()
    val exploreMoviesState by mainVm.exploreMoviesState.collectAsStateWithLifecycle()
    val exploreMore by mainVm.exploreMore.collectAsStateWithLifecycle()
    val latestEpisodes by mainVm.latestEpisodes.collectAsStateWithLifecycle()
    val rankPeriod by mainVm.rankPeriod.collectAsStateWithLifecycle()
    val rankingsState by mainVm.rankingsState.collectAsStateWithLifecycle()

    val bookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()
    val history = (historyState as? UiState.Success)?.data.orEmpty()
    val domains = (domainsState as? UiState.Success)?.data.orEmpty()

    val detailState by detailVm.detailState.collectAsStateWithLifecycle()
    val streamState by detailVm.streamState.collectAsStateWithLifecycle()
    val servers by detailVm.servers.collectAsStateWithLifecycle()
    val selectedServerIdx by detailVm.selectedServerIndex.collectAsStateWithLifecycle()
    val selectedEp by detailVm.selectedEpisode.collectAsStateWithLifecycle()
    val blockedAdsCount by detailVm.blockedAdsCount.collectAsStateWithLifecycle()

    val forceWebViewMode = PlayerMode.fromRaw(preferences.playerMode) == PlayerMode.WEBVIEW

    val continueWatching: (WatchHistoryEntity) -> Unit = { item ->
        if (item.completed || item.episodeUrl.isBlank()) {
            // That Tập is finished: show the Phim and go on with the next Tập when there is one.
            activeDetailUrl = item.detailUrl
            detailVm.loadMovieDetail(item.detailUrl, forceRefresh = true) { movie ->
                val next = detailVm.episodeAfter(movie, item)
                if (next != null && activeDetailUrl == item.detailUrl && playerSession == null) {
                    playerSession = PlayerSession(movie, next.second, 0L)
                    detailVm.openEpisode(movie, next.second, next.first, forceWebViewMode)
                }
            }
        } else {
            val (movie, episode) = detailVm.resume(item, forceWebViewMode)
            playerSession = PlayerSession(movie, episode, item.positionMs)
        }
    }

    // Overlay screens (Player > Detail > Main 4-tab shell)
    val currentSession = playerSession
    if (currentSession != null) {
        val sessionSlug = Hh3dCatalogDefaults.sanitizeId(currentSession.movie.slug)
        // A resumed Phim starts from what Lịch sử knows and is completed once its page has loaded.
        val sessionMovie = (detailState as? UiState.Success)?.data
            ?.takeIf { Hh3dCatalogDefaults.sanitizeId(it.slug) == sessionSlug }
            ?: currentSession.movie
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = BgObsidian
        ) { innerPadding ->
            VideoPlayerScreen(
                movie = sessionMovie,
                currentEpisode = selectedEp ?: currentSession.episode,
                servers = servers,
                selectedServerIndex = selectedServerIdx,
                streamState = streamState,
                adBlockEnabled = preferences.adBlockEnabled,
                autoNextEpisode = preferences.autoNextEpisode,
                blockedAdsCount = blockedAdsCount,
                initialSeekMs = if ((selectedEp ?: currentSession.episode).watchUrl == currentSession.episode.watchUrl) currentSession.initialSeekMs else 0L,
                incognitoMode = incognitoMode,
                onToggleIncognito = { mainVm.toggleIncognitoMode() },
                onBack = { playerSession = null },
                onSelectEpisode = { nextEp ->
                    // The saved position belongs to the first opening only, not to coming back to that Tập.
                    playerSession = currentSession.copy(initialSeekMs = 0L)
                    detailVm.openEpisode(sessionMovie, nextEp, selectedServerIdx, forceWebViewMode)
                },
                onSelectServer = { idx ->
                    detailVm.switchServer(idx, sessionMovie, forceWebViewMode)
                },
                onForceWebView = {
                    detailVm.fallbackToWebView(selectedEp ?: currentSession.episode)
                },
                onAdBlocked = { detailVm.incrementBlockedAds() },
                onProgressTick = { episode, pos, dur, done ->
                    detailVm.persistProgress(
                        sessionMovie,
                        episode,
                        pos,
                        dur,
                        done
                    )
                },
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    val detailUrl = activeDetailUrl
    if (detailUrl != null) {
        val currentMovieDetail = (detailState as? UiState.Success)?.data
        val sanitizedSlug = currentMovieDetail?.let { Hh3dCatalogDefaults.sanitizeId(it.slug) }
        val isBookmarked = sanitizedSlug != null && bookmarks.any { it.slug == sanitizedSlug }
        val historyItem = sanitizedSlug?.let { slug -> history.firstOrNull { it.slug == slug } }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = BgObsidian
        ) { innerPadding ->
            MovieDetailScreen(
                detailState = detailState,
                isBookmarked = isBookmarked,
                historyItem = historyItem,
                onBack = { activeDetailUrl = null },
                onRetry = { detailVm.loadMovieDetail(detailUrl, forceRefresh = true) },
                onChangeSource = {
                    activeDetailUrl = null
                    showDomainSheet = true
                },
                onToggleBookmark = { movie ->
                    mainVm.toggleBookmark(detailVm.toMovieCard(movie))
                },
                onPlayEpisode = { movie, ep, serverIdx ->
                    val seek = historyItem?.takeIf { it.episodeSlug == ep.slug && !it.completed }?.positionMs ?: 0L
                    playerSession = PlayerSession(movie, ep, seek)
                    detailVm.openEpisode(movie, ep, serverIdx, forceWebViewMode)
                },
                onGenreClick = { slug ->
                    activeDetailUrl = null
                    currentTab = 2
                    mainVm.selectGenreFilter(slug)
                },
                onOpenRelated = { rel ->
                    activeDetailUrl = rel.detailUrl
                    detailVm.loadMovieDetail(rel.detailUrl, forceRefresh = true)
                },
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = BgObsidian,
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SurfaceLow,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        mainTabs.forEachIndexed { idx, tab ->
                            val selected = currentTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = AmberPrimary,
                                    indicatorColor = AmberPrimary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = SurfaceLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        mainTabs.forEachIndexed { idx, tab ->
                            val selected = currentTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = AmberPrimary,
                                    indicatorColor = AmberPrimary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    tabStates.SaveableStateProvider(currentTab) {
                    when (currentTab) {
                        0 -> HomeScreen(
                            homeState = homeState,
                            activeDomain = activeDomain,
                            history = history,
                            bookmarks = bookmarks,
                            isLoadingMore = isLoadingMoreHome,
                            incognitoMode = incognitoMode,
                            onToggleIncognito = { mainVm.toggleIncognitoMode() },
                            onOpenAccount = { showAccountSheet = true },
                            onRefresh = { mainVm.loadHome(forceRefresh = true) },
                            onOpenDomainSheet = { showDomainSheet = true },
                            onOpenSearch = { currentTab = 2 },
                            onOpenMovie = { movie ->
                                activeDetailUrl = movie.detailUrl
                                detailVm.loadMovieDetail(movie.detailUrl, forceRefresh = true)
                            },
                            onContinueHistory = continueWatching,
                            onToggleBookmark = { mainVm.toggleBookmark(it) },
                            onSeeAllStatus = { status ->
                                currentTab = 2
                                mainVm.selectStatusFilter(status)
                            },
                            onLoadMore = { mainVm.loadMoreHome() },
                            webSession = webSession,
                            playUpdateState = playUpdateState,
                            onStartPlayUpdate = {
                                if (!playUpdateHelper.launchUpdate(playUpdateLauncher)) {
                                    playUpdateHelper.openPlayStoreListing(context)
                                }
                            },
                            onCompletePlayUpdate = { playUpdateHelper.completeFlexibleUpdate() }
                        )

                        1 -> ScheduleScreen(
                            selectedDay = selectedDay,
                            scheduleState = scheduleState,
                            bookmarks = bookmarks,
                            onSelectDay = { mainVm.selectScheduleDay(it) },
                            onRefresh = { mainVm.loadSchedule(forceRefresh = true) },
                            onChangeSource = { showDomainSheet = true },
                            onOpenMovie = { movie ->
                                activeDetailUrl = movie.detailUrl
                                detailVm.loadMovieDetail(movie.detailUrl, forceRefresh = true)
                            },
                            onToggleBookmark = { mainVm.toggleBookmark(it) }
                        )

                        2 -> ExploreScreen(
                            searchQuery = searchQuery,
                            selectedStatusSlug = selectedStatusSlug,
                            selectedGenreSlug = selectedGenreSlug,
                            recentSearches = preferences.recentSearches,
                            moviesState = exploreMoviesState,
                            loadMoreState = exploreMore,
                            onLoadMore = { mainVm.loadMoreExplore() },
                            rankPeriod = rankPeriod,
                            rankingsState = rankingsState,
                            onSearchChange = { mainVm.onSearchQueryChanged(it) },
                            onSelectStatus = { mainVm.selectStatusFilter(it) },
                            onSelectGenre = { mainVm.selectGenreFilter(it) },
                            onClearFilters = { mainVm.clearExploreFilters() },
                            onClearRecentSearches = { mainVm.clearRecentSearches() },
                            onSelectRankPeriod = { mainVm.selectRankPeriod(it) },
                            onRetryExplore = { mainVm.loadExplore() },
                            onChangeSource = { showDomainSheet = true },
                            onOpenMovie = { movie ->
                                activeDetailUrl = movie.detailUrl
                                detailVm.loadMovieDetail(movie.detailUrl, forceRefresh = true)
                            }
                        )

                        else -> LibraryScreen(
                            bookmarksState = bookmarksState,
                            historyState = historyState,
                            latestEpisodes = latestEpisodes,
                            alertsEnabled = alertsEnabled,
                            alertsAllowed = alertsAllowed,
                            onSwitchAlerts = switchAlerts,
                            onOpenAlertSettings = { openNotificationSettings(context) },
                            domainsState = domainsState,
                            preferences = preferences,
                            activeDomain = activeDomain,
                            domainHealthMap = domainHealthMap,
                            incognitoMode = incognitoMode,
                            localHistoryCount = localHistoryCount,
                            onOpenMovie = { movie ->
                                activeDetailUrl = movie.detailUrl
                                detailVm.loadMovieDetail(movie.detailUrl, forceRefresh = true)
                            },
                            onContinueHistory = continueWatching,
                            onRemoveBookmark = { mainVm.removeBookmark(it) },
                            onRemoveHistory = { mainVm.removeHistory(it) },
                            onClearAllHistory = { mainVm.clearAllHistory() },
                            onChangeSource = { showChangeSource = true },
                            onCheckDomain = { mainVm.checkDomain(it) },
                            onSwitchDomain = { mainVm.changeSource(it) },
                            onDeleteDomain = { mainVm.deleteDomainMirror(it) },
                            onUpdatePreferences = { mainVm.updatePreferences(it) },
                            onToggleIncognito = { enabled -> mainVm.setIncognitoMode(enabled) },
                            onExportBackup = triggerExportBackup,
                            onImportBackup = triggerImportBackup,
                            onExploreNow = { currentTab = 2 },
                            onRetrySync = { mainVm.retryCloudSync() },
                            webSession = webSession,
                            onOpenWebAuth = {
                                mainVm.clearWebAuthError()
                                showWebAuthSheet = true
                            },
                            onLogoutAccount = logoutUnifiedAccount,
                            playUpdateState = playUpdateState,
                            onCheckPlayUpdate = { playUpdateHelper.checkForUpdates(silent = false) },
                            onStartPlayUpdate = {
                                if (!playUpdateHelper.launchUpdate(playUpdateLauncher)) {
                                    playUpdateHelper.openPlayStoreListing(context)
                                }
                            },
                            onCompletePlayUpdate = { playUpdateHelper.completeFlexibleUpdate() },
                            onOpenPlayLibrary = { playUpdateHelper.openPlayStoreListing(context) }
                        )
                    }
                    }
                }
            }
        }
    }

    // Quick source switcher
    if (showDomainSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDomainSheet = false },
            containerColor = SurfaceLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Chọn nguồn", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Khi trang đổi tên miền, nhập địa chỉ mới để tiếp tục xem.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        showDomainSheet = false
                        showChangeSource = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sheet_enter_source_button")
                ) {
                    Text("Nhập tên miền mới", fontWeight = FontWeight.Bold)
                }

                domains.forEach { dom ->
                    val isActive = Hh3dCatalogDefaults.normalizeOrigin(dom.baseUrl) ==
                        Hh3dCatalogDefaults.normalizeOrigin(activeDomain)
                    Surface(
                        onClick = {
                            mainVm.changeSource(dom.baseUrl)
                            showDomainSheet = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, if (isActive) AmberPrimary else GlassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.Language,
                                contentDescription = null,
                                tint = if (isActive) AmberPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dom.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    dom.baseUrl,
                                    style = MonoMetricStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                            if (isActive) {
                                Text("Đang dùng", style = MaterialTheme.typography.labelMedium, color = AmberPrimary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChangeSource) {
        val closeDialog = {
            mainVm.clearSourceChangeError()
            showChangeSource = false
        }
        ChangeSourceDialog(
            isChecking = sourceChange.isChecking,
            error = sourceChange.error,
            onSubmit = { address -> mainVm.changeSource(address, onChanged = closeDialog) },
            onDismiss = { if (!sourceChange.isChecking) closeDialog() }
        )
    }

    reloginPrompt?.let { prompt ->
        ReloginDialog(
            host = SourceAddress.hostOf(prompt.origin),
            username = prompt.username,
            onConfirm = { mainVm.confirmRelogin() },
            onDismiss = { mainVm.dismissRelogin() }
        )
    }

    if (showAccountSheet) {
        AccountManagementSheet(
            bookmarkCount = bookmarks.size,
            historyCount = history.size,
            localHistoryCount = localHistoryCount,
            activeDomain = activeDomain,
            incognitoMode = incognitoMode,
            webSession = webSession,
            onDismiss = { showAccountSheet = false },
            onToggleIncognito = { enabled -> mainVm.setIncognitoMode(enabled) },
            onOpenWebAuth = {
                mainVm.clearWebAuthError()
                showWebAuthSheet = true
            },
            onLogoutAccount = logoutUnifiedAccount,
            onRetrySync = { mainVm.retryCloudSync() },
            onExportBackup = triggerExportBackup,
            onImportBackup = triggerImportBackup,
            onOpenLibrary = { currentTab = 3 },
            onOpenDomainSheet = { showDomainSheet = true },
            onClearAllHistory = { mainVm.clearAllHistory() },
            playUpdateState = playUpdateState,
            onCheckPlayUpdate = { playUpdateHelper.checkForUpdates(silent = false) },
            onStartPlayUpdate = {
                if (!playUpdateHelper.launchUpdate(playUpdateLauncher)) {
                    playUpdateHelper.openPlayStoreListing(context)
                }
            },
            onCompletePlayUpdate = { playUpdateHelper.completeFlexibleUpdate() },
            onOpenPlayLibrary = { playUpdateHelper.openPlayStoreListing(context) }
        )
    }

    if (showWebAuthSheet) {
        Hh3dWebAuthSheet(
            activeDomain = activeDomain,
            isLoading = isWebAuthLoading,
            errorMessage = webAuthError,
            onDismiss = {
                mainVm.clearWebAuthError()
                showWebAuthSheet = false
            },
            onPasswordLogin = { username, password, remember ->
                mainVm.loginWebWithPassword(activeDomain, username, password, remember) {
                    showWebAuthSheet = false
                }
            },
            onWebViewCookiesCaptured = { origin, cookieHeader ->
                mainVm.completeWebViewAuth(origin, cookieHeader) {
                    showWebAuthSheet = false
                }
            },
            onResolveGoogleOAuthUrl = { origin ->
                networkClient.resolveGoogleOAuthUrl(origin)
            }
        )
    }
}

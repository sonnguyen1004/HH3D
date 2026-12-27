package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Hh3dHybridUserDataSource
import com.example.data.alerts.NewEpisodeAlerts
import com.example.data.local.LocalBackupManager
import com.example.data.local.LocalRoomDataSource
import com.example.data.model.BookmarkEntity
import com.example.data.model.DomainCheckResult
import com.example.data.model.DomainMirrorEntity
import com.example.data.model.Hh3dCatalogDefaults
import com.example.data.model.HomeFeed
import com.example.data.model.Library
import com.example.data.model.MovieCard
import com.example.data.model.PlayerMode
import com.example.data.model.RankPeriod
import com.example.data.model.ScheduleDay
import com.example.data.model.SourceAddress
import com.example.data.model.SourceMovedException
import com.example.data.model.UiState
import com.example.data.model.UserPreferencesEntity
import com.example.data.model.WatchHistoryEntity
import com.example.data.preferences.LocalPrefsStore
import com.example.data.scraper.Hh3dRepository
import com.example.data.scraper.LoadMoreState
import com.example.data.scraper.MoviePager
import com.example.data.web.Hh3dWebSessionStore
import com.example.data.web.Hh3dWebSyncClient
import com.example.data.web.SavedLogin
import com.example.data.web.SavedLoginStore
import com.example.data.web.WebAccountSession
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Progress of the "Đổi nguồn" form. */
data class SourceChangeState(val isChecking: Boolean = false, val error: String? = null)

/** Asks before the saved password is sent to a source it has not been used on. */
data class ReloginPrompt(val origin: String, val username: String)

@OptIn(ExperimentalCoroutinesApi::class)
class MainAppViewModel(
    private val userRepo: Hh3dHybridUserDataSource,
    val hh3dRepo: Hh3dRepository,
    private val prefsStore: LocalPrefsStore,
    private val webSessionStore: Hh3dWebSessionStore,
    private val webSyncClient: Hh3dWebSyncClient,
    private val localRoomSource: LocalRoomDataSource,
    private val savedLoginStore: SavedLoginStore,
    private val newEpisodeAlerts: NewEpisodeAlerts
) : ViewModel() {

    val newEpisodeAlertsEnabled: StateFlow<Boolean> = newEpisodeAlerts.enabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val syncRetryTrigger = MutableStateFlow(0)

    val incognitoModeState: StateFlow<Boolean> = prefsStore.incognitoModeFlow
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val webSessionState: StateFlow<WebAccountSession> = webSessionStore.sessionFlow
        .catch { emit(WebAccountSession()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WebAccountSession())

    private val _isWebAuthLoading = MutableStateFlow(false)
    val isWebAuthLoading: StateFlow<Boolean> = _isWebAuthLoading.asStateFlow()

    private val _webAuthError = MutableStateFlow<String?>(null)
    val webAuthError: StateFlow<String?> = _webAuthError.asStateFlow()

    val localHistoryCount: StateFlow<Int> = localRoomSource.observeHistory()
        .map { it.size }
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val localBookmarkCount: StateFlow<Int> = localRoomSource.observeBookmarks()
        .map { it.size }
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    // --- Cloud-Synced User Streams (Two-Tier Flow Unwrapping + Manual Retry) ---
    val bookmarksState: StateFlow<UiState<List<BookmarkEntity>>> = syncRetryTrigger
        .flatMapLatest {
            userRepo.observeBookmarks()
                .map<List<BookmarkEntity>, UiState<List<BookmarkEntity>>> { UiState.Success(it) }
                .catch { err ->
                    val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null && err is CancellationException) throw err
                    emit(UiState.Error((fs ?: err).message ?: "Không thể tải danh sách theo dõi."))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val historyState: StateFlow<UiState<List<WatchHistoryEntity>>> = syncRetryTrigger
        .flatMapLatest {
            userRepo.observeHistory()
                .map<List<WatchHistoryEntity>, UiState<List<WatchHistoryEntity>>> { UiState.Success(it) }
                .catch { err ->
                    val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null && err is CancellationException) throw err
                    emit(UiState.Error((fs ?: err).message ?: "Không thể tải lịch sử xem."))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val domainsState: StateFlow<UiState<List<DomainMirrorEntity>>> = syncRetryTrigger
        .flatMapLatest {
            userRepo.observeDomains()
                .map<List<DomainMirrorEntity>, UiState<List<DomainMirrorEntity>>> { UiState.Success(it) }
                .catch { err ->
                    val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null && err is CancellationException) throw err
                    emit(UiState.Error((fs ?: err).message ?: "Không thể tải danh sách tên miền."))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val preferencesState: StateFlow<UserPreferencesEntity> = syncRetryTrigger
        .flatMapLatest {
            userRepo.observePreferences()
                .catch { err ->
                    val fs = generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null && err is CancellationException) throw err
                    emit(UserPreferencesEntity())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserPreferencesEntity())

    // --- Live Domain Status ---
    val activeDomain: StateFlow<String> = hh3dRepo.activeDomain

    private val _domainHealthMap = MutableStateFlow<Map<String, DomainCheckResult>>(emptyMap())
    val domainHealthMap: StateFlow<Map<String, DomainCheckResult>> = _domainHealthMap.asStateFlow()

    private val _sourceChange = MutableStateFlow(SourceChangeState())
    val sourceChange: StateFlow<SourceChangeState> = _sourceChange.asStateFlow()

    private val _reloginPrompt = MutableStateFlow<ReloginPrompt?>(null)
    val reloginPrompt: StateFlow<ReloginPrompt?> = _reloginPrompt.asStateFlow()

    // --- Home Feed ---
    private val _homeState = MutableStateFlow<UiState<HomeFeed>>(UiState.Loading)
    val homeState: StateFlow<UiState<HomeFeed>> = _homeState.asStateFlow()

    private val _homeExtraPage = MutableStateFlow(1)
    private val _isLoadingMoreHome = MutableStateFlow(false)
    val isLoadingMoreHome: StateFlow<Boolean> = _isLoadingMoreHome.asStateFlow()

    // --- Schedule (CN -> T7) ---
    private val _selectedDay = MutableStateFlow(ScheduleDay.today())
    val selectedDay: StateFlow<ScheduleDay> = _selectedDay.asStateFlow()

    private val _scheduleState = MutableStateFlow<UiState<Map<ScheduleDay, List<MovieCard>>>>(UiState.Loading)
    val scheduleState: StateFlow<UiState<Map<ScheduleDay, List<MovieCard>>>> = _scheduleState.asStateFlow()

    // --- Explore, Filters & Rankings ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedStatusSlug = MutableStateFlow("all")
    val selectedStatusSlug: StateFlow<String> = _selectedStatusSlug.asStateFlow()

    private val _selectedGenreSlug = MutableStateFlow<String?>(null)
    val selectedGenreSlug: StateFlow<String?> = _selectedGenreSlug.asStateFlow()

    private val _exploreMoviesState = MutableStateFlow<UiState<List<MovieCard>>>(UiState.Loading)
    val exploreMoviesState: StateFlow<UiState<List<MovieCard>>> = _exploreMoviesState.asStateFlow()

    private val _rankPeriod = MutableStateFlow(RankPeriod.DAY)
    val rankPeriod: StateFlow<RankPeriod> = _rankPeriod.asStateFlow()

    private val _rankingsState = MutableStateFlow<UiState<List<MovieCard>>>(UiState.Loading)
    val rankingsState: StateFlow<UiState<List<MovieCard>>> = _rankingsState.asStateFlow()

    private val _exploreMore = MutableStateFlow(LoadMoreState.IDLE)
    val exploreMore: StateFlow<LoadMoreState> = _exploreMore.asStateFlow()

    /** Newest Tập per Phim, read from the lists already on hand. */
    val latestEpisodes: StateFlow<Map<String, String>> = combine(_homeState, _scheduleState) { home, schedule ->
        val feed = (home as? UiState.Success)?.data
        val week = (schedule as? UiState.Success)?.data
        Library.latestEpisodes(
            feed?.latestUpdates.orEmpty() + feed?.ongoingMovies.orEmpty() + week?.values.orEmpty().flatten()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    private var searchJob: Job? = null
    private var exploreJob: Job? = null
    private var explorePager: MoviePager? = null

    init {
        viewModelScope.launch { newEpisodeAlerts.ensureScheduled() }
        viewModelScope.launch {
            prefsStore.dropAutoDetectedSource()
            userRepo.ensureDefaultDomains()
            val source = prefsStore.getActiveDomain()
            hh3dRepo.syncInitialDomain(source)
            val session = webSessionStore.getSession()
            if (session.isConnected && session.cookieOrigin != source) {
                endWebSession()
            }
            webSyncClient.restoreSavedCookiesIfPresent()
            if (webSessionStore.getSession().isConnected) {
                launch { userRepo.refreshWebSync(force = true) }
            }
            loadHome(forceRefresh = true)
            loadSchedule(forceRefresh = false)
            loadExplore()
            loadRankings(_rankPeriod.value)
        }
    }

    fun loadHome(forceRefresh: Boolean = false) {
        if (!forceRefresh && _homeState.value is UiState.Success) return
        viewModelScope.launch {
            _homeState.value = UiState.Loading
            _homeExtraPage.value = 1
            hh3dRepo.fetchHomeFeed(page = 1)
                .onSuccess { feed ->
                    _homeState.value = UiState.Success(feed)
                }
                .onFailure { err ->
                    _homeState.value = UiState.Error(
                        message = err.localizedMessage ?: "Không thể kết nối tới nguồn phim.",
                        causeHint = "Nếu trang đã đổi tên miền, nhấn Đổi nguồn và nhập địa chỉ mới."
                    )
                }
        }
    }

    fun loadMoreHome() {
        val current = (_homeState.value as? UiState.Success)?.data ?: return
        if (_isLoadingMoreHome.value) return
        viewModelScope.launch {
            _isLoadingMoreHome.value = true
            val nextPage = _homeExtraPage.value + 1
            hh3dRepo.fetchHomeFeed(page = nextPage)
                .onSuccess { extra ->
                    _homeExtraPage.value = nextPage
                    val merged = (current.latestUpdates + extra.latestUpdates).distinctBy { it.slug }
                    _homeState.value = UiState.Success(current.copy(latestUpdates = merged))
                }
                .onFailure {
                    _toastEvents.emit("Không tải thêm được trang $nextPage.")
                }
            _isLoadingMoreHome.value = false
        }
    }

    fun selectScheduleDay(day: ScheduleDay) {
        _selectedDay.value = day
        if (_scheduleState.value !is UiState.Success) {
            loadSchedule(forceRefresh = false)
        }
    }

    fun loadSchedule(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _scheduleState.value = UiState.Loading
            hh3dRepo.fetchSchedule(forceRefresh = forceRefresh)
                .onSuccess { _scheduleState.value = UiState.Success(it) }
                .onFailure { err ->
                    _scheduleState.value = UiState.Error(
                        message = err.localizedMessage ?: "Không tải được lịch chiếu tuần.",
                        causeHint = "Kiểm tra kết nối, hoặc nhấn Đổi nguồn để nhập địa chỉ mới."
                    )
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400L)
            loadExplore()
            if (query.trim().length >= 2) {
                saveRecentSearch(query.trim())
            }
        }
    }

    fun selectStatusFilter(statusSlug: String) {
        _selectedStatusSlug.value = statusSlug
        _selectedGenreSlug.value = null
        loadExplore()
    }

    fun selectGenreFilter(genreSlug: String?) {
        _selectedGenreSlug.value = if (_selectedGenreSlug.value == genreSlug) null else genreSlug
        loadExplore()
    }

    fun clearExploreFilters() {
        _searchQuery.value = ""
        _selectedStatusSlug.value = "all"
        _selectedGenreSlug.value = null
        loadExplore()
    }

    fun loadExplore() {
        val query = _searchQuery.value.trim()
        val status = _selectedStatusSlug.value
        val genre = _selectedGenreSlug.value
        val pager = MoviePager { page ->
            if (query.isNotBlank()) hh3dRepo.searchMovies(query, page) else hh3dRepo.fetchByCategory(status, genre, page)
        }
        explorePager = pager
        exploreJob?.cancel()
        _exploreMoviesState.value = UiState.Loading
        _exploreMore.value = LoadMoreState.IDLE
        exploreJob = viewModelScope.launch {
            val result = pager.loadNext()
            // The list may have been changed while this one was on its way.
            if (explorePager !== pager) return@launch
            result
                .onSuccess {
                    _exploreMore.value = if (pager.reachedEnd) LoadMoreState.END else LoadMoreState.IDLE
                    _exploreMoviesState.value = UiState.Success(it)
                }
                .onFailure { err ->
                    _exploreMoviesState.value = UiState.Error(
                        message = err.localizedMessage ?: "Không thể tải danh sách phim.",
                        causeHint = "Hãy thử đổi tên miền nguồn hoặc kiểm tra lại từ khóa."
                    )
                }
        }
    }

    fun loadMoreExplore() {
        val pager = explorePager ?: return
        val canLoad = _exploreMore.value == LoadMoreState.IDLE || _exploreMore.value == LoadMoreState.FAILED
        if (!canLoad || _exploreMoviesState.value !is UiState.Success) return
        _exploreMore.value = LoadMoreState.LOADING
        exploreJob = viewModelScope.launch {
            val result = pager.loadNext()
            if (explorePager !== pager) return@launch
            result
                .onSuccess {
                    _exploreMoviesState.value = UiState.Success(it)
                    _exploreMore.value = if (pager.reachedEnd) LoadMoreState.END else LoadMoreState.IDLE
                }
                .onFailure { _exploreMore.value = LoadMoreState.FAILED }
        }
    }

    fun selectRankPeriod(period: RankPeriod) {
        _rankPeriod.value = period
        loadRankings(period)
    }

    fun loadRankings(period: RankPeriod) {
        viewModelScope.launch {
            _rankingsState.value = UiState.Loading
            hh3dRepo.fetchRankings(period)
                .onSuccess { _rankingsState.value = UiState.Success(it) }
                .onFailure { err ->
                    _rankingsState.value = UiState.Error(
                        message = err.localizedMessage ?: "Không tải được bảng xếp hạng."
                    )
                }
        }
    }

    // --- Bookmarks & History Actions ---
    fun toggleBookmark(movie: MovieCard) {
        val currentList = (bookmarksState.value as? UiState.Success)?.data.orEmpty()
        val slug = Hh3dCatalogDefaults.sanitizeId(movie.slug)
        val exists = currentList.any { it.slug == slug || it.id == slug }
        viewModelScope.launch {
            userRepo.toggleBookmark(movie, activeDomain.value, exists)
                .onSuccess { added ->
                    _toastEvents.emit(
                        if (added) "Đã thêm \"${movie.title}\" vào mục Theo dõi"
                        else "Đã bỏ theo dõi \"${movie.title}\""
                    )
                }
                .onFailure {
                    _toastEvents.emit("Không thể cập nhật danh sách theo dõi.")
                }
        }
    }

    fun removeBookmark(slug: String) {
        viewModelScope.launch {
            userRepo.removeBookmark(slug)
                .onSuccess { _toastEvents.emit("Đã xóa khỏi danh sách theo dõi.") }
                .onFailure { _toastEvents.emit("Xóa thất bại. Vui lòng thử lại.") }
        }
    }

    fun removeHistory(slug: String) {
        viewModelScope.launch {
            userRepo.removeHistoryItem(slug)
                .onSuccess { _toastEvents.emit("Đã xóa mục lịch sử xem.") }
                .onFailure { _toastEvents.emit("Xóa lịch sử thất bại.") }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            userRepo.clearAllHistory()
                .onSuccess { _toastEvents.emit("Đã xóa toàn bộ lịch sử xem.") }
                .onFailure { _toastEvents.emit("Không thể xóa lịch sử lúc này.") }
        }
    }

    // --- Source (entered by hand) ---
    fun checkDomain(url: String) {
        viewModelScope.launch {
            val res = hh3dRepo.checkDomainHealth(url)
            _domainHealthMap.value = _domainHealthMap.value + (url to res) + (res.url to res)
            _toastEvents.emit(res.message)
        }
    }

    fun clearSourceChangeError() {
        _sourceChange.value = SourceChangeState()
    }

    /** Checks the address the user entered and only then makes it the source. */
    fun changeSource(rawAddress: String, onChanged: () -> Unit = {}) {
        if (_sourceChange.value.isChecking) return
        viewModelScope.launch {
            _sourceChange.value = SourceChangeState(isChecking = true)
            val error = tryChangeSource(rawAddress)
            _sourceChange.value = SourceChangeState(error = error)
            if (error == null) onChanged() else _toastEvents.emit(error)
        }
    }

    /** Returns null when the source was changed, or the message to show. */
    private suspend fun tryChangeSource(rawAddress: String): String? {
        val entered = SourceAddress.parse(rawAddress).getOrElse { return it.message ?: "Tên miền không hợp lệ." }
        val check = hh3dRepo.checkDomainHealth(entered)
        _domainHealthMap.value = _domainHealthMap.value + (entered to check)
        val landed = check.resolvedUrl ?: entered
        if (!SourceAddress.isSameSite(landed, entered)) return SourceMovedException(landed).message
        if (!check.reachable) return "Không dùng được ${SourceAddress.hostOf(entered)}. ${check.message}"
        if (!check.looksLikeSource) {
            return "${SourceAddress.hostOf(entered)} không phải trang HH3D. Hãy kiểm tra lại tên miền."
        }
        // Same website under "www.": keep the form the site itself uses.
        val origin = SourceAddress.parse(landed).getOrElse { return it.message }

        val changed = origin != prefsStore.getActiveDomain()
        userRepo.upsertDomainMirror(SourceAddress.hostOf(origin), origin)
        hh3dRepo.switchDomain(origin)
        if (changed) offerRelogin(origin)
        _toastEvents.emit("Đang dùng nguồn ${SourceAddress.hostOf(origin)}")
        loadHome(forceRefresh = true)
        loadSchedule(forceRefresh = true)
        loadExplore()
        loadRankings(_rankPeriod.value)
        return null
    }

    /** The old session belongs to the old source, so it ends here; the saved password waits for a yes. */
    private suspend fun offerRelogin(origin: String) {
        val hadSession = webSessionStore.getSession().isConnected
        endWebSession()
        val saved = savedLoginStore.load()
        when {
            saved != null -> _reloginPrompt.value = ReloginPrompt(origin, saved.username)
            hadSession -> _toastEvents.emit("Hãy đăng nhập lại trên nguồn mới.")
        }
    }

    private suspend fun endWebSession() {
        webSyncClient.logout()
        userRepo.resetWebCache()
    }

    fun dismissRelogin() {
        _reloginPrompt.value = null
    }

    fun confirmRelogin() {
        val prompt = _reloginPrompt.value ?: return
        _reloginPrompt.value = null
        viewModelScope.launch {
            val saved = savedLoginStore.load() ?: return@launch
            webSyncClient.loginWithPassword(prompt.origin, saved.username, saved.password)
                .onSuccess { session ->
                    userRepo.refreshWebSync(force = true)
                    _toastEvents.emit("Đã đăng nhập lại: ${session.username}")
                }
                .onFailure { err ->
                    _toastEvents.emit(err.localizedMessage ?: "Đăng nhập lại thất bại.")
                }
        }
    }

    fun deleteDomainMirror(docId: String) {
        viewModelScope.launch {
            userRepo.deleteDomainMirror(docId)
                .onSuccess { _toastEvents.emit("Đã xóa tên miền.") }
                .onFailure { _toastEvents.emit("Không thể xóa tên miền.") }
        }
    }

    fun updatePreferences(transform: (UserPreferencesEntity) -> UserPreferencesEntity) {
        viewModelScope.launch {
            val updated = transform(preferencesState.value)
            prefsStore.updateSettings(
                adBlockEnabled = updated.adBlockEnabled,
                autoNextEpisode = updated.autoNextEpisode,
                preferDubbed = updated.preferDubbed,
                playerMode = PlayerMode.fromRaw(updated.playerMode)
            )
            userRepo.savePreferences(updated)
                .onFailure { err ->
                    _toastEvents.emit("Không đồng bộ được cài đặt: ${err.localizedMessage ?: "Lỗi kết nối."}")
                }
        }
    }

    private fun saveRecentSearch(keyword: String) {
        val current = preferencesState.value.recentSearches
        val next = (listOf(keyword) + current.filterNot { it.equals(keyword, true) }).take(15)
        updatePreferences { it.copy(recentSearches = next) }
    }

    fun clearRecentSearches() {
        updatePreferences { it.copy(recentSearches = emptyList()) }
    }

    fun clearWebAuthError() {
        _webAuthError.value = null
    }

    fun loginWebWithPassword(
        origin: String,
        username: String,
        password: String,
        remember: Boolean,
        onSuccess: () -> Unit
    ) {
        if (_isWebAuthLoading.value) return
        viewModelScope.launch {
            _isWebAuthLoading.value = true
            _webAuthError.value = null
            webSyncClient.loginWithPassword(Hh3dCatalogDefaults.normalizeOrigin(origin), username, password)
                .onSuccess { session ->
                    // Saving is a convenience: a phone without a working keystore still signs in.
                    runCatching {
                        if (remember) savedLoginStore.save(SavedLogin(username.trim(), password)) else savedLoginStore.clear()
                    }.onFailure { _toastEvents.emit("Đã đăng nhập, nhưng máy không lưu được mật khẩu.") }
                    userRepo.refreshWebSync(force = true)
                    _toastEvents.emit("Đã kết nối tài khoản web ${session.username} • Đồng bộ 2 chiều.")
                    onSuccess()
                }
                .onFailure { err ->
                    _webAuthError.value = err.localizedMessage ?: "Đăng nhập web thất bại."
                }
            _isWebAuthLoading.value = false
        }
    }

    fun completeWebViewAuth(origin: String, cookieHeader: String, onSuccess: () -> Unit) {
        if (_isWebAuthLoading.value) return
        viewModelScope.launch {
            _isWebAuthLoading.value = true
            _webAuthError.value = null
            webSyncClient.completeWebViewLogin(origin, cookieHeader)
                .onSuccess { session ->
                    userRepo.refreshWebSync(force = true)
                    _toastEvents.emit("Đã đồng bộ lịch sử từ tài khoản ${session.username}.")
                    onSuccess()
                }
                .onFailure { err ->
                    _webAuthError.value = err.localizedMessage ?: "Không xác minh được phiên đăng nhập web."
                }
            _isWebAuthLoading.value = false
        }
    }

    fun setIncognitoMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setIncognitoMode(enabled)
            _toastEvents.emit(
                if (enabled) {
                    "Đã bật Chế độ xem ẩn danh (lưu riêng trên máy, không gửi lên web)"
                } else {
                    "Đã tắt Chế độ xem ẩn danh"
                }
            )
        }
    }

    fun setNewEpisodeAlerts(enabled: Boolean, allowedByPhone: Boolean = true) {
        viewModelScope.launch {
            newEpisodeAlerts.setEnabled(enabled)
            _toastEvents.emit(
                when {
                    !enabled -> "Đã tắt thông báo tập mới"
                    allowedByPhone -> "Đã bật thông báo tập mới"
                    else -> "Đã bật, nhưng điện thoại đang chặn thông báo của HH3D"
                }
            )
        }
    }

    fun toggleIncognitoMode() {
        setIncognitoMode(!incognitoModeState.value)
    }

    suspend fun buildBackupJson(): Pair<String, Int> {
        val localHistory = localRoomSource.readAllHistoryOnce()
        val localBookmarks = localRoomSource.readAllBookmarksOnce()
        val historyToSave = if (localHistory.isNotEmpty()) {
            localHistory
        } else {
            (historyState.value as? UiState.Success)?.data.orEmpty()
        }
        val bookmarksToSave = if (localBookmarks.isNotEmpty()) {
            localBookmarks
        } else {
            (bookmarksState.value as? UiState.Success)?.data.orEmpty()
        }
        return LocalBackupManager.encodeBackupJson(historyToSave, bookmarksToSave) to historyToSave.size
    }

    fun notifyBackupExportResult(result: Result<Int>) {
        viewModelScope.launch {
            result
                .onSuccess { count ->
                    _toastEvents.emit("Đã xuất file sao lưu ($count lịch sử xem).")
                }
                .onFailure { err ->
                    _toastEvents.emit(err.localizedMessage ?: "Không thể xuất file sao lưu.")
                }
        }
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            LocalBackupManager.decodeBackupJson(rawJson)
                .onSuccess { payload ->
                    localRoomSource.importBackupData(payload.history, payload.bookmarks)
                        .onSuccess { (hCount, bCount) ->
                            syncRetryTrigger.value += 1
                            _toastEvents.emit("Đã khôi phục $hCount lịch sử xem & $bCount phim theo dõi vào máy.")
                        }
                        .onFailure { err ->
                            _toastEvents.emit("Khôi phục thất bại: ${err.localizedMessage ?: "Lỗi ghi dữ liệu."}")
                        }
                }
                .onFailure {
                    _toastEvents.emit("File sao lưu không hợp lệ hoặc bị hỏng.")
                }
        }
    }

    fun logoutWebAccount() {
        viewModelScope.launch {
            savedLoginStore.clear()
            endWebSession()
            syncRetryTrigger.value += 1
            _toastEvents.emit("Đã đăng xuất và xóa mật khẩu đã lưu trên máy.")
        }
    }

    fun retryCloudSync() {
        syncRetryTrigger.value += 1
        viewModelScope.launch {
            userRepo.ensureDefaultDomains()
            if (webSessionStore.getSession().isConnected) {
                userRepo.refreshWebSync(force = true)
                    .onSuccess { _toastEvents.emit("Đã làm mới lịch sử & theo dõi từ hoathinh3d.si.") }
                    .onFailure { err ->
                        _toastEvents.emit(err.localizedMessage ?: "Không thể đồng bộ từ hoathinh3d.si.")
                    }
            } else {
                _toastEvents.emit("Đang dùng dữ liệu lưu trên thiết bị.")
            }
        }
    }
}

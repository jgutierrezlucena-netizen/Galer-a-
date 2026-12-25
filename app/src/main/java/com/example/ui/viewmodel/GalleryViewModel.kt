package com.example.ui.viewmodel

import android.app.Application
import android.content.IntentSender
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FavoriteEntity
import com.example.data.local.GalleryDatabase
import com.example.data.local.SettingsStore
import com.example.data.local.TrashedEntity
import com.example.data.features.DecryptedBackupData
import com.example.data.media.DemoMediaProvider
import com.example.data.media.GalleryAnalyzer
import com.example.data.media.MediaFormatUtils
import com.example.data.media.MediaStoreDataSource
import com.example.data.model.AlbumGroup
import com.example.data.model.AppLanguage
import com.example.data.model.AppScreen
import com.example.data.model.AppSettings
import com.example.data.model.CleanupSummary
import com.example.data.model.GalleryTab
import com.example.data.model.MediaItem
import com.example.data.model.PermissionStatus
import com.example.data.model.SearchFilter
import com.example.data.model.SmartAlbum
import com.example.data.model.SmartCategoryType
import com.example.data.model.ThemeMode
import com.example.data.model.ViewLayoutMode
import com.example.ui.i18n.stringsFor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class ViewerState(
    val items: List<MediaItem>,
    val initialIndex: Int,
)

data class GalleryUiState(
    val permissionStatus: PermissionStatus = PermissionStatus.Checking,
    val isLoading: Boolean = false,
    val isDemoMode: Boolean = false,
    val activeTab: GalleryTab = GalleryTab.PHOTOS,
    val currentScreen: AppScreen = AppScreen.Home,
    val layoutMode: ViewLayoutMode = ViewLayoutMode.GRID,
    val settings: AppSettings = AppSettings(),
    val allItems: List<MediaItem> = emptyList(),
    val trashedItems: List<MediaItem> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val smartAlbums: List<SmartAlbum> = emptyList(),
    val cleanupSummary: CleanupSummary = CleanupSummary(),
    val searchQuery: String = "",
    val searchFilter: SearchFilter = SearchFilter.ALL,
    val searchResults: List<MediaItem> = emptyList(),
    val viewerState: ViewerState? = null,
    val pendingIntentSender: IntentSender? = null,
) {
    val photoCount: Int get() = allItems.count { !it.isVideo }
    val videoCount: Int get() = allItems.count { it.isVideo }
    val totalSizeBytes: Long get() = allItems.sumOf { it.sizeBytes }
    val favoritesCount: Int get() = allItems.count { it.isFavorite }
}

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = GalleryDatabase.getInstance(application).galleryDao()
    private val settingsStore = SettingsStore(application)
    private val mediaStore = MediaStoreDataSource(application)

    private val rawMedia = MutableStateFlow<List<MediaItem>>(emptyList())
    private val demoMode = MutableStateFlow(false)
    private val permissionStatus = MutableStateFlow<PermissionStatus>(PermissionStatus.Checking)
    private val isLoading = MutableStateFlow(false)
    private val activeTab = MutableStateFlow(GalleryTab.PHOTOS)
    private val currentScreen = MutableStateFlow<AppScreen>(AppScreen.Home)
    private val overrideLayout = MutableStateFlow<ViewLayoutMode?>(null)
    private val searchQuery = MutableStateFlow("")
    private val searchFilter = MutableStateFlow(SearchFilter.ALL)
    private val viewerState = MutableStateFlow<ViewerState?>(null)

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private val _pendingPermanentDeleteIds = mutableListOf<String>()

    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            if (!demoMode.value &&
                (permissionStatus.value == PermissionStatus.Granted ||
                    permissionStatus.value == PermissionStatus.Partial)
            ) {
                refreshDeviceMedia()
            }
        }
    }

    init {
        registerMediaObserver()
        observeCombinedState()
    }

    private fun registerMediaObserver() {
        runCatching {
            val resolver = getApplication<Application>().contentResolver
            resolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, mediaObserver)
            resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, mediaObserver)
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { getApplication<Application>().contentResolver.unregisterContentObserver(mediaObserver) }
    }

    private data class NavigationSlice(
        val tab: GalleryTab,
        val screen: AppScreen,
        val layoutOverride: ViewLayoutMode?,
        val query: String,
        val filter: SearchFilter,
        val viewer: ViewerState?,
    )

    private data class DataSlice(
        val raw: List<MediaItem>,
        val favIds: Set<String>,
        val trashedMap: Map<String, Long>,
        val isDemo: Boolean,
        val perm: PermissionStatus,
        val loading: Boolean,
    )

    private fun observeCombinedState() {
        val navFlow = combine(
            combine(activeTab, currentScreen, overrideLayout, ::Triple),
            combine(searchQuery, searchFilter, viewerState, ::Triple),
        ) { (tab, screen, layout), (query, filter, viewer) ->
            NavigationSlice(tab, screen, layout, query, filter, viewer)
        }

        val dataFlow = combine(
            combine(rawMedia, dao.observeFavoriteIds(), dao.observeTrashedItems()) { raw, favs, trashed ->
                Triple(raw, favs.toSet(), trashed.associate { it.mediaId to it.trashedAtMillis })
            },
            combine(demoMode, permissionStatus, isLoading, ::Triple),
        ) { (raw, favIds, trashedMap), (isDemo, perm, loading) ->
            DataSlice(raw, favIds, trashedMap, isDemo, perm, loading)
        }

        viewModelScope.launch {
            combine(dataFlow, navFlow, settingsStore.settingsFlow) { data, nav, settings ->
                val strings = stringsFor(settings.language)
                val sourceList = if (data.isDemo) DemoMediaProvider.buildSampleItems() else data.raw

                val enriched = sourceList.map { item ->
                    val trashedAt = data.trashedMap[item.id]
                    item.copy(
                        isFavorite = item.id in data.favIds,
                        isTrashed = trashedAt != null,
                        trashedAtMillis = trashedAt ?: 0L,
                    )
                }

                val visible = enriched.filter { !it.isTrashed }
                val trashed = enriched.filter { it.isTrashed }.sortedByDescending { it.trashedAtMillis }

                val albums = GalleryAnalyzer.buildAlbums(visible, strings)
                val smartAlbums = GalleryAnalyzer.buildSmartAlbums(visible)
                val cleanup = GalleryAnalyzer.buildCleanupSummary(visible, strings)
                val results = filterAndSearch(visible, nav.query, nav.filter, strings)

                val syncedViewer = nav.viewer?.let { v ->
                    val updatedItems = v.items.mapNotNull { old ->
                        enriched.find { it.id == old.id }?.takeIf { !it.isTrashed || v.items.all { x -> x.isTrashed } }
                    }
                    if (updatedItems.isEmpty()) null
                    else ViewerState(updatedItems, v.initialIndex.coerceIn(0, updatedItems.lastIndex))
                }

                GalleryUiState(
                    permissionStatus = data.perm,
                    isLoading = data.loading,
                    isDemoMode = data.isDemo,
                    activeTab = nav.tab,
                    currentScreen = nav.screen,
                    layoutMode = nav.layoutOverride ?: settings.defaultLayout,
                    settings = settings,
                    allItems = visible,
                    trashedItems = trashed,
                    albums = albums,
                    smartAlbums = smartAlbums,
                    cleanupSummary = cleanup,
                    searchQuery = nav.query,
                    searchFilter = nav.filter,
                    searchResults = results,
                    viewerState = syncedViewer,
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    private fun filterAndSearch(
        items: List<MediaItem>,
        rawQuery: String,
        filter: SearchFilter,
        strings: com.example.ui.i18n.AppStrings,
    ): List<MediaItem> {
        val byFilter = when (filter) {
            SearchFilter.ALL -> items
            SearchFilter.PHOTOS -> items.filter { !it.isVideo }
            SearchFilter.VIDEOS -> items.filter { it.isVideo }
            SearchFilter.FAVORITES -> items.filter { it.isFavorite }
            SearchFilter.SCREENSHOTS -> items.filter { GalleryAnalyzer.isScreenshot(it) }
            SearchFilter.DOCUMENTS -> items.filter { GalleryAnalyzer.isDocument(it) }
        }
        val query = rawQuery.trim().lowercase(Locale.ROOT)
        if (query.isEmpty()) return byFilter

        return byFilter.filter { item ->
            val cat = GalleryAnalyzer.classifyFolder(item.bucketName, item.relativePath)
            val friendly = GalleryAnalyzer.friendlyFolderName(item.bucketName, cat, strings).lowercase(Locale.ROOT)
            val dateText = MediaFormatUtils.formatSearchableDate(item.dateTakenMillis)
            item.displayName.lowercase(Locale.ROOT).contains(query) ||
                item.bucketName.lowercase(Locale.ROOT).contains(query) ||
                friendly.contains(query) ||
                dateText.contains(query)
        }
    }

    fun updatePermissionStatus(status: PermissionStatus) {
        permissionStatus.value = status
        if (status == PermissionStatus.Granted || status == PermissionStatus.Partial) {
            demoMode.value = false
            refreshDeviceMedia()
        }
    }

    fun refreshDeviceMedia() {
        viewModelScope.launch {
            isLoading.value = true
            val loaded = mediaStore.loadDeviceMedia()
            rawMedia.value = loaded
            isLoading.value = false
        }
    }

    fun enterDemoMode() {
        demoMode.value = true
        currentScreen.value = AppScreen.Home
    }

    fun exitDemoMode() {
        demoMode.value = false
        if (permissionStatus.value == PermissionStatus.Granted || permissionStatus.value == PermissionStatus.Partial) {
            refreshDeviceMedia()
        }
    }

    fun selectTab(tab: GalleryTab) {
        activeTab.value = tab
        currentScreen.value = AppScreen.Home
    }

    fun navigateTo(screen: AppScreen) {
        currentScreen.value = screen
    }

    fun navigateBack(): Boolean {
        return when {
            viewerState.value != null -> {
                viewerState.value = null
                true
            }
            currentScreen.value != AppScreen.Home -> {
                currentScreen.value = AppScreen.Home
                true
            }
            else -> false
        }
    }

    fun toggleLayoutMode() {
        val current = _uiState.value.layoutMode
        overrideLayout.value = if (current == ViewLayoutMode.GRID) ViewLayoutMode.LIST else ViewLayoutMode.GRID
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun updateSearchFilter(filter: SearchFilter) {
        searchFilter.value = filter
    }

    fun openViewer(items: List<MediaItem>, index: Int) {
        if (items.isEmpty()) return
        viewerState.value = ViewerState(items, index.coerceIn(0, items.lastIndex))
    }

    fun closeViewer() {
        viewerState.value = null
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            val strings = stringsFor(_uiState.value.settings.language)
            if (item.isFavorite) {
                dao.deleteFavorite(item.id)
                _toastEvents.emit(strings.toastRemovedFavorite)
            } else {
                dao.insertFavorite(FavoriteEntity(item.id))
                _toastEvents.emit(strings.toastAddedFavorite)
            }
        }
    }

    fun moveToTrash(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val strings = stringsFor(_uiState.value.settings.language)
            val now = System.currentTimeMillis()
            dao.insertTrashed(items.map { TrashedEntity(it.id, now) })
            val msg = if (items.size == 1) strings.toastMovedToTrash else strings.cleanupMovedToast(items.size)
            _toastEvents.emit(msg)
        }
    }

    fun restoreFromTrash(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val strings = stringsFor(_uiState.value.settings.language)
            dao.restoreTrashed(items.map { it.id })
            _toastEvents.emit(strings.toastRestored)
        }
    }

    /**
     * On Android 11+ (API 30+), creates a system MediaStore delete confirmation IntentSender
     * for real media items so scoped storage deletion complies fully with Android 11–15.
     */
    fun buildDeleteIntentSender(items: List<MediaItem>): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val realUris = items.filter { !it.isDemo }.mapNotNull { it.uri }
        if (realUris.isEmpty()) return null
        _pendingPermanentDeleteIds.clear()
        _pendingPermanentDeleteIds.addAll(items.map { it.id })
        return runCatching {
            MediaStore.createDeleteRequest(
                getApplication<Application>().contentResolver,
                realUris,
            ).intentSender
        }.getOrNull()
    }

    fun onSystemDeleteConfirmed(granted: Boolean) {
        if (!granted) {
            _pendingPermanentDeleteIds.clear()
            return
        }
        viewModelScope.launch {
            val strings = stringsFor(_uiState.value.settings.language)
            val ids = _pendingPermanentDeleteIds.toList()
            _pendingPermanentDeleteIds.clear()
            ids.forEach { dao.removeTrashedById(it) }
            refreshDeviceMedia()
            _toastEvents.emit(strings.toastDeleted)
        }
    }

    fun deletePermanentlyDirect(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val strings = stringsFor(_uiState.value.settings.language)
            val realItems = items.filter { !it.isDemo }
            if (realItems.isNotEmpty()) {
                mediaStore.deletePermanently(realItems)
            }
            items.forEach { dao.removeTrashedById(it.id) }
            if (!demoMode.value) {
                refreshDeviceMedia()
            }
            _toastEvents.emit(strings.toastDeleted)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDynamicColor(enabled) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsStore.setLanguage(language) }
    }

    fun setDefaultLayout(layout: ViewLayoutMode) {
        overrideLayout.value = null
        viewModelScope.launch { settingsStore.setDefaultLayout(layout) }
    }

    fun setGithubRepo(repo: String) {
        viewModelScope.launch { settingsStore.setGithubRepo(repo) }
    }

    fun setStripExifOnShare(strip: Boolean) {
        viewModelScope.launch { settingsStore.setStripExifOnShare(strip) }
    }

    fun setHiddenBuckets(buckets: Set<String>) {
        viewModelScope.launch { settingsStore.setHiddenBuckets(buckets) }
    }

    fun applyDecryptedBackup(data: DecryptedBackupData) {
        viewModelScope.launch {
            settingsStore.setThemeMode(data.settings.themeMode)
            settingsStore.setDynamicColor(data.settings.dynamicColor)
            settingsStore.setLanguage(data.settings.language)
            settingsStore.setDefaultLayout(data.settings.defaultLayout)
            settingsStore.setGithubRepo(data.settings.githubRepo)
            settingsStore.setStripExifOnShare(data.settings.stripExifOnShare)
            settingsStore.setHiddenBuckets(data.settings.hiddenAllPhotosBuckets)
            data.favoriteIds.forEach { dao.insertFavorite(FavoriteEntity(it)) }
            _toastEvents.emit("Respaldo restaurado correctamente")
        }
    }

    fun allBucketNames(): List<String> {
        return _uiState.value.allItems.map { it.bucketName }.distinct().sorted()
    }

    fun visibleFavoriteIds(): Set<String> {
        return _uiState.value.allItems.filter { it.isFavorite }.map { it.id }.toSet()
    }

    fun itemsForAlbumDetail(screen: AppScreen.AlbumDetail): List<MediaItem> {
        val state = _uiState.value
        return when {
            screen.isAllPhotos -> state.allItems
            screen.smartType != null -> {
                state.smartAlbums.find { it.type == screen.smartType }?.items ?: emptyList()
            }
            screen.isOthers -> {
                state.albums.find { it.isOthersContainer }?.items ?: emptyList()
            }
            else -> {
                state.albums.find { it.id == screen.id }?.items
                    ?: state.albums.flatMap { it.subAlbums }.find { it.id == screen.id }?.items
                    ?: emptyList()
            }
        }
    }

    fun subAlbumsForOthers(): List<AlbumGroup> {
        return _uiState.value.albums.find { it.isOthersContainer }?.subAlbums ?: emptyList()
    }

    fun smartCategoryTitle(type: SmartCategoryType): String {
        val strings = stringsFor(_uiState.value.settings.language)
        return when (type) {
            SmartCategoryType.DOCUMENTS -> strings.smartDocuments
            SmartCategoryType.SCREENSHOTS -> strings.smartScreenshots
            SmartCategoryType.VIDEOS -> strings.smartVideos
            SmartCategoryType.FAVORITES -> strings.smartFavorites
            SmartCategoryType.LARGE_FILES -> strings.smartLargeFiles
        }
    }
}

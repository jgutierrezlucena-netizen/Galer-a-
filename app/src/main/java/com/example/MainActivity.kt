package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.ImageLoader
import com.example.data.editor.PhotoEditorSnapshot
import com.example.data.features.BatchMediaEngine
import com.example.data.features.EncryptedBackupManager
import com.example.data.features.GitHubUpdater
import com.example.data.features.ReleaseUpdateInfo
import com.example.data.media.VideoThumbnailFetcher
import com.example.data.model.AppScreen
import com.example.data.model.GalleryTab
import com.example.data.model.MediaItem
import com.example.data.model.PermissionStatus
import com.example.data.model.SmartCategoryType
import com.example.data.model.ThemeMode
import com.example.ui.components.GridListToggleButton
import com.example.ui.editor.PhotoEditorScreen
import com.example.ui.editor.VideoEditorScreen
import com.example.ui.features.BatchToolsScreen
import com.example.ui.features.CollageMakerScreen
import com.example.ui.features.DocumentScannerScreen
import com.example.ui.features.EncryptedBackupPasswordDialog
import com.example.ui.features.HiddenFoldersDialog
import com.example.ui.features.MapViewScreen
import com.example.ui.features.SlideshowScreen
import com.example.ui.features.UpdateAvailableDialog
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.AlbumsTabScreen
import com.example.ui.screens.CleanupScreen
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.MoreTabScreen
import com.example.ui.screens.PermissionScreen
import com.example.ui.screens.PhotosTabScreen
import com.example.ui.screens.SearchTabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.GalleryTheme
import com.example.ui.viewmodel.GalleryViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Configure Coil once with our lightweight native video frame fetcher
        val imageLoader = ImageLoader.Builder(applicationContext)
            .components {
                add(VideoThumbnailFetcher.Factory(applicationContext))
            }
            .crossfade(true)
            .build()
        Coil.setImageLoader(imageLoader)

        setContent {
            GalleryRootApp()
        }
    }
}

private fun requiredMediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun evaluateMediaPermission(context: Context): PermissionStatus {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            val images = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
            val videos = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            val partial = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
            when {
                images || videos -> PermissionStatus.Granted
                partial -> PermissionStatus.Partial
                else -> PermissionStatus.Denied
            }
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            val images = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
            val videos = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            if (images || videos) PermissionStatus.Granted else PermissionStatus.Denied
        }
        else -> {
            val legacy = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            if (legacy) PermissionStatus.Granted else PermissionStatus.Denied
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GalleryRootApp(viewModel: GalleryViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = remember(uiState.settings.language) { stringsFor(uiState.settings.language) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var editingItem by remember { mutableStateOf<MediaItem?>(null) }
    var copiedEditRecipe by remember { mutableStateOf<PhotoEditorSnapshot?>(null) }
    var cacheSizeBytes by remember { mutableLongStateOf(0L) }

    var updateInfo by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableFloatStateOf(0f) }
    var updateCancelled by remember { mutableStateOf(false) }
    var updateJob by remember { mutableStateOf<Job?>(null) }
    var startupUpdateChecked by remember { mutableStateOf(false) }

    var showHiddenFoldersDialog by remember { mutableStateOf(false) }
    var backupDialogMode by remember { mutableStateOf<Boolean?>(null) }
    var pendingBackupPassword by remember { mutableStateOf("") }

    fun checkForUpdates(manual: Boolean) {
        val repo = uiState.settings.githubRepo.ifBlank { GitHubUpdater.DEFAULT_GITHUB_REPO }
        if (repo.isBlank()) {
            if (manual) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Configura un repositorio de GitHub (owner/repo) en Ajustes")
                }
            }
            return
        }
        coroutineScope.launch {
            val result = GitHubUpdater.checkLatestRelease(repo)
            result.onSuccess { info ->
                if (info != null) {
                    updateInfo = info
                } else if (manual) {
                    snackbarHostState.showSnackbar("Ya tienes la versión más reciente (v${BuildConfig.VERSION_NAME})")
                }
            }.onFailure {
                if (manual) {
                    snackbarHostState.showSnackbar("No se pudo comprobar actualizaciones en GitHub")
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.updatePermissionStatus(evaluateMediaPermission(context))
    }

    val deleteSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.onSystemDeleteConfirmed(result.resultCode == Activity.RESULT_OK)
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val pwd = pendingBackupPassword
        pendingBackupPassword = ""
        if (uri != null && pwd.length >= 4) {
            coroutineScope.launch {
                val ok = EncryptedBackupManager.exportEncryptedBackup(
                    context = context,
                    destUri = uri,
                    password = pwd,
                    settings = uiState.settings,
                    favoriteIds = viewModel.visibleFavoriteIds(),
                )
                snackbarHostState.showSnackbar(
                    if (ok) "Respaldo cifrado AES-256 guardado" else "No se pudo exportar el respaldo",
                )
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val pwd = pendingBackupPassword
        pendingBackupPassword = ""
        if (uri != null && pwd.isNotBlank()) {
            coroutineScope.launch {
                val data = EncryptedBackupManager.importEncryptedBackup(context, uri, pwd)
                if (data != null) {
                    viewModel.applyDecryptedBackup(data)
                } else {
                    snackbarHostState.showSnackbar("Contraseña incorrecta o archivo inválido")
                }
            }
        }
    }

    val usbOtgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            val label = uri.lastPathSegment?.substringAfterLast(':') ?: "Almacenamiento externo"
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Carpeta USB OTG conectada: $label")
            }
        }
    }

    LaunchedEffect(Unit) {
        val currentStatus = evaluateMediaPermission(context)
        viewModel.updatePermissionStatus(currentStatus)
        cacheSizeBytes = BatchMediaEngine.computeCacheSizeBytes(context)
    }

    LaunchedEffect(uiState.currentScreen) {
        if (uiState.currentScreen == AppScreen.Settings) {
            cacheSizeBytes = BatchMediaEngine.computeCacheSizeBytes(context)
        }
    }

    LaunchedEffect(uiState.settings.githubRepo) {
        val repo = uiState.settings.githubRepo.ifBlank { GitHubUpdater.DEFAULT_GITHUB_REPO }
        if (!startupUpdateChecked && repo.isNotBlank()) {
            startupUpdateChecked = true
            checkForUpdates(manual = false)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val darkTheme = when (uiState.settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        GalleryTheme(
            darkTheme = darkTheme,
            dynamicColor = uiState.settings.dynamicColor,
        ) {
            val shouldShowPermission =
                uiState.permissionStatus == PermissionStatus.Denied && !uiState.isDemoMode

            if (shouldShowPermission) {
                PermissionScreen(
                    onRequestPermission = { permissionLauncher.launch(requiredMediaPermissions()) },
                    onExploreDemo = { viewModel.enterDemoMode() },
                )
                return@GalleryTheme
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when (val screen = uiState.currentScreen) {
                    is AppScreen.AlbumDetail -> {
                        val items = viewModel.itemsForAlbumDetail(screen)
                        val subAlbums = if (screen.isOthers) viewModel.subAlbumsForOthers() else emptyList()
                        AlbumDetailScreen(
                            title = if (screen.isAllPhotos) strings.allPhotos else screen.title,
                            items = items,
                            subAlbums = subAlbums,
                            layoutMode = uiState.layoutMode,
                            onToggleLayout = { viewModel.toggleLayoutMode() },
                            onOpenSubAlbum = { sub ->
                                viewModel.navigateTo(
                                    AppScreen.AlbumDetail(id = sub.id, title = sub.title),
                                )
                            },
                            onOpenMedia = { list, idx -> viewModel.openViewer(list, idx) },
                            onBack = { viewModel.navigateBack() },
                        )
                    }

                    AppScreen.Cleanup -> {
                        CleanupScreen(
                            summary = uiState.cleanupSummary,
                            onMoveSelectedToTrash = { viewModel.moveToTrash(it) },
                            onPreviewItem = { list, idx -> viewModel.openViewer(list, idx) },
                            onBack = { viewModel.navigateBack() },
                        )
                    }

                    AppScreen.Trash -> {
                        TrashScreen(
                            trashedItems = uiState.trashedItems,
                            onRestore = { viewModel.restoreFromTrash(it) },
                            onDeletePermanently = { itemsToDelete ->
                                val sender = viewModel.buildDeleteIntentSender(itemsToDelete)
                                if (sender != null) {
                                    deleteSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                } else {
                                    viewModel.deletePermanentlyDirect(itemsToDelete)
                                }
                            },
                            onBack = { viewModel.navigateBack() },
                        )
                    }

                    AppScreen.Settings -> {
                        SettingsScreen(
                            settings = uiState.settings,
                            trashedCount = uiState.trashedItems.size,
                            totalItemsCount = uiState.allItems.size,
                            totalSizeBytes = uiState.totalSizeBytes,
                            cacheSizeBytes = cacheSizeBytes,
                            onThemeModeChange = { viewModel.setThemeMode(it) },
                            onDynamicColorChange = { viewModel.setDynamicColor(it) },
                            onLanguageChange = { viewModel.setLanguage(it) },
                            onDefaultLayoutChange = { viewModel.setDefaultLayout(it) },
                            onGithubRepoChange = { viewModel.setGithubRepo(it) },
                            onCheckUpdates = { checkForUpdates(manual = true) },
                            onStripExifChange = { viewModel.setStripExifOnShare(it) },
                            onOpenHiddenFolders = { showHiddenFoldersDialog = true },
                            onExportBackup = { backupDialogMode = true },
                            onImportBackup = { backupDialogMode = false },
                            onClearCache = {
                                coroutineScope.launch {
                                    val ok = BatchMediaEngine.clearCache(context)
                                    cacheSizeBytes = BatchMediaEngine.computeCacheSizeBytes(context)
                                    snackbarHostState.showSnackbar(
                                        if (ok) "Caché limpiada correctamente" else "No se pudo limpiar la caché",
                                    )
                                }
                            },
                            onOpenTrash = { viewModel.navigateTo(AppScreen.Trash) },
                            onBack = { viewModel.navigateBack() },
                        )
                    }

                    AppScreen.MapView -> {
                        MapViewScreen(
                            items = uiState.allItems,
                            onOpenMedia = { list, idx -> viewModel.openViewer(list, idx) },
                            onBack = { viewModel.navigateBack() },
                        )
                    }

                    AppScreen.Slideshow -> {
                        SlideshowScreen(
                            items = uiState.allItems,
                            onClose = { viewModel.navigateBack() },
                        )
                    }

                    AppScreen.CollageMaker -> {
                        CollageMakerScreen(
                            galleryItems = uiState.allItems,
                            onSaved = { msg ->
                                viewModel.refreshDeviceMedia()
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { viewModel.navigateBack() },
                        )
                    }

                    AppScreen.DocumentScanner -> {
                        DocumentScannerScreen(
                            galleryItems = uiState.allItems,
                            onSaved = { msg ->
                                viewModel.refreshDeviceMedia()
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { viewModel.navigateBack() },
                        )
                    }

                    AppScreen.BatchTools -> {
                        BatchToolsScreen(
                            galleryItems = uiState.allItems,
                            copiedEditRecipe = copiedEditRecipe,
                            onFinished = { msg ->
                                viewModel.refreshDeviceMedia()
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onBack = { viewModel.navigateBack() },
                        )
                    }

                    AppScreen.Home -> {
                        var menuExpanded by remember { mutableStateOf(false) }

                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            topBar = {
                                val headerTitle = when (uiState.activeTab) {
                                    GalleryTab.PHOTOS -> strings.appName
                                    GalleryTab.ALBUMS -> strings.albumsTitle
                                    GalleryTab.SEARCH -> strings.tabSearch
                                    GalleryTab.MORE -> strings.tabMore
                                }
                                TopAppBar(
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.background,
                                    ),
                                    title = {
                                        Text(
                                            text = headerTitle,
                                            style = MaterialTheme.typography.headlineMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    actions = {
                                        if (uiState.activeTab != GalleryTab.MORE) {
                                            GridListToggleButton(
                                                mode = uiState.layoutMode,
                                                onToggle = { viewModel.toggleLayoutMode() },
                                            )
                                        }
                                        Box {
                                            IconButton(
                                                onClick = { menuExpanded = true },
                                                modifier = Modifier.testTag("header_menu_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreVert,
                                                    contentDescription = strings.actionMenu,
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = menuExpanded,
                                                onDismissRequest = { menuExpanded = false },
                                            ) {
                                                DropdownMenuItem(
                                                    leadingIcon = { Icon(Icons.Outlined.CleaningServices, contentDescription = null) },
                                                    text = { Text(strings.cleanupSuggestions) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        viewModel.navigateTo(AppScreen.Cleanup)
                                                    },
                                                )
                                                DropdownMenuItem(
                                                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                                    text = { Text(strings.trash) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        viewModel.navigateTo(AppScreen.Trash)
                                                    },
                                                )
                                                DropdownMenuItem(
                                                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                                    text = { Text(strings.actionRefresh) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        viewModel.refreshDeviceMedia()
                                                    },
                                                )
                                                DropdownMenuItem(
                                                    leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                                    text = { Text(strings.settings) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        viewModel.navigateTo(AppScreen.Settings)
                                                    },
                                                )
                                            }
                                        }
                                    },
                                )
                            },
                            bottomBar = {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp,
                                ) {
                                    NavigationBarItem(
                                        selected = uiState.activeTab == GalleryTab.PHOTOS,
                                        onClick = { viewModel.selectTab(GalleryTab.PHOTOS) },
                                        icon = {
                                            Icon(
                                                imageVector = if (uiState.activeTab == GalleryTab.PHOTOS) {
                                                    Icons.Rounded.PhotoLibrary
                                                } else {
                                                    Icons.Outlined.PhotoLibrary
                                                },
                                                contentDescription = strings.tabPhotos,
                                            )
                                        },
                                        label = { Text(strings.tabPhotos, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_photos"),
                                    )
                                    NavigationBarItem(
                                        selected = uiState.activeTab == GalleryTab.ALBUMS,
                                        onClick = { viewModel.selectTab(GalleryTab.ALBUMS) },
                                        icon = {
                                            Icon(
                                                imageVector = if (uiState.activeTab == GalleryTab.ALBUMS) {
                                                    Icons.Rounded.GridView
                                                } else {
                                                    Icons.Outlined.GridView
                                                },
                                                contentDescription = strings.tabAlbums,
                                            )
                                        },
                                        label = { Text(strings.tabAlbums, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_albums"),
                                    )
                                    NavigationBarItem(
                                        selected = uiState.activeTab == GalleryTab.SEARCH,
                                        onClick = { viewModel.selectTab(GalleryTab.SEARCH) },
                                        icon = {
                                            Icon(
                                                imageVector = if (uiState.activeTab == GalleryTab.SEARCH) {
                                                    Icons.Rounded.Search
                                                } else {
                                                    Icons.Outlined.Search
                                                },
                                                contentDescription = strings.tabSearch,
                                            )
                                        },
                                        label = { Text(strings.tabSearch, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_search"),
                                    )
                                    NavigationBarItem(
                                        selected = uiState.activeTab == GalleryTab.MORE,
                                        onClick = { viewModel.selectTab(GalleryTab.MORE) },
                                        icon = {
                                            Icon(
                                                imageVector = if (uiState.activeTab == GalleryTab.MORE) {
                                                    Icons.Rounded.CleaningServices
                                                } else {
                                                    Icons.Outlined.CleaningServices
                                                },
                                                contentDescription = strings.tabMore,
                                            )
                                        },
                                        label = { Text(strings.tabMore, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_more"),
                                    )
                                }
                            },
                        ) { innerPadding ->
                            AnimatedContent(
                                targetState = uiState.activeTab,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "gallery_tab_transition",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                            ) { tab ->
                                when (tab) {
                                    GalleryTab.PHOTOS -> PhotosTabScreen(
                                        uiState = uiState,
                                        onOpenAllPhotos = {
                                            viewModel.navigateTo(
                                                AppScreen.AlbumDetail(
                                                    id = "all_photos",
                                                    title = strings.allPhotos,
                                                    isAllPhotos = true,
                                                ),
                                            )
                                        },
                                        onOpenMedia = { list, idx -> viewModel.openViewer(list, idx) },
                                        onOpenMap = { viewModel.navigateTo(AppScreen.MapView) },
                                        onOpenSlideshow = { viewModel.navigateTo(AppScreen.Slideshow) },
                                        onOpenCollage = { viewModel.navigateTo(AppScreen.CollageMaker) },
                                        onOpenScanner = { viewModel.navigateTo(AppScreen.DocumentScanner) },
                                        onManagePartialAccess = {
                                            permissionLauncher.launch(requiredMediaPermissions())
                                        },
                                        onEnterDemo = { viewModel.enterDemoMode() },
                                        onExitDemo = { viewModel.exitDemoMode() },
                                    )

                                    GalleryTab.ALBUMS -> AlbumsTabScreen(
                                        uiState = uiState,
                                        onToggleLayout = { viewModel.toggleLayoutMode() },
                                        onOpenAllPhotos = {
                                            viewModel.navigateTo(
                                                AppScreen.AlbumDetail(
                                                    id = "all_photos",
                                                    title = strings.allPhotos,
                                                    isAllPhotos = true,
                                                ),
                                            )
                                        },
                                        onOpenAlbum = { album ->
                                            viewModel.navigateTo(
                                                AppScreen.AlbumDetail(
                                                    id = album.id,
                                                    title = album.title,
                                                    isOthers = album.isOthersContainer,
                                                ),
                                            )
                                        },
                                        onOpenSmartAlbum = { smart ->
                                            viewModel.navigateTo(
                                                AppScreen.AlbumDetail(
                                                    id = "smart_${smart.type.name}",
                                                    title = viewModel.smartCategoryTitle(smart.type),
                                                    smartType = smart.type,
                                                ),
                                            )
                                        },
                                        onEnterDemo = { viewModel.enterDemoMode() },
                                    )

                                    GalleryTab.SEARCH -> SearchTabScreen(
                                        uiState = uiState,
                                        onQueryChange = { viewModel.updateSearchQuery(it) },
                                        onFilterChange = { viewModel.updateSearchFilter(it) },
                                        onOpenMedia = { list, idx -> viewModel.openViewer(list, idx) },
                                    )

                                    GalleryTab.MORE -> MoreTabScreen(
                                        uiState = uiState,
                                        onOpenCleanup = { viewModel.navigateTo(AppScreen.Cleanup) },
                                        onOpenFavorites = {
                                            viewModel.navigateTo(
                                                AppScreen.AlbumDetail(
                                                    id = "smart_FAVORITES",
                                                    title = strings.smartFavorites,
                                                    smartType = SmartCategoryType.FAVORITES,
                                                ),
                                            )
                                        },
                                        onOpenMap = { viewModel.navigateTo(AppScreen.MapView) },
                                        onOpenSlideshow = { viewModel.navigateTo(AppScreen.Slideshow) },
                                        onOpenCollage = { viewModel.navigateTo(AppScreen.CollageMaker) },
                                        onOpenScanner = { viewModel.navigateTo(AppScreen.DocumentScanner) },
                                        onOpenBatchTools = { viewModel.navigateTo(AppScreen.BatchTools) },
                                        onOpenUsbOtg = { usbOtgLauncher.launch(null) },
                                        onOpenTrash = { viewModel.navigateTo(AppScreen.Trash) },
                                        onOpenSettings = { viewModel.navigateTo(AppScreen.Settings) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Full-screen immersive media viewer overlay
                uiState.viewerState?.let { viewer ->
                    MediaViewerScreen(
                        items = viewer.items,
                        initialIndex = viewer.initialIndex,
                        language = uiState.settings.language,
                        stripExifOnShare = uiState.settings.stripExifOnShare,
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onEdit = { editingItem = it },
                        onDeleteToTrash = { viewModel.moveToTrash(listOf(it)) },
                        onClose = { viewModel.closeViewer() },
                    )
                }

                // Pro Photo Editor or CapCut-style Video Editor overlay
                editingItem?.let { target ->
                    if (target.isVideo) {
                        VideoEditorScreen(
                            initialItem = target,
                            allGalleryItems = uiState.allItems,
                            onToast = { msg ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                viewModel.refreshDeviceMedia()
                            },
                            onClose = { editingItem = null },
                        )
                    } else {
                        PhotoEditorScreen(
                            item = target,
                            onCopyRecipe = { recipe ->
                                copiedEditRecipe = recipe
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Ajustes copiados para pegar por lotes")
                                }
                            },
                            onSaved = { msg ->
                                editingItem = null
                                viewModel.refreshDeviceMedia()
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onClose = { editingItem = null },
                        )
                    }
                }

                updateInfo?.let { info ->
                    UpdateAvailableDialog(
                        info = info,
                        isDownloading = isDownloadingUpdate,
                        progress = updateProgress,
                        onDownloadInstall = {
                            val url = info.apkDownloadUrl ?: return@UpdateAvailableDialog
                            isDownloadingUpdate = true
                            updateCancelled = false
                            updateProgress = 0f
                            updateJob = coroutineScope.launch {
                                val ok = GitHubUpdater.downloadAndInstallApk(
                                    context = context,
                                    downloadUrl = url,
                                    onProgress = { updateProgress = it },
                                    isCancelled = { updateCancelled },
                                )
                                isDownloadingUpdate = false
                                if (ok) {
                                    updateInfo = null
                                } else if (!updateCancelled) {
                                    snackbarHostState.showSnackbar("No se pudo descargar la actualización")
                                }
                            }
                        },
                        onCancelDownload = {
                            updateCancelled = true
                            updateJob?.cancel()
                            isDownloadingUpdate = false
                        },
                        onDismiss = { updateInfo = null },
                    )
                }

                if (showHiddenFoldersDialog) {
                    HiddenFoldersDialog(
                        allBucketNames = viewModel.allBucketNames(),
                        currentlyHidden = uiState.settings.hiddenAllPhotosBuckets,
                        onSave = { selected ->
                            viewModel.setHiddenBuckets(selected)
                            showHiddenFoldersDialog = false
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Carpetas ocultas actualizadas")
                            }
                        },
                        onDismiss = { showHiddenFoldersDialog = false },
                    )
                }

                backupDialogMode?.let { isExport ->
                    EncryptedBackupPasswordDialog(
                        isExport = isExport,
                        onConfirm = { password ->
                            pendingBackupPassword = password
                            backupDialogMode = null
                            if (isExport) {
                                backupExportLauncher.launch("galeria_respaldo.gbak")
                            } else {
                                backupImportLauncher.launch(arrayOf("*/*"))
                            }
                        },
                        onDismiss = { backupDialogMode = null },
                    )
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 84.dp),
                )
            }
        }
    }
}

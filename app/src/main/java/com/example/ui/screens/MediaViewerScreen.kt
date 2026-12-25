package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.media.MediaFormatUtils
import com.example.data.model.AppLanguage
import com.example.data.model.MediaItem
import com.example.ui.components.MediaShareUtils
import com.example.ui.components.MediaThumbnail
import com.example.ui.i18n.LocalStrings
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaViewerScreen(
    items: List<MediaItem>,
    initialIndex: Int,
    language: AppLanguage,
    stripExifOnShare: Boolean = false,
    onToggleFavorite: (MediaItem) -> Unit,
    onEdit: (MediaItem) -> Unit,
    onDeleteToTrash: (MediaItem) -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current

    BackHandler(onBack = onClose)

    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
        pageCount = { items.size },
    )
    var showChrome by remember { mutableStateOf(true) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var currentScale by remember { mutableFloatStateOf(1f) }

    val currentItem = items.getOrNull(pagerState.currentPage) ?: run {
        onClose()
        return
    }

    LaunchedEffect(pagerState.currentPage) {
        currentScale = 1f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(currentScale) {
                if (currentScale <= 1.05f) {
                    var totalDrag = 0f
                    detectVerticalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                        onDragEnd = {
                            if (totalDrag < -140f) {
                                showDetailsSheet = true
                            } else if (totalDrag > 160f) {
                                onClose()
                            }
                        },
                    )
                }
            },
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = currentScale <= 1.05f,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items[page]
            if (item.isVideo && item.uri != null) {
                IntegratedVideoPlayer(
                    uri = item.uri,
                    isActivePage = pagerState.currentPage == page,
                    onToggleChrome = { showChrome = !showChrome },
                )
            } else {
                ZoomablePhotoPage(
                    item = item,
                    onScaleChanged = { scale ->
                        if (pagerState.currentPage == page) {
                            currentScale = scale
                        }
                    },
                    onSingleTap = { showChrome = !showChrome },
                )
            }
        }

        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("viewer_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.actionBack,
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentItem.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = MediaFormatUtils.formatDetailDate(currentItem.dateTakenMillis, language),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                        )
                    }
                    IconButton(
                        onClick = { MediaShareUtils.openCastPicker(context) },
                        modifier = Modifier.testTag("viewer_cast_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cast,
                            contentDescription = "Enviar a TV",
                            tint = Color.White,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ViewerActionButton(
                        icon = if (currentItem.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = strings.actionFavorite,
                        tint = if (currentItem.isFavorite) Color(0xFFFF6B7A) else Color.White,
                        onClick = { onToggleFavorite(currentItem) },
                        testTag = "viewer_favorite_button",
                    )
                    ViewerActionButton(
                        icon = Icons.Rounded.Edit,
                        label = if (language == AppLanguage.ES) "Editar" else "Edit",
                        tint = Color.White,
                        onClick = { onEdit(currentItem) },
                        testTag = "viewer_edit_button",
                    )
                    ViewerActionButton(
                        icon = Icons.Rounded.Share,
                        label = strings.actionShare,
                        tint = Color.White,
                        onClick = { MediaShareUtils.shareMedia(context, currentItem, strings, stripExif = stripExifOnShare) },
                        testTag = "viewer_share_button",
                    )
                    ViewerActionButton(
                        icon = Icons.Rounded.Info,
                        label = strings.actionInfo,
                        tint = Color.White,
                        onClick = { showDetailsSheet = true },
                        testTag = "viewer_info_button",
                    )
                    ViewerActionButton(
                        icon = Icons.Rounded.DeleteOutline,
                        label = strings.actionDelete,
                        tint = Color.White,
                        onClick = { onDeleteToTrash(currentItem) },
                        testTag = "viewer_delete_button",
                    )
                }
            }
        }
    }

    if (showDetailsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDetailsSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = strings.detailsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                HorizontalDivider()
                DetailRow(strings.detailName, currentItem.displayName)
                DetailRow(strings.detailAlbum, currentItem.bucketName)
                DetailRow(strings.detailPath, currentItem.relativePath)
                DetailRow(strings.detailSize, MediaFormatUtils.formatSize(currentItem.sizeBytes))
                if (currentItem.width > 0 && currentItem.height > 0) {
                    DetailRow(strings.detailResolution, "${currentItem.width} × ${currentItem.height} px")
                }
                DetailRow(strings.detailType, currentItem.mimeType)
                if (currentItem.isVideo && currentItem.durationMillis > 0L) {
                    DetailRow(strings.detailDuration, MediaFormatUtils.formatDuration(currentItem.durationMillis))
                }
                DetailRow(strings.detailDate, MediaFormatUtils.formatDetailDate(currentItem.dateTakenMillis, language))
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ZoomablePhotoPage(
    item: MediaItem,
    onScaleChanged: (Float) -> Unit,
    onSingleTap: () -> Unit,
) {
    val context = LocalContext.current
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    val model = remember(item.id, item.uri, item.demoResId) {
        when {
            item.demoResId != null -> item.demoResId
            item.uri != null -> ImageRequest.Builder(context)
                .data(item.uri)
                .crossfade(true)
                .build()
            else -> null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        scale = if (scale > 1.2f) 1f else 2.5f
                        offset = Offset.Zero
                        onScaleChanged(scale)
                    },
                )
            }
            .pointerInput(item.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = newScale
                    offset = if (newScale > 1.05f) {
                        val maxOffset = (newScale - 1f) * 600f
                        Offset(
                            x = (offset.x + pan.x).coerceIn(-maxOffset, maxOffset),
                            y = (offset.y + pan.y).coerceIn(-maxOffset, maxOffset),
                        )
                    } else {
                        Offset.Zero
                    }
                    onScaleChanged(newScale)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = item.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    ),
            )
        } else {
            MediaThumbnail(
                item = item,
                showBadges = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun IntegratedVideoPlayer(
    uri: Uri,
    isActivePage: Boolean,
    onToggleChrome: () -> Unit,
) {
    val strings = LocalStrings.current
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var playbackError by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    var seekBadge by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isPlaying, isActivePage) {
        if (!isActivePage) {
            videoViewRef?.pause()
            isPlaying = false
        }
        while (isPlaying && isActivePage) {
            positionMs = videoViewRef?.currentPosition ?: positionMs
            delay(250L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onToggleChrome),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(uri)
                    setOnPreparedListener { mp ->
                        mediaPlayerRef = mp
                        durationMs = mp.duration.coerceAtLeast(1)
                        mp.isLooping = true
                        if (isActivePage) {
                            start()
                            isPlaying = true
                        }
                    }
                    setOnErrorListener { _, _, _ ->
                        playbackError = true
                        true
                    }
                    videoViewRef = this
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        // Hold left/right side gesture zones to rewind / fast-forward
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onToggleChrome() },
                            onLongPress = {
                                val target = ((videoViewRef?.currentPosition ?: 0) - 5000).coerceAtLeast(0)
                                videoViewRef?.seekTo(target)
                                positionMs = target
                                seekBadge = "⏪ -5s"
                            },
                            onDoubleTap = {
                                val target = ((videoViewRef?.currentPosition ?: 0) - 10000).coerceAtLeast(0)
                                videoViewRef?.seekTo(target)
                                positionMs = target
                                seekBadge = "⏪ -10s"
                            },
                        )
                    },
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onToggleChrome() },
                            onLongPress = {
                                val target = ((videoViewRef?.currentPosition ?: 0) + 5000).coerceAtMost(durationMs)
                                videoViewRef?.seekTo(target)
                                positionMs = target
                                seekBadge = "⏩ +5s"
                            },
                            onDoubleTap = {
                                val target = ((videoViewRef?.currentPosition ?: 0) + 10000).coerceAtMost(durationMs)
                                videoViewRef?.seekTo(target)
                                positionMs = target
                                seekBadge = "⏩ +10s"
                            },
                        )
                    },
            )
        }

        seekBadge?.let { badge ->
            LaunchedEffect(badge) {
                delay(750L)
                seekBadge = null
            }
            Text(
                text = badge,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        if (playbackError) {
            Text(
                text = strings.videoPlaybackError,
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable {
                        val vv = videoViewRef ?: return@clickable
                        if (vv.isPlaying) {
                            vv.pause()
                            isPlaying = false
                        } else {
                            vv.start()
                            isPlaying = true
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp),
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 86.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = MediaFormatUtils.formatDuration(positionMs.toLong()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
                Slider(
                    value = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                    onValueChange = { fraction ->
                        val target = (fraction * durationMs).toInt()
                        positionMs = target
                        videoViewRef?.seekTo(target)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                )
                Text(
                    text = MediaFormatUtils.formatDuration(durationMs.toLong()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        val vol = if (isMuted) 0f else 1f
                        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                    },
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewerActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.9f),
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

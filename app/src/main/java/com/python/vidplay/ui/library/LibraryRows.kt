package com.python.vidplay.ui.library

import android.view.KeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.python.vidplay.data.local.PlaybackProgressEntity
import com.python.vidplay.data.model.MediaFolder
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.ui.theme.AppIcons
import com.python.vidplay.ui.theme.tvFocusHighlight
import com.python.vidplay.util.FormatUtils

private const val NEW_BADGE_WINDOW_SEC = 7L * 24L * 3600L

/**
 * Draws a crisp, subtle vertical scrollbar thumb when a LazyColumn overflows.
 */
@Composable
fun Modifier.lazyListScrollbar(state: LazyListState): Modifier {
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    return this.drawWithContent {
        drawContent()
        val totalItems = state.layoutInfo.totalItemsCount
        val visibleItems = state.layoutInfo.visibleItemsInfo
        if (totalItems > 0 && visibleItems.isNotEmpty() && visibleItems.size < totalItems) {
            val firstIdx = state.firstVisibleItemIndex.toFloat()
            val viewportCount = visibleItems.size.toFloat()
            val proportion = (viewportCount / totalItems.toFloat()).coerceIn(0.06f, 1f)
            val thumbHeight = size.height * proportion
            val maxScroll = (totalItems - visibleItems.size).coerceAtLeast(1).toFloat()
            val fraction = (firstIdx / maxScroll).coerceIn(0f, 1f)
            val topY = fraction * (size.height - thumbHeight)
            val barWidth = 3.dp.toPx()
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(size.width - barWidth - 2.dp.toPx(), topY),
                size = Size(barWidth, thumbHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Renders a filename on a single line with middle truncation while keeping
 * its file extension (e.g. ".mp4", ".mkv") always visible on the right.
 */
@Composable
fun MiddleEllipsisFileName(
    displayName: String,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    val (base, ext) = remember(displayName) { FormatUtils.splitFileName(displayName) }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = base,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                lineHeight = 20.sp
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (ext.isNotEmpty()) {
            Text(
                text = ext,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 20.sp
                ),
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DenseVideoRow(
    item: MediaItem,
    progress: PlaybackProgressEntity?,
    isFavorite: Boolean,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlayAudioOnly: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToPrivate: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    onTrim: () -> Unit,
    onConvertMp3: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val watchedFraction = remember(progress, item.durationMs) {
        val dur = progress?.durationMs?.takeIf { it > 0L } ?: item.durationMs
        if (progress != null && dur > 0L && progress.positionMs >= 2000L) {
            (progress.positionMs.toFloat() / dur.toFloat()).coerceIn(0.02f, 1f)
        } else {
            0f
        }
    }
    val isPartlyWatched = watchedFraction in 0.02f..0.95f
    val isRecentlyAddedNew = remember(item.dateAddedSec, progress) {
        val nowSec = System.currentTimeMillis() / 1000L
        progress == null && item.dateAddedSec > 0L && (nowSec - item.dateAddedSec) in 0L..NEW_BADGE_WINDOW_SEC
    }

    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBg)
            .tvFocusHighlight()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyUp &&
                    (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_MENU)
                ) {
                    menuExpanded = true
                    true
                } else {
                    false
                }
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("video_row_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: sharp-edged 16:9 thumbnail filling ~40% of row width, flush to edges
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.40f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                MediaThumbnail(
                    item = item,
                    modifier = Modifier.fillMaxSize(),
                    shape = androidx.compose.ui.graphics.RectangleShape
                )

                if (isRecentlyAddedNew) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(2.dp)
                            )
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "NEW",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            ),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                if (isPartlyWatched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(watchedFraction)
                                .background(MaterialTheme.colorScheme.onSurface)
                        )
                    }
                }

                if (selectionMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                                else MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Right: filename (middle ellipsis), bottom compact duration + WxH resolution, far-right top 3-dot menu
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiddleEllipsisFileName(
                        displayName = item.displayName,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 2.dp)
                    )

                    if (!selectionMode) {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusHighlight(shape = RoundedCornerShape(24.dp))
                                    .testTag("row_menu_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options for ${item.displayName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            MediaRowOverflowMenu(
                                expanded = menuExpanded,
                                isFavorite = isFavorite,
                                onDismiss = { menuExpanded = false },
                                onPlay = { menuExpanded = false; onClick() },
                                onPlayAudioOnly = { menuExpanded = false; onPlayAudioOnly() },
                                onAddToPlaylist = { menuExpanded = false; onAddToPlaylist() },
                                onToggleFavorite = { menuExpanded = false; onToggleFavorite() },
                                onMoveToPrivate = { menuExpanded = false; onMoveToPrivate() },
                                onShare = { menuExpanded = false; onShare() },
                                onRename = { menuExpanded = false; onRename() },
                                onDelete = { menuExpanded = false; onDelete() },
                                onInfo = { menuExpanded = false; onInfo() },
                                onTrim = { menuExpanded = false; onTrim() },
                                onConvertMp3 = { menuExpanded = false; onConvertMp3() }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = FormatUtils.formatCompactDuration(item.durationMs),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = item.resolutionDimensions ?: item.extensionLabel.ifBlank { FormatUtils.formatFileSize(item.sizeBytes) },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
private fun MediaRowOverflowMenu(
    expanded: Boolean,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onPlayAudioOnly: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToPrivate: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    onTrim: () -> Unit,
    onConvertMp3: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        DropdownMenuItem(
            text = { Text("Play") },
            leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
            onClick = onPlay,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text("Play in background (audio only)") },
            leadingIcon = { Icon(AppIcons.Headphones, null) },
            onClick = onPlayAudioOnly,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text("Add to playlist") },
            leadingIcon = { Icon(AppIcons.PlaylistAdd, null) },
            onClick = onAddToPlaylist,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text(if (isFavorite) "Remove from favourites" else "Add to favourites") },
            leadingIcon = {
                Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null)
            },
            onClick = onToggleFavorite,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text("Move to private folder") },
            leadingIcon = { Icon(Icons.Rounded.Lock, null) },
            onClick = onMoveToPrivate,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text("Share") },
            leadingIcon = { Icon(Icons.Rounded.Share, null) },
            onClick = onShare,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
            onClick = onRename,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text("Trim video") },
            leadingIcon = { Icon(AppIcons.ContentCut, null) },
            onClick = onTrim,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text("Convert to MP3") },
            leadingIcon = { Icon(AppIcons.MusicNote, null) },
            onClick = onConvertMp3,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
            onClick = onDelete,
            modifier = Modifier.tvFocusHighlight()
        )
        DropdownMenuItem(
            text = { Text("Info") },
            leadingIcon = { Icon(Icons.Rounded.Info, null) },
            onClick = onInfo,
            modifier = Modifier.tvFocusHighlight()
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoGridTile(
    item: MediaItem,
    progress: PlaybackProgressEntity?,
    isFavorite: Boolean,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlayAudioOnly: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToPrivate: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    onTrim: () -> Unit,
    onConvertMp3: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val watchedFraction = remember(progress, item.durationMs) {
        val dur = progress?.durationMs?.takeIf { it > 0L } ?: item.durationMs
        if (progress != null && dur > 0L && progress.positionMs >= 2000L) {
            (progress.positionMs.toFloat() / dur.toFloat()).coerceIn(0.02f, 1f)
        } else 0f
    }
    val isPartlyWatched = watchedFraction in 0.02f..0.95f
    val isNew = remember(item.dateAddedSec, progress) {
        val nowSec = System.currentTimeMillis() / 1000L
        progress == null && item.dateAddedSec > 0L && (nowSec - item.dateAddedSec) in 0L..NEW_BADGE_WINDOW_SEC
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surface
            )
            .tvFocusHighlight()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(bottom = 6.dp)
            .testTag("video_grid_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            MediaThumbnail(
                item = item,
                modifier = Modifier.fillMaxSize(),
                shape = androidx.compose.ui.graphics.RectangleShape
            )
            if (isNew) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "NEW",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            if (isPartlyWatched) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(watchedFraction)
                            .background(MaterialTheme.colorScheme.onSurface)
                    )
                }
            }
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = AppIcons.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                MiddleEllipsisFileName(displayName = item.displayName)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = FormatUtils.formatCompactDuration(item.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = item.resolutionDimensions ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (!selectionMode) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    MediaRowOverflowMenu(
                        expanded = menuExpanded,
                        isFavorite = isFavorite,
                        onDismiss = { menuExpanded = false },
                        onPlay = { menuExpanded = false; onClick() },
                        onPlayAudioOnly = { menuExpanded = false; onPlayAudioOnly() },
                        onAddToPlaylist = { menuExpanded = false; onAddToPlaylist() },
                        onToggleFavorite = { menuExpanded = false; onToggleFavorite() },
                        onMoveToPrivate = { menuExpanded = false; onMoveToPrivate() },
                        onShare = { menuExpanded = false; onShare() },
                        onRename = { menuExpanded = false; onRename() },
                        onDelete = { menuExpanded = false; onDelete() },
                        onInfo = { menuExpanded = false; onInfo() },
                        onTrim = { menuExpanded = false; onTrim() },
                        onConvertMp3 = { menuExpanded = false; onConvertMp3() }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DenseFolderRow(
    folder: MediaFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .tvFocusHighlight()
            .combinedClickable(onClick = onClick)
            .testTag("folder_row_${folder.bucketId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 2x2 thumbnail collage or clean folder icon flush to edge
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.36f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val previews = folder.previewItems
                if (previews.size >= 2) {
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            MediaThumbnail(
                                item = previews[0],
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                shape = androidx.compose.ui.graphics.RectangleShape
                            )
                            Spacer(Modifier.width(1.dp))
                            MediaThumbnail(
                                item = previews[1],
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                shape = androidx.compose.ui.graphics.RectangleShape
                            )
                        }
                        if (previews.size >= 3) {
                            Spacer(Modifier.height(1.dp))
                            Row(Modifier.weight(1f).fillMaxWidth()) {
                                MediaThumbnail(
                                    item = previews[2],
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    shape = androidx.compose.ui.graphics.RectangleShape
                                )
                                Spacer(Modifier.width(1.dp))
                                if (previews.size >= 4) {
                                    MediaThumbnail(
                                        item = previews[3],
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        shape = androidx.compose.ui.graphics.RectangleShape
                                    )
                                } else {
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Icon(
                        imageVector = AppIcons.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${folder.itemCount} ${if (folder.itemCount == 1) "video" else "videos"}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatFileSize(folder.totalSizeBytes),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = "Open folder",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DenseAudioRow(
    item: MediaItem,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToPrivate: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit,
    onConvertMp3: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .tvFocusHighlight()
            .combinedClickable(onClick = onClick)
            .testTag("audio_row_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                MediaThumbnail(
                    item = item,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(4.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                MiddleEllipsisFileName(displayName = item.displayName)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.artist?.takeIf { it.isNotBlank() } ?: item.folderName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = FormatUtils.formatCompactDuration(item.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Audio options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    DropdownMenuItem(text = { Text("Play") }, leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) }, onClick = { menuExpanded = false; onClick() })
                    DropdownMenuItem(text = { Text("Add to playlist") }, leadingIcon = { Icon(AppIcons.PlaylistAdd, null) }, onClick = { menuExpanded = false; onAddToPlaylist() })
                    DropdownMenuItem(text = { Text(if (isFavorite) "Remove from favourites" else "Add to favourites") }, leadingIcon = { Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null) }, onClick = { menuExpanded = false; onToggleFavorite() })
                    DropdownMenuItem(text = { Text("Move to private folder") }, leadingIcon = { Icon(Icons.Rounded.Lock, null) }, onClick = { menuExpanded = false; onMoveToPrivate() })
                    DropdownMenuItem(text = { Text("Convert to MP3") }, leadingIcon = { Icon(AppIcons.MusicNote, null) }, onClick = { menuExpanded = false; onConvertMp3() })
                    DropdownMenuItem(text = { Text("Share") }, leadingIcon = { Icon(Icons.Rounded.Share, null) }, onClick = { menuExpanded = false; onShare() })
                    DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menuExpanded = false; onRename() })
                    DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) }, onClick = { menuExpanded = false; onDelete() })
                    DropdownMenuItem(text = { Text("Info") }, leadingIcon = { Icon(Icons.Rounded.Info, null) }, onClick = { menuExpanded = false; onInfo() })
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

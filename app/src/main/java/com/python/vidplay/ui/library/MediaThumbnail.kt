package com.python.vidplay.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.python.vidplay.VidPlayApplication
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.ui.theme.AppIcons

@Composable
fun MediaThumbnail(
    item: MediaItem,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape
) {
    val context = LocalContext.current
    val thumbnailManager = remember(context) {
        (context.applicationContext as VidPlayApplication).thumbnailManager
    }
    var bitmap by remember(item.uriString) {
        mutableStateOf<Bitmap?>(thumbnailManager.getCached(item.uriString))
    }
    var loadFailed by remember(item.uriString) { mutableStateOf(false) }

    LaunchedEffect(item.uriString) {
        if (bitmap == null) {
            val loaded = thumbnailManager.loadThumbnail(item)
            bitmap = loaded
            loadFailed = loaded == null
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = if (item.isAudio) AppIcons.AudioFile else AppIcons.Movie,
                contentDescription = null,
                tint = if (loadFailed) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                },
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

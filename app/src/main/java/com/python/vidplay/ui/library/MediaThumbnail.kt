package com.python.vidplay.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Movie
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.python.vidplay.VidPlayApplication
import com.python.vidplay.data.model.MediaItem
import com.python.vidplay.ui.theme.CyanContainer
import com.python.vidplay.ui.theme.CyanElectric
import com.python.vidplay.ui.theme.ObsidianSurfaceBright
import com.python.vidplay.ui.theme.VioletGlow

@Composable
fun MediaThumbnail(
    item: MediaItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val thumbnailManager = remember(context) {
        (context.applicationContext as VidPlayApplication).thumbnailManager
    }
    var bitmap by remember(item.uriString) {
        mutableStateOf<Bitmap?>(thumbnailManager.getCached(item.uriString))
    }

    LaunchedEffect(item.uriString) {
        if (bitmap == null) {
            bitmap = thumbnailManager.loadThumbnail(item)
        }
    }

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = if (item.isAudio) {
                    listOf(CyanContainer, ObsidianSurfaceBright)
                } else {
                    listOf(ObsidianSurfaceBright, MaterialTheme.colorScheme.surface)
                }
            )
        ),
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
                imageVector = if (item.isAudio) Icons.Rounded.AudioFile else Icons.Rounded.Movie,
                contentDescription = null,
                tint = if (item.isAudio) CyanElectric else VioletGlow.copy(alpha = 0.75f),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

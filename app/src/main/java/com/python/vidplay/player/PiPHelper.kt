package com.python.vidplay.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.annotation.RequiresApi
import com.python.vidplay.R

object PiPHelper {

    @RequiresApi(Build.VERSION_CODES.O)
    fun buildParams(
        context: Context,
        isPlaying: Boolean,
        videoWidth: Int,
        videoHeight: Int
    ): PictureInPictureParams {
        val ratio = if (videoWidth > 0 && videoHeight > 0) {
            val aspect = videoWidth.toFloat() / videoHeight.toFloat()
            when {
                aspect > 2.39f -> Rational(239, 100)
                aspect < 0.42f -> Rational(100, 239)
                else -> Rational(videoWidth, videoHeight)
            }
        } else {
            Rational(16, 9)
        }

        val toggleIntent = Intent(context, PlaybackService::class.java).apply {
            action = PlaybackService.ACTION_PLAY_PAUSE
        }
        val togglePendingIntent = PendingIntent.getService(
            context,
            301,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val iconRes = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val label = if (isPlaying) {
            context.getString(R.string.pip_action_pause)
        } else {
            context.getString(R.string.pip_action_play)
        }

        val playPauseAction = RemoteAction(
            Icon.createWithResource(context, iconRes),
            label,
            label,
            togglePendingIntent
        )

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .setActions(listOf(playPauseAction))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(isPlaying)
            builder.setSeamlessResizeEnabled(true)
        }

        return builder.build()
    }
}

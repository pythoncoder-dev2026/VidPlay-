package com.python.vidplay.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight inline Material-style vector icons so the app does NOT depend on
 * the massive `material-icons-extended` artifact.
 */
object AppIcons {

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    private fun ImageVector.Builder.filledPath(pathData: String) {
        val nodes = androidx.compose.ui.graphics.vector.PathParser().parsePathString(pathData).toNodes()
        addPath(pathData = nodes, fill = SolidColor(Color.Black))
    }

    val Sort: ImageVector by lazy {
        icon("Sort") {
            filledPath("M3,18h6v-2H3v2zM3,6v2h18V6H3zm0,7h12v-2H3v2z")
        }
    }

    val Folder: ImageVector by lazy {
        icon("Folder") {
            filledPath("M10,4H4c-1.1,0-1.99,0.9-1.99,2L2,18c0,1.1,0.9,2,2,2h16c1.1,0,2-0.9,2-2V8c0-1.1-0.9-2-2-2h-8l-2-2z")
        }
    }

    val FolderOpen: ImageVector by lazy {
        icon("FolderOpen") {
            filledPath("M20,6h-8l-2-2H4c-1.1,0-2,0.9-2,2v12c0,1.1,0.9,2,2,2h16c1.1,0,2-0.9,2-2V8c0-1.1-0.9-2-2-2zm0,12H4V8h16v10z")
        }
    }

    val FolderOff: ImageVector by lazy {
        icon("FolderOff") {
            filledPath("M20,6h-8l-2-2H7.17l4,4H20v9.17l1.76,1.76C21.91,18.65,22,18.34,22,18V8c0-1.1-0.9-2-2-2zM2.1,2.1L0.69,3.51l1.56,1.56C2.1,5.35,2.01,5.66,2.01,6L2,18c0,1.1,0.9,2,2,2h13.17l3.31,3.31l1.41-1.41L2.1,2.1zM4,18V6.83L15.17,18H4z")
        }
    }

    val Movie: ImageVector by lazy {
        icon("Movie") {
            filledPath("M18,4l2,4h-3l-2-4h-2l2,4h-3l-2-4H8l2,4H7L5,4H4c-1.1,0-1.99,0.9-1.99,2L2,18c0,1.1,0.9,2,2,2h16c1.1,0,2-0.9,2-2V4h-4z")
        }
    }

    val VideoLibrary: ImageVector by lazy {
        icon("VideoLibrary") {
            filledPath("M4,6H2v14c0,1.1,0.9,2,2,2h14v-2H4V6zm16-4H8c-1.1,0-2,0.9-2,2v12c0,1.1,0.9,2,2,2h12c1.1,0,2-0.9,2-2V4c0-1.1-0.9-2-2-2zm-8,12.5v-9l6,4.5-6,4.5z")
        }
    }

    val AudioFile: ImageVector by lazy {
        icon("AudioFile") {
            filledPath("M14,2H6c-1.1,0-1.99,0.9-1.99,2L4,20c0,1.1,0.89,2,1.99,2H18c1.1,0,2-0.9,2-2V8l-6-6zm2,11h-3v3.75c0,1.24-1.01,2.25-2.25,2.25S8.5,17.99,8.5,16.75s1.01-2.25,2.25-2.25c0.46,0,0.89,0.14,1.25,0.38V11h4v2zm-3-4V3.5L18.5,9H13z")
        }
    }

    val MusicNote: ImageVector by lazy {
        icon("MusicNote") {
            filledPath("M12,3v10.55c-0.59-0.34-1.27-0.55-2-0.55-2.21,0-4,1.79-4,4s1.79,4,4,4,4-1.79,4-4V7h4V3h-6z")
        }
    }

    val Audiotrack: ImageVector by lazy { MusicNote }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            filledPath("M6,19h4V5H6v14zm8-14v14h4V5h-4z")
        }
    }

    val SkipNext: ImageVector by lazy {
        icon("SkipNext") {
            filledPath("M6,18l8.5-6L6,6v12zM16,6v12h2V6h-2z")
        }
    }

    val SkipPrevious: ImageVector by lazy {
        icon("SkipPrevious") {
            filledPath("M6,6h2v12H6zm3.5,6l8.5,6V6z")
        }
    }

    val Replay10: ImageVector by lazy {
        icon("Replay10") {
            filledPath("M12,5V1L7,6l5,5V7c3.31,0,6,2.69,6,6s-2.69,6-6,6-6-2.69-6-6H4c0,4.42,3.58,8,8,8s8-3.58,8-8-3.58-8-8-8z")
        }
    }

    val Forward10: ImageVector by lazy {
        icon("Forward10") {
            filledPath("M18,13c0,3.31-2.69,6-6,6s-6-2.69-6-6,2.69-6,6-6v4l5-5-5-5v4c-4.42,0-8,3.58-8,8s3.58,8,8,8,8-3.58,8-8h-2z")
        }
    }

    val Public: ImageVector by lazy {
        icon("Public") {
            filledPath("M12,2C6.48,2,2,6.48,2,12s4.48,10,10,10,10-4.48,10-10S17.52,2,12,2zm-1,17.93c-3.95-0.49-7-3.85-7-7.93,0-0.62,0.08-1.21,0.21-1.79L9,15v1c0,1.1,0.9,2,2,2v1.93zm6.9-2.54c-0.26-0.81-1-1.39-1.9-1.39h-1v-3c0-0.55-0.45-1-1-1H8v-2h2c0.55,0,1-0.45,1-1V7h2c1.1,0,2-0.9,2-2v-0.41c2.93,1.19,5,4.06,5,7.41,0,2.08-0.8,3.97-2.1,5.39z")
        }
    }

    val PlaylistAdd: ImageVector by lazy {
        icon("PlaylistAdd") {
            filledPath("M14,10H3v2h11v-2zm0-4H3v2h11V6zm4,8v-4h-2v4h-4v2h4v4h2v-4h4v-2h-4zM3,16h7v-2H3v2z")
        }
    }

    val PlaylistPlay: ImageVector by lazy {
        icon("PlaylistPlay") {
            filledPath("M3,10h11v2H3zM3,6h11v2H3zM3,14h7v2H3zM16,13v8l6-4z")
        }
    }

    val Shield: ImageVector by lazy {
        icon("Shield") {
            filledPath("M12,1L3,5v6c0,5.55,3.84,10.74,9,12,5.16-1.26,9-6.45,9-12V5l-9-4z")
        }
    }

    val ContentCut: ImageVector by lazy {
        icon("ContentCut") {
            filledPath("M9.64,7.64c0.23-0.5,0.36-1.05,0.36-1.64,0-2.21-1.79-4-4-4S2,3.79,2,6s1.79,4,4,4c0.59,0,1.14-0.13,1.64-0.36L10,12l-2.36,2.36C7.14,14.13,6.59,14,6,14c-2.21,0-4,1.79-4,4s1.79,4,4,4,4-1.79,4-4c0-0.59-0.13-1.14-0.36-1.64L12,14l7,7h3v-1L9.64,7.64zM6,8c-1.1,0-2-0.89-2-2s0.9-2,2-2,2,0.89,2,2-0.9,2-2,2zm0,12c-1.1,0-2-0.89-2-2s0.9-2,2-2,2,0.89,2,2-0.9,2-2,2zm13-17l-6,6,2,2,7-7V3h-3z")
        }
    }

    val History: ImageVector by lazy {
        icon("History") {
            filledPath("M13,3c-4.97,0-9,4.03-9,9H1l3.89,3.89l0.07,0.14L9,12H6c0-3.87,3.13-7,7-7s7,3.13,7,7-3.13,7-7,7c-1.93,0-3.68-0.79-4.94-2.06l-1.42,1.42C8.27,19.99,10.51,21,13,21c4.97,0,9-4.03,9-9s-4.03-9-9-9zm-1,5v5l4.28,2.54,0.72-1.21-3.5-2.08V8H12z")
        }
    }

    val DeleteSweep: ImageVector by lazy {
        icon("DeleteSweep") {
            filledPath("M15,16h4v2h-4zm0-8h7v2h-7zm0,4h6v2h-6zM3,18c0,1.1,0.9,2,2,2h6c1.1,0,2-0.9,2-2V8H3v10zM14,5h-3l-1-1H6L5,5H2v2h12z")
        }
    }

    val Equalizer: ImageVector by lazy {
        icon("Equalizer") {
            filledPath("M10,20h4V4h-4v16zm-6,0h4v-8H4v8zM16,9v11h4V9h-4z")
        }
    }

    val VolumeUp: ImageVector by lazy {
        icon("VolumeUp") {
            filledPath("M3,9v6h4l5,5V4L7,9H3zm13.5,3c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-0.73,2.5-2.25,2.5-4.02zM14,3.23v2.06c2.89,0.86,5,3.54,5,6.71s-2.11,5.85-5,6.71v2.06c4.01-0.91,7-4.49,7-8.77s-2.99-7.86-7-8.77z")
        }
    }

    val Bedtime: ImageVector by lazy {
        icon("Bedtime") {
            filledPath("M12.34,2.02C6.59,1.82,2,6.42,2,12c0,5.52,4.48,10,10,10,3.71,0,6.93-2.02,8.66-5.02-7.51-0.25-12.09-8.43-8.32-14.96z")
        }
    }

    val NightsStay: ImageVector by lazy { Bedtime }

    val Subtitles: ImageVector by lazy {
        icon("Subtitles") {
            filledPath("M20,4H4c-1.1,0-2,0.9-2,2v12c0,1.1,0.9,2,2,2h16c1.1,0,2-0.9,2-2V6c0-1.1-0.9-2-2-2zM4,12h4v2H4v-2zm10,6H4v-2h10v2zm6,0h-4v-2h4v2zm0-4H10v-2h10v2z")
        }
    }

    val ClosedCaption: ImageVector by lazy { Subtitles }

    val Speed: ImageVector by lazy {
        icon("Speed") {
            filledPath("M20.38,8.57l-1.23,1.85a8,8,0,0,1-0.22,7.58H5.07A8,8,0,0,1,15.58,6.85l1.85-1.23A10,10,0,0,0,3.35,19a2,2,0,0,0,1.72,1h13.85a2,2,0,0,0,1.74-1,10,10,0,0,0-0.27-10.44zm-9.79,6.84a2,2,0,0,0,2.83,0l5.66-8.49-8.49,5.66a2,2,0,0,0,0,2.83z")
        }
    }

    val AspectRatio: ImageVector by lazy {
        icon("AspectRatio") {
            filledPath("M19,12h-2v3h-3v2h5v-5zM7,9h3V7H5v5h2V9zm14-6H3c-1.1,0-2,0.9-2,2v14c0,1.1,0.9,2,2,2h18c1.1,0,2-0.9,2-2V5c0-1.1-0.9-2-2-2zm0,16.01H3V4.99h18v14.02z")
        }
    }

    val BrightnessHigh: ImageVector by lazy {
        icon("BrightnessHigh") {
            filledPath("M20,8.69V4h-4.69L12,0.69,8.69,4H4v4.69L0.69,12,4,15.31V20h4.69L12,23.31,15.31,20H20v-4.69L23.31,12,20,8.69zM12,18c-3.31,0-6-2.69-6-6s2.69-6,6-6,6,2.69,6,6-2.69,6-6,6zm0-10c-2.21,0-4,1.79-4,4s1.79,4,4,4,4-1.79,4-4-1.79-4-4-4z")
        }
    }

    val CameraAlt: ImageVector by lazy {
        icon("CameraAlt") {
            filledPath("M12,15.2a3.2,3.2,0,1,0,0-6.4,3.2,3.2,0,0,0,0,6.4zM9,2L7.17,4H4c-1.1,0-2,0.9-2,2v12c0,1.1,0.9,2,2,2h16c1.1,0,2-0.9,2-2V6c0-1.1-0.9-2-2-2h-3.17L15,2H9zm3,15c-2.76,0-5-2.24-5-5s2.24-5,5-5,5,2.24,5,5-2.24,5-5,5z")
        }
    }

    val Headphones: ImageVector by lazy {
        icon("Headphones") {
            filledPath("M12,3a9,9,0,0,0-9,9v7c0,1.1,0.9,2,2,2h4v-8H5v-1c0-3.87,3.13-7,7-7s7,3.13,7,7v1h-4v8h4c1.1,0,2-0.9,2-2v-7a9,9,0,0,0-9-9z")
        }
    }

    val LockOpen: ImageVector by lazy {
        icon("LockOpen") {
            filledPath("M12,17c1.1,0,2-0.9,2-2s-0.9-2-2-2-2,0.9-2,2,0.9,2,2,2zm6-9h-1V6c0-2.76-2.24-5-5-5S7,3.24,7,6h1.9c0-1.71,1.39-3.1,3.1-3.1,1.71,0,3.1,1.39,3.1,3.1v2H6c-1.1,0-2,0.9-2,2v10c0,1.1,0.9,2,2,2h12c1.1,0,2-0.9,2-2V10c0-1.1-0.9-2-2-2zm0,12H6V10h12v10z")
        }
    }

    val Memory: ImageVector by lazy {
        icon("Memory") {
            filledPath("M15,9H9v6h6V9zm-2,4h-2v-2h2v2zm8-2V9h-2V7c0-1.1-0.9-2-2-2h-2V3h-2v2h-2V3H9v2H7c-1.1,0-2,0.9-2,2v2H3v2h2v2H3v2h2v2c0,1.1,0.9,2,2,2h2v2h2v-2h2v2h2v-2h2c1.1,0,2-0.9,2-2v-2h2v-2h-2v-2h2zm-4,6H7V7h10v10z")
        }
    }

    val PictureInPicture: ImageVector by lazy {
        icon("PictureInPicture") {
            filledPath("M19,11h-8v6h8v-6zm4,8V4.98C23,3.88,22.1,3,21,3H3c-1.1,0-2,0.88-2,1.98V19c0,1.1,0.9,2,2,2h18c1.1,0,2-0.9,2-2zm-2,0.02H3V4.97h18v14.05z")
        }
    }

    val Remove: ImageVector by lazy {
        icon("Remove") {
            filledPath("M19,13H5v-2h14v2z")
        }
    }

    val Repeat: ImageVector by lazy {
        icon("Repeat") {
            filledPath("M7,7h10v3l4-4-4-4v3H5v6h2V7zm10,10H7v-3l-4,4,4,4v-3h12v-6h-2v4z")
        }
    }

    val RepeatOne: ImageVector by lazy {
        icon("RepeatOne") {
            filledPath("M7,7h10v3l4-4-4-4v3H5v6h2V7zm10,10H7v-3l-4,4,4,4v-3h12v-6h-2v4zm-4-2V9h-1l-2,1v1h1.5v4H13z")
        }
    }

    val Shuffle: ImageVector by lazy {
        icon("Shuffle") {
            filledPath("M10.59,9.17L5.41,4,4,5.41l5.17,5.17,1.42-1.41zM14.5,4l2.04,2.04L4,18.59,5.41,20,17.96,7.46,20,9.5V4h-5.5zm0.33,9.41l-1.41,1.41,3.13,3.13L14.5,20H20v-5.5l-2.04,2.04-3.13-3.13z")
        }
    }

    val RestartAlt: ImageVector by lazy {
        icon("RestartAlt") {
            filledPath("M12,5V2L8,6l4,4V7c3.31,0,6,2.69,6,6,0,2.97-2.17,5.43-5,5.91v2.02c3.95-0.49,7-3.85,7-7.93,0-4.42-3.58-8-8-8zm-6,8c0-1.65,0.67-3.15,1.76-4.24L6.34,7.34C4.9,8.79,4,10.79,4,13c0,4.08,3.05,7.44,7,7.93v-2.02c-2.83-0.48-5-2.94-5-5.91z")
        }
    }

    val ScreenRotation: ImageVector by lazy {
        icon("ScreenRotation") {
            filledPath("M16.48,2.52c3.27,1.55,5.61,4.72,5.97,8.48h1.5C23.44,4.84,18.29,0,12,0l-0.66,0.03l3.81,3.81l1.33-1.32zm-6.25-0.77c-0.59-0.59-1.54-0.59-2.12,0L1.75,8.11c-0.59,0.59-0.59,1.54,0,2.12l12.02,12.02c0.59,0.59,1.54,0.59,2.12,0l6.36-6.36c0.59-0.59,0.59-1.54,0-2.12L10.23,1.75zm4.6,19.44L2.81,9.17l6.36-6.36l12.02,12.02-6.36,6.36zm-7.31,0.29C4.25,19.94,1.91,16.76,1.55,13H0.05C0.56,19.16,5.71,24,12,24l0.66-0.03l-3.81-3.81-1.33,1.32z")
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            filledPath("M3,17v2h6v-2H3zM3,5v2h10V5H3zm10,16v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zm14,4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z")
        }
    }

    val Visibility: ImageVector by lazy {
        icon("Visibility") {
            filledPath("M12,4.5C7,4.5,2.73,7.61,1,12c1.73,4.39,6,7.5,11,7.5s9.27-3.11,11-7.5c-1.73-4.39-6-7.5-11-7.5zM12,17c-2.76,0-5-2.24-5-5s2.24-5,5-5,5,2.24,5,5-2.24,5-5,5zm0-8c-1.66,0-3,1.34-3,3s1.34,3,3,3,3-1.34,3-3-1.34-3-3-3z")
        }
    }

    val Key: ImageVector by lazy {
        icon("Key") {
            filledPath("M12.65,10C11.83,7.67,9.61,6,7,6c-3.31,0-6,2.69-6,6s2.69,6,6,6c2.61,0,4.83-1.67,5.65-4H17v4h4v-4h2v-4H12.65zM7,14c-1.1,0-2-0.9-2-2s0.9-2,2-2,2,0.9,2,2-0.9,2-2,2z")
        }
    }

    val DriveFileMove: ImageVector by lazy {
        icon("DriveFileMove") {
            filledPath("M20,6h-8l-2-2H4c-1.1,0-2,0.9-2,2v12c0,1.1,0.9,2,2,2h16c1.1,0,2-0.9,2-2V8c0-1.1-0.9-2-2-2zm-6,12v-3h-4v-4h4V8l5,5-5,5z")
        }
    }

    val GridView: ImageVector by lazy {
        icon("GridView") {
            filledPath("M3,3v8h8V3H3zm6,6H5V5h4v4zm-6,4v8h8v-8H3zm6,6H5v-4h4v4zm4-16v8h8V3h-8zm6,6h-4V5h4v4zm-6,4v8h8v-8h-8zm6,6h-4v-4h4v4z")
        }
    }

    val ViewList: ImageVector by lazy {
        icon("ViewList") {
            filledPath("M3,14h4v-4H3v4zm0,5h4v-4H3v4zM3,9h4V5H3v4zm5,5h13v-4H8v4zm0,5h13v-4H8v4zM8,5v4h13V5H8z")
        }
    }

    val Palette: ImageVector by lazy {
        icon("Palette") {
            filledPath("M12,3a9,9,0,0,0,0,18c0.83,0,1.5-0.67,1.5-1.5,0-0.39-0.15-0.74-0.39-1.01-0.23-0.26-0.38-0.61-0.38-0.99,0-0.83,0.67-1.5,1.5-1.5H16c2.76,0,5-2.24,5-5,0-4.42-4.03-8-9-8zm-5.5,9c-0.83,0-1.5-0.67-1.5-1.5S5.67,9,6.5,9,8,9.67,8,10.5,7.33,12,6.5,12zm3-4C8.67,8,8,7.33,8,6.5S8.67,5,9.5,5s1.5,0.67,1.5,1.5S10.33,8,9.5,8zm5,0c-0.83,0-1.5-0.67-1.5-1.5S13.67,5,14.5,5s1.5,0.67,1.5,1.5S15.33,8,14.5,8zm3,4c-0.83,0-1.5-0.67-1.5-1.5S16.67,9,17.5,9s1.5,0.67,1.5,1.5-0.67,1.5-1.5,1.5z")
        }
    }

    val Storage: ImageVector by lazy {
        icon("Storage") {
            filledPath("M2,20h20v-4H2v4zm2-3h2v2H4v-2zM2,4v4h20V4H2zm4,3H4V5h2v2zm-4,7h20v-4H2v4zm2-3h2v2H4v-2z")
        }
    }

    val Tv: ImageVector by lazy {
        icon("Tv") {
            filledPath("M21,3H3c-1.1,0-2,0.9-2,2v12c0,1.1,0.9,2,2,2h5v2h8v-2h5c1.1,0,1.99-0.9,1.99-2L23,5c0-1.1-0.9-2-2-2zm0,14H3V5h18v12z")
        }
    }

    val PhotoLibrary: ImageVector by lazy {
        icon("PhotoLibrary") {
            filledPath("M22,16V4c0-1.1-0.9-2-2-2H8c-1.1,0-2,0.9-2,2v12c0,1.1,0.9,2,2,2h12c1.1,0,2-0.9,2-2zm-11-4l2.03,2.71L16,11l4,5H8l3-4zM2,6v14c0,1.1,0.9,2,2,2h14v-2H4V6H2z")
        }
    }

    val SelectAll: ImageVector by lazy {
        icon("SelectAll") {
            filledPath("M3,5h2V3c-1.1,0-2,0.9-2,2zm0,8h2v-2H3v2zm4,8h2v-2H7v2zM3,9h2V7H3v2zm10-6h-2v2h2V3zm6,0v2h2c0-1.1-0.9-2-2-2zM5,21v-2H3c0,1.1,0.9,2,2,2zm-2-4h2v-2H3v2zM9,3H7v2h2V3zm2,18h2v-2h-2v2zm8-8h2v-2h-2v2zm0,8c1.1,0,2-0.9,2-2h-2v2zm0-12h2V7h-2v2zm0,8h2v-2h-2v2zm-4,4h2v-2h-2v2zm0-16h2V3h-2v2zM7,17h10V7H7v10zm2-8h6v6H9V9z")
        }
    }

    val CheckCircle: ImageVector by lazy {
        icon("CheckCircle") {
            filledPath("M12,2C6.48,2,2,6.48,2,12s4.48,10,10,10,10-4.48,10-10S17.52,2,12,2zm-2,15l-5-5,1.41-1.41L10,14.17l7.59-7.59L19,8l-9,9z")
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            filledPath("M10,6L8.59,7.41,13.17,12l-4.58,4.59L10,18l6-6z")
        }
    }
}

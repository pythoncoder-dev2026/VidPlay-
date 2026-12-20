# vidPlay

A lightweight, ad-free media player for Android. It plays almost any video format, shows photo slideshows with music, and runs on phones, tablets, foldables, Android TV, Chromebooks and emulators.

- **Package:** `com.python.vidplay`
- **Version:** 1.0.0
- **Min SDK:** 24 (Android 7.0)
- **No ads, no analytics, no tracking.** Local files stay on your device.

## Features

### Video and audio
- Plays all common video formats (MP4, MKV, AVI, FLV, WMV, TS, WebM and more) using libVLC, with hardware decoding and a software fallback
- Play, pause, seek, 10-second skip, playback speed from 0.25x to 4x
- Swipe gestures: brightness (left side), volume (right side), seek (horizontal), double tap to skip
- Pinch to zoom and pan
- Subtitles: embedded tracks and external `.srt` files, with delay and size adjustment
- Audio track selection
- Resume playback from where you stopped
- Background audio with notification controls
- Audio-only mode (screen off, sound keeps playing)
- Picture-in-Picture and a floating popup player
- Network streams: HTTP, HTTPS, HLS, DASH and RTSP URLs, with history

### Photos
- Photos tab with grid, folders, search and sort
- Full-screen photo viewer with swipe, pinch zoom, rotate, share, rename and delete
- Slideshow with adjustable interval, transitions (fade, slide, zoom), shuffle and repeat
- Background music during slideshows, with volume control and fade out
- Save slideshows and replay them later

### Tools
- Equalizer and volume boost up to 200%
- Sleep timer
- Playlists and Favourites
- Private folder protected by a PIN
- Night mode (reduced blue light)
- Screenshot from the current video frame
- Rename, delete and share files
- Video trim
- Video to MP3 conversion

### Look and feel
- Light, Dark and System default modes (System default on first install)
- Adaptive colour (Material You) on Android 12 and above, with a fallback palette built from the logo on older devices
- Themed launcher icon on Android 13 and above

### Device support
- Phones, tablets and foldables
- Android TV, Google TV and Fire TV, with full remote (D-pad) and media key control
- Chromebooks with keyboard and mouse shortcuts
- Emulators (x86 and x86_64 included)
- Works without Google Play services

## Keyboard and remote shortcuts

| Key | Action |
|---|---|
| Space / OK | Play or pause |
| Left / Right | Seek backward or forward |
| Up / Down | Volume |
| F | Fullscreen |
| M | Mute |
| Media keys | Play, pause, next, previous, rewind, fast-forward |

## Tech stack

- Kotlin, Jetpack Compose, Material 3
- MVVM architecture
- libVLC (`org.videolan.android:libvlc-all`) for playback
- Room and DataStore for local data and settings
- Media3 Transformer for video trimming
- Gradle with ABI splits, built on GitHub Actions

## Build

You need JDK 17 and the Android SDK.

```bash
git clone <this-repository-url>
cd vidplay
gradle assembleDebug
```

If the project includes the Gradle wrapper, you can use `./gradlew assembleDebug` instead.

The APKs are created in `app/build/outputs/apk/debug/`. Because the build uses ABI splits, you get one small APK per CPU type and one universal APK:

| APK | Use for |
|---|---|
| `arm64-v8a` | Most modern phones and tablets |
| `armeabi-v7a` | Older 32-bit devices |
| `x86_64` / `x86` | Emulators and some Chromebooks |
| `universal` | Any device (larger file) |

For a release build:

```bash
gradle assembleRelease
```

You need to sign release builds with your own keystore before installing or publishing them.

### GitHub Actions

The workflow in `.github/workflows/build.yml` builds the APKs on every push and uploads them as artifacts. Open **Actions**, choose a run, and download the APKs from **Artifacts**.

## Permissions

| Permission | Why it is needed |
|---|---|
| Media (video, audio, images) | To list and play your files |
| Notifications | Playback controls in the notification |
| Foreground service | Background audio and slideshow music |
| Display over other apps | Floating popup player (optional) |
| Internet | Network streams only |

Denying a permission only disables the feature that needs it. The app does not crash.

## Notes

- Private folder files are stored inside the app. Uninstalling the app or clearing its data deletes them, so move files back out first.
- Video trim and MP3 conversion may not work with every file format.
- Dynamic colour needs Android 12 or above. Android TV and older phones use the fallback palette.

## License and credits

- Playback is powered by [libVLC](https://www.videolan.org/vlc/libvlc.html) from VideoLAN, licensed under the LGPL. If you distribute the app, follow the LGPL terms.
- "VLC" and the traffic cone logo are trademarks of VideoLAN. vidPlay is an independent app and is not affiliated with or endorsed by VideoLAN.
- vidPlay is released under the [GNU General Public License v3.0](LICENSE). You can use, study, modify and share it, but any distributed version, modified or not, must also be released under GPL-3.0 with its source code available.

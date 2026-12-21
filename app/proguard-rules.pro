# Keep rules for vidPlay (libVLC, Room, Compose, DataStore, MediaSession, Media3, Jump3r, Kotlin Serialization)

# libVLC
-keep class org.videolan.** { *; }
-dontwarn org.videolan.**
-keepclassmembers class org.videolan.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# AndroidX MediaSession & NotificationCompat.MediaStyle
-keep class androidx.media.** { *; }
-dontwarn androidx.media.**

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-keep class com.python.vidplay.data.local.*Entity { *; }
-keep class com.python.vidplay.data.local.PlaylistWithCount { *; }

# DataStore
-keepclassmembers class androidx.datastore.preferences.protobuf.** {
    <fields>;
}
-dontwarn androidx.datastore.**

# Jetpack Compose & Lifecycle
-dontwarn androidx.compose.**
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Kotlin Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-keepclassmembers @kotlinx.serialization.Serializable class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# Jump3r (LAME MP3 port)
-keep class de.sciss.jump3r.** { *; }
-keep class net.sourceforge.lame.** { *; }
-dontwarn javax.sound.sampled.**
-dontwarn de.sciss.jump3r.**

# Media3 Transformer & Common
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep source line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

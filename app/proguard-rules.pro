# Keep rules for vidPlay (libVLC, Room, MediaSession, Kotlin Serialization)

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

# Media3 Transformer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**


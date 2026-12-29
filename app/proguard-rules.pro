# Add project specific ProGuard rules here.
# Keep line numbers for cleaner crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# App entry points & foreground services
-keep class com.example.SonoraApp { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.playback.SonoraMediaService { *; }
-keep class com.example.playback.FloatingBubbleService { *; }

# Room Database entities, DAOs & generated impl
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.db.** { *; }

# App data models, enums & configs used in DataStore / JSON / UI state
-keep class com.example.data.** { *; }
-keepclassmembers enum com.example.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Connections, GitHub updates & AI packages (HttpURLConnection + JSONObject + Firebase AI)
-keep class com.example.connections.** { *; }
-keep class com.example.updates.** { *; }
-keep class com.example.ai.** { *; }

# Media3 / ExoPlayer & MediaSession
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Firebase AI Logic, App Check & Play Services
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.android.recaptcha.**
-dontwarn com.google.protobuf.**

# Coil image loading & custom artwork fetcher
-keep class coil.** { *; }
-keep class com.example.ui.components.TrackArtModel { *; }
-keep class com.example.ui.components.TrackArtKeyer { *; }
-keep class com.example.ui.components.TrackArtworkFetcher { *; }
-dontwarn coil.**

# AndroidX DataStore, ProfileInstaller & JSON
-keep class androidx.datastore.** { *; }
-keep class androidx.profileinstaller.** { *; }
-keep class org.json.** { *; }
-dontwarn androidx.datastore.**
-dontwarn androidx.profileinstaller.**

# Coroutines & JVM warnings
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
-dontwarn java.lang.invoke.**
-dontwarn kotlin.reflect.**
-dontwarn javax.annotation.**


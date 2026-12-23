# Add project specific ProGuard rules here.
# Keep line numbers for cleaner crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Room Database entities, DAOs & generated impl
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.db.** { *; }

# App data models used in DataStore / JSON / UI state
-keep class com.example.data.AudioTrack { *; }
-keep class com.example.data.PlaylistSummary { *; }
-keep class com.example.data.BackgroundPreset { *; }
-keep class com.example.data.AppThemeStyle { *; }
-keep class com.example.data.BubbleRingColor { *; }
-keep class com.example.data.NowPlayingStyle { *; }
-keep class com.example.data.SortOption { *; }
-keep class com.example.data.ThumbnailStyle { *; }

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Firebase AI Logic & App Check
-keep class com.google.firebase.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.recaptcha.**

# Coil image loading
-keep class coil.** { *; }
-dontwarn coil.**

# Coroutines & DataStore
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
-dontwarn java.lang.invoke.**

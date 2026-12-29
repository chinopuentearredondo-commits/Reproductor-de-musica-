package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.AudioScanner
import com.example.data.DemoAudioGenerator
import com.example.data.PreferencesRepository
import com.example.data.SonoraRepository
import com.example.data.db.SonoraDatabase
import com.example.playback.PlaybackController
import com.example.ui.components.TrackArtKeyer
import com.example.ui.components.TrackArtworkFetcher

class SonoraApp : Application(), ImageLoaderFactory {
    val database: SonoraDatabase by lazy { SonoraDatabase.getInstance(this) }
    val preferences: PreferencesRepository by lazy { PreferencesRepository(this) }
    val scanner: AudioScanner by lazy { AudioScanner(this) }
    val demoGenerator: DemoAudioGenerator by lazy { DemoAudioGenerator(this) }
    val repository: SonoraRepository by lazy {
        SonoraRepository(
            context = this,
            database = database,
            preferences = preferences,
            scanner = scanner,
            demoGenerator = demoGenerator,
        )
    }
    val playbackController: PlaybackController by lazy {
        PlaybackController(
            context = this,
            repository = repository,
            preferences = preferences,
        )
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(TrackArtKeyer())
                add(TrackArtworkFetcher.Factory(this@SonoraApp))
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    // Balanced 20% cache for smooth fast scrolling & pinch-to-zoom without GC thrashing
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L) // 64 MB cap
                    .build()
            }
            .allowHardware(true)
            .allowRgb565(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Free image memory immediately whenever Android signals memory pressure (e.g., launching a game)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE
        ) {
            runCatching {
                coil.Coil.imageLoader(this).memoryCache?.clear()
            }
        }
    }

    @Deprecated("Deprecated in Android API 34+, kept for legacy compatibility")
    override fun onLowMemory() {
        super.onLowMemory()
        runCatching {
            coil.Coil.imageLoader(this).memoryCache?.clear()
        }
    }
}

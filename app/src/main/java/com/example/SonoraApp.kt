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

import coil.Coil
import com.example.data.RamCacheProfile
import com.example.playback.WaveformExtractor

class SonoraApp : Application(), ImageLoaderFactory {
    @Volatile
    private var activeCacheProfile: RamCacheProfile = RamCacheProfile.BALANCED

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

    private fun buildImageLoader(profile: RamCacheProfile): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(TrackArtKeyer())
                add(TrackArtworkFetcher.Factory(this@SonoraApp))
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(profile.memoryPercent)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(profile.diskCacheMb * 1024L * 1024L)
                    .build()
            }
            .allowHardware(true)
            .allowRgb565(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }

    override fun newImageLoader(): ImageLoader = buildImageLoader(activeCacheProfile)

    fun applyRamCacheProfile(profile: RamCacheProfile) {
        if (profile == activeCacheProfile) return
        activeCacheProfile = profile
        WaveformExtractor.resizeMemoryCache(profile.waveformEntries)
        runCatching {
            Coil.setImageLoader(buildImageLoader(profile))
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Only trim aggressively when app is hidden or system is critically low;
        // never wipe artwork mid-scroll on moderate background notices.
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                runCatching { Coil.imageLoader(this).memoryCache?.clear() }
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                runCatching {
                    val cache = Coil.imageLoader(this).memoryCache ?: return
                    cache.trimMemory(level)
                }
            }
        }
    }

    @Deprecated("Deprecated in Android API 34+, kept for legacy compatibility")
    override fun onLowMemory() {
        super.onLowMemory()
        runCatching {
            Coil.imageLoader(this).memoryCache?.clear()
        }
    }
}

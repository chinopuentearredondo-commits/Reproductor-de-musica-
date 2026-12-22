package com.example

import android.app.Application
import com.example.data.AudioScanner
import com.example.data.DemoAudioGenerator
import com.example.data.PreferencesRepository
import com.example.data.SonoraRepository
import com.example.data.db.SonoraDatabase
import com.example.playback.PlaybackController

class SonoraApp : Application() {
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
}

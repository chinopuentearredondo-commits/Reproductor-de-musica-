package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.db.ImportedTrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates real playable local WAV ambient/lo-fi synth tracks ONLY when explicitly
 * requested by the user (e.g., on an empty emulator with no local MP3 library).
 */
class DemoAudioGenerator(private val context: Context) {

    private data class TrackSpec(
        val fileName: String,
        val folderSub: String,
        val title: String,
        val artist: String,
        val album: String,
        val year: Int,
        val durationSec: Int,
        val baseFreqs: DoubleArray,
        val tempoBpm: Double,
    )

    suspend fun generateLocalDemoTracks(): List<ImportedTrackEntity> = withContext(Dispatchers.IO) {
        val specs = listOf(
            TrackSpec(
                fileName = "brisa_nocturna.wav",
                folderSub = "Ambiental",
                title = "Brisa Nocturna",
                artist = "Estudio Music 3000",
                album = "Sesiones Verdes",
                year = 2025,
                durationSec = 28,
                baseFreqs = doubleArrayOf(220.0, 261.63, 329.63, 392.0),
                tempoBpm = 72.0,
            ),
            TrackSpec(
                fileName = "pulso_esmeralda.wav",
                folderSub = "Electrónica",
                title = "Pulso Esmeralda (Slowed)",
                artist = "Nexo & Lira",
                album = "Frecuencias Bajas",
                year = 2026,
                durationSec = 32,
                baseFreqs = doubleArrayOf(174.61, 220.0, 261.63, 349.23),
                tempoBpm = 88.0,
            ),
            TrackSpec(
                fileName = "ecos_del_bosque.wav",
                folderSub = "Ambiental",
                title = "Ecos del Bosque",
                artist = "Estudio Music 3000",
                album = "Sesiones Verdes",
                year = 2025,
                durationSec = 26,
                baseFreqs = doubleArrayOf(196.0, 246.94, 293.66, 392.0),
                tempoBpm = 64.0,
            ),
            TrackSpec(
                fileName = "horizonte_indigo.wav",
                folderSub = "Electrónica",
                title = "Horizonte Índigo",
                artist = "Vektor Sur",
                album = "Nocturno Hi-Fi",
                year = 2026,
                durationSec = 30,
                baseFreqs = doubleArrayOf(246.94, 293.66, 369.99, 440.0),
                tempoBpm = 94.0,
            ),
            TrackSpec(
                fileName = "lluvia_suave.wav",
                folderSub = "Para Dormir",
                title = "Lluvia Suave en Estudio",
                artist = "Cielo Calmo",
                album = "Descanso Profundo",
                year = 2024,
                durationSec = 36,
                baseFreqs = doubleArrayOf(146.83, 220.0, 293.66, 329.63),
                tempoBpm = 56.0,
            ),
        )

        val nowSec = System.currentTimeMillis() / 1000L
        val results = mutableListOf<ImportedTrackEntity>()

        specs.forEachIndexed { idx, spec ->
            val dir = File(context.filesDir, "SonoraDemo/${spec.folderSub}")
            dir.mkdirs()
            val outFile = File(dir, spec.fileName)
            if (!outFile.exists() || outFile.length() < 1000L) {
                writeWarmSynthWav(outFile, spec.durationSec, spec.baseFreqs, spec.tempoBpm)
            }
            val uri = Uri.fromFile(outFile)
            results.add(
                ImportedTrackEntity(
                    id = "demo_${spec.fileName}",
                    contentUri = uri.toString(),
                    title = spec.title,
                    artist = spec.artist,
                    album = spec.album,
                    durationMs = spec.durationSec * 1000L,
                    format = "wav",
                    mimeType = "audio/wav",
                    folderPath = "Music 3000/${spec.folderSub}",
                    folderName = spec.folderSub,
                    year = spec.year,
                    dateAddedSec = nowSec - (idx * 3600L),
                    dateModifiedSec = nowSec - (idx * 7200L),
                    fileSizeBytes = outFile.length(),
                    isLocalDemo = true,
                ),
            )
        }
        results
    }

    private fun writeWarmSynthWav(file: File, durationSec: Int, chordFreqs: DoubleArray, bpm: Double) {
        val sampleRate = 22050
        val totalSamples = sampleRate * durationSec
        val dataSize = totalSamples * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2) // block align
            putShort(16) // bits per sample
            put("data".toByteArray())
            putInt(dataSize)
        }

        val beatDurationSec = 60.0 / bpm
        val pcmChunk = ByteArray(4096)
        var chunkPos = 0

        FileOutputStream(file).use { out ->
            out.write(header.array())
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                // Smooth fade in and out at track edges
                val edgeFade = when {
                    t < 1.5 -> t / 1.5
                    t > durationSec - 2.0 -> ((durationSec - t) / 2.0).coerceAtLeast(0.0)
                    else -> 1.0
                }
                // Warm evolving pad chord
                var sample = 0.0
                for (c in chordFreqs.indices) {
                    val freq = chordFreqs[c]
                    val lfo = 0.65 + 0.35 * sin(2.0 * PI * (0.12 + c * 0.05) * t)
                    sample += sin(2.0 * PI * freq * t) * 0.16 * lfo
                    sample += sin(2.0 * PI * (freq * 0.5) * t) * 0.06
                }
                // Soft plucked arpeggio on beats
                val beatIndex = (t / beatDurationSec).toInt()
                val beatPos = t % beatDurationSec
                val arpFreq = chordFreqs[beatIndex % chordFreqs.size] * 2.0
                val pluckEnv = exp(-beatPos * 5.2)
                sample += sin(2.0 * PI * arpFreq * t) * 0.12 * pluckEnv

                val finalSample = (sample * edgeFade).coerceIn(-0.95, 0.95)
                val shortVal = (finalSample * Short.MAX_VALUE).toInt().toShort()
                pcmChunk[chunkPos++] = (shortVal.toInt() and 0xFF).toByte()
                pcmChunk[chunkPos++] = ((shortVal.toInt() shr 8) and 0xFF).toByte()
                if (chunkPos == pcmChunk.size) {
                    out.write(pcmChunk)
                    chunkPos = 0
                }
            }
            if (chunkPos > 0) out.write(pcmChunk, 0, chunkPos)
        }
    }
}

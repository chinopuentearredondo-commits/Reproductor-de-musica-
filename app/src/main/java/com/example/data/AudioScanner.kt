package com.example.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.db.ImportedTrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AudioScanner(private val context: Context) {

    fun hasAudioPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    suspend fun scanMediaStore(): List<AudioTrack> = withContext(Dispatchers.IO) {
        if (!hasAudioPermission()) return@withContext emptyList()

        val tracks = mutableListOf<AudioTrack>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.SIZE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 10000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"

        val unknownArtist = context.getString(R.string.unknown_artist)
        val unknownAlbum = context.getString(R.string.unknown_album)
        val unknownFolder = context.getString(R.string.unknown_folder)

        runCatching {
            context.contentResolver.query(
                collection,
                projection.toTypedArray(),
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val dateModifiedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1

                val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val duration = cursor.getLong(durationCol).coerceAtLeast(0L)
                    if (duration <= 0L) continue

                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol) ?: "" else ""
                    val rawPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""
                    val mimeType = cursor.getString(mimeCol) ?: "audio/mpeg"

                    val format = extractFormat(displayName, rawPath, mimeType)

                    val folderPath = when {
                        relPath.isNotBlank() -> relPath.trimEnd('/')
                        rawPath.isNotBlank() -> File(rawPath).parent ?: unknownFolder
                        else -> unknownFolder
                    }
                    val folderName = folderPath.substringAfterLast('/').ifBlank { unknownFolder }

                    val rawTitle = cursor.getString(titleCol).orEmpty()
                    val title = if (rawTitle.isBlank() || rawTitle == "<unknown>") {
                        displayName.substringBeforeLast('.').ifBlank { "Pista $mediaId" }
                    } else rawTitle

                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") unknownArtist else rawArtist

                    val rawAlbum = cursor.getString(albumCol).orEmpty()
                    val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") unknownAlbum else rawAlbum

                    val albumId = cursor.getLong(albumIdCol)
                    val artUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                    } else null

                    tracks.add(
                        AudioTrack(
                            id = "ms_$mediaId",
                            contentUri = contentUri.toString(),
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = duration,
                            format = format,
                            mimeType = mimeType,
                            folderPath = folderPath,
                            folderName = folderName,
                            albumArtUri = artUri,
                            year = if (yearCol >= 0) cursor.getInt(yearCol).coerceAtLeast(0) else 0,
                            dateAddedSec = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L,
                            dateModifiedSec = if (dateModifiedCol >= 0) cursor.getLong(dateModifiedCol) else 0L,
                            fileSizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L,
                        ),
                    )
                }
            }
        }
        tracks
    }

    suspend fun scanSafTree(treeUri: Uri): Pair<String, List<ImportedTrackEntity>> = withContext(Dispatchers.IO) {
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val folderDisplayName = treeDocId.substringAfter(':').substringAfterLast('/').ifBlank { "Carpeta SAF" }
        val results = mutableListOf<ImportedTrackEntity>()

        fun visitChildren(parentDocId: String, currentFolderName: String) {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(0) ?: continue
                        val displayName = cursor.getString(1) ?: "Audio"
                        val mimeType = cursor.getString(2) ?: ""
                        val size = cursor.getLong(3)
                        val lastModMs = cursor.getLong(4)

                        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            visitChildren(docId, displayName)
                        } else if (isAudioFile(displayName, mimeType)) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            val meta = extractMetadataFromUri(docUri, displayName, mimeType)
                            results.add(
                                ImportedTrackEntity(
                                    id = "saf_${docUri.toString().hashCode()}",
                                    contentUri = docUri.toString(),
                                    title = meta.title,
                                    artist = meta.artist,
                                    album = meta.album,
                                    durationMs = meta.durationMs,
                                    format = extractFormat(displayName, "", mimeType),
                                    mimeType = mimeType.ifBlank { "audio/*" },
                                    folderPath = treeUri.toString(),
                                    folderName = currentFolderName,
                                    year = meta.year,
                                    dateAddedSec = System.currentTimeMillis() / 1000L,
                                    dateModifiedSec = (lastModMs / 1000L).takeIf { it > 0L } ?: (System.currentTimeMillis() / 1000L),
                                    fileSizeBytes = size,
                                    isLocalDemo = false,
                                ),
                            )
                        }
                    }
                }
            }
        }

        visitChildren(treeDocId, folderDisplayName)
        folderDisplayName to results
    }

    suspend fun importSingleAudioUri(uri: Uri): ImportedTrackEntity? = withContext(Dispatchers.IO) {
        runCatching {
            var displayName = "Audio"
            var size = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
            val mimeType = context.contentResolver.getType(uri) ?: "audio/*"
            val meta = extractMetadataFromUri(uri, displayName, mimeType)
            ImportedTrackEntity(
                id = "imp_${uri.toString().hashCode()}",
                contentUri = uri.toString(),
                title = meta.title,
                artist = meta.artist,
                album = meta.album,
                durationMs = meta.durationMs,
                format = extractFormat(displayName, "", mimeType),
                mimeType = mimeType,
                folderPath = "importados",
                folderName = "Importados",
                year = meta.year,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                dateModifiedSec = System.currentTimeMillis() / 1000L,
                fileSizeBytes = size,
                isLocalDemo = false,
            )
        }.getOrNull()
    }

    private data class ExtractedMeta(
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
        val year: Int,
    )

    private fun extractMetadataFromUri(uri: Uri, displayName: String, mimeType: String): ExtractedMeta {
        val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
        val unknownArtist = context.getString(R.string.unknown_artist)
        val unknownAlbum = context.getString(R.string.unknown_album)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: fallbackTitle
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() } ?: unknownArtist
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() } ?: unknownAlbum
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull() ?: 0
            ExtractedMeta(title, artist, album, duration.coerceAtLeast(1000L), year)
        } catch (_: Exception) {
            ExtractedMeta(fallbackTitle, unknownArtist, unknownAlbum, 0L, 0)
        } finally {
            runCatching { retriever.release() }
        }
    }

    companion object {
        private val AUDIO_EXTENSIONS = setOf("mp3", "flac", "m4a", "wav", "ogg", "aac", "opus", "wma", "aiff", "alac")

        fun isAudioFile(name: String, mimeType: String): Boolean {
            if (mimeType.startsWith("audio/")) return true
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in AUDIO_EXTENSIONS
        }

        fun extractFormat(displayName: String, path: String, mimeType: String): String {
            val fromName = displayName.substringAfterLast('.', "").lowercase()
            if (fromName in AUDIO_EXTENSIONS) return fromName

            val fromPath = path.substringAfterLast('.', "").lowercase()
            if (fromPath in AUDIO_EXTENSIONS) return fromPath

            return when {
                mimeType.contains("mpeg") || mimeType.contains("mp3") -> "mp3"
                mimeType.contains("flac") -> "flac"
                mimeType.contains("mp4") || mimeType.contains("m4a") || mimeType.contains("aac") -> "m4a"
                mimeType.contains("wav") || mimeType.contains("x-wav") -> "wav"
                mimeType.contains("ogg") || mimeType.contains("vorbis") -> "ogg"
                mimeType.contains("opus") -> "opus"
                else -> mimeType.substringAfter('/', "audio").take(4).lowercase()
            }
        }
    }
}

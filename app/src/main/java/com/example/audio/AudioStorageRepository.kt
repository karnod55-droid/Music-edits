package com.example.audio

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.AudioFormatOption
import com.example.model.AudioTrackItem
import com.example.model.TrackSourceType
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object AudioStorageRepository {

    const val KARNOD_SUBFOLDER = "KarnodAudio"

    /**
     * Saves a rendered audio file into Music/KarnodAudio using MediaStore (API 29+, zero permissions)
     * or app-specific external Music/KarnodAudio on API 24-28.
     */
    fun saveToKarnodAudio(
        context: Context,
        sourceTempFile: File,
        baseFileName: String,
        format: AudioFormatOption,
        durationMs: Long
    ): AudioTrackItem {
        val cleanBase = baseFileName
            .replace(Regex("[^a-zA-Z0-9_\\-а-яА-ЯёЁ ]"), "_")
            .trim()
            .ifBlank { "MusicEdits_${System.currentTimeMillis()}" }
            .take(48)
        val fileName = "${cleanBase}.${format.extension}"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.TITLE, cleanBase)
                put(MediaStore.Audio.Media.ARTIST, "Music edits • Obsidian Studio")
                put(MediaStore.Audio.Media.MIME_TYPE, format.mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$KARNOD_SUBFOLDER")
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore audio entry")

            resolver.openOutputStream(insertedUri)?.use { out ->
                FileInputStream(sourceTempFile).use { input ->
                    input.copyTo(out)
                }
            } ?: throw IllegalStateException("Could not open MediaStore output stream")

            val publishValues = ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }
            resolver.update(insertedUri, publishValues, null, null)

            AudioTrackItem(
                id = "saved_${insertedUri.lastPathSegment ?: System.currentTimeMillis()}",
                title = cleanBase,
                artist = "Music/KarnodAudio",
                durationMs = durationMs,
                mediaUri = insertedUri.toString(),
                localUri = insertedUri,
                sourceType = TrackSourceType.STUDIO_SAVED,
                sizeBytes = sourceTempFile.length(),
                formatTag = format.label,
                isFullLength = true
            )
        } else {
            val musicDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), KARNOD_SUBFOLDER)
            if (!musicDir.exists()) musicDir.mkdirs()
            val destFile = File(musicDir, fileName)
            FileInputStream(sourceTempFile).use { input ->
                FileOutputStream(destFile).use { out ->
                    input.copyTo(out)
                }
            }
            val uri = Uri.fromFile(destFile)
            AudioTrackItem(
                id = "saved_${destFile.name}_${destFile.lastModified()}",
                title = cleanBase,
                artist = "Music/KarnodAudio",
                durationMs = durationMs,
                mediaUri = uri.toString(),
                localUri = uri,
                sourceType = TrackSourceType.STUDIO_SAVED,
                sizeBytes = destFile.length(),
                formatTag = format.label,
                isFullLength = true
            )
        }
    }

    /**
     * Lists songs saved inside Music/KarnodAudio (always accessible without permissions on API 29+ for own files)
     * and, if audio permission is granted, all audio files on the device.
     */
    fun scanDeviceAudioTracks(context: Context, includeAllDeviceMusic: Boolean): List<AudioTrackItem> {
        val result = mutableListOf<AudioTrackItem>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.RELATIVE_PATH
            )
            val selection = if (includeAllDeviceMusic) {
                "${MediaStore.Audio.Media.DURATION} > 1000"
            } else {
                "${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?"
            }
            val selectionArgs = if (includeAllDeviceMusic) null else arrayOf("%$KARNOD_SUBFOLDER%")
            val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

            runCatching {
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)

                    while (cursor.moveToNext() && result.size < 250) {
                        val id = cursor.getLong(idCol)
                        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                        val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                            ?: cursor.getString(nameCol) ?: "Audio Track"
                        val artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                            ?: "Device Audio"
                        val duration = cursor.getLong(durCol)
                        val size = cursor.getLong(sizeCol)
                        val displayName = cursor.getString(nameCol) ?: ""
                        val relPath = cursor.getString(pathCol) ?: ""
                        val ext = displayName.substringAfterLast('.', "AUDIO").uppercase().take(4)
                        val isKarnod = relPath.contains(KARNOD_SUBFOLDER, ignoreCase = true)

                        result.add(
                            AudioTrackItem(
                                id = "media_$id",
                                title = title,
                                artist = if (isKarnod) "Music/KarnodAudio" else artist,
                                durationMs = duration,
                                mediaUri = uri.toString(),
                                localUri = uri,
                                sourceType = if (isKarnod) TrackSourceType.STUDIO_SAVED else TrackSourceType.LOCAL_DEVICE,
                                sizeBytes = size,
                                formatTag = ext,
                                isFullLength = true
                            )
                        )
                    }
                }
            }
        } else {
            val musicDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), KARNOD_SUBFOLDER)
            musicDir.listFiles()?.sortedByDescending { it.lastModified() }?.forEach { file ->
                if (file.isFile) {
                    val uri = Uri.fromFile(file)
                    result.add(
                        AudioTrackItem(
                            id = "file_${file.name}_${file.lastModified()}",
                            title = file.nameWithoutExtension,
                            artist = "Music/KarnodAudio",
                            durationMs = AudioDecoder.queryDurationMs(context, uri),
                            mediaUri = uri.toString(),
                            localUri = uri,
                            sourceType = TrackSourceType.STUDIO_SAVED,
                            sizeBytes = file.length(),
                            formatTag = file.extension.uppercase().ifBlank { "AUDIO" },
                            isFullLength = true
                        )
                    )
                }
            }
        }
        return result
    }
}

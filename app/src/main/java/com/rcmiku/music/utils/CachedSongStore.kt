package com.rcmiku.music.utils

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.rcmiku.music.playback.AudioCache
import com.rcmiku.ncmapi.model.Song
import com.rcmiku.ncmapi.utils.json
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Persists metadata of played/queued songs so cached audio in [AudioCache]
 * can be browsed and played offline even after the active queue changes.
 */
object CachedSongStore {
    private const val FILE_NAME = "cached_songs.json"
    private val lock = Any()
    private var storeDir: File? = null
    private val songMap = LinkedHashMap<Long, Song>()
    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    fun init(dir: File) {
        synchronized(lock) {
            if (!dir.exists()) dir.mkdirs()
            storeDir = dir
            loadLocked()
        }
    }

    fun recordSong(song: Song) {
        synchronized(lock) {
            val previous = songMap[song.id]
            if (previous == song) return
            songMap[song.id] = song
            saveLocked()
            _version.value += 1
        }
    }

    fun recordSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        synchronized(lock) {
            var changed = false
            songs.forEach { song ->
                if (songMap[song.id] != song) {
                    songMap[song.id] = song
                    changed = true
                }
            }
            if (changed) {
                saveLocked()
                _version.value += 1
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun getCachedSongs(context: Context): List<Song> {
        val cachedIds = AudioCache.getCachedSongIds(context)
        if (cachedIds.isEmpty()) return emptyList()
        return synchronized(lock) {
            cachedIds.mapNotNull { songMap[it] }.reversed()
        }
    }

    private fun loadLocked() {
        val file = storeDir?.let { File(it, FILE_NAME) } ?: return
        if (!file.exists()) return
        runCatching {
            json.decodeFromString<List<Song>>(file.readText())
        }.getOrNull()?.forEach { song ->
            songMap[song.id] = song
        }
    }

    private fun saveLocked() {
        val file = storeDir?.let { File(it, FILE_NAME) } ?: return
        runCatching {
            file.writeText(json.encodeToString(songMap.values.toList()))
        }
    }
}

package com.rcmiku.music.viewModel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rcmiku.music.constants.offlineModeKey
import com.rcmiku.music.utils.dataStore
import com.rcmiku.music.utils.get
import com.rcmiku.ncmapi.api.player.PlayerApi
import com.rcmiku.ncmapi.model.LyricResponse
import com.rcmiku.ncmapi.utils.json
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class LyricViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _lyric = MutableStateFlow<LyricResponse?>(null)
    val lyric: StateFlow<LyricResponse?> = _lyric.asStateFlow()

    private fun lyricCacheFile(musicId: Long): File {
        val dir = context.cacheDir.resolve("lyrics")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$musicId.json")
    }

    fun fetchLyric(musicId: Long) {
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) {
                val file = lyricCacheFile(musicId)
                if (file.exists()) {
                    runCatching { json.decodeFromString<LyricResponse>(file.readText()) }.getOrNull()
                } else {
                    null
                }
            }
            _lyric.value = cached

            if (context.dataStore.get(offlineModeKey, false)) {
                return@launch
            }

            PlayerApi.songLyric(musicId).getOrNull()?.let { response ->
                _lyric.value = response
                withContext(Dispatchers.IO) {
                    runCatching {
                        lyricCacheFile(musicId).writeText(json.encodeToString(response))
                    }
                }
            }
        }
    }
}

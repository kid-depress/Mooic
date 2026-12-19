package com.rcmiku.music.viewModel

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rcmiku.music.constants.offlineModeKey
import com.rcmiku.music.data.favoriteSongIdsDatastore
import com.rcmiku.music.utils.dataStore
import com.rcmiku.music.utils.get
import com.rcmiku.ncmapi.api.account.AccountApi
import com.rcmiku.ncmapi.api.playlist.PlaylistApi
import com.rcmiku.ncmapi.model.PlaylistDetailResponse
import com.rcmiku.ncmapi.model.PlaylistInfoResponse
import com.rcmiku.ncmapi.utils.json
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class PlaylistScreenViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context
) :
    ViewModel() {
    private val playlistId = savedStateHandle.get<Long>("playlistId")
    private val limit = savedStateHandle.get<Int>("limit")
    private val noCache = savedStateHandle.get<Boolean>("noCache") ?: false
    private val _playlistDetail =
        MutableStateFlow<PlaylistDetailResponse?>(null)
    val playlistDetail: StateFlow<PlaylistDetailResponse?> =
        _playlistDetail.asStateFlow()

    private val _playlistInfo =
        MutableStateFlow<PlaylistInfoResponse?>(null)
    val playlistInfo: StateFlow<PlaylistInfoResponse?> =
        _playlistInfo.asStateFlow()

    init {
        viewModelScope.launch {
            playlistId?.let { id ->
                loadCachedPlaylistDetail(id)?.let { cached ->
                    _playlistDetail.value = cached
                }
            }

            if (context.dataStore.get(offlineModeKey, false)) {
                return@launch
            }

            if (noCache)
                fetchWithObserver()
            else
                playlistId?.let {
                    limit?.let {
                        PlaylistApi.playlistDetail(
                            id = playlistId,
                            limit = limit,
                        ).getOrNull()?.let { detail ->
                            _playlistDetail.value = detail
                            saveCachedPlaylistDetail(playlistId, detail)
                        }
                    }
                    fetchPlaylistInfo()
                }
        }
    }

    private fun playlistCacheFile(id: Long): File {
        val dir = context.filesDir.resolve("offline/playlists")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$id.json")
    }

    private suspend fun loadCachedPlaylistDetail(id: Long): PlaylistDetailResponse? =
        withContext(Dispatchers.IO) {
            val file = playlistCacheFile(id)
            if (!file.exists()) return@withContext null
            runCatching {
                json.decodeFromString<PlaylistDetailResponse>(file.readText())
            }.getOrNull()
        }

    private suspend fun saveCachedPlaylistDetail(id: Long, detail: PlaylistDetailResponse) {
        withContext(Dispatchers.IO) {
            runCatching {
                playlistCacheFile(id).writeText(json.encodeToString(detail))
            }
        }
    }

    private fun fetchWithObserver() {
        viewModelScope.launch {
            context.favoriteSongIdsDatastore.data.distinctUntilChanged().collectLatest {
                if (context.dataStore.get(offlineModeKey, false)) return@collectLatest
                playlistId?.let {
                    AccountApi.favoriteSongLikeChange().onSuccess {
                        PlaylistApi.playlistV6Detail(
                            id = playlistId,
                        ).getOrNull()?.let { detail ->
                            _playlistDetail.value = detail
                            saveCachedPlaylistDetail(playlistId, detail)
                        }
                    }
                }
            }
        }
    }

    private fun fetchPlaylistInfo() {
        viewModelScope.launch {
            playlistId?.let {
                _playlistInfo.value = PlaylistApi.playlistInfo(it).getOrNull()
            }
        }
    }

    fun playlistSub(isSub: Boolean) {
        viewModelScope.launch {
            playlistId?.let {
                PlaylistApi.playlistSub(id = it, isSub = isSub).onSuccess {
                    fetchPlaylistInfo()
                }
            }
        }
    }
}

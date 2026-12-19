package com.rcmiku.ncmapi.api.recommend

import com.rcmiku.ncmapi.api.apiGet
import com.rcmiku.ncmapi.model.*

object RecommendApi {
    suspend fun recommendSongs(): Result<DailySongsResponse> =
        apiGet("/recommend/songs")

    suspend fun recommendPlaylist(): Result<RecommendPlaylistResponse> =
        apiGet<RecommendRawResponse>(
            "/personalized",
            mapOf("limit" to 10)
        ).map { raw ->
            RecommendPlaylistResponse(
                result = raw.result,
                recommend = raw.result
            )
        }

    suspend fun personalizedPlaylist(): Result<PersonalizedPlaylistResponse> =
        apiGet("/personalized", mapOf("limit" to 10))

    suspend fun newAlbum(): Result<NewAlbumResponse> =
        apiGet("/album/new", mapOf("limit" to 10))

    @kotlinx.serialization.Serializable
    data class RecommendRawResponse(
        val result: List<Playlist> = emptyList()
    )
}

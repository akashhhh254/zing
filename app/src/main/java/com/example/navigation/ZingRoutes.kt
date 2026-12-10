package com.example.navigation

import kotlinx.serialization.Serializable

sealed interface AuthRoute {
    @Serializable data object Welcome : AuthRoute
    @Serializable data object SignIn : AuthRoute
    @Serializable data object SignUp : AuthRoute
    @Serializable data object ForgotPassword : AuthRoute
}

sealed interface MainRoute {
    @Serializable data object Home : MainRoute
    @Serializable data object Search : MainRoute
    @Serializable data class SearchResults(val initialQuery: String = "") : MainRoute
    @Serializable data object Library : MainRoute
    @Serializable data object LikedSongs : MainRoute
    @Serializable data object Playlists : MainRoute
    @Serializable data class PlaylistDetails(val playlistId: String) : MainRoute
    @Serializable data class ArtistDetails(val artistName: String) : MainRoute
    @Serializable data class AlbumDetails(val albumName: String, val artistName: String) : MainRoute
    @Serializable data object AllSongs : MainRoute
    @Serializable data object CloudMusic : MainRoute
    @Serializable data object LocalMusic : MainRoute
    @Serializable data object DownloadedSongs : MainRoute
    @Serializable data object FullPlayer : MainRoute
    @Serializable data object Lyrics : MainRoute
    @Serializable data object Settings : MainRoute
    @Serializable data object UserProfile : MainRoute
    @Serializable data object DownloadManagement : MainRoute
    @Serializable data object AdminCatalog : MainRoute
}

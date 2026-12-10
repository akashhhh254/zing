package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.auth.AuthManager
import com.example.auth.authStateFlow
import com.example.data.remote.ZingRepository
import com.example.model.Song
import com.example.model.ThemeMode
import com.example.navigation.AuthRoute
import com.example.navigation.MainRoute
import com.example.player.PlaybackController
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.ProvideZingImageLoader
import com.example.ui.components.ZingBrandLogo
import com.example.ui.screens.AdminCatalogScreen
import com.example.ui.screens.AlbumDetailsScreen
import com.example.ui.screens.AllSongsScreen
import com.example.ui.screens.ArtistDetailsScreen
import com.example.ui.screens.CloudMusicScreen
import com.example.ui.screens.DownloadManagementScreen
import com.example.ui.screens.DownloadedSongsScreen
import com.example.ui.screens.ForgotPasswordScreen
import com.example.ui.screens.FullPlayerScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LibraryHubScreen
import com.example.ui.screens.LikedSongsScreen
import com.example.ui.screens.LocalMusicScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlaylistDetailsScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchResultsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SignUpScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SynchronizedLyricsScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.ZingGold
import com.example.ui.theme.ZingMusicTheme
import com.example.ui.theme.ZingObsidian
import com.example.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProvideZingImageLoader {
                ZingMusicAppRoot()
            }
        }
    }
}

@Composable
fun ZingMusicAppRoot() {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (showSplash) {
        ZingMusicTheme(darkTheme = true) {
            SplashScreen(onFinished = { showSplash = false })
        }
    } else if (currentUser == null) {
        ZingMusicTheme(darkTheme = true) {
            AuthNavGraph()
        }
    } else {
        val user = currentUser!!
        key(user.uid) {
            AuthenticatedZingShell(user = user)
        }
    }
}

@Composable
private fun AuthNavGraph() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = AuthRoute.Welcome
    ) {
        composable<AuthRoute.Welcome> {
            WelcomeScreen(
                onNavigateSignIn = { navController.navigate(AuthRoute.SignIn) },
                onNavigateSignUp = { navController.navigate(AuthRoute.SignUp) },
                onAuthSuccess = { /* authStateFlow transitions automatically */ }
            )
        }
        composable<AuthRoute.SignIn> {
            SignInScreen(
                onBack = { navController.popBackStack() },
                onNavigateSignUp = { navController.navigate(AuthRoute.SignUp) },
                onNavigateForgotPassword = { navController.navigate(AuthRoute.ForgotPassword) },
                onAuthSuccess = { }
            )
        }
        composable<AuthRoute.SignUp> {
            SignUpScreen(
                onBack = { navController.popBackStack() },
                onNavigateSignIn = { navController.navigate(AuthRoute.SignIn) },
                onAuthSuccess = { }
            )
        }
        composable<AuthRoute.ForgotPassword> {
            ForgotPasswordScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun AuthenticatedZingShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(user.uid) { ZingRepository(context.applicationContext) }
    val playbackController = remember(user.uid) { PlaybackController(context.applicationContext, repository) }

    DisposableEffect(user.uid) {
        onDispose {
            playbackController.release()
        }
    }

    val viewModel: MainViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                MainViewModel(
                    repository = repository,
                    playbackController = playbackController,
                    currentUserId = user.uid
                )
            }
        }
    )

    val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()

    // Graceful runtime notification permission request on Android 13+ for foreground playback controls
    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )
    LaunchedEffect(Unit) {
        viewModel.checkLocalAudioPermission(context)
        if (!askedNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    if (onboardingCompleted == null) {
        ZingMusicTheme(darkTheme = true) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ZingObsidian),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ZingBrandLogo(size = 72.dp, cornerRadius = 18.dp)
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = ZingGold)
                }
            }
        }
        return
    }

    if (onboardingCompleted == false) {
        ZingMusicTheme(darkTheme = true) {
            OnboardingScreen(
                initialDisplayName = user.displayName?.ifBlank { null } ?: "Zing Listener",
                email = user.email ?: "",
                onCompleteOnboarding = { name, quality, downloadWifi ->
                    viewModel.completeOnboarding(name, quality, downloadWifi)
                }
            )
        }
        return
    }

    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val feed by viewModel.homeFeed.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalogUiState.collectAsStateWithLifecycle()
    val backendHealth by viewModel.backendHealth.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val downloadsList by viewModel.downloadsState.collectAsStateWithLifecycle()
    val likedSongs by viewModel.likedSongs.collectAsStateWithLifecycle()
    val likedSongIds by viewModel.likedSongIds.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val adminCatalog by viewModel.adminCatalog.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isSyncingDrive by viewModel.isSyncingDrive.collectAsStateWithLifecycle()
    val isConnectingDrive by viewModel.isConnectingDrive.collectAsStateWithLifecycle()
    val driveFolders by viewModel.driveFolders.collectAsStateWithLifecycle()
    val isLoadingDriveFolders by viewModel.isLoadingDriveFolders.collectAsStateWithLifecycle()
    val canLoadMoreCatalog by viewModel.canLoadMoreCatalog.collectAsStateWithLifecycle()
    val isLoadingMoreCatalog by viewModel.isLoadingMoreCatalog.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshBackendHealth(silent = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launchExternalAuthUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }.onFailure {
            viewModel.showMessage("No browser found to open Google Drive authorization.")
        }
    }

    val downloadsMap = remember(downloadsList) { downloadsList.associateBy { it.songId } }

    var pendingPlaylistSong by remember { mutableStateOf<Song?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val signOutAction: () -> Unit = {
        AuthManager.signOut(
            context = context,
            scope = scope,
            onBeforeAuthSignOut = { playbackController.stopAndClear() }
        )
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isImmersedPlayer = currentDestination?.hasRoute<MainRoute.FullPlayer>() == true ||
        currentDestination?.hasRoute<MainRoute.Lyrics>() == true

    val navigateTab: (MainRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    ZingMusicTheme(
        darkTheme = localPrefs.themeMode == ThemeMode.DARK,
        followSystem = localPrefs.themeMode == ThemeMode.SYSTEM
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0.dp),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!isImmersedPlayer) {
                        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
                            if (playbackState.currentSong != null) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    onOpenFullPlayer = { navController.navigate(MainRoute.FullPlayer) },
                                    onTogglePlayPause = { playbackController.togglePlayPause() },
                                    onSkipNext = { playbackController.skipNext() }
                                )
                            }
                            if (!isWideScreen) {
                                ZingBottomNavBar(
                                    isHome = currentDestination?.hasRoute<MainRoute.Home>() == true,
                                    isSearch = currentDestination?.hasRoute<MainRoute.Search>() == true ||
                                        currentDestination?.hasRoute<MainRoute.SearchResults>() == true,
                                    isLibrary = currentDestination?.hasRoute<MainRoute.Library>() == true,
                                    onSelectHome = { navigateTab(MainRoute.Home) },
                                    onSelectSearch = { navigateTab(MainRoute.Search) },
                                    onSelectLibrary = { navigateTab(MainRoute.Library) }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWideScreen && !isImmersedPlayer) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.statusBarsPadding()
                        ) {
                            Spacer(Modifier.height(12.dp))
                            ZingBrandLogo(size = 38.dp, cornerRadius = 10.dp)
                            Spacer(Modifier.height(16.dp))
                            NavigationRailItem(
                                selected = currentDestination?.hasRoute<MainRoute.Home>() == true,
                                onClick = { navigateTab(MainRoute.Home) },
                                icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                                label = { Text("Home") }
                            )
                            NavigationRailItem(
                                selected = currentDestination?.hasRoute<MainRoute.Search>() == true ||
                                    currentDestination?.hasRoute<MainRoute.SearchResults>() == true,
                                onClick = { navigateTab(MainRoute.Search) },
                                icon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                                label = { Text("Search") }
                            )
                            NavigationRailItem(
                                selected = currentDestination?.hasRoute<MainRoute.Library>() == true,
                                onClick = { navigateTab(MainRoute.Library) },
                                icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = "Library") },
                                label = { Text("Library") }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .then(if (!isImmersedPlayer) Modifier.statusBarsPadding() else Modifier)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = MainRoute.Home
                        ) {
                            composable<MainRoute.Home> {
                                HomeDashboardScreen(
                                    displayName = userProfile?.displayName?.ifBlank { null }
                                        ?: user.displayName?.ifBlank { null }
                                        ?: "Listener",
                                    feed = feed,
                                    catalogState = catalogState,
                                    backendHealth = backendHealth,
                                    recentlyPlayed = recentlyPlayed,
                                    likedSongs = likedSongs,
                                    likedSongIds = likedSongIds,
                                    playlists = playlists,
                                    downloadsMap = downloadsMap,
                                    currentSongId = playbackState.currentSong?.id,
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onDownloadSong = { viewModel.downloadSong(it) },
                                    onRemoveDownload = { viewModel.removeDownload(it) },
                                    onOpenSearch = { navigateTab(MainRoute.Search) },
                                    onOpenAllSongs = { navController.navigate(MainRoute.AllSongs) },
                                    onOpenCloudMusic = { navController.navigate(MainRoute.CloudMusic) },
                                    onOpenDownloadedSongs = { navController.navigate(MainRoute.DownloadedSongs) },
                                    onOpenLocalMusic = { navController.navigate(MainRoute.LocalMusic) },
                                    onOpenLikedSongs = { navController.navigate(MainRoute.LikedSongs) },
                                    onOpenPlaylist = { navController.navigate(MainRoute.PlaylistDetails(it)) },
                                    onOpenArtist = { navController.navigate(MainRoute.ArtistDetails(it)) },
                                    onOpenAlbum = { album, artist -> navController.navigate(MainRoute.AlbumDetails(album, artist)) },
                                    onOpenLanguageSearch = { lang ->
                                        viewModel.updateSearchQuery(lang)
                                        navController.navigate(MainRoute.SearchResults(lang))
                                    },
                                    onOpenGenreSearch = { genre ->
                                        viewModel.updateSearchQuery(genre)
                                        navController.navigate(MainRoute.SearchResults(genre))
                                    },
                                    onOpenProfile = { navController.navigate(MainRoute.UserProfile) },
                                    onOpenSettings = { navController.navigate(MainRoute.Settings) },
                                    onRefreshBackend = { viewModel.refreshBackendHealth(silent = false) }
                                )
                            }

                            composable<MainRoute.Search> {
                                SearchScreen(
                                    query = searchQuery,
                                    feed = feed,
                                    searchHistory = searchHistory,
                                    onQueryChange = { viewModel.updateSearchQuery(it) },
                                    onSubmitSearch = { viewModel.submitSearch(it) },
                                    onClearHistory = { viewModel.clearSearchHistory() },
                                    onOpenSearchResults = { q -> navController.navigate(MainRoute.SearchResults(q)) }
                                )
                            }

                            composable<MainRoute.SearchResults> { entry ->
                                val route = entry.toRoute<MainRoute.SearchResults>()
                                SearchResultsScreen(
                                    initialQuery = route.initialQuery,
                                    query = searchQuery,
                                    feed = feed,
                                    playlists = playlists,
                                    likedSongIds = likedSongIds,
                                    downloadsMap = downloadsMap,
                                    currentSongId = playbackState.currentSong?.id,
                                    onQueryChange = { viewModel.updateSearchQuery(it) },
                                    onBack = { navController.popBackStack() },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onDownloadSong = { viewModel.downloadSong(it) },
                                    onRemoveDownload = { viewModel.removeDownload(it) },
                                    onOpenArtist = { navController.navigate(MainRoute.ArtistDetails(it)) },
                                    onOpenAlbum = { alb, art -> navController.navigate(MainRoute.AlbumDetails(alb, art)) },
                                    onOpenPlaylist = { navController.navigate(MainRoute.PlaylistDetails(it)) }
                                )
                            }

                            composable<MainRoute.Library> {
                                LibraryHubScreen(
                                    feed = feed,
                                    likedSongs = likedSongs,
                                    playlists = playlists,
                                    storageStats = storageStats,
                                    onOpenLikedSongs = { navController.navigate(MainRoute.LikedSongs) },
                                    onOpenPlaylists = { navController.navigate(MainRoute.Playlists) },
                                    onOpenPlaylistDetails = { navController.navigate(MainRoute.PlaylistDetails(it)) },
                                    onOpenDownloadedSongs = { navController.navigate(MainRoute.DownloadedSongs) },
                                    onOpenDownloadManager = { navController.navigate(MainRoute.DownloadManagement) },
                                    onOpenLocalMusic = { navController.navigate(MainRoute.LocalMusic) },
                                    onOpenCloudMusic = { navController.navigate(MainRoute.CloudMusic) },
                                    onOpenAllSongs = { navController.navigate(MainRoute.AllSongs) },
                                    onOpenArtist = { navController.navigate(MainRoute.ArtistDetails(it)) },
                                    onOpenAlbum = { alb, art -> navController.navigate(MainRoute.AlbumDetails(alb, art)) },
                                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) }
                                )
                            }

                            composable<MainRoute.LikedSongs> {
                                LikedSongsScreen(
                                    likedSongs = likedSongs,
                                    feed = feed,
                                    downloadsMap = downloadsMap,
                                    currentSongId = playbackState.currentSong?.id,
                                    onBack = { navController.popBackStack() },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onDownloadSong = { viewModel.downloadSong(it) },
                                    onRemoveDownload = { viewModel.removeDownload(it) }
                                )
                            }

                            composable<MainRoute.Playlists> {
                                PlaylistsScreen(
                                    playlists = playlists,
                                    onBack = { navController.popBackStack() },
                                    onOpenPlaylist = { navController.navigate(MainRoute.PlaylistDetails(it)) },
                                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                    onRenamePlaylist = { id, newName -> viewModel.renamePlaylist(id, newName) },
                                    onDeletePlaylist = { id -> viewModel.deletePlaylist(id) }
                                )
                            }

                            composable<MainRoute.PlaylistDetails> { entry ->
                                val route = entry.toRoute<MainRoute.PlaylistDetails>()
                                val playlist = playlists.firstOrNull { it.id == route.playlistId }
                                val tracks by remember(route.playlistId) {
                                    viewModel.observePlaylistTracks(route.playlistId)
                                }.collectAsStateWithLifecycle(initialValue = emptyList())

                                PlaylistDetailsScreen(
                                    playlist = playlist,
                                    tracks = tracks,
                                    feed = feed,
                                    likedSongIds = likedSongIds,
                                    downloadsMap = downloadsMap,
                                    currentSongId = playbackState.currentSong?.id,
                                    onBack = { navController.popBackStack() },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onRemoveTrack = { trackId -> viewModel.removeTrackFromPlaylist(route.playlistId, trackId) },
                                    onReorderTrack = { from, to -> viewModel.movePlaylistTrack(route.playlistId, tracks, from, to) },
                                    onRenamePlaylist = { newName -> viewModel.renamePlaylist(route.playlistId, newName) },
                                    onDeletePlaylist = { viewModel.deletePlaylist(route.playlistId) }
                                )
                            }

                            composable<MainRoute.ArtistDetails> { entry ->
                                val route = entry.toRoute<MainRoute.ArtistDetails>()
                                ArtistDetailsScreen(
                                    artistName = route.artistName,
                                    feed = feed,
                                    likedSongIds = likedSongIds,
                                    downloadsMap = downloadsMap,
                                    currentSongId = playbackState.currentSong?.id,
                                    onBack = { navController.popBackStack() },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onDownloadSong = { viewModel.downloadSong(it) },
                                    onRemoveDownload = { viewModel.removeDownload(it) }
                                )
                            }

                            composable<MainRoute.AlbumDetails> { entry ->
                                val route = entry.toRoute<MainRoute.AlbumDetails>()
                                AlbumDetailsScreen(
                                    albumName = route.albumName,
                                    artistName = route.artistName,
                                    feed = feed,
                                    likedSongIds = likedSongIds,
                                    downloadsMap = downloadsMap,
                                    currentSongId = playbackState.currentSong?.id,
                                    onBack = { navController.popBackStack() },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onDownloadSong = { viewModel.downloadSong(it) },
                                    onRemoveDownload = { viewModel.removeDownload(it) }
                                )
                            }

                            composable<MainRoute.AllSongs> {
                                AllSongsScreen(
                                    feed = feed,
                                    likedSongIds = likedSongIds,
                                    downloadsMap = downloadsMap,
                                    currentSongId = playbackState.currentSong?.id,
                                    canLoadMoreCatalog = canLoadMoreCatalog,
                                    isLoadingMoreCatalog = isLoadingMoreCatalog,
                                    onLoadMoreCatalog = { viewModel.loadMoreCatalogSongs() },
                                    onBack = { navController.popBackStack() },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onDownloadSong = { viewModel.downloadSong(it) },
                                    onRemoveDownload = { viewModel.removeDownload(it) }
                                )
                            }

                            composable<MainRoute.CloudMusic> {
                                CloudMusicScreen(
                                    feed = feed,
                                    likedSongIds = likedSongIds,
                                    downloadsMap = downloadsMap,
                                    currentSongId = playbackState.currentSong?.id,
                                    canLoadMoreCatalog = canLoadMoreCatalog,
                                    isLoadingMoreCatalog = isLoadingMoreCatalog,
                                    onLoadMoreCatalog = { viewModel.loadMoreCatalogSongs() },
                                    onBack = { navController.popBackStack() },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onDownloadSong = { viewModel.downloadSong(it) },
                                    onRemoveDownload = { viewModel.removeDownload(it) }
                                )
                            }

                            composable<MainRoute.LocalMusic> {
                                LocalMusicScreen(
                                    localSongs = feed.localSongs,
                                    hasAudioPermission = hasAudioPermission,
                                    likedSongIds = likedSongIds,
                                    downloadsMap = downloadsMap,
                                    currentSongId = playbackState.currentSong?.id,
                                    onPermissionResult = { granted -> viewModel.onAudioPermissionResult(granted) },
                                    onRefreshLocal = { viewModel.refreshLocalAudio() },
                                    onBack = { navController.popBackStack() },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onOpenArtist = { navController.navigate(MainRoute.ArtistDetails(it)) },
                                    onOpenAlbum = { alb, art -> navController.navigate(MainRoute.AlbumDetails(alb, art)) }
                                )
                            }

                            composable<MainRoute.DownloadedSongs> {
                                DownloadedSongsScreen(
                                    downloadedSongs = feed.downloadedSongs,
                                    downloadsMap = downloadsMap,
                                    storageStats = storageStats,
                                    likedSongIds = likedSongIds,
                                    currentSongId = playbackState.currentSong?.id,
                                    onBack = { navController.popBackStack() },
                                    onPlaySong = { song, queue -> viewModel.playSong(song, queue) },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onRemoveDownload = { viewModel.removeDownload(it) }
                                )
                            }

                            composable<MainRoute.FullPlayer> {
                                FullPlayerScreen(
                                    playbackState = playbackState,
                                    audioQuality = localPrefs.audioQuality,
                                    isLiked = playbackState.currentSong?.let { likedSongIds.contains(it.id) } ?: false,
                                    downloadEntity = playbackState.currentSong?.let { downloadsMap[it.id] },
                                    onBack = { navController.popBackStack() },
                                    onTogglePlayPause = { playbackController.togglePlayPause() },
                                    onSeekTo = { playbackController.seekTo(it) },
                                    onNext = { playbackController.skipNext() },
                                    onPrevious = { playbackController.skipPrevious() },
                                    onToggleShuffle = { playbackController.toggleShuffle() },
                                    onCycleRepeat = { playbackController.cycleRepeatMode() },
                                    onToggleLike = { viewModel.toggleLike(it) },
                                    onAddToPlaylist = { pendingPlaylistSong = it },
                                    onDownload = { viewModel.downloadSong(it) },
                                    onOpenLyrics = { navController.navigate(MainRoute.Lyrics) },
                                    onSelectQueueItem = { item -> viewModel.playSong(item, playbackState.queue) },
                                    onRemoveQueueItem = { idx -> viewModel.removeFromQueue(idx) },
                                    onRetryPlayback = { viewModel.retryPlayback() },
                                    onDismissError = { playbackController.dismissError() }
                                )
                            }

                            composable<MainRoute.Lyrics> {
                                SynchronizedLyricsScreen(
                                    playbackState = playbackState,
                                    onBack = { navController.popBackStack() },
                                    onSeekTo = { playbackController.seekTo(it) },
                                    onTogglePlayPause = { playbackController.togglePlayPause() }
                                )
                            }

                            composable<MainRoute.Settings> {
                                SettingsScreen(
                                    prefs = localPrefs,
                                    userProfile = userProfile,
                                    storageStats = storageStats,
                                    backendHealth = backendHealth,
                                    isAdmin = isAdmin,
                                    isConnectingDrive = isConnectingDrive,
                                    isSyncingDrive = isSyncingDrive,
                                    driveFolders = driveFolders,
                                    isLoadingDriveFolders = isLoadingDriveFolders,
                                    onBack = { navController.popBackStack() },
                                    onUpdateTheme = { viewModel.updatePreferences(themeMode = it) },
                                    onUpdateQuality = { viewModel.updatePreferences(quality = it) },
                                    onUpdateGapless = { viewModel.updatePreferences(gaplessPlayback = it) },
                                    onUpdateStreamWifi = { viewModel.updatePreferences(streamOnWifiOnly = it) },
                                    onUpdateDownloadWifi = { viewModel.updatePreferences(downloadOnWifiOnly = it) },
                                    onRefreshBackend = { viewModel.refreshBackendHealth(silent = false) },
                                    onConnectDrive = { viewModel.startDriveConnect(launchExternalAuthUrl) },
                                    onDisconnectDrive = { viewModel.disconnectDrive() },
                                    onLoadDriveFolders = { q -> viewModel.loadDriveFolders(q) },
                                    onSelectDriveFolder = { id -> viewModel.selectDriveFolder(id) },
                                    onTriggerSync = { viewModel.triggerAdminDriveSync(forceFull = false) },
                                    onClearCache = { viewModel.clearCache() },
                                    onOpenProfile = { navController.navigate(MainRoute.UserProfile) },
                                    onOpenDownloadManager = { navController.navigate(MainRoute.DownloadManagement) },
                                    onOpenAdminCatalog = {
                                        if (isAdmin) navController.navigate(MainRoute.AdminCatalog)
                                    },
                                    onSignOut = signOutAction
                                )
                            }

                            composable<MainRoute.UserProfile> {
                                UserProfileScreen(
                                    userProfile = userProfile,
                                    emailFallback = user.email ?: "",
                                    photoFallback = user.photoUrl?.toString() ?: "",
                                    accountCreatedMs = user.metadata?.creationTimestamp ?: 0L,
                                    providerLabel = AuthManager.getPrimaryProviderLabel(user),
                                    likedCount = likedSongs.size,
                                    playlistCount = playlists.size,
                                    downloadedCount = storageStats.downloadedCount,
                                    onBack = { navController.popBackStack() },
                                    onUpdateDisplayName = { name -> viewModel.updatePreferences(displayName = name) },
                                    onSignOut = signOutAction
                                )
                            }

                            composable<MainRoute.DownloadManagement> {
                                DownloadManagementScreen(
                                    downloads = downloadsList,
                                    storageStats = storageStats,
                                    onBack = { navController.popBackStack() },
                                    onCancelDownload = { viewModel.cancelDownload(it) },
                                    onRetryDownload = { viewModel.retryDownload(it) },
                                    onRemoveDownload = { viewModel.removeDownload(it) },
                                    onClearCache = { viewModel.clearCache() }
                                )
                            }

                            composable<MainRoute.AdminCatalog> {
                                AdminCatalogScreen(
                                    catalog = adminCatalog,
                                    syncStatus = syncStatus,
                                    backendHealth = backendHealth,
                                    isSyncing = isSyncingDrive,
                                    isConnectingDrive = isConnectingDrive,
                                    driveFolders = driveFolders,
                                    isLoadingDriveFolders = isLoadingDriveFolders,
                                    onBack = { navController.popBackStack() },
                                    onConnectDrive = { viewModel.startDriveConnect(launchExternalAuthUrl) },
                                    onLoadDriveFolders = { q -> viewModel.loadDriveFolders(q) },
                                    onSelectDriveFolder = { id -> viewModel.selectDriveFolder(id) },
                                    onTriggerSync = { forceFull -> viewModel.triggerAdminDriveSync(forceFull) },
                                    onUpdateSong = { id, title, artist, album, genre, lang, status ->
                                        viewModel.updateAdminSongMetadata(id, title, artist, album, genre, lang, status)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        pendingPlaylistSong?.let { targetSong ->
            AddToPlaylistSheet(
                song = targetSong,
                playlists = playlists,
                onDismiss = { pendingPlaylistSong = null },
                onSelectPlaylist = { playlistId ->
                    viewModel.addSongToPlaylist(playlistId, targetSong)
                },
                onCreateNewPlaylist = { newName ->
                    viewModel.createPlaylist(newName) { createdId ->
                        viewModel.addSongToPlaylist(createdId, targetSong)
                    }
                }
            )
        }
    }
}

@Composable
private fun ZingBottomNavBar(
    isHome: Boolean,
    isSearch: Boolean,
    isLibrary: Boolean,
    onSelectHome: () -> Unit,
    onSelectSearch: () -> Unit,
    onSelectLibrary: () -> Unit
) {
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = isHome,
            onClick = onSelectHome,
            icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
            label = { Text("Home") },
            colors = itemColors,
            modifier = Modifier.testTag("nav_home")
        )
        NavigationBarItem(
            selected = isSearch,
            onClick = onSelectSearch,
            icon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
            label = { Text("Search") },
            colors = itemColors,
            modifier = Modifier.testTag("nav_search")
        )
        NavigationBarItem(
            selected = isLibrary,
            onClick = onSelectLibrary,
            icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = "Your Library") },
            label = { Text("Library") },
            colors = itemColors,
            modifier = Modifier.testTag("nav_library")
        )
    }
}

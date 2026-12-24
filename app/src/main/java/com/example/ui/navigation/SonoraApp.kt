package com.example.ui.navigation

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import android.content.pm.PackageManager
import com.example.R
import com.example.core.compat.DeviceCompat
import com.example.ui.SonoraViewModel
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.NowPlayingOverlay
import com.example.ui.components.SonoraTopBar
import com.example.ui.screens.AudioLabScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryCategoryScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SongsScreen
import com.example.ui.screens.TrackRowActions
import com.example.ui.screens.YouTubeMusicScreen
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

private data class TopLevelDestination(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val TOP_LEVEL_DESTINATIONS =
  listOf(
    TopLevelDestination(
      route = Routes.HOME,
      labelRes = R.string.nav_home,
      selectedIcon = Icons.Filled.Home,
      unselectedIcon = Icons.Outlined.Home,
      testTag = "nav_home",
    ),
    TopLevelDestination(
      route = Routes.SONGS,
      labelRes = R.string.nav_library,
      selectedIcon = Icons.Filled.MusicNote,
      unselectedIcon = Icons.Outlined.MusicNote,
      testTag = "nav_songs",
    ),
    TopLevelDestination(
      route = Routes.PLAYLISTS,
      labelRes = R.string.nav_playlists,
      selectedIcon = Icons.Filled.LibraryMusic,
      unselectedIcon = Icons.Outlined.LibraryMusic,
      testTag = "nav_playlists",
    ),
    TopLevelDestination(
      route = Routes.YOUTUBE_MUSIC,
      labelRes = R.string.nav_youtube_music,
      selectedIcon = Icons.Filled.OndemandVideo,
      unselectedIcon = Icons.Outlined.OndemandVideo,
      testTag = "nav_youtube_music",
    ),
  )

@Composable
fun SonoraApp(viewModel: SonoraViewModel) {
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = backStackEntry?.destination
  val currentRoute = currentDestination?.route ?: Routes.HOME

  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val playlists by viewModel.playlists.collectAsStateWithLifecycle()
  val allPlaylistTracks by viewModel.allPlaylistTracks.collectAsStateWithLifecycle()
  val audioFolders by viewModel.audioFolders.collectAsStateWithLifecycle()
  val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
  val isScanningLibrary by viewModel.isScanningLibrary.collectAsStateWithLifecycle()
  val scanMessage by viewModel.scanMessage.collectAsStateWithLifecycle()
  val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val playbackQueue by viewModel.playbackQueue.collectAsStateWithLifecycle()
  val pendingYouTubeUrl by viewModel.pendingYouTubeUrl.collectAsStateWithLifecycle()
  val openYouTubeTabEvent by viewModel.openYouTubeTabEvent.collectAsStateWithLifecycle()
  val favoritesCount by viewModel.favoritesCount.collectAsStateWithLifecycle()
  val recentCount by viewModel.recentCount.collectAsStateWithLifecycle()
  val mostPlayedCount by viewModel.mostPlayedCount.collectAsStateWithLifecycle()
  val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
  val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
  val hasAllFilesAccess by viewModel.hasAllFilesAccess.collectAsStateWithLifecycle()
  val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val sleepTimerFinishedMessage by
    viewModel.sleepTimerFinishedMessage.collectAsStateWithLifecycle()
  val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
  val audioLabState by viewModel.audioLabState.collectAsStateWithLifecycle()

  var savedNowPlayingOpen by rememberSaveable { mutableStateOf(false) }
  var isNowPlayingMounted by rememberSaveable { mutableStateOf(savedNowPlayingOpen) }
  var hasVisitedYouTubeTab by rememberSaveable { mutableStateOf(false) }
  var promptedNotifOnce by rememberSaveable { mutableStateOf(false) }
  var promptedRecordAudioOnce by rememberSaveable { mutableStateOf(false) }

  val sheetProgress = remember { Animatable(if (savedNowPlayingOpen) 1f else 0f) }
  val progressProvider = remember { { sheetProgress.value } }
  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  var containerHeightPx by remember { mutableFloatStateOf(0f) }
  val effectiveHeightPx =
    if (containerHeightPx > 1f) containerHeightPx else with(density) { 800.dp.toPx() }
  val snackbarHostState = remember { SnackbarHostState() }

  val isYtTabActive = currentRoute == Routes.YOUTUBE_MUSIC
  LaunchedEffect(isYtTabActive, pendingYouTubeUrl) {
    if (isYtTabActive || !pendingYouTubeUrl.isNullOrBlank()) {
      hasVisitedYouTubeTab = true
    }
  }

  // Keep background music alive when pressing Back on the root Home tab.
  val context = LocalContext.current
  BackHandler(enabled = currentRoute == Routes.HOME && !isNowPlayingMounted && isPlaying) {
    (context as? Activity)?.moveTaskToBack(true)
  }

  val expandSheet: () -> Unit = {
    savedNowPlayingOpen = true
    isNowPlayingMounted = true
    scope.launch {
      sheetProgress.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = Spring.StiffnessMedium),
      )
    }
  }
  val collapseSheet: () -> Unit = {
    savedNowPlayingOpen = false
    scope.launch {
      sheetProgress.animateTo(
        targetValue = 0f,
        animationSpec = spring(dampingRatio = 0.94f, stiffness = Spring.StiffnessMedium),
      )
      if (!savedNowPlayingOpen) {
        isNowPlayingMounted = false
      }
    }
  }
  val dragSheetBy: (Float) -> Unit = { deltaYPx ->
    if (!isNowPlayingMounted) isNowPlayingMounted = true
    val next = (sheetProgress.value - deltaYPx / effectiveHeightPx).coerceIn(0f, 1f)
    scope.launch(start = CoroutineStart.UNDISPATCHED) { sheetProgress.snapTo(next) }
  }
  val settleSheet: (Float) -> Unit = { velocityYPxPerSec ->
    val flickUp = velocityYPxPerSec < -600f
    val flickDown = velocityYPxPerSec > 600f
    val shouldExpand =
      when {
        flickUp -> true
        flickDown -> false
        savedNowPlayingOpen -> sheetProgress.value >= 0.72f
        else -> sheetProgress.value >= 0.28f
      }
    savedNowPlayingOpen = shouldExpand
    if (shouldExpand) isNowPlayingMounted = true
    val target = if (shouldExpand) 1f else 0f
    val initialVelNormalized = -velocityYPxPerSec / effectiveHeightPx
    scope.launch {
      sheetProgress.animateTo(
        targetValue = target,
        initialVelocity = initialVelNormalized,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMedium),
      )
      if (!shouldExpand && !savedNowPlayingOpen) {
        isNowPlayingMounted = false
      }
    }
  }

  LaunchedEffect(isNowPlayingMounted, savedNowPlayingOpen, preferences.visualizerOverlayEnabled) {
    viewModel.setVisualizerActive(
      isNowPlayingMounted && savedNowPlayingOpen && preferences.visualizerOverlayEnabled
    )
  }

  LaunchedEffect(sleepTimerFinishedMessage) {
    val msg = sleepTimerFinishedMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeSleepTimerFinishedMessage()
    }
  }

  LaunchedEffect(actionMessage) {
    val msg = actionMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeActionMessage()
    }
  }

  val audioPermissionLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestPermission()) {
      viewModel.refreshPermissions()
    }
  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestPermission()) {
      viewModel.refreshPermissions()
    }
  val recordAudioPermissionLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestPermission()) {
      viewModel.refreshPermissions()
    }

  // Prompt notification permission once on Android 13+ when playback starts so ROM media card shows.
  LaunchedEffect(isPlaying, hasNotificationPermission) {
    if (
      isPlaying &&
        !hasNotificationPermission &&
        !promptedNotifOnce &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
      promptedNotifOnce = true
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> viewModel.refreshPermissions()
        Lifecycle.Event.ON_STOP -> viewModel.persistPlaybackState()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val requestAudioPermission: () -> Unit = {
    audioPermissionLauncher.launch(DeviceCompat.requiredAudioPermission())
  }
  val requestAllFilesAccess: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      runCatching { context.startActivity(DeviceCompat.createAllFilesAccessIntent(context)) }
    } else {
      requestAudioPermission()
    }
  }
  val requestNotificationPermission: () -> Unit = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }
  val requestVisualizerPermissionIfNeeded: () -> Unit = {
    val hasRecord =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasRecord && !promptedRecordAudioOnce) {
      promptedRecordAudioOnce = true
      recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  val trackActions =
    remember(playlists) {
      TrackRowActions(
        playlists = playlists,
        onAddToPlaylist = viewModel::addTrackToPlaylist,
        onCreatePlaylistAndAdd = viewModel::createPlaylistAndAddTrack,
        onAddToQueue = viewModel::addTrackToQueue,
        onDeleteTrack = viewModel::deleteTrackFile,
      )
    }

  val topLevelRoutes = TOP_LEVEL_DESTINATIONS.map { it.route }.toSet()
  val isTopLevel = currentRoute in topLevelRoutes
  val showNavTabs = currentRoute != Routes.SETTINGS
  val showMiniPlayer =
    currentRoute != Routes.AUDIO_LAB &&
      currentRoute != Routes.YOUTUBE_MUSIC &&
      currentRoute != Routes.SETTINGS

  val navigateTopLevel: (String) -> Unit = { route ->
    if (savedNowPlayingOpen || isNowPlayingMounted) {
      collapseSheet()
    }
    if (route == Routes.HOME) {
      val popped = navController.popBackStack(Routes.HOME, inclusive = false)
      if (!popped && currentRoute != Routes.HOME) {
        navController.navigate(Routes.HOME) {
          popUpTo(navController.graph.findStartDestination().id) { saveState = false }
          launchSingleTop = true
        }
      }
    } else {
      navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
    }
  }

  LaunchedEffect(openYouTubeTabEvent) {
    if (openYouTubeTabEvent) {
      navigateTopLevel(Routes.YOUTUBE_MUSIC)
      viewModel.consumeOpenYouTubeTabEvent()
    }
  }

  val navigateTo: (String) -> Unit = { route ->
    if (route in topLevelRoutes) {
      navigateTopLevel(route)
    } else {
      navController.navigate(route) { launchSingleTop = true }
    }
  }

  val (screenTitle, screenSubtitle) =
    when (currentRoute) {
      Routes.HOME -> stringResource(R.string.app_name) to null
      Routes.SONGS -> stringResource(R.string.nav_library) to "${allTracks.size} lagu"
      Routes.ALBUMS -> stringResource(R.string.nav_albums) to "Grouped by album"
      Routes.ARTISTS -> stringResource(R.string.nav_artists) to "Grouped by artist"
      Routes.GENRES -> stringResource(R.string.nav_genres) to "Browse music genres"
      Routes.FOLDERS ->
        stringResource(R.string.nav_folders) to
          if (audioFolders.isNotEmpty()) "${audioFolders.size} folder audio" else "Folder audio"
      Routes.PLAYLISTS -> stringResource(R.string.nav_playlists) to "Saved collections"
      Routes.FAVORITES -> stringResource(R.string.nav_favorites) to "Saved favorite tracks"
      Routes.RECENTLY_PLAYED -> stringResource(R.string.nav_recent) to "Listening history"
      Routes.MOST_PLAYED -> stringResource(R.string.nav_most_played) to "Top played tracks"
      Routes.SEARCH -> stringResource(R.string.nav_search) to "Find songs, folders & playlists"
      Routes.YOUTUBE_MUSIC -> stringResource(R.string.nav_youtube_music) to null
      Routes.QUEUE -> stringResource(R.string.nav_queue) to "Up next"
      Routes.EQUALIZER -> stringResource(R.string.nav_equalizer) to "AudioFX & DSP presets"
      Routes.SETTINGS -> stringResource(R.string.nav_settings) to "Theme, codecs & device info"
      Routes.AUDIO_LAB ->
        stringResource(R.string.audio_lab_title) to stringResource(R.string.audio_lab_subtitle)
      else -> stringResource(R.string.app_name) to null
    }

  Box(
    modifier =
      Modifier.fillMaxSize().onSizeChanged { size -> containerHeightPx = size.height.toFloat() }
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useNavRail = maxWidth >= 600.dp

      Row(modifier = Modifier.fillMaxSize()) {
        if (useNavRail && showNavTabs) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
          ) {
            TOP_LEVEL_DESTINATIONS.forEach { dest ->
              val selected =
                currentDestination?.hierarchy?.any { it.route == dest.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTopLevel(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
        }

        Scaffold(
          modifier = Modifier.weight(1f),
          containerColor = MaterialTheme.colorScheme.background,
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
          topBar = {
            if (currentRoute != Routes.YOUTUBE_MUSIC) {
              SonoraTopBar(
                title = screenTitle,
                subtitle = screenSubtitle,
                showBack = !isTopLevel,
                onBack = { navController.popBackStack() },
                showHomeActions = currentRoute == Routes.HOME,
                onSearchClick = { navigateTo(Routes.SEARCH) },
                onEqualizerClick = { navigateTo(Routes.EQUALIZER) },
                onAudioLabClick = { navigateTo(Routes.AUDIO_LAB) },
                onSettingsClick = { navigateTo(Routes.SETTINGS) },
              )
            }
          },
          bottomBar = {
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
              if (showMiniPlayer) {
                MiniPlayerHost(
                  viewModel = viewModel,
                  onOpenNowPlaying = expandSheet,
                  expandProgressProvider = progressProvider,
                  onDragDelta = dragSheetBy,
                  onDragEnd = settleSheet,
                )
              }
              if (!useNavRail && showNavTabs) {
                NavigationBar(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                  windowInsets = WindowInsets(0, 0, 0, 0),
                ) {
                  TOP_LEVEL_DESTINATIONS.forEach { dest ->
                    val selected =
                      currentDestination?.hierarchy?.any { it.route == dest.route } == true
                    NavigationBarItem(
                      selected = selected,
                      onClick = { navigateTopLevel(dest.route) },
                      icon = {
                        Icon(
                          imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                          contentDescription = stringResource(dest.labelRes),
                        )
                      },
                      label = { Text(stringResource(dest.labelRes)) },
                      modifier = Modifier.testTag(dest.testTag),
                    )
                  }
                }
              }
            }
          },
        ) { innerPadding ->
          val listPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())

          Box(
            modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding())
          ) {
            // Persistent YouTube Music WebView host: hidden via View.INVISIBLE when inactive so
            // Home tab taps are never intercepted and background audio continues seamlessly.
            if (hasVisitedYouTubeTab) {
              Box(
                modifier =
                  Modifier.fillMaxSize()
                    .zIndex(if (isYtTabActive) 2f else 0f)
                    .then(
                      if (isYtTabActive) Modifier.windowInsetsPadding(WindowInsets.statusBars)
                      else Modifier
                    )
                    .background(MaterialTheme.colorScheme.background)
              ) {
                YouTubeMusicScreen(
                  isVisible = isYtTabActive,
                  targetUrl = pendingYouTubeUrl,
                  onConsumeTargetUrl = viewModel::consumePendingYouTubeUrl,
                  onMediaUpdate = viewModel::onYouTubeMediaUpdate,
                  onRegisterController = viewModel::registerYouTubeController,
                  contentPadding = listPadding,
                )
              }
            }

            // Standard NavHost sits cleanly on top when YT Music is not the active tab.
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .zIndex(if (isYtTabActive) 0f else 1f)
                  .graphicsLayer { alpha = if (isYtTabActive) 0f else 1f }
                  .background(MaterialTheme.colorScheme.background)
            ) {
              NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize(),
                enterTransition = { fadeIn(animationSpec = tween(110)) },
                exitTransition = { fadeOut(animationSpec = tween(90)) },
                popEnterTransition = { fadeIn(animationSpec = tween(110)) },
                popExitTransition = { fadeOut(animationSpec = tween(90)) },
              ) {
                composable(Routes.HOME) {
                  HomeScreen(
                    trackCount = allTracks.size,
                    folderCount = audioFolders.size,
                    playlistCount = playlists.size,
                    favoritesCount = favoritesCount,
                    recentCount = recentCount,
                    mostPlayedCount = mostPlayedCount,
                    onNavigate = navigateTo,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.SONGS) {
                  SongsScreen(
                    tracks = allTracks,
                    folderCount = audioFolders.size,
                    hasAllFilesAccess = hasAllFilesAccess,
                    currentTrackId = currentTrack?.id,
                    isScanning = isScanningLibrary,
                    scanMessage = scanMessage,
                    sortOrder = preferences.sortOrder,
                    trackActions = trackActions,
                    onSelectSort = viewModel::setSortOrder,
                    onRequestAllFilesAccess = requestAllFilesAccess,
                    onRescan = viewModel::rescanLocalLibrary,
                    onPlayTrack = viewModel::playTrack,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.ALBUMS) {
                  LibraryCategoryScreen(
                    categoryTitle = "Albums",
                    categorySubtitle = "Aktifkan Akses Semua File untuk menampilkan lagu.",
                    tracks = allTracks,
                    hasAllFilesAccess = hasAllFilesAccess,
                    currentTrackId = currentTrack?.id,
                    sortOrder = preferences.sortOrder,
                    trackActions = trackActions,
                    onSelectSort = viewModel::setSortOrder,
                    onRequestAllFilesAccess = requestAllFilesAccess,
                    onPlayTrack = viewModel::playTrack,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.ARTISTS) {
                  LibraryCategoryScreen(
                    categoryTitle = "Artists",
                    categorySubtitle = "Aktifkan Akses Semua File untuk menampilkan lagu.",
                    tracks = allTracks,
                    hasAllFilesAccess = hasAllFilesAccess,
                    currentTrackId = currentTrack?.id,
                    sortOrder = preferences.sortOrder,
                    trackActions = trackActions,
                    onSelectSort = viewModel::setSortOrder,
                    onRequestAllFilesAccess = requestAllFilesAccess,
                    onPlayTrack = viewModel::playTrack,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.GENRES) {
                  LibraryCategoryScreen(
                    categoryTitle = "Genres",
                    categorySubtitle = "Aktifkan Akses Semua File untuk menampilkan lagu.",
                    tracks = allTracks,
                    hasAllFilesAccess = hasAllFilesAccess,
                    currentTrackId = currentTrack?.id,
                    sortOrder = preferences.sortOrder,
                    trackActions = trackActions,
                    onSelectSort = viewModel::setSortOrder,
                    onRequestAllFilesAccess = requestAllFilesAccess,
                    onPlayTrack = viewModel::playTrack,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.FOLDERS) {
                  FoldersScreen(
                    folders = audioFolders,
                    hasAllFilesAccess = hasAllFilesAccess,
                    currentTrackId = currentTrack?.id,
                    isScanning = isScanningLibrary,
                    scanMessage = scanMessage,
                    trackActions = trackActions,
                    onRequestAllFilesAccess = requestAllFilesAccess,
                    onRescan = viewModel::rescanLocalLibrary,
                    onPlayTrack = viewModel::playTrack,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.PLAYLISTS) {
                  PlaylistsScreen(
                    playlists = playlists,
                    allPlaylistTracks = allPlaylistTracks,
                    currentTrackId = currentTrack?.id,
                    trackActions = trackActions,
                    onCreatePlaylist = viewModel::createPlaylist,
                    onDeletePlaylist = viewModel::deletePlaylist,
                    onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                    onPlayTrack = viewModel::playTrack,
                    contentPadding = listPadding,
                  )
                }

                // Placeholder route so NavigationBar selected state works while persistent WebView sits on top.
                composable(Routes.YOUTUBE_MUSIC) {
                  Box(modifier = Modifier.fillMaxSize())
                }

                composable(Routes.FAVORITES) {
                  LibraryCategoryScreen(
                    categoryTitle = "Favorites",
                    categorySubtitle = "Lagu favorit akan tampil di sini.",
                    tracks = emptyList(),
                    hasAllFilesAccess = hasAllFilesAccess,
                    currentTrackId = currentTrack?.id,
                    sortOrder = preferences.sortOrder,
                    trackActions = trackActions,
                    onSelectSort = viewModel::setSortOrder,
                    onRequestAllFilesAccess = requestAllFilesAccess,
                    onPlayTrack = viewModel::playTrack,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.RECENTLY_PLAYED) {
                  LibraryCategoryScreen(
                    categoryTitle = "Recently Played",
                    categorySubtitle = "Riwayat lagu yang baru diputar akan tampil di sini.",
                    tracks = emptyList(),
                    hasAllFilesAccess = hasAllFilesAccess,
                    currentTrackId = currentTrack?.id,
                    sortOrder = preferences.sortOrder,
                    trackActions = trackActions,
                    onSelectSort = viewModel::setSortOrder,
                    onRequestAllFilesAccess = requestAllFilesAccess,
                    onPlayTrack = viewModel::playTrack,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.MOST_PLAYED) {
                  LibraryCategoryScreen(
                    categoryTitle = "Most Played",
                    categorySubtitle = "Lagu yang paling sering diputar akan tampil di sini.",
                    tracks = emptyList(),
                    hasAllFilesAccess = hasAllFilesAccess,
                    currentTrackId = currentTrack?.id,
                    sortOrder = preferences.sortOrder,
                    trackActions = trackActions,
                    onSelectSort = viewModel::setSortOrder,
                    onRequestAllFilesAccess = requestAllFilesAccess,
                    onPlayTrack = viewModel::playTrack,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.SEARCH) {
                  SearchScreen(
                    query = searchQuery,
                    onQueryChange = viewModel::updateSearchQuery,
                    tracks = allTracks,
                    currentTrackId = currentTrack?.id,
                    playlists = playlists,
                    trackActions = trackActions,
                    onPlayTrack = viewModel::playTrack,
                    onOpenPlaylists = { navigateTo(Routes.PLAYLISTS) },
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.QUEUE) {
                  QueueScreen(
                    queue = playbackQueue,
                    currentTrackId = currentTrack?.id,
                    onPlayTrack = viewModel::playTrack,
                    onMoveItem = viewModel::moveQueueItem,
                    onRemoveItem = viewModel::removeFromQueue,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.EQUALIZER) {
                  EqualizerScreen(
                    preferences = preferences,
                    capabilities = diagnostics?.effectCapabilities,
                    onSelectPreset = viewModel::setEqPreset,
                    onBandChange = viewModel::setEqBandLevel,
                    onBassBoostChange = viewModel::setBassBoost,
                    onVirtualizerChange = viewModel::setVirtualizer,
                    onLoudnessChange = viewModel::setLoudnessGain,
                    onReset = viewModel::resetEqualizer,
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.SETTINGS) {
                  SettingsScreen(
                    preferences = preferences,
                    diagnostics = diagnostics,
                    hasAudioPermission = hasAudioPermission,
                    hasNotificationPermission = hasNotificationPermission,
                    onThemeModeChange = viewModel::setThemeMode,
                    onDynamicColorChange = viewModel::setDynamicColor,
                    onGaplessChange = viewModel::setGaplessEnabled,
                    onCrossfadeChange = viewModel::setCrossfadeSeconds,
                    onRequestAudioPermission = requestAudioPermission,
                    onRequestNotificationPermission = requestNotificationPermission,
                    onOpenAudioLab = { navigateTo(Routes.AUDIO_LAB) },
                    contentPadding = listPadding,
                  )
                }

                composable(Routes.AUDIO_LAB) {
                  AudioLabScreen(
                    uiState = audioLabState,
                    onSubmitQuery = viewModel::analyzeAudioQuery,
                    onClear = viewModel::clearAudioLab,
                    contentPadding = listPadding,
                  )
                }
              }
            }
          }
        }
      }
    }

    NowPlayingHost(
      viewModel = viewModel,
      isMounted = isNowPlayingMounted,
      expandProgressProvider = progressProvider,
      fullHeightPx = effectiveHeightPx,
      lyricsEnabled = preferences.lyricsOverlayEnabled,
      visualizerEnabled = preferences.visualizerOverlayEnabled,
      onDragDelta = dragSheetBy,
      onDragEnd = settleSheet,
      onDismiss = collapseSheet,
      onToggleVisualizerWithPermission = {
        val turningOn = !preferences.visualizerOverlayEnabled
        if (turningOn) requestVisualizerPermissionIfNeeded()
        viewModel.toggleVisualizerOverlay()
      },
      onNavigateAndMinimize = { route ->
        collapseSheet()
        navigateTo(route)
      },
    )
  }
}

@Composable
private fun MiniPlayerHost(
  viewModel: SonoraViewModel,
  onOpenNowPlaying: () -> Unit,
  expandProgressProvider: () -> Float,
  onDragDelta: (Float) -> Unit,
  onDragEnd: (Float) -> Unit,
) {
  val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
  val artworkUrl by viewModel.activeArtworkUrl.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val positionMs by viewModel.playbackPositionMs.collectAsStateWithLifecycle()
  val durationMs by viewModel.playbackDurationMs.collectAsStateWithLifecycle()

  MiniPlayerBar(
    currentTrack = currentTrack,
    artworkUrl = artworkUrl,
    isPlaying = isPlaying,
    positionMs = positionMs,
    durationMs = durationMs,
    onOpenNowPlaying = onOpenNowPlaying,
    onTogglePlayPause = viewModel::togglePlayPause,
    onSkipNext = viewModel::skipNext,
    expandProgressProvider = expandProgressProvider,
    onDragDelta = onDragDelta,
    onDragEnd = onDragEnd,
  )
}

@Composable
private fun NowPlayingHost(
  viewModel: SonoraViewModel,
  isMounted: Boolean,
  expandProgressProvider: () -> Float,
  fullHeightPx: Float,
  lyricsEnabled: Boolean,
  visualizerEnabled: Boolean,
  onDragDelta: (Float) -> Unit,
  onDragEnd: (Float) -> Unit,
  onDismiss: () -> Unit,
  onToggleVisualizerWithPermission: () -> Unit,
  onNavigateAndMinimize: (String) -> Unit,
) {
  val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
  val artworkUrl by viewModel.activeArtworkUrl.collectAsStateWithLifecycle()
  val queue by viewModel.playbackQueue.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val positionMs by viewModel.playbackPositionMs.collectAsStateWithLifecycle()
  val durationMs by viewModel.playbackDurationMs.collectAsStateWithLifecycle()
  val shuffleEnabled by viewModel.shuffleEnabled.collectAsStateWithLifecycle()
  val repeatAll by viewModel.repeatAll.collectAsStateWithLifecycle()
  val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
  val visualizerBars by viewModel.visualizerBars.collectAsStateWithLifecycle()
  val hasRealVisualizerFft by viewModel.hasRealVisualizerFft.collectAsStateWithLifecycle()
  val sleepTimerRemainingSeconds by
    viewModel.sleepTimerRemainingSeconds.collectAsStateWithLifecycle()

  NowPlayingOverlay(
    isMounted = isMounted,
    expandProgressProvider = expandProgressProvider,
    fullHeightPx = fullHeightPx,
    currentTrack = currentTrack,
    artworkUrl = artworkUrl,
    queue = queue,
    isPlaying = isPlaying,
    positionMs = positionMs,
    durationMs = durationMs,
    shuffleEnabled = shuffleEnabled,
    repeatAll = repeatAll,
    lyricsState = lyricsState,
    lyricsEnabled = lyricsEnabled,
    visualizerEnabled = visualizerEnabled,
    visualizerBars = visualizerBars,
    hasRealVisualizerFft = hasRealVisualizerFft,
    sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
    onDragDelta = onDragDelta,
    onDragEnd = onDragEnd,
    onDismiss = onDismiss,
    onTogglePlayPause = viewModel::togglePlayPause,
    onSkipNext = viewModel::skipNext,
    onSkipPrevious = viewModel::skipPrevious,
    onSeekTo = viewModel::seekTo,
    onToggleShuffle = viewModel::toggleShuffle,
    onToggleRepeat = viewModel::toggleRepeatAll,
    onToggleLyrics = viewModel::toggleLyricsOverlay,
    onToggleVisualizer = onToggleVisualizerWithPermission,
    onStartSleepTimer = viewModel::startSleepTimer,
    onCancelSleepTimer = viewModel::cancelSleepTimer,
    onPlayQueueTrack = viewModel::playTrack,
    onMoveQueueItem = viewModel::moveQueueItem,
    onRemoveQueueItem = viewModel::removeFromQueue,
    onNavigateAndMinimize = onNavigateAndMinimize,
  )
}

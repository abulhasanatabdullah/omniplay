package com.abdullah.omniplay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abdullah.omniplay.data.HiddenFolders
import com.abdullah.omniplay.data.MediaAccess
import com.abdullah.omniplay.data.MediaRepository
import com.abdullah.omniplay.data.SongRepository
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.data.visibleWith
import com.abdullah.omniplay.player.PlaybackController
import com.abdullah.omniplay.player.PlayerActivity
import com.abdullah.omniplay.ui.LibraryNavTab
import com.abdullah.omniplay.ui.LibraryScreen
import com.abdullah.omniplay.ui.LocalLibraryCovered
import com.abdullah.omniplay.ui.MiniPlayer
import com.abdullah.omniplay.ui.MusicScreen
import com.abdullah.omniplay.ui.NowPlayingScreen
import com.abdullah.omniplay.ui.PartialAccessBanner
import com.abdullah.omniplay.ui.PlaylistsScreen
import com.abdullah.omniplay.ui.StateScreen
import com.abdullah.omniplay.ui.isLargeScreen
import com.abdullah.omniplay.ui.theme.OmniPlayTheme

/**
 * Library host. Everything behind the media-read permission lives in [LibraryScreen]; this
 * activity exists to own the permission gate and to hand files off to the player.
 */
class MainActivity : ComponentActivity() {

    /** Set when something outside asks for the Now playing screen. */
    private var nowPlayingAsked by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) nowPlayingAsked = intent.getBooleanExtra(EXTRA_NOW_PLAYING, false)
        setContent {
            OmniPlayTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Root(nowPlayingAsked) { nowPlayingAsked = false }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_NOW_PLAYING, false)) nowPlayingAsked = true
    }

    override fun onResume() {
        super.onResume()
        // Media can change while we are away — a download finishing, a file deleted elsewhere.
        if (MediaAccess.current(this) != MediaAccess.NONE) MediaRepository.get(this).refresh()
        SongRepository.get(this).refresh()
    }

    companion object {
        const val EXTRA_NOW_PLAYING = "now_playing"
    }
}

@Composable
private fun Root(nowPlayingAsked: Boolean, onNowPlayingShown: () -> Unit) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    var access by remember { mutableStateOf(MediaAccess.current(context)) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val granted = access != MediaAccess.NONE

    fun recheck() {
        access = MediaAccess.current(context)
    }
    // Access can be changed in system settings while we are away.
    LifecycleResumeEffect(Unit) {
        recheck()
        onPauseOrDispose {}
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        recheck()
        askedOnce = true
        // A new pick leaves the access level as it was, so the level alone would not show it.
        if (access != MediaAccess.NONE) MediaRepository.get(context).refresh(force = true)
    }

    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            activity.startActivity(
                Intent(Intent.ACTION_VIEW, uri, activity, PlayerActivity::class.java)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
        }
    }

    fun openAppSettings() {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            )
        )
    }

    // Asked separately and only once media access exists: without it the playback notification
    // is silently suppressed on Android 13+, which looks like background playback being broken.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(granted) {
        if (!granted) return@LaunchedEffect
        MediaRepository.get(context).refresh()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (!granted) {
        Box(Modifier.systemBarsPadding()) {
            PermissionGate(
                denied = askedOnce,
                blocked = askedOnce &&
                    !activity.shouldShowRequestPermissionRationale(MediaAccess.permissions().first()),
                onRequest = { launcher.launch(MediaAccess.permissions()) },
                onSettings = ::openAppSettings,
                onOpenFile = { openFile.launch(arrayOf("video/*")) },
            )
        }
        return
    }

    val fullState by MediaRepository.get(context).state.collectAsStateWithLifecycle()
    val hiddenFolders by HiddenFolders.state(context).collectAsStateWithLifecycle()
    // The one place hidden folders are applied: every tab, search, folder cover/count and the
    // Continue watching row read from this filtered state.
    val state = remember(fullState, hiddenFolders) { fullState.visibleWith(hiddenFolders.keys) }
    var currentTab by rememberSaveable { mutableStateOf(LibraryNavTab.VIDEOS) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(nowPlayingAsked) {
        if (!nowPlayingAsked) return@LaunchedEffect
        showNowPlaying = true
        onNowPlayingShown()
    }

    val songLibrary by SongRepository.get(context).state.collectAsStateWithLifecycle()
    val songs = remember(songLibrary, hiddenFolders) {
        songLibrary.songs.filter { it.folderKey !in hiddenFolders.keys }
    }

    // The last song queue comes back paused. Looked at on every visit: the system may have
    // stopped the idle service while the app was away.
    val latestSongs by rememberUpdatedState(songs)
    LifecycleResumeEffect(songLibrary.loading) {
        if (!songLibrary.loading) PlaybackController.restoreQueue(context, latestSongs)
        onPauseOrDispose {}
    }

    CompositionLocalProvider(LocalLibraryCovered provides showNowPlaying) {
    val rail = isLargeScreen()
    // A screen reader must not reach the library behind the Now playing screen.
    Row(if (showNowPlaying) Modifier.clearAndSetSemantics {} else Modifier) {
    if (rail) LibraryRail(currentTab, onSelect = { currentTab = it })
    Scaffold(
        modifier = Modifier.weight(1f),
        bottomBar = {
            Column {
                MiniPlayer(state.videos, songs, onOpenSong = { showNowPlaying = true })
                if (rail) {
                    // The bar keeps clear of the system's own; without it that is left to do here.
                    Spacer(Modifier.navigationBarsPadding())
                } else {
                    NavigationBar {
                        LibraryNavTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.label)) },
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        // Keeps each side's place (open folder, filter, open playlist) while the other shows.
        val tabs = rememberSaveableStateHolder()
        // Beside the rail the tabs must not leave room for the system bars a second time.
        val page = Modifier.padding(padding).then(if (rail) Modifier.consumeWindowInsets(padding) else Modifier)
        if (currentTab == LibraryNavTab.MUSIC) {
            tabs.SaveableStateProvider("music") {
                MusicScreen(songLibrary, songs, page)
            }
        } else if (currentTab == LibraryNavTab.PLAYLISTS) {
            tabs.SaveableStateProvider("playlists") {
                PlaylistsScreen(
                    videos = state.videos,
                    songs = songs,
                    hiddenKeys = hiddenFolders.keys,
                    modifier = page,
                    onPlay = { item, queue -> openPlayer(activity, item, queue, replaceQueue = true) },
                )
            }
        } else tabs.SaveableStateProvider("library") {
        LibraryScreen(
            state = state,
            currentTab = currentTab,
            hasHiddenFolders = hiddenFolders.isNotEmpty(),
            onHideFolder = { HiddenFolders.hide(context, it.key, it.name) },
            onShowFolders = { currentTab = LibraryNavTab.FOLDERS },
            // With nothing picked, "copy a video to this phone" would be the wrong advice.
            emptyContent = if (access == MediaAccess.PARTIAL && fullState.videos.isEmpty()) {
                {
                    StateScreen(
                        Icons.Rounded.Movie,
                        stringResource(R.string.partial_empty_title),
                        stringResource(R.string.partial_empty_body),
                    ) {
                        Button(onClick = { launcher.launch(MediaAccess.permissions()) }) {
                            Text(stringResource(R.string.partial_access_choose))
                        }
                        OutlinedButton(onClick = ::openAppSettings) {
                            Text(stringResource(R.string.partial_access_all))
                        }
                    }
                }
            } else {
                null
            },
            notice = if (access == MediaAccess.PARTIAL && fullState.videos.isNotEmpty()) {
                {
                    PartialAccessBanner(
                        videoCount = fullState.videos.size,
                        onChooseMore = { launcher.launch(MediaAccess.permissions()) },
                        onAllowAll = ::openAppSettings,
                    )
                }
            } else {
                null
            },
            modifier = page,
            onOpen = { item, queue -> openPlayer(activity, item, queue) },
        )
        }
    }
    }
    }
    // Over the library, so that Back returns to it with the music still playing.
    if (showNowPlaying) NowPlayingScreen(songs, onClose = { showNowPlaying = false })
}

private val LibraryNavTab.icon: ImageVector
    get() = when (this) {
        LibraryNavTab.VIDEOS -> Icons.Rounded.Movie
        LibraryNavTab.MUSIC -> Icons.Rounded.MusicNote
        LibraryNavTab.PLAYLISTS -> Icons.AutoMirrored.Rounded.PlaylistPlay
        LibraryNavTab.FOLDERS -> Icons.Rounded.Folder
    }

private val LibraryNavTab.label: Int
    get() = when (this) {
        LibraryNavTab.VIDEOS -> R.string.tab_videos
        LibraryNavTab.MUSIC -> R.string.tab_music
        LibraryNavTab.PLAYLISTS -> R.string.tab_playlists
        LibraryNavTab.FOLDERS -> R.string.tab_folders
    }

/** Takes the place of the bottom bar on a large screen. */
@Composable
private fun LibraryRail(currentTab: LibraryNavTab, onSelect: (LibraryNavTab) -> Unit) {
    NavigationRail(containerColor = NavigationBarDefaults.containerColor) {
        LibraryNavTab.entries.forEach { tab ->
            NavigationRailItem(
                selected = currentTab == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.label)) },
            )
        }
    }
}

@Composable
private fun PermissionGate(
    denied: Boolean,
    blocked: Boolean,
    onRequest: () -> Unit,
    onSettings: () -> Unit,
    onOpenFile: () -> Unit,
) {
    when {
        blocked -> StateScreen(
            Icons.Rounded.Lock,
            stringResource(R.string.permission_blocked_title),
            stringResource(R.string.permission_blocked_body),
        ) {
            Button(onClick = onSettings) { Text(stringResource(R.string.permission_settings)) }
        }
        denied -> StateScreen(
            Icons.Rounded.Shield,
            stringResource(R.string.permission_denied_title),
            stringResource(R.string.permission_denied_body),
        ) {
            Button(onClick = onRequest) { Text(stringResource(R.string.permission_retry)) }
            OutlinedButton(onClick = onOpenFile) { Text(stringResource(R.string.permission_open_file)) }
        }
        else -> StateScreen(
            Icons.Rounded.Movie,
            stringResource(R.string.permission_title),
            stringResource(R.string.permission_body),
        ) {
            Button(onClick = onRequest) { Text(stringResource(R.string.permission_grant)) }
        }
    }
}

private fun openPlayer(
    activity: ComponentActivity,
    item: VideoItem,
    queue: List<VideoItem>,
    replaceQueue: Boolean = false,
) {
    val intent = Intent(activity, PlayerActivity::class.java).apply {
        data = item.uri
        putExtra(PlayerActivity.EXTRA_MEDIA_ID, item.id)
        putExtra(PlayerActivity.EXTRA_TITLE, item.title)
        putExtra(PlayerActivity.EXTRA_QUEUE_IDS, queue.map { it.id }.toLongArray())
        putExtra(PlayerActivity.EXTRA_REPLACE_QUEUE, replaceQueue)
    }
    activity.startActivity(intent)
}

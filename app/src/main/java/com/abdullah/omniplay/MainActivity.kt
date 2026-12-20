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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abdullah.omniplay.data.HiddenFolders
import com.abdullah.omniplay.data.MediaRepository
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.data.visibleWith
import com.abdullah.omniplay.player.PlayerActivity
import com.abdullah.omniplay.ui.LibraryNavTab
import com.abdullah.omniplay.ui.LibraryScreen
import com.abdullah.omniplay.ui.theme.OmniPlayTheme

/**
 * Library host. Everything behind the media-read permission lives in [LibraryScreen]; this
 * activity exists to own the permission gate and to hand files off to the player.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OmniPlayTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Root()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Media can change while we are away — a download finishing, a file deleted elsewhere.
        if (hasMediaPermission(this)) MediaRepository.get(this).refresh()
    }
}

private fun mediaPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_VIDEO
    else Manifest.permission.READ_EXTERNAL_STORAGE

private fun hasMediaPermission(context: android.content.Context): Boolean =
    ContextCompat.checkSelfPermission(context, mediaPermission()) == PackageManager.PERMISSION_GRANTED

@Composable
private fun Root() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    var granted by remember { mutableStateOf(hasMediaPermission(context)) }
    var askedOnce by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { result ->
        granted = result
        askedOnce = true
        if (result) MediaRepository.get(context).refresh()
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
        PermissionGate(
            showSettings = askedOnce && !activity.shouldShowRequestPermissionRationale(mediaPermission()),
            onRequest = { launcher.launch(mediaPermission()) },
            onSettings = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                )
            },
        )
        return
    }

    val fullState by MediaRepository.get(context).state.collectAsStateWithLifecycle()
    val hiddenFolders by HiddenFolders.state(context).collectAsStateWithLifecycle()
    // The one place hidden folders are applied: every tab, search, folder cover/count and the
    // Continue watching row read from this filtered state.
    val state = remember(fullState, hiddenFolders) { fullState.visibleWith(hiddenFolders.keys) }
    var currentTab by rememberSaveable { mutableStateOf(LibraryNavTab.VIDEOS) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == LibraryNavTab.VIDEOS,
                    onClick = { currentTab = LibraryNavTab.VIDEOS },
                    icon = { Icon(Icons.Rounded.Movie, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_videos)) },
                )
                NavigationBarItem(
                    selected = currentTab == LibraryNavTab.MUSIC,
                    onClick = { currentTab = LibraryNavTab.MUSIC },
                    icon = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_music)) },
                )
                NavigationBarItem(
                    selected = currentTab == LibraryNavTab.FOLDERS,
                    onClick = { currentTab = LibraryNavTab.FOLDERS },
                    icon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_folders)) },
                )
            }
        }
    ) { padding ->
        LibraryScreen(
            state = state,
            currentTab = currentTab,
            hasHiddenFolders = hiddenFolders.isNotEmpty(),
            onHideFolder = { HiddenFolders.hide(context, it.key, it.name) },
            modifier = Modifier.padding(padding),
            onOpen = { item, queue -> openPlayer(activity, item, queue) },
        )
    }
}

@Composable
private fun PermissionGate(showSettings: Boolean, onRequest: () -> Unit, onSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.permission_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.permission_body),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
        )
        Button(onClick = onRequest) { Text(stringResource(R.string.permission_grant)) }
        if (showSettings) {
            TextButton(onClick = onSettings) { Text(stringResource(R.string.permission_settings)) }
        }
    }
}

private fun openPlayer(activity: ComponentActivity, item: VideoItem, queue: List<VideoItem>) {
    val intent = Intent(activity, PlayerActivity::class.java).apply {
        data = item.uri
        putExtra(PlayerActivity.EXTRA_MEDIA_ID, item.id)
        putExtra(PlayerActivity.EXTRA_TITLE, item.title)
        putExtra(PlayerActivity.EXTRA_QUEUE_IDS, queue.map { it.id }.toLongArray())
    }
    activity.startActivity(intent)
}

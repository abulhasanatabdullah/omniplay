package com.abdullah.omniplay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.Song
import com.abdullah.omniplay.data.moved
import com.abdullah.omniplay.player.MediaEntry
import com.abdullah.omniplay.player.PlaybackController
import kotlinx.coroutines.delay

private const val POLL_MS = 500L
private val QUEUE_ROW_HEIGHT = 64.dp

/** Rows scrolled in a second while a dragged row is held right at an edge. */
private const val EDGE_ROWS_PER_SECOND = 10f

/** A frame later than this scrolls no further, so that a stutter does not make the list jump. */
private const val MAX_FRAME_NANOS = 50_000_000L

/** A queued song with a key that stays unique when the same song is queued twice. */
private data class Queued(val key: String, val entry: MediaEntry)

/** The songs queued, over Now playing. Closes itself once no song is loaded. */
@Composable
fun QueueScreen(songs: List<Song>, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    // Playback can be stopped from the notification, which tells no screen.
    val loaded by produceState(PlaybackController.currentSongId() != null) {
        while (true) {
            value = PlaybackController.currentSongId() != null
            delay(POLL_MS)
        }
    }
    LaunchedEffect(loaded) { if (!loaded) onClose() }
    if (!loaded || PlaybackController.currentSongId() == null) return

    val context = LocalContext.current
    val engine = remember { PlaybackController.engine(context) }
    val state by engine.state.collectAsState()
    // The queue is not a flow: it is read again after each edit and when the song changes.
    var edits by remember { mutableIntStateOf(0) }
    val queue = remember(state.currentId, edits) {
        val seen = HashMap<Long, Int>()
        engine.queue().map { entry ->
            val copy = seen.getOrDefault(entry.id, 0)
            seen[entry.id] = copy + 1
            Queued("${entry.id}-$copy", entry)
        }
    }
    val playingKey = queue.getOrNull(engine.queueIndex())?.key
    val titles = remember(songs) { songs.associate { it.id to it.title } }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(
                    stringResource(R.string.queue_title, queue.size),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp).semantics { heading() },
                )
            }
            QueueRows(
                queue = queue,
                playingKey = playingKey,
                titleOf = { titles[it.id] ?: it.title },
                onPlay = { engine.playAt(it); edits++ },
                onMove = { from, to -> engine.moveInQueue(from, to); edits++ },
                onRemove = { engine.removeFromQueue(it); edits++ },
            )
        }
    }
}

/** The handle drags a row; TalkBack gets move up and down as actions on the row. */
@Composable
private fun QueueRows(
    queue: List<Queued>,
    playingKey: String?,
    titleOf: (MediaEntry) -> String,
    onPlay: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    // The order on screen while a drag is going on; given to the player when the finger lifts.
    val order = remember(queue) { queue.toMutableStateList() }
    var dragged by remember(queue) { mutableStateOf<String?>(null) }
    // Where the finger wants the top of the dragged row, from the top of the list on screen, and
    // where that was when it took the row. Scrolling the list changes neither.
    var held by remember(queue) { mutableFloatStateOf(0f) }
    var heldFrom by remember(queue) { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    // Grows with large text. All rows stay equally tall, which the drag relies on.
    val rowHeight = QUEUE_ROW_HEIGHT * density.fontScale.coerceAtLeast(1f)
    val rowPx = with(density) { rowHeight.roundToPx() }.toFloat()
    val list = rememberLazyListState(
        initialFirstVisibleItemIndex = queue.indexOfFirst { it.key == playingKey }.coerceAtLeast(0),
    )
    val moveUp = stringResource(R.string.playlist_move_up)
    val moveDown = stringResource(R.string.playlist_move_down)

    fun scrolled() = list.firstVisibleItemIndex * rowPx + list.firstVisibleItemScrollOffset
    fun shown() = shownTop(held, rowPx, list.layoutInfo.viewportSize.height.toFloat())

    /** Moves the dragged row to the place it is held over. */
    fun settle() {
        val at = order.indexOfFirst { it.key == dragged }
        if (at < 0) return
        val to = dropIndex(shown(), scrolled(), rowPx, order.lastIndex)
        if (to == at) return
        val next = order.toList().moved(at, to)
        order.clear()
        order.addAll(next)
        // The list would otherwise follow its first visible row to that row's new place.
        list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
    }

    fun finish() {
        settle()
        val from = queue.indexOfFirst { it.key == dragged }
        val to = order.indexOfFirst { it.key == dragged }
        dragged = null
        if (from >= 0 && to >= 0 && from != to) onMove(from, to)
    }

    LaunchedEffect(order, dragged) {
        if (dragged == null) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            // Inside the frame, and the scroll before the move: both then show in this same frame,
            // and the scroll always works on rows that have been laid out in their present order.
            withFrameNanos { now ->
                val seconds = (now - last).coerceAtMost(MAX_FRAME_NANOS) / 1e9f
                last = now
                val viewport = list.layoutInfo.viewportSize.height.toFloat()
                val speed = edgeScroll(held, held - heldFrom, rowPx, viewport)
                if (speed != 0f) list.dispatchRawDelta(speed * EDGE_ROWS_PER_SECOND * rowPx * seconds)
                settle()
            }
        }
    }

    LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
        itemsIndexed(order, key = { _, it -> it.key }) { index, item ->
            val moving = dragged == item.key
            val playing = item.key == playingKey
            val title = titleOf(item.entry)
            val actions = buildList {
                if (index > 0) add(CustomAccessibilityAction(moveUp) { onMove(index, index - 1); true })
                if (index < order.lastIndex) {
                    add(CustomAccessibilityAction(moveDown) { onMove(index, index + 1); true })
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .zIndex(if (moving) 1f else 0f)
                    .graphicsLayer { translationY = if (moving) shown() + scrolled() - index * rowPx else 0f },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .selectable(selected = playing) { onPlay(index) }
                        .semantics { customActions = actions }
                        .padding(start = 8.dp, end = 4.dp),
                ) {
                    Icon(
                        Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .pointerInput(item.key, order) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        held = order.indexOfFirst { it.key == item.key } * rowPx - scrolled()
                                        heldFrom = held
                                        dragged = item.key
                                    },
                                    onDragEnd = ::finish,
                                    onDragCancel = ::finish,
                                ) { change, amount ->
                                    change.consume()
                                    held += amount
                                }
                            }
                            .padding(12.dp),
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (playing) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // Songs already played carry no label.
                        val label = when {
                            playing -> R.string.queue_now_playing
                            index > order.indexOfFirst { it.key == playingKey } -> R.string.player_up_next
                            else -> null
                        }
                        if (label != null) {
                            Text(
                                stringResource(label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    // The player keeps the song playing, so it has no remove button.
                    if (playing) {
                        Box(Modifier.size(48.dp))
                    } else {
                        IconButton(onClick = { onRemove(index) }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.queue_remove))
                        }
                    }
                }
            }
        }
    }
}

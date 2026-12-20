package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Folders the user has hidden from the library, as folder key -> display name.
 *
 * Only the library's view is filtered (see [visibleWith]); the scan and the Room cache still
 * cover every folder, so showing a folder again needs no rescan. The name is kept so Settings
 * can list a hidden folder even when it no longer has any video on the device. Such an entry
 * stays until the user shows the folder again.
 */
object HiddenFolders {

    private const val PREFS = "hidden_folders"

    private var flow: MutableStateFlow<Map<String, String>>? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun flowFor(context: Context): MutableStateFlow<Map<String, String>> =
        flow ?: synchronized(this) {
            flow ?: MutableStateFlow(
                prefs(context).all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()
            ).also { flow = it }
        }

    /** The hidden folders, key -> name. Updates whenever one is hidden or shown. */
    fun state(context: Context): StateFlow<Map<String, String>> = flowFor(context).asStateFlow()

    fun hide(context: Context, key: String, name: String) {
        prefs(context).edit { putString(key, name) }
        val f = flowFor(context)
        f.value = f.value + (key to name)
    }

    fun show(context: Context, key: String) {
        prefs(context).edit { remove(key) }
        val f = flowFor(context)
        f.value = f.value - key
    }
}

/**
 * The library as the UI should show it: without hidden folders or any video in them. Folder
 * covers and counts are per folder, so dropping whole folders leaves the rest correct.
 */
fun LibraryState.visibleWith(hiddenKeys: Set<String>): LibraryState =
    if (hiddenKeys.isEmpty()) {
        this
    } else {
        copy(
            videos = videos.filter { it.folderKey !in hiddenKeys },
            folders = folders.filter { it.key !in hiddenKeys },
        )
    }

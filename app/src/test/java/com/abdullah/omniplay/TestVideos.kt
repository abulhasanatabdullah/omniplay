package com.abdullah.omniplay

import com.abdullah.omniplay.data.VideoItem

/**
 * A [VideoItem] for tests.
 *
 * Local unit tests run against stubbed Android classes: `Uri.EMPTY` is null, `Uri.parse` is not
 * available and `Uri` has no concrete subclass to instantiate. VideoItem's constructor rejects a
 * null Uri, so the item is allocated without running it and its fields are set directly. The
 * logic under test never reads `uri`, which stays null here.
 */
fun testVideo(
    id: Long,
    title: String = "video$id.mp4",
    durationMs: Long = 60_000L,
    sizeBytes: Long = 1_000L,
    folderKey: String = "folder-a",
    folderName: String = "Folder A",
    dateAddedSec: Long = id,
): VideoItem {
    val unsafeClass = Class.forName("sun.misc.Unsafe")
    val unsafeField = unsafeClass.getDeclaredField("theUnsafe")
    unsafeField.isAccessible = true
    val unsafe = unsafeField.get(null)
    val item = unsafeClass.getMethod("allocateInstance", Class::class.java)
        .invoke(unsafe, VideoItem::class.java) as VideoItem

    fun set(name: String, value: Any) {
        val f = VideoItem::class.java.getDeclaredField(name)
        f.isAccessible = true
        f.set(item, value)
    }
    set("id", id)
    set("title", title)
    set("durationMs", durationMs)
    set("sizeBytes", sizeBytes)
    set("folderKey", folderKey)
    set("folderName", folderName)
    set("dateAddedSec", dateAddedSec)
    set("width", 1920)
    set("height", 1080)
    set("mimeType", "video/mp4")
    set("path", "")
    return item
}

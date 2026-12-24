package com.abdullah.omniplay

import com.abdullah.omniplay.data.Song

/**
 * A [Song] for tests, allocated without running its constructor for the reason given at
 * [testVideo]. `uri` stays null, so a test must not hash a song.
 */
fun testSong(
    id: Long,
    title: String = "song$id",
    artist: String? = null,
    album: String? = null,
    albumId: Long = 0L,
    track: Int = 0,
    year: Int = 0,
    durationMs: Long = 60_000L,
    sizeBytes: Long = 1_000L,
    dateAddedSec: Long = id,
    folderKey: String = "folder-a",
    folderName: String = "Folder A",
): Song {
    val unsafeClass = Class.forName("sun.misc.Unsafe")
    val unsafeField = unsafeClass.getDeclaredField("theUnsafe")
    unsafeField.isAccessible = true
    val unsafe = unsafeField.get(null)
    val song = unsafeClass.getMethod("allocateInstance", Class::class.java)
        .invoke(unsafe, Song::class.java) as Song

    fun set(name: String, value: Any?) {
        val f = Song::class.java.getDeclaredField(name)
        f.isAccessible = true
        f.set(song, value)
    }
    set("id", id)
    set("title", title)
    set("artist", artist)
    set("album", album)
    set("albumId", albumId)
    set("track", track)
    set("year", year)
    set("durationMs", durationMs)
    set("sizeBytes", sizeBytes)
    set("dateAddedSec", dateAddedSec)
    set("folderKey", folderKey)
    set("folderName", folderName)
    return song
}

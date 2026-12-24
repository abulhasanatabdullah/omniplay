package com.abdullah.omniplay.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.system.ErrnoException
import android.system.OsConstants
import android.util.Log
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.abdullah.omniplay.ui.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.math.abs

private const val TAG = "FrameGrabber"

/** The longest side a saved picture may have: a 4K frame whole, and nothing that eats the memory. */
private const val MAX_SIDE = 3840

private const val JPEG_QUALITY = 95
private const val MAX_TITLE_LENGTH = 60

/** Saving our own picture without a permission needs scoped storage, so Android 10. */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.Q)
internal val canSaveFrames: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

internal enum class FrameResult { SAVED, PROTECTED, NO_SPACE, FAILED }

/**
 * Saves the picture [host] (the view from [PlaybackEngine.createView]) shows now to
 * Pictures/OmniPlay: what is on the screen, zoom and resize mode included, without the black bars
 * and without the controls, which are not part of [host]. Call on the main thread; the slow part
 * runs off it.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal suspend fun saveFrame(
    context: Context,
    host: View,
    state: PlaybackState,
    resizeMode: ResizeMode,
    zoom: ZoomState,
): FrameResult {
    val shot = readShot(host, state, resizeMode, zoom) ?: return FrameResult.FAILED
    val name = pictureName(state.currentTitle, state.positionMs)
    return withContext(Dispatchers.IO) {
        try {
            val surface = createBitmap(shot.copyWidth, shot.copyHeight)
            when (val code = copySurface(shot.surfaceView, surface)) {
                PixelCopy.SUCCESS -> {
                    val jpeg = ByteArrayOutputStream()
                    compose(shot, surface).compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, jpeg)
                    store(context, name, jpeg)
                    FrameResult.SAVED
                }
                // What the system answers for a hardware-protected surface.
                PixelCopy.ERROR_SOURCE_INVALID -> FrameResult.PROTECTED
                else -> {
                    Log.w(TAG, "PixelCopy failed: $code")
                    FrameResult.FAILED
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not save the picture", e)
            if (e.isNoSpace()) FrameResult.NO_SPACE else FrameResult.FAILED
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "No memory for the picture", e)
            FrameResult.FAILED
        }
    }
}

/** Everything the views know about the moment, read at once on the main thread. */
private class Shot(
    val surfaceView: SurfaceView,
    val copyWidth: Int,
    val copyHeight: Int,
    /** Where the surface is, in the host's own (unzoomed) pixels, like every [Area] here. */
    val surface: Area,
    /** Where the video is; smaller than [surface] when the engine draws the black bars itself. */
    val video: Area,
    val visible: Area,
    /** Picture pixels per host pixel. */
    val density: Float,
    /** Media3's subtitles, a view of its own above the surface; libmpv draws them into the surface. */
    val subtitles: Picture?,
    val subtitlesAt: Area?,
)

@OptIn(UnstableApi::class)
private fun readShot(host: View, state: PlaybackState, resizeMode: ResizeMode, zoom: ZoomState): Shot? {
    val surfaceView = host.find<SurfaceView>() ?: return null
    if (host.width <= 0 || host.height <= 0 || surfaceView.width <= 0 || surfaceView.height <= 0) return null
    val surface = surfaceView.areaIn(host)
    val visible = visibleArea(host.width, host.height, zoom.scale, zoom.translationX, zoom.translationY)
    val playerView = host.find<PlayerView>()
        ?: return Shot(
            surfaceView, surfaceView.width, surfaceView.height, surface,
            video = if (resizeMode == ResizeMode.FIT) surface.fitted(state.videoWidth, state.videoHeight) else surface,
            visible = visible,
            // libmpv has already scaled the video to the surface, so there is no more detail than that.
            density = zoom.scale,
            subtitles = null,
            subtitlesAt = null,
        )

    // Media3 resizes the surface itself to the shape of the video, and its buffer has the video's
    // own pixels, however small it is on the screen.
    val shrink = minOf(1f, MAX_SIDE.toFloat() / maxOf(state.videoWidth, state.videoHeight, 1))
    val subtitleView = playerView.subtitleView?.takeIf { it.isShown && it.width > 0 && it.height > 0 }
    return Shot(
        surfaceView,
        copyWidth = if (state.videoWidth > 0) (state.videoWidth * shrink).toInt().coerceAtLeast(1) else surfaceView.width,
        copyHeight = if (state.videoHeight > 0) (state.videoHeight * shrink).toInt().coerceAtLeast(1) else surfaceView.height,
        surface = surface,
        video = surface,
        visible = visible,
        density = maxOf(zoom.scale, state.videoWidth / surface.width, state.videoHeight / surface.height),
        subtitles = subtitleView?.let { view ->
            Picture().also {
                view.draw(it.beginRecording(view.width, view.height))
                it.endRecording()
            }
        },
        subtitlesAt = subtitleView?.areaIn(host),
    )
}

/** Blocks its thread until the copy is made on older versions, so never call it on the main one. */
private suspend fun copySurface(source: SurfaceView, target: Bitmap): Int = suspendCancellableCoroutine { done ->
    // The whole surface: a source rectangle would be in buffer pixels, which nobody promises.
    PixelCopy.request(source, target, { done.resume(it) }, Handler(Looper.getMainLooper()))
}

/** Puts the parts worth keeping under one another, with the subtitles on top. */
private fun compose(shot: Shot, copied: Bitmap): Bitmap {
    val crop = shot.video.intersect(shot.visible) ?: throw IOException("Nothing of the video is on the screen")
    val parts = if (shot.video == shot.surface) listOf(crop) else withTextInBars(shot, copied, crop)
    val whole = parts.singleOrNull() == shot.surface
    val size = PictureSize(copied.width, copied.height).takeIf { whole && it.isFullFrameOf(crop) }
        ?: pictureSize(parts, shot.density, MAX_SIDE)
    val picture = createBitmap(size.width, size.height)
    val canvas = Canvas(picture)
    canvas.drawColor(Color.BLACK)
    val scaleX = size.width / parts.first().width
    val scaleY = size.height / parts.sumOf { it.height.toDouble() }.toFloat()
    val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    var top = 0f
    for (part in parts) {
        canvas.save()
        canvas.clipRect(0f, top * scaleY, size.width.toFloat(), (top + part.height) * scaleY)
        canvas.scale(scaleX, scaleY)
        canvas.translate(-part.left, top - part.top)
        canvas.drawBitmap(copied, null, shot.surface.toRectF(), smooth)
        if (shot.subtitles != null && shot.subtitlesAt != null) {
            canvas.translate(shot.subtitlesAt.left, shot.subtitlesAt.top)
            canvas.drawPicture(shot.subtitles)
        }
        canvas.restore()
        top += part.height
    }
    copied.recycle()
    return picture
}

/**
 * libmpv puts plain subtitles in the black bar under the video when there is one, so the bars can
 * only go where they are empty.
 */
private fun withTextInBars(shot: Shot, copied: Bitmap, crop: Area): List<Area> {
    val toPixels = Matrix().apply {
        setRectToRect(shot.surface.toRectF(), RectF(0f, 0f, copied.width.toFloat(), copied.height.toFloat()), Matrix.ScaleToFit.FILL)
    }

    fun inked(bar: Area, lines: Lines): IntRange? {
        val rect = Rect()
        RectF(bar.toRectF()).also { toPixels.mapRect(it) }.round(rect)
        if (!rect.intersect(0, 0, copied.width, copied.height)) return null
        val pixels = IntArray(rect.width() * rect.height())
        copied.getPixels(pixels, 0, rect.width(), rect.left, rect.top, rect.width(), rect.height())
        return inkedLines(pixels, rect.width(), lines)
    }

    val seen = shot.surface.intersect(shot.visible) ?: return listOf(crop)
    return keepText(
        crop = crop,
        left = inked(Area(seen.left, seen.top, crop.left, seen.bottom), Lines.COLUMNS),
        right = inked(Area(crop.right, seen.top, seen.right, seen.bottom), Lines.COLUMNS),
        above = inked(Area(seen.left, seen.top, seen.right, crop.top), Lines.ROWS),
        below = inked(Area(seen.left, crop.bottom, seen.right, seen.bottom), Lines.ROWS),
        seen = seen,
    )
}

/** Hidden from other apps until it is complete, and gone again if it never gets there. */
@RequiresApi(Build.VERSION_CODES.Q)
private fun store(context: Context, name: String, jpeg: ByteArrayOutputStream) {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/OmniPlay")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val uri: Uri = resolver.insert(collection, values) ?: throw IOException("MediaStore took no picture")
    try {
        (resolver.openOutputStream(uri) ?: throw IOException("No stream for $uri")).use { jpeg.writeTo(it) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
    }
}

private fun Throwable.isNoSpace(): Boolean =
    generateSequence(this) { it.cause }.any { it is ErrnoException && it.errno == OsConstants.ENOSPC }

private inline fun <reified T : View> View.find(): T? = find(T::class.java)

private fun <T : View> View.find(type: Class<T>): T? {
    if (type.isInstance(this)) return type.cast(this)
    if (this !is ViewGroup) return null
    return (0 until childCount).firstNotNullOfOrNull { getChildAt(it).find(type) }
}

private fun View.areaIn(host: View): Area {
    val rect = Rect(0, 0, width, height)
    if (this !== host) (host as ViewGroup).offsetDescendantRectToMyCoords(this, rect)
    return Area(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat())
}

private fun Area.toRectF() = RectF(left, top, right, bottom)

// ---- the arithmetic, free of Android so it can be tested -----------------------------------------

internal data class Area(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    /** The part both have, or null if that is less than a pixel. */
    fun intersect(other: Area): Area? =
        Area(maxOf(left, other.left), maxOf(top, other.top), minOf(right, other.right), minOf(bottom, other.bottom))
            .takeIf { it.width >= 1f && it.height >= 1f }

    /** The largest area of the shape [w] by [h] that fits in the middle of this one. */
    fun fitted(w: Int, h: Int): Area {
        if (w <= 0 || h <= 0) return this
        val scale = minOf(width / w, height / h)
        val barX = (width - w * scale) / 2f
        val barY = (height - h * scale) / 2f
        return Area(left + barX, top + barY, right - barX, bottom - barY)
    }
}

internal data class PictureSize(val width: Int, val height: Int) {
    /**
     * Whether a frame of this size fills [area] in its own shape and with no fewer pixels. It is
     * then saved as it is: the view was rounded to whole pixels, and 1920x1080 would become 1922x1080.
     */
    fun isFullFrameOf(area: Area): Boolean =
        width >= area.width && height >= area.height && abs(width * area.height / (height * area.width) - 1f) < 0.01f
}

/** The part of a [width] by [height] view still on the screen, magnified round its middle and moved. */
internal fun visibleArea(width: Int, height: Int, scale: Float, translationX: Float, translationY: Float): Area {
    val left = width / 2f - (width / 2f + translationX) / scale
    val top = height / 2f - (height / 2f + translationY) / scale
    return Area(left, top, left + width / scale, top + height / scale)
}

/** How large the picture of [parts], one under another, becomes; the shape is kept. */
internal fun pictureSize(parts: List<Area>, density: Float, maxSide: Int): PictureSize {
    val width = parts.first().width
    val height = parts.sumOf { it.height.toDouble() }.toFloat()
    val scale = minOf(density, maxSide / maxOf(width, height))
    return PictureSize(
        Math.round(width * scale).coerceAtLeast(1),
        Math.round(height * scale).coerceAtLeast(1),
    )
}

internal enum class Lines { ROWS, COLUMNS }

/** Darker than this is still a black bar. */
private const val INK = 24

/** From the first to the last row or column of [pixels] that is not black, or null if all are. */
internal fun inkedLines(pixels: IntArray, width: Int, lines: Lines): IntRange? {
    var first = Int.MAX_VALUE
    var last = -1
    pixels.forEachIndexed { i, pixel ->
        if ((pixel shr 16 and 0xFF) > INK || (pixel shr 8 and 0xFF) > INK || (pixel and 0xFF) > INK) {
            val line = if (lines == Lines.ROWS) i / width else i % width
            if (line < first) first = line
            if (line > last) last = line
        }
    }
    return if (last < 0) null else first..last
}

/** The video's soft edge may colour this much of a bar; it is not text. */
private const val EDGE = 2

/** Black left round text taken out of a bar. */
private const val TEXT_MARGIN = 12f

/**
 * The parts of the screen to save, from top to bottom: [crop], wider if text beside it ([left],
 * [right]) runs into the bars, and the text [above] and [below] it without the empty space between.
 * The ranges count from the start of their own bar, inside [seen].
 */
internal fun keepText(
    crop: Area,
    left: IntRange?,
    right: IntRange?,
    above: IntRange?,
    below: IntRange?,
    seen: Area,
): List<Area> {
    val from = left?.let { seen.left + it.first }?.takeIf { it < crop.left - EDGE }
    val to = right?.let { crop.right + it.last + 1 }?.takeIf { it > crop.right + EDGE }
    val video = crop.copy(
        left = from?.let { maxOf(seen.left, it - TEXT_MARGIN) } ?: crop.left,
        right = to?.let { minOf(seen.right, it + TEXT_MARGIN) } ?: crop.right,
    )
    val over = above?.let { seen.top + it.first to seen.top + it.last + 1 }?.takeIf { it.first < crop.top - EDGE }
    val under = below?.let { crop.bottom + it.first to crop.bottom + it.last + 1 }?.takeIf { it.second > crop.bottom + EDGE }
    return listOfNotNull(
        over?.let { (start, end) ->
            video.copy(top = maxOf(seen.top, start - TEXT_MARGIN), bottom = minOf(crop.top, end + TEXT_MARGIN))
        },
        video,
        under?.let { (start, end) ->
            video.copy(top = maxOf(crop.bottom, start - TEXT_MARGIN), bottom = minOf(seen.bottom, end + TEXT_MARGIN))
        },
    )
}

/** "Title 1-02-03.jpg"; MediaStore replaces what a file name cannot hold and numbers a second one. */
internal fun pictureName(title: String, positionMs: Long): String {
    val name = title.trimStart('.', ' ').take(MAX_TITLE_LENGTH).dropLastWhile { it.isHighSurrogate() }.trim()
    return "${name.ifEmpty { "OmniPlay" }} ${formatDuration(positionMs).replace(':', '-')}.jpg"
}

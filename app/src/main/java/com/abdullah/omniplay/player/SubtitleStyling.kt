package com.abdullah.omniplay.player

import android.graphics.Color
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import com.abdullah.omniplay.data.SubtitleStyle

/** Default Media3 cue text height as a fraction of the view height. */
private const val BASE_TEXT_FRACTION = 0.0533f

/**
 * Draws [style] on a [SubtitleView]. The user's choice wins over styling embedded in the file,
 * otherwise an ASS track would ignore the colour and size picked in settings.
 */
@OptIn(markerClass = [UnstableApi::class])
fun SubtitleView.applyStyle(style: SubtitleStyle) {
    setApplyEmbeddedStyles(false)
    setApplyEmbeddedFontSizes(false)
    setFractionalTextSize(BASE_TEXT_FRACTION * style.sizePercent / 100f)
    setStyle(
        CaptionStyleCompat(
            style.textColor,
            style.backgroundColor,
            Color.TRANSPARENT,
            // An outline keeps text readable when there is no background box.
            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
            Color.BLACK,
            null,
        ),
    )
}

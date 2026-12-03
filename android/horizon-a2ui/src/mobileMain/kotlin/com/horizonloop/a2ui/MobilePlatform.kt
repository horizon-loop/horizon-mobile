package com.horizonloop.a2ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.horizonloop.a2ui.core.MomentKind

// The platform pieces of the phone views (androidMain: the Android framework; iosMain: UIKit and AVFoundation).

/**
 * Loads and decodes the image at [url] (`http(s):`, `data:…;base64,`, `file:`) off the main thread; null when it
 * cannot be read or decoded.
 */
internal expect suspend fun loadImage(url: String): ImageBitmap?

/**
 * The platform video view for [url] with its own playback controls (Android `VideoView` + `MediaController`, iOS
 * `AVPlayerViewController`), filling [modifier]; playback starts when [play] turns true.
 */
@Composable
internal expect fun PlatformVideo(url: String, play: Boolean, modifier: Modifier)

/** The platform audio player for [url] (Android `MediaPlayer`, iOS `AVPlayer`), prepared on the first [play]. */
internal expect class AudioPlayback(url: String) {
    /** Called on the main thread when playback reaches the end. */
    var onEnd: () -> Unit

    fun play()
    fun pause()

    /** Stops playback and frees the player. */
    fun release()
}

/** A local date and time as the pickers edit it (`month` 1–12, 24-hour clock). */
internal data class Moment(val year: Int, val month: Int, val day: Int, val hour: Int, val minute: Int) {
    /** The data model's ISO 8601 for [kind]: `2026-12-24`, `14:30`, `2026-12-24T14:30` (a local moment). */
    fun iso(kind: MomentKind): String {
        val date = "${pad(year, 4)}-${pad(month, 2)}-${pad(day, 2)}"
        val time = "${pad(hour, 2)}:${pad(minute, 2)}"
        return when (kind) {
            MomentKind.Date -> date
            MomentKind.Time -> time
            MomentKind.DateTime -> "${date}T$time"
        }
    }

    companion object {
        private val DATE = Regex("""(\d{4})-(\d{2})-(\d{2})""")
        private val TIME = Regex("""(?:^|[Tt ])(\d{1,2}):(\d{2})""")

        /**
         * The date and / or time in an ISO 8601 [text] (seconds, fractions and offsets ignored), the missing part
         * taken from [fallback]; null when [text] holds neither.
         */
        fun parse(text: String?, fallback: Moment): Moment? {
            if (text.isNullOrBlank()) return null
            val date = DATE.find(text)
            val time = TIME.find(if (date != null) text.substring(date.range.last + 1) else text)
            if (date == null && time == null) return null
            val (y, mo, d) = date?.destructured?.let { (y, mo, d) -> Triple(y.toInt(), mo.toInt(), d.toInt()) }
                ?: Triple(fallback.year, fallback.month, fallback.day)
            val (h, mi) = time?.destructured?.let { (h, mi) -> h.toInt() to mi.toInt() } ?: (0 to 0)
            if (mo !in 1..12 || d !in 1..31 || h !in 0..23 || mi !in 0..59) return null
            return Moment(y, mo, d, h, mi)
        }

        private fun pad(value: Int, width: Int) = value.toString().padStart(width, '0')
    }
}

/** Now, in the device's time zone. */
internal expect fun currentMoment(): Moment

/**
 * The platform picker for [kind] (Android `DatePicker` and / or `TimePicker`, iOS `UIDatePicker`), starting at
 * [initial], limited to [min]…[max] where the platform can; [onChange] gets every change.
 */
@Composable
internal expect fun MomentPicker(kind: MomentKind, initial: Moment, min: Moment?, max: Moment?, onChange: (Moment) -> Unit)

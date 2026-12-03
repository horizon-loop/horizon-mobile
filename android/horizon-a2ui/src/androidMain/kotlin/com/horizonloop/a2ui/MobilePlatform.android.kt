package com.horizonloop.a2ui

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.text.format.DateFormat
import android.util.Base64
import android.widget.DatePicker
import android.widget.MediaController
import android.widget.TimePicker
import android.widget.VideoView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import com.horizonloop.a2ui.core.MomentKind
import com.horizonloop.mobile.tokens.HzTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.Calendar

internal actual suspend fun loadImage(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bytes = if (url.startsWith("data:")) {
            Base64.decode(url.substringAfter("base64,", ""), Base64.DEFAULT)
        } else {
            URL(url).openStream().use { it.readBytes() }
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

@Composable
internal actual fun PlatformVideo(url: String, play: Boolean, modifier: Modifier) {
    var view by remember { mutableStateOf<VideoView?>(null) }
    AndroidView(
        factory = { context ->
            VideoView(context).apply {
                setMediaController(MediaController(context).also { it.setAnchorView(this) })
                view = this
            }
        },
        update = { it.setVideoURI(Uri.parse(url)) },
        modifier = modifier,
    )
    LaunchedEffect(play, view) { if (play) view?.start() }
    DisposableEffect(Unit) { onDispose { view?.stopPlayback() } }
}

internal actual class AudioPlayback actual constructor(private val url: String) {
    actual var onEnd: () -> Unit = {}
    private var player: MediaPlayer? = null

    actual fun play() {
        val media = player
        if (media != null) {
            media.start()
            return
        }
        runCatching {
            player = MediaPlayer().apply {
                setDataSource(url)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { onEnd() }
                prepareAsync()
            }
        }.onFailure { onEnd() }
    }

    actual fun pause() {
        runCatching { player?.takeIf { it.isPlaying }?.pause() }
    }

    actual fun release() {
        player?.release()
        player = null
    }
}

internal actual fun currentMoment(): Moment = Calendar.getInstance().moment()

private fun Calendar.moment() = Moment(
    get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH), get(Calendar.HOUR_OF_DAY), get(Calendar.MINUTE),
)

private fun Moment.millis(): Long =
    Calendar.getInstance().apply { clear(); set(year, month - 1, day, hour, minute) }.timeInMillis

@Composable
internal actual fun MomentPicker(
    kind: MomentKind,
    initial: Moment,
    min: Moment?,
    max: Moment?,
    onChange: (Moment) -> Unit,
) {
    val change by rememberUpdatedState(onChange)
    val moment = remember { arrayOf(initial) }
    fun set(next: Moment) {
        moment[0] = next
        change(next)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(HzTokens.Space.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (kind != MomentKind.Time) {
            AndroidView(factory = { context ->
                DatePicker(context).apply {
                    // Date-only limits: the day of min / max (a time limit does not bound a date picker).
                    min?.let { minDate = it.copy(hour = 0, minute = 0).millis() }
                    max?.let { maxDate = it.copy(hour = 23, minute = 59).millis() }
                    init(initial.year, initial.month - 1, initial.day) { _, y, m, d ->
                        set(moment[0].copy(year = y, month = m + 1, day = d))
                    }
                }
            })
        }
        if (kind != MomentKind.Date) {
            AndroidView(factory = { context ->
                TimePicker(context).apply {
                    setIs24HourView(DateFormat.is24HourFormat(context))
                    hour = initial.hour
                    minute = initial.minute
                    setOnTimeChangedListener { _, h, m -> set(moment[0].copy(hour = h, minute = m)) }
                }
            })
        }
    }
}

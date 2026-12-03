package com.horizonloop.a2ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.viewinterop.UIKitViewController
import com.horizonloop.a2ui.core.MomentKind
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.currentItem
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.seekToTime
import platform.AVKit.AVPlayerViewController
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.dataTaskWithURL
import platform.Foundation.dataWithContentsOfURL
import platform.UIKit.UIControlEventValueChanged
import platform.UIKit.UIDatePicker
import platform.UIKit.UIDatePickerMode
import platform.UIKit.UIDatePickerStyle
import platform.darwin.NSObject
import platform.darwin.NSObjectProtocol
import platform.objc.sel_registerName
import platform.posix.memcpy
import kotlin.coroutines.resume
import kotlin.io.encoding.Base64

private val base64 = Base64.Default.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)

internal actual suspend fun loadImage(url: String): ImageBitmap? {
    val bytes = when {
        url.startsWith("data:") ->
            runCatching { base64.decode(url.substringAfter("base64,", "").filterNot { it.isWhitespace() }) }.getOrNull()
        url.startsWith("file:") -> withContext(Dispatchers.Default) {
            NSURL.URLWithString(url)?.let { NSData.dataWithContentsOfURL(it) }?.toByteArray()
        }
        else -> download(url)
    } ?: return null
    if (bytes.isEmpty()) return null
    return withContext(Dispatchers.Default) {
        runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
    }
}

/** The body of [url] fetched with the shared `NSURLSession` (cancelled with the caller). */
private suspend fun download(url: String): ByteArray? {
    val nsUrl = NSURL.URLWithString(url) ?: return null
    return suspendCancellableCoroutine { continuation ->
        val task = NSURLSession.sharedSession.dataTaskWithURL(nsUrl) { data, _, error ->
            continuation.resume(if (error == null) data?.toByteArray() else null)
        }
        continuation.invokeOnCancellation { task.cancel() }
        task.resume()
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    val out = ByteArray(size)
    out.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return out
}

@Composable
internal actual fun PlatformVideo(url: String, play: Boolean, modifier: Modifier) {
    val player = remember(url) { NSURL.URLWithString(url)?.let { AVPlayer.playerWithURL(it) } }
    LaunchedEffect(play, player) { if (play) player?.play() }
    DisposableEffect(player) { onDispose { player?.pause() } }
    UIKitViewController(
        factory = { AVPlayerViewController().apply { showsPlaybackControls = true } },
        modifier = modifier,
        update = { it.player = player },
    )
}

@OptIn(ExperimentalForeignApi::class)
internal actual class AudioPlayback actual constructor(private val url: String) {
    actual var onEnd: () -> Unit = {}
    private var player: AVPlayer? = null
    private var observer: NSObjectProtocol? = null

    actual fun play() {
        player?.let {
            it.play()
            return
        }
        val nsUrl = NSURL.URLWithString(url) ?: return onEnd()
        val created = AVPlayer.playerWithURL(nsUrl)
        player = created
        observer = NSNotificationCenter.defaultCenter.addObserverForName(
            AVPlayerItemDidPlayToEndTimeNotification,
            created.currentItem,
            NSOperationQueue.mainQueue,
        ) { _ ->
            created.seekToTime(CMTimeMake(0, 1))
            onEnd()
        }
        created.play()
    }

    actual fun pause() {
        player?.pause()
    }

    actual fun release() {
        observer?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        observer = null
        player?.pause()
        player = null
    }
}

internal actual fun currentMoment(): Moment = NSDate().toMoment()

private fun NSDate.toMoment(): Moment {
    val units = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitHour or
        NSCalendarUnitMinute
    val c = NSCalendar.currentCalendar.components(units, fromDate = this)
    return Moment(c.year.toInt(), c.month.toInt(), c.day.toInt(), c.hour.toInt(), c.minute.toInt())
}

private fun Moment.toNSDate(): NSDate? {
    val moment = this
    val components = NSDateComponents().apply {
        year = moment.year.toLong()
        month = moment.month.toLong()
        day = moment.day.toLong()
        hour = moment.hour.toLong()
        minute = moment.minute.toLong()
    }
    return NSCalendar.currentCalendar.dateFromComponents(components)
}

/** The target of the picker's value-changed action (UIKit holds targets weakly: remembered with the picker). */
@OptIn(BetaInteropApi::class)
private class PickerTarget : NSObject() {
    var onChange: (NSDate) -> Unit = {}

    @ObjCAction
    fun changed(sender: UIDatePicker) {
        onChange(sender.date)
    }
}

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun MomentPicker(
    kind: MomentKind,
    initial: Moment,
    min: Moment?,
    max: Moment?,
    onChange: (Moment) -> Unit,
) {
    val change by rememberUpdatedState(onChange)
    val target = remember { PickerTarget() }
    target.onChange = { change(it.toMoment()) }
    val picker = remember(kind) {
        UIDatePicker().apply {
            datePickerMode = when (kind) {
                MomentKind.Date -> UIDatePickerMode.UIDatePickerModeDate
                MomentKind.Time -> UIDatePickerMode.UIDatePickerModeTime
                MomentKind.DateTime -> UIDatePickerMode.UIDatePickerModeDateAndTime
            }
            // The calendar inline for dates (as the system's sheets show it); the wheels for a bare time.
            preferredDatePickerStyle = if (kind == MomentKind.Time) {
                UIDatePickerStyle.UIDatePickerStyleWheels
            } else {
                UIDatePickerStyle.UIDatePickerStyleInline
            }
            initial.toNSDate()?.let { setDate(it, animated = false) }
            min?.toNSDate()?.let { minimumDate = it }
            max?.toNSDate()?.let { maximumDate = it }
            addTarget(target, sel_registerName("changed:"), UIControlEventValueChanged)
            sizeToFit()
        }
    }
    val height = remember(picker) { picker.frame.useContents { size.height } }
    UIKitView(factory = { picker }, modifier = Modifier.fillMaxWidth().height(height.dp))
}

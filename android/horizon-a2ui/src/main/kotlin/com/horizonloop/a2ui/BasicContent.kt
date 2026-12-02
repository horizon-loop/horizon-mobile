package com.horizonloop.a2ui

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import android.widget.MediaController
import android.widget.VideoView
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1.AccessibilityAttributes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.horizonloop.mobile.HzCard
import com.horizonloop.mobile.HzIcon
import com.horizonloop.mobile.HzIconButton
import com.horizonloop.mobile.HzIcons
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzType
import com.horizonloop.mobile.hzDepth
import com.horizonloop.mobile.tokens.HzTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

// Basic Catalog content views: Text, Image, Icon, Video, AudioPlayer.

/** The [LocalHzExtras] of this component (null when the catalog adds no props to it). */
@Composable
internal fun A2uiComponentScope.extras(): HzProps? = LocalHzExtras.current?.takeIf { it.scope === this }

/** The A2UI `accessibility` label as the element's content description. */
internal fun Modifier.a2uiAccessibility(accessibility: AccessibilityAttributes?): Modifier {
    val label = accessibility?.label ?: return this
    val description = accessibility.description
    return semantics { contentDescription = if (description != null) "$label. $description" else label }
}

/** `Text`: Markdown blocks in body type; `caption` muted caption; the v0.9 `h1`…`h5` variants as headings. */
internal object MobileText : A2uiBasicCatalogV1.Text {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        text: String,
        variant: A2uiBasicCatalogV1.Text.Variant,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        val m = modifier.a2uiAccessibility(accessibility)
        when (variant) {
            A2uiBasicCatalogV1.Text.Variant.Caption -> {
                val colors = HzTheme.colors
                HzText(A2uiMarkdown.inline(text, colors), m, style = HzType.caption, color = colors.muted)
            }
            A2uiBasicCatalogV1.Text.Variant.Body -> MarkdownBlocks(text, m)
            else -> MarkdownHeading(variant.value.drop(1).toIntOrNull() ?: 1, text, m.semantics { heading() })
        }
    }
}

/**
 * `Image`: the variant's frame (icon 24, avatar 40 round, small 96, medium 180, large 280, header 200 tall) in the
 * sunken fill until the bitmap arrives. No image library: [A2uiImages] loads `http(s)`, `data:` and `file:` URLs.
 */
internal object MobileImage : A2uiBasicCatalogV1.Image {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        url: String,
        description: String?,
        fit: A2uiBasicCatalogV1.Image.Fit,
        variant: A2uiBasicCatalogV1.Image.Variant,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        val (width, height) = when (variant) {
            A2uiBasicCatalogV1.Image.Variant.Icon -> 24.dp to 24.dp
            A2uiBasicCatalogV1.Image.Variant.Avatar -> 40.dp to 40.dp
            A2uiBasicCatalogV1.Image.Variant.SmallFeature -> 96.dp to 96.dp
            A2uiBasicCatalogV1.Image.Variant.LargeFeature -> null to 280.dp
            A2uiBasicCatalogV1.Image.Variant.Header -> null to 200.dp
            else -> null to 180.dp
        }
        val radius = when {
            variant == A2uiBasicCatalogV1.Image.Variant.Avatar -> height / 2
            height <= 24.dp -> 4.dp
            height <= 96.dp -> HzTokens.Radius.card / 2
            else -> HzTokens.Radius.card
        }
        val shape = RoundedCornerShape(radius)
        val bitmap = A2uiImages.load(url)
        Box(
            modifier
                .then(if (width != null) Modifier.size(width, height) else Modifier.fillMaxWidth().height(height))
                .clip(shape)
                .then(if (bitmap == null) Modifier.hzDepth(HzTheme.depths.sunken, shape) else Modifier)
                .semantics { contentDescription = accessibility?.label ?: description.orEmpty() },
        ) {
            if (bitmap != null) {
                Image(
                    bitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = when (fit) {
                        A2uiBasicCatalogV1.Image.Fit.Contain -> ContentScale.Fit
                        A2uiBasicCatalogV1.Image.Fit.ScaleDown -> ContentScale.Inside
                        A2uiBasicCatalogV1.Image.Fit.None -> ContentScale.None
                        A2uiBasicCatalogV1.Image.Fit.Fill -> ContentScale.FillBounds
                        else -> ContentScale.Crop
                    },
                )
            }
        }
    }
}

/** A minimal image loader for `Image` and `Video.posterUrl`: decoded bitmaps in a small memory cache. */
internal object A2uiImages {
    private val cache = LruCache<String, ImageBitmap>(32)

    @Composable
    fun load(url: String?): ImageBitmap? {
        if (url.isNullOrEmpty()) return null
        val state = produceState(cache.get(url), url) {
            if (value == null) value = withContext(Dispatchers.IO) { runCatching { decode(url) }.getOrNull() }
        }
        return state.value
    }

    private fun decode(url: String): ImageBitmap? {
        val bytes = when {
            url.startsWith("data:") -> Base64.decode(url.substringAfter("base64,", ""), Base64.DEFAULT)
            else -> URL(url).openStream().use { it.readBytes() }
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() ?: return null
        cache.put(url, bitmap)
        return bitmap
    }
}

/** `Icon`: the Basic Catalog names and raw SVG paths as Lucide outlines (stroke 1.75); other names as HorizonUI icons. */
internal object MobileIcon : A2uiBasicCatalogV1.Icon {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        source: A2uiBasicCatalogV1.Icon.Source,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        val m = if (accessibility?.label != null) modifier.a2uiAccessibility(accessibility)
        else modifier.clearAndSetSemantics {}
        when (source) {
            is A2uiBasicCatalogV1.Icon.BuiltIn -> HzIcon(A2uiIcons.namedOrHelp(source.value), m, tint = HzTheme.colors.fg)
            is A2uiBasicCatalogV1.Icon.SvgPath -> HzIcon(A2uiIcons.svg(source.svgPath), m, tint = HzTheme.colors.fg)
            is A2uiBasicCatalogV1.Icon.Unrecognized -> NamedIcon(source.name, m, tint = HzTheme.colors.fg)
        }
    }
}

/** The flat Horizon card that frames the platform media views. */
@Composable
private fun MediaFrame(modifier: Modifier, content: @Composable () -> Unit) {
    HzCard(modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        content()
    }
}

/**
 * `Video`: the platform `VideoView` with its media controller in a flat Horizon card (16:9); the 1.0 `posterUrl`
 * shows over it with a play key until playback starts.
 */
internal object MobileVideo : A2uiBasicCatalogV1.Video {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        url: String,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        val poster = A2uiImages.load(extras()?.string("posterUrl"))
        var started by remember(url) { mutableStateOf(false) }
        var view by remember { mutableStateOf<VideoView?>(null) }
        MediaFrame(modifier.a2uiAccessibility(accessibility)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(HzTheme.colors.bg)) {
                AndroidView(
                    factory = { context ->
                        VideoView(context).apply {
                            setMediaController(MediaController(context).also { it.setAnchorView(this) })
                            view = this
                        }
                    },
                    update = { it.setVideoURI(Uri.parse(url)) },
                    modifier = Modifier.fillMaxSize(),
                )
                if (!started) {
                    if (poster != null) {
                        Image(poster, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    PlayKey(Modifier.align(Alignment.Center)) {
                        started = true
                        view?.start()
                    }
                }
            }
        }
        DisposableEffect(Unit) { onDispose { view?.stopPlayback() } }
    }
}

@Composable
private fun PlayKey(modifier: Modifier, onClick: () -> Unit) {
    HzIconButton(A2uiIcons.namedOrHelp("play"), "Play", onClick, modifier, on = true)
}

/**
 * `AudioPlayer`: a flat Horizon card row (play / pause key, description) driving the platform `MediaPlayer`.
 */
internal object MobileAudioPlayer : A2uiBasicCatalogV1.AudioPlayer {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        url: String,
        description: String?,
        accessibility: AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        var playing by remember(url) { mutableStateOf(false) }
        val player = remember(url) { lazy { MediaPlayer() } }
        DisposableEffect(url) {
            onDispose { if (player.isInitialized()) player.value.release() }
        }
        MediaFrame(modifier.a2uiAccessibility(accessibility)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = HzTokens.Size.row).padding(horizontal = HzTokens.Space.sm),
                horizontalArrangement = Arrangement.spacedBy(HzTokens.Space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HzIconButton(
                    if (playing) HzIcons.Pause else A2uiIcons.namedOrHelp("play"),
                    if (playing) "Pause" else "Play",
                    onClick = {
                        val media = player.value
                        if (playing) {
                            media.pause()
                            playing = false
                        } else {
                            runCatching {
                                if (!media.isPlaying && media.currentPosition == 0) {
                                    media.reset()
                                    media.setDataSource(url)
                                    media.setOnPreparedListener { it.start() }
                                    media.setOnCompletionListener { playing = false }
                                    media.prepareAsync()
                                } else {
                                    media.start()
                                }
                                playing = true
                            }
                        }
                    },
                )
                Column(Modifier.weight(1f)) {
                    HzText(description ?: url.substringAfterLast('/'), style = HzType.bodyStrong, maxLines = 1)
                }
                Box(Modifier.width(HzTokens.Space.sm))
            }
        }
    }
}

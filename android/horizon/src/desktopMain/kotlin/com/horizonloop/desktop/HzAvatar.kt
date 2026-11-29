package com.horizonloop.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizonloop.desktop.tokens.HzTextStep

/** Web `AvatarSize`: the edge, the initials' size (`leading-none`), the Bot glyph and the status dot. */
enum class HzAvatarSize(val edge: Dp, internal val text: HzTextStep, internal val glyph: Dp, internal val dot: Dp) {
    S16(16.dp, HzTextStep(7.sp, 7.sp), 9.dp, 6.dp),
    S20(20.dp, HzTextStep(8.sp, 8.sp), 11.dp, 8.dp),
    S24(24.dp, HzTextStep(10.sp, 10.sp), 13.dp, 8.dp),
    S32(32.dp, HzTextStep(11.sp, 11.sp), 17.dp, 10.dp),
    S40(40.dp, HzTextStep(12.sp, 12.sp), 21.dp, 10.dp),
}

/** Web Avatar `status`: the presence dot's colour (success, danger, warning, fg-subtle). */
enum class HzAvatarStatus { Online, Busy, Away, Offline }

/** Web `initials`: first and last word's first letters, or a single word's first two, upper-cased. */
fun hzInitials(name: String): String {
    val words = name.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    val letters = when {
        words.size > 1 -> words.first().take(1) + words.last().take(1)
        else -> words.firstOrNull()?.take(2).orEmpty()
    }
    return letters.uppercase()
}

/** Web `hash(name) % CAT_COLORS.length`: the categorical colour (0..7) a name always gets. */
fun hzCatIndex(name: String): Int {
    var h = 0L
    var i = 0
    while (i < name.length) {
        val cp = name.codePointAt(i)
        h = (h * 31 + cp) and 0xFFFF_FFFFL
        i += Character.charCount(cp)
    }
    return (h % 8).toInt()
}

/** The categorical colours `cat-1`..`cat-8` of the current theme. */
@Composable
internal fun hzCatColors(): List<Color> = with(HzTheme.colors) { listOf(cat1, cat2, cat3, cat4, cat5, cat6, cat7, cat8) }

/**
 * Person or agent avatar (web `data/Avatar.tsx`): a circle with the initials (semibold, `on-fill`) on a categorical
 * colour picked from [name], the Bot glyph on the AI gradient for agents ([bot]), or [image] (cropped to the circle).
 * [status] adds a presence dot at the bottom right with a 2px `surface` ring.
 */
@Composable
fun HzAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: HzAvatarSize = HzAvatarSize.S24,
    status: HzAvatarStatus? = null,
    bot: Boolean = false,
    image: Painter? = null,
) {
    val c = HzTheme.colors
    val face = Modifier.fillMaxSize().clip(CircleShape).let {
        when {
            image != null -> it
            bot -> it.background(hzAiGradient().brush())
            else -> it.background(hzCatColors()[hzCatIndex(name)])
        }
    }
    Box(
        modifier.size(size.edge).semantics {
            role = Role.Image
            if (name.isNotEmpty()) contentDescription = name
        },
    ) {
        Box(face, contentAlignment = Alignment.Center) {
            when {
                image != null -> Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                bot -> HzIcon(HzIcons.Bot, size = size.glyph, color = c.onFill)
                else -> BasicText(
                    hzInitials(name),
                    style = hzTextStyle(size.text, HzType.semibold, c.onFill),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (status != null) {
            val dot = when (status) {
                HzAvatarStatus.Online -> c.success
                HzAvatarStatus.Busy -> c.danger
                HzAvatarStatus.Away -> c.warning
                HzAvatarStatus.Offline -> c.fgSubtle
            }
            val ring = c.surface
            Box(
                Modifier.align(Alignment.BottomEnd).size(size.dot).drawBehind {
                    // ring-2: a 2px spread around the dot.
                    drawCircle(ring, radius = this.size.minDimension / 2f + 2.dp.toPx())
                    drawCircle(dot)
                },
            )
        }
    }
}

package com.horizonloop.mobile.gallery

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.horizonloop.mobile.GeistMono

/** The screen margin. */
val Margin = 16.dp

/**
 * The scrolling body of a screen: [top] above the content, [bottom] (room for the bottom tray) plus the bottom inset
 * below it. Children own their horizontal margin (`Modifier.padding(horizontal = Margin)`) so rows like the chip
 * strip can run to the screen edge.
 */
@Composable
fun ColumnScope.ScrollBody(safe: PaddingValues, bottom: Dp, top: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(top = top),
    ) {
        content()
        Spacer(Modifier.height(safe.calculateBottomPadding() + bottom))
    }
}

/**
 * Text with `backtick` spans set in Geist Mono 14 on [codeBg] (inline code in a 16pt message). The design pads the
 * code pill 4 on each side: a Geist no-break space at 16pt is exactly 4 (250 units), and does not add a line break.
 */
fun inlineCode(text: String, codeBg: Color): AnnotatedString = buildAnnotatedString {
    text.split('`').forEachIndexed { i, part ->
        if (i % 2 == 0) {
            append(part)
        } else {
            withStyle(SpanStyle(background = codeBg)) {
                append('\u00A0')
                withStyle(SpanStyle(fontFamily = GeistMono, fontSize = 14.sp)) { append(part) }
                append('\u00A0')
            }
        }
    }
}

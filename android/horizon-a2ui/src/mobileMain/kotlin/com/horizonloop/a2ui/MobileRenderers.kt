package com.horizonloop.a2ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.horizonloop.a2ui.horizon.horizonSubstitutes
import com.horizonloop.a2ui.horizon.horizonViews
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzType

// The phone renderers (Android and iOS): the 18 Basic Catalog components and the HorizonUI components drawn with
// Horizon Mobile.

/** [body] typed as an [A2uiView]. */
private fun view(body: A2uiView): A2uiView = body

/** The Basic Catalog views, with the HorizonUI catalog's props on them. */
internal val basicViews: Map<String, A2uiView> = mapOf(
    "Text" to view { p, m -> MobileText(p, m) },
    "Image" to view { p, m -> MobileImage(p, m) },
    "Icon" to view { p, m -> MobileIcon(p, m) },
    "Video" to view { p, m -> MobileVideo(p, m) },
    "AudioPlayer" to view { p, m -> MobileAudioPlayer(p, m) },
    "Row" to view { p, m -> MobileRow(p, m) },
    "Column" to view { p, m -> MobileColumn(p, m) },
    "List" to view { p, m -> MobileList(p, m) },
    "Card" to view { p, m -> MobileCard(p, m) },
    "Tabs" to view { p, m -> MobileTabs(p, m) },
    "Modal" to view { p, m -> MobileModal(p, m) },
    "Divider" to view { p, m -> MobileDivider(p, m) },
    "Button" to view { p, m -> MobileButton(p, m) },
    "TextField" to view { p, m -> MobileTextField(p, m) },
    "CheckBox" to view { p, m -> MobileCheckBox(p, m) },
    "ChoicePicker" to view { p, m -> MobileChoicePicker(p, m) },
    "Slider" to view { p, m -> MobileSlider(p, m) },
    "DateTimeInput" to view { p, m -> MobileDateTimeInput(p, m) },
)

/** What stands in for the Basic Catalog components Horizon Mobile has no counterpart for. */
internal val basicSubstitutes: Map<String, String> = mapOf(
    "Image" to "a minimal loader (http(s), data: and file: URLs, no image library; Android BitmapFactory, iOS " +
        "NSURLSession + Skia) in the variant's frame, the sunken fill while it loads",
    "Video" to "the platform player with its own controls in a flat Horizon card (16:9): Android VideoView with " +
        "its MediaController, iOS AVPlayerViewController; the poster and a raised play key until it plays",
    "AudioPlayer" to "a flat Horizon card row with a play / pause key driving the platform player (Android " +
        "MediaPlayer, iOS AVPlayer)",
    "Tabs" to "HzSegmented over the selected tab's content; underline: text tabs over a hairline",
    "Modal" to "a Horizon bottom sheet (HzSheet in a full-screen dialog)",
    "CheckBox" to "a 56dp row with a 22dp sunken box that turns ink with a check (Horizon Mobile has no checkbox)",
    "ChoicePicker" to "HzChip (chips) or an HzListGroup of HzRows with a check mark (checkbox style)",
    "Slider" to "the phone slider drawn from the kit's depths: sunken track, accent fill, raised knob " +
        "(no Horizon Mobile slider)",
    "DateTimeInput" to "a raised value pill (the locale's short date / time) in a row opening a Horizon sheet with " +
        "the platform picker: Android DatePicker / TimePicker, iOS UIDatePicker",
    "Card" to "HzCard (flat: elevation is not drawn) with the HorizonUI header and footer",
    "Row" to "the shared Row layout on the gap scale; a row of buttons becomes the button bar, a row that does " +
        "not fit stacks, `wrap` flows",
    "Column" to "the shared Column layout on the gap scale (steps of 4dp)",
    "TextField" to "the HzField well; multi-line, secure, number, leading icon and clear key drawn in the same well",
)

internal actual val platformRenderers: A2uiRenderers = A2uiRenderers(
    views = basicViews + horizonViews,
    // A component still on its way: a still placeholder line in the kit's hover fill.
    pending = { modifier ->
        Box(modifier.fillMaxWidth().height(16.dp).background(HzTheme.colors.hover, CircleShape))
    },
    unsupported = { component, modifier ->
        HzText("Unsupported component $component", modifier, style = HzType.footnote, color = HzTheme.colors.muted)
    },
)

internal actual val platformSubstitutes: Map<String, String> = basicSubstitutes + horizonSubstitutes
